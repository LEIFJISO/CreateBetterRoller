package com.helloluckyhuang.betterroller.client;

import com.helloluckyhuang.betterroller.item.RollerBlueprintAndQuillItem;
import com.helloluckyhuang.betterroller.registry.ModItems;
import com.helloluckyhuang.betterroller.util.RollerBlueprintNbt;
import com.simibubi.create.AllKeys;
import com.simibubi.create.AllSpecialTextures;
import com.simibubi.create.content.schematics.SchematicExport;
import com.simibubi.create.foundation.utility.CreatePaths;
import com.simibubi.create.foundation.utility.RaycastHelper;
import com.simibubi.create.foundation.utility.RaycastHelper.PredicateTraceResult;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class RollerBlueprintAndQuillHandler {
    private final Object selectionOutline = new Object();
    private final Object heightOutline = new Object();
    private final Object centerAxisOutline = new Object();

    public BlockPos firstPos;
    public BlockPos secondPos;
    private BlockPos selectedPos;
    private BlockPos selectedHeightPos;
    private Direction selectedFace;
    private Integer heightOffset;
    private byte extensionAxis;
    private Integer centerAxisOffset;
    private Byte forwardDirection;
    private int range = 10;

    public boolean mouseScrolled(double delta) {
        if (!isActive())
            return false;
        if (!AllKeys.ctrlDown())
            return false;
        if (secondPos == null)
            range = (int) Mth.clamp(range + delta, 1, 100);
        if (selectedFace == null)
            return true;

        AABB bb = new AABB(Vec3.atLowerCornerOf(firstPos), Vec3.atLowerCornerOf(secondPos));
        Vec3i vec = selectedFace.getNormal();
        Vec3 projectedView = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        if (bb.contains(projectedView))
            delta *= -1;

        int intDelta = (int) (delta > 0 ? Math.ceil(delta) : Math.floor(delta));

        int x = vec.getX() * intDelta;
        int y = vec.getY() * intDelta;
        int z = vec.getZ() * intDelta;

        AxisDirection axisDirection = selectedFace.getAxisDirection();
        if (axisDirection == AxisDirection.NEGATIVE)
            bb = bb.move(-x, -y, -z);

        double maxX = Math.max(bb.maxX - x * axisDirection.getStep(), bb.minX);
        double maxY = Math.max(bb.maxY - y * axisDirection.getStep(), bb.minY);
        double maxZ = Math.max(bb.maxZ - z * axisDirection.getStep(), bb.minZ);
        bb = new AABB(bb.minX, bb.minY, bb.minZ, maxX, maxY, maxZ);

        firstPos = BlockPos.containing(bb.minX, bb.minY, bb.minZ);
        secondPos = BlockPos.containing(bb.maxX, bb.maxY, bb.maxZ);
        if (heightOffset != null)
            heightOffset = clampHeightOffset(heightOffset);
        centerAxisOffset = null;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.dimensions",
                    (int) bb.getXsize() + 1, (int) bb.getYsize() + 1, (int) bb.getZsize() + 1), true);
        }

        return true;
    }

    public boolean onMouseInput(int button, int action) {
        if (action != GLFW.GLFW_PRESS || button != GLFW.GLFW_MOUSE_BUTTON_RIGHT)
            return false;
        if (!isActive())
            return false;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null)
            return false;

        if (player.isShiftKeyDown()) {
            if (heightOffset != null && centerAxisOffset == null) {
                centerAxisOffset = -1;
                player.displayClientMessage(Component.translatable(
                        "item.betterroller.roller_blueprint_and_quill.center_default"), true);
                return true;
            }
            discard();
            return true;
        }

        if (secondPos != null && heightOffset != null && centerAxisOffset != null) {
            Minecraft.getInstance().setScreen(new RollerBlueprintNameScreen(this));
            return true;
        }

        if (selectedPos == null) {
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.no_target"), true);
            return true;
        }

        if (firstPos == null) {
            firstPos = selectedPos;
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.first"), true);
            return true;
        }

        if (secondPos == null) {
            secondPos = selectedPos;
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.second"), true);
            return true;
        }

        if (heightOffset == null) {
            if (selectedHeightPos == null) {
                player.displayClientMessage(Component.translatable(
                        "item.betterroller.roller_blueprint_and_quill.no_target"), true);
                return true;
            }
            heightOffset = RollerBlueprintAndQuillItem.getHeightOffset(firstPos, secondPos, selectedHeightPos);
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.height", heightOffset), true);
            return true;
        }

        if (centerAxisOffset == null) {
            if (selectedHeightPos == null) {
                player.displayClientMessage(Component.translatable(
                        "item.betterroller.roller_blueprint_and_quill.no_target"), true);
                return true;
            }
            centerAxisOffset = RollerBlueprintAndQuillItem.getCenterAxisOffset(
                    firstPos, secondPos, selectedHeightPos, extensionAxis);
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.center_axis", centerAxisOffset), true);
            if (forwardDirection == null) {
                player.displayClientMessage(Component.translatable(
                        "item.betterroller.roller_blueprint_and_quill.forward_hint"), false);
                player.displayClientMessage(Component.translatable(
                        "item.betterroller.roller_blueprint_and_quill.forward_warning")
                        .withStyle(ChatFormatting.YELLOW), false);
            }
            return true;
        }

        return true;
    }

    public void toggleExtensionDirection() {
        if (!isActive() || firstPos == null || secondPos == null || heightOffset == null)
            return;

        extensionAxis = (byte) ((extensionAxis + 1) % 3);

        boolean hadCenterAxis = centerAxisOffset != null;
        centerAxisOffset = null;
        forwardDirection = null;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null)
            return;

        String key = switch (extensionAxis) {
            case 1 -> "item.betterroller.roller_blueprint_and_quill.extension_x";
            case 2 -> "item.betterroller.roller_blueprint_and_quill.extension_z";
            default -> "item.betterroller.roller_blueprint_and_quill.extension_auto";
        };

        if (hadCenterAxis) {
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.extension_reset", Component.translatable(key)), true);
        } else {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    public void toggleForwardDirection() {
        if (!isActive() || firstPos == null || secondPos == null || heightOffset == null)
            return;

        boolean lateralIsZ = RollerBlueprintAndQuillItem.isLateralZ(firstPos, secondPos, extensionAxis);

        if (forwardDirection == null) {
            forwardDirection = lateralIsZ ? (byte) 0 : (byte) 2;
        } else if (forwardDirection == 0) {
            forwardDirection = (byte) 1;
        } else if (forwardDirection == 1) {
            forwardDirection = null;
        } else if (forwardDirection == 2) {
            forwardDirection = (byte) 3;
        } else {
            forwardDirection = null;
        }

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null)
            return;

        if (forwardDirection == null) {
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.forward_auto"), true);
        } else {
            String dirKey = switch (forwardDirection) {
                case 0 -> "item.betterroller.roller_blueprint_and_quill.forward_east";
                case 1 -> "item.betterroller.roller_blueprint_and_quill.forward_west";
                case 2 -> "item.betterroller.roller_blueprint_and_quill.forward_south";
                default -> "item.betterroller.roller_blueprint_and_quill.forward_north";
            };
            player.displayClientMessage(Component.translatable(dirKey), true);
        }
    }

    public void discard() {
        LocalPlayer player = Minecraft.getInstance().player;
        firstPos = null;
        secondPos = null;
        selectedFace = null;
        heightOffset = null;
        extensionAxis = 0;
        centerAxisOffset = null;
        forwardDirection = null;
        if (player != null) {
            player.displayClientMessage(Component.translatable(
                    "item.betterroller.roller_blueprint_and_quill.cleared"), true);
        }
    }

    public void tick() {
        if (!isActive())
            return;

        updateSelectedPos();
        updateSelectedFace();

        AABB currentSelectionBox = getCurrentSelectionBox();
        if (currentSelectionBox != null) {
            Outliner.getInstance().chaseAABB(selectionOutline, currentSelectionBox)
                    .colored(0x6886c5)
                    .withFaceTextures(AllSpecialTextures.CHECKERED, AllSpecialTextures.HIGHLIGHT_CHECKERED)
                    .lineWidth(1 / 16f)
                    .highlightFace(selectedFace);
        }

        AABB heightBox = getHeightSelectionBox();
        if (heightBox != null) {
            Outliner.getInstance().chaseAABB(heightOutline, heightBox)
                    .colored(0x6fc56f)
                    .lineWidth(1 / 16f);
        }

        AABB centerAxisBox = getCenterAxisBox();
        if (centerAxisBox != null) {
            Outliner.getInstance().chaseAABB(centerAxisOutline, centerAxisBox)
                    .colored(0xc5a868)
                    .lineWidth(1 / 16f);
        }
    }

    public void saveSchematic(String name) {
        if (firstPos == null || secondPos == null || heightOffset == null || centerAxisOffset == null)
            return;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level == null || player == null)
            return;

        byte resolvedForward = resolveForwardDirection(player);

        SchematicExport.SchematicExportResult result = RollerBlueprintNbt.saveSchematic(
                CreatePaths.SCHEMATICS_DIR, name, false, minecraft.level, firstPos, secondPos, heightOffset,
                extensionAxis, centerAxisOffset, resolvedForward);
        if (result == null) {
            player.displayClientMessage(Component.translatable("item.betterroller.roller_blueprint_and_quill.failed")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        player.displayClientMessage(Component.translatable("item.betterroller.roller_blueprint_and_quill.saved",
                result.file().getFileName().toString()), true);
        firstPos = null;
        secondPos = null;
        selectedHeightPos = null;
        selectedFace = null;
        heightOffset = null;
        extensionAxis = 0;
        centerAxisOffset = null;
        forwardDirection = null;
    }

    private byte resolveForwardDirection(LocalPlayer player) {
        if (forwardDirection != null)
            return forwardDirection;
        boolean lateralIsZ = RollerBlueprintAndQuillItem.isLateralZ(firstPos, secondPos, extensionAxis);
        Vec3 look = player.getLookAngle();
        if (lateralIsZ) {
            return (byte) (look.x >= 0 ? 0 : 1);
        } else {
            return (byte) (look.z >= 0 ? 2 : 3);
        }
    }

    private void updateSelectedPos() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null)
            return;

        if (AllKeys.ACTIVATE_TOOL.isPressed()) {
            float partialTicks = AnimationTickHolder.getPartialTicks();
            Vec3 targetVec = player.getEyePosition(partialTicks).add(player.getLookAngle().scale(range));
            selectedPos = BlockPos.containing(targetVec);
            selectedHeightPos = selectedPos;
            return;
        }

        BlockHitResult trace = RaycastHelper.rayTraceRange(player.level(), player, 75);
        if (trace == null || trace.getType() != Type.BLOCK) {
            selectedPos = null;
            selectedHeightPos = null;
            return;
        }

        BlockPos hit = trace.getBlockPos();
        selectedHeightPos = hit;

        boolean replaceable = player.level().getBlockState(hit)
                .canBeReplaced(new BlockPlaceContext(new UseOnContext(player, InteractionHand.MAIN_HAND, trace)));
        if (trace.getDirection().getAxis().isVertical() && !replaceable)
            hit = hit.relative(trace.getDirection());
        selectedPos = hit;
    }

    private void updateSelectedFace() {
        selectedFace = null;
        if (secondPos == null)
            return;

        AABB bb = new AABB(Vec3.atLowerCornerOf(firstPos), Vec3.atLowerCornerOf(secondPos))
                .expandTowards(1, 1, 1)
                .inflate(.45f);
        Vec3 projectedView = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean inside = bb.contains(projectedView);
        PredicateTraceResult result =
                RaycastHelper.rayTraceUntil(Minecraft.getInstance().player, 70,
                        pos -> inside ^ bb.contains(VecHelper.getCenterOf(pos)));
        selectedFace = result.missed() ? null
                : inside ? result.getFacing().getOpposite() : result.getFacing();
    }

    private AABB getCurrentSelectionBox() {
        if (secondPos == null) {
            if (firstPos == null)
                return selectedPos == null ? null : new AABB(selectedPos);
            return selectedPos == null ? new AABB(firstPos)
                    : new AABB(Vec3.atLowerCornerOf(firstPos), Vec3.atLowerCornerOf(selectedPos))
                    .expandTowards(1, 1, 1);
        }
        return new AABB(Vec3.atLowerCornerOf(firstPos), Vec3.atLowerCornerOf(secondPos))
                .expandTowards(1, 1, 1);
    }

    private AABB getHeightSelectionBox() {
        if (firstPos == null || secondPos == null)
            return null;

        if (heightOffset != null)
            return getHeightLayerBox(heightOffset);

        if (selectedHeightPos == null)
            return null;

        return getHeightLayerBox(RollerBlueprintAndQuillItem.getHeightOffset(firstPos, secondPos, selectedHeightPos));
    }

    private AABB getHeightLayerBox(int offset) {
        BoundingBox bounds = BoundingBox.fromCorners(firstPos, secondPos);
        int y = bounds.minY() + Mth.clamp(offset, 0, bounds.getYSpan());
        return new AABB(bounds.minX(), y, bounds.minZ(), bounds.maxX() + 1, y + 1, bounds.maxZ() + 1);
    }

    private AABB getCenterAxisBox() {
        if (firstPos == null || secondPos == null || heightOffset == null)
            return null;

        BoundingBox bounds = BoundingBox.fromCorners(firstPos, secondPos);
        boolean lateralIsZ = RollerBlueprintAndQuillItem.isLateralZ(firstPos, secondPos, extensionAxis);

        if (centerAxisOffset != null) {
            if (centerAxisOffset < 0)
                return getCenterAxisLayerBox(bounds, lateralIsZ, -1);
            return getCenterAxisLayerBox(bounds, lateralIsZ, centerAxisOffset);
        }

        if (selectedHeightPos == null)
            return null;

        int previewOffset = RollerBlueprintAndQuillItem.getCenterAxisOffset(
                firstPos, secondPos, selectedHeightPos, extensionAxis);
        return getCenterAxisLayerBox(bounds, lateralIsZ, previewOffset);
    }

    private AABB getCenterAxisLayerBox(BoundingBox bounds, boolean lateralIsZ, int offset) {
        if (lateralIsZ) {
            int pos = (offset < 0) ? bounds.minZ() + bounds.getZSpan() / 2 : bounds.minZ() + offset;
            pos = Mth.clamp(pos, bounds.minZ(), bounds.maxZ());
            return new AABB(bounds.minX(), bounds.minY(), pos, bounds.maxX() + 1, bounds.maxY() + 1, pos + 1);
        } else {
            int pos = (offset < 0) ? bounds.minX() + bounds.getXSpan() / 2 : bounds.maxX() - offset;
            pos = Mth.clamp(pos, bounds.minX(), bounds.maxX());
            return new AABB(pos, bounds.minY(), bounds.minZ(), pos + 1, bounds.maxY() + 1, bounds.maxZ() + 1);
        }
    }

    private int clampHeightOffset(int offset) {
        BoundingBox bounds = BoundingBox.fromCorners(firstPos, secondPos);
        return Mth.clamp(offset, 0, bounds.getYSpan());
    }

    private boolean isActive() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.level != null && minecraft.player != null && minecraft.screen == null
                && ModItems.ROLLER_BLUEPRINT_AND_QUILL.get() == minecraft.player.getMainHandItem().getItem();
    }
}
