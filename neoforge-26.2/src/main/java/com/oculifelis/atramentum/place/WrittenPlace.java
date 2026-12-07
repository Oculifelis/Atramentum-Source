package com.oculifelis.atramentum.place;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.oculifelis.atramentum.grammar.Grammar;
import com.oculifelis.atramentum.item.VellumData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * A page (or a short sentence of pages) pinned to one face of a block. Its ink runs out at {@code expires} (game time);
 * nothing ticks the countdown, it is read when needed.
 */
public record WrittenPlace(long pos, int face, List<VellumData> pages, long placed, long expires, String ink, String style,
                           int mult) {
    public static final Codec<WrittenPlace> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.LONG.fieldOf("pos").forGetter(WrittenPlace::pos),
        Codec.INT.fieldOf("face").forGetter(WrittenPlace::face),
        VellumData.CODEC.listOf().fieldOf("pages").forGetter(WrittenPlace::pages),
        Codec.LONG.fieldOf("placed").forGetter(WrittenPlace::placed),
        Codec.LONG.fieldOf("expires").forGetter(WrittenPlace::expires),
        Codec.STRING.optionalFieldOf("ink", "iron_gall").forGetter(WrittenPlace::ink),
        Codec.STRING.optionalFieldOf("style", "").forGetter(WrittenPlace::style),
        Codec.INT.optionalFieldOf("mult", 100).forGetter(WrittenPlace::mult)).apply(i, WrittenPlace::new));

    public WrittenPlace(long pos, int face, List<VellumData> pages, long placed, long expires) {
        this(pos, face, pages, placed, expires, "iron_gall", "", 100);
    }

    /** The same place with another expiry and page list. */
    public WrittenPlace with(List<VellumData> newPages, long newExpires) {
        return new WrittenPlace(this.pos, this.face, newPages, this.placed, newExpires, this.ink, this.style, this.mult);
    }

    /** Permanent styles (etched, embossed) never run out of ink. */
    public boolean permanent() {
        var rule = com.oculifelis.atramentum.data.Tables.surface(this.style);
        return rule != null && rule.bool("permanent");
    }

    /** True when the ink or any page is waterproof. */
    public boolean waterproof() {
        if (com.oculifelis.atramentum.data.Tables.inkFlag(this.ink, "waterproof")) return true;
        for (VellumData v : this.pages) if (v.has(VellumData.WATERPROOF)) return true;
        return false;
    }

    public BlockPos blockPos() {
        return BlockPos.of(this.pos);
    }

    public Direction direction() {
        return Direction.from3DDataValue(this.face);
    }

    public boolean at(BlockPos p, Direction d) {
        return this.pos == p.asLong() && this.face == d.get3DDataValue();
    }

    public Grammar.Parsed parse() {
        return Grammar.parse(this.pages);
    }

    /** Game ticks of ink left, never below zero. */
    public long inkLeft(long now) {
        return Math.max(0, this.expires - now);
    }
}
