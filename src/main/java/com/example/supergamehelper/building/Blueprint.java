package com.example.supergamehelper.building;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Чертёж: блоки вычисляются по одному, поэтому большой дом не занимает память. */
public class Blueprint {
    public enum Kind { HOUSE, WALL, TOWER }

    private final Kind kind;
    private final BlockPos origin;
    private final Direction forward;
    private final int width, depth, height;
    private final BlockState material;
    private int x, z;
    private int y = -1;

    public Blueprint(Kind kind, BlockPos origin, Direction forward, int width, int depth, int height, BlockState material) {
        this.kind = kind;
        this.origin = origin;
        this.forward = forward;
        this.width = width;
        this.depth = depth;
        this.height = height;
        this.material = material;
    }

    public boolean done() {
        return y > height;
    }

    public void next() {
        if (++x < width) return;
        x = 0;
        if (++z < depth) return;
        z = 0;
        y++;
    }

    public BlockPos pos() {
        return origin.relative(forward, z).relative(forward.getClockWise(), x - width / 2).above(y);
    }

    /** Блок для текущей клетки или null, если она должна остаться пустой. */
    public BlockState state() {
        boolean sideX = x == 0 || x == width - 1;
        boolean sideZ = z == 0 || z == depth - 1;
        boolean door = x == width / 2 && z == 0;
        if (kind == Kind.WALL) return y >= 0 && y < height ? material : null;
        if (kind == Kind.TOWER) {
            if (y < 0 || y >= height || !(sideX || sideZ) || door && y < 2) return null;
            return material;
        }
        if (y == -1) return material;
        if (y == height) return Blocks.SPRUCE_PLANKS.defaultBlockState();
        if (sideX || sideZ) {
            if (door && y == 0) return Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, forward);
            if (door && y == 1) return null;
            if (sideX && sideZ) return Blocks.STONE_BRICKS.defaultBlockState();
            int along = sideZ ? x : z;
            if ((y == 1 || y == 2) && along % 4 >= 2) return Blocks.GLASS.defaultBlockState();
            return material;
        }
        if (y != 0) return null;
        if (z == depth - 2 && x == 1) return Blocks.CRAFTING_TABLE.defaultBlockState();
        if (z == depth - 2 && x == 2) return Blocks.FURNACE.defaultBlockState();
        if (z == depth - 2 && x == width - 2) return Blocks.CHEST.defaultBlockState();
        return x % 5 == 1 && z % 5 == 1 ? Blocks.TORCH.defaultBlockState() : null;
    }
}
