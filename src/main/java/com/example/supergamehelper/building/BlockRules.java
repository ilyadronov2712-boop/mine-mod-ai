package com.example.supergamehelper.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockRules {
    private BlockRules() {}

    /** Не трогаем воздух, жидкости, неразрушимое, порталы с рамками и блоки с содержимым. */
    public static boolean breakable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.liquid() || state.hasBlockEntity()) return false;
        if (state.getDestroySpeed(level, pos) < 0 || state.is(Blocks.NETHER_PORTAL)) return false;
        if (state.is(Blocks.OBSIDIAN)) {
            for (Direction side : Direction.values()) {
                if (level.getBlockState(pos.relative(side)).is(Blocks.NETHER_PORTAL)) return false;
            }
        }
        return true;
    }
}
