package com.oculifelis.atramentum.grammar;

import com.fundamentum.data.StatPatch;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.item.VellumData;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Reads a Codex's pages as a sentence: a verb, then an optional noun, then an optional adjective. The grammar table
 * maps (verb, noun, adjective) to an effect; "*" matches any word of that part. The sentence's tier is its weakest page's tier.
 */
public final class Grammar {
    private Grammar() {}

    /** A parse. Either {@code sentence} is set, or {@code reject} names why the pages say nothing. */
    public record Parsed(Identifier id, Tables.Sentence sentence, Tables.Kind noun, Tables.Kind noun2, Tables.Kind adjective,
                         int tier, JsonObject stats, String reject, Component rejectArg) {
        public boolean ok() {
            return this.sentence != null;
        }

        public String effect() {
            return this.sentence == null ? "" : this.sentence.effect();
        }

        /** The creature type the noun names, or "" when the sentence has no noun. */
        public String creature() {
            return this.noun == null ? "" : this.noun.creature();
        }

        /** The second creature type a folio noun names, or "". */
        public String creature2() {
            return this.noun2 == null ? "" : this.noun2.creature();
        }

        /** The Fundamentum element the adjective names (its id, e.g. "fundamentum:fire"), or "" without one. */
        public String element() {
            if (this.adjective != null && !this.adjective.element().isEmpty()) return this.adjective.element();
            String fixed = str("element");
            return fixed;
        }

        public double stat(String key) {
            JsonElement e = this.stats == null ? null : this.stats.get(key);
            return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber() ? e.getAsDouble() : 0;
        }

        public String str(String key) {
            JsonElement e = this.stats == null ? null : this.stats.get(key);
            return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
        }

        public Component describe() {
            if (!ok()) {
                return this.rejectArg == null ? Component.translatable(this.reject) : Component.translatable(this.reject, this.rejectArg);
            }
            return Component.translatable("atramentum.codex.sentence", Component.translatable(sentenceKey(this.id)),
                Component.translatable("atramentum.tier." + Tables.tier(this.tier).name()));
        }
    }

    public static final String EMPTY = "atramentum.codex.empty";
    public static final String NOUN_FIRST = "atramentum.codex.reject.noun_first";
    public static final String ADJECTIVE_FIRST = "atramentum.codex.reject.adjective_first";
    public static final String SECOND_NOT_NOUN = "atramentum.codex.reject.second_not_noun";
    public static final String TWO_VERBS = "atramentum.codex.reject.two_verbs";
    public static final String TWO_ADJECTIVES = "atramentum.codex.reject.two_adjectives";
    public static final String NOUN_AFTER_ADJECTIVE = "atramentum.codex.reject.noun_after_adjective";
    public static final String NO_MEANING = "atramentum.codex.reject.no_meaning";
    public static final String FOLIO_SLOT = "atramentum.codex.reject.folio_slot";

    private static Parsed reject(String key, Component arg) {
        return new Parsed(null, null, null, null, null, -1, null, key, arg);
    }

    /**
     * Verb, then an optional noun, then an optional adjective; order matters. The weakest page sets the tier. A stitched
     * folio page carries two nouns and reads only in the noun slot.
     */
    public static Parsed parse(List<VellumData> pages) {
        if (pages == null || pages.isEmpty()) return reject(EMPTY, null);
        VellumData first = pages.get(0);
        Tables.Kind verb = first.info();
        if (verb == null) return reject(NO_MEANING, null);
        if (first.folio()) return reject(FOLIO_SLOT, first.word());
        if (verb.isNoun()) return reject(NOUN_FIRST, first.word());
        if (verb.isAdjective()) return reject(ADJECTIVE_FIRST, first.word());
        Tables.Kind noun = null;
        Tables.Kind noun2 = null;
        Tables.Kind adjective = null;
        int tier = first.tier();
        for (int i = 1; i < pages.size(); i++) {
            VellumData page = pages.get(i);
            Tables.Kind k = page.info();
            if (k == null) return reject(NO_MEANING, null);
            if (k.isVerb()) return reject(TWO_VERBS, page.word());
            if (page.folio() && (adjective != null || noun != null)) return reject(FOLIO_SLOT, page.word());
            if (k.isNoun()) {
                if (adjective != null) return reject(NOUN_AFTER_ADJECTIVE, page.word());
                if (noun != null) return reject(SECOND_NOT_NOUN, page.word());
                noun = k;
                if (page.folio()) {
                    noun2 = Tables.kind(page.kind2());
                    if (noun2 == null || !noun2.isNoun()) return reject(FOLIO_SLOT, page.word());
                }
            } else if (k.isAdjective()) {
                if (adjective != null) return reject(TWO_ADJECTIVES, page.word());
                adjective = k;
            } else {
                return reject(NO_MEANING, null);
            }
            tier = Math.min(tier, page.tier());
        }
        for (VellumData page : pages) {
            if (page.has(VellumData.WORN)) tier--;
        }
        tier = Math.max(0, Math.min(Tables.TIERS.entries().size() - 1, tier));
        String adjWord = adjective == null ? "" : adjective.word();
        String[] nouns = noun == null ? new String[] {""} : noun2 == null ? new String[] {noun.word(), "*"}
            : new String[] {noun.word(), noun2.word(), "*"};
        Map.Entry<Identifier, Tables.Sentence> hit = null;
        for (String a : adjective == null ? new String[] {""} : new String[] {adjWord, "*"}) {
            for (String n : nouns) {
                hit = find(verb.word(), n, a);
                if (hit != null) break;
            }
            if (hit != null) break;
        }
        // An adjective the table does not list for this verb still reads: the plain sentence, with the adjective's element.
        if (hit == null && adjective != null) {
            for (String n : nouns) {
                hit = find(verb.word(), n, "");
                if (hit != null) break;
            }
        }
        if (hit == null) return reject(NO_MEANING, null);
        return new Parsed(hit.getKey(), hit.getValue(), noun, noun2, adjective, tier, stats(hit.getValue(), tier), null, null);
    }

    private static Map.Entry<Identifier, Tables.Sentence> find(String verb, String noun, String adjective) {
        for (var e : Tables.sentences().entrySet()) {
            Tables.Sentence s = e.getValue();
            if (s.verb().equalsIgnoreCase(verb) && s.noun().equalsIgnoreCase(noun) && s.adjective().equalsIgnoreCase(adjective)) return e;
        }
        return null;
    }

    /** Base stats, patched by the tier's own block when the entry has one, else the listed fields times the tier multiplier. */
    public static JsonObject stats(Tables.Sentence s, int tier) {
        Tables.Tier t = Tables.tier(tier);
        if (s.tiers().has(t.name()) && s.tiers().get(t.name()).isJsonObject()) {
            return StatPatch.apply(s.stats(), s.tiers().getAsJsonObject(t.name()));
        }
        JsonObject out = s.stats().deepCopy();
        for (String field : s.scale()) {
            if (out.has(field) && out.get(field).isJsonPrimitive() && out.get(field).getAsJsonPrimitive().isNumber()) out.addProperty(field, out.get(field).getAsDouble() * t.multiplier());
        }
        return out;
    }

    public static String sentenceKey(Identifier id) {
        return "atramentum.sentence." + id.getNamespace() + "." + id.getPath().replace('/', '.');
    }
}
