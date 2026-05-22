package com.helloluckyhuang.betterroller.util;

import com.helloluckyhuang.betterroller.registry.ModItems;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class BetterRollerSchematicTableInputSlot extends Slot {
    private final Slot delegate;

    public BetterRollerSchematicTableInputSlot(Slot delegate) {
        super(new SimpleContainer(1), delegate.getContainerSlot(), delegate.x, delegate.y);
        this.delegate = delegate;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return delegate.mayPlace(stack) || isRollerBlueprint(stack);
    }

    @Override
    public ItemStack getItem() {
        return delegate.getItem();
    }

    @Override
    public boolean hasItem() {
        return delegate.hasItem();
    }

    @Override
    public void setByPlayer(ItemStack newStack, ItemStack oldStack) {
        delegate.setByPlayer(newStack, oldStack);
    }

    @Override
    public void set(ItemStack stack) {
        delegate.set(stack);
    }

    @Override
    public void setChanged() {
        delegate.setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return delegate.getMaxStackSize();
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return delegate.getMaxStackSize(stack);
    }

    @Override
    public ItemStack remove(int amount) {
        return delegate.remove(amount);
    }

    @Override
    public boolean mayPickup(Player player) {
        return delegate.mayPickup(player);
    }

    @Override
    public void onTake(Player player, ItemStack stack) {
        delegate.onTake(player, stack);
    }

    @Override
    public boolean isActive() {
        return delegate.isActive();
    }

    @Override
    public boolean isHighlightable() {
        return delegate.isHighlightable();
    }

    private static boolean isRollerBlueprint(ItemStack stack) {
        return stack.is(ModItems.EMPTY_ROLLER_BLUEPRINT.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT.get());
    }
}
