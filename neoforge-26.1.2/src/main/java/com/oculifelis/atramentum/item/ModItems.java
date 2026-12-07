package com.oculifelis.atramentum.item;

import com.oculifelis.atramentum.Atramentum;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final int MAX_PAGES = 3;

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Atramentum.ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Atramentum.ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Atramentum.ID);

    public static final Supplier<DataComponentType<VellumData>> VELLUM = COMPONENTS.registerComponentType("vellum",
        b -> b.persistent(VellumData.CODEC).networkSynchronized(VellumData.STREAM_CODEC));
    /** The first page a Stitched Folio holds until the second is stitched in. Kept apart from VELLUM so it never reads as a page. */
    public static final Supplier<DataComponentType<VellumData>> FOLIO_FIRST = COMPONENTS.registerComponentType("folio_first",
        b -> b.persistent(VellumData.CODEC).networkSynchronized(VellumData.STREAM_CODEC));
    public static final Supplier<DataComponentType<List<VellumData>>> PAGES = COMPONENTS.registerComponentType("pages",
        b -> b.persistent(VellumData.CODEC.listOf()).networkSynchronized(VellumData.STREAM_CODEC.apply(ByteBufCodecs.list())));

    public static final DeferredItem<ReadingGlassItem> READING_GLASS = ITEMS.registerItem("reading_glass", ReadingGlassItem::new,
        p -> p.stacksTo(1));
    public static final DeferredItem<StylusItem> STYLUS = ITEMS.registerItem("stylus", StylusItem::new,
        p -> p.stacksTo(1).durability(64));
    public static final DeferredItem<Item> BLANK_VELLUM = ITEMS.registerSimpleItem("blank_vellum");
    public static final DeferredItem<InscribedVellumItem> INSCRIBED_VELLUM = ITEMS.registerItem("inscribed_vellum",
        InscribedVellumItem::new, p -> p.stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final Supplier<DataComponentType<net.minecraft.util.Unit>> NIBBED = COMPONENTS.registerComponentType("nibbed",
        b -> b.persistent(net.minecraft.util.Unit.CODEC).networkSynchronized(net.minecraft.network.codec.StreamCodec.unit(net.minecraft.util.Unit.INSTANCE)));
    public static final DeferredItem<Item> NIB = ITEMS.registerSimpleItem("nib");
    public static final DeferredItem<Item> SALT_CURED_VELLUM = ITEMS.registerSimpleItem("salt_cured_vellum");
    public static final DeferredItem<net.minecraft.world.item.BlockItem> INK_WELL = ITEMS
        .registerSimpleBlockItem(com.oculifelis.atramentum.block.ModBlocks.INK_WELL);
    public static final DeferredItem<QuillItem> QUILL = ITEMS.registerItem("quill", QuillItem::new,
        p -> p.stacksTo(1).durability(64));
    public static final DeferredItem<CodexItem> CODEX = ITEMS.registerItem("codex", CodexItem::new,
        p -> p.stacksTo(1).rarity(Rarity.UNCOMMON));

    /** Craft items of the weekly additions, each driven by a row of the treatments table of the same id. */
    public static final String[] CRAFT_IDS = {"blotting_sand", "ash_ink", "rubbing_wax", "salt_mordant", "stitched_folio", "etching_acid", "shadow_ink", "marginalia_lens", "lantern_paper", "doorstep_seal", "star_ledger", "catalog_stamp", "plaster_fresco", "menu_card", "lens_wipe", "field_map", "foundry_stamp", "carbon_paper", "sepia_ink", "whisper_tube", "glider_patch", "storm_quill", "shipping_tag", "guestbook", "concord_codex", "newmoon_ink", "waning_sand"};
    public static final java.util.Map<String, DeferredItem<CraftItem>> CRAFT = new java.util.LinkedHashMap<>();

    static {
        for (String id : CRAFT_IDS) CRAFT.put(id, ITEMS.registerItem(id, p -> new CraftItem(p, id), p -> p));
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.atramentum")).icon(() -> new ItemStack(CODEX.get()))
        .displayItems((p, o) -> {
            o.accept(READING_GLASS.get());
            o.accept(STYLUS.get());
            o.accept(BLANK_VELLUM.get());
            o.accept(QUILL.get());
            o.accept(NIB.get());
            o.accept(SALT_CURED_VELLUM.get());
            o.accept(INK_WELL.get());
            o.accept(CODEX.get());
            for (DeferredItem<CraftItem> c : CRAFT.values()) o.accept(c.get());
        }).build());

    private ModItems() {}

    public static void init(IEventBus bus) {
        ITEMS.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
    }

    public static ItemStack vellum(String kind, int tier) {
        return vellum(new VellumData(kind, tier));
    }

    public static ItemStack vellum(String kind, int tier, int ink) {
        return vellum(new VellumData(kind, tier, ink));
    }

    public static ItemStack vellum(VellumData page) {
        ItemStack stack = new ItemStack(INSCRIBED_VELLUM.get());
        stack.set(VELLUM.get(), page);
        return stack;
    }
}
