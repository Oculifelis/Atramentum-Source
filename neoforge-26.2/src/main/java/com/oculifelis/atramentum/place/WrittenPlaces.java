package com.oculifelis.atramentum.place;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.grammar.Effects;
import com.oculifelis.atramentum.grammar.Grammar;
import com.oculifelis.atramentum.item.VellumData;
import com.oculifelis.atramentum.trace.Traces;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Written Places: pages pinned to a block face with the Quill. Each acts on a sphere around it once a second while its
 * ink lasts; the sentence's tier picks the radius and ink life from the {@code atramentum/places} table. Stored on the
 * chunk and synced to clients so they can draw the page.
 */
public final class WrittenPlaces {
    public static final int MAX_PER_CHUNK = 8;
    public static final int MAX_PAGES = 3;
    private static final int PULSE = 20;
    private static final int TRACE_EVERY = 600;
    private static final int BUFF_TICKS = 50;

    /** Mutable list of a chunk's places. */
    public static final class Store {
        final List<WrittenPlace> list;

        public Store() {
            this.list = new ArrayList<>();
        }

        Store(List<WrittenPlace> l) {
            this.list = new ArrayList<>(l);
        }

        public List<WrittenPlace> places() {
            return this.list;
        }

        public boolean isEmpty() {
            return this.list.isEmpty();
        }
    }

