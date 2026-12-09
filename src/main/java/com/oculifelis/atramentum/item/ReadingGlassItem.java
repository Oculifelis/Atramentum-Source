package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.trace.TraceSync;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/** Worn in a Curios head or charm slot: shows traces as glyphs and in Jade. */
public final class ReadingGlassItem extends Item implements ICurioItem {
    public ReadingGlassItem(Properties p) {
        super(p);
    }

    @Override
    public void onEquip(SlotContext slot, ItemStack prev, ItemStack stack) {
        if (slot.entity() instanceof ServerPlayer player) TraceSync.sendAround(player);
    }

    @Override
    public void onUnequip(SlotContext slot, ItemStack next, ItemStack stack) {
        if (slot.entity() instanceof ServerPlayer player && !TraceSync.wearsGlass(player)) TraceSync.clear(player);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        out.accept(Component.translatable("tooltip.atramentum.reading_glass"));
    }
}
