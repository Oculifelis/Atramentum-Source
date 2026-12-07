package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.place.WrittenPlaces;
import com.oculifelis.atramentum.trace.TraceStore;
import com.oculifelis.atramentum.trace.Traces;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * Scrapes the strongest trace at a block's cell onto the Blank Vellum held in the other hand. On a Written Place it
 * scrapes the last page back off instead, one tier fainter (a Faint page comes back blank).
 */
public final class StylusItem extends Item {
    public StylusItem(Properties p) {
        super(p);
    }

    /** What a scrape did. */
    public enum Result { NO_VELLUM, NOTHING, TOO_FAINT, LIFTED }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        InteractionHand other = ctx.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        WrittenPlaces.Scrape off = WrittenPlaces.scrape(level, ctx.getClickedPos(), ctx.getClickedFace());
        if (off.found()) {
            ItemStack back = off.page() == null ? new ItemStack(ModItems.BLANK_VELLUM.get())
                : ModItems.vellum(off.page());
            if (!player.getInventory().add(back)) player.drop(back, false);
            ctx.getItemInHand().hurtAndBreak(1, player, ctx.getHand() == InteractionHand.MAIN_HAND
                ? net.minecraft.world.entity.EquipmentSlot.MAINHAND : net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            level.playSound(null, ctx.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.9F);
            return InteractionResult.SUCCESS_SERVER;
        }
        Result r = scrape(level, ctx.getClickedPos(), player, other, ctx.getItemInHand());
        switch (r) {
            case NO_VELLUM -> player.sendOverlayMessage(Component.translatable("message.atramentum.need_vellum"));
            case NOTHING -> player.sendOverlayMessage(Component.translatable("message.atramentum.nothing"));
            case TOO_FAINT -> player.sendOverlayMessage(Component.translatable("message.atramentum.too_faint"));
            case LIFTED -> level.playSound(null, ctx.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.7F);
        }
        return r == Result.LIFTED ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /** One scrape at a block. Public for tests. */
    public static Result scrape(ServerLevel level, BlockPos pos, Player player, InteractionHand vellumHand, ItemStack stylus) {
        ItemStack blank = player.getItemInHand(vellumHand);
        boolean cured = blank.is(ModItems.SALT_CURED_VELLUM.get());
        if (!blank.is(ModItems.BLANK_VELLUM.get()) && !cured) return Result.NO_VELLUM;
        LevelChunk chunk = level.getChunkAt(pos);
        TraceStore store = Traces.store(chunk);
        long cell = TraceStore.cell(pos);
        TraceStore.Reading top = store.strongest(cell, Traces.HALF_LIFE, level.getGameTime());
        if (top == null || top.strength() < 1) return Result.NOTHING;
        int tier = Tables.tierIndex(top.strength());
        if (tier < 0) return Result.TOO_FAINT;
        int ink = store.ink(cell, top.kind());
        store.remove(cell, top.kind());
        Traces.changed(level, chunk);
        if (!player.getAbilities().instabuild) blank.shrink(1);
        ItemStack page = ModItems.vellum(cured ? new VellumData(top.kind(), tier, ink).withFlags(VellumData.WATERPROOF)
            : new VellumData(top.kind(), tier, ink));
        if (!player.getInventory().add(page)) player.drop(page, false);
        if (!stylus.isEmpty()) stylus.hurtAndBreak(1, player, InteractionHand.MAIN_HAND == vellumHand
            ? net.minecraft.world.entity.EquipmentSlot.OFFHAND : net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        return Result.LIFTED;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        out.accept(Component.translatable("tooltip.atramentum.stylus"));
    }
}
