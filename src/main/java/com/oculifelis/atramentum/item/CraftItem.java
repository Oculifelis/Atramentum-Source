package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.craft.Crafts;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** A tool, treatment or ink of the craft weeks. What it does is one row of the treatments table, named by its id. */
public final class CraftItem extends Item {
    private final String craftId;

    public CraftItem(Properties p, String craftId) {
        super(p);
        this.craftId = craftId;
    }

    public String craftId() {
        return this.craftId;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        return Crafts.useOn(ctx, this.craftId);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return Crafts.use(level, player, hand, this.craftId);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        out.accept(Component.translatable("tooltip.atramentum." + this.craftId));
    }
}