    private static final Codec<Store> STORE_CODEC = WrittenPlace.CODEC.listOf().xmap(Store::new, s -> List.copyOf(s.list));
    private static final MapCodec<Store> STORE_MAP = STORE_CODEC.fieldOf("places");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Atramentum.ID);
    public static final Supplier<AttachmentType<Store>> PLACES = ATTACHMENTS.register("places",
        () -> AttachmentType.builder(() -> new Store()).serialize(STORE_MAP, s -> !s.isEmpty())
            .sync(ByteBufCodecs.fromCodecWithRegistries(STORE_CODEC)).build());

    /** Chunks with at least one place, per dimension. */
    private static final Map<ResourceKey<Level>, Set<Long>> ACTIVE = new HashMap<>();

    private WrittenPlaces() {}

    public static void init(IEventBus bus) {
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(WrittenPlaces::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(WrittenPlaces::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(WrittenPlaces::onLevelTick);
        NeoForge.EVENT_BUS.addListener(WrittenPlaces::onSpawnCheck);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> ACTIVE.clear());
    }

    public static List<WrittenPlace> places(LevelChunk chunk) {
        return chunk.hasData(PLACES) ? chunk.getData(PLACES).list : List.of();
    }

    /** The place on a block face, or null. */
    public static WrittenPlace at(Level level, BlockPos pos, Direction face) {
        for (WrittenPlace p : places(level.getChunkAt(pos))) if (p.at(pos, face)) return p;
        return null;
    }

    /** True when a Doorstep Seal place sits on this door or right beside it (the other half, the lintel). */
    public static boolean sealed(Level level, BlockPos door) {
        for (WrittenPlace p : places(level.getChunkAt(door))) {
            if ("threshold".equals(p.style()) && p.blockPos().distManhattan(door) <= 2) return true;
        }
        return false;
    }

    private static long inkTicks(Grammar.Parsed p) {
        return Math.max(20, Math.round(Tables.place(p.tier()).inkDays() * 24000));
    }

    /** Ink life in ticks with the ink's days multiplier and the place's own multiplier (percent). */
    private static long inkTicks(Grammar.Parsed p, WrittenPlace place) {
        return inkTicks(p, place.ink(), place.mult());
    }

    private static long inkTicks(Grammar.Parsed p, String ink, int mult) {
        double m = Tables.ink(ink).num("ink_days_mult", 1.0) * mult / 100.0;
        return Math.max(20, Math.round(inkTicks(p) * m));
    }

    /** How a page is written: the ink, the style ("" plain, etched, embossed, banner, lamp, fresco) and an ink-days percent. */
    public record Opts(String ink, String style, int mult) {
        public static final Opts NONE = new Opts("iron_gall", "", 100);
    }

    /** What a Quill press did. */
    public enum Write { PLACED, APPENDED, NO_PAGE, NOT_STURDY, NO_MEANING, CHUNK_FULL, PLACE_FULL, NO_INK, UNDERWATER }

    /**
     * Writes a page on a block face: starts a place, or adds the page to the one already there (which refills its ink).
     * The result must parse as a sentence. Public for tests.
     */
    public static Write write(ServerLevel level, BlockPos pos, Direction face, VellumData page) {
        return write(level, pos, face, page, Opts.NONE);
    }

    public static Write write(ServerLevel level, BlockPos pos, Direction face, VellumData page, Opts opts) {
        if (page == null) return Write.NO_PAGE;
        if (submerged(level, pos, face)) {
            if (!Tables.inkFlag(opts.ink(), "underwater")) return Write.UNDERWATER;
            opts = new Opts(opts.ink(), opts.style(), opts.mult() * 3 / 2);
        }
        if (Tables.inkFlag(opts.ink(), "dates") && page.day() <= 0) page = page.withDay(level.getGameTime() / 24000L + 1);
        BlockState state = level.getBlockState(pos);
        var rule = Tables.surface(opts.style());
        boolean anyFace = rule != null && rule.bool("any_face");
        if (rule != null && !surfaceOk(state, rule)) return Write.NOT_STURDY;
        if (!anyFace && !"banner".equals(opts.style()) && !state.isFaceSturdy(level, pos, face)) return Write.NOT_STURDY;
        LevelChunk chunk = level.getChunkAt(pos);
        Store store = chunk.getData(PLACES);
        long now = level.getGameTime();
        for (int i = 0; i < store.list.size(); i++) {
            WrittenPlace old = store.list.get(i);
            if (!old.at(pos, face)) continue;
            if (old.pages().size() >= (rule == null ? MAX_PAGES : (int) rule.num("max_pages", MAX_PAGES))) return Write.PLACE_FULL;
            List<VellumData> pages = new ArrayList<>(old.pages());
            pages.add(page);
            Grammar.Parsed p = Grammar.parse(pages);
            if (!p.ok()) return Write.NO_MEANING;
            store.list.set(i, old.with(List.copyOf(pages), now + inkTicks(p, old)));
            changed(level, chunk);
            return Write.APPENDED;
        }
        if (store.list.size() >= MAX_PER_CHUNK && !(rule != null && rule.bool("uncapped"))) return Write.CHUNK_FULL;
        Grammar.Parsed p = Grammar.parse(List.of(page));
        if (!p.ok()) return Write.NO_MEANING;
        store.list.add(new WrittenPlace(pos.asLong(), face.get3DDataValue(), List.of(page), now,
            now + inkTicks(p, opts.ink(), opts.mult()), opts.ink(), opts.style(), opts.mult()));
        changed(level, chunk);
        return Write.PLACED;
    }

    /** A scrape off a place: {@code found} says a place was there, {@code page} is the page back (null if it crumbled). */
    public record Scrape(boolean found, VellumData page) {}

    /** Scrapes the last page off a place, one tier fainter (a Faint page crumbles). Removes the place when no page is left. */

    public static Scrape scrape(ServerLevel level, BlockPos pos, Direction face) {
        LevelChunk chunk = level.getChunkAt(pos);
        if (!chunk.hasData(PLACES)) return new Scrape(false, null);
        Store store = chunk.getData(PLACES);
        for (int i = 0; i < store.list.size(); i++) {
            WrittenPlace old = store.list.get(i);
            if (!old.at(pos, face)) continue;
            List<VellumData> pages = new ArrayList<>(old.pages());
            VellumData last = pages.remove(pages.size() - 1);
            if (pages.isEmpty()) store.list.remove(i);
            else store.list.set(i, old.with(List.copyOf(pages), old.expires()));
            changed(level, chunk);
            return new Scrape(true, last.tier() > 0 ? last.fainter().withoutFlags(com.oculifelis.atramentum.item.VellumData.DRIED) : null);
        }
        return new Scrape(false, null);
    }

    private static void changed(ServerLevel level, LevelChunk chunk) {
        chunk.markUnsaved();
        chunk.syncData(PLACES);
        Set<Long> set = ACTIVE.computeIfAbsent(level.dimension(), d -> new HashSet<>());
        if (chunk.getData(PLACES).isEmpty()) set.remove(chunk.getPos().pack());
        else set.add(chunk.getPos().pack());
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        if (!places(chunk).isEmpty()) ACTIVE.computeIfAbsent(level.dimension(), d -> new HashSet<>()).add(chunk.getPos().pack());
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Set<Long> set = ACTIVE.get(level.dimension());
        if (set != null) set.remove(event.getChunk().getPos().pack());
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now % PULSE != 0) return;
        Set<Long> set = ACTIVE.get(level.dimension());
        if (set == null || set.isEmpty()) return;
        for (Long packed : List.copyOf(set)) {
            ChunkPos cp = ChunkPos.unpack(packed);
            LevelChunk chunk = level.getChunkSource().getChunkNow(cp.x(), cp.z());
            if (chunk == null) {
                set.remove(packed);
                continue;
            }
            pulse(level, chunk, now);
        }
    }

    /**
     * One pulse of every place in a chunk: expired ones fade away, ones whose block face is gone fall off as pages, the
     * rest act. Public for tests.
     */
    public static void pulse(ServerLevel level, LevelChunk chunk, long now) {
        Store store = chunk.getData(PLACES);
        for (int i = 0; i < store.list.size(); i++) {
            WrittenPlace w = store.list.get(i);
            double heat = Tables.ink(w.ink()).num("heat_refund", 0);
            if (heat > 0 && !w.permanent() && (now - w.placed()) % 100 < PULSE && nearHeat(level, w.blockPos())) {
                w = w.with(w.pages(), w.expires() + Math.round(heat));
                store.list.set(i, w);
            }
            if (w.permanent() || !isWet(level, w) || w.waterproof()) continue;
            store.list.set(i, w.with(w.pages(), w.expires() - WET_EXTRA));
        }
        boolean removed = store.list.removeIf(p -> !p.permanent() && now >= p.expires());
        List<WrittenPlace> loose = new ArrayList<>();
        removed |= store.list.removeIf(p -> {
            var sr = Tables.surface(p.style());
            if (sr != null && sr.bool("any_face")) return false;
            if (level.getBlockState(p.blockPos()).isFaceSturdy(level, p.blockPos(), p.direction())) return false;
            loose.add(p);
            return true;
        });
        if (removed) changed(level, chunk);
        for (WrittenPlace place : loose) fallOff(level, place);
        for (WrittenPlace place : List.copyOf(store.list)) {
            Grammar.Parsed p = place.parse();
            if (!p.ok()) continue;
            act(level, place, p);
            if ((now - place.placed()) % TRACE_EVERY < PULSE && now != place.placed()) {
                Traces.write(level, place.blockPos(), place.pages().get(0).kind());
            }
        }
    }

    /** Drops a loose place's pages where it hung, each one tier fainter like a Stylus scrape (a Faint page comes back blank). */
    private static void fallOff(ServerLevel level, WrittenPlace place) {
        BlockPos at = place.blockPos().relative(place.direction());
        for (VellumData page : place.pages()) {
            net.minecraft.world.item.ItemStack stack = page.has(com.oculifelis.atramentum.item.VellumData.MORDANT)
                ? com.oculifelis.atramentum.item.ModItems.vellum(page) : page.tier() > 0
                ? com.oculifelis.atramentum.item.ModItems.vellum(page.fainter())
                : new net.minecraft.world.item.ItemStack(com.oculifelis.atramentum.item.ModItems.BLANK_VELLUM.get());
            net.minecraft.world.level.block.Block.popResource(level, at, stack);
        }
    }

    /** Ticks a wet place loses on top of the pulse itself: ink runs out four times as fast in water. */
    public static final int WET_EXTRA = PULSE * 3;

    /** The air in front of the face holds water (a pool, rain on an open face is not counted). */
    public static boolean isWet(ServerLevel level, WrittenPlace w) {
        BlockPos in = w.blockPos().relative(w.direction());
        return level.getFluidState(in).is(net.minecraft.tags.FluidTags.WATER)
            || level.getFluidState(w.blockPos()).is(net.minecraft.tags.FluidTags.WATER);
    }

    /** The face is fully under water: water in front of it and water above that. Public for tests. */
    public static boolean submerged(ServerLevel level, BlockPos pos, Direction face) {
        BlockPos in = pos.relative(face);
        return level.getFluidState(in).is(net.minecraft.tags.FluidTags.WATER)
            && level.getFluidState(in.above()).is(net.minecraft.tags.FluidTags.WATER);
    }

    /** A campfire or a lit furnace within 4 blocks. */
    private static boolean nearHeat(ServerLevel level, BlockPos at) {
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4))) {
            BlockState s = level.getBlockState(b);
            if (s.is(net.minecraft.tags.BlockTags.CAMPFIRES)) return true;
            if (s.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && s.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && (s.is(net.minecraft.world.level.block.Blocks.FURNACE) || s.is(net.minecraft.world.level.block.Blocks.BLAST_FURNACE)
                    || s.is(net.minecraft.world.level.block.Blocks.SMOKER))) return true;
        }
        return false;
    }

    /** A surface row may limit itself to blocks (ids or #tags in {@code blocks}); no list means any block. */
    public static boolean surfaceOk(BlockState state, Tables.Row rule) {
        java.util.List<String> blocks = rule.list("blocks");
        if (blocks.isEmpty()) return true;
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        for (String b : blocks) {
            if (b.startsWith("#")) {
                var key = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK,
                    net.minecraft.resources.Identifier.parse(b.substring(1)));
                if (state.is(key)) return true;
            } else if (b.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private static String verb(Grammar.Parsed p) {
        return p.sentence().verb().toLowerCase(java.util.Locale.ROOT);
    }

    private static void act(ServerLevel level, WrittenPlace place, Grammar.Parsed p) {
        var sr = Tables.surface(place.style());
        double r = Tables.place(p.tier()).radius() * (sr == null ? 1.0 : sr.num("radius_mult", 1.0));
        BlockPos c = place.blockPos().relative(place.direction());
        AABB box = new AABB(c).inflate(r);
        double r2 = r * r;
        if ("threshold".equals(place.style())) turnBack(level, place, p);
        switch (verb(p)) {
            case "mend" -> buff(level, box, c, r2, p, MobEffects.REGENERATION);
            case "hasten" -> buff(level, box, c, r2, p, MobEffects.SPEED);
            case "break" -> buff(level, box, c, r2, p, MobEffects.HASTE);
            case "warm" -> buff(level, box, c, r2, p, MobEffects.FIRE_RESISTANCE);
            case "sate" -> buff(level, box, c, r2, p, MobEffects.SATURATION);
            case "toll" -> curse(level, box, c, r2, p, MobEffects.SLOWNESS);
            case "tide" -> buff(level, box, c, r2, p, MobEffects.DOLPHINS_GRACE);
            case "lift" -> buff(level, box, c, r2, p, MobEffects.SLOW_FALLING);
            case "bind" -> buff(level, box, c, r2, p, MobEffects.LUCK);
            case "steep" -> steep(level, c, r, p);
            case "rally" -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> (e instanceof net.minecraft.world.entity.npc.villager.AbstractVillager
                        || e instanceof net.minecraft.world.entity.animal.golem.IronGolem) && e.isAlive()
                        && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)) <= r2)) {
                    e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, BUFF_TICKS, 0, true, true));
                    e.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, BUFF_TICKS, 0, true, true));
                }
            }
            case "watch" -> curse(level, box, c, r2, p, MobEffects.GLOWING);
            case "gaze" -> curse(level, box, c, r2, p, MobEffects.WEAKNESS);
            case "grow" -> {
                int ri = (int) Math.ceil(r);
                for (int n = 0; n < ri * 2; n++) {
                    BlockPos b = c.offset(level.getRandom().nextInt(ri * 2 + 1) - ri, level.getRandom().nextInt(ri * 2 + 1) - ri,
                        level.getRandom().nextInt(ri * 2 + 1) - ri);
                    if (b.distSqr(c) > r2 || !level.isLoaded(b)) continue;
                    BlockState s = level.getBlockState(b);
                    if (s.isRandomlyTicking() && b.distSqr(c) <= r2) s.randomTick(level, b, level.getRandom());
                }
            }
            case "strike" -> {
                var element = Effects.element(p);
                float dmg = (float) Math.max(1, p.stat("damage"));
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)) <= r2)) {
                    if (!Effects.aims(p, e)) continue;
                    if (element != null) Effects.elementHit(level, e, element, dmg, null);
                    else e.hurtServer(level, level.damageSources().magic(), dmg);
                    if (e.isInvertedHealAndHarm()) e.igniteForSeconds(2);
                }
            }
            case "burn" -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> !(e instanceof Player) && e.isAlive() && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)) <= r2)) {
                    if (Effects.aims(p, e) && level.getRandom().nextFloat() < 0.25F) e.igniteForSeconds(3);
                }
            }
            default -> {}
        }
    }

    /**
     * Steep: every brewing stand in reach brews {@code brew} faster (0.25 = a quarter faster): each pulse gives it that
     * share of a pulse in extra ticks.
     */
    private static void steep(ServerLevel level, BlockPos c, double r, Grammar.Parsed p) {
        int extra = (int) Math.round(PULSE * Math.max(0, p.stat("brew")));
        if (extra <= 0) return;
        int ri = (int) Math.ceil(r);
        List<net.minecraft.world.level.block.entity.BrewingStandBlockEntity> stands = new ArrayList<>();
        for (int cx = (c.getX() - ri) >> 4; cx <= (c.getX() + ri) >> 4; cx++) {
            for (int cz = (c.getZ() - ri) >> 4; cz <= (c.getZ() + ri) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof net.minecraft.world.level.block.entity.BrewingStandBlockEntity stand
                        && !be.isRemoved() && be.getBlockPos().distSqr(c) <= r * r) stands.add(stand);
                }
            }
        }
        for (var stand : stands) {
            BlockState state = stand.getBlockState();
            for (int i = 0; i < extra; i++) {
                net.minecraft.world.level.block.entity.BrewingStandBlockEntity.serverTick(level, stand.getBlockPos(), state, stand);
            }
        }
    }

    /**
     * A sealed doorway turns back creatures of the page's noun: any within 2 blocks of the door are pushed away from it.
     * Public for tests.
     */
    public static int turnBack(ServerLevel level, WrittenPlace place, Grammar.Parsed p) {
        if (p.creature().isEmpty() && p.creature2().isEmpty()) return 0;
        net.minecraft.world.phys.Vec3 door = net.minecraft.world.phys.Vec3.atCenterOf(place.blockPos());
        int n = 0;
        for (net.minecraft.world.entity.Mob e : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
            new AABB(place.blockPos()).inflate(2), e -> e.isAlive() && Effects.aims(p, e))) {
            net.minecraft.world.phys.Vec3 away = e.position().subtract(door).multiply(1, 0, 1);
            if (away.lengthSqr() < 1.0E-4) away = new net.minecraft.world.phys.Vec3(place.direction().getStepX(), 0, place.direction().getStepZ());
            away = away.normalize().scale(0.6);
            e.setDeltaMovement(away.x, Math.max(e.getDeltaMovement().y, 0.1), away.z);
            e.hurtMarked = true;
            e.getNavigation().stop();
            n++;
        }
        return n;
    }

    /** Puts an effect on every hostile in reach that the sentence aims at. */
    private static void curse(ServerLevel level, AABB box, BlockPos c, double r2, Grammar.Parsed p,
                              net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box,
            e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)) <= r2)) {
            if (Effects.aims(p, e)) e.addEffect(new MobEffectInstance(effect, BUFF_TICKS, 0, true, true));
        }
    }

    private static void buff(ServerLevel level, AABB box, BlockPos c, double r2, Grammar.Parsed p,
                             net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        for (Player pl : level.getEntitiesOfClass(Player.class, box, e -> e.isAlive() && e.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c)) <= r2)) {
            pl.addEffect(new MobEffectInstance(effect, BUFF_TICKS, 0, true, true));
        }
    }

    /** True when a live Mend place reaches this spot (natural hostile spawns fail there). */
    public static boolean warded(ServerLevel level, BlockPos pos) {
        ChunkPos center = ChunkPos.containing(pos);
        long now = level.getGameTime();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(center.x() + dx, center.z() + dz);
                if (chunk == null) continue;
                for (WrittenPlace place : places(chunk)) {
                    if (now >= place.expires()) continue;
                    Grammar.Parsed p = place.parse();
                    if (!p.ok() || !"mend".equals(verb(p))) continue;
                    double r = Tables.place(p.tier()).radius();
                    if (place.blockPos().relative(place.direction()).distSqr(pos) <= r * r) return true;
                }
            }
        }
        return false;
    }

    private static void onSpawnCheck(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != EntitySpawnReason.NATURAL || !(event.getEntity() instanceof Enemy)) return;
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (warded(level, event.getEntity().blockPosition())) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }
}
