package com.oculifelis.atramentum.data;

import com.fundamentum.data.DataTable;
import com.fundamentum.data.DataTables;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oculifelis.atramentum.Atramentum;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;

/** Every table packs can change, read through Fundamentum DataTables from {@code data/<ns>/atramentum/<table>/}. */
public final class Tables {
    /** A trace kind: the word it reads as, its part of speech and how it fades. */
    public record Kind(String word, String part, int colour, double weight, double dailyCap, double halfLifeDays, int glyph,
                       String creature, String element) {
        public boolean isVerb() { return "verb".equals(part); }
        public boolean isNoun() { return "noun".equals(part); }
        public boolean isAdjective() { return "adjective".equals(part); }
    }

    /**
     * Which event writes which kind. {@code entityTag}/{@code blockTag}/{@code damageTag} may be empty; a value starting
     * with '#' is a tag, anything else one id. {@code moon} = only while a Fundamentum moon is up. {@code form} and
     * {@code perDay} are for lived-in room events: the room form the row needs and how much it writes per game day.
     * {@code stat} is for the {@code stat} event: the statistic as {@code type/value}, such as
     * {@code minecraft:custom/minecraft:raid_win}. {@code label} is an optional lang key JEI shows in place of the event.
     * {@code weight} and {@code daily_cap}, when above 0, replace the kind's own for this source.
     */
    public record Source(String event, Identifier kind, String entityTag, String blockTag, String damageTag, boolean moon,
                         int order, String form, double perDay, String stat, String label, double weight, double cap) {
        public Source(String event, Identifier kind, String entityTag, String blockTag, String damageTag, boolean moon,
                      int order) {
            this(event, kind, entityTag, blockTag, damageTag, moon, order, "", 0, "", "", 0, 0);
        }
    }

    /** How far a Written Place of a tier reaches and how many in-game days its ink lasts. */
    public record Place(String tier, double radius, double inkDays) {}

    /** A boss (entity id or #tag) and the scar kind its death leaves. */
    public record Scar(String entity, Identifier kind) {}

    /**
     * Ancient traces: inside a structure ({@code structure} id or #tag), {@code perChunk} random cells of each chunk it
     * covers get {@code count} of {@code kind} the first time the chunk loads.
     */
    public record Ancient(String structure, Identifier kind, double count, int perChunk) {}

    /** A strength tier. Index 0 is the weakest that can be scraped. */
    public record Tier(String name, double threshold, float alpha, double multiplier) {}

    /**
     * A sentence: verb + optional noun + optional adjective ("" for none, "*" for any) to an effect with per-tier stats.
     */
    public record Sentence(String verb, String noun, String adjective, String effect, JsonObject stats, JsonObject tiers,
                           List<String> scale) {}

    public static final DataTable<Kind> KINDS = DataTables
        .register(Atramentum.id("trace_kinds"), "atramentum/trace_kinds", Tables::kind).synced();
    public static final DataTable<Source> SOURCES = DataTables
        .register(Atramentum.id("sources"), "atramentum/sources", Tables::source).synced();
    public static final DataTable<Tier> TIERS = DataTables
        .register(Atramentum.id("tiers"), "atramentum/tiers", Tables::tier).synced();
    public static final DataTable<Sentence> GRAMMAR = DataTables
        .register(Atramentum.id("grammar"), "atramentum/grammar", Tables::sentence).synced();
    public static final DataTable<Place> PLACES = DataTables
        .register(Atramentum.id("places"), "atramentum/places", Tables::place).synced();

    public static final DataTable<Scar> SCARS = DataTables
        .register(Atramentum.id("scars"), "atramentum/scars", Tables::scar).synced();
    public static final DataTable<Ancient> ANCIENT = DataTables
        .register(Atramentum.id("ancient"), "atramentum/ancient", Tables::ancient).synced();

    /** A free-form row of one of the craft tables (inks, treatments, rubbings, surfaces, markers, concord). */
    public record Row(JsonObject json) {
        public String str(String f, String d) { return Tables.str(this.json, f, d); }
        public double num(String f, double d) { return Tables.num(this.json, f, d); }
        public boolean bool(String f) { return Tables.bool(this.json, f); }
        public boolean has(String f) { return this.json.has(f); }
        public List<String> list(String f) {
            List<String> out = new ArrayList<>();
            if (this.json.has(f)) this.json.getAsJsonArray(f).forEach(e -> out.add(e.getAsString()));
            return out;
        }
    }

