package com.oculifelis.atramentum.craft;

import com.oculifelis.atramentum.block.InkWellBlock;
import com.oculifelis.atramentum.item.VellumData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Ink Well charge use for the Quill. */
public final class Inks {
    public static final String DEFAULT = "iron_gall";

    private Inks() {}

    /** The ink a write used, or null when this page needs a well and none with ink is in reach. */
    public static String pay(ServerLevel level, BlockPos near, VellumData page, boolean nibbed, int strokes) {
        BlockPos well = InkWellBlock.find(level, near);
        if (well == null) return page.tier() == 0 ? DEFAULT : null;
        BlockState s = level.getBlockState(well);
        String chosen = InkWellBlock.inkOf(s);
        if (com.oculifelis.atramentum.data.Tables.ink(chosen).bool("night_only")) {
            if (!level.isDarkOutside()) return null;
        }
        String phase = com.oculifelis.atramentum.data.Tables.ink(chosen).str("phase_only", "");
        if (!phase.isEmpty()) {
            String now = com.oculifelis.atramentum.compat.Hooks.text(level, well, "perigee:phase", "name").toLowerCase(java.util.Locale.ROOT);
            if (!now.isEmpty() && !now.contains(phase)) return null;
        }
        boolean free = nibbed && strokes % 2 == 1;
        if (!free) level.setBlock(well, s.setValue(InkWellBlock.CHARGES, s.getValue(InkWellBlock.CHARGES) - 1), 3);
        return InkWellBlock.inkOf(s);
    }
}
