package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.util.CurveRoute;
import com.helloluckyhuang.betterroller.util.RollerTrainTracker;
import com.helloluckyhuang.betterroller.util.SchematicTemplate;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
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
        if (!item.is(AllItems.SCHEMATIC))
            return;

        Level world = context.world;
        BlockState stateVisited = world.getBlockState(pos);
        if (!stateVisited.isRedstoneConductor(world, pos))
            ((BlockBreakingMovementBehaviour) (Object) this).damageEntities(context, pos, world);
        if (world.isClientSide) {
            ci.cancel();
            return;
        }

        if (!createBetterRoller211$loadSchematic(item)) {
            ci.cancel();
            return;
        }

        createBetterRoller211$loadCurve(context);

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
        if (!item.is(AllItems.SCHEMATIC))
            return;
        if (!context.data.contains("ReferencePos"))
            return;

        if (brokenState.getBlock() instanceof FallingBlock) {
            context.data.putInt("WaitingTicks", 10);
            context.data.put("LastPos", NbtUtils.writeBlockPos(pos));
            context.stall = true;
        }

        BlockPos referencePos = NBTHelper.readBlockPos(context.data, "ReferencePos");
        if (createBetterRoller211$loadSchematic(item)) {
            createBetterRoller211$loadCurve(context);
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
        createBetterRoller211$forEachSchematicTarget(pos, route, structureTemplate, world, (blockPos, blockState) -> {
            if (createBetterRoller211$myTryFill(context, blockPos, blockState) == createBetterRoller211$PaveResult.SUCCESS)
                placedAnyBlock[0] = true;
        });
        return placedAnyBlock[0];
    }

    @Unique
    private void createBetterRoller211$forEachSchematicTarget(BlockPos pos, CurveRoute route,
                                                              SchematicTemplate structureTemplate, Level world,
                                                              BiConsumer<BlockPos, BlockState> consumer) {
        if (structureTemplate == null)
            return;
        if (structureTemplate.getHeightOffset() == -1)
            return;

        for (int x = -1; x < 2; x++) {
            for (int z = -1; z < 2; z++) {
                Vec3 testPoint0 = new Vec3(pos.getX() + x + 0.55, 80, pos.getZ() + z + 0.55);
                CurveRoute.Frame frame = route.getFrame(testPoint0);

                if (frame == null)
                    return;

                Vec3 nearest0 = frame.nearestPoint;
                Vec3 normal0 = frame.normal0;
                Vec3 binormal0 = frame.binormal0;

                double localX = 0;
                CurveRoute.CurveSegment seg = route.getSegment(frame.segmentIndex);
                if (seg instanceof CurveRoute.BezierSegment curve) {
                    double length = curve.getLength();
                    localX = frame.localU * length;
                    int n = (int) (length / structureTemplate.getWidth());
                    int l = n * structureTemplate.getWidth();
                    double s = (length - l) / 2;
                    if (localX < s)
                        localX = 0;
                    else if (localX >= s && localX < l + s)
                        localX = localX - s;
                    else
                        localX = structureTemplate.getWidth() - 1;
                } else if (seg instanceof CurveRoute.LineSegment line) {
                    Vec3 dir = line.end.subtract(line.start);
                    int a = Mth.equal(dir.x, 0) ? 0 : dir.x > 0 ? 1 : -1;
                    int b = Mth.equal(dir.z, 0) ? 0 : dir.z > 0 ? 1 : -1;
                    localX = Math.abs(a * nearest0.x + b * nearest0.z) / Math.sqrt(a * a + b * b);
                    if (frame.localU > 0.95)
                        localX = structureTemplate.getWidth() - 1;
                    else if (frame.localU < 0.05)
                        localX = 0;
                }

                for (int oy = structureTemplate.getLowerBound(); oy <= structureTemplate.getUpperBound(); oy++) {
                    int y = oy + (int) nearest0.y;
                    Vec3 testPoint = new Vec3(pos.getX() + x + 0.55, y, pos.getZ() + z + 0.55);
                    BlockPos blockPos = BlockPos.containing(testPoint);

                    Vec3 vec = testPoint.subtract(nearest0);
                    double localY = vec.dot(normal0) - 0.15;
                    double localZ = vec.dot(binormal0);

                    BlockState blockState = structureTemplate.getBlockState(localX, localY, localZ);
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

                    BlockState blockState = structureTemplate.getBlockState(localX, localY, localZ);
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
        return !blockState.is(world.getBlockState(blockPos).getBlock());
    }

    @Unique
    private List<BlockPos> createBetterRoller211$getSchematicPositionsToBreak(MovementContext context, BlockPos pos,
                                                                               CurveRoute route,
                                                                               SchematicTemplate structureTemplate,
                                                                               Level world) {
        List<BlockPos> positions = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        createBetterRoller211$forEachSchematicTarget(pos, route, structureTemplate, world, (blockPos, blockState) -> {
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
        if (existing.is(toPlace.getBlock()))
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
    private void createBetterRoller211$loadCurve(MovementContext context) {
        RollerTrainTracker tracker = new RollerTrainTracker(context);
        RollerTrainTracker.TrainRouteInfo routeInfo = tracker.getTrainRouteInfo();

        if (routeInfo != null) {
            List<RollerTrainTracker.TrackSegment> forwardSegments = tracker.getForwardSegments(200.0);

            long curveInfo = 0;
            for (RollerTrainTracker.TrackSegment segment : forwardSegments) {
                if (!segment.isCurve) {
                    Vec3 p0 = segment.getEndPoints().getFirst();
                    Vec3 p1 = segment.getEndPoints().getSecond();
                    curveInfo += p0.hashCode() + p1.hashCode();
                } else {
                    BezierConnection bc = segment.bezierConnection;
                    Vec3 p0 = bc.starts.getFirst();
                    Vec3 p3 = bc.starts.getSecond();
                    Vec3 axis1 = bc.axes.getFirst().normalize();
                    Vec3 axis2 = bc.axes.getSecond().normalize();
                    double handleLength = bc.getHandleLength();
                    Vec3 p1 = axis1.scale(handleLength).add(p0);
                    Vec3 p2 = axis2.scale(handleLength).add(p3);

                    curveInfo += p0.hashCode() + p1.hashCode() + p2.hashCode() + p3.hashCode();
                }
            }

            if (curveInfo != this.createBetterRoller211$curveInfo) {
                this.createBetterRoller211$curveInfo = curveInfo;
                this.createBetterRoller211$curve = new CurveRoute();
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
                        createBetterRoller211$curve.addSegment(new CurveRoute.LineSegment(p0, p1));
                    } else {
                        BezierConnection bc = segment.bezierConnection;
                        Vec3 p0 = bc.starts.getFirst();
                        Vec3 p3 = bc.starts.getSecond();
                        Vec3 axis1 = bc.axes.getFirst().normalize();
                        Vec3 axis2 = bc.axes.getSecond().normalize();
                        double handleLength = bc.getHandleLength();
                        Vec3 p1 = axis1.scale(handleLength).add(p0);
                        Vec3 p2 = axis2.scale(handleLength).add(p3);

                        createBetterRoller211$curve.addSegment(new CurveRoute.BezierSegment(p0, p1, p2, p3));
                    }
                }
            }
        }
    }

    @Unique
    private boolean createBetterRoller211$loadSchematic(ItemStack item) {
        if (!item.has(AllDataComponents.SCHEMATIC_ANCHOR) || !item.has(AllDataComponents.SCHEMATIC_DEPLOYED))
            return false;

        String schematic = item.get(AllDataComponents.SCHEMATIC_FILE);
        String owner = item.get(AllDataComponents.SCHEMATIC_OWNER);

        if (schematic == null || owner == null)
            return false;

        String schematicName = owner + ":" + schematic;
        if (!schematicName.equals(this.createBetterRoller211$schematicName)) {
            Path dir = Paths.get("schematics", "uploaded").toAbsolutePath();
            Path file = Paths.get(owner, schematic);
            Path path = dir.resolve(file).normalize();

            if (!Files.exists(path)) {
                dir = Paths.get("schematics").toAbsolutePath();
                file = Paths.get(schematic);
                path = dir.resolve(file).normalize();
            }

            if (!Files.exists(path)) {
                this.createBetterRoller211$template = null;
                this.createBetterRoller211$schematicName = "";
                return false;
            }

            this.createBetterRoller211$template = new SchematicTemplate(path, 0);
            this.createBetterRoller211$schematicName = schematicName;
        }
        return true;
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
    private createBetterRoller211$PaveResult createBetterRoller211$myTryFill(MovementContext context, BlockPos targetPos, BlockState toPlace) {
        Level level = context.world;
        if (!level.isLoaded(targetPos))
            return createBetterRoller211$PaveResult.FAIL;
        BlockState existing = level.getBlockState(targetPos);
        if (existing.is(toPlace.getBlock()))
            return createBetterRoller211$PaveResult.PASS;
        if (!createBetterRoller211$canReplaceLikeRoller(level, targetPos, existing))
            return createBetterRoller211$PaveResult.FAIL;

        IItemHandler storage = context.contraption.getStorage().getAllItems();
        boolean success = createBetterRoller211$extractItemForBlock(toPlace, storage);
        if (!success)
            return createBetterRoller211$PaveResult.FAIL;

        level.setBlockAndUpdate(targetPos, toPlace);
        BlockState updatedState = Block.updateFromNeighbourShapes(level.getBlockState(targetPos), level, targetPos);
        level.setBlock(targetPos, updatedState, 3);
        return createBetterRoller211$PaveResult.SUCCESS;
    }
}

enum createBetterRoller211$PaveResult {
    FAIL, PASS, SUCCESS
}