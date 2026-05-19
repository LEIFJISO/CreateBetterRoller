package com.helloluckyhuang.betterroller.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

public class RollerBlueprintAndQuillItem extends Item {
    public RollerBlueprintAndQuillItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.betterroller.roller_blueprint_and_quill.tooltip")
                .withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    public static int getHeightOffset(BlockPos first, BlockPos second, BlockPos heightPoint) {
        BoundingBox bounds = BoundingBox.fromCorners(first, second);
        return Mth.clamp(heightPoint.getY() + 1 - bounds.minY(), 0, bounds.getYSpan());
    }
}
