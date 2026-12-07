package com.oculifelis.atramentum.client;

import com.mojang.logging.LogUtils;
import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.item.ModItems;
import com.oculifelis.atramentum.trace.ClientTraceCache;
import com.oculifelis.atramentum.trace.TraceSync;
import com.oculifelis.atramentum.trace.Traces;
import java.util.function.Consumer;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Dev client check, inert unless the JVM runs with -Datramentum.clienttest=true (only the Gradle dev run passes it, with
 * -Pclienttest; see tools/run_client_test.sh). It makes a fresh creative superflat world off screen and muted, wears the
 * Reading Glass, writes a row of traces in front of the player, checks they reach the client, takes screenshots holding
 * each item, logs "ATRTEST" lines and stops the client.
 */
@Mod(value = Atramentum.ID, dist = Dist.CLIENT)
public final class ClientAutotest {
    private static final boolean ON = Boolean.getBoolean("atramentum.clienttest");
    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "atrtest";
    private static final long TIMEOUT_NANOS = 5L * 60L * 1_000_000_000L;
    private static final String[] KINDS = {"ember", "frost", "storm", "echo", "watch", "trade", "harvest"};
    private static final String[] HELD = {"codex", "quill", "stylus", "reading_glass", "blank_vellum", "inscribed_vellum"};

    private static boolean creating, finished, offScreen;
    private static long titleAt;
    private static int idleTicks, worldTicks;

    public ClientAutotest(IEventBus modBus) {
        if (!ON) return;
        if (Boolean.getBoolean("atramentum.pageshots")) {
            LOG.info("ATRSHOT armed");
            NeoForge.EVENT_BUS.addListener(PageShots::tick);
            NeoForge.EVENT_BUS.addListener(PageShots::onScreenRender);
            return;
        }
        LOG.info("ATRTEST armed");
        NeoForge.EVENT_BUS.addListener(ClientAutotest::tick);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || finished) return;
        if (!offScreen) {
            offScreen = true; // shots read the framebuffer, so the window lives off screen
            org.lwjgl.glfw.GLFW.glfwSetWindowPos(mc.getWindow().handle(), -4000, -4000);
        }
        if (titleAt != 0 && System.nanoTime() - titleAt > TIMEOUT_NANOS) {
            LOG.info("ATRTEST timeout");
            finish(mc);
            return;
        }
        try {
            step(mc);
        } catch (Throwable t) {
            LOG.error("ATRTEST step failed", t);
        }
    }

    private static void step(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.gui.screen() != null && !(mc.gui.screen() instanceof TitleScreen) && mc.gui.overlay() == null && ++idleTicks > 200) {
                LOG.info("ATRTEST dismissing {}", mc.gui.screen().getClass().getName());
                mc.gui.setScreen(new TitleScreen());
                idleTicks = 0;
            }
            if (!creating && mc.gui.screen() instanceof TitleScreen title && mc.gui.overlay() == null) {
                creating = true;
                titleAt = System.nanoTime();
                LOG.info("ATRTEST title");
                mc.options.pauseOnLostFocus = false;
                mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
                mc.options.framerateLimit().set(30);
                mc.options.renderDistance().set(4);
                mc.options.simulationDistance().set(5);
                deleteOldWorld(mc);
                LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261115L, false, false),
                        WorldPresets::createTestWorldDimensions, title);
            }
            return;
        }
        if (mc.gui.screen() instanceof PauseScreen) mc.gui.setScreen(null);
        worldTicks++;
        if (worldTicks == 1) {
            LOG.info("ATRTEST joined");
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            commands(mc, "time set noon", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "tp @a 0.5 -60 0.5 0 40", "clear @a");
        } else if (worldTicks == 30) {
            onServer(mc, ClientAutotest::wearAndWrite);
        } else if (worldTicks == 90) {
            long chunks = ClientTraceCache.all().values().stream().filter(s -> !s.isEmpty()).count();
            LOG.info("ATRTEST client wears={} chunksWithTraces={}", TraceSync.wearsGlass(mc.player), chunks);
            LOG.info("ATRTEST {} trace sync", chunks > 0 ? "PASS" : "FAIL");
        }
        int start = 100, gap = 25;
        for (int i = 0; i < HELD.length; i++) {
            int t = start + i * gap;
            if (worldTicks == t) commands(mc, "item replace entity @a weapon.mainhand with atramentum:" + HELD[i]);
            else if (worldTicks == t + 15) shot(mc, HELD[i]);
        }
        int end = start + HELD.length * gap;
        if (worldTicks == end) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        } else if (worldTicks == end + 20) {
            shot(mc, "worn_front");
            mc.options.setCameraType(CameraType.FIRST_PERSON);
        } else if (worldTicks == end + 30) {
            LOG.info("ATRTEST done");
            finish(mc);
        }
    }

    /** Puts the Reading Glass in the head slot and writes each kind a few times in a row four blocks ahead. */
    private static void wearAndWrite(ServerPlayer p) {
        CuriosApi.getCuriosInventory(p).ifPresent(inv -> inv.setEquippedCurio("head", 0, new ItemStack(ModItems.READING_GLASS.get())));
        LOG.info("ATRTEST server wears={}", TraceSync.wearsGlass(p));
        for (int i = 0; i < KINDS.length; i++) {
            BlockPos pos = new BlockPos(i - 3, -60, 4);
            for (int n = 0; n < 6; n++) Traces.write(p.level(), pos, Atramentum.ID + ":" + KINDS[i]);
        }
        TraceSync.sendAround(p);
        LOG.info("ATRTEST wrote {} kinds", KINDS.length);
    }

    private static void commands(Minecraft mc, String... commands) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> {
            for (String c : commands) {
                LOG.info("ATRTEST /{}", c);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
            }
        });
    }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> job) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> {
            if (server.getPlayerList().getPlayers().isEmpty()) {
                LOG.error("ATRTEST no server player");
                return;
            }
            try {
                job.accept(server.getPlayerList().getPlayers().get(0));
            } catch (Throwable t) {
                LOG.error("ATRTEST server job failed", t);
            }
        });
    }

    private static void deleteOldWorld(Minecraft mc) {
        LevelStorageSource source = mc.getLevelSource();
        if (!source.levelExists(WORLD)) return;
        try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
            access.deleteLevel();
        } catch (Exception e) {
            LOG.warn("ATRTEST could not delete old world", e);
        }
    }

    private static void shot(Minecraft mc, String view) {
        String name = "atrtest_" + view + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
        LOG.info("ATRTEST shot {} held={}", name, mc.player.getMainHandItem());
    }

    private static void finish(Minecraft mc) {
        finished = true;
        LOG.info("ATRTEST stopping client");
        mc.stop();
    }
}
