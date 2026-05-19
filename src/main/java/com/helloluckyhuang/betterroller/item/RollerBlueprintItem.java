package com.helloluckyhuang.betterroller.item;

import com.helloluckyhuang.betterroller.registry.ModDataComponents;
import com.helloluckyhuang.betterroller.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class RollerBlueprintItem extends Item {
    public RollerBlueprintItem(Properties properties) {
        super(properties);
    }

    public static ItemStack create(String schematic, String owner) {
        ItemStack blueprint = new ItemStack(ModItems.ROLLER_BLUEPRINT.get());
        blueprint.set(ModDataComponents.ROLLER_BLUEPRINT_OWNER.get(), owner);
        blueprint.set(ModDataComponents.ROLLER_BLUEPRINT_FILE.get(), schematic);
        return blueprint;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String schematic = stack.get(ModDataComponents.ROLLER_BLUEPRINT_FILE.get());

        if (schematic == null) {
            tooltip.add(Component.translatable("item.betterroller.roller_blueprint.invalid")
                    .withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(Component.literal(schematic).withStyle(ChatFormatting.GOLD));
        }

        super.appendHoverText(stack, context, tooltip, flag);
    }
}
