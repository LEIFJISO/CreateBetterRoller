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

    public static boolean isLateralZ(BlockPos first, BlockPos second, byte extensionAxis) {
        BoundingBox bounds = BoundingBox.fromCorners(first, second);
        return switch (extensionAxis) {
            case 1 -> true;
            case 2 -> false;
            default -> bounds.getZSpan() <= bounds.getXSpan();
        };
    }

    public static int getCenterAxisOffset(BlockPos first, BlockPos second, BlockPos centerBlock, byte extensionAxis) {
        BoundingBox bounds = BoundingBox.fromCorners(first, second);
        boolean lateralIsZ = isLateralZ(first, second, extensionAxis);
        if (lateralIsZ) {
            return Mth.clamp(centerBlock.getZ() - bounds.minZ(), 0, bounds.getZSpan() - 1);
        } else {
            return Mth.clamp(bounds.maxX() - centerBlock.getX(), 0, bounds.getXSpan() - 1);
        }
    }
}