    public static final DataTable<Row> INKS = DataTables.register(Atramentum.id("inks"), "atramentum/inks", Row::new).synced();
    public static final DataTable<Row> TREATMENTS = DataTables
        .register(Atramentum.id("treatments"), "atramentum/treatments", Row::new).synced();
    public static final DataTable<Row> RUBBINGS = DataTables
        .register(Atramentum.id("rubbings"), "atramentum/rubbings", Row::new).synced();
    public static final DataTable<Row> SURFACES = DataTables
        .register(Atramentum.id("surfaces"), "atramentum/surfaces", Row::new).synced();
    public static final DataTable<Row> MARKERS = DataTables
        .register(Atramentum.id("markers"), "atramentum/markers", Row::new).synced();
    public static final DataTable<Row> CONCORD = DataTables
        .register(Atramentum.id("concord"), "atramentum/concord", Row::new).synced();

    /** The ink row with this id ("iron_gall" when unknown or empty). */
    public static Row ink(String id) {
        for (Map.Entry<Identifier, Row> e : INKS.entries().entrySet()) if (e.getKey().getPath().equals(id)) return e.getValue();
        return INKS.entries().isEmpty() ? new Row(new JsonObject()) : INKS.entries().values().iterator().next();
    }

    /** Ink ids sorted by their {@code well} order, the index an Ink Well block stores. */
    public static List<String> inkIds() {
        List<Map.Entry<Identifier, Row>> l = new ArrayList<>(INKS.entries().entrySet());
        l.sort(Comparator.comparingDouble((Map.Entry<Identifier, Row> e) -> e.getValue().num("well", 99))
            .thenComparing(e -> e.getKey().getPath()));
        List<String> out = new ArrayList<>();
        for (Map.Entry<Identifier, Row> e : l) out.add(e.getKey().getPath());
        return out;
    }

    /** The ink whose item id is {@code item}, or null. */
    public static String inkOfItem(String item) {
        for (Map.Entry<Identifier, Row> e : INKS.entries().entrySet()) {
            if (e.getValue().str("item", "").equals(item)) return e.getKey().getPath();
        }
        return null;
    }

    /** The surface rule of a written style ("etched", "lamp"...), or null for the plain style. */
    public static Row surface(String style) {
        if (style == null || style.isEmpty()) return null;
        for (Map.Entry<Identifier, Row> e : SURFACES.entries().entrySet()) if (e.getKey().getPath().equals(style)) return e.getValue();
        return null;
    }

    /** The treatment row of a craft item, or null. */
    public static Row treatment(String id) {
        for (Map.Entry<Identifier, Row> e : TREATMENTS.entries().entrySet()) if (e.getKey().getPath().equals(id)) return e.getValue();
        return null;
    }

    public static boolean inkFlag(String ink, String flag) {
        return ink != null && ink(ink).list("flags").contains(flag);
    }

    public static void init() {}

    public static List<Scar> scars() {
        return new ArrayList<>(SCARS.entries().values());
    }

    public static List<Ancient> ancient() {
        return new ArrayList<>(ANCIENT.entries().values());
    }

    public static Kind kind(String id) {
        Identifier key = Identifier.tryParse(id);
        return key == null ? null : KINDS.get(key);
    }

    public static double halfLife(String id) {
        Kind k = kind(id);
        return k == null ? 10 : k.halfLifeDays();
    }

    /** The kind id whose word this is, or null. */
    public static String byWord(String word) {
        for (var e : KINDS.entries().entrySet()) {
            if (e.getValue().word().equals(word)) return e.getKey().toString();
        }
        return null;
    }

    public static List<Tier> tiers() {
        List<Tier> out = new ArrayList<>(TIERS.entries().values());
        out.sort(Comparator.comparingDouble(Tier::threshold));
        if (out.isEmpty()) {
            out.add(new Tier("faint", 4, 0.25F, 1.0));
            out.add(new Tier("clear", 16, 0.45F, 1.6));
            out.add(new Tier("deep", 64, 0.7F, 2.4));
            out.add(new Tier("indelible", 256, 1.0F, 3.5));
        }
        return out;
    }

