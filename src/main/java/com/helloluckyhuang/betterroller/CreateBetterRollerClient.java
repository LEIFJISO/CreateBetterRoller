package com.helloluckyhuang.betterroller;

import com.helloluckyhuang.betterroller.ponder.BetterRollerPonderPlugin;
import com.helloluckyhuang.betterroller.registry.ModItems;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = CreateBetterRoller.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = CreateBetterRoller.MODID, value = Dist.CLIENT)
public class CreateBetterRollerClient {
    public CreateBetterRollerClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        CreateBetterRoller.LOGGER.info("HELLO FROM CLIENT SETUP");
        CreateBetterRoller.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        PonderIndex.addPlugin(new BetterRollerPonderPlugin());
        event.enqueueWork(() -> {
            registerCreateTooltip(ModItems.EMPTY_ROLLER_BLUEPRINT.get());
            registerCreateTooltip(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get());
            registerCreateTooltip(ModItems.ROLLER_BLUEPRINT.get());
        });
    }

    private static void registerCreateTooltip(Item item) {
        TooltipModifier.REGISTRY.register(item,
                new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE));
    }
}
