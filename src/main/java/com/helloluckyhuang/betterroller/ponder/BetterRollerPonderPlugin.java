package com.helloluckyhuang.betterroller.ponder;

import com.helloluckyhuang.betterroller.CreateBetterRoller;

import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.minecraft.resources.ResourceLocation;

public class BetterRollerPonderPlugin implements PonderPlugin {
    @Override
    public String getModId() {
        return CreateBetterRoller.MODID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        BetterRollerPonderScenes.register(helper);
    }
}
