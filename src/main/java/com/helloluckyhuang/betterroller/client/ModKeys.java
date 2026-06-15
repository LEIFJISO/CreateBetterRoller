package com.helloluckyhuang.betterroller.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public class ModKeys {
    public static final KeyMapping TOGGLE_EXTENSION_DIRECTION = new KeyMapping(
            "key.betterroller.toggle_extension_direction",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.betterroller"
    );

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_EXTENSION_DIRECTION);
    }
}
