package com.oculifelis.atramentum.compat.jei;

import com.oculifelis.atramentum.grammar.Grammar;
import com.oculifelis.atramentum.item.ModItems;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A sentence: verb page, then noun page, bound in a Codex, and what it does. */
final class GrammarCategory implements IRecipeCategory<AtramentumJeiPlugin.GrammarView> {
    private final IRecipeType<AtramentumJeiPlugin.GrammarView> type;
    private final IDrawable icon;
    private final IDrawable arrow;

    GrammarCategory(IRecipeType<AtramentumJeiPlugin.GrammarView> type, IGuiHelper gui) {
        this.type = type;
        this.icon = gui.createDrawableItemLike(ModItems.CODEX.get());
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public IRecipeType<AtramentumJeiPlugin.GrammarView> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("atramentum.jei.grammar");
    }

    @Override
    public int getWidth() {
        return 160;
    }

    @Override
    public int getHeight() {
        return 64;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, AtramentumJeiPlugin.GrammarView v, IFocusGroup focuses) {
        b.addInputSlot(1, 1).setStandardSlotBackground()
            .addIngredients(VanillaTypes.ITEM_STACK, AtramentumJeiPlugin.pages(v.sentence().verb(), "verb"));
        if (!v.sentence().noun().isEmpty()) {
            List<ItemStack> nouns = AtramentumJeiPlugin.pages(v.sentence().noun(), "noun");
            if (!nouns.isEmpty()) b.addInputSlot(19, 1).setStandardSlotBackground().addIngredients(VanillaTypes.ITEM_STACK, nouns);
        }
        if (!v.sentence().adjective().isEmpty()) {
            List<ItemStack> adjs = AtramentumJeiPlugin.pages(v.sentence().adjective(), "adjective");
            if (!adjs.isEmpty()) b.addInputSlot(37, 1).setStandardSlotBackground().addIngredients(VanillaTypes.ITEM_STACK, adjs);
        }
        b.addOutputSlot(91, 1).setStandardSlotBackground().add(new ItemStack(ModItems.CODEX.get()));
    }

    @Override
    public void draw(AtramentumJeiPlugin.GrammarView v, IRecipeSlotsView view, GuiGraphicsExtractor g, double mx, double my) {
        arrow.draw(g, 60, 1);
        var font = Minecraft.getInstance().font;
        boolean fallback = v.id().equals(AtramentumJeiPlugin.FALLBACK);
        String key = fallback ? "atramentum.jei.fallback" : Grammar.sentenceKey(v.id());
        String name = (v.sentence().verb() + " " + v.sentence().noun() + " " + v.sentence().adjective()).trim().replaceAll(" +", " ");
        g.text(font, Component.translatableWithFallback(key, name).getString(), 112, 5, 0xFF404040, false);
        int y = 22;
        if (!fallback) {
            String values = tierValues(v.sentence());
            if (!values.isEmpty()) {
                g.text(font, values, 1, y, 0xFF404040, false);
                y += 10;
            }
        }
        String desc = Component.translatableWithFallback(key + ".desc", "").getString();
        List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(desc), 158);
        for (int i = 0; i < lines.size() && y < getHeight(); i++, y += 10) g.text(font, lines.get(i), 1, y, 0xFF606060, false);
    }

    /** The field that changes with the tier, read through Grammar.stats at each tier: "2 / 3 / 4.5 / 6 damage". */
    private static String tierValues(com.oculifelis.atramentum.data.Tables.Sentence s) {
        int n = com.oculifelis.atramentum.data.Tables.tiers().size();
        if (n == 0) return "";
        String field = null;
        for (String k : Grammar.stats(s, 0).keySet()) {
            for (int t = 1; t < n && field == null; t++) {
                var a = Grammar.stats(s, 0).get(k);
                var b = Grammar.stats(s, t).get(k);
                if (a != null && a.isJsonPrimitive() && (b == null || !a.equals(b))) field = k;
            }
            if (field != null) break;
        }
        if (field == null) return "";
        StringBuilder out = new StringBuilder();
        for (int t = 0; t < n; t++) {
            var e = Grammar.stats(s, t).get(field);
            if (t > 0) out.append(" / ");
            out.append(e != null && e.isJsonPrimitive() ? AtramentumJeiPlugin.num(e.getAsDouble()) : "-");
        }
        return out.append(' ').append(field).toString();
    }
}
