package com.helloluckyhuang.betterroller.mixin;

import com.helloluckyhuang.betterroller.util.CurveRoute;
import com.helloluckyhuang.betterroller.util.RollerTrainTracker;
import com.helloluckyhuang.betterroller.util.SchematicTemplate;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllTags;
import com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.trains.track.BezierConnection;
import com.simibubi.create.foundation.item.ItemHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Mixin(RollerMovementBehaviour.class)
public class RollerMovementBehaviourMixin {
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
        Level world = context.world;
        BlockState stateVisited = world.getBlockState(pos);
        if (!stateVisited.isRedstoneConductor(world, pos))
            ((BlockBreakingMovementBehaviour) (Object) this).damageEntities(context, pos, world);
        if (world.isClientSide)
            ci.cancel();

        // 蓝图铺路
        var item = ItemStack.parseOptional(context.world.registryAccess(), context.blockEntityData.getCompound("Filter"));
        if (item.is(AllItems.SCHEMATIC)) {
            // 配置蓝图和路线
            createBetterRoller211$loadSchematic(ci, item);
            createBetterRoller211$loadCurve(context);

            createBetterRoller211$paveSchematic(context, pos, createBetterRoller211$curve, createBetterRoller211$template, world);

            ci.cancel();
        }
    }

    @Unique
    private void createBetterRoller211$paveSchematic(MovementContext context, BlockPos pos, CurveRoute route, SchematicTemplate structureTemplate, Level world) {
        if (structureTemplate == null)
            return;

        if (structureTemplate.getHeightOffset() == -1)
            return;

        for (int x = -1; x < 2; x++) {
            for (int z = -1; z < 2; z++) {
                // 获取一个线上点
                var testPoint0 = new Vec3(pos.getX()+x+0.55, 80, pos.getZ()+z+0.55);
                CurveRoute.Frame frame = route.getFrame(testPoint0);

                if (frame == null)
                    return;

                var nearest0 = frame.nearestPoint;

                var normal0 = frame.normal0;
                var binormal0 = frame.binormal0;

                double localX = 0;
                var seg = route.getSegment(frame.segmentIndex);
                if (seg instanceof CurveRoute.BezierSegment curve) {
                    double length = curve.getLength();
                    localX = frame.localU * length;
                    int n = (int) (length / structureTemplate.getWidth());
                    int l = n * structureTemplate.getWidth();
                    double s = (length - l) / 2;
                    if (localX < s)
                        localX = 0;
                    else if (localX >= s && localX < l+s)
                        localX = localX - s;
                    else
                        localX = structureTemplate.getWidth()-1;
                } else if (seg instanceof CurveRoute.LineSegment line) {
                    Vec3 dir = line.end.subtract(line.start);
                    int a = Mth.equal(dir.x, 0) ? 0 : dir.x > 0 ? 1 : -1;
                    int b = Mth.equal(dir.z, 0) ? 0 : dir.z > 0 ? 1 : -1;
                    localX = Math.abs(a*nearest0.x+b*nearest0.z)/Math.sqrt(a*a+b*b);
                    if (frame.localU > 0.95)
                        localX = structureTemplate.getWidth()-1;
                    else if (frame.localU < 0.05)
                        localX = 0;
                }

//                if (x == 0 && z == 0) {
//                    System.out.println("nearest0: " + nearest0);
//                    System.out.println("test0: " + testPoint0);
//
//                    System.out.println("localX: " + localX);
//                }

                for (int oy = structureTemplate.getLowerBound(); oy <= structureTemplate.getUpperBound(); oy++) {
                    int y = oy + (int) nearest0.y;
                    var testPoint = new Vec3(pos.getX()+x+0.55, y, pos.getZ()+z+0.55);
                    var blockPos = BlockPos.containing(testPoint);

                    var vec = testPoint.subtract(nearest0);

                    double localY = vec.dot(normal0) - 0.15;
                    double localZ = vec.dot(binormal0);

                    // 根据标架下坐标,从模板结构找到对应方块,并且放置
                    BlockState blockState = structureTemplate.getBlockState(localX, localY, localZ);
                    Block organize = world.getBlockState(blockPos).getBlock();
                    if (blockState != null && !blockState.is(organize)) {
//                        world.setBlock(blockPos, blockState, 3);
                        createBetterRoller211$myTryFill(context, blockPos, blockState);
                    }
                }
                // 向下填充地基直到遇到支撑方块(隧道不考虑向下填充地基)
                for (int oy = structureTemplate.getLowerBound() - 1; oy > structureTemplate.getLowerBound() - 100; oy--) {
                    int y = oy + (int) nearest0.y;

                    var testPoint = new Vec3(pos.getX()+x+0.55, y, pos.getZ()+z+0.55);
                    var blockPos = BlockPos.containing(testPoint);

                    if (world.getBlockState(blockPos).isFaceSturdy(world, blockPos, Direction.UP)) {
                        break;
                    }

                    var vec = testPoint.subtract(nearest0);

                    double localY = vec.dot(normal0) - 0.15;
                    double localZ = vec.dot(binormal0);

                    BlockState blockState = structureTemplate.getBlockState(localX, localY, localZ);
                    if (blockState != null) {
//                        world.setBlock(blockPos, blockState, 3);
                        createBetterRoller211$myTryFill(context, blockPos, blockState);
                    }
                }
            }
        }
    }

    @Unique
    private void createBetterRoller211$loadCurve(MovementContext context) {
        RollerTrainTracker tracker = new RollerTrainTracker(context);
        RollerTrainTracker.TrainRouteInfo routeInfo = tracker.getTrainRouteInfo();

        if (routeInfo != null) {
            // 获取前方n格内的所有轨道段
            List<RollerTrainTracker.TrackSegment> forwardSegments =
                    tracker.getForwardSegments(200.0);

            long curveInfo = 0;
            for (RollerTrainTracker.TrackSegment segment : forwardSegments) {
                if (!segment.isCurve) {
                    segment.getEndPoints();
                    Vec3 p0 = segment.getEndPoints().getFirst();
                    Vec3 p1 = segment.getEndPoints().getSecond();
                    curveInfo += p0.hashCode() + p1.hashCode();
                } else {
                    BezierConnection bc = segment.bezierConnection;
                    // 获取曲线信息
                    Vec3 p0 = bc.starts.getFirst();
                    Vec3 p3 = bc.starts.getSecond();
                    Vec3 axis1 = bc.axes.getFirst()
                            .normalize();
                    Vec3 axis2 = bc.axes.getSecond()
                            .normalize();

                    double handleLength = bc.getHandleLength();

                    Vec3 p1 = axis1.scale(handleLength)
                            .add(p0);
                    Vec3 p2 = axis2.scale(handleLength)
                            .add(p3);

                    curveInfo += p0.hashCode() + p1.hashCode() + p2.hashCode() + p3.hashCode();
                }
            }

            if (curveInfo != this.createBetterRoller211$curveInfo) {
                this.createBetterRoller211$curveInfo = curveInfo;
                this.createBetterRoller211$curve = new CurveRoute();
                for (int i = 0; i < forwardSegments.size(); i++) {
                    RollerTrainTracker.TrackSegment segment = forwardSegments.get(i);
                    if (!segment.isCurve) {
                        segment.getEndPoints();
                        Vec3 p0 = segment.getEndPoints().getFirst();
                        Vec3 p1 = segment.getEndPoints().getSecond();
                        for (int j = i; j < forwardSegments.size(); j++) {
                            if (j == forwardSegments.size()-1 || forwardSegments.get(j+1).isCurve) {
                                p1 = forwardSegments.get(j).getEndPoints().getSecond();
                                i = j;
                                break;
                            }
                        }
                        createBetterRoller211$curve.addSegment(new CurveRoute.LineSegment(p0, p1));
                    } else {
                        BezierConnection bc = segment.bezierConnection;
                        // 获取曲线信息
                        Vec3 p0 = bc.starts.getFirst();
                        Vec3 p3 = bc.starts.getSecond();
                        Vec3 axis1 = bc.axes.getFirst()
                                .normalize();
                        Vec3 axis2 = bc.axes.getSecond()
                                .normalize();

                        double handleLength = bc.getHandleLength();

                        Vec3 p1 = axis1.scale(handleLength)
                                .add(p0);
                        Vec3 p2 = axis2.scale(handleLength)
                                .add(p3);

                        createBetterRoller211$curve.addSegment(new CurveRoute.BezierSegment(p0, p1, p2, p3));
                    }
                }
            }
        }
    }

    @Unique
    private void createBetterRoller211$loadSchematic(CallbackInfo ci, ItemStack item) {
        if (!item.has(AllDataComponents.SCHEMATIC_ANCHOR) || !item.has(AllDataComponents.SCHEMATIC_DEPLOYED))
            ci.cancel();

        String schematic = item.get(AllDataComponents.SCHEMATIC_FILE);
        String owner = item.get(AllDataComponents.SCHEMATIC_OWNER);

        if (schematic == null || owner == null)
            ci.cancel();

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
                ci.cancel();
            }

            this.createBetterRoller211$template = new SchematicTemplate(path, 0);
            this.createBetterRoller211$schematicName = schematicName;
        }
    }

    @Unique
    private static boolean createBetterRoller211$extractItemForBlock(BlockState blockState, IItemHandler storage) {
        // 获取BlockState对应的物品需求
        ItemRequirement requirement = ItemRequirement.of(blockState, null);
        if (requirement.isEmpty() || requirement.isInvalid()) {
            return false;
        }

        // 提取所需物品
        for (ItemRequirement.StackRequirement required : requirement.getRequiredItems()) {
            ItemStack extracted = ItemHelper.extract(
                    storage,
                    required::matches,
                    ItemHelper.ExtractionCountMode.EXACTLY,
                    required.stack.getCount(),
                    false
            );
            if (extracted.isEmpty()) {
                return false; // 物品不足
            }
        }

        return true;
    }

    @Unique
    private boolean createBetterRoller211$myTryFill(MovementContext context, BlockPos targetPos, BlockState toPlace) {
        Level level = context.world;
        if (!level.isLoaded(targetPos))
            return false;
        BlockState existing = level.getBlockState(targetPos);
        if (existing.is(toPlace.getBlock()))
            return false;

        // 检查方块破坏速度（-1表示不可破坏）
        if (existing.getDestroySpeed(level, targetPos) == -1) {
            return false;
        }
        // 检查是否在不可破坏标签中
        if (AllTags.AllBlockTags.NON_BREAKABLE.matches(existing)) {
            return false;
        }

        if (existing.is(BlockTags.PORTALS)) {
            return false;
        }

        var storage = context.contraption.getStorage().getAllItems();
        boolean success = createBetterRoller211$extractItemForBlock(toPlace, storage);

        if (!success)
            return false;

        if (!existing.isAir()) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, targetPos, Block.getId(existing));
        }

        level.setBlockAndUpdate(targetPos, toPlace);
        BlockState updatedState = Block.updateFromNeighbourShapes(level.getBlockState(targetPos), level, targetPos);
        level.setBlock(targetPos, updatedState, 3);
        return true;
    }
}
