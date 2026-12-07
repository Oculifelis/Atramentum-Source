package com.oculifelis.atramentum.grammar;

import com.fundamentum.creature.CreatureTypes;
import com.fundamentum.damage.Elements;
import com.fundamentum.damage.SharedDamage;
import com.oculifelis.atramentum.item.CodexItem;
import com.oculifelis.atramentum.item.ModItems;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.trace.Rooms;
import net.minecraft.tags.DamageTypeTags;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotResult;

/**
 * What each sentence does. Effect ids (the grammar table's {@code effect} field) and the stats each reads:
 * strike (damage, ignite_s, slow_ticks, knockback), burn (chance, seconds), mend_still (interval_s, hearts),
 * mend_kill (hearts), grow_crops (chance), grow_twins (chance), grow_any (chance), lift (reduce, damage, radius),
 * hasten (fire_rate, speed), break (speed, instant_tag), echo (chance, delay_ticks, fraction), silence (reach),
 * watch (radius), wither (seconds, amplifier), soar (jump), gaze (radius, seconds), hush (chance), keep_drops (chance),
 * keep_death (slots), ward_projectile (reduce), ward_knock (resist), tide (swim, oxygen, damage), bind (xp),
 * bind_kill (xp), steep (longer), rally (seconds, speed_s, hearts, damage, radius), warm (regen_s), warm_hit (fire_s, below),
 * sate (saturation), toll (slow_s).
 * A sentence with a {@code home} stat above 0 works only while the wearer is at one of their own lived-in rooms:
 * inside it when {@code home_radius} is 0, else within that many blocks of its heart.
 * A sentence with a noun only acts on creatures of the noun's type. An adjective names a Fundamentum element: Strike's
 * bonus lands as a separate hit of that element, Lift's landing shockwave uses it, and a Rally kill bursts with it.
 */
public final class Effects {
    private Effects() {}

