package com.oculifelis.atramentum.trace;

import com.oculifelis.atramentum.data.Tables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.stats.Stat;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.StatAwardEvent;
import net.neoforged.neoforge.event.brewing.PlayerBrewedPotionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEnchantItemEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;

/**
 * Turns game events into traces through the {@code sources} table. Event names: {@code mob_death} (first source whose
 * entity tag matches), {@code melee_kill} (a player's own hit killed it), {@code slept}, {@code crop_harvest} (a fully
 * grown crop, optional block tag), {@code fire_burn} (a block burnt away, from the fire mixin), {@code lightning} (where a
 * bolt lands), {@code explosion} (at its centre), {@code damage} (a living thing took damage of {@code damage_tag}; with
 * {@code entity_tag} the victim must match), {@code block_break} (a player broke a block, optional block tag),
 * {@code trade} (a player traded with a villager or wandering trader) and {@code fish} (a player reeled in a catch, written
 * at the hook), {@code enchant} (a player enchanted an item at a table), {@code brew} (a player took a brewed potion
 * out of a stand) and {@code stat} (a player was awarded the statistic in {@code stat}, as {@code type/value}; any
 * vanilla or mod statistic works, such as {@code minecraft:custom/minecraft:raid_win}). The last three write at the
 * player. A filter starting with {@code #} is a tag,
 * otherwise an id. A source with {@code moon: true} writes only while a Fundamentum moon is up. The death of anything in
 * {@code #fundamentum:creature/boss} also writes every matching row of the {@code scars} table, in scar ink.
 */
public final class TraceSources {
    private TraceSources() {}

