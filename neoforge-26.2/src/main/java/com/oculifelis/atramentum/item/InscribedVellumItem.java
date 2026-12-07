package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.data.Tables;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A scraped page: one word at one tier. */
public final class InscribedVellumItem extends Item {
    public InscribedVellumItem(Properties p) {
        super(p);
    }

    @Override
    public Component getName(ItemStack stack) {
        VellumData v = stack.get(ModItems.VELLUM.get());
        if (v == null) return super.getName(stack);
        return Component.translatable("item.atramentum.inscribed_vellum.named", v.word(), v.tierName());
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        VellumData v = s.get(ModItems.VELLUM.get());
        if (v == null) return;
        Tables.Kind k = v.info();
        if (k != null) out.accept(Component.translatable("tooltip.atramentum.part." + k.part()));
        if (v.ink() == 1) out.accept(Component.translatable("tooltip.atramentum.ink.vermilion").withColor(0xC8402A));
        if (v.ink() >= 2) out.accept(Component.translatable("tooltip.atramentum.ink.scar").withColor(0x8E1B1B));
        if (v.folio()) out.accept(Component.translatable("tooltip.atramentum.folio_page"));
        if (v.has(VellumData.DRY_FULL)) out.accept(Component.translatable("tooltip.atramentum.dry_full"));
        if (v.day() > 0) out.accept(Component.translatable("tooltip.atramentum.dated", v.day()));
        out.accept(Component.translatable("tooltip.atramentum.vellum"));
    }
}
