package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.registry.ModDataComponents;
import com.helloluckyhuang.betterroller.registry.ModItems;
import com.helloluckyhuang.betterroller.util.CurveRoute;
import com.helloluckyhuang.betterroller.util.RollerBlueprintNbt;
import com.helloluckyhuang.betterroller.util.RollerTrainTracker;
import com.helloluckyhuang.betterroller.util.SchematicTemplate;
import com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.foundation.item.ItemHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.BiConsumer;

@Mixin(RollerMovementBehaviour.class)
public abstract class RollerMovementBehaviourMixin {
    @Shadow
    protected abstract void destroyBlock(MovementContext context, BlockPos breakingPos);

    @Unique
    String createBetterRoller211$schematicName = "";

    @Unique
    SchematicTemplate createBetterRoller211$template = null;

    @Unique
    long createBetterRoller211$curveInfo = 666;

    @Unique
    CurveRoute createBetterRoller211$curve = new CurveRoute();

    @Inject(method = "visitNewPosition", at = @At("HEAD"), cancellable = true)
    public void visitNewPosition(MovementContext context, BlockPos pos, CallbackInfo ci) {
        ItemStack item = createBetterRoller211$getFilterItem(context);
        if (!item.is(ModItems.ROLLER_BLUEPRINT.get()))
            return;

        Level world = context.world;
        BlockState stateVisited = world.getBlockState(pos);
        if (!stateVisited.isRedstoneConductor(world, pos))
            ((BlockBreakingMovementBehaviour) (Object) this).damageEntities(context, pos, world);
        if (world.isClientSide) {
            ci.cancel();
            return;
        }

        if (!createBetterRoller211$loadSchematic(world, item)) {
            ci.cancel();
            return;
        }

        createBetterRoller211$loadCurve(context, pos);

        List<BlockPos> positionsToBreak = createBetterRoller211$getSchematicPositionsToBreak(context, pos,
                createBetterRoller211$curve, createBetterRoller211$template, world);
        if (!positionsToBreak.isEmpty()) {
            createBetterRoller211$scheduleSchematicBreaking(context, pos, positionsToBreak);
            ci.cancel();
            return;
        }

        createBetterRoller211$triggerSchematicPaver(context, pos, createBetterRoller211$curve,
                createBetterRoller211$template, world);
        ci.cancel();
    }

    @Inject(method = "onBlockBroken", at = @At("HEAD"), cancellable = true)
    protected void onBlockBroken(MovementContext context, BlockPos pos, BlockState brokenState, CallbackInfo ci) {
        ItemStack item = createBetterRoller211$getFilterItem(context);
        if (!item.is(ModItems.ROLLER_BLUEPRINT.get()))
            return;
        if (!context.data.contains("ReferencePos"))
            return;

        if (brokenState.getBlock() instanceof FallingBlock) {
            context.data.putInt("WaitingTicks", 10);
            context.data.put("LastPos", NbtUtils.writeBlockPos(pos));
            context.stall = true;
        }

        BlockPos referencePos = NBTHelper.readBlockPos(context.data, "ReferencePos");
        if (createBetterRoller211$loadSchematic(context.world, item)) {
            createBetterRoller211$loadCurve(context, referencePos);
            for (BlockPos otherPos : createBetterRoller211$getSchematicPositionsToBreak(context, referencePos,
                    createBetterRoller211$curve, createBetterRoller211$template, context.world)) {
                if (!otherPos.equals(pos))
                    destroyBlock(context, otherPos);
            }
            createBetterRoller211$triggerSchematicPaver(context, referencePos, createBetterRoller211$curve,
                    createBetterRoller211$template, context.world);
        }

        context.data.remove("ReferencePos");
        ci.cancel();
    }

    @Unique
    private ItemStack createBetterRoller211$getFilterItem(MovementContext context) {
        return ItemStack.parseOptional(context.world.registryAccess(), context.blockEntityData.getCompound("Filter"));
    }

    @Unique
    private void createBetterRoller211$triggerSchematicPaver(MovementContext context, BlockPos pos, CurveRoute route,
                                                             SchematicTemplate structureTemplate, Level world) {
        if (createBetterRoller211$paveSchematic(context, pos, route, structureTemplate, world)) {
            context.data.putInt("WaitingTicks", 2);
            context.data.put("LastPos", NbtUtils.writeBlockPos(pos));
            context.stall = true;
        }
    }

