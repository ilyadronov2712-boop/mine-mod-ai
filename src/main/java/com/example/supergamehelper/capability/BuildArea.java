package com.example.supergamehelper.capability;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Зона стройки или расчистки: два противоположных угла в одном измерении. */
public record BuildArea(GlobalPos first, GlobalPos second) {
    public BuildArea {
        if (!first.dimension().equals(second.dimension())) {
            throw new IllegalArgumentException("Углы зоны должны быть в одном измерении");
        }
    }

    public BoundingBox box() {
        return BoundingBox.fromCorners(first.pos(), second.pos());
    }

    public boolean contains(Level level, BlockPos pos) {
        return level.dimension().equals(first.dimension()) && box().isInside(pos);
    }
}
