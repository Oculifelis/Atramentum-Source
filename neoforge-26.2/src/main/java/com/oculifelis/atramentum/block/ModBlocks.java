package com.oculifelis.atramentum.block;

import com.oculifelis.atramentum.Atramentum;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Atramentum.ID);

    public static final DeferredBlock<InkWellBlock> INK_WELL = BLOCKS.registerBlock("ink_well", InkWellBlock::new,
        p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.GLASS).noOcclusion());

    private ModBlocks() {}

    public static void init(IEventBus bus) {
        BLOCKS.register(bus);
    }
}
