package com.helloluckyhuang.betterroller.registry;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import com.helloluckyhuang.betterroller.item.RollerBlueprintAndQuillItem;
import com.helloluckyhuang.betterroller.item.RollerBlueprintItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateBetterRoller.MODID);

    public static final DeferredItem<Item> EMPTY_ROLLER_BLUEPRINT =
            ITEMS.registerSimpleItem("empty_roller_blueprint", new Item.Properties().stacksTo(1));

    public static final DeferredItem<RollerBlueprintAndQuillItem> ROLLER_BLUEPRINT_AND_QUILL =
            ITEMS.registerItem("roller_blueprint_and_quill", RollerBlueprintAndQuillItem::new,
                    new Item.Properties().stacksTo(1));

    public static final DeferredItem<RollerBlueprintItem> ROLLER_BLUEPRINT =
            ITEMS.registerItem("roller_blueprint", RollerBlueprintItem::new,
                    new Item.Properties().stacksTo(1));

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
    }
}
