package com.helloluckyhuang.betterroller.mixin;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.actors.roller.RollerBlockEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RollerBlockEntity.class)
public class RollerBlockEntityMixin {
    @Inject(method = "isValidMaterial", at = @At("HEAD"), cancellable = true)
    protected void isValidMaterial(ItemStack newFilter, CallbackInfoReturnable<Boolean> cir) {
        // 允许蓝图通过过滤
        if (newFilter.is(AllItems.SCHEMATIC)) {
            cir.setReturnValue(true);
        }
    }
}