    private static final Map<UUID, long[]> STILL = new HashMap<>();
    /** Players a Warm sentence saw in powder snow at the last check. */
    private static final java.util.Set<UUID> IN_SNOW = new java.util.HashSet<>();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, Atramentum.ID);
    /** Hotbar items Keep held back on death, given back on respawn. Copied to the new player on death. */
    public static final Supplier<AttachmentType<List<ItemStack>>> KEPT = ATTACHMENTS.register("kept",
        () -> AttachmentType.<List<ItemStack>>builder(() -> new ArrayList<>())
            .serialize(ItemStack.OPTIONAL_CODEC.listOf().<List<ItemStack>>xmap(ArrayList::new, l -> l).fieldOf("items"), l -> !l.isEmpty())
            .copyOnDeath().build());

    public static void init(IEventBus bus) {
        ATTACHMENTS.register(bus);
        NeoForge.EVENT_BUS.addListener(Effects::onKnockback);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Effects::onPlayerDeath);
        NeoForge.EVENT_BUS.addListener(Effects::onRespawn);
        NeoForge.EVENT_BUS.addListener(Effects::onDamage);
        NeoForge.EVENT_BUS.addListener(Effects::onDeath);
        NeoForge.EVENT_BUS.addListener(Effects::onDrops);
        NeoForge.EVENT_BUS.addListener(Effects::onBaby);
        NeoForge.EVENT_BUS.addListener(Effects::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(Effects::onServerTick);
        NeoForge.EVENT_BUS.addListener(Effects::onDamagePost);
        NeoForge.EVENT_BUS.addListener(Effects::onFall);
        NeoForge.EVENT_BUS.addListener(Effects::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(Effects::onChangeTarget);
        NeoForge.EVENT_BUS.addListener(Effects::onGameEvent);
        NeoForge.EVENT_BUS.addListener(Effects::onLogout);
        NeoForge.EVENT_BUS.addListener(Effects::onServerStopped);
        NeoForge.EVENT_BUS.addListener(Effects::onXp);
        NeoForge.EVENT_BUS.addListener(Effects::onXpDrop);
        NeoForge.EVENT_BUS.addListener(Effects::onDrink);
    }

    /** Rounds a scaled amount, with the fraction as the chance of one more. */
    private static int scaled(Player player, double amount) {
        int whole = (int) Math.floor(amount);
        return whole + (player.getRandom().nextDouble() < amount - whole ? 1 : 0);
    }

    /** Bind: every gain of experience is {@code xp} larger. */
    private static void onXp(PlayerXpEvent.XpChange event) {
        if (event.getAmount() <= 0 || event.getEntity().level().isClientSide()) return;
        Grammar.Parsed p = sentence(event.getEntity());
        if (p == null || !"bind".equals(p.effect())) return;
        event.setAmount(scaled(event.getEntity(), event.getAmount() * (1 + p.stat("xp"))));
    }

    /** Bind with a noun: killing that creature type drops {@code xp} more experience. */
    private static void onXpDrop(LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        if (player == null || event.getDroppedExperience() <= 0) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"bind_kill".equals(p.effect()) || !aims(p, event.getEntity())) return;
        event.setDroppedExperience(scaled(player, event.getDroppedExperience() * (1 + p.stat("xp"))));
    }

    /** Steep: the good effects of a drunk potion last {@code longer} more. Public so tests can call it. */
    public static void steep(LivingEntity drinker, ItemStack potion) {
        Grammar.Parsed p = sentence(drinker);
        if (p == null || !"steep".equals(p.effect())) return;
        PotionContents contents = potion.get(DataComponents.POTION_CONTENTS);
        if (contents == null) return;
        float scale = potion.getOrDefault(DataComponents.POTION_DURATION_SCALE, 1.0F);
        for (MobEffectInstance drunk : contents.getAllEffects()) {
            if (!drunk.getEffect().value().isBeneficial() || drunk.getEffect().value().isInstantaneous()) continue;
            MobEffectInstance now = drinker.getEffect(drunk.getEffect());
            if (now == null || now.isInfiniteDuration()) continue;
            int ticks = (int) (drunk.getDuration() * scale * (1 + p.stat("longer")));
            if (ticks <= now.getDuration()) continue;
            drinker.addEffect(new MobEffectInstance(drunk.getEffect(), ticks, now.getAmplifier(), now.isAmbient(),
                now.isVisible(), now.showIcon()));
        }
    }

    private static void onDrink(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity().level().isClientSide()) return;
        if (event.getEntity() instanceof Player player && event.getItem().has(DataComponents.FOOD)) sate(player);
        if (!event.getItem().has(DataComponents.POTION_CONTENTS)) return;
        steep(event.getEntity(), event.getItem());
    }

    /** Sate: finishing a food adds {@code saturation}, never above the food bar. Public so tests can call it. */
    public static void sate(Player player) {
        Grammar.Parsed p = sentence(player);
        if (p == null || !"sate".equals(p.effect()) || p.stat("saturation") <= 0) return;
        net.minecraft.world.food.FoodData food = player.getFoodData();
        food.setSaturation(Math.min(food.getFoodLevel(), food.getSaturationLevel() + (float) p.stat("saturation")));
    }

    /** Warm with a noun: a hit sets the target alight for {@code fire_s} where the biome is colder than {@code below}. */
    public static void warmHit(Player player, LivingEntity target, Grammar.Parsed p) {
        if (!aims(p, target) || p.stat("fire_s") <= 0) return;
        double below = p.stat("below") > 0 ? p.stat("below") : 0.15;
        if (player.level().getBiome(target.blockPosition()).value().getBaseTemperature() >= below) return;
        target.igniteForSeconds((float) p.stat("fire_s"));
    }

    /** Warm: no freezing in powder snow, and Regeneration for {@code regen_s} on stepping out of it. Public for tests. */
    public static void warm(Player player, Grammar.Parsed p) {
        boolean inSnow = player.level().getBlockState(player.blockPosition()).is(net.minecraft.world.level.block.Blocks.POWDER_SNOW);
        if (inSnow) {
            player.setTicksFrozen(0);
            IN_SNOW.add(player.getUUID());
            return;
        }
        if (!IN_SNOW.remove(player.getUUID())) return;
        int ticks = (int) (p.stat("regen_s") * 20);
        if (ticks > 0) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, ticks, 0, true, true));
    }

    /**
     * Rally: a kill (of a hostile, or with a noun of that creature type) gives Strength for {@code seconds} (and Speed for {@code speed_s}) and heals {@code hearts}; with an
     * element, the kill bursts with it, {@code damage} to every other hostile within {@code radius}. Public for tests.
     */
    public static void rally(ServerLevel level, Player player, LivingEntity dead, Grammar.Parsed p) {
        if (!aims(p, dead) || p.creature().isEmpty() && !(dead instanceof Enemy)) return;
        int ticks = (int) (p.stat("seconds") * 20);
        if (ticks > 0) player.addEffect(new MobEffectInstance(MobEffects.STRENGTH, ticks, 0, true, true));
        int speed = (int) (p.stat("speed_s") * 20);
        if (speed > 0) player.addEffect(new MobEffectInstance(MobEffects.SPEED, speed, 0, true, true));
        if (p.stat("hearts") > 0) player.heal((float) (p.stat("hearts") * 2));
        Elements.Element element = element(p);
        if (element == null || p.stat("damage") <= 0) return;
        double r = Math.max(1, p.stat("radius"));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(r),
            e -> e != dead && e != player && e instanceof Enemy && e.isAlive() && e.distanceToSqr(dead) <= r * r)) {
            elementHit(level, e, element, (float) p.stat("damage"), player);
        }
    }

    /** A melee hit to be dealt again later (Echo). */
    private record Echo(ServerLevel level, UUID target, UUID by, float amount, long due) {}

    private static final List<Echo> ECHOES = new ArrayList<>();

    /** Set while Atramentum deals its own element hit, so that hit does not trigger another. */
    private static final ThreadLocal<Boolean> DEALING = ThreadLocal.withInitial(() -> false);

    /** The element a sentence names, or null. */
    public static Elements.Element element(Grammar.Parsed p) {
        if (p == null) return null;
        String id = p.element();
        if (id.isEmpty()) return null;
        Identifier key = Identifier.tryParse(id.contains(":") ? id : "fundamentum:" + id);
        return key == null ? null : Elements.get(key);
    }

    /** Deals {@code amount} of an element's damage to a target, ignoring hurt cooldown, plus the element's side effect. */
    public static void elementHit(ServerLevel level, LivingEntity target, Elements.Element element, float amount, Entity by) {
        if (amount <= 0 || element == null || DEALING.get()) return;
        DEALING.set(true);
        try {
            DamageSource source = SharedDamage.source(level, SharedDamage.of(element), by, by);
            target.invulnerableTime = 0;
            target.hurtServer(level, source, amount);
            if (element.isA(Elements.FIRE)) target.igniteForSeconds(3);
            if (element.isA(Elements.ICE)) target.setTicksFrozen(Math.max(target.getTicksFrozen(), 160));
        } finally {
            DEALING.set(false);
        }
    }

    /** The sentence the entity's worn Codex says, or null. */
    public static Grammar.Parsed sentence(LivingEntity entity) {
        if (entity == null) return null;
        ItemStack codex = CuriosApi.getCuriosInventory(entity)
            .flatMap(i -> i.findFirstCurio(ModItems.CODEX.get())).map(SlotResult::stack).orElse(ItemStack.EMPTY);
        if (codex.isEmpty()) return null;
        Grammar.Parsed p = CodexItem.sentence(codex);
        if (!p.ok()) return null;
        if (p.stat("home") > 0 && !(entity instanceof Player player && Rooms.atHome(player, p.stat("home_radius")))) return null;
        return p;
    }

    /** True when the sentence has no noun, or the target is of the noun's creature type. */
    public static boolean aims(Grammar.Parsed p, Entity target) {
        String creature = p.creature();
        String second = p.creature2();
        if (creature.isEmpty() && second.isEmpty()) return true;
        return !creature.isEmpty() && CreatureTypes.is(target, creature) || !second.isEmpty() && CreatureTypes.is(target, second);
    }

    /** Bonus melee damage a sentence adds against a target. Strike with no noun works through the attribute instead. */
    public static double bonusDamage(Grammar.Parsed p, Entity target) {
        if (p == null || !"strike".equals(p.effect()) || p.creature().isEmpty() || element(p) != null) return 0;
        return aims(p, target) ? p.stat("damage") : 0;
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player victim && event.getSource().is(DamageTypeTags.IS_PROJECTILE)) {
            Grammar.Parsed w = sentence(victim);
            Entity from = event.getSource().getEntity();
            if (w != null && "ward_projectile".equals(w.effect()) && (from == null || aims(w, from))) {
                event.setAmount((float) (event.getAmount() * Math.max(0, 1 - w.stat("reduce"))));
            }
        }
        if (!(event.getSource().getEntity() instanceof Player player) || event.getSource().getDirectEntity() != player) return;
        Grammar.Parsed p = sentence(player);
        if (p == null) return;
        if (DEALING.get()) return;
        LivingEntity target = event.getEntity();
        switch (p.effect()) {
            case "strike" -> {
                if (!aims(p, target)) return;
                if (element(p) == null) {
                    if (p.creature().isEmpty()) return;
                    event.setAmount((float) (event.getAmount() + p.stat("damage")));
                }
                if (p.stat("ignite_s") > 0) target.igniteForSeconds((float) p.stat("ignite_s"));
                if (p.stat("slow_ticks") > 0) target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) p.stat("slow_ticks"), 0));
                if (p.stat("knockback") > 0) {
                    target.knockback(p.stat("knockback"), player.getX() - target.getX(), player.getZ() - target.getZ(), player.damageSources().playerAttack(player), 0.0F);
                }
            }
            case "burn" -> {
                if (!aims(p, target)) return;
                double chance = p.stat("chance");
                if (chance >= 1 || player.getRandom().nextDouble() < chance) target.igniteForSeconds((float) p.stat("seconds"));
            }
            case "tide" -> {
                if (p.creature().isEmpty() || !aims(p, target) || !player.isInWaterOrRain()) return;
                event.setAmount((float) (event.getAmount() + p.stat("damage")));
            }
            case "wither" -> {
                if (!aims(p, target)) return;
                target.addEffect(new MobEffectInstance(MobEffects.WITHER, (int) (p.stat("seconds") * 20), (int) p.stat("amplifier")));
            }
            case "toll" -> {
                if (!aims(p, target) || p.stat("slow_s") <= 0) return;
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, (int) (p.stat("slow_s") * 20), 0));
            }
            case "warm_hit" -> warmHit(player, target, p);
            default -> {}
        }
    }

    /** Strike with an adjective: the bonus lands after the melee hit, as its own hit of the adjective's element. */
    private static void onDamagePost(LivingDamageEvent.Post event) {
        if (DEALING.get()) return;
        if (!(event.getSource().getEntity() instanceof Player player) || event.getSource().getDirectEntity() != player) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        Grammar.Parsed p = sentence(player);
        if (p != null && "echo".equals(p.effect())) {
            echo(level, player, event.getEntity(), event.getInflictedDamage(), p);
            return;
        }
        if (p == null || !"strike".equals(p.effect())) return;
        Elements.Element element = element(p);
        LivingEntity target = event.getEntity();
        if (element == null || !aims(p, target) || !target.isAlive()) return;
        elementHit(level, target, element, (float) p.stat("damage"), player);
    }

    /** Lift: less fall damage; with an element, a hard landing sends out a shockwave of it. */
    private static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"lift".equals(p.effect())) return;
        event.setDamageMultiplier((float) (event.getDamageMultiplier() * Math.max(0, 1 - p.stat("reduce"))));
        Elements.Element element = element(p);
        if (element == null || event.getDistance() <= 3 || !(player.level() instanceof ServerLevel level)) return;
        double r = Math.max(1, p.stat("radius"));
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(r), e -> e != player && e.isAlive())) {
            if (aims(p, e)) elementHit(level, e, element, (float) p.stat("damage"), player);
        }
    }

    /** Break: faster mining; blocks in {@code instant_tag} break at once. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Grammar.Parsed p = sentence(event.getEntity());
        if (p == null || !"break".equals(p.effect())) return;
        String tag = p.str("instant_tag");
        if (!tag.isEmpty()) {
            Identifier id = Identifier.tryParse(tag.startsWith("#") ? tag.substring(1) : tag);
            if (id != null && event.getState().is(TagKey.create(Registries.BLOCK, id))) {
                event.setNewSpeed(Float.MAX_VALUE / 4);
                return;
            }
        }
        double speed = p.stat("speed");
        if (speed > 0) event.setNewSpeed((float) (event.getNewSpeed() * speed));
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player)) return;
        Grammar.Parsed p = sentence(player);
        if (p != null && "rally".equals(p.effect()) && player.level() instanceof ServerLevel level) {
            rally(level, player, event.getEntity(), p);
            return;
        }
        if (p == null || !"mend_kill".equals(p.effect()) || !aims(p, event.getEntity())) return;
        player.heal((float) (p.stat("hearts") * 2));
    }

    /** Keep: by chance, drops go straight into the wearer's inventory. What does not fit stays on the ground. */
    public static void keep(Player player, Grammar.Parsed p, List<ItemEntity> drops) {
        double chance = p.stat("chance");
        if (chance < 1 && player.getRandom().nextDouble() >= chance) return;
        drops.removeIf(drop -> {
            ItemStack stack = drop.getItem().copy();
            player.getInventory().add(stack);
            if (stack.isEmpty()) return true;
            drop.setItem(stack);
            return false;
        });
    }

    /** Ward: less knockback, from creatures the sentence aims at. */
    private static void onKnockback(LivingKnockBackEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"ward_knock".equals(p.effect())) return;
        Entity from = player.getLastHurtByMob();
        if (from != null && !aims(p, from)) return;
        event.setStrength((float) (event.getStrength() * Math.max(0, 1 - p.stat("resist"))));
    }

    /** Keep on death: the first {@code slots} hotbar slots are held back and given back on respawn. */
    private static void onPlayerDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer player)) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"keep_death".equals(p.effect())) return;
        int slots = Math.min(9, (int) p.stat("slots"));
        List<ItemStack> kept = new ArrayList<>(player.getData(KEPT));
        for (int i = 0; i < slots; i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            kept.add(stack.copy());
            player.getInventory().setItem(i, ItemStack.EMPTY);
        }
        player.setData(KEPT, kept);
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        Player player = event.getEntity();
        List<ItemStack> kept = player.getData(KEPT);
        if (kept.isEmpty()) return;
        for (ItemStack stack : kept) {
            ItemStack give = stack.copy();
            player.getInventory().add(give);
            if (!give.isEmpty()) player.drop(give, false);
        }
        player.setData(KEPT, new ArrayList<>());
    }

    private static void onDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof Player player)) return;
        Grammar.Parsed p = sentence(player);
        if (p != null && "keep_drops".equals(p.effect())) {
            if (!aims(p, event.getEntity())) return;
            List<ItemEntity> drops = new ArrayList<>(event.getDrops());
            keep(player, p, drops);
            event.getDrops().retainAll(drops);
            return;
        }
        if (p == null || !"grow_any".equals(p.effect()) || event.getEntity() instanceof Animal) return;
        if (!aims(p, event.getEntity()) || player.getRandom().nextDouble() >= p.stat("chance")) return;
        List<ItemEntity> extra = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            extra.add(new ItemEntity(drop.level(), drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy()));
        }
        event.getDrops().addAll(extra);
    }

    private static void onBaby(BabyEntitySpawnEvent event) {
        Player player = event.getCausedByPlayer();
        AgeableMob child = event.getChild();
        if (player == null || child == null || !(event.getParentA() instanceof Animal a) || !(event.getParentB() instanceof AgeableMob b)) return;
        if (!(a.level() instanceof ServerLevel level)) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !("grow_twins".equals(p.effect()) || "grow_any".equals(p.effect())) || !aims(p, a)) return;
        if (player.getRandom().nextDouble() >= p.stat("chance")) return;
        AgeableMob twin = a.getBreedOffspring(level, b);
        if (twin == null) return;
        twin.setBaby(true);
        twin.copyPosition(a);
        level.addFreshEntity(twin);
    }

    private static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player)) return;
        Grammar.Parsed k = sentence(player);
        if (k != null && "keep_drops".equals(k.effect())) {
            keep(player, k, event.getDrops());
            return;
        }
        BlockState state = event.getState();
        if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMaxAge(state) || event.getDrops().isEmpty()) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"grow_crops".equals(p.effect()) || player.getRandom().nextDouble() >= p.stat("chance")) return;
        List<ItemEntity> drops = event.getDrops();
        ItemEntity pick = drops.get(player.getRandom().nextInt(drops.size()));
        ItemStack one = pick.getItem().copyWithCount(1);
        drops.add(new ItemEntity(event.getLevel(), pick.getX(), pick.getY(), pick.getZ(), one));
    }

    /** Echo: by chance, a melee hit lands again {@code delay_ticks} later for {@code fraction} of its damage. */
    public static void echo(ServerLevel level, Player player, LivingEntity target, float amount, Grammar.Parsed p) {
        if (amount <= 0 || !aims(p, target)) return;
        double chance = p.stat("chance");
        if (chance < 1 && player.getRandom().nextDouble() >= chance) return;
        double fraction = p.stat("fraction") > 0 ? p.stat("fraction") : 0.5;
        long delay = p.stat("delay_ticks") > 0 ? (long) p.stat("delay_ticks") : 8;
        ECHOES.add(new Echo(level, target.getUUID(), player.getUUID(), (float) (amount * fraction),
            level.getServer().getTickCount() + delay));
    }

    /** Echoes waiting to land (tests read this). */
    public static int pendingEchoes() {
        return ECHOES.size();
    }

    private static void landEchoes(long tick) {
        if (ECHOES.isEmpty()) return;
        List<Echo> due = new ArrayList<>();
        ECHOES.removeIf(e -> {
            if (e.due() > tick) return false;
            due.add(e);
            return true;
        });
        for (Echo e : due) {
            if (!(e.level().getEntity(e.target()) instanceof LivingEntity target) || !target.isAlive()) continue;
            Entity by = e.level().getEntity(e.by());
            DEALING.set(true);
            try {
                target.invulnerableTime = 0;
                DamageSource source = by instanceof Player pl ? e.level().damageSources().playerAttack(pl)
                    : e.level().damageSources().magic();
                target.hurtServer(e.level(), source, e.amount());
            } finally {
                DEALING.set(false);
            }
        }
    }

    /** Silence: mobs farther than {@code reach} cannot pick the wearer as a target, unless the wearer hurt them. */
    private static void onChangeTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewAboutToBeSetTarget() instanceof Player player)) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"silence".equals(p.effect())) return;
        LivingEntity mob = event.getEntity();
        if (!aims(p, mob) || mob.getLastHurtByMob() == player) return;
        double reach = p.stat("reach");
        if (mob.distanceToSqr(player) > reach * reach) event.setCanceled(true);
    }

    /** Hush: by chance, the wearer's own vibrations never reach sculk. */
    private static void onGameEvent(VanillaGameEvent event) {
        if (!(event.getCause() instanceof Player player) || player.level().isClientSide()) return;
        Grammar.Parsed p = sentence(player);
        if (p == null || !"hush".equals(p.effect())) return;
        double chance = p.stat("chance");
        if (chance >= 1 || player.getRandom().nextDouble() < chance) event.setCanceled(true);
    }

    /** Hostiles in {@code radius} of a player that a sentence aims at. */
    private static List<LivingEntity> hostiles(Player player, Grammar.Parsed p, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
            e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= radius * radius && aims(p, e));
    }

    /** Watch, Gaze and Soar, run every 10 ticks. */
    public static void aura(Player player, Grammar.Parsed p, long tick) {
        switch (p.effect()) {
            case "potion" -> {
                if (tick % 20 != 0) return;
                net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT
                    .get(net.minecraft.resources.Identifier.parse(p.str("effect")))
                    .ifPresent(h -> player.addEffect(new MobEffectInstance(h, 60, 0, true, false, true)));
            }
            case "watch" -> {
                if (tick % 20 != 0) return;
                for (LivingEntity e : hostiles(player, p, p.stat("radius"))) {
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false));
                }
            }
            case "gaze" -> {
                if (tick % 40 != 0) return;
                int ticks = (int) ((p.stat("seconds") > 0 ? p.stat("seconds") : 3) * 20);
                for (LivingEntity e : hostiles(player, p, p.stat("radius"))) {
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0, true, true));
                }
            }
            case "warm" -> warm(player, p);
            case "soar" -> {
                player.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 30, (int) p.stat("jump"), true, false));
                if (player.isShiftKeyDown() && !player.onGround() && player.getDeltaMovement().y < 0) {
                    player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 15, 0, true, false));
                }
            }
            default -> {}
        }
    }

    private static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        STILL.remove(event.getEntity().getUUID());
        IN_SNOW.remove(event.getEntity().getUUID());
    }

    /** Pending echoes hold their level and a due tick of this server; a new world starts with none. */
    private static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        ECHOES.clear();
        STILL.clear();
        IN_SNOW.clear();
    }

    /** Echoes land every tick; Mend and the auras run every 10 ticks. */
    private static void onServerTick(ServerTickEvent.Post event) {
        long tick = event.getServer().getTickCount();
        landEchoes(tick);
        if (tick % 10 != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Grammar.Parsed p = sentence(player);
            if (p != null) aura(player, p, tick);
            if (p == null || !"mend_still".equals(p.effect())) {
                STILL.remove(player.getUUID());
                continue;
            }
            long pos = player.blockPosition().asLong();
            long[] s = STILL.computeIfAbsent(player.getUUID(), u -> new long[] {pos, tick, tick});
            if (s[0] != pos) {
                s[0] = pos;
                s[1] = tick;
                s[2] = tick;
                continue;
            }
            long interval = (long) (p.stat("interval_s") * 20);
            if (tick - s[1] >= 40 && tick - s[2] >= interval && player.getHealth() < player.getMaxHealth()) {
                player.heal((float) (p.stat("hearts") * 2));
                s[2] = tick;
            }
        }
    }
}
