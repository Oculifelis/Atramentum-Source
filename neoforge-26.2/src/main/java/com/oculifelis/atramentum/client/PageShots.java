package com.oculifelis.atramentum.client;

import com.mojang.logging.LogUtils;
import com.oculifelis.atramentum.item.ModItems;
import com.oculifelis.atramentum.item.VellumData;
import com.oculifelis.atramentum.place.WrittenPlaces;
import com.oculifelis.atramentum.trace.TraceStore;
import com.oculifelis.atramentum.trace.TraceSync;
import com.oculifelis.atramentum.trace.Traces;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.slf4j.Logger;
import top.theillusivec4.curios.api.CuriosApi;

/**
 * Dev-only page screenshots, inert unless the JVM runs with -Datramentum.pageshots=true (Gradle -Ppageshots, see
 * tools/run_page_shots.sh). Same hidden, muted, off-screen client as {@link ClientAutotest}, but a normal world at
 * 1600x900: a field of runes seen through the Reading Glass after a fight, a Written Place, the Codex tooltip and the JEI
 * pages. Shots land in run/client/screenshots/atrshot_*.png.
 */
final class PageShots {
    private PageShots() {}

    private static final Logger LOG = LogUtils.getLogger();
    private static final String WORLD = "atrshots";
    private static final long TIMEOUT_NANOS = 6L * 60L * 1_000_000_000L;

