package com.oculifelis.atramentum.block;

import com.mojang.serialization.MapCodec;
import com.oculifelis.atramentum.data.Tables;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A small well of one ink: 16 charges, refilled with the ink's item. A Quill within 4 blocks draws from it. */
public final class InkWellBlock extends Block {
    public static final MapCodec<InkWellBlock> CODEC = simpleCodec(InkWellBlock::new);
    public static final int MAX = 16;
    public static final int REACH = 4;
    public static final IntegerProperty CHARGES = IntegerProperty.create("charges", 0, MAX);
    public static final IntegerProperty INK = IntegerProperty.create("ink", 0, 7);
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 8, 13);

    public InkWellBlock(Properties p) {
        super(p);
        registerDefaultState(this.stateDefinition.any().setValue(CHARGES, 0).setValue(INK, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(CHARGES, INK);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        String ink = Tables.inkOfItem(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        if (ink == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        List<String> ids = Tables.inkIds();
        int index = ids.indexOf(ink);
        if (index < 0 || index > 7) return InteractionResult.TRY_WITH_EMPTY_HAND;
        int have = state.getValue(CHARGES);
        // A well holds one ink at a time: only an empty well takes another.
        if (have > 0 && state.getValue(INK) != index) return InteractionResult.TRY_WITH_EMPTY_HAND;
        int per = (int) Tables.ink(ink).num("charges", 4);
        if (have >= MAX) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!level.isClientSide()) {
            level.setBlock(pos, state.setValue(INK, index).setValue(CHARGES, Math.min(MAX, have + per)), 3);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }

    /** The nearest well with ink within reach of a point, or null. */
    public static BlockPos find(Level level, BlockPos around) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(around.offset(-REACH, -REACH, -REACH), around.offset(REACH, REACH, REACH))) {
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof InkWellBlock) || s.getValue(CHARGES) <= 0) continue;
            double d = p.distSqr(around);
            if (d < bestD) {
                bestD = d;
                best = p.immutable();
            }
        }
        return best;
    }

    /** The ink id a well holds. */
    public static String inkOf(BlockState s) {
        List<String> ids = Tables.inkIds();
        int i = s.getValue(INK);
        return i < ids.size() ? ids.get(i) : "iron_gall";
    }
}
