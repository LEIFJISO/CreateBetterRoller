package com.helloluckyhuang.betterroller.client;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;

@EventBusSubscriber(modid = CreateBetterRoller.MODID, value = Dist.CLIENT)
public class RollerBlueprintClientEvents {
    public static final RollerBlueprintAndQuillHandler HANDLER = new RollerBlueprintAndQuillHandler();

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        HANDLER.tick();
        while (ModKeys.TOGGLE_FORWARD_DIRECTION.consumeClick())
            HANDLER.toggleForwardDirection();
        while (ModKeys.TOGGLE_EXTENSION_DIRECTION.consumeClick())
            HANDLER.toggleExtensionDirection();
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (HANDLER.onMouseInput(event.getButton(), event.getAction()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (HANDLER.mouseScrolled(event.getScrollDeltaY()))
            event.setCanceled(true);
    }
}
