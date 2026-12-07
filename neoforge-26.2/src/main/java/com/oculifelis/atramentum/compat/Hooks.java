package com.oculifelis.atramentum.compat;

import com.fundamentum.link.Signals;
import com.fundamentum.port.FId;
import com.oculifelis.atramentum.trace.TraceSources;
import com.oculifelis.atramentum.trace.Traces;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * The Fundamentum hook layer, listening side only. Signals from other mods write traces here, and nothing is published.
 * Every hook id is a plain string, so no partner jar is needed.
 */
public final class Hooks {
    private Hooks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(Hooks::onSmelt);
        NeoForge.EVENT_BUS.addListener(Hooks::onEat);
        NeoForge.EVENT_BUS.addListener(Hooks::onStruck);
        NeoForge.EVENT_BUS.addListener(Hooks::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(Hooks::onLogout);
        NeoForge.EVENT_BUS.addListener(Hooks::onServerStopped);
        for (String[] v : new String[][] {{"vow_sworn", "atramentum:bind"}, {"vow_kept", "atramentum:harvest"},
            {"vow_broken", "atramentum:clash"}}) {
            Signals.listen(FId.of("votum:" + v[0]), s -> {
                if (s.level() != null) Traces.write(s.level(), s.pos(), v[1]);
            });
        }
        Signals.listen(FId.of("campanile:bell_rung"), s -> {
            if (s.level() != null) Traces.write(s.level(), s.pos(), "atramentum:toll");
        });
        Signals.listen(FId.of("campanile:bell_cast"), s -> {
            if (s.level() == null) return;
            var top = Traces.store(s.level().getChunkAt(s.pos())).strongest(com.oculifelis.atramentum.trace.TraceStore.cell(s.pos()),
                Traces.HALF_LIFE, s.level().getGameTime());
            if (top != null && top.kind().equals("atramentum:toll")) s.answer("rung_in_fraction", 1.0);
        });
        Signals.listen(FId.of("fulgurum:cairn_warmed"), s -> {
            if (s.level() != null) Traces.write(s.level(), s.pos(), "atramentum:warm");
        });
        Signals.listen(FId.of("perigee:phase_changed"), s -> {
            if (s.level() == null) return;
            String phase = s.text("phase", s.text("name", s.kind() == null ? "" : s.kind().toString())).toLowerCase(java.util.Locale.ROOT);
            if (phase.contains("waning")) {
                // The phase changes across the dimension. Sample each occupied trace cell once.
                var cells = new java.util.HashSet<Long>();
                for (var observer : s.level().players()) {
                    var at = observer.blockPosition();
                    if (cells.add(com.oculifelis.atramentum.trace.TraceStore.cell(at))) {
                        Traces.write(s.level(), at, "atramentum:waning");
                    }
                }
            }
        });
    }

    /** A text value from a partner readout at a place, or "" when no mod answers. */
    public static String text(ServerLevel level, net.minecraft.core.BlockPos pos, String id, String key) {
        return text(com.fundamentum.link.Readouts.Query.at(level, pos), id, key);
    }

    /** A text value from a partner readout for any query (place, player or stack), or "". */
    public static String text(com.fundamentum.link.Readouts.Query q, String id, String key) {
        try {
            return com.fundamentum.link.Readouts.read(FId.of(id), q).map(r -> r.text(key, "")).orElse("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** The main value of a partner readout at a place, 0 when no mod answers. */
    public static double number(ServerLevel level, net.minecraft.core.BlockPos pos, String id, String key) {
        try {
            return com.fundamentum.link.Readouts.read(FId.of(id), com.fundamentum.link.Readouts.Query.at(level, pos))
                .map(r -> r.value()).orElse(0.0);
        } catch (RuntimeException e) {
            return 0.0;
        }
    }

    /** Each player's last block position. */
    private static final java.util.Map<java.util.UUID, Long> LAST = new java.util.HashMap<>();
    /** A player standing in a doorway: the door cell and the cell they came in from. */
    private static final java.util.Map<java.util.UUID, long[]> IN_DOOR = new java.util.HashMap<>();

    private static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity().level() instanceof ServerLevel level) step(level, event.getEntity(), event.getEntity().blockPosition());
    }

    /**
     * Walking through a sealed doorway (in from one side, out the other) writes through the threshold_cross source.
     * Stepping in and back out the same side does not count. Returns true when a crossing fired. Public for tests.
     */
    public static boolean step(ServerLevel level, net.minecraft.world.entity.player.Player player, net.minecraft.core.BlockPos at) {
        java.util.UUID id = player.getUUID();
        long cur = at.asLong();
        Long prev = LAST.put(id, cur);
        if (prev == null || prev == cur) return false;
        if (level.getBlockState(at).getBlock() instanceof net.minecraft.world.level.block.DoorBlock) {
            IN_DOOR.put(id, new long[] {cur, prev});
            return false;
        }
        long[] entry = IN_DOOR.remove(id);
        if (entry == null || entry[0] != prev || entry[1] == cur) return false;
        net.minecraft.core.BlockPos door = net.minecraft.core.BlockPos.of(entry[0]);
        net.minecraft.core.BlockPos from = net.minecraft.core.BlockPos.of(entry[1]);
        if (at.getX() - door.getX() == from.getX() - door.getX() && at.getZ() - door.getZ() == from.getZ() - door.getZ()) return false;
        if (!com.oculifelis.atramentum.place.WrittenPlaces.sealed(level, door)) return false;
        TraceSources.fire(level, door, "threshold_cross", player, null);
        return true;
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
        IN_DOOR.remove(event.getEntity().getUUID());
    }

    private static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        LAST.clear();
        IN_DOOR.clear();
    }

    /** A quill lying on the ground when lightning hits it becomes a Lightning-Struck Quill. */
    private static void onStruck(net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity ie
            && ie.getItem().is(com.oculifelis.atramentum.item.ModItems.QUILL.get())) {
            ie.setItem(new net.minecraft.world.item.ItemStack(
                com.oculifelis.atramentum.item.ModItems.CRAFT.get("storm_quill").get(), ie.getItem().getCount()));
            event.setCanceled(true);
        }
    }

    private static void onEat(net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof net.minecraft.world.entity.player.Player pl && pl.level() instanceof ServerLevel level
            && event.getItem().has(net.minecraft.core.component.DataComponents.FOOD)) {
            TraceSources.fire(level, pl.blockPosition(), "eat", null, null);
        }
    }

    private static void onSmelt(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level) {
            TraceSources.fire(level, event.getEntity().blockPosition(), "smelt", null, null);
        }
    }
}
