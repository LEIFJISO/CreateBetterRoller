package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "com.simibubi.create.content.schematics.table.SchematicTableMenu$1")
public class SchematicTableInputSlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void betterroller$allowRollerBlueprints(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.is(ModItems.EMPTY_ROLLER_BLUEPRINT.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT.get()))
            cir.setReturnValue(true);
    }
}
