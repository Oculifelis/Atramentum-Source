package com.oculifelis.atramentum.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.fundamentum.attribute.StatAttributes;
import com.fundamentum.sickness.Sickness;
import com.oculifelis.atramentum.grammar.Grammar;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Holds up to three Inscribed Vellum pages, read as a Verb + Noun + Adjective sentence while worn in the Codex slot.
 * Binding or taking out a page starts Ink Fatigue (a Fundamentum Sickness rule in data); while it lasts the pages stay put.
 */
public final class CodexItem extends Item implements ICurioItem {
    public CodexItem(Properties p) {
        super(p);
    }

    public static List<VellumData> pages(ItemStack codex) {
        return codex.getOrDefault(ModItems.PAGES.get(), List.of());
    }

    public static Grammar.Parsed sentence(ItemStack codex) {
        return Grammar.parse(pages(codex));
    }

    /** Adds a page; false when the Codex is full. Public for tests. */
    public static boolean bind(ItemStack codex, VellumData page) {
        List<VellumData> list = new ArrayList<>(pages(codex));
        if (list.size() >= ModItems.MAX_PAGES) return false;
        list.add(page);
        codex.set(ModItems.PAGES.get(), List.copyOf(list));
        return true;
    }

    /** A dried page halves the Ink Fatigue its swap started. */
    public static void shorten(Player player) {
        var inst = player.getEffect(com.oculifelis.atramentum.effect.ModEffects.INK_FATIGUE);
        if (inst == null) return;
        player.removeEffect(com.oculifelis.atramentum.effect.ModEffects.INK_FATIGUE);
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(com.oculifelis.atramentum.effect.ModEffects.INK_FATIGUE,
            Math.max(1, inst.getDuration() / 2), 0, true, false, true));
    }

    /** What a swap attempt did. */
    public enum Swap { BOUND, TAKEN, FULL, EMPTY, NO_PAGE, FATIGUED }

    /**
     * Binds the page in {@code other} (or with {@code take}, takes the last page out). Refused while the player has Ink
     * Fatigue; a swap that happens starts it. Server side; public for tests.
     */
    public static Swap swap(Player player, ItemStack codex, ItemStack other, boolean take) {
        if (Sickness.isBlocked(player, codex)) return Swap.FATIGUED;
        if (take) {
            List<VellumData> list = new ArrayList<>(pages(codex));
            if (list.isEmpty()) return Swap.EMPTY;
            VellumData last = list.remove(list.size() - 1);
            codex.set(ModItems.PAGES.get(), List.copyOf(list));
            ItemStack back = ModItems.vellum(last);
            if (!player.getInventory().add(back)) player.drop(back, false);
            Sickness.trigger(player, codex);
            if (last.has(VellumData.DRIED)) shorten(player);
            return Swap.TAKEN;
        }
        VellumData page = other.get(ModItems.VELLUM.get());
        if (page == null) return Swap.NO_PAGE;
        boolean full = page.has(VellumData.DRY_FULL);
        if (!bind(codex, full ? page.withoutFlags(VellumData.DRY_FULL).withFlags(VellumData.WORN) : page)) return Swap.FULL;
        other.shrink(1);
        if (full) return Swap.BOUND;
        Sickness.trigger(player, codex);
        if (page.has(VellumData.DRIED)) shorten(player);
        return Swap.BOUND;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack codex = player.getItemInHand(hand);
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        boolean take = player.isShiftKeyDown();
        if (take ? pages(codex).isEmpty() : other.get(ModItems.VELLUM.get()) == null) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        switch (swap(player, codex, other, take)) {
            case TAKEN -> level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.1F);
            case BOUND -> {
                level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PUT, SoundSource.PLAYERS, 0.8F, 1.0F);
                player.sendOverlayMessage(sentence(codex).describe());
            }
            case FULL -> {
                player.sendOverlayMessage(Component.translatable("message.atramentum.codex_full"));
                return InteractionResult.FAIL;
            }
            case FATIGUED -> {
                player.sendOverlayMessage(Component.translatable("message.atramentum.ink_fatigue"));
                return InteractionResult.FAIL;
            }
            default -> {
                return InteractionResult.PASS;
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public Multimap<Holder<Attribute>, AttributeModifier> getAttributeModifiers(SlotContext slot, Identifier id, ItemStack stack) {
        Grammar.Parsed p = sentence(stack);
        if (!p.ok()) return ImmutableMultimap.of();
        // A plain Strike (no noun, no adjective) is more melee damage; with an element it lands as its own hit instead.
        if ("strike".equals(p.effect()) && p.creature().isEmpty() && p.element().isEmpty() && p.stat("damage") > 0) {
            return ImmutableMultimap.of(Attributes.ATTACK_DAMAGE,
                new AttributeModifier(id, p.stat("damage"), AttributeModifier.Operation.ADD_VALUE));
        }
        if ("tide".equals(p.effect())) {
            ImmutableMultimap.Builder<Holder<Attribute>, AttributeModifier> b = ImmutableMultimap.builder();
            if (p.stat("swim") > 0) {
                b.put(Attributes.WATER_MOVEMENT_EFFICIENCY, new AttributeModifier(id, p.stat("swim"), AttributeModifier.Operation.ADD_VALUE));
            }
            if (p.stat("oxygen") > 0) {
                b.put(Attributes.OXYGEN_BONUS, new AttributeModifier(id, p.stat("oxygen"), AttributeModifier.Operation.ADD_VALUE));
            }
            return b.build();
        }
        // Break with submerged: mining underwater loses its slowdown (the base 0.2 is raised to 1).
        if ("break".equals(p.effect()) && p.stat("submerged") > 0) {
            return ImmutableMultimap.of(Attributes.SUBMERGED_MINING_SPEED,
                new AttributeModifier(id, 0.8 * p.stat("submerged"), AttributeModifier.Operation.ADD_VALUE));
        }
        if ("hasten".equals(p.effect())) {
            ImmutableMultimap.Builder<Holder<Attribute>, AttributeModifier> b = ImmutableMultimap.builder();
            if (p.stat("fire_rate") > 0) {
                b.put(StatAttributes.FIRE_RATE, new AttributeModifier(id, p.stat("fire_rate"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            if (p.stat("speed") > 0) {
                b.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(id, p.stat("speed"), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            }
            return b.build();
        }
        return ImmutableMultimap.of();
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, TooltipDisplay d, Consumer<Component> out, TooltipFlag f) {
        super.appendHoverText(s, c, d, out, f);
        List<VellumData> list = pages(s);
        for (VellumData v : list) {
            out.accept(Component.translatable("tooltip.atramentum.codex.page", v.word(), v.tierName()).withStyle(ChatFormatting.GRAY));
        }
        if (!list.isEmpty()) {
            Grammar.Parsed p = sentence(s);
            out.accept(p.describe().copy().withStyle(p.ok() ? ChatFormatting.GOLD : ChatFormatting.RED));
        }
        out.accept(Component.translatable("tooltip.atramentum.codex").withStyle(ChatFormatting.DARK_GRAY));
    }
}