    private static boolean creating, finished, sized;
    private static long titleAt;
    private static int idleTicks, worldTicks;
    private static BlockPos origin = BlockPos.ZERO, placeView = BlockPos.ZERO;
    private static int tipSlot = -1;

    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || finished) return;
        if (!sized) {
            sized = true; // off screen and fixed size; shots read the framebuffer
            long h = mc.getWindow().handle();
            org.lwjgl.glfw.GLFW.glfwSetWindowPos(h, -4000, -4000);
            org.lwjgl.glfw.GLFW.glfwSetWindowSize(h, 1600, 900);
        }
        if (titleAt != 0 && System.nanoTime() - titleAt > TIMEOUT_NANOS) {
            LOG.info("ATRSHOT timeout");
            finish(mc);
            return;
        }
        try {
            step(mc);
        } catch (Throwable t) {
            LOG.error("ATRSHOT step failed", t);
        }
    }

    /** Draws the item tooltip over the chosen inventory slot, as if the cursor rested there. */
    static void onScreenRender(ScreenEvent.Render.Pre event) {
        if (tipSlot < 0 || !(event.getScreen() instanceof InventoryScreen inv)) return;
        Minecraft mc = Minecraft.getInstance();
        var slot = inv.getMenu().getSlot(tipSlot);
        if (!slot.hasItem()) return;
        int x = inv.getGuiLeft() + slot.x + 8, y = inv.getGuiTop() + slot.y + 8;
        event.getGuiGraphics().setTooltipForNextFrame(mc.font, slot.getItem(), x, y);
    }

    private static void step(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            if (!creating && mc.gui.screen() != null && !(mc.gui.screen() instanceof TitleScreen) && mc.gui.overlay() == null && ++idleTicks > 200) {
                mc.gui.setScreen(new TitleScreen());
                idleTicks = 0;
            }
            if (!creating && mc.gui.screen() instanceof TitleScreen title && mc.gui.overlay() == null) {
                creating = true;
                titleAt = System.nanoTime();
                LOG.info("ATRSHOT title");
                mc.options.pauseOnLostFocus = false;
                mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0.0);
                mc.options.renderDistance().set(8);
                mc.options.simulationDistance().set(5);
                mc.options.tutorialStep = net.minecraft.client.tutorial.TutorialSteps.NONE;
                deleteOldWorld(mc);
                LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(31415926L, false, false),
                        WorldPresets::createNormalWorldDimensions, title);
            }
            return;
        }
        if (mc.gui.screen() instanceof PauseScreen) mc.gui.setScreen(null);
        mc.gui.toastManager().clear();
        int t = ++worldTicks;
        if (t == 1) {
            LOG.info("ATRSHOT joined");
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            commands(mc, "time set 6000", "weather clear", "gamerule advance_time false", "gamerule advance_weather false",
                    "gamerule spawn_mobs false", "clear @a", "kill @e[type=!player,type=!item]");
        } else if (t == 40) {
            onServer(mc, PageShots::buildScene);
        } else if (t == 140) {
            if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            commands(mc, "kill @e[type=!player,type=!item]");
        }
        // Runes at noon and at dusk, four headings each.
        int[] yaws = {0, 90, 180, 270};
        for (int i = 0; i < yaws.length; i++) {
            if (t == 150 + i * 15) look(mc, yaws[i], 30);
            if (t == 160 + i * 15) shot(mc, "runes_noon_" + yaws[i]);
        }
        if (t == 215) commands(mc, "time set 12200", "kill @e[type=!player,type=!item]");
        for (int i = 0; i < yaws.length; i++) {
            if (t == 240 + i * 15) look(mc, yaws[i], 30);
            if (t == 250 + i * 15) shot(mc, "runes_dusk_" + yaws[i]);
        }
        if (t == 305) {
            onServer(mc, sp -> {
                CuriosApi.getCuriosInventory(sp).ifPresent(inv -> inv.setEquippedCurio("head", 0, ItemStack.EMPTY));
                sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            });
            commands(mc, "time set 6000", "gamemode survival @a", "tp @a " + (placeView.getX() + 0.5) + " " + placeView.getY() + " " + (placeView.getZ() + 0.5) + " 180 42");
        } else if (t == 350) {
            look(mc, 180, 55);
        } else if (t == 360) {
            shot(mc, "place");
        } else if (t == 365) {
            look(mc, 180, 35);
        } else if (t == 375) {
            shot(mc, "place_far");
            commands(mc, "tp @a " + (origin.getX() + 0.5) + " " + (origin.getY() - 3) + " " + (origin.getZ() + 0.5) + " 0 18");
        } else if (t == 400) {
            if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
            onServer(mc, PageShots::fillInventory);
        } else if (t == 420) {
            mc.gui.setScreen(new InventoryScreen(mc.player));
            tipSlot = 36; // hotbar 0: the Codex
            LOG.info("ATRSHOT screen {} creative={}", mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName(), mc.player.hasInfiniteMaterials());
        } else if (t == 440) {
            shot(mc, "codex_tip");
            tipSlot = 37; // hotbar 1: a Strike page
        } else if (t == 455) {
            shot(mc, "vellum_tip");
            tipSlot = -1;
        } else if (t == 460) {
            mc.gui.setScreen(null);
            com.oculifelis.atramentum.compat.jei.AtramentumJeiPlugin.testShow("undead");
        } else if (t == 490) {
            shot(mc, "jei_undead");
            com.oculifelis.atramentum.compat.jei.AtramentumJeiPlugin.testShow("grammar");
        } else if (t == 515) {
            shot(mc, "jei_grammar");
            com.oculifelis.atramentum.compat.jei.AtramentumJeiPlugin.testShow("memory");
        } else if (t == 540) {
            shot(mc, "jei_memory");
            mc.gui.setScreen(null);
        } else if (t == 550) {
            openCurios(mc);
        } else if (t == 570) {
            LOG.info("ATRSHOT curios screen {}", mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName());
            shot(mc, "curios_slots");
        } else if (t == 580) {
            LOG.info("ATRSHOT done");
            finish(mc);
        }
    }

    /** Opens the Curios screen the same way its inventory button does (the Codex sits in the hotbar, so its slot is empty). */
    private static void openCurios(Minecraft mc) {
        try {
            Class<?> c = Class.forName("top.theillusivec4.curios.common.network.client.CPacketOpenCurios");
            Object payload = c.getConstructor(ItemStack.class).newInstance(ItemStack.EMPTY);
            mc.getConnection().send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    (net.minecraft.network.protocol.common.custom.CustomPacketPayload) payload));
        } catch (ReflectiveOperationException e) {
            LOG.error("ATRSHOT could not open the Curios screen", e);
        }
    }

    private static void look(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        mc.player.yRotO = yaw;
        mc.player.xRotO = pitch;
        mc.player.setYHeadRot(yaw);
    }

    private static int surface(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Stands the player at spawn, wears the Glass, writes a field of traces around (a fight ahead), and one Written Place. */
    private static void buildScene(ServerPlayer p) {
        ServerLevel level = p.level();
        int x0 = p.blockPosition().getX(), z0 = p.blockPosition().getZ();
        clearTrees(level, x0, z0, 22);
        origin = new BlockPos(x0, surface(level, x0, z0) + 3, z0);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.connection.teleport(x0 + 0.5, origin.getY(), z0 + 0.5, 0, 30);
        CuriosApi.getCuriosInventory(p).ifPresent(inv -> inv.setEquippedCurio("head", 0, new ItemStack(ModItems.READING_GLASS.get())));
        java.util.Random rnd = new java.util.Random(7);
        int cells = 0;
        for (int dx = -16; dx <= 16; dx += 4) {
            for (int dz = -16; dz <= 16; dz += 4) {
                if (Math.abs(dx) < 4 && Math.abs(dz) < 4) continue;
                if (dz <= -4 && Math.abs(dx) <= 8) continue;
                if (rnd.nextInt(5) == 0) continue;
                int x = x0 + dx + rnd.nextInt(3) - 1, z = z0 + dz + rnd.nextInt(3) - 1;
                int s = surface(level, x, z);
                int y = Math.floorMod(s, 4) >= 2 ? s + 2 : s;
                String kind;
                if (dz >= 4 && Math.abs(dx) <= 8) kind = rnd.nextInt(3) == 0 ? "atramentum:clash" : "atramentum:battle/undead";
                else if (dx >= 8) kind = rnd.nextBoolean() ? "atramentum:harvest" : "atramentum:battle/beast";
                else if (dx <= -8) kind = new String[] {"atramentum:slept", "atramentum:ember", "atramentum:frost"}[rnd.nextInt(3)];
                else kind = new String[] {"atramentum:storm", "atramentum:echo", "atramentum:mining", "atramentum:watch"}[rnd.nextInt(4)];
                double weight = new double[] {300, 300, 90, 30}[Math.min(3, (Math.abs(dx) + Math.abs(dz)) / 12 + rnd.nextInt(2))];
                Traces.write(level, new BlockPos(x, y, z), kind, weight, 1e9, TraceStore.BLACK);
                cells++;
            }
        }
        // What a fight leaves on the ground.
        String[] drops = {"rotten_flesh", "rotten_flesh", "bone", "arrow", "rotten_flesh", "iron_ingot", "rotten_flesh"};
        for (int i = 0; i < drops.length; i++) {
            int x = x0 - 3 + rnd.nextInt(7), z = z0 + 5 + rnd.nextInt(6);
            double y = surface(level, x, z);
            command(level, "summon item " + (x + rnd.nextDouble()) + " " + y + " " + (z + rnd.nextDouble())
                    + " {Item:{id:\"minecraft:" + drops[i] + "\",count:1},PickupDelay:32767,Age:-32768}");
        }
        // A Written Place on dry ground in the clearing behind the player (the Glass comes off for that shot).
        int px = x0, pz = z0 - 9;
        BlockPos block = new BlockPos(px, level.getHeight(Heightmap.Types.OCEAN_FLOOR, px, pz) - 1, pz);
        for (int bx = -1; bx <= 1; bx++) for (int bz = -1; bz <= 1; bz++) {
            BlockPos b = block.offset(bx, 0, bz);
            level.setBlockAndUpdate(b, Blocks.STONE_BRICKS.defaultBlockState());
            for (int up = 1; up <= 4; up++) level.setBlockAndUpdate(b.above(up), Blocks.AIR.defaultBlockState());
        }
        var r1 = WrittenPlaces.write(level, block, Direction.UP, new VellumData("atramentum:harvest", 2, 0));
        var r2 = WrittenPlaces.write(level, block, Direction.UP, new VellumData("atramentum:battle/beast", 2, 0));
        placeView = new BlockPos(px, block.getY() + 1, pz + 2);
        // Keep the area behind the player free of runes so the Place reads on its own.
        TraceSync.sendAround(p);
        LOG.info("ATRSHOT scene origin={} cells={} place={} {} {}", origin, cells, block, r1, r2);
    }

    /** Removes trees and tall plants in a circle so the camera sees open ground; the forest beyond stays as a backdrop. */
    private static void clearTrees(ServerLevel level, int x0, int z0, int r) {
        int removed = 0;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (dx * dx + dz * dz > r * r) continue;
            int x = x0 + dx, z = z0 + dz;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
            for (int y = top + 1; y >= ground - 8; y--) {
                BlockPos b = new BlockPos(x, y, z);
                var st = level.getBlockState(b);
                if (st.is(net.minecraft.tags.BlockTags.LEAVES) || st.is(net.minecraft.tags.BlockTags.LOGS)
                        || st.is(net.minecraft.tags.BlockTags.FLOWERS) || st.is(Blocks.SHORT_GRASS) || st.is(Blocks.TALL_GRASS)
                        || (st.canBeReplaced() && st.getFluidState().isEmpty() && !st.isAir())) {
                    level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
                    removed++;
                }
            }
        }
        LOG.info("ATRSHOT cleared {} blocks", removed);
    }

    private static void fillInventory(ServerPlayer p) {
        ItemStack codex = new ItemStack(ModItems.CODEX.get());
        com.oculifelis.atramentum.item.CodexItem.bind(codex, new VellumData("atramentum:clash", 2, 0));
        com.oculifelis.atramentum.item.CodexItem.bind(codex, new VellumData("atramentum:battle/undead", 2, 0));
        var inv = p.getInventory();
        inv.setItem(0, codex);
        inv.setItem(1, ModItems.vellum("atramentum:clash", 1));
        inv.setItem(2, ModItems.vellum("atramentum:battle/undead", 3));
        inv.setItem(3, ModItems.vellum("atramentum:harvest", 2, 1));
        inv.setItem(4, new ItemStack(ModItems.STYLUS.get()));
        inv.setItem(5, new ItemStack(ModItems.QUILL.get()));
        inv.setItem(6, new ItemStack(ModItems.BLANK_VELLUM.get(), 12));
        inv.setItem(9, ModItems.vellum("atramentum:storm", 0));
        inv.setItem(10, ModItems.vellum("atramentum:battle/beast", 2));
        inv.setItem(11, ModItems.vellum("atramentum:slept", 1));
        LOG.info("ATRSHOT inventory filled");
    }

    private static void command(ServerLevel level, String c) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), c);
    }

    private static void commands(Minecraft mc, String... commands) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> {
            for (String c : commands) {
                LOG.info("ATRSHOT /{}", c);
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
            }
        });
    }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> job) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) return;
        server.execute(() -> {
            List<ServerPlayer> players = server.getPlayerList().getPlayers();
            if (players.isEmpty()) {
                LOG.error("ATRSHOT no server player");
                return;
            }
            try {
                job.accept(players.get(0));
            } catch (Throwable t) {
                LOG.error("ATRSHOT server job failed", t);
            }
        });
    }

    private static void deleteOldWorld(Minecraft mc) {
        LevelStorageSource source = mc.getLevelSource();
        if (!source.levelExists(WORLD)) return;
        try (LevelStorageSource.LevelStorageAccess access = source.createAccess(WORLD)) {
            access.deleteLevel();
        } catch (Exception e) {
            LOG.warn("ATRSHOT could not delete old world", e);
        }
    }

    private static void shot(Minecraft mc, String view) {
        String name = "atrshot_" + view + ".png";
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, msg -> { });
        LOG.info("ATRSHOT shot {}", name);
    }

    private static void finish(Minecraft mc) {
        finished = true;
        LOG.info("ATRSHOT stopping client");
        mc.stop();
    }
}
