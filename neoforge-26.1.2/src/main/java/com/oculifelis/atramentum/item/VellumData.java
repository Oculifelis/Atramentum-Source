package com.oculifelis.atramentum.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.oculifelis.atramentum.data.Tables;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One inscribed page: the trace kind it was scraped from, its strength tier (index into the tiers table) and its ink
 * (0 black, 1 vermilion, 2 scar). Ink is part of the component, so pages of different ink never stack.
 */
public record VellumData(String kind, int tier, int ink, int flags, String label, long day, String kind2, int tier2,
                         String pen) {
    public static final int WATERPROOF = 1;
    public static final int DRIED = 2;
    public static final int WORN = 4;
    public static final int MORDANT = 8;
    public static final int FOLIO = 16;
    public static final int NIGHT = 32;
    public static final int STORM = 64;
    /** Waning blotting sand: the next bind into a Codex starts no Ink Fatigue, and the page is worn after. */
    public static final int DRY_FULL = 128;

    public static final Codec<VellumData> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("kind").forGetter(VellumData::kind),
        Codec.INT.fieldOf("tier").forGetter(VellumData::tier),
        Codec.INT.optionalFieldOf("ink", 0).forGetter(VellumData::ink),
        Codec.INT.optionalFieldOf("flags", 0).forGetter(VellumData::flags),
        Codec.STRING.optionalFieldOf("label", "").forGetter(VellumData::label),
        Codec.LONG.optionalFieldOf("day", -1L).forGetter(VellumData::day),
        Codec.STRING.optionalFieldOf("kind2", "").forGetter(VellumData::kind2),
        Codec.INT.optionalFieldOf("tier2", 0).forGetter(VellumData::tier2),
        Codec.STRING.optionalFieldOf("pen", "").forGetter(VellumData::pen)).apply(i, VellumData::new));
    public static final StreamCodec<ByteBuf, VellumData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public VellumData decode(ByteBuf b) {
            return new VellumData(ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.VAR_INT.decode(b), ByteBufCodecs.STRING_UTF8.decode(b),
                ByteBufCodecs.VAR_LONG.decode(b), ByteBufCodecs.STRING_UTF8.decode(b), ByteBufCodecs.VAR_INT.decode(b),
                ByteBufCodecs.STRING_UTF8.decode(b));
        }

        @Override
        public void encode(ByteBuf b, VellumData v) {
            ByteBufCodecs.STRING_UTF8.encode(b, v.kind);
            ByteBufCodecs.VAR_INT.encode(b, v.tier);
            ByteBufCodecs.VAR_INT.encode(b, v.ink);
            ByteBufCodecs.VAR_INT.encode(b, v.flags);
            ByteBufCodecs.STRING_UTF8.encode(b, v.label);
            ByteBufCodecs.VAR_LONG.encode(b, v.day);
            ByteBufCodecs.STRING_UTF8.encode(b, v.kind2);
            ByteBufCodecs.VAR_INT.encode(b, v.tier2);
            ByteBufCodecs.STRING_UTF8.encode(b, v.pen);
        }
    };

    public VellumData(String kind, int tier, int ink) {
        this(kind, tier, ink, 0, "", -1L, "", 0, "");
    }

    public VellumData(String kind, int tier) {
        this(kind, tier, 0);
    }

    public boolean has(int flag) {
        return (this.flags & flag) != 0;
    }

    /** A stitched folio: two noun pages in one, read in the noun slot. */
    public boolean folio() {
        return has(FOLIO) && !this.kind2.isEmpty();
    }

    /** Stitches two pages into one folio: both words, the lower tier, waterproof. */
    public static VellumData stitch(VellumData a, VellumData b) {
        int tier = Math.min(a.tier, b.tier);
        return new VellumData(a.kind, tier, a.ink, FOLIO | WATERPROOF, "", -1L, b.kind, tier, "");
    }

    public VellumData withFlags(int add) {
        return new VellumData(this.kind, this.tier, this.ink, this.flags | add, this.label, this.day, this.kind2, this.tier2, this.pen);
    }

    public VellumData withoutFlags(int drop) {
        return new VellumData(this.kind, this.tier, this.ink, this.flags & ~drop, this.label, this.day, this.kind2, this.tier2, this.pen);
    }

    public VellumData withLabel(String l) {
        return new VellumData(this.kind, this.tier, this.ink, this.flags, l, this.day, this.kind2, this.tier2, this.pen);
    }

    public VellumData withDay(long d) {
        return new VellumData(this.kind, this.tier, this.ink, this.flags, this.label, d, this.kind2, this.tier2, this.pen);
    }

    public VellumData withPen(String p) {
        return new VellumData(this.kind, this.tier, this.ink, this.flags, this.label, this.day, this.kind2, this.tier2, p);
    }

    /** The same page one tier fainter; the extras stay. */
    public VellumData fainter() {
        return new VellumData(this.kind, this.tier - 1, this.ink, this.flags, this.label, this.day, this.kind2,
            Math.max(0, this.tier2 - 1), this.pen);
    }

    public Tables.Kind info() {
        return Tables.kind(this.kind);
    }

    /** The word, translated when the lang has it. */
    public Component word() {
        Component one = word(this.kind);
        return folio() ? Component.translatable("atramentum.word.folio", one, word(this.kind2)) : one;
    }

    private static Component word(String kind) {
        Tables.Kind k = Tables.kind(kind);
        return Component.translatableWithFallback(wordKey(kind), k == null ? kind : k.word());
    }

    public Component tierName() {
        String name = Tables.tier(this.tier).name();
        return Component.translatable("atramentum.tier." + name);
    }

    public static String wordKey(String kind) {
        return "atramentum.word." + kind.replace(':', '.').replace('/', '.');
    }
}
