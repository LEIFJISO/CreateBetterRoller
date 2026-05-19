package com.helloluckyhuang.betterroller.item;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

public class RollerBlueprintAndQuillItem extends Item {
    public RollerBlueprintAndQuillItem(Properties properties) {
        super(properties);
    }

    public static int getHeightOffset(BlockPos first, BlockPos second, BlockPos heightPoint) {
        BoundingBox bounds = BoundingBox.fromCorners(first, second);
        return Mth.clamp(heightPoint.getY() + 1 - bounds.minY(), 0, bounds.getYSpan());
    }
}
