package com.oculifelis.atramentum.trace;

import com.oculifelis.atramentum.data.Tables;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Lived-in rooms from other mods slowly write habit traces. Once a minute every awake room in a loaded chunk writes
 * each {@code room_habit} source whose {@code form} matches, a twentieth of its {@code per_day}, within the kind's daily
 * cap. The first time a room is seen awake it writes its {@code room_wake} sources once; the chunk remembers that.
 * Rooms only ever gain traces here; nothing in this class changes the room.
 */
public final class Rooms {
    private Rooms() {}

    /** Ticks between habit writes: one twentieth of a game day. */
    public static final int PERIOD = 1200;

    /** One room as another mod reports it: its heart, whether it lives, its form, its owner and which blocks it holds. */
    public record Room(BlockPos pos, boolean awake, String form, java.util.UUID owner,
                       java.util.function.Predicate<BlockPos> inside) {}

    /** Every room the finders report in a level. */
    public static List<Room> rooms(ServerLevel level) {
        List<Room> rooms = new ArrayList<>();
        for (var f : FINDERS) rooms.addAll(f.apply(level));
        return rooms;
    }

    /**
     * True when the player is at one of their own awake rooms: inside it when {@code radius} is 0, else within
     * {@code radius} blocks of its heart.
     */
    public static boolean atHome(net.minecraft.world.entity.player.Player player, double radius) {
        if (!(player.level() instanceof ServerLevel level) || FINDERS.isEmpty()) return false;
        BlockPos at = player.blockPosition();
        for (Room r : rooms(level)) {
            if (!r.awake() || r.owner() == null || !r.owner().equals(player.getUUID())) continue;
            if (radius <= 0 ? r.inside().test(at) : r.pos().distSqr(at) <= radius * radius) return true;
        }
        return false;
    }

    /** Finds the rooms in a level. Compat classes add themselves; empty when no room mod is loaded. */
    private static final List<Function<ServerLevel, List<Room>>> FINDERS = new ArrayList<>();

    public static void addFinder(Function<ServerLevel, List<Room>> finder) {
        if (FINDERS.isEmpty()) NeoForge.EVENT_BUS.addListener(Rooms::onLevelTick);
        FINDERS.add(finder);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PERIOD != 0) return;
        settle(level, rooms(level), PERIOD);
    }

    /** Writes the habits of these rooms for {@code ticks} lived-in ticks. Returns the number of rows written. */
    public static int settle(ServerLevel level, List<Room> rooms, long ticks) {
        int written = 0;
        for (Room room : rooms) {
            if (!room.awake() || !level.isLoaded(room.pos())) continue;
            LevelChunk chunk = level.getChunkAt(room.pos());
            TraceStore store = Traces.store(chunk);
            if (store.woken.add(room.pos().asLong())) {
                for (Tables.Source s : Tables.sources("room_wake")) {
                    if (!formMatches(s, room.form()) || Tables.kind(s.kind().toString()) == null) continue;
                    Traces.write(level, room.pos(), s.kind().toString());
                    written++;
                }
                Traces.changed(level, chunk);
            }
            for (Tables.Source s : Tables.sources("room_habit")) {
                Tables.Kind k = Tables.kind(s.kind().toString());
                if (k == null || s.perDay() <= 0 || !formMatches(s, room.form())) continue;
                double weight = s.perDay() * ticks / TraceStore.DAY;
                Traces.write(level, room.pos(), s.kind().toString(), weight, k.dailyCap(), TraceStore.BLACK);
                written++;
            }
        }
        return written;
    }

    private static boolean formMatches(Tables.Source s, String form) {
        return s.form().isEmpty() || s.form().equalsIgnoreCase(form);
    }
}