    /** The tier index for a strength, or -1 when it is under the first tier. */
    public static int tierIndex(double strength) {
        List<Tier> t = tiers();
        int index = -1;
        for (int i = 0; i < t.size(); i++) {
            if (strength >= t.get(i).threshold()) index = i;
        }
        return index;
    }

    public static Tier tier(int index) {
        List<Tier> t = tiers();
        return t.get(Math.max(0, Math.min(t.size() - 1, index)));
    }

    /** The Written Place numbers for a tier index, with built-in defaults when no pack row names that tier. */
    public static Place place(int tierIndex) {
        String name = tier(tierIndex).name();
        for (Place p : PLACES.entries().values()) {
            if (p.tier().equals(name)) return p;
        }
        return switch (Math.max(0, Math.min(3, tierIndex))) {
            case 0 -> new Place(name, 4, 3);
            case 1 -> new Place(name, 6, 5);
            case 2 -> new Place(name, 8, 8);
            default -> new Place(name, 12, 16);
        };
    }

    public static List<Source> sources(String event) {
        List<Source> out = new ArrayList<>();
        for (Source s : SOURCES.entries().values()) {
            if (s.event().equals(event)) out.add(s);
        }
        out.sort(Comparator.comparingInt(Source::order));
        return out;
    }

    public static Map<Identifier, Sentence> sentences() {
        return GRAMMAR.entries();
    }

    private static Kind kind(JsonObject j) {
        return new Kind(str(j, "word", "?"), str(j, "part", "verb"), colour(str(j, "colour", "#2b2118")), num(j, "weight", 1),
            num(j, "daily_cap", 16), num(j, "half_life_days", 10), (int) num(j, "glyph", 0), str(j, "creature", ""),
            str(j, "element", ""));
    }

    private static Source source(JsonObject j) {
        return new Source(str(j, "event", ""), Identifier.parse(str(j, "kind", "atramentum:none")), str(j, "entity_tag", ""),
            str(j, "block_tag", ""), str(j, "damage_tag", ""), bool(j, "moon"), (int) num(j, "order", 0), str(j, "form", ""),
            num(j, "per_day", 0), str(j, "stat", ""), str(j, "label", ""), num(j, "weight", 0), num(j, "daily_cap", 0));
    }

    private static Scar scar(JsonObject j) {
        return new Scar(str(j, "entity", ""), Identifier.parse(str(j, "kind", "atramentum:none")));
    }

    private static Ancient ancient(JsonObject j) {
        return new Ancient(str(j, "structure", ""), Identifier.parse(str(j, "kind", "atramentum:none")), num(j, "count", 32),
            (int) num(j, "per_chunk", 1));
    }

    private static Tier tier(JsonObject j) {
        return new Tier(str(j, "name", "faint"), num(j, "threshold", 4), (float) num(j, "alpha", 1), num(j, "multiplier", 1));
    }

    private static Place place(JsonObject j) {
        return new Place(str(j, "tier", "faint"), num(j, "radius", 4), num(j, "ink_days", 3));
    }

    private static Sentence sentence(JsonObject j) {
        List<String> scale = new ArrayList<>();
        if (j.has("scale")) j.getAsJsonArray("scale").forEach(e -> scale.add(e.getAsString()));
        return new Sentence(str(j, "verb", ""), str(j, "noun", ""), str(j, "adjective", ""), str(j, "effect", ""),
            j.has("stats") ? j.getAsJsonObject("stats") : new JsonObject(),
            j.has("tiers") ? j.getAsJsonObject("tiers") : new JsonObject(), scale);
    }

    static String str(JsonObject j, String f, String d) {
        JsonElement e = j.get(f);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : d;
    }

    static double num(JsonObject j, String f, double d) {
        JsonElement e = j.get(f);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : d;
    }

    static boolean bool(JsonObject j, String f) {
        JsonElement e = j.get(f);
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    private static int colour(String s) {
        try {
            return Integer.parseInt(s.startsWith("#") ? s.substring(1) : s, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return 0x2b2118;
        }
    }

    private Tables() {}
}
