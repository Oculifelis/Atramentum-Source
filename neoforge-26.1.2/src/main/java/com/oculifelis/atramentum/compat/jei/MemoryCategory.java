package com.oculifelis.atramentum.compat.jei;

import com.oculifelis.atramentum.item.ModItems;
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

/** What leaves each memory: the event on the left, the page a Stylus lifts from it on the right. */
final class MemoryCategory implements IRecipeCategory<AtramentumJeiPlugin.MemoryView> {
    private final IRecipeType<AtramentumJeiPlugin.MemoryView> type;
    private final IDrawable icon;
    private final IDrawable arrow;

    MemoryCategory(IRecipeType<AtramentumJeiPlugin.MemoryView> type, IGuiHelper gui) {
        this.type = type;
        this.icon = gui.createDrawableItemLike(ModItems.READING_GLASS.get());
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public IRecipeType<AtramentumJeiPlugin.MemoryView> getRecipeType() {
        return type;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("atramentum.jei.memory");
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
    public void setRecipe(IRecipeLayoutBuilder b, AtramentumJeiPlugin.MemoryView v, IFocusGroup focuses) {
        b.addInputSlot(1, 1).setStandardSlotBackground().add(new ItemStack(ModItems.BLANK_VELLUM.get()));
        b.addOutputSlot(143, 1).setStandardSlotBackground().add(ModItems.vellum(v.kind(), 0));
    }

    @Override
    public void draw(AtramentumJeiPlugin.MemoryView v, IRecipeSlotsView view, GuiGraphicsExtractor g, double mx, double my) {
        arrow.draw(g, 112, 1);
        var font = Minecraft.getInstance().font;
        var event = font.split(Component.translatable(v.event()), 88);
        if (event.size() == 1) g.text(font, event.get(0), 22, 5, 0xFF404040, false);
        else for (int i = 0; i < Math.min(2, event.size()); i++) g.text(font, event.get(i), 22, 1 + i * 9, 0xFF404040, false);
        int y = 21;
        String filter = !v.entityTag().isEmpty() ? v.entityTag() : v.blockTag();
        if (!filter.isEmpty()) {
            g.text(font, font.plainSubstrByWidth(filter, 158), 1, y, 0xFF707070, false);
            y += 10;
        }
        var kind = com.oculifelis.atramentum.data.Tables.kind(v.kind());
        if (kind != null) {
            String wordKey = "atramentum.word." + v.kind().replace(':', '.').replace('/', '.');
            Component word = Component.translatableWithFallback(wordKey, kind.word());
            Component part = Component.translatableWithFallback("tooltip.atramentum.part." + kind.part(), kind.part());
            Component text = Component.translatable("atramentum.jei.kind", word, part, AtramentumJeiPlugin.num(kind.weight()),
                AtramentumJeiPlugin.num(kind.halfLifeDays()));
            for (var line : font.split(text, 158)) {
                if (y > getHeight() - 18) break;
                g.text(font, line, 1, y, 0xFF404040, false);
                y += 10;
            }
        }
        g.text(font, Component.translatable("atramentum.jei.memory_hint").getString(), 1, getHeight() - 10, 0xFF707070, false);
    }
}