    /** Fundamentum's boss creature tag: deaths of these leave scars. */
    public static final TagKey<EntityType<?>> BOSS =
        TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath("fundamentum", "creature/boss"));

    /** False for a moon-only source while no moon is up. */
    private static boolean live(ServerLevel level, Tables.Source s) {
        return !s.moon() || Traces.moonUp(level);
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(TraceSources::onDeath);
        NeoForge.EVENT_BUS.addListener(TraceSources::onSleepFinished);
        NeoForge.EVENT_BUS.addListener(TraceSources::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(TraceSources::onJoin);
        NeoForge.EVENT_BUS.addListener(TraceSources::onDetonate);
        NeoForge.EVENT_BUS.addListener(TraceSources::onDamage);
        NeoForge.EVENT_BUS.addListener(TraceSources::onBreak);
        NeoForge.EVENT_BUS.addListener(TraceSources::onTrade);
        NeoForge.EVENT_BUS.addListener(TraceSources::onFish);
        NeoForge.EVENT_BUS.addListener(TraceSources::onEnchant);
        NeoForge.EVENT_BUS.addListener(TraceSources::onBrew);
        NeoForge.EVENT_BUS.addListener(TraceSources::onStat);
    }

    private static void onEnchant(PlayerEnchantItemEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            fire(level, event.getEntity().blockPosition(), "enchant", null, null);
        }
    }

    private static void onBrew(PlayerBrewedPotionEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            fire(level, event.getEntity().blockPosition(), "brew", null, null);
        }
    }

    /** The stat sources, cached per load of the sources table (stats are awarded every tick, so this stays cheap). */
    private static Object statsFor;
    private static java.util.List<Tables.Source> statSources = java.util.List.of();

    private static void onStat(StatAwardEvent event) {
        if (event.getValue() <= 0 || !(event.getEntity().level() instanceof ServerLevel level)) return;
        Object table = Tables.SOURCES.entries();
        if (table != statsFor) {
            statSources = Tables.sources("stat");
            statsFor = table;
        }
        if (statSources.isEmpty()) return;
        String id = statId(event.getStat());
        for (Tables.Source s : statSources) {
            if (live(level, s) && id.equals(s.stat())) Traces.write(level, event.getEntity().blockPosition(), s.kind().toString());
        }
    }

    /** The statistic as {@code type/value}, such as {@code minecraft:custom/minecraft:raid_win}. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static String statId(Stat<?> stat) {
        Identifier type = BuiltInRegistries.STAT_TYPE.getKey(stat.getType());
        Identifier value = ((net.minecraft.core.Registry) stat.getType().getRegistry()).getKey(stat.getValue());
        return type + "/" + value;
    }

    /** Writes every {@code stat} source that names this statistic. Public so tests can call it. */
    public static void stat(ServerLevel level, Player player, Stat<?> stat) {
        String id = statId(stat);
        for (Tables.Source s : Tables.sources("stat")) {
            if (live(level, s) && id.equals(s.stat())) Traces.write(level, player.blockPosition(), s.kind().toString());
        }
    }

    private static void onFish(ItemFishedEvent event) {
        if (event.getDrops().isEmpty() || !(event.getEntity().level() instanceof ServerLevel level)) return;
        fire(level, event.getHookEntity().blockPosition(), "fish", event.getEntity(), null);
    }

    /** Writes every source of an event whose filters pass; {@code entity} and {@code state} may be null. */
    public static void fire(ServerLevel level, BlockPos pos, String event, Entity entity, BlockState state) {
        for (Tables.Source s : Tables.sources(event)) {
            if (!live(level, s)) continue;
            if (entity != null && !entityMatches(entity, s.entityTag())) continue;
            if (state != null && !blockMatches(state, s.blockTag())) continue;
            write(level, pos, s);
        }
    }

    /** Writes a source's kind, with the source's own weight and cap when it sets them. */
    public static void write(ServerLevel level, BlockPos pos, Tables.Source s) {
        Tables.Kind k = Tables.kind(s.kind().toString());
        if (k == null) return;
        if (s.weight() <= 0 && s.cap() <= 0) {
            Traces.write(level, pos, s.kind().toString());
            return;
        }
        double w = s.weight() > 0 ? s.weight() : k.weight();
        double cap = s.cap() > 0 ? s.cap() : k.dailyCap();
        Traces.write(level, pos, s.kind().toString(), w, cap, TraceStore.BLACK);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof LightningBolt bolt)) return;
        if (event.getLevel() instanceof ServerLevel level) fire(level, bolt.blockPosition(), "lightning", null, null);
    }

    private static void onDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            fire(level, BlockPos.containing(event.getExplosion().center()), "explosion", null, null);
        }
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || event.getInflictedDamage() <= 0) return;
        damage(level, event.getEntity(), event.getSource());
    }

    /** Writes the traces of one hurt. Public so tests can call it. */
    public static void damage(ServerLevel level, LivingEntity hurt, DamageSource source) {
        for (Tables.Source s : Tables.sources("damage")) {
            if (!live(level, s)) continue;
            if (!damageMatches(source, s.damageTag())) continue;
            if (!entityMatches(hurt, s.entityTag())) continue;
            Traces.write(level, hurt.blockPosition(), s.kind().toString());
        }
    }

    private static void onBreak(BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && !event.getPlayer().isCreative()) {
            fire(level, event.getPos(), "block_break", null, event.getState());
        }
    }

    private static void onTrade(TradeWithVillagerEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            fire(level, event.getAbstractVillager().blockPosition(), "trade", null, null);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) return;
        mobDeath(level, dead, event.getSource());
    }

    /** Writes the traces of one death. Public so tests can call it without a real kill. */
    public static void mobDeath(ServerLevel level, LivingEntity dead, DamageSource source) {
        BlockPos pos = dead.blockPosition();
        if (dead.getType().builtInRegistryHolder().is(BOSS)) {
            for (Tables.Scar scar : Tables.scars()) {
                if (!entityMatches(dead, scar.entity())) continue;
                String kind = scar.kind().toString();
                Tables.Kind k = Tables.kind(kind);
                if (k != null) Traces.write(level, pos, kind, k.weight(), k.weight(), TraceStore.SCAR);
            }
        }
        for (Tables.Source s : Tables.sources("mob_death")) {
            if (!live(level, s)) continue;
            if (entityMatches(dead, s.entityTag())) {
                Traces.write(level, pos, s.kind().toString());
                break;
            }
        }
        if (isPlayerMelee(source)) {
            for (Tables.Source s : Tables.sources("melee_kill")) {
                if (live(level, s) && entityMatches(dead, s.entityTag())) Traces.write(level, pos, s.kind().toString());
            }
        }
    }

    /** A hit made by a player's own hand or held weapon (not an arrow or other projectile). */
    public static boolean isPlayerMelee(DamageSource source) {
        return source.getEntity() instanceof Player && source.getDirectEntity() == source.getEntity();
    }

    private static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            if (!player.isSleeping()) continue;
            BlockPos bed = player.getSleepingPos().orElse(player.blockPosition());
            for (Tables.Source s : Tables.sources("slept")) if (live(level, s)) Traces.write(level, bed, s.kind().toString());
        }
    }

    private static void onBlockDrops(BlockDropsEvent event) {
        ServerLevel level = event.getLevel();
        if (isGrownCrop(event.getState())) {
            for (Tables.Source s : Tables.sources("crop_harvest")) {
                if (live(level, s) && blockMatches(event.getState(), s.blockTag())) Traces.write(level, event.getPos(), s.kind().toString());
            }
        }
    }

    /** Called by the fire mixin when fire burns a block away. */
    public static void fireBurn(ServerLevel level, BlockPos pos, BlockState burnt) {
        for (Tables.Source s : Tables.sources("fire_burn")) {
            if (live(level, s) && blockMatches(burnt, s.blockTag())) Traces.write(level, pos, s.kind().toString());
        }
    }

    public static boolean isGrownCrop(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    public static boolean entityMatches(Entity entity, String tag) {
        if (tag == null || tag.isEmpty()) return true;
        boolean isTag = tag.startsWith("#");
        Identifier id = Identifier.tryParse(isTag ? tag.substring(1) : tag);
        if (id == null) return false;
        if (!isTag) return id.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        return entity.getType().builtInRegistryHolder().is(TagKey.create(Registries.ENTITY_TYPE, id));
    }

    private static boolean blockMatches(BlockState state, String tag) {
        if (tag == null || tag.isEmpty()) return true;
        boolean isTag = tag.startsWith("#");
        Identifier id = Identifier.tryParse(isTag ? tag.substring(1) : tag);
        if (id == null) return false;
        if (!isTag) return id.equals(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        return state.is(TagKey.<Block>create(Registries.BLOCK, id));
    }

    private static boolean damageMatches(DamageSource source, String tag) {
        if (tag == null || tag.isEmpty()) return true;
        boolean isTag = tag.startsWith("#");
        Identifier id = Identifier.tryParse(isTag ? tag.substring(1) : tag);
        if (id == null) return false;
        if (!isTag) return source.typeHolder().unwrapKey().map(k -> k.identifier().equals(id)).orElse(false);
        return source.is(TagKey.create(Registries.DAMAGE_TYPE, id));
    }
}
