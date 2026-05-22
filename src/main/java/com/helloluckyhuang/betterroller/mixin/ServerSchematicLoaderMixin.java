package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.CreateBetterRoller;
import com.helloluckyhuang.betterroller.item.RollerBlueprintItem;
import com.helloluckyhuang.betterroller.registry.ModItems;
import com.helloluckyhuang.betterroller.util.RollerBlueprintNbt;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.schematics.ServerSchematicLoader;
import com.simibubi.create.content.schematics.table.SchematicTableBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

@Mixin(ServerSchematicLoader.class)
public abstract class ServerSchematicLoaderMixin {
    @Shadow
    private Map<String, ServerSchematicLoader.SchematicUploadEntry> activeUploads;

    @Shadow
    public abstract SchematicTableBlockEntity getTable(Level world, BlockPos pos);

    @Unique
    private final Map<String, ItemStack> betterroller$rollerBlueprintUploads = new HashMap<>();

    @Inject(method = "handleNewUpload", at = @At("HEAD"))
    private void betterroller$rememberRollerUpload(ServerPlayer player, String schematic, long size, BlockPos pos,
                                                   CallbackInfo ci) {
        String playerSchematicId = betterroller$uploadId(player, schematic);
        SchematicTableBlockEntity table = getTable(player.getCommandSenderWorld(), pos);
        ItemStack input = table == null ? ItemStack.EMPTY : table.inventory.getStackInSlot(0);
        if (betterroller$isRollerBlueprintTableInput(input)) {
            betterroller$rollerBlueprintUploads.put(playerSchematicId, input.copyWithCount(1));
        } else {
            betterroller$rollerBlueprintUploads.remove(playerSchematicId);
        }
    }

    @Inject(method = "handleNewUpload", at = @At("RETURN"))
    private void betterroller$forgetRejectedRollerUpload(ServerPlayer player, String schematic, long size, BlockPos pos,
                                                         CallbackInfo ci) {
        String playerSchematicId = betterroller$uploadId(player, schematic);
        if (!activeUploads.containsKey(playerSchematicId))
            betterroller$rollerBlueprintUploads.remove(playerSchematicId);
    }

    @Inject(method = "cancelUpload", at = @At("RETURN"))
    private void betterroller$forgetCancelledRollerUpload(String playerSchematicId, CallbackInfo ci) {
        betterroller$rollerBlueprintUploads.remove(playerSchematicId);
    }

    @Inject(method = "handleFinishedUpload", at = @At("HEAD"), cancellable = true)
    private void betterroller$finishRollerBlueprintUpload(ServerPlayer player, String schematic, CallbackInfo ci) {
        String playerSchematicId = betterroller$uploadId(player, schematic);
        ItemStack originalInput = betterroller$rollerBlueprintUploads.remove(playerSchematicId);
        if (originalInput == null)
            return;

        if (!activeUploads.containsKey(playerSchematicId))
            return;

        ci.cancel();
        ServerSchematicLoader.SchematicUploadEntry removed = activeUploads.remove(playerSchematicId);
        try {
            removed.stream.close();
        } catch (IOException e) {
            CreateBetterRoller.LOGGER.error("Exception thrown when finishing roller blueprint upload: "
                    + playerSchematicId, e);
        }

        Level world = removed.world;
        BlockPos pos = removed.tablePos;
        if (pos == null)
            return;

        BlockState blockState = world.getBlockState(pos);
        if (AllBlocks.SCHEMATIC_TABLE.get() != blockState.getBlock())
            return;

        SchematicTableBlockEntity table = getTable(world, pos);
        if (table == null)
            return;

        table.finishUpload();
        Path path = betterroller$getUploadedSchematicPath(playerSchematicId);
        if (path == null || !betterroller$isRollerBlueprint(path)) {
            table.inventory.setStackInSlot(0, originalInput);
            player.displayClientMessage(Component.translatable("item.betterroller.roller_blueprint.not_roller_blueprint")
                    .withStyle(ChatFormatting.RED), false);
            betterroller$deleteUploadedFile(path);
            return;
        }

        table.inventory.setStackInSlot(1, RollerBlueprintItem.create(schematic, player.getGameProfile().getName()));
    }

    @Unique
    private static boolean betterroller$isRollerBlueprintTableInput(ItemStack stack) {
        return stack.is(ModItems.EMPTY_ROLLER_BLUEPRINT.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT_AND_QUILL.get())
                || stack.is(ModItems.ROLLER_BLUEPRINT.get());
    }

    @Unique
    private static String betterroller$uploadId(ServerPlayer player, String schematic) {
        return player.getGameProfile().getName() + "/" + schematic;
    }

    @Unique
    private static Path betterroller$getUploadedSchematicPath(String playerSchematicId) {
        Path schematicPath = Paths.get("schematics", "uploaded").toAbsolutePath().normalize();
        Path path = schematicPath.resolve(playerSchematicId).normalize();
        if (!path.startsWith(schematicPath) || !Files.exists(path))
            return null;
        return path;
    }

    @Unique
    private static boolean betterroller$isRollerBlueprint(Path path) {
        try {
            return RollerBlueprintNbt.getRoadSurfacePosition(RollerBlueprintNbt.read(path)).isPresent();
        } catch (IOException e) {
            CreateBetterRoller.LOGGER.warn("Failed to read roller blueprint marker from {}", path, e);
            return false;
        }
    }

    @Unique
    private static void betterroller$deleteUploadedFile(Path path) {
        if (path == null)
            return;
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            CreateBetterRoller.LOGGER.warn("Failed to delete invalid roller blueprint upload {}", path, e);
        }
    }
}
