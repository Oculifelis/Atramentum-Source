package com.oculifelis.atramentum.test;

import com.mojang.serialization.Codec;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.grammar.Effects;
import com.oculifelis.atramentum.grammar.Grammar;
import com.oculifelis.atramentum.item.CodexItem;
import com.oculifelis.atramentum.item.ModItems;
import com.oculifelis.atramentum.item.StylusItem;
import com.oculifelis.atramentum.item.VellumData;
import com.oculifelis.atramentum.place.WrittenPlace;
import com.oculifelis.atramentum.place.WrittenPlaces;
import com.oculifelis.atramentum.trace.Rooms;
import com.oculifelis.atramentum.trace.TraceSources;
import com.oculifelis.atramentum.trace.TraceStore;
import com.oculifelis.atramentum.trace.Traces;
import java.util.HashSet;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.trace.Ancient;
import java.util.Map;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The 0.1 GameTests from the numbers sheet, the 0.2 ones (adjectives, Written Places, Ink Fatigue) and the 0.3 ones
 * (moons and vermilion ink, scars, ancient traces, the rare verbs) and the 0.4 ones (Lararium rooms, run with the
 * built-in rooms pack switched on by the {@code atramentum.rooms} property).
 */
public final class AtramentumTests {
    private AtramentumTests() {}

    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
        DeferredRegister.create(Registries.TEST_FUNCTION, Atramentum.ID);

    private static final String UNDEAD = "atramentum:battle/undead";
    private static final String CLASH = "atramentum:clash";
    private static final String STORM = "atramentum:storm";
    private static final String FROST = "atramentum:frost";
    private static final String EMBER = "atramentum:ember";
    private static final String FALLS = "atramentum:falls";
    private static final String SLEPT = "atramentum:slept";
    private static final String MINING = "atramentum:mining";
    private static final String TIDE = "atramentum:tide";
    private static final String ABYSS = "atramentum:abyss";
    private static final String AQUATIC = "atramentum:battle/aquatic";
    private static final String ECHO = "atramentum:echo";
    private static final String SILENCE = "atramentum:silence";
    private static final String WATCH = "atramentum:watch";
    private static final String SCAR_WITHER = "atramentum:scar_wither";
    private static final String BIND = "atramentum:bind";
    private static final String STEEP = "atramentum:steep";
    private static final String RALLY = "atramentum:rally";
    private static final String SIEGE = "atramentum:siege";
    private static final String ILLAGER = "atramentum:battle/illager";
    private static final double EPS = 0.01;

    private static final String[] TESTS = {
        "melee_kill_writes_battle_and_clash", "daily_cap_holds", "half_life_halves", "scrape_lifts_strongest",
        "scrape_too_faint", "grammar_word_order", "weakest_page_sets_tier", "strike_undead_aims",
        "merge_conserves_totals", "save_round_trip",
        "adjective_order", "adjective_element", "place_three_pages", "place_ink_runs_out", "mend_place_wards",
        "place_scrape_fades", "lift_reduce_by_tier", "ink_fatigue_blocks_swap", "mining_writes_break",
        "moon_triples_in_vermilion", "echo_only_under_moon", "scar_never_fades", "ancient_seeds_once",
        "vermilion_page_keeps_ink", "silence_reach_by_tier", "watch_makes_hostiles_glow", "wither_by_tier",
        "ten_thousand_writes_fast",
        "room_wakes_once", "room_habit_by_form", "keep_ward_rows", "home_gate", "keep_drops_into_inventory",
        "fish_writes_tide", "sea_ancient_rows", "tide_by_tier", "break_abyss_underwater",
        "text_scale_field_skipped", "place_falls_off_broken_block",
        "enchant_writes_bind", "brew_writes_steep", "raid_win_writes_rally", "outpost_seeds_siege",
        "bind_steep_by_tier", "rally_by_tier",
        "w01_well_spends_charges", "w01_nib_halves", "w01_wet_place_decays",
        "w02_dried_lost_on_scrape", "w02_blotting_row",
        "w03_warm_parses",
        "w03_ash_ink_row",
        "w04_rubbing_rows",
        "w05_mordant_row",
        "w06_folio_row",
        "w07_etching_rows",
        "w08_shadow_ink_row",
        "w09_lens_row",
        "w10_lamp_surface",
        "w11_threshold_surface",
        "w12_waning_parses",
        "w13_catalog_row",
        "w14_fresco_surface",
        "w15_sate_parses",
        "w16_wipe_row",
        "w17_field_map_row",
        "w18_toll_parses",
        "w19_carbon_row",
        "w20_sepia_waterproof",
        "w21_whisper_surface",
        "w22_patch_row",
        "w23_storm_quill_row",
        "w24_tag_row",
        "w25_guestbook_row",
        "w26_concord_row",
        "w27_newmoon_phase",
        "w28_waning_sand",
        "w06_folio_two_nouns",
        "w06_folio_slot",
        "w06_stitch_op",
        "w28_dry_full_bind",
        "w03_ash_dates",
        "w20_sepia_underwater",
        "w11_threshold_cross",
        "w11_turn_back",
        "w03_verb_effects",
        "w27_threshold_weight"
    };

