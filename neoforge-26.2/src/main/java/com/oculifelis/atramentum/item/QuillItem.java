package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.place.WrittenPlaces;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

/** Writes the Inscribed Vellum in the other hand onto the clicked block face as a Written Place. */
public final class QuillItem extends Item {
    public QuillItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        InteractionHand other = ctx.getHand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        ItemStack page = player.getItemInHand(other);
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        VellumData data = page.get(ModItems.VELLUM.get());
        boolean nibbed = ctx.getItemInHand().has(ModItems.NIBBED.get());
        WrittenPlaces.Write r;
        if (data == null) {
            r = WrittenPlaces.Write.NO_PAGE;
        } else {
            String ink = com.oculifelis.atramentum.craft.Inks.pay(level, player.blockPosition(), data, nibbed,
                ctx.getItemInHand().getDamageValue());
            r = ink == null ? WrittenPlaces.Write.NO_INK : WrittenPlaces.write(level, ctx.getClickedPos(),
                ctx.getClickedFace(), data, new WrittenPlaces.Opts(ink, "", 100));
        }
        switch (r) {
            case PLACED, APPENDED -> {
                if (!player.getAbilities().instabuild) page.shrink(1);
                ctx.getItemInHand().hurtAndBreak(1, player, ctx.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                level.playSound(null, ctx.getClickedPos(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 0.8F, 1.2F);
                return InteractionResult.SUCCESS_SERVER;
            }
            default -> {
                player.sendOverlayMessage(Component.translatable("message.atramentum.place." + r.name().toLowerCase(java.util.Locale.ROOT)));
                return InteractionResult.FAIL;
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        out.accept(Component.translatable("tooltip.atramentum.quill"));
    }
}
