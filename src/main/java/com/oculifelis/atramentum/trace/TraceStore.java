package com.oculifelis.atramentum.trace;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/**
 * The traces of one chunk: up to {@link #MAX_POINTS} points keyed by 4x4x4 cell, each holding a count per kind.
 * Strength is worked out from the count and its age only when read, so nothing here ever ticks. The math takes the
 * half-life lookup as a function so tests can run it with fixed numbers.
 */
public final class TraceStore {
    public static final int MAX_POINTS = 64;
    public static final double DAY = 24000.0;

    /** One kind at one point. */
    public static final class Entry {
        public double count;
        public long last;
        public long day;
        public double dayAdded;
        /** 0 black ink, 1 vermilion (written under a moon), 2 scar (a boss died here). Only ever goes up. */
        public int ink;

        Entry(double count, long last, long day, double dayAdded, int ink) {
            this.count = count;
            this.last = last;
            this.day = day;
            this.dayAdded = dayAdded;
            this.ink = ink;
        }
    }

    public static final int BLACK = 0;
    public static final int VERMILION = 1;
    public static final int SCAR = 2;

    public record EntryData(String kind, double count, long last, long day, double dayAdded, int ink) {
        public static final Codec<EntryData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("kind").forGetter(EntryData::kind),
            Codec.DOUBLE.fieldOf("count").forGetter(EntryData::count),
            Codec.LONG.fieldOf("last").forGetter(EntryData::last),
            Codec.LONG.optionalFieldOf("day", 0L).forGetter(EntryData::day),
            Codec.DOUBLE.optionalFieldOf("day_added", 0.0).forGetter(EntryData::dayAdded),
            Codec.INT.optionalFieldOf("ink", 0).forGetter(EntryData::ink)).apply(i, EntryData::new));
    }

    public record PointData(long cell, List<EntryData> entries) {
        public static final Codec<PointData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.LONG.fieldOf("cell").forGetter(PointData::cell),
            EntryData.CODEC.listOf().fieldOf("kinds").forGetter(PointData::entries)).apply(i, PointData::new));
    }

    public static final MapCodec<TraceStore> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        PointData.CODEC.listOf().fieldOf("points").forGetter(TraceStore::toData),
        Codec.BOOL.optionalFieldOf("seeded", false).forGetter(s -> s.seeded),
        Codec.LONG.listOf().optionalFieldOf("woken", List.of()).forGetter(s -> new ArrayList<>(s.woken)))
        .apply(i, (points, seeded, woken) -> {
            TraceStore s = fromData(points);
            s.seeded = seeded;
            s.woken.addAll(woken);
            return s;
        }));

    /** True once this chunk's ancient traces were laid down, so they are never laid twice. */
    public boolean seeded;

    /** Positions of lived-in rooms in this chunk that already left their one Wake trace. */
    public final java.util.Set<Long> woken = new java.util.LinkedHashSet<>();

    /** A kind and its strength at the moment it was read. */
    public record Reading(String kind, double strength) {}

    private final Map<Long, Map<String, Entry>> points = new LinkedHashMap<>();

    public static long cell(BlockPos pos) {
        return BlockPos.asLong(Mth.floor(pos.getX() / 4.0), Mth.floor(pos.getY() / 4.0), Mth.floor(pos.getZ() / 4.0));
    }

    /** The centre of a cell in world coordinates. */
    public static double[] centre(long cell) {
        return new double[] {BlockPos.getX(cell) * 4 + 2.0, BlockPos.getY(cell) * 4 + 2.0, BlockPos.getZ(cell) * 4 + 2.0};
    }

    public static double strength(double count, long last, double halfLifeDays, long now) {
        long age = Math.max(0, now - last);
        return count * Math.pow(0.5, age / (halfLifeDays * DAY));
    }

    public boolean isEmpty() {
        return this.points.isEmpty();
    }

    public int size() {
        return this.points.size();
    }

    public List<Long> cells() {
        return new ArrayList<>(this.points.keySet());
    }

    /**
     * Adds weight to a kind at a cell, capped per game day. When this makes a 65th point, the weakest point (possibly
     * the new one) merges into its nearest neighbour and every kind's total is kept.
     */
    public void write(long cell, String kind, double weight, double dailyCap, ToDoubleFunction<String> halfLife, long now) {
        write(cell, kind, weight, dailyCap, halfLife, now, BLACK);
    }

    /** {@link #write} in a given ink; an entry keeps the highest ink it was ever written in. */
    public void write(long cell, String kind, double weight, double dailyCap, ToDoubleFunction<String> halfLife, long now,
                      int ink) {
        Map<String, Entry> point = this.points.computeIfAbsent(cell, c -> new HashMap<>());
        prune(point, halfLife, now);
        Entry e = point.get(kind);
        long day = Math.floorDiv(now, 24000L);
        double current = e == null ? 0 : strength(e.count, e.last, halfLife.applyAsDouble(kind), now);
        double added = e != null && e.day == day ? e.dayAdded : 0;
        double inc = Math.max(0, Math.min(weight, dailyCap - added));
        if (e == null) {
            e = new Entry(0, now, day, 0, ink);
            point.put(kind, e);
        }
        e.count = current + inc;
        e.last = now;
        e.day = day;
        e.dayAdded = added + inc;
        e.ink = Math.max(e.ink, ink);
        if (this.points.size() > MAX_POINTS) {
            mergeWeakest(halfLife, now);
        }
    }

    /** Sets a kind directly (tests and merges). */
    public void put(long cell, String kind, double count, long last) {
        put(cell, kind, count, last, BLACK);
    }

    /** Sets a kind directly in a given ink (tests and ancient traces). */
    public void put(long cell, String kind, double count, long last, int ink) {
        this.points.computeIfAbsent(cell, c -> new HashMap<>())
            .put(kind, new Entry(count, last, Math.floorDiv(last, 24000L), 0, ink));
    }

    /** The ink a kind was written in at a cell ({@link #BLACK} when absent). */
    public int ink(long cell, String kind) {
        Map<String, Entry> point = this.points.get(cell);
        Entry e = point == null ? null : point.get(kind);
        return e == null ? BLACK : e.ink;
    }

    /** Every kind at a cell with its strength now, strongest first; kinds under 1 are left out. */
    public List<Reading> read(long cell, ToDoubleFunction<String> halfLife, long now) {
        Map<String, Entry> point = this.points.get(cell);
        List<Reading> out = new ArrayList<>();
        if (point == null) return out;
        for (var e : point.entrySet()) {
            double s = strength(e.getValue().count, e.getValue().last, halfLife.applyAsDouble(e.getKey()), now);
            if (s >= 1) out.add(new Reading(e.getKey(), s));
        }
        out.sort((a, b) -> Double.compare(b.strength(), a.strength()));
        return out;
    }

    /** Strength of one kind at a cell (0 when absent). */
    public double strength(long cell, String kind, ToDoubleFunction<String> halfLife, long now) {
        Map<String, Entry> point = this.points.get(cell);
        Entry e = point == null ? null : point.get(kind);
        return e == null ? 0 : strength(e.count, e.last, halfLife.applyAsDouble(kind), now);
    }

    /** The point's strongest kind (ties go to the most recently written), or null. */
    public Reading strongest(long cell, ToDoubleFunction<String> halfLife, long now) {
        Map<String, Entry> point = this.points.get(cell);
        if (point == null) return null;
        String best = null;
        double bestS = -1;
        long bestLast = Long.MIN_VALUE;
        for (var e : point.entrySet()) {
            double s = strength(e.getValue().count, e.getValue().last, halfLife.applyAsDouble(e.getKey()), now);
            if (s > bestS + 1e-9 || (Math.abs(s - bestS) <= 1e-9 && e.getValue().last > bestLast)) {
                best = e.getKey();
                bestS = s;
                bestLast = e.getValue().last;
            }
        }
        return best == null ? null : new Reading(best, bestS);
    }

    /** Removes one kind from a point; the point goes when it is empty. */
    public void remove(long cell, String kind) {
        Map<String, Entry> point = this.points.get(cell);
        if (point == null) return;
        point.remove(kind);
        if (point.isEmpty()) this.points.remove(cell);
    }

    /** The summed strength of a kind over every point. */
    public double total(String kind, ToDoubleFunction<String> halfLife, long now) {
        double sum = 0;
        for (var p : this.points.values()) {
            Entry e = p.get(kind);
            if (e != null) sum += strength(e.count, e.last, halfLife.applyAsDouble(kind), now);
        }
        return sum;
    }

    private static void prune(Map<String, Entry> point, ToDoubleFunction<String> halfLife, long now) {
        point.entrySet().removeIf(e ->
            e.getValue().count > 0 && strength(e.getValue().count, e.getValue().last, halfLife.applyAsDouble(e.getKey()), now) < 1);
    }

    private static double pointStrength(Map<String, Entry> point, ToDoubleFunction<String> halfLife, long now) {
        double sum = 0;
        for (var e : point.entrySet()) {
            sum += strength(e.getValue().count, e.getValue().last, halfLife.applyAsDouble(e.getKey()), now);
        }
        return sum;
    }

    private void mergeWeakest(ToDoubleFunction<String> halfLife, long now) {
        long weakest = 0;
        double weakestS = Double.MAX_VALUE;
        for (var p : this.points.entrySet()) {
            double s = pointStrength(p.getValue(), halfLife, now);
            if (s < weakestS) {
                weakestS = s;
                weakest = p.getKey();
            }
        }
        long nearest = 0;
        long bestD = Long.MAX_VALUE;
        for (long c : this.points.keySet()) {
            if (c == weakest) continue;
            long dx = BlockPos.getX(c) - BlockPos.getX(weakest);
            long dy = BlockPos.getY(c) - BlockPos.getY(weakest);
            long dz = BlockPos.getZ(c) - BlockPos.getZ(weakest);
            long d = dx * dx + dy * dy + dz * dz;
            if (d < bestD) {
                bestD = d;
                nearest = c;
            }
        }
        Map<String, Entry> from = this.points.remove(weakest);
        Map<String, Entry> into = this.points.get(nearest);
        for (var e : from.entrySet()) {
            double hl = halfLife.applyAsDouble(e.getKey());
            double add = strength(e.getValue().count, e.getValue().last, hl, now);
            Entry t = into.get(e.getKey());
            if (t == null) {
                into.put(e.getKey(), new Entry(add, now, e.getValue().day, e.getValue().dayAdded, e.getValue().ink));
            } else {
                t.count = strength(t.count, t.last, hl, now) + add;
                t.last = now;
                t.ink = Math.max(t.ink, e.getValue().ink);
                if (e.getValue().day == t.day) t.dayAdded = Math.max(t.dayAdded, e.getValue().dayAdded);
            }
        }
    }

    public List<PointData> toData() {
        List<PointData> out = new ArrayList<>();
        for (var p : this.points.entrySet()) {
            List<EntryData> entries = new ArrayList<>();
            p.getValue().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(e ->
                entries.add(new EntryData(e.getKey(), e.getValue().count, e.getValue().last, e.getValue().day, e.getValue().dayAdded,
                    e.getValue().ink)));
            out.add(new PointData(p.getKey(), entries));
        }
        return out;
    }

    public static TraceStore fromData(List<PointData> data) {
        TraceStore store = new TraceStore();
        for (PointData p : data) {
            Map<String, Entry> point = new HashMap<>();
            for (EntryData e : p.entries()) point.put(e.kind(), new Entry(e.count(), e.last(), e.day(), e.dayAdded(), e.ink()));
            if (!point.isEmpty()) store.points.put(p.cell(), point);
        }
        return store;
    }
}