    public static void init(IEventBus bus) {
        FUNCTIONS.register(TESTS[0], () -> AtramentumTests::meleeKillWritesBattleAndClash);
        FUNCTIONS.register(TESTS[1], () -> AtramentumTests::dailyCapHolds);
        FUNCTIONS.register(TESTS[2], () -> AtramentumTests::halfLifeHalves);
        FUNCTIONS.register(TESTS[3], () -> AtramentumTests::scrapeLiftsStrongest);
        FUNCTIONS.register(TESTS[4], () -> AtramentumTests::scrapeTooFaint);
        FUNCTIONS.register(TESTS[5], () -> AtramentumTests::grammarWordOrder);
        FUNCTIONS.register(TESTS[6], () -> AtramentumTests::weakestPageSetsTier);
        FUNCTIONS.register(TESTS[7], () -> AtramentumTests::strikeUndeadAims);
        FUNCTIONS.register(TESTS[8], () -> AtramentumTests::mergeConservesTotals);
        FUNCTIONS.register(TESTS[9], () -> AtramentumTests::saveRoundTrip);
        FUNCTIONS.register(TESTS[10], () -> AtramentumTests::adjectiveOrder);
        FUNCTIONS.register(TESTS[11], () -> AtramentumTests::adjectiveElement);
        FUNCTIONS.register(TESTS[12], () -> AtramentumTests::placeThreePages);
        FUNCTIONS.register(TESTS[13], () -> AtramentumTests::placeInkRunsOut);
        FUNCTIONS.register(TESTS[14], () -> AtramentumTests::mendPlaceWards);
        FUNCTIONS.register(TESTS[15], () -> AtramentumTests::placeScrapeFades);
        FUNCTIONS.register(TESTS[16], () -> AtramentumTests::liftReduceByTier);
        FUNCTIONS.register(TESTS[17], () -> AtramentumTests::inkFatigueBlocksSwap);
        FUNCTIONS.register(TESTS[18], () -> AtramentumTests::miningWritesBreak);
        FUNCTIONS.register(TESTS[19], () -> AtramentumTests::moonTriplesInVermilion);
        FUNCTIONS.register(TESTS[20], () -> AtramentumTests::echoOnlyUnderMoon);
        FUNCTIONS.register(TESTS[21], () -> AtramentumTests::scarNeverFades);
        FUNCTIONS.register(TESTS[22], () -> AtramentumTests::ancientSeedsOnce);
        FUNCTIONS.register(TESTS[23], () -> AtramentumTests::vermilionPageKeepsInk);
        FUNCTIONS.register(TESTS[24], () -> AtramentumTests::silenceReachByTier);
        FUNCTIONS.register(TESTS[25], () -> AtramentumTests::watchMakesHostilesGlow);
        FUNCTIONS.register(TESTS[26], () -> AtramentumTests::witherByTier);
        FUNCTIONS.register(TESTS[27], () -> AtramentumTests::tenThousandWritesFast);
        FUNCTIONS.register(TESTS[28], () -> AtramentumTests::roomWakesOnce);
        FUNCTIONS.register(TESTS[29], () -> AtramentumTests::roomHabitByForm);
        FUNCTIONS.register(TESTS[30], () -> AtramentumTests::keepWardRows);
        FUNCTIONS.register(TESTS[31], () -> AtramentumTests::homeGate);
        FUNCTIONS.register(TESTS[32], () -> AtramentumTests::keepDropsIntoInventory);
        FUNCTIONS.register(TESTS[33], () -> AtramentumTests::fishWritesTide);
        FUNCTIONS.register(TESTS[34], () -> AtramentumTests::seaAncientRows);
        FUNCTIONS.register(TESTS[35], () -> AtramentumTests::tideByTier);
        FUNCTIONS.register(TESTS[36], () -> AtramentumTests::breakAbyssUnderwater);
        FUNCTIONS.register(TESTS[37], () -> AtramentumTests::textScaleFieldSkipped);
        FUNCTIONS.register(TESTS[38], () -> AtramentumTests::placeFallsOffBrokenBlock);
        FUNCTIONS.register(TESTS[39], () -> AtramentumTests::enchantWritesBind);
        FUNCTIONS.register(TESTS[40], () -> AtramentumTests::brewWritesSteep);
        FUNCTIONS.register(TESTS[41], () -> AtramentumTests::raidWinWritesRally);
        FUNCTIONS.register(TESTS[42], () -> AtramentumTests::outpostSeedsSiege);
        FUNCTIONS.register(TESTS[43], () -> AtramentumTests::bindSteepByTier);
        FUNCTIONS.register(TESTS[44], () -> AtramentumTests::rallyByTier);
        FUNCTIONS.register(TESTS[45], () -> AtramentumTests::w01WellSpendsCharges);
        FUNCTIONS.register(TESTS[46], () -> AtramentumTests::w01NibHalves);
        FUNCTIONS.register(TESTS[47], () -> AtramentumTests::w01WetPlaceDecays);
        FUNCTIONS.register(TESTS[48], () -> AtramentumTests::w02DriedLostOnScrape);
        FUNCTIONS.register(TESTS[49], () -> AtramentumTests::w02BlottingRow);
        FUNCTIONS.register(TESTS[50], () -> AtramentumTests::w03WarmParses);
        FUNCTIONS.register(TESTS[51], () -> AtramentumTests::w03AshInkRow);
        FUNCTIONS.register(TESTS[52], () -> AtramentumTests::w04RubbingRows);
        FUNCTIONS.register(TESTS[53], () -> AtramentumTests::w05MordantRow);
        FUNCTIONS.register(TESTS[54], () -> AtramentumTests::w06FolioRow);
        FUNCTIONS.register(TESTS[55], () -> AtramentumTests::w07EtchingRows);
        FUNCTIONS.register(TESTS[56], () -> AtramentumTests::w08ShadowInkRow);
        FUNCTIONS.register(TESTS[57], () -> AtramentumTests::w09LensRow);
        FUNCTIONS.register(TESTS[58], () -> AtramentumTests::w10LampSurface);
        FUNCTIONS.register(TESTS[59], () -> AtramentumTests::w11ThresholdSurface);
        FUNCTIONS.register(TESTS[60], () -> AtramentumTests::w12WaningParses);
        FUNCTIONS.register(TESTS[61], () -> AtramentumTests::w13CatalogRow);
        FUNCTIONS.register(TESTS[62], () -> AtramentumTests::w14FrescoSurface);
        FUNCTIONS.register(TESTS[63], () -> AtramentumTests::w15SateParses);
        FUNCTIONS.register(TESTS[64], () -> AtramentumTests::w16WipeRow);
        FUNCTIONS.register(TESTS[65], () -> AtramentumTests::w17FieldMapRow);
        FUNCTIONS.register(TESTS[66], () -> AtramentumTests::w18TollParses);
        FUNCTIONS.register(TESTS[67], () -> AtramentumTests::w19CarbonRow);
        FUNCTIONS.register(TESTS[68], () -> AtramentumTests::w20SepiaWaterproof);
        FUNCTIONS.register(TESTS[69], () -> AtramentumTests::w21WhisperSurface);
        FUNCTIONS.register(TESTS[70], () -> AtramentumTests::w22PatchRow);
        FUNCTIONS.register(TESTS[71], () -> AtramentumTests::w23StormQuillRow);
        FUNCTIONS.register(TESTS[72], () -> AtramentumTests::w24TagRow);
        FUNCTIONS.register(TESTS[73], () -> AtramentumTests::w25GuestbookRow);
        FUNCTIONS.register(TESTS[74], () -> AtramentumTests::w26ConcordRow);
        FUNCTIONS.register(TESTS[75], () -> AtramentumTests::w27NewmoonPhase);
        FUNCTIONS.register(TESTS[76], () -> AtramentumTests::w28WaningSand);
        FUNCTIONS.register(TESTS[77], () -> AtramentumTests::w06FolioTwoNouns);
        FUNCTIONS.register(TESTS[78], () -> AtramentumTests::w06FolioSlot);
        FUNCTIONS.register(TESTS[79], () -> AtramentumTests::w06StitchOp);
        FUNCTIONS.register(TESTS[80], () -> AtramentumTests::w28DryFullBind);
        FUNCTIONS.register(TESTS[81], () -> AtramentumTests::w03AshDates);
        FUNCTIONS.register(TESTS[82], () -> AtramentumTests::w20SepiaUnderwater);
        FUNCTIONS.register(TESTS[83], () -> AtramentumTests::w11ThresholdCross);
        FUNCTIONS.register(TESTS[84], () -> AtramentumTests::w11TurnBack);
        FUNCTIONS.register(TESTS[85], () -> AtramentumTests::w03VerbEffects);
        FUNCTIONS.register(TESTS[86], () -> AtramentumTests::w27ThresholdWeight);
        FUNCTIONS.register(bus);
        bus.addListener((RegisterGameTestsEvent event) -> {
            Holder<TestEnvironmentDefinition<?>> env =
                event.registerEnvironment(Atramentum.id("default"), new TestEnvironmentDefinition.AllOf(List.of()));
            for (String t : TESTS) {
                event.registerTest(Atramentum.id(t), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, Atramentum.id(t)),
                    new TestData<>(env, Atramentum.id("empty7"), 100, 0, true)));
            }
        });
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        h.assertTrue(ok, Component.literal(what));
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) <= EPS;
    }

    /** Clears one cell of the test level so earlier runs leave nothing behind. */
    private static long clean(ServerLevel level, BlockPos pos) {
        TraceStore store = Traces.store(level, pos);
        long cell = TraceStore.cell(pos);
        for (TraceStore.Reading r : store.read(cell, Traces.HALF_LIFE, level.getGameTime())) store.remove(cell, r.kind());
        for (String k : new String[] {UNDEAD, CLASH}) store.remove(cell, k);
        return cell;
    }

    // 1. A player's melee kill of a zombie writes battle/undead +1 and clash +1.
    public static void meleeKillWritesBattleAndClash(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(3, 1, 3));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = zombie.blockPosition();
        long cell = clean(level, pos);
        TraceSources.mobDeath(level, zombie, level.damageSources().playerAttack(player));
        TraceStore store = Traces.store(level, pos);
        long now = level.getGameTime();
        double undead = store.strength(cell, UNDEAD, Traces.HALF_LIFE, now);
        double clash = store.strength(cell, CLASH, Traces.HALF_LIFE, now);
        zombie.discard();
        check(h, near(undead, 1), "battle/undead should be 1, was " + undead);
        check(h, near(clash, 1), "clash should be 1, was " + clash);
        h.succeed();
    }

    // 2. Forty writes in one day stop at the daily cap of 16.
    public static void dailyCapHolds(GameTestHelper h) {
        TraceStore store = new TraceStore();
        long cell = TraceStore.cell(BlockPos.ZERO);
        long now = 1000;
        for (int i = 0; i < 40; i++) store.write(cell, UNDEAD, 1, 16, Traces.HALF_LIFE, now);
        double s = store.strength(cell, UNDEAD, Traces.HALF_LIFE, now);
        check(h, near(s, 16), "40 kills in one day should give 16, gave " + s);
        h.succeed();
    }

    // 3. 64 reads as 32 after one half-life (10 days).
    public static void halfLifeHalves(GameTestHelper h) {
        TraceStore store = new TraceStore();
        long cell = TraceStore.cell(BlockPos.ZERO);
        store.put(cell, UNDEAD, 64, 0);
        double s = store.strength(cell, UNDEAD, Traces.HALF_LIFE, (long) (10 * TraceStore.DAY));
        check(h, near(s, 32), "64 should read 32 after 10 days, read " + s);
        h.succeed();
    }

    private static Player scribe(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.STYLUS.get()));
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.BLANK_VELLUM.get(), 4));
        return player;
    }

    // 4. Scraping 20 lifts a Clear page of the strongest kind and leaves the other kind.
    public static void scrapeLiftsStrongest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        long cell = clean(level, pos);
        long now = level.getGameTime();
        TraceStore store = Traces.store(level, pos);
        store.put(cell, UNDEAD, 20, now);
        store.put(cell, CLASH, 5, now);
        Player player = scribe(h);
        StylusItem.Result r = StylusItem.scrape(level, pos, player, InteractionHand.OFF_HAND, player.getMainHandItem());
        check(h, r == StylusItem.Result.LIFTED, "scrape should lift, gave " + r);
        VellumData page = null;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) {
            VellumData d = s.get(ModItems.VELLUM.get());
            if (d != null) page = d;
        }
        check(h, page != null && page.kind().equals(UNDEAD) && page.tier() == 1, "expected a Clear Undead page, got " + page);
        check(h, store.strength(cell, UNDEAD, Traces.HALF_LIFE, now) == 0, "battle/undead should be gone");
        check(h, near(store.strength(cell, CLASH, Traces.HALF_LIFE, now), 5), "clash should stay at 5");
        check(h, player.getOffhandItem().getCount() == 3, "one blank vellum should be used");
        clean(level, pos);
        h.succeed();
    }

    // 5. Under Faint the scrape fails and uses nothing.
    public static void scrapeTooFaint(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        long cell = clean(level, pos);
        Traces.store(level, pos).put(cell, UNDEAD, 3, level.getGameTime());
        Player player = scribe(h);
        StylusItem.Result r = StylusItem.scrape(level, pos, player, InteractionHand.OFF_HAND, player.getMainHandItem());
        check(h, r == StylusItem.Result.TOO_FAINT, "3 should be too faint, gave " + r);
        check(h, player.getOffhandItem().getCount() == 4, "no vellum should be used");
        check(h, near(Traces.store(level, pos).strength(cell, UNDEAD, Traces.HALF_LIFE, level.getGameTime()), 3), "trace should stay");
        clean(level, pos);
        h.succeed();
    }

    // 6. Verb then noun parses; a lone noun or noun-first is rejected.
    public static void grammarWordOrder(GameTestHelper h) {
        Grammar.Parsed ok = Grammar.parse(List.of(new VellumData(CLASH, 0), new VellumData(UNDEAD, 0)));
        check(h, ok.ok() && ok.effect().equals("strike") && ok.creature().equals("undead"), "Strike Undead should parse");
        Grammar.Parsed lone = Grammar.parse(List.of(new VellumData(UNDEAD, 0)));
        check(h, !lone.ok() && Grammar.NOUN_FIRST.equals(lone.reject()), "Undead alone should be noun_first");
        Grammar.Parsed back = Grammar.parse(List.of(new VellumData(UNDEAD, 0), new VellumData(CLASH, 0)));
        check(h, !back.ok() && Grammar.NOUN_FIRST.equals(back.reject()), "Undead Strike should be noun_first");
        h.succeed();
    }

    // 7. Deep Strike + Faint Undead works at Faint (damage 2).
    public static void weakestPageSetsTier(GameTestHelper h) {
        Grammar.Parsed p = Grammar.parse(List.of(new VellumData(CLASH, 2), new VellumData(UNDEAD, 0)));
        check(h, p.ok() && p.tier() == 0, "sentence tier should be Faint, was " + p.tier());
        check(h, near(p.stat("damage"), 2), "Faint Strike Undead damage should be 2, was " + p.stat("damage"));
        h.succeed();
    }

    // 8. Strike Undead adds damage against a zombie and none against a cow.
    public static void strikeUndeadAims(GameTestHelper h) {
        Grammar.Parsed p = Grammar.parse(List.of(new VellumData(CLASH, 0), new VellumData(UNDEAD, 0)));
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(2, 1, 2));
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(4, 1, 4));
        double vsZombie = Effects.bonusDamage(p, zombie);
        double vsCow = Effects.bonusDamage(p, cow);
        zombie.discard();
        cow.discard();
        check(h, vsZombie > 0, "Strike Undead should add damage to a zombie");
        check(h, vsCow == 0, "Strike Undead should add nothing to a cow, added " + vsCow);
        h.succeed();
    }

    // 9. A 65th point merges the weakest into its neighbour and keeps the totals.
    public static void mergeConservesTotals(GameTestHelper h) {
        TraceStore store = new TraceStore();
        long now = 5000;
        for (int i = 0; i < TraceStore.MAX_POINTS; i++) {
            store.put(TraceStore.cell(new BlockPos(i * 4, 0, 0)), UNDEAD, 2 + i, now);
        }
        double before = store.total(UNDEAD, Traces.HALF_LIFE, now);
        store.write(TraceStore.cell(new BlockPos(0, 0, 400)), UNDEAD, 1, 16, Traces.HALF_LIFE, now);
        double after = store.total(UNDEAD, Traces.HALF_LIFE, now);
        check(h, store.size() == TraceStore.MAX_POINTS, "store should hold 64 points, holds " + store.size());
        check(h, near(after, before + 1), "total should be " + (before + 1) + ", is " + after);
        h.succeed();
    }

    // 10. Saving and loading gives the same data.
    public static void saveRoundTrip(GameTestHelper h) {
        TraceStore store = new TraceStore();
        store.put(TraceStore.cell(new BlockPos(1, 2, 3)), UNDEAD, 12.5, 777);
        store.put(TraceStore.cell(new BlockPos(1, 2, 3)), CLASH, 3, 800);
        store.write(TraceStore.cell(new BlockPos(-9, 64, 30)), CLASH, 1, 16, Traces.HALF_LIFE, 900);
        Codec<TraceStore> codec = TraceStore.CODEC.codec();
        Tag tag = codec.encodeStart(NbtOps.INSTANCE, store).getOrThrow();
        TraceStore back = codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
        check(h, new HashSet<>(store.toData()).equals(new HashSet<>(back.toData())), "reloaded store differs");
        h.succeed();
    }

    // ------------------------------------------------------------------ 0.2

    private static VellumData page(String kind, int tier) {
        return new VellumData(kind, tier);
    }

    // 11. Verb, noun, adjective is the order; an adjective first, two adjectives or a noun after one are rejected.
    public static void adjectiveOrder(GameTestHelper h) {
        Grammar.Parsed ok = Grammar.parse(List.of(page(CLASH, 0), page(UNDEAD, 0), page(EMBER, 0)));
        check(h, ok.ok() && ok.effect().equals("strike") && near(ok.stat("ignite_s"), 3), "Strike Undead Ember should parse");
        Grammar.Parsed first = Grammar.parse(List.of(page(STORM, 0), page(FALLS, 0)));
        check(h, !first.ok() && Grammar.ADJECTIVE_FIRST.equals(first.reject()), "Storm Lift should be adjective_first, was " + first.reject());
        Grammar.Parsed two = Grammar.parse(List.of(page(FALLS, 0), page(STORM, 0), page(FROST, 0)));
        check(h, !two.ok() && Grammar.TWO_ADJECTIVES.equals(two.reject()), "Lift Storm Frost should be two_adjectives, was " + two.reject());
        Grammar.Parsed after = Grammar.parse(List.of(page(CLASH, 0), page(EMBER, 0), page(UNDEAD, 0)));
        check(h, !after.ok() && Grammar.NOUN_AFTER_ADJECTIVE.equals(after.reject()),
            "Strike Ember Undead should be noun_after_adjective, was " + after.reject());
        h.succeed();
    }

    // 12. An adjective names its element; one with no row of its own keeps the plain sentence and adds the element.
    public static void adjectiveElement(GameTestHelper h) {
        Grammar.Parsed storm = Grammar.parse(List.of(page(FALLS, 0), page(STORM, 0)));
        check(h, storm.ok() && "fundamentum:electric".equals(storm.element()) && near(storm.stat("damage"), 3),
            "Lift Storm should be electric with damage 3, was " + storm.element() + " " + storm.stat("damage"));
        Grammar.Parsed frost = Grammar.parse(List.of(page(FALLS, 0), page(FROST, 0)));
        check(h, frost.ok() && frost.effect().equals("lift") && "fundamentum:ice".equals(frost.element()),
            "Lift Frost should fall back to Lift with ice, was " + frost.effect() + " " + frost.element());
        check(h, Effects.element(storm) != null, "Fundamentum should know the electric element");
        h.succeed();
    }

    /** A stone block in the test area whose top face takes a Written Place; any old place on it is cleared. */
    private static BlockPos slab(GameTestHelper h, int x, int z) {
        BlockPos rel = new BlockPos(x, 1, z);
        h.setBlock(rel, Blocks.STONE);
        BlockPos pos = h.absolutePos(rel);
        while (WrittenPlaces.scrape(h.getLevel(), pos, Direction.UP).found()) {}
        return pos;
    }

    // 13. A Quill writes a place, two more pages append to it, a fourth is refused; a lone noun means nothing.
    public static void placeThreePages(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 2, 2);
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(UNDEAD, 1)) == WrittenPlaces.Write.NO_MEANING,
            "a lone noun should mean nothing");
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(CLASH, 1)) == WrittenPlaces.Write.PLACED, "Strike should place");
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(UNDEAD, 1)) == WrittenPlaces.Write.APPENDED, "Undead should append");
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(EMBER, 1)) == WrittenPlaces.Write.APPENDED, "Ember should append");
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(CLASH, 1)) == WrittenPlaces.Write.PLACE_FULL, "a fourth page should be refused");
        WrittenPlace place = WrittenPlaces.at(level, pos, Direction.UP);
        check(h, place != null && place.pages().size() == 3 && place.parse().ok(), "the place should hold a three-page sentence");
        check(h, WrittenPlaces.write(level, pos.above(), Direction.UP, page(CLASH, 1)) == WrittenPlaces.Write.NOT_STURDY,
            "air should not take a page");
        slab(h, 2, 2);
        h.succeed();
    }

    // 14. A Faint place's ink lasts 3 days; the pulse after that removes it.
    public static void placeInkRunsOut(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 4, 4);
        WrittenPlaces.write(level, pos, Direction.UP, page(SLEPT, 0));
        LevelChunk chunk = level.getChunkAt(pos);
        long now = level.getGameTime();
        WrittenPlaces.pulse(level, chunk, now + 3 * 24000 - 40);
        check(h, WrittenPlaces.at(level, pos, Direction.UP) != null, "the place should last just under 3 days");
        WrittenPlaces.pulse(level, chunk, now + 3 * 24000 + 1);
        check(h, WrittenPlaces.at(level, pos, Direction.UP) == null, "the place should be gone after 3 days");
        h.succeed();
    }

    // 15. A Mend place wards its reach (Faint: 4 blocks) and nothing past it.
    public static void mendPlaceWards(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 3, 3);
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(SLEPT, 0)) == WrittenPlaces.Write.PLACED, "Mend should place");
        check(h, WrittenPlaces.warded(level, pos.above(2)), "two blocks above should be warded");
        check(h, !WrittenPlaces.warded(level, pos.above().east(9)), "nine blocks away should not be warded");
        slab(h, 3, 3);
        check(h, !WrittenPlaces.warded(level, pos.above(2)), "a scraped place should ward nothing");
        h.succeed();
    }

    // 16. A Stylus scrape gives the last page back one tier fainter; a Faint page crumbles.
    public static void placeScrapeFades(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 5, 2);
        WrittenPlaces.write(level, pos, Direction.UP, page(CLASH, 0));
        WrittenPlaces.write(level, pos, Direction.UP, page(UNDEAD, 2));
        WrittenPlaces.Scrape a = WrittenPlaces.scrape(level, pos, Direction.UP);
        check(h, a.found() && a.page() != null && a.page().kind().equals(UNDEAD) && a.page().tier() == 1,
            "the Deep Undead page should come back Clear, got " + a.page());
        check(h, WrittenPlaces.at(level, pos, Direction.UP) != null, "Strike should stay");
        WrittenPlaces.Scrape b = WrittenPlaces.scrape(level, pos, Direction.UP);
        check(h, b.found() && b.page() == null, "a Faint page should crumble");
        check(h, WrittenPlaces.at(level, pos, Direction.UP) == null, "an empty place should be gone");
        h.succeed();
    }

    // 17. Lift cuts fall damage by 25 / 40 / 55 / 75%.
    public static void liftReduceByTier(GameTestHelper h) {
        double[] want = {0.25, 0.4, 0.55, 0.75};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed p = Grammar.parse(List.of(page(FALLS, t)));
            check(h, p.ok() && p.effect().equals("lift") && near(p.stat("reduce"), want[t]),
                "Lift tier " + t + " reduce should be " + want[t] + ", was " + p.stat("reduce"));
        }
        h.succeed();
    }

    // 18. Binding a page starts Ink Fatigue, which refuses the next swap.
    public static void inkFatigueBlocksSwap(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        ItemStack codex = new ItemStack(ModItems.CODEX.get());
        ItemStack pages = ModItems.vellum(CLASH, 1);
        pages.setCount(2);
        CodexItem.Swap first = CodexItem.swap(player, codex, pages, false);
        check(h, first == CodexItem.Swap.BOUND, "the first page should bind, gave " + first);
        CodexItem.Swap second = CodexItem.swap(player, codex, pages, false);
        check(h, second == CodexItem.Swap.FATIGUED, "the second swap should be blocked, gave " + second);
        check(h, pages.getCount() == 1 && CodexItem.pages(codex).size() == 1, "nothing more should bind while fatigued");
        h.succeed();
    }

    // 19. Mining stone writes a Break trace (weight 0.25).
    public static void miningWritesBreak(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 1, 5));
        long cell = clean(level, pos);
        Traces.store(level, pos).remove(cell, MINING);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        TraceSources.fire(level, pos, "block_break", player, Blocks.STONE.defaultBlockState());
        double s = Traces.store(level, pos).strength(cell, MINING, Traces.HALF_LIFE, level.getGameTime());
        check(h, near(s, 0.25), "mining stone should write 0.25, wrote " + s);
        Traces.store(level, pos).remove(cell, MINING);
        TraceSources.fire(level, pos, "block_break", player, Blocks.OAK_LOG.defaultBlockState());
        double log = Traces.store(level, pos).strength(cell, MINING, Traces.HALF_LIFE, level.getGameTime());
        check(h, log == 0, "an oak log is not pickaxe work, wrote " + log);
        h.succeed();
    }

    // 20. Under a moon a kill writes three times over, in vermilion ink.
    public static void moonTriplesInVermilion(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 5));
        long cell = clean(level, pos);
        Traces.testMoon = true;
        try {
            Traces.write(level, pos, UNDEAD);
        } finally {
            Traces.testMoon = null;
        }
        TraceStore store = Traces.store(level, pos);
        double s = store.strength(cell, UNDEAD, Traces.HALF_LIFE, level.getGameTime());
        int ink = store.ink(cell, UNDEAD);
        clean(level, pos);
        check(h, near(s, 3), "a moon kill should write 3, wrote " + s);
        check(h, ink == TraceStore.VERMILION, "a moon kill should be vermilion, ink " + ink);
        h.succeed();
    }

    // 21. Echo comes only from a melee kill under a moon.
    public static void echoOnlyUnderMoon(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(5, 1, 1));
        BlockPos pos = cow.blockPosition();
        long cell = clean(level, pos);
        TraceStore store = Traces.store(level, pos);
        store.remove(cell, ECHO);
        Traces.testMoon = false;
        double without, with;
        try {
            TraceSources.mobDeath(level, cow, level.damageSources().playerAttack(player));
            without = store.strength(cell, ECHO, Traces.HALF_LIFE, level.getGameTime());
            Traces.testMoon = true;
            TraceSources.mobDeath(level, cow, level.damageSources().playerAttack(player));
            with = store.strength(cell, ECHO, Traces.HALF_LIFE, level.getGameTime());
        } finally {
            Traces.testMoon = null;
            cow.discard();
        }
        store.remove(cell, ECHO);
        clean(level, pos);
        check(h, without == 0, "no moon should write no Echo, wrote " + without);
        check(h, with > 0, "a moon melee kill should write Echo");
        h.succeed();
    }

    // 22. A Wither's death leaves a scar of 256 that is still there a year later.
    public static void scarNeverFades(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        LivingEntity wither = h.spawn(net.minecraft.world.entity.EntityTypes.WITHER, new BlockPos(3, 1, 3));
        BlockPos pos = wither.blockPosition();
        long cell = clean(level, pos);
        TraceStore store = Traces.store(level, pos);
        store.remove(cell, SCAR_WITHER);
        TraceSources.mobDeath(level, wither, level.damageSources().playerAttack(player));
        wither.discard();
        long now = level.getGameTime();
        double s = store.strength(cell, SCAR_WITHER, Traces.HALF_LIFE, now);
        double later = store.strength(cell, SCAR_WITHER, Traces.HALF_LIFE, now + 365L * 24000);
        int ink = store.ink(cell, SCAR_WITHER);
        store.remove(cell, SCAR_WITHER);
        check(h, near(s, 256), "a Wither scar should be 256, was " + s);
        check(h, later > 255, "a scar should not fade in a year, read " + later);
        check(h, ink == TraceStore.SCAR, "a scar should be in scar ink, ink " + ink);
        h.succeed();
    }

    // 23. Ancient traces are laid once per chunk; a second seeding writes nothing.
    public static void ancientSeedsOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        LevelChunk chunk = level.getChunkAt(pos);
        TraceStore store = Traces.store(chunk);
        boolean was = store.seeded;
        store.seeded = false;
        Tables.Ancient row = null;
        for (Tables.Ancient a : Tables.ancient()) if (a.kind().toString().equals(SILENCE)) row = a;
        check(h, row != null, "the ancient table should have an ancient city row");
        BoundingBox box = new BoundingBox(pos.getX() - 2, pos.getY(), pos.getZ() - 2, pos.getX() + 2, pos.getY() + 2,
            pos.getZ() + 2);
        Map<Tables.Ancient, List<BoundingBox>> rows = Map.of(row, List.of(box));
        double before = store.total(SILENCE, Traces.HALF_LIFE, level.getGameTime());
        int first = Ancient.seed(level, chunk, rows);
        double after = store.total(SILENCE, Traces.HALF_LIFE, level.getGameTime());
        int second = Ancient.seed(level, chunk, rows);
        store.seeded = was;
        for (long c : store.cells()) store.remove(c, SILENCE);
        check(h, first == row.perChunk(), "the first seeding should write " + row.perChunk() + " cells, wrote " + first);
        check(h, near(after - before, row.count() * first), "each seeded cell should get " + row.count());
        check(h, second == 0, "a seeded chunk should not be seeded again, wrote " + second);
        h.succeed();
    }

    // 24. A vermilion trace scrapes to a vermilion page that does not stack with black ink.
    public static void vermilionPageKeepsInk(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(4, 1, 2));
        long cell = clean(level, pos);
        Traces.store(level, pos).put(cell, UNDEAD, 20, level.getGameTime(), TraceStore.VERMILION);
        Player player = scribe(h);
        StylusItem.Result r = StylusItem.scrape(level, pos, player, InteractionHand.OFF_HAND, player.getMainHandItem());
        ItemStack lifted = ItemStack.EMPTY;
        for (ItemStack s : player.getInventory().getNonEquipmentItems()) if (s.has(ModItems.VELLUM.get())) lifted = s;
        clean(level, pos);
        VellumData d = lifted.get(ModItems.VELLUM.get());
        check(h, r == StylusItem.Result.LIFTED && d != null, "the scrape should lift a page, gave " + r);
        check(h, d.ink() == TraceStore.VERMILION, "the page should be vermilion, ink " + d.ink());
        check(h, !ItemStack.isSameItemSameComponents(lifted, ModItems.vellum(UNDEAD, d.tier())),
            "a vermilion page should not stack with a black one");
        h.succeed();
    }

    // 25. Silence: mobs lose the wearer past 12 / 8 / 5 / 3 blocks.
    public static void silenceReachByTier(GameTestHelper h) {
        double[] want = {12, 8, 5, 3};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed p = Grammar.parse(List.of(page(SILENCE, t)));
            check(h, p.ok() && p.effect().equals("silence") && near(p.stat("reach"), want[t]),
                "Silence tier " + t + " reach should be " + want[t] + ", was " + p.stat("reach"));
        }
        h.succeed();
    }

    // 26. Watch makes a zombie in reach glow and leaves a cow alone.
    public static void watchMakesHostilesGlow(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(1, 1, 1))));
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(4, 1, 4));
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(5, 1, 2));
        Grammar.Parsed p = Grammar.parse(List.of(page(WATCH, 0)));
        Effects.aura(player, p, 20);
        boolean zombieGlows = zombie.hasEffect(MobEffects.GLOWING);
        boolean cowGlows = cow.hasEffect(MobEffects.GLOWING);
        zombie.discard();
        cow.discard();
        check(h, p.ok() && p.effect().equals("watch"), "Watch should parse");
        check(h, zombieGlows, "a zombie in reach should glow");
        check(h, !cowGlows, "a cow should not glow");
        h.succeed();
    }

    // 27. Wither lasts 3 / 4 / 5 / 6 s, level II from Deep.
    public static void witherByTier(GameTestHelper h) {
        double[] seconds = {3, 4, 5, 6};
        double[] amp = {0, 0, 1, 1};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed p = Grammar.parse(List.of(page(SCAR_WITHER, t)));
            check(h, p.ok() && p.effect().equals("wither") && near(p.stat("seconds"), seconds[t])
                && near(p.stat("amplifier"), amp[t]), "Wither tier " + t + " should be " + seconds[t] + " s level "
                + (int) (amp[t] + 1) + ", was " + p.stat("seconds") + " / " + p.stat("amplifier"));
        }
        h.succeed();
    }

    // 28. Ten thousand writes into one chunk store take well under a second (merging included).
    public static void tenThousandWritesFast(GameTestHelper h) {
        TraceStore store = new TraceStore();
        String[] kinds = {UNDEAD, CLASH, STORM, FROST, EMBER, FALLS, SLEPT, MINING};
        long start = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            BlockPos pos = new BlockPos((i * 7) % 16, (i * 13) % 128, (i * 3) % 16);
            store.write(TraceStore.cell(pos), kinds[i % kinds.length], 1, 16, Traces.HALF_LIFE, i * 10L);
        }
        double ms = (System.nanoTime() - start) / 1e6;
        check(h, store.size() <= TraceStore.MAX_POINTS, "the store should stay within its point limit, has " + store.size());
        check(h, ms < 1000, "10k writes should take under 1 s, took " + ms + " ms");
        h.succeed();
    }

    // ------------------------------------------------------------------ 0.4

    private static final String KEEP = "atramentum:keep";
    private static final String WARD = "atramentum:ward";
    private static final String WAKE = "atramentum:wake";
    private static final List<Rooms.Room> TEST_ROOMS = new java.util.concurrent.CopyOnWriteArrayList<>();
    private static boolean finderAdded;

    private static void testRooms(Rooms.Room... rooms) {
        if (!finderAdded) {
            finderAdded = true;
            Rooms.addFinder(level -> List.copyOf(TEST_ROOMS));
        }
        TEST_ROOMS.clear();
        TEST_ROOMS.addAll(List.of(rooms));
    }

    private static Rooms.Room room(BlockPos pos, String form, java.util.UUID owner) {
        return new Rooms.Room(pos, true, form, owner, at -> at.closerThan(pos, 4));
    }

    // 29. A room writes Wake at its heart when it first wakes, and never again.
    public static void roomWakesOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        long cell = clean(level, pos);
        TraceStore store = Traces.store(level, pos);
        store.woken.remove(pos.asLong());
        store.remove(cell, WAKE);
        List<Rooms.Room> rooms = List.of(room(pos, "loop", null));
        Rooms.settle(level, rooms, 0);
        double first = store.strength(cell, WAKE, Traces.HALF_LIFE, level.getGameTime());
        Rooms.settle(level, rooms, 0);
        double second = store.strength(cell, WAKE, Traces.HALF_LIFE, level.getGameTime());
        check(h, first >= 24 - EPS, "a waking room should write Wake 24, wrote " + first);
        check(h, near(first, second), "Wake should be written once, went " + first + " then " + second);
        check(h, store.woken.contains(pos.asLong()), "the heart should be remembered as woken");
        h.succeed();
    }

    // 30. A day lived in a Keeper writes Keep 4, a Shelter Ward 4, a Breather Lift 2. A sleeping room writes nothing.
    public static void roomHabitByForm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        String[][] cases = {{"nook", KEEP, "4"}, {"vault", WARD, "4"}, {"spire", FALLS, "2"}};
        for (int i = 0; i < cases.length; i++) {
            BlockPos pos = h.absolutePos(new BlockPos(1 + i * 2, 1, 1));
            long cell = clean(level, pos);
            TraceStore store = Traces.store(level, pos);
            store.woken.add(pos.asLong());
            store.remove(cell, cases[i][1]);
            Rooms.settle(level, List.of(room(pos, cases[i][0], null)), (long) TraceStore.DAY);
            double got = store.strength(cell, cases[i][1], Traces.HALF_LIFE, level.getGameTime());
            check(h, near(got, Double.parseDouble(cases[i][2])), "a day in a " + cases[i][0] + " should write "
                + cases[i][1] + " " + cases[i][2] + ", wrote " + got);
        }
        BlockPos sleeping = h.absolutePos(new BlockPos(5, 1, 5));
        int rows = Rooms.settle(level, List.of(new Rooms.Room(sleeping, false, "nook", null, at -> true)), (long) TraceStore.DAY);
        check(h, rows == 0, "a sleeping room should write nothing, wrote " + rows + " rows");
        h.succeed();
    }

    // 31. Keep, Ward and the Wake rows read from the rooms pack, with Wake one tier stronger and bound to home.
    public static void keepWardRows(GameTestHelper h) {
        Grammar.Parsed keep = Grammar.parse(List.of(page(KEEP, 1)));
        check(h, keep.ok() && keep.effect().startsWith("keep_") && near(keep.stat("chance"), 0.5)
            && near(keep.stat("slots"), 5), "Clear Keep should be chance 0.5 / 5 slots, was " + keep.stat("chance")
            + " / " + keep.stat("slots"));
        Grammar.Parsed ward = Grammar.parse(List.of(page(WARD, 2)));
        check(h, ward.ok() && ward.effect().startsWith("ward_") && near(ward.stat("reduce"), 0.4),
            "Deep Ward should cut 0.4, was " + ward.stat("reduce"));
        Grammar.Parsed wake = Grammar.parse(List.of(page(WARD, 2), page(WAKE, 2)));
        check(h, wake.ok() && near(wake.stat("reduce"), 0.6) && wake.stat("home") > 0,
            "Deep Ward Wake should cut 0.6 at home only, was " + wake.stat("reduce") + " home " + wake.stat("home"));
        Grammar.Parsed mend = Grammar.parse(List.of(page(SLEPT, 0), page(WAKE, 0)));
        check(h, mend.ok() && "mend_still".equals(mend.effect()) && near(mend.stat("interval_s"), 3),
            "Faint Mend Wake should heal every 3 s, was " + mend.stat("interval_s"));
        h.succeed();
    }

    // 32. A Wake sentence works only at the wearer's own awake room.
    public static void homeGate(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos at = player.blockPosition();
        BlockPos far = at.offset(40, 0, 0);
        testRooms(room(at, "nook", player.getUUID()));
        boolean inside = Rooms.atHome(player, 0);
        testRooms(room(at, "nook", java.util.UUID.randomUUID()));
        boolean stranger = Rooms.atHome(player, 0);
        testRooms(room(far, "nook", player.getUUID()));
        boolean away = Rooms.atHome(player, 0);
        boolean near24 = Rooms.atHome(player, 24);
        boolean near64 = Rooms.atHome(player, 64);
        TEST_ROOMS.clear();
        check(h, inside, "the wearer's own room should count as home");
        check(h, !stranger, "someone else's room should not count");
        check(h, !away && !near24, "a room 40 blocks off should not count inside or within 24");
        check(h, near64, "a room 40 blocks off should count within 64");
        h.succeed();
    }

    // 33. Indelible Keep puts drops straight into the inventory and leaves only what does not fit.
    public static void keepDropsIntoInventory(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        Grammar.Parsed p = Grammar.parse(List.of(page(KEEP, 3)));
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 2));
        List<net.minecraft.world.entity.item.ItemEntity> drops = new java.util.ArrayList<>(List.of(
            new net.minecraft.world.entity.item.ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(net.minecraft.world.item.Items.BONE, 3))));
        Effects.keep(player, p, drops);
        int bones = player.getInventory().countItem(net.minecraft.world.item.Items.BONE);
        check(h, drops.isEmpty(), "the drop should be picked up, " + drops.size() + " left");
        check(h, bones == 3, "the inventory should hold 3 bones, holds " + bones);
        h.succeed();
    }

    // ------------------------------------------------------------------ 0.5
    /** The modifier amount a Codex holding these pages gives for one attribute, or 0. */
    private static double modifier(Holder<net.minecraft.world.entity.ai.attributes.Attribute> attr, VellumData... pages) {
        ItemStack codex = new ItemStack(ModItems.CODEX.get());
        for (VellumData d : pages) CodexItem.bind(codex, d);
        double sum = 0;
        for (var m : ((CodexItem) ModItems.CODEX.get()).getAttributeModifiers(null, Atramentum.id("test"), codex).get(attr)) {
            sum += m.amount();
        }
        return sum;
    }

    // 34. A catch writes Tide at the hook, rarer than any older verb.
    public static void fishWritesTide(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(2, 1, 5));
        long cell = clean(level, pos);
        Traces.store(level, pos).remove(cell, TIDE);
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        TraceSources.fire(level, pos, "fish", player, null);
        double s = Traces.store(level, pos).strength(cell, TIDE, Traces.HALF_LIFE, level.getGameTime());
        Traces.store(level, pos).remove(cell, TIDE);
        check(h, near(s, 0.2), "a catch should write 0.2 Tide, wrote " + s);
        check(h, Tables.kind(TIDE).weight() < Tables.kind(MINING).weight(), "Tide should be rarer than Break");
        h.succeed();
    }

    // 35. Ocean monuments seed Abyss and shipwrecks seed Tide, once per chunk.
    public static void seaAncientRows(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        LevelChunk chunk = level.getChunkAt(pos);
        TraceStore store = Traces.store(chunk);
        boolean was = store.seeded;
        Tables.Ancient abyss = null, tide = null;
        for (Tables.Ancient a : Tables.ancient()) {
            if (a.kind().toString().equals(ABYSS)) abyss = a;
            if (a.kind().toString().equals(TIDE)) tide = a;
        }
        check(h, abyss != null && tide != null, "the ancient table should have monument and shipwreck rows");
        BoundingBox box = new BoundingBox(pos.getX() - 2, pos.getY(), pos.getZ() - 2, pos.getX() + 2, pos.getY() + 2,
            pos.getZ() + 2);
        for (Tables.Ancient row : List.of(abyss, tide)) {
            String kind = row.kind().toString();
            store.seeded = false;
            double before = store.total(kind, Traces.HALF_LIFE, level.getGameTime());
            int first = Ancient.seed(level, chunk, Map.of(row, List.of(box)));
            double after = store.total(kind, Traces.HALF_LIFE, level.getGameTime());
            int second = Ancient.seed(level, chunk, Map.of(row, List.of(box)));
            for (long c : store.cells()) store.remove(c, kind);
            check(h, first == row.perChunk(), kind + " should seed " + row.perChunk() + " cells, seeded " + first);
            check(h, near(after - before, row.count() * first), kind + " cells should get " + row.count());
            check(h, second == 0, kind + " should not seed twice, seeded " + second);
        }
        store.seeded = was;
        h.succeed();
    }

    // 36. Tide swims faster and holds breath by tier; with a noun it hits that creature harder while wet.
    public static void tideByTier(GameTestHelper h) {
        double[] swim = {0.25, 0.4, 0.6, 1.0};
        double[] oxygen = {1, 2, 3, 4};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed p = Grammar.parse(List.of(page(TIDE, t)));
            check(h, p.ok() && p.effect().equals("tide") && near(p.stat("swim"), swim[t]) && near(p.stat("oxygen"), oxygen[t]),
                "Tide tier " + t + " should be " + swim[t] + " / " + oxygen[t] + ", was " + p.stat("swim") + " / " + p.stat("oxygen"));
        }
        check(h, near(modifier(net.minecraft.world.entity.ai.attributes.Attributes.WATER_MOVEMENT_EFFICIENCY, page(TIDE, 1)), 0.4),
            "a Clear Tide Codex should add 0.4 water movement");
        check(h, near(modifier(net.minecraft.world.entity.ai.attributes.Attributes.OXYGEN_BONUS, page(TIDE, 1)), 2),
            "a Clear Tide Codex should add 2 oxygen bonus");
        Grammar.Parsed aquatic = Grammar.parse(List.of(page(TIDE, 1), page(AQUATIC, 1)));
        check(h, aquatic.ok() && near(aquatic.stat("damage"), 3) && aquatic.creature().equals("aquatic"),
            "Clear Tide Aquatic should add 3 damage against aquatic mobs, was " + aquatic.stat("damage"));
        Grammar.Parsed undead = Grammar.parse(List.of(page(TIDE, 1), page(UNDEAD, 1)));
        check(h, undead.ok() && near(undead.stat("damage"), 2.25) && undead.creature().equals("undead"),
            "Clear Tide Undead should add 2.25 damage against undead, was " + undead.stat("damage"));
        h.succeed();
    }

    // 37. Break Abyss lifts the underwater mining slowdown and carries shadow.
    public static void breakAbyssUnderwater(GameTestHelper h) {
        Grammar.Parsed p = Grammar.parse(List.of(page(MINING, 1), page(ABYSS, 1)));
        check(h, p.ok() && p.effect().equals("break") && near(p.stat("speed"), 1.4) && near(p.stat("submerged"), 1),
            "Clear Break Abyss should be 1.4 speed and submerged, was " + p.stat("speed") + " / " + p.stat("submerged"));
        check(h, p.element().equals("fundamentum:shadow"), "Abyss should name shadow, named " + p.element());
        check(h, near(modifier(net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED,
            page(MINING, 1), page(ABYSS, 1)), 0.8), "Break Abyss should add 0.8 submerged mining speed");
        check(h, modifier(net.minecraft.world.entity.ai.attributes.Attributes.SUBMERGED_MINING_SPEED, page(MINING, 1)) == 0,
            "plain Break should not touch submerged mining");
        h.succeed();
    }

    // 38. A scaled stat a pack wrote as text stays as written instead of crashing the parse; numbers still scale.
    public static void textScaleFieldSkipped(GameTestHelper h) {
        com.google.gson.JsonObject stats = new com.google.gson.JsonObject();
        stats.addProperty("damage", "lots");
        stats.addProperty("radius", 2);
        Tables.Sentence s = new Tables.Sentence("clash", "", "", "strike", stats, new com.google.gson.JsonObject(),
            List.of("damage", "radius"));
        com.google.gson.JsonObject out = Grammar.stats(s, 1);
        check(h, "lots".equals(out.get("damage").getAsString()), "a text field should stay as written");
        check(h, near(out.get("radius").getAsDouble(), 2 * Tables.tier(1).multiplier()), "a number should still scale");
        h.succeed();
    }

    // 39. A place whose block is broken falls off: the next pulse removes it and drops its pages one tier fainter.
    public static void placeFallsOffBrokenBlock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 6, 5);
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(CLASH, 1)) == WrittenPlaces.Write.PLACED, "Strike should place");
        check(h, WrittenPlaces.write(level, pos, Direction.UP, page(UNDEAD, 0)) == WrittenPlaces.Write.APPENDED, "Undead should append");
        h.setBlock(new BlockPos(6, 1, 5), Blocks.AIR);
        WrittenPlaces.pulse(level, level.getChunkAt(pos), level.getGameTime());
        check(h, WrittenPlaces.at(level, pos, Direction.UP) == null, "the place should be gone with its block");
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(pos).inflate(2);
        List<net.minecraft.world.entity.item.ItemEntity> drops =
            level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box, e -> true);
        boolean faintStrike = false;
        boolean blank = false;
        for (net.minecraft.world.entity.item.ItemEntity e : drops) {
            ItemStack st = e.getItem();
            VellumData d = st.get(com.oculifelis.atramentum.item.ModItems.VELLUM.get());
            if (d != null && d.kind().equals(CLASH) && d.tier() == 0) faintStrike = true;
            if (st.is(com.oculifelis.atramentum.item.ModItems.BLANK_VELLUM.get())) blank = true;
            e.discard();
        }
        check(h, faintStrike, "the Clear Clash page should drop Faint");
        check(h, blank, "the Faint Undead page should drop blank");
        h.setBlock(new BlockPos(6, 1, 5), Blocks.STONE);
        h.succeed();
    }

    // ------------------------------------------------------------------ 0.7
    /** Fires one event at a clean cell and returns how much of that kind it wrote. */
    private static double fired(GameTestHelper h, BlockPos rel, String event, String kind) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(rel);
        long cell = clean(level, pos);
        Traces.store(level, pos).remove(cell, kind);
        TraceSources.fire(level, pos, event, h.makeMockPlayer(GameType.SURVIVAL), null);
        double s = Traces.store(level, pos).strength(cell, kind, Traces.HALF_LIFE, level.getGameTime());
        Traces.store(level, pos).remove(cell, kind);
        return s;
    }

    // 40. Enchanting writes 0.2 Bind where the player stands.
    public static void enchantWritesBind(GameTestHelper h) {
        double s = fired(h, new BlockPos(1, 1, 5), "enchant", BIND);
        check(h, near(s, 0.2), "an enchant should write 0.2 Bind, wrote " + s);
        h.succeed();
    }

    // 41. Taking a brew writes 0.2 Steep.
    public static void brewWritesSteep(GameTestHelper h) {
        double s = fired(h, new BlockPos(2, 1, 6), "brew", STEEP);
        check(h, near(s, 0.2), "a brew should write 0.2 Steep, wrote " + s);
        h.succeed();
    }

    // 42. The raid-win stat writes 12 Rally through the data-driven stat source; another stat writes nothing.
    public static void raidWinWritesRally(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 6));
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos));
        BlockPos at = player.blockPosition();
        long cell = clean(level, at);
        TraceStore store = Traces.store(level, at);
        store.remove(cell, RALLY);
        TraceSources.stat(level, player, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.JUMP));
        double none = store.strength(cell, RALLY, Traces.HALF_LIFE, level.getGameTime());
        TraceSources.stat(level, player, net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.RAID_WIN));
        double s = store.strength(cell, RALLY, Traces.HALF_LIFE, level.getGameTime());
        store.remove(cell, RALLY);
        check(h, none == 0, "a jump should write no Rally, wrote " + none);
        check(h, near(s, 12), "a raid win should write 12 Rally, wrote " + s);
        h.succeed();
    }

    // 43. Pillager outposts seed Siege, and Siege names earth.
    public static void outpostSeedsSiege(GameTestHelper h) {
        Tables.Ancient siege = null;
        for (Tables.Ancient a : Tables.ancient()) if (a.kind().toString().equals(SIEGE)) siege = a;
        check(h, siege != null && siege.count() == 20 && siege.perChunk() == 1,
            "the ancient table should seed 20 Siege in one cell per outpost chunk");
        Grammar.Parsed p = Grammar.parse(List.of(page(CLASH, 1), page(ILLAGER, 1), page(SIEGE, 1)));
        check(h, p.ok() && p.element().equals("fundamentum:earth") && near(p.stat("damage"), 3),
            "Clear Strike Illager Siege should be 3 earth damage, was " + p.stat("damage") + " " + p.element());
        h.succeed();
    }

    // 44. Bind adds 10 / 20 / 35 / 50 % experience; Steep lengthens potions 15 / 25 / 40 / 60 %.
    public static void bindSteepByTier(GameTestHelper h) {
        double[] xp = {0.10, 0.20, 0.35, 0.50};
        double[] longer = {0.15, 0.25, 0.40, 0.60};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed b = Grammar.parse(List.of(page(BIND, t)));
            Grammar.Parsed s = Grammar.parse(List.of(page(STEEP, t)));
            check(h, b.ok() && b.effect().equals("bind") && near(b.stat("xp"), xp[t]),
                "Bind tier " + t + " should add " + xp[t] + ", added " + b.stat("xp"));
            check(h, s.ok() && s.effect().equals("steep") && near(s.stat("longer"), longer[t]),
                "Steep tier " + t + " should add " + longer[t] + ", added " + s.stat("longer"));
        }
        Grammar.Parsed kill = Grammar.parse(List.of(page(BIND, 1), page(UNDEAD, 1)));
        check(h, kill.ok() && kill.effect().equals("bind_kill") && kill.creature().equals("undead"),
            "Bind Undead should raise experience from undead kills");
        h.succeed();
    }

    // 45. Rally gives Strength on a hostile kill and nothing for a cow; Rally Illager also heals.
    public static void rallyByTier(GameTestHelper h) {
        double[] seconds = {3, 4, 6, 8};
        for (int t = 0; t < 4; t++) {
            Grammar.Parsed p = Grammar.parse(List.of(page(RALLY, t)));
            check(h, p.ok() && p.effect().equals("rally") && near(p.stat("seconds"), seconds[t]),
                "Rally tier " + t + " should last " + seconds[t] + " s, was " + p.stat("seconds"));
        }
        ServerLevel level = h.getLevel();
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(5, 1, 5));
        Grammar.Parsed plain = Grammar.parse(List.of(page(RALLY, 1)));
        Effects.rally(level, player, cow, plain);
        boolean cowStrength = player.hasEffect(MobEffects.STRENGTH);
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(4, 1, 5));
        Effects.rally(level, player, zombie, plain);
        boolean zombieStrength = player.hasEffect(MobEffects.STRENGTH);
        cow.discard();
        zombie.discard();
        Grammar.Parsed illager = Grammar.parse(List.of(page(RALLY, 1), page(ILLAGER, 1)));
        check(h, !cowStrength, "a cow kill should not rally");
        check(h, zombieStrength, "a zombie kill should give Strength");
        check(h, illager.ok() && near(illager.stat("hearts"), 1.5) && illager.creature().equals("illager"),
            "Clear Rally Illager should heal 1.5 hearts, was " + illager.stat("hearts"));
        h.succeed();
    }

    // W01. A Clear page needs a well: none nearby refuses it, a full well pays one charge per page.
    public static void w01WellSpendsCharges(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(2, 1, 2);
        BlockPos pos = h.absolutePos(rel);
        VellumData clear = page(CLASH, 1);
        check(h, com.oculifelis.atramentum.craft.Inks.pay(level, pos, clear, false, 0) == null, "no well should refuse a Clear page");
        check(h, "iron_gall".equals(com.oculifelis.atramentum.craft.Inks.pay(level, pos, page(CLASH, 0), false, 0)),
            "a Faint page should write without a well");
        h.setBlock(rel.above(), com.oculifelis.atramentum.block.ModBlocks.INK_WELL.get().defaultBlockState()
            .setValue(com.oculifelis.atramentum.block.InkWellBlock.CHARGES, 4));
        BlockPos well = h.absolutePos(rel.above());
        String ink = com.oculifelis.atramentum.craft.Inks.pay(level, pos, clear, false, 0);
        int left = level.getBlockState(well).getValue(com.oculifelis.atramentum.block.InkWellBlock.CHARGES);
        h.setBlock(rel.above(), Blocks.AIR);
        check(h, "iron_gall".equals(ink) && left == 3, "a Clear page should cost one charge, left " + left);
        h.succeed();
    }

    // W01. A nibbed Quill pays every second stroke only.
    public static void w01NibHalves(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(3, 1, 3);
        BlockPos pos = h.absolutePos(rel);
        h.setBlock(rel.above(), com.oculifelis.atramentum.block.ModBlocks.INK_WELL.get().defaultBlockState()
            .setValue(com.oculifelis.atramentum.block.InkWellBlock.CHARGES, 10));
        BlockPos well = h.absolutePos(rel.above());
        for (int stroke = 0; stroke < 4; stroke++) com.oculifelis.atramentum.craft.Inks.pay(level, pos, page(CLASH, 1), true, stroke);
        int left = level.getBlockState(well).getValue(com.oculifelis.atramentum.block.InkWellBlock.CHARGES);
        h.setBlock(rel.above(), Blocks.AIR);
        check(h, left == 8, "four nibbed strokes should cost two charges, left " + left);
        h.succeed();
    }

    // W01. Water in front of a place speeds its ink loss four times; a waterproof page ignores it.
    public static void w01WetPlaceDecays(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 6, 6);
        level.setBlock(pos.above(), Blocks.WATER.defaultBlockState(), 3);
        WrittenPlaces.write(level, pos, Direction.UP, page(SLEPT, 0));
        long before = WrittenPlaces.at(level, pos, Direction.UP).expires();
        LevelChunk chunk = level.getChunkAt(pos);
        WrittenPlaces.pulse(level, chunk, level.getGameTime());
        long wet = WrittenPlaces.at(level, pos, Direction.UP).expires();
        boolean wetNow = WrittenPlaces.isWet(level, WrittenPlaces.at(level, pos, Direction.UP));
        level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
        WrittenPlaces.pulse(level, chunk, level.getGameTime());
        long dry = WrittenPlaces.at(level, pos, Direction.UP).expires();
        slab(h, 6, 6);
        check(h, before - wet == WrittenPlaces.WET_EXTRA, "a wet pulse should cost extra ink, lost " + (before - wet) + ", wet " + wetNow);
        check(h, dry == wet, "a dry pulse should cost nothing extra");
        h.succeed();
    }
    // W02. A dried page that is scraped off a place comes back without the dried mark.
    public static void w02DriedLostOnScrape(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = slab(h, 7, 7);
        var dried = new com.oculifelis.atramentum.item.VellumData(SLEPT, 1).withFlags(com.oculifelis.atramentum.item.VellumData.DRIED);
        WrittenPlaces.write(level, pos, Direction.UP, dried);
        var back = WrittenPlaces.scrape(level, pos, Direction.UP);
        slab(h, 7, 7);
        check(h, back.found() && back.page() != null, "the page should come back");
        check(h, !back.page().has(com.oculifelis.atramentum.item.VellumData.DRIED), "the dried mark should be gone");
        h.succeed();
    }

    // W02. The Blotting Sand row sets the dried flag.
    public static void w02BlottingRow(GameTestHelper h) {
        var row = com.oculifelis.atramentum.data.Tables.treatment("blotting_sand");
        check(h, row != null && "flag".equals(row.str("op", "")) && row.list("flags").contains("dried"), "blotting_sand row missing");
        h.succeed();
    }

    // w03_warm_parses
    public static void w03WarmParses(GameTestHelper h) {
        var r = com.oculifelis.atramentum.grammar.Grammar.parse(java.util.List.of(new com.oculifelis.atramentum.item.VellumData("atramentum:warm", 1)));
        check(h, r.ok() && "warm".equals(r.effect()), "a Warm page should parse as the warm effect");
        h.succeed();
    }

    // w03_ash_ink_row
    public static void w03AshInkRow(GameTestHelper h) {
        var row = com.oculifelis.atramentum.data.Tables.ink("ash");
        check(h, row.num("heat_refund", 0) > 0 && "atramentum:ash_ink".equals(row.str("item", "")), "ash ink row missing");
        h.succeed();
    }

    // w04_rubbing_rows
    public static void w04RubbingRows(GameTestHelper h) {
        int n = 0;
        for (var r : com.oculifelis.atramentum.data.Tables.RUBBINGS.entries().values()) {
            if (!r.str("block", "").isEmpty() && !r.str("kind", "").isEmpty()) n++;
        }
        check(h, n >= 5, "five rubbing rows expected, found " + n);
        h.succeed();
    }

    // w05_mordant_row
    public static void w05MordantRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("salt_mordant");
        check(h, r != null && r.list("flags").contains("mordant"), "salt_mordant row should set the mordant flag");
        h.succeed();
    }

    // w06_folio_row
    public static void w06FolioRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("stitched_folio");
        check(h, r != null && "stitch".equals(r.str("op", "")), "stitched_folio row should use the stitch op");
        h.succeed();
    }

    // w07_etching_rows
    public static void w07EtchingRows(GameTestHelper h) {
        var s = com.oculifelis.atramentum.data.Tables.surface("etched");
        var t = com.oculifelis.atramentum.data.Tables.treatment("etching_acid");
        check(h, s != null && s.bool("permanent") && t != null && "surface".equals(t.str("op", "")), "etching acid should write the permanent etched surface");
        h.succeed();
    }

    // w08_shadow_ink_row
    public static void w08ShadowInkRow(GameTestHelper h) {
        check(h, com.oculifelis.atramentum.data.Tables.ink("shadow").bool("night_only"), "shadow ink should be night only");
        h.succeed();
    }

    // w09_lens_row
    public static void w09LensRow(GameTestHelper h) {
        var recipes = h.getLevel().getServer().getRecipeManager().getRecipes();
        check(h, recipes.stream().anyMatch(recipe -> recipe.id().identifier().toString().equals("atramentum:marginalia_lens")),
            "Minecraft rejected the Marginalia Lens recipe");
        var blocks = java.util.Map.of("etchable", net.minecraft.world.level.block.Blocks.STONE,
            "lamps", net.minecraft.world.level.block.Blocks.LANTERN, "foundry", net.minecraft.world.level.block.Blocks.ANVIL,
            "fresco", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:white_terracotta")));
        blocks.forEach((name, block) -> check(h, block.defaultBlockState().is(net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.BLOCK, net.minecraft.resources.Identifier.parse("atramentum:" + name))),
            "Minecraft did not load the " + name + " surface tag"));
        var r = com.oculifelis.atramentum.data.Tables.treatment("marginalia_lens");
        check(h, r != null && "read".equals(r.str("op", "")), "marginalia lens should be a read op");
        h.succeed();
    }

    // w10_lamp_surface
    public static void w10LampSurface(GameTestHelper h) {
        var s = com.oculifelis.atramentum.data.Tables.surface("lamp");
        check(h, s != null && s.bool("any_face") && s.num("radius_mult", 1) > 1, "lamp surface should reach further");
        h.succeed();
    }

    // w11_threshold_surface
    public static void w11ThresholdSurface(GameTestHelper h) {
        var s = com.oculifelis.atramentum.data.Tables.surface("threshold");
        check(h, s != null && s.num("days_mult", 1) >= 2, "threshold seal should last longer");
        h.succeed();
    }

    // w12_waning_parses
    public static void w12WaningParses(GameTestHelper h) {
        var p = com.oculifelis.atramentum.grammar.Grammar.parse(java.util.List.of(page("atramentum:warm", 1), page("atramentum:waning", 1)));
        check(h, p.ok(), "Warm Waning should parse");
        h.succeed();
    }

    // w13_catalog_row
    public static void w13CatalogRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("catalog_stamp");
        check(h, r != null && "stamp".equals(r.str("op", "")), "catalog stamp should be a stamp op");
        h.succeed();
    }

    // w14_fresco_surface
    public static void w14FrescoSurface(GameTestHelper h) {
        var s = com.oculifelis.atramentum.data.Tables.surface("fresco");
        check(h, s != null && s.num("days_mult", 1) >= 4 && s.bool("uncapped"), "fresco should last four times as long");
        h.succeed();
    }

    // w15_sate_parses
    public static void w15SateParses(GameTestHelper h) {
        var p = com.oculifelis.atramentum.grammar.Grammar.parse(java.util.List.of(page("atramentum:sate", 1)));
        check(h, p.ok(), "Sate should parse alone");
        h.succeed();
    }

    // w16_wipe_row
    public static void w16WipeRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("lens_wipe");
        check(h, r != null && r.list("unflags").contains("worn"), "lens wipe should clear the worn mark");
        h.succeed();
    }

    // w17_field_map_row
    public static void w17FieldMapRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("field_map");
        check(h, r != null && "traces".equals(r.str("source", "")), "field map should read traces");
        h.succeed();
    }

    // w18_toll_parses
    public static void w18TollParses(GameTestHelper h) {
        var p = com.oculifelis.atramentum.grammar.Grammar.parse(java.util.List.of(page("atramentum:toll", 1)));
        check(h, p.ok(), "Toll should parse alone");
        h.succeed();
    }

    // w19_carbon_row
    public static void w19CarbonRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("carbon_paper");
        check(h, r != null && "copy".equals(r.str("op", "")), "carbon paper should be a copy op");
        h.succeed();
    }

    // w20_sepia_waterproof
    public static void w20SepiaWaterproof(GameTestHelper h) {
        check(h, com.oculifelis.atramentum.data.Tables.inkFlag("sepia", "waterproof"), "sepia should be waterproof");
        h.succeed();
    }

    // w21_whisper_surface
    public static void w21WhisperSurface(GameTestHelper h) {
        var s = com.oculifelis.atramentum.data.Tables.surface("whisper");
        check(h, s != null && s.num("radius_mult", 1) > 1, "whisper tube should reach further");
        h.succeed();
    }

    // w22_patch_row
    public static void w22PatchRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("glider_patch");
        check(h, r != null && "repair".equals(r.str("op", "")), "glider patch should be a repair op");
        h.succeed();
    }

    // w23_storm_quill_row
    public static void w23StormQuillRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("storm_quill");
        check(h, r != null && r.bool("keep") && r.num("days_mult", 1) > 1, "storm quill should be reusable and long lasting");
        h.succeed();
    }

    // w24_tag_row
    public static void w24TagRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("shipping_tag");
        check(h, r != null && "stamp".equals(r.str("op", "")), "shipping tag should stamp");
        h.succeed();
    }

    // w25_guestbook_row
    public static void w25GuestbookRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("guestbook");
        check(h, r != null && "guests".equals(r.str("source", "")), "guestbook should read the guest ledger");
        h.succeed();
    }

    // w26_concord_row
    public static void w26ConcordRow(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("concord_codex");
        check(h, r != null && "vows".equals(r.str("source", "")), "concord codex should read vows");
        h.succeed();
    }

    // w27_newmoon_phase
    public static void w27NewmoonPhase(GameTestHelper h) {
        check(h, "new".equals(com.oculifelis.atramentum.data.Tables.ink("newmoon").str("phase_only", "")), "new moon ink should need a new moon");
        h.succeed();
    }

    // w28_waning_sand
    public static void w28WaningSand(GameTestHelper h) {
        var r = com.oculifelis.atramentum.data.Tables.treatment("waning_sand");
        check(h, r != null && r.list("flags").contains("dry_full"), "waning sand should fully dry a page");
        h.succeed();
    }

    private static final String ARTHROPOD = "atramentum:battle/arthropod";

    // w06_folio_two_nouns. A stitched folio page reads as both nouns: Strike aims at undead and arthropods, not at a cow.
    public static void w06FolioTwoNouns(GameTestHelper h) {
        VellumData folio = VellumData.stitch(new VellumData(UNDEAD, 2), new VellumData(ARTHROPOD, 1));
        check(h, folio.folio() && folio.tier() == 1, "a stitched page should be a folio at the lower tier");
        Grammar.Parsed p = Grammar.parse(List.of(new VellumData(CLASH, 2), folio));
        check(h, p.ok(), "Strike with a folio should parse, gave " + p.reject());
        check(h, !p.creature().isEmpty() && !p.creature2().isEmpty() && !p.creature().equals(p.creature2()),
            "a folio sentence should name two creature types");
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
        LivingEntity spider = h.spawn(net.minecraft.world.entity.EntityTypes.SPIDER, new BlockPos(3, 1, 3));
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(5, 1, 5));
        check(h, Effects.aims(p, zombie) && Effects.aims(p, spider), "a folio sentence should aim at both nouns");
        check(h, !Effects.aims(p, cow), "a folio sentence should not aim at a cow");
        zombie.discard();
        spider.discard();
        cow.discard();
        h.succeed();
    }

    // w06_folio_slot. A folio page reads only in the noun slot.
    public static void w06FolioSlot(GameTestHelper h) {
        VellumData folio = VellumData.stitch(new VellumData(UNDEAD, 1), new VellumData(ARTHROPOD, 1));
        Grammar.Parsed first = Grammar.parse(List.of(folio));
        check(h, !first.ok() && Grammar.FOLIO_SLOT.equals(first.reject()), "a folio page first should be refused, gave " + first.reject());
        Grammar.Parsed late = Grammar.parse(List.of(new VellumData(CLASH, 1), new VellumData(EMBER, 1), folio));
        check(h, !late.ok(), "a folio page after an adjective should be refused");
        h.succeed();
    }

    // w06_stitch_op. A Stitched Folio holds the first noun page, then the second makes one folio page.
    public static void w06StitchOp(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CRAFT.get("stitched_folio").get()));
        player.setItemInHand(InteractionHand.OFF_HAND, ModItems.vellum(UNDEAD, 2));
        com.oculifelis.atramentum.craft.Crafts.stitch(h.getLevel(), player, InteractionHand.MAIN_HAND);
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        check(h, held.get(ModItems.FOLIO_FIRST.get()) != null && held.get(ModItems.VELLUM.get()) == null,
            "the folio should hold the first page apart from the page component");
        check(h, player.getItemInHand(InteractionHand.OFF_HAND).isEmpty(), "the first page should be used up");
        player.setItemInHand(InteractionHand.OFF_HAND, ModItems.vellum(ARTHROPOD, 3));
        com.oculifelis.atramentum.craft.Crafts.stitch(h.getLevel(), player, InteractionHand.MAIN_HAND);
        VellumData made = null;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            VellumData v = player.getInventory().getItem(i).get(ModItems.VELLUM.get());
            if (v != null) made = v;
        }
        check(h, made != null && made.folio() && made.tier() == 2 && ARTHROPOD.equals(made.kind2()),
            "the second page should make a folio page, made " + made);
        check(h, player.getInventory().countItem(ModItems.CRAFT.get("stitched_folio").get()) == 0
            && player.getItemInHand(InteractionHand.OFF_HAND).isEmpty(), "the folio and the second page should be used up");
        h.succeed();
    }

    // w28_dry_full_bind. A page dried with Waning Sand binds worn and starts no Ink Fatigue.
    public static void w28DryFullBind(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().clearContent();
        ItemStack codex = new ItemStack(ModItems.CODEX.get());
        ItemStack pages = ModItems.vellum(new VellumData(CLASH, 2).withFlags(VellumData.DRY_FULL));
        pages.setCount(2);
        CodexItem.Swap first = CodexItem.swap(player, codex, pages, false);
        check(h, first == CodexItem.Swap.BOUND, "a fully dried page should bind, gave " + first);
        VellumData bound = CodexItem.pages(codex).get(0);
        check(h, bound.has(VellumData.WORN) && !bound.has(VellumData.DRY_FULL), "a fully dried page should bind worn");
        CodexItem.Swap second = CodexItem.swap(player, new ItemStack(ModItems.CODEX.get()), pages, false);
        check(h, second == CodexItem.Swap.BOUND, "a fully dried page should start no Ink Fatigue, gave " + second);
        h.succeed();
    }

    // w03_ash_dates. Ash ink writes the day on the page.
    public static void w03AshDates(GameTestHelper h) {
        BlockPos pos = slab(h, 3, 3);
        WrittenPlaces.Write w = WrittenPlaces.write(h.getLevel(), pos, Direction.UP, new VellumData(CLASH, 1),
            new WrittenPlaces.Opts("ash", "", 100));
        WrittenPlace place = WrittenPlaces.at(h.getLevel(), pos, Direction.UP);
        check(h, w == WrittenPlaces.Write.PLACED && place != null && place.pages().get(0).day() > 0, "ash ink should date the page");
        while (WrittenPlaces.scrape(h.getLevel(), pos, Direction.UP).found()) {}
        h.succeed();
    }

    // w20_sepia_underwater. Only Squid Sepia writes on a face under water.
    public static void w20SepiaUnderwater(GameTestHelper h) {
        BlockPos pos = slab(h, 3, 3);
        h.setBlock(new BlockPos(3, 2, 3), Blocks.WATER);
        h.setBlock(new BlockPos(3, 3, 3), Blocks.WATER);
        WrittenPlaces.Write plain = WrittenPlaces.write(h.getLevel(), pos, Direction.UP, new VellumData(CLASH, 1));
        check(h, plain == WrittenPlaces.Write.UNDERWATER, "iron gall should be refused under water, gave " + plain);
        WrittenPlaces.Write sepia = WrittenPlaces.write(h.getLevel(), pos, Direction.UP, new VellumData(CLASH, 1),
            new WrittenPlaces.Opts("sepia", "", 100));
        check(h, sepia == WrittenPlaces.Write.PLACED, "sepia should write under water, gave " + sepia);
        while (WrittenPlaces.scrape(h.getLevel(), pos, Direction.UP).found()) {}
        h.succeed();
    }

    /** A door at (x, 1, z), with a doorstep seal written on it when {@code seal} is set. */
    private static BlockPos door(GameTestHelper h, int x, int z, boolean seal) {
        BlockPos rel = new BlockPos(x, 1, z);
        h.setBlock(rel.below(), Blocks.STONE);
        h.setBlock(rel, Blocks.OAK_DOOR);
        BlockPos pos = h.absolutePos(rel);
        while (WrittenPlaces.scrape(h.getLevel(), pos, Direction.NORTH).found()) {}
        if (seal) {
            WrittenPlaces.Write w = WrittenPlaces.write(h.getLevel(), pos, Direction.NORTH, new VellumData(CLASH, 1),
                new WrittenPlaces.Opts("iron_gall", "threshold", 100));
            check(h, w == WrittenPlaces.Write.PLACED, "the doorstep seal should write on a door, gave " + w);
        }
        return pos;
    }

    // w11_threshold_cross. Walking through a sealed door fires threshold_cross; an unsealed door and a step back do not.
    public static void w11ThresholdCross(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos sealed = door(h, 1, 3, true);
        Player a = h.makeMockPlayer(GameType.SURVIVAL);
        com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed.west());
        com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed);
        check(h, com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed.east()), "crossing a sealed door should fire");
        com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed);
        check(h, !com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed), "standing still should not fire");
        check(h, !com.oculifelis.atramentum.compat.Hooks.step(level, a, sealed.east()), "stepping back out the same side should not fire");
        BlockPos open = door(h, 5, 3, false);
        Player b = h.makeMockPlayer(GameType.SURVIVAL);
        com.oculifelis.atramentum.compat.Hooks.step(level, b, open.west());
        com.oculifelis.atramentum.compat.Hooks.step(level, b, open);
        check(h, !com.oculifelis.atramentum.compat.Hooks.step(level, b, open.east()), "crossing an unsealed door should not fire");
        while (WrittenPlaces.scrape(level, sealed, Direction.NORTH).found()) {}
        h.succeed();
    }

    // w11_turn_back. A doorstep seal pushes away creatures of its noun and leaves others alone.
    public static void w11TurnBack(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(3, 1, 3));
        WrittenPlace place = new WrittenPlace(pos.asLong(), Direction.NORTH.get3DDataValue(), List.of(new VellumData(CLASH, 1)),
            level.getGameTime(), level.getGameTime() + 1000, "iron_gall", "threshold", 100);
        Grammar.Parsed p = Grammar.parse(List.of(new VellumData(CLASH, 1), new VellumData(UNDEAD, 1)));
        LivingEntity zombie = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(4, 1, 3));
        LivingEntity cow = h.spawn(net.minecraft.world.entity.EntityTypes.COW, new BlockPos(2, 1, 3));
        int n = WrittenPlaces.turnBack(level, place, p);
        check(h, n == 1, "one undead should be turned back, turned " + n);
        check(h, zombie.getDeltaMovement().x > 0.3, "the zombie should be pushed away from the door");
        zombie.discard();
        cow.discard();
        h.succeed();
    }

    // w03_verb_effects. Warm, Sate and Toll read as their own effects, and with a noun as the noun variants.
    public static void w03VerbEffects(GameTestHelper h) {
        String[][] want = {{"atramentum:warm", "warm", "warm_hit"}, {"atramentum:sate", "sate", "mend_kill"}, {"atramentum:toll", "toll", "toll"}};
        for (String[] w : want) {
            Grammar.Parsed bare = Grammar.parse(List.of(new VellumData(w[0], 1)));
            Grammar.Parsed aimed = Grammar.parse(List.of(new VellumData(w[0], 1), new VellumData(UNDEAD, 1)));
            check(h, bare.ok() && w[1].equals(bare.effect()), w[0] + " should read as " + w[1] + ", gave " + bare.effect() + " " + bare.reject());
            check(h, aimed.ok() && w[2].equals(aimed.effect()), w[0] + " with a noun should read as " + w[2] + ", gave " + aimed.effect() + " " + aimed.reject());
        }
        h.succeed();
    }

    // w27_threshold_weight. The door crossing source writes Threshold at 0.1, capped at 2 a day.
    public static void w27ThresholdWeight(GameTestHelper h) {
        Tables.Source s = null;
        for (Tables.Source x : Tables.sources("threshold_cross")) s = x;
        check(h, s != null && "atramentum:threshold".equals(s.kind().toString()) && near(s.weight(), 0.1) && near(s.cap(), 2),
            "threshold_cross should write Threshold at 0.1, cap 2");
        h.succeed();
    }
}
