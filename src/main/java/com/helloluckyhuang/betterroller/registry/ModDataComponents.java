package com.helloluckyhuang.betterroller.registry;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    private static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(CreateBetterRoller.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ROLLER_BLUEPRINT_OWNER =
            DATA_COMPONENTS.registerComponentType("roller_blueprint_owner",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> ROLLER_BLUEPRINT_FILE =
            DATA_COMPONENTS.registerComponentType("roller_blueprint_file",
                    builder -> builder.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