    @Unique
    private boolean createBetterRoller211$paveSchematic(MovementContext context, BlockPos pos, CurveRoute route,
                                                        SchematicTemplate structureTemplate, Level world) {
        final boolean[] placedAnyBlock = {false};
        createBetterRoller211$forEachSchematicTarget(pos, route, structureTemplate, world, context.motion, (blockPos, blockState) -> {
            if (createBetterRoller211$myTryFill(context, blockPos, blockState))
                placedAnyBlock[0] = true;
        });
        return placedAnyBlock[0];
    }

    @Unique
    private void createBetterRoller211$forEachSchematicTarget(BlockPos pos, CurveRoute route,
                                                               SchematicTemplate structureTemplate, Level world,
                                                               Vec3 actualMotion,
                                                               BiConsumer<BlockPos, BlockState> consumer) {
        if (structureTemplate == null)
            return;
        if (structureTemplate.getHeightOffset() == -1)
            return;

        boolean rotated = structureTemplate.isRotated();
        Vec3 forwardVec = createBetterRoller211$getForwardVec(structureTemplate.getForwardDirection(), rotated);
        Vec3 formulaDir = rotated ? new Vec3(-1, 0, 0) : new Vec3(0, 0, 1);
        Vec3 intrinsicBinormal = forwardVec.cross(new Vec3(0, 1, 0));
        boolean baseFlip = intrinsicBinormal.dot(formulaDir) < 0;

        Vec3 actualBinormal = null;
        Vec3 horizontalMotion = new Vec3(actualMotion.x, 0, actualMotion.z);
        if (horizontalMotion.lengthSqr() > 1e-6)
            actualBinormal = horizontalMotion.normalize().cross(new Vec3(0, 1, 0));

        for (int x = -1; x < 2; x++) {
            for (int z = -1; z < 2; z++) {
                Vec3 testPoint0 = new Vec3(pos.getX() + x + 0.55, 80, pos.getZ() + z + 0.55);
                CurveRoute.Frame frame = route.getFrame(testPoint0);

                if (frame == null)
                    return;

                Vec3 nearest0 = frame.nearestPoint;
                Vec3 normal0 = frame.normal0;
                Vec3 binormal0 = frame.binormal0;

                boolean tangentReversed = actualBinormal != null && binormal0.dot(actualBinormal) < 0;
                boolean flipLateral = tangentReversed ^ baseFlip;

                Vec3 correctedTangent = tangentReversed ? frame.tangent0.scale(-1) : frame.tangent0;
                Rotation rotation = createBetterRoller211$relativeRotation(forwardVec, correctedTangent);

                double localX = route.getPatternDistance(frame);

                for (int oy = structureTemplate.getLowerBound(); oy <= structureTemplate.getUpperBound(); oy++) {
                    int y = oy + (int) nearest0.y;
                    Vec3 testPoint = new Vec3(pos.getX() + x + 0.55, y, pos.getZ() + z + 0.55);
                    BlockPos blockPos = BlockPos.containing(testPoint);

                    Vec3 vec = testPoint.subtract(nearest0);
                    double localY = vec.dot(normal0) - 0.15;
                    double localZ = vec.dot(binormal0);
                    if (flipLateral) localZ = -localZ;

                    BlockState blockState = createBetterRoller211$rotateBlockState(
                            structureTemplate.getBlockState(localX, localY, localZ), rotation);
                    if (createBetterRoller211$shouldTryPlace(blockState, world, blockPos))
                        consumer.accept(blockPos, blockState);
                }

                for (int oy = structureTemplate.getLowerBound() - 1; oy > structureTemplate.getLowerBound() - 100; oy--) {
                    int y = oy + (int) nearest0.y;
                    Vec3 testPoint = new Vec3(pos.getX() + x + 0.55, y, pos.getZ() + z + 0.55);
                    BlockPos blockPos = BlockPos.containing(testPoint);

                    if (world.getBlockState(blockPos).isFaceSturdy(world, blockPos, Direction.UP))
                        break;

                    Vec3 vec = testPoint.subtract(nearest0);
                    double localY = vec.dot(normal0) - 0.15;
                    double localZ = vec.dot(binormal0);
                    if (flipLateral) localZ = -localZ;

                    BlockState blockState = createBetterRoller211$rotateBlockState(
                            structureTemplate.getBlockState(localX, localY, localZ), rotation);
                    if (createBetterRoller211$shouldTryPlace(blockState, world, blockPos))
                        consumer.accept(blockPos, blockState);
                }
            }
        }
    }

