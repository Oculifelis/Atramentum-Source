package com.oculifelis.atramentum.compat.jei;

import com.oculifelis.atramentum.Atramentum;
import com.oculifelis.atramentum.data.Tables;
import com.oculifelis.atramentum.item.ModItems;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** JEI pages built from the data tables: what writes each memory (Memory) and what each sentence does (Grammar). */
@JeiPlugin
public final class AtramentumJeiPlugin implements IModPlugin {
    static final IRecipeType<MemoryView> MEMORY = IRecipeType.create(Atramentum.ID, "memory", MemoryView.class);
    static final IRecipeType<GrammarView> GRAMMAR = IRecipeType.create(Atramentum.ID, "grammar", GrammarView.class);

    static final Identifier FALLBACK = Atramentum.id("fallback");

    /** Trims a number to at most three decimals, without trailing zeros. */
    static String num(double d) {
        String t = String.format(java.util.Locale.ROOT, "%.3f", d).replaceAll("0+$", "");
        return t.endsWith(".") ? t.substring(0, t.length() - 1) : t;
    }

    /** One source row: an event (with its entity or block filter) writes a kind. */
    public record MemoryView(String event, String kind, String entityTag, String blockTag) {}

    /** One sentence: verb page + optional noun page ("*" = any noun) gives an effect. */
    public record GrammarView(Identifier id, Tables.Sentence sentence) {}

    @Override
    public Identifier getPluginUid() {
        return Atramentum.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration r) {
        var gui = r.getJeiHelpers().getGuiHelper();
        r.addRecipeCategories(new MemoryCategory(MEMORY, gui), new GrammarCategory(GRAMMAR, gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration r) {
        List<MemoryView> memory = new ArrayList<>();
        for (Tables.Source s : Tables.SOURCES.entries().values()) {
            memory.add(new MemoryView(s.label().isEmpty() ? "atramentum.jei.event." + s.event() : s.label(), s.kind().toString(), s.entityTag(), s.blockTag()));
        }
        memory.sort((a, b) -> a.event().equals(b.event()) ? a.kind().compareTo(b.kind()) : a.event().compareTo(b.event()));
        r.addRecipes(MEMORY, memory);
        List<GrammarView> grammar = new ArrayList<>();
        Tables.sentences().forEach((id, s) -> {
            if (!"*".equals(s.noun())) grammar.add(new GrammarView(id, s));
        });
        grammar.sort((a, b) -> a.id().compareTo(b.id()));
        // One page explains the rule for every verb + noun pair the table does not list.
        grammar.add(new GrammarView(FALLBACK, new Tables.Sentence("*", "*", "*", "", new com.google.gson.JsonObject(),
            new com.google.gson.JsonObject(), List.of())));
        r.addRecipes(GRAMMAR, grammar);
    }

    private static mezz.jei.api.runtime.IJeiRuntime runtime;

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime r) {
        runtime = r;
    }

    /** Dev page shots only: opens a JEI page ("grammar", "memory", or "undead" for what an Undead page is used in). */
    public static void testShow(String what) {
        if (runtime == null) return;
        var gui = runtime.getRecipesGui();
        switch (what) {
            case "grammar" -> gui.showTypes(List.of(GRAMMAR));
            case "memory" -> gui.showTypes(List.of(MEMORY));
            default -> gui.show(runtime.getJeiHelpers().getFocusFactory().createFocus(
                mezz.jei.api.recipe.RecipeIngredientRole.INPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                ModItems.vellum("atramentum:battle/undead", 2)));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration r) {
        r.addCraftingStation(MEMORY, new ItemStack(ModItems.READING_GLASS.get()));
        r.addCraftingStation(MEMORY, new ItemStack(ModItems.STYLUS.get()));
        r.addCraftingStation(GRAMMAR, new ItemStack(ModItems.CODEX.get()));
    }

    /** Vellum stacks (Faint) for every kind with the given word, or every kind of a part when word is "*". */
    static List<ItemStack> pages(String word, String part) {
        List<ItemStack> out = new ArrayList<>();
        Tables.KINDS.entries().forEach((id, k) -> {
            boolean match = "*".equals(word) ? k.part().equals(part) : k.word().equalsIgnoreCase(word);
            if (match) out.add(ModItems.vellum(id.toString(), 0));
        });
        return out;
    }
}
