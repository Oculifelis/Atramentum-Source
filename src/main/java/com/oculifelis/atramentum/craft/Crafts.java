package com.oculifelis.atramentum.craft;

import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.item.ModItems;
import com.oculifelis.atramentum.item.VellumData;
import com.oculifelis.atramentum.place.WrittenPlaces;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * What the craft items do. Each item is a row of the treatments table; its {@code op} picks the action:
 * flag/unflag (set or clear page flags), stamp (label and day), copy, rub (rubbings table) and surface (write the held
 * page in a style, page and tool both used up).
 */
public final class Crafts {
    public static final Map<String, Integer> FLAGS = Map.of("waterproof", VellumData.WATERPROOF, "dried", VellumData.DRIED,
        "worn", VellumData.WORN, "mordant", VellumData.MORDANT, "folio", VellumData.FOLIO, "night", VellumData.NIGHT,
        "storm", VellumData.STORM, "dry_full", VellumData.DRY_FULL);

    private Crafts() {}

    private static int mask(java.util.List<String> names) {
        int m = 0;
        for (String n : names) m |= FLAGS.getOrDefault(n, 0);
        return m;
    }

    private static InteractionHand other(InteractionHand h) {
        return h == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public static InteractionResult use(Level level, Player player, InteractionHand hand, String id) {
        if (!(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
        Tables.Row row = Tables.treatment(id);
        if (row != null && row.str("op", "").equals("read")) return read((ServerLevel) level, player, hand, row);
        if (row != null && row.str("op", "").equals("repair")) {
            ItemStack target = player.getItemInHand(other(hand));
            if (!target.isDamageableItem() || !target.is(net.minecraft.world.item.Items.ELYTRA) || target.getDamageValue() == 0) {
                player.sendOverlayMessage(Component.translatable("message.atramentum.need_glider"));
                return InteractionResult.FAIL;
            }
            target.setDamageValue(Math.max(0, target.getDamageValue() - (int) Math.round(target.getMaxDamage() * row.num("fraction", 0.25))));
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.5F);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (row != null && row.str("op", "").equals("stitch")) return stitch(level, player, hand);
        if (row != null && row.str("op", "").equals("copy")) {
            ItemStack original = player.getItemInHand(other(hand));
            VellumData src = original.get(ModItems.VELLUM.get());
            if (src == null) {
                var query = com.fundamentum.link.Readouts.Query.of(original);
                String record = com.oculifelis.atramentum.compat.Hooks.text(query, "lararium:spool_log", "last");
                if (record.isEmpty()) {
                    record = com.oculifelis.atramentum.compat.Hooks.text(query, "fulgurum:prism_signature", "signature");
                }
                if (record.isEmpty()) {
                    player.sendOverlayMessage(Component.translatable("message.atramentum.need_page"));
                    return InteractionResult.FAIL;
                }
                src = new VellumData("atramentum:bind", 0).withLabel(record);
            }
            return copyPage(level, player, hand, src);
        }
        if (row == null || row.str("op", "").isEmpty() || row.str("op", "").equals("surface")) return InteractionResult.PASS;
        return apply(player, hand, row, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    private static InteractionResult copyPage(Level level, Player player, InteractionHand hand, VellumData page) {
        ItemStack duplicate = ModItems.vellum(page.withFlags(VellumData.WORN));
        if (!player.getInventory().add(duplicate)) player.drop(duplicate, false);
        if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.0F);
        return InteractionResult.SUCCESS_SERVER;
    }

    public static InteractionResult useOn(UseOnContext ctx, String id) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Tables.Row row = Tables.treatment(id);
        if (row == null) return InteractionResult.PASS;
        String op = row.str("op", "");
        if (op.equals("copy")) {
            String signature = com.oculifelis.atramentum.compat.Hooks.text(level, ctx.getClickedPos(),
                "fulgurum:prism_signature", "signature");
            if (!signature.isEmpty()) {
                return copyPage(level, player, ctx.getHand(), new VellumData("atramentum:bind", 0).withLabel(signature));
            }
            return InteractionResult.PASS;
        }
        if (op.equals("surface")) {
            ItemStack page = player.getItemInHand(other(ctx.getHand()));
            VellumData data = page.get(ModItems.VELLUM.get());
            if (data == null) {
                player.sendOverlayMessage(Component.translatable("message.atramentum.need_page"));
                return InteractionResult.FAIL;
            }
            WrittenPlaces.Write r = WrittenPlaces.write(level, ctx.getClickedPos(), ctx.getClickedFace(), data,
                new WrittenPlaces.Opts("iron_gall", row.str("style", ""), (int) Math.round(row.num("days_mult", 1.0) * 100)));
            if (r != WrittenPlaces.Write.PLACED && r != WrittenPlaces.Write.APPENDED) {
                player.sendOverlayMessage(Component.translatable("message.atramentum.write." + r.name().toLowerCase()));
                return InteractionResult.FAIL;
            }
            if (!player.getAbilities().instabuild) {
                page.shrink(1);
                if (!row.bool("keep")) ctx.getItemInHand().shrink(1);
            }
            level.playSound(null, ctx.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.1F);
            return InteractionResult.SUCCESS_SERVER;
        }
        if (op.equals("rub")) {
            ItemStack blank = player.getItemInHand(other(ctx.getHand()));
            if (!blank.is(ModItems.BLANK_VELLUM.get()) && !blank.is(ModItems.SALT_CURED_VELLUM.get())) {
                player.sendOverlayMessage(Component.translatable("message.atramentum.need_vellum"));
                return InteractionResult.FAIL;
            }
            String block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(ctx.getClickedPos()).getBlock()).toString();
            for (Tables.Row r : Tables.RUBBINGS.entries().values()) {
                if (!r.str("block", "").equals(block)) continue;
                VellumData page = new VellumData(r.str("kind", "atramentum:mining"), (int) r.num("tier", 0));
                if (blank.is(ModItems.SALT_CURED_VELLUM.get())) page = page.withFlags(VellumData.WATERPROOF);
                ItemStack out = ModItems.vellum(page);
                if (!player.getAbilities().instabuild) {
                    blank.shrink(1);
                    ctx.getItemInHand().shrink(1);
                }
                if (!player.getInventory().add(out)) player.drop(out, false);
                level.playSound(null, ctx.getClickedPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.8F);
                return InteractionResult.SUCCESS_SERVER;
            }
            player.sendOverlayMessage(Component.translatable("message.atramentum.no_rubbing"));
            return InteractionResult.FAIL;
        }
        return apply(player, ctx.getHand(), row, ctx.getItemInHand()) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    /**
     * The stitch op (Stitched Folio): the first noun page is kept in the folio, the second makes one folio page with both
     * nouns at the lower tier, waterproof. The folio is used up then. Public for tests.
     */
    public static InteractionResult stitch(Level level, Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        ItemStack page = player.getItemInHand(other(hand));
        VellumData src = page.get(ModItems.VELLUM.get());
        if (src == null) {
            player.sendOverlayMessage(Component.translatable("message.atramentum.need_page"));
            return InteractionResult.FAIL;
        }
        Tables.Kind k = src.info();
        if (k == null || !k.isNoun() || src.folio()) {
            player.sendOverlayMessage(Component.translatable("message.atramentum.folio_nouns"));
            return InteractionResult.FAIL;
        }
        VellumData stored = tool.get(ModItems.FOLIO_FIRST.get());
        if (stored == null) {
            ItemStack held = tool.copyWithCount(1);
            held.set(ModItems.FOLIO_FIRST.get(), src);
            if (tool.getCount() > 1) {
                tool.shrink(1);
                if (!player.getInventory().add(held)) player.drop(held, false);
            } else {
                player.setItemInHand(hand, held);
            }
            page.shrink(1);
            player.sendOverlayMessage(Component.translatable("message.atramentum.folio_first", src.word()));
        } else {
            ItemStack out = ModItems.vellum(VellumData.stitch(stored, src));
            page.shrink(1);
            tool.shrink(1);
            if (!player.getInventory().add(out)) player.drop(out, false);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 0.9F);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The read op: a held page's sentence, or a partner mod's forecast. */
    private static InteractionResult read(ServerLevel level, Player player, InteractionHand hand, Tables.Row row) {
        net.minecraft.network.chat.MutableComponent msg;
        String src = row.str("source", "page");
        if (src.equals("chart") || src.equals("guests") || src.equals("vows")) {
            String id = src.equals("chart") ? "perigee:star_chart" : src.equals("guests") ? "lararium:guest_ledger" : "votum:vow";
            String key = src.equals("chart") ? "forecast" : src.equals("guests") ? "names" : "ids";
            var q = src.equals("vows") ? com.fundamentum.link.Readouts.Query.of((net.minecraft.world.entity.Entity) player)
                : src.equals("chart") ? com.fundamentum.link.Readouts.Query.of(player.getItemInHand(hand))
                : com.fundamentum.link.Readouts.Query.at(level, player.blockPosition());
            String text = com.oculifelis.atramentum.compat.Hooks.text(q, id, key);
            if (text.isEmpty() && src.equals("chart")) {
                text = com.oculifelis.atramentum.compat.Hooks.text(level, player.blockPosition(), id, key);
            }
            msg = text.isEmpty() ? Component.translatable("message.atramentum.no_" + src) : Component.literal(text);
        } else if (row.str("source", "page").equals("traces")) {
            var chunk = level.getChunkAt(player.blockPosition());
            var store = com.oculifelis.atramentum.trace.Traces.store(chunk);
            var top = store.strongest(com.oculifelis.atramentum.trace.TraceStore.cell(player.blockPosition()),
                com.oculifelis.atramentum.trace.Traces.HALF_LIFE, level.getGameTime());
            int tier = top == null ? -1 : com.oculifelis.atramentum.data.Tables.tierIndex(top.strength());
            boolean fog = com.oculifelis.atramentum.compat.Hooks.number(level, player.blockPosition(), "tempestas:fog", "density") > 0.5;
            msg = top == null || tier < 0 ? Component.translatable("message.atramentum.no_trace")
                : Component.literal(top.kind().replace("atramentum:", "") + ", "
                    + com.oculifelis.atramentum.data.Tables.tier(tier).name() + (fog ? ", fog" : ""));
        } else {
            VellumData d = player.getItemInHand(other(hand)).get(ModItems.VELLUM.get());
            if (d == null) {
                player.sendOverlayMessage(Component.translatable("message.atramentum.need_page"));
                return InteractionResult.FAIL;
            }
            msg = com.oculifelis.atramentum.grammar.Grammar.parse(java.util.List.of(d)).describe().copy();
            if (!d.label().isEmpty()) msg.append(Component.literal(" · " + d.label()));
            String el = com.oculifelis.atramentum.compat.Hooks.text(level, player.blockPosition(), "fulgurum:monocle_read", "element");
            if (!el.isEmpty()) msg.append(Component.literal(" (" + el + ")"));
        }
        player.sendOverlayMessage(msg);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Applies a page-changing op to the page held in the other hand. */
    public static boolean apply(Player player, InteractionHand hand, Tables.Row row, ItemStack tool) {
        ItemStack page = player.getItemInHand(other(hand));
        VellumData data = page.get(ModItems.VELLUM.get());
        String op = row.str("op", "");
        if (data == null) {
            player.sendOverlayMessage(Component.translatable("message.atramentum.need_page"));
            return false;
        }
        VellumData out;
        switch (op) {
            case "flag" -> {
                int add = mask(row.list("flags"));
                if (data.has(add) && add != 0) return false;
                out = data.withFlags(add).withoutFlags(mask(row.list("unflags")));
            }
            case "unflag" -> out = data.withoutFlags(mask(row.list("unflags")));
            case "stamp" -> {
                out = data.withDay(player.level().getGameTime() / 24000L);
                String label = tool.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)
                    ? tool.getHoverName().getString() : "";
                if (!label.isEmpty()) out = out.withLabel(label);
            }
            default -> {
                return false;
            }
        }
        ItemStack one = ModItems.vellum(out);
        if (page.getCount() > 1) {
            page.shrink(1);
            if (!player.getInventory().add(one)) player.drop(one, false);
        } else {
            player.setItemInHand(other(hand), one);
        }
        if (!player.getAbilities().instabuild) tool.shrink(row.bool("keep") ? 0 : 1);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.3F);
        return true;
    }

    /** The registered id path of a stack's item, for table lookups. */
    public static String idOf(ItemStack s) {
        return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
    }
}
