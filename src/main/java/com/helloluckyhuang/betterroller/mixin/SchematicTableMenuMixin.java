package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.util.BetterRollerSchematicTableInputSlot;
import com.simibubi.create.content.schematics.table.SchematicTableMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 使用包装Slot重新包装addSlots(slot)的参数
 * 避免模式蓝图的@Redirect重定向导致蓝图桌放入压路机蓝图的代码失效
 */
@Mixin(value = SchematicTableMenu.class, priority = 900)
public class SchematicTableMenuMixin {
    @ModifyArg(method = "addSlots",
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/content/schematics/table/SchematicTableMenu;addSlot(Lnet/minecraft/world/inventory/Slot;)Lnet/minecraft/world/inventory/Slot;",
                    ordinal = 0),
            index = 0)
    private Slot betterroller$wrapInputSlot(Slot slot) {
        if (slot instanceof BetterRollerSchematicTableInputSlot)
            return slot;
        return new BetterRollerSchematicTableInputSlot(slot);
    }
}