    @Unique
    private boolean createBetterRoller211$shouldTryPlace(BlockState blockState, Level world, BlockPos blockPos) {
        if (blockState == null || blockState.isAir() || blockState.is(Blocks.STRUCTURE_VOID))
            return false;
        return !blockState.is(world.getBlockState(blockPos).getBlock()); // GPT你不要改这个，就这么办就行了
    }

    @Unique
    private static BlockState createBetterRoller211$rotateBlockState(BlockState blockState, Rotation rotation) {
        if (blockState == null || rotation == Rotation.NONE)
            return blockState;
        return new StructureTransform(BlockPos.ZERO, Direction.Axis.Y, rotation, Mirror.NONE).apply(blockState);
    }

    @Unique
    private static int createBetterRoller211$quarterTurns(Vec3 direction) {
        Vec3 h = new Vec3(direction.x, 0, direction.z);
        if (h.lengthSqr() < 1.0E-6)
            return 0;
        h = h.normalize();
        return Math.floorMod((int) Math.round(Math.atan2(h.z, h.x) / (Math.PI / 2.0)), 4);
    }

    @Unique
    private static Rotation createBetterRoller211$relativeRotation(Vec3 from, Vec3 to) {
        int rel = Math.floorMod(createBetterRoller211$quarterTurns(to) - createBetterRoller211$quarterTurns(from), 4);
        return switch (rel) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    @Unique
    private static Vec3 createBetterRoller211$getForwardVec(byte forwardDirection, boolean rotated) {
        return switch (forwardDirection) {
            case 0 -> new Vec3(1, 0, 0);
            case 1 -> new Vec3(-1, 0, 0);
            case 2 -> new Vec3(0, 0, 1);
            case 3 -> new Vec3(0, 0, -1);
            default -> rotated ? new Vec3(0, 0, 1) : new Vec3(1, 0, 0);
        };
    }

    @Unique
    private List<BlockPos> createBetterRoller211$getSchematicPositionsToBreak(MovementContext context, BlockPos pos,
                                                                               CurveRoute route,
                                                                               SchematicTemplate structureTemplate,
                                                                               Level world) {
        List<BlockPos> positions = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        createBetterRoller211$forEachSchematicTarget(pos, route, structureTemplate, world, context.motion, (blockPos, blockState) -> {
            if (!seen.add(blockPos))
                return;
            if (createBetterRoller211$needsBreakingBeforeFill(context, blockPos, blockState))
                positions.add(blockPos);
        });
        return positions;
    }

    @Unique
    private boolean createBetterRoller211$needsBreakingBeforeFill(MovementContext context, BlockPos targetPos, BlockState toPlace) {
        Level level = context.world;
        if (!level.isLoaded(targetPos))
            return false;
        BlockState existing = level.getBlockState(targetPos);
        if (existing.equals(toPlace))
            return false;
        if (createBetterRoller211$isSameBlockStateUpdate(existing, toPlace))
            return false;
        if (createBetterRoller211$canReplaceLikeRoller(level, targetPos, existing))
            return false;
        return ((RollerMovementBehaviour) (Object) this).canBreak(level, targetPos, existing);
    }

    @Unique
    private boolean createBetterRoller211$canReplaceLikeRoller(Level level, BlockPos targetPos, BlockState existing) {
        return existing.is(BlockTags.LEAVES) || existing.canBeReplaced()
                || (existing.getCollisionShape(level, targetPos).isEmpty() && !existing.is(BlockTags.PORTALS));
    }

    @Unique
    private void createBetterRoller211$scheduleSchematicBreaking(MovementContext context, BlockPos referencePos,
                                                                 List<BlockPos> positionsToBreak) {
        BlockPos argMax = null;
        double max = -1;
        for (BlockPos toBreak : positionsToBreak) {
            float hardness = context.world.getBlockState(toBreak)
                    .getDestroySpeed(context.world, toBreak);
            if (hardness < max)
                continue;
            max = hardness;
            argMax = toBreak;
        }

        if (argMax == null)
            return;

        context.data.put("ReferencePos", NbtUtils.writeBlockPos(referencePos));
        context.data.put("BreakingPos", NbtUtils.writeBlockPos(argMax));
        context.stall = true;
    }

    @Unique
    private void createBetterRoller211$loadCurve(MovementContext context, BlockPos referencePos) {
        RollerTrainTracker tracker = new RollerTrainTracker(context);
        RollerTrainTracker.TrainRouteInfo routeInfo = tracker.getTrainRouteInfo();

        if (routeInfo == null) {
            this.createBetterRoller211$curveInfo = 0;
            this.createBetterRoller211$curve = new CurveRoute();
            return;
        }

        List<RollerTrainTracker.TrackSegment> forwardSegments = tracker.getForwardSegments(200.0);

        long curveInfo = 1;
        for (RollerTrainTracker.TrackSegment segment : forwardSegments) {
            if (!segment.isCurve) {
                Vec3 p0 = segment.getEndPoints().getFirst();
                Vec3 p1 = segment.getEndPoints().getSecond();
                curveInfo = createBetterRoller211$mixCurveInfo(curveInfo, 1, p0, p1);
            } else {
                BezierConnection bc = segment.getOrientedBezierConnection();
                Vec3 p0 = bc.starts.getFirst();
                Vec3 p3 = bc.starts.getSecond();
                Vec3 axis1 = bc.axes.getFirst().normalize();
                Vec3 axis2 = bc.axes.getSecond().normalize();
                double handleLength = bc.getHandleLength();
                Vec3 p1 = axis1.scale(handleLength).add(p0);
                Vec3 p2 = axis2.scale(handleLength).add(p3);

                curveInfo = createBetterRoller211$mixCurveInfo(curveInfo, 2, p0, p1, p2, p3);
            }
        }

        if (curveInfo != this.createBetterRoller211$curveInfo) {
            CurveRoute previousCurve = this.createBetterRoller211$curve;
            CurveRoute newCurve = new CurveRoute();
            this.createBetterRoller211$curveInfo = curveInfo;
            for (int i = 0; i < forwardSegments.size(); i++) {
                RollerTrainTracker.TrackSegment segment = forwardSegments.get(i);
                if (!segment.isCurve) {
                    Vec3 p0 = segment.getEndPoints().getFirst();
                    Vec3 p1 = segment.getEndPoints().getSecond();
                    for (int j = i; j < forwardSegments.size(); j++) {
                        if (j == forwardSegments.size() - 1 || forwardSegments.get(j + 1).isCurve) {
                            p1 = forwardSegments.get(j).getEndPoints().getSecond();
                            i = j;
                            break;
                        }
                    }
                    newCurve.addSegment(new CurveRoute.LineSegment(p0, p1));
                } else {
                    BezierConnection bc = segment.getOrientedBezierConnection();
                    Vec3 p0 = bc.starts.getFirst();
                    Vec3 p3 = bc.starts.getSecond();
                    Vec3 axis1 = bc.axes.getFirst().normalize();
                    Vec3 axis2 = bc.axes.getSecond().normalize();
                    double handleLength = bc.getHandleLength();
                    Vec3 p1 = axis1.scale(handleLength).add(p0);
                    Vec3 p2 = axis2.scale(handleLength).add(p3);

                    newCurve.addSegment(new CurveRoute.BezierSegment(p0, p1, p2, p3));
                }
            }
            newCurve.alignPatternOffset(previousCurve, Vec3.atCenterOf(referencePos));
            this.createBetterRoller211$curve = newCurve;
        }
    }

    @Unique
    private long createBetterRoller211$mixCurveInfo(long current, int segmentType, Vec3... points) {
        long mixed = current * 31 + segmentType;
        for (Vec3 point : points)
            mixed = mixed * 31 + point.hashCode();
        return mixed;
    }

    @Unique
    private boolean createBetterRoller211$loadSchematic(Level level, ItemStack item) {
        if (!item.has(ModDataComponents.ROLLER_BLUEPRINT_OWNER.get())
                || !item.has(ModDataComponents.ROLLER_BLUEPRINT_FILE.get()))
            return false;

        String schematic = item.get(ModDataComponents.ROLLER_BLUEPRINT_FILE.get());
        String owner = item.get(ModDataComponents.ROLLER_BLUEPRINT_OWNER.get());

        if (schematic == null || owner == null || !schematic.endsWith(".nbt"))
            return false;

        Path path = createBetterRoller211$resolveSchematicPath(level, owner, schematic);
        if (path == null) {
            this.createBetterRoller211$template = null;
            this.createBetterRoller211$schematicName = "";
            return false;
        }

        Optional<RollerBlueprintNbt.BlueprintMetadata> metadata = createBetterRoller211$readMetadata(path);
        if (metadata.isEmpty()) {
            this.createBetterRoller211$template = null;
            this.createBetterRoller211$schematicName = "";
            return false;
        }

        RollerBlueprintNbt.BlueprintMetadata meta = metadata.get();
        long modifiedTime = createBetterRoller211$getLastModifiedTime(path);
        String schematicName = path + ":" + owner + ":" + schematic + ":" + meta.roadSurfacePosition()
                + ":" + meta.extensionAxis() + ":" + meta.centerOffset()
                + ":" + meta.forwardDirection() + ":" + modifiedTime;
        if (!schematicName.equals(this.createBetterRoller211$schematicName)) {
            this.createBetterRoller211$template = new SchematicTemplate(
                    path, meta.roadSurfacePosition(), false, meta.extensionAxis(), meta.centerOffset(),
                    meta.forwardDirection());
            this.createBetterRoller211$schematicName = schematicName;
        }
        return true;
    }

    @Unique
    private Path createBetterRoller211$resolveSchematicPath(Level level, String owner, String schematic) {
        Path dir;
        Path file;

        if (!level.isClientSide()) {
            dir = Paths.get("schematics", "uploaded").toAbsolutePath();
            file = Paths.get(owner, schematic);
        } else {
            dir = Paths.get("schematics").toAbsolutePath();
            file = Paths.get(schematic);
        }

        Path path = dir.resolve(file).normalize();
        if (!path.startsWith(dir) || !Files.exists(path))
            return null;

        return path;
    }

    @Unique
    private Optional<RollerBlueprintNbt.BlueprintMetadata> createBetterRoller211$readMetadata(Path path) {
        try {
            return RollerBlueprintNbt.readMetadata(path);
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    @Unique
    private long createBetterRoller211$getLastModifiedTime(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (Exception e) {
            return 0;
        }
    }

    @Unique
    private static boolean createBetterRoller211$extractItemForBlock(BlockState blockState, IItemHandler storage) {
        ItemRequirement requirement = ItemRequirement.of(blockState, null);
        if (requirement.isEmpty() || requirement.isInvalid())
            return false;

        for (ItemRequirement.StackRequirement required : requirement.getRequiredItems()) {
            ItemStack extracted = ItemHelper.extract(
                    storage,
                    required::matches,
                    ItemHelper.ExtractionCountMode.EXACTLY,
                    required.stack.getCount(),
                    false
            );
            if (extracted.isEmpty())
                return false;
        }

        return true;
    }

    @Unique
    private boolean createBetterRoller211$myTryFill(MovementContext context, BlockPos targetPos, BlockState toPlace) {
        Level level = context.world;
        if (!level.isLoaded(targetPos))
            return false;
        BlockState existing = level.getBlockState(targetPos);
        if (existing.equals(toPlace))
            return false;
        boolean sameBlockStateUpdate = createBetterRoller211$isSameBlockStateUpdate(existing, toPlace);
        if (!sameBlockStateUpdate && !createBetterRoller211$canReplaceLikeRoller(level, targetPos, existing))
            return false;

        IItemHandler storage = context.contraption.getStorage().getAllItems();
        boolean success = sameBlockStateUpdate || createBetterRoller211$extractItemForBlock(toPlace, storage);
        if (!success)
            return false;

        level.setBlockAndUpdate(targetPos, toPlace);
        BlockState updatedState = Block.updateFromNeighbourShapes(level.getBlockState(targetPos), level, targetPos);
        level.setBlock(targetPos, updatedState, 3);
        return true;
    }

    @Unique
    private boolean createBetterRoller211$isSameBlockStateUpdate(BlockState existing, BlockState toPlace) {
        return existing.is(toPlace.getBlock()) && !existing.equals(toPlace);
    }
}
