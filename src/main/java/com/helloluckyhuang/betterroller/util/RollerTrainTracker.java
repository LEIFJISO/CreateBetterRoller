package com.helloluckyhuang.betterroller.util;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.trains.entity.*;
import com.simibubi.create.content.trains.graph.DiscoveredPath;
import com.simibubi.create.content.trains.graph.TrackEdge;
import com.simibubi.create.content.trains.graph.TrackGraph;
import com.simibubi.create.content.trains.graph.TrackNode;
import com.simibubi.create.content.trains.track.BezierConnection;
import net.createmod.catnip.data.Couple;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class RollerTrainTracker {
    private final MovementContext context;

    public RollerTrainTracker(MovementContext context) {
        this.context = context;
    }

    /**
     * 获取压路机所在的列车实例和当前行驶路线的所有轨道信息
     */
    @Nullable
    public TrainRouteInfo getTrainRouteInfo() {
        // 1. 获取列车实例 [1](#8-0)
        Train train = getTrainFromContext();
        if (train == null || train.graph == null) {
            return null;
        }

        // 2. 获取当前轨道位置和行驶路线
        List<TrackSegment> routeSegments = getCurrentRouteSegments(train);

        return new TrainRouteInfo(train, routeSegments);
    }

    /**
     * 从MovementContext获取列车实例
     */
    @Nullable
    private Train getTrainFromContext() {
        if (context.contraption == null) {
            return null;
        }

        // 检查是否在列车上 [2](#8-1)
        if (!(context.contraption.entity instanceof CarriageContraptionEntity cce)) {
            return null;
        }

        // 获取Carriage和Train [3](#8-2)
        Carriage carriage = cce.getCarriage();
        if (carriage == null) {
            return null;
        }

        return carriage.train;
    }

    /**
     * 获取列车当前行驶路线的所有轨道段（直线和曲线）
     */
    private List<TrackSegment> getCurrentRouteSegments(Train train) {
        List<TrackSegment> segments = new ArrayList<>();

        // 获取主车厢的主转向架位置 [4](#8-3)
        Carriage mainCarriage = train.carriages.get(0);
        CarriageBogey mainBogey = mainCarriage.bogeys.getFirst();
        TravellingPoint currentPoint = mainBogey.trailing();

        // 如果列车有导航路径，获取路径上的所有轨道段
        if (train.navigation.destination != null) {
            segments.addAll(getNavigationPathSegments(train, currentPoint));
        } else {
            // 否则获取当前轨道边缘
            TrackSegment currentSegment = getCurrentEdgeSegment(train, currentPoint);
            if (currentSegment != null) {
                segments.add(currentSegment);
            }
        }

        return segments;
    }

    /**
     * 从导航路径获取所有轨道段
     */
    private List<TrackSegment> getNavigationPathSegments(Train train, TravellingPoint startPoint) {
        List<TrackSegment> segments = new ArrayList<>();

        // 获取导航路径 [5](#8-4)
        DiscoveredPath path = train.navigation.findPathTo(train.navigation.destination, Double.MAX_VALUE);
        if (path == null || path.path == null) {
            return segments;
        }

        // 遍历路径上的每个轨道边缘
        for (Couple<TrackNode> nodePair : path.path) {
            TrackEdge edge = train.graph.getConnection(nodePair);
            if (edge != null) {
                TrackSegment segment = createTrackSegment(edge, train.graph, true);
                if (segment != null) {
                    segments.add(segment);
                }
            }
        }

        return segments;
    }

    /**
     * 获取当前轨道边缘的轨道段
     */
    @Nullable
    private TrackSegment getCurrentEdgeSegment(Train train, TravellingPoint point) {
        if (point.edge == null) {
            return null;
        }

        return createTrackSegment(point.edge, train.graph, true);
    }

    /**
     * 从TrackEdge创建TrackSegment
     */
    @Nullable
    private TrackSegment createTrackSegment(TrackEdge edge, TrackGraph graph, boolean forward) {
        if (edge.isTurn()) {
            // 曲线轨道
            BezierConnection bezier = edge.getTurn();
            if (bezier != null) {
                return new TrackSegment(edge, bezier, true, forward);
            }
        } else {
            // 直线轨道
            return new TrackSegment(edge, null, false, forward);
        }
        return null;
    }

    /**
     * 获取前方指定距离内的轨道段（用于压路机铺路）
     */
    public List<TrackSegment> getForwardSegments(double distance) {
        List<TrackSegment> segments = new ArrayList<>();

        Train train = getTrainFromContext();
        if (train == null || train.graph == null) {
            return segments;
        }

        // 创建RollerTravellingPoint来探测前方轨道 [6](#8-5)
        RollerTravellingPoint scout = new RollerTravellingPoint();

        // 初始化探测点位置 [7](#8-6)
        Carriage carriage = ((CarriageContraptionEntity) context.contraption.entity).getCarriage();
        CarriageBogey mainBogey = carriage.bogeys.getFirst();
        TravellingPoint point = mainBogey.trailing();

        scout.node1 = point.node1;
        scout.node2 = point.node2;
        scout.edge = point.edge;
        scout.position = point.position;

        // 设置回调收集轨道段
        scout.traversalCallback = (edge, coords, forward) -> {
            if (edge != null) {
                TrackSegment segment = createTrackSegment(edge, train.graph, forward);
                if (segment != null) {
                    segments.add(segment);
                }
            }
        };

        // 沿轨道移动探测 [8](#8-7)
        TravellingPoint.ITrackSelector steering = scout.steer(TravellingPoint.SteerDirection.NONE, new Vec3(0, 1, 0));
        scout.travel(train.graph, distance, steering);

        return segments;
    }

    /**
     * 列车路线信息数据结构
     */
    public static class TrainRouteInfo {
        public final Train train;
        public final List<TrackSegment> routeSegments;

        public TrainRouteInfo(Train train, List<TrackSegment> routeSegments) {
            this.train = train;
            this.routeSegments = routeSegments;
        }

        /**
         * 获取当前的轨道段
         */
        @Nullable
        public TrackSegment getCurrentSegment() {
            if (routeSegments.isEmpty()) {
                return null;
            }
            return routeSegments.get(0);
        }

        /**
         * 获取所有曲线段
         */
        public List<TrackSegment> getCurveSegments() {
            return routeSegments.stream()
                    .filter(segment -> segment.isCurve)
                    .collect(Collectors.toList());
        }

        /**
         * 获取所有直线段
         */
        public List<TrackSegment> getStraightSegments() {
            return routeSegments.stream()
                    .filter(segment -> !segment.isCurve)
                    .collect(Collectors.toList());
        }
    }

    /**
     * 轨道段数据结构
     */
    public static class TrackSegment {
        public final TrackEdge edge;
        public final BezierConnection bezierConnection;
        public final boolean isCurve;
        public final boolean forward;

        public TrackSegment(TrackEdge edge, @Nullable BezierConnection bezierConnection, boolean isCurve, boolean forward) {
            this.edge = edge;
            this.bezierConnection = bezierConnection;
            this.isCurve = isCurve;
            this.forward = forward;
        }

        /**
         * 获取轨道长度
         */
        public double getLength() {
            if (isCurve && bezierConnection != null) {
                return bezierConnection.getLength();
            }
            return edge.getLength();
        }

        /**
         * 获取起始和结束位置
         */
        public Couple<Vec3> getEndPoints() {
            if (isCurve && bezierConnection != null) {
                return forward ? bezierConnection.starts : bezierConnection.starts.swap();
            }
            // 直线轨道的端点
            Vec3 start = edge.node1.getLocation().getLocation();
            Vec3 end = edge.node2.getLocation().getLocation();
            return forward ? Couple.create(start, end) : Couple.create(end, start);
        }

        public BezierConnection getOrientedBezierConnection() {
            if (bezierConnection == null)
                return null;
            return forward ? bezierConnection : bezierConnection.secondary();
        }
    }

    /**
     * 压路机专用的TravellingPoint，继承自TravellingPoint
     */
    private static class RollerTravellingPoint extends TravellingPoint {
        public TraversalCallback traversalCallback;

        @Override
        protected Double edgeTraversedFrom(TrackGraph graph, boolean forward,
                                           IEdgePointListener edgePointListener,
                                           ITurnListener turnListener,
                                           double prevPos, double totalDistance) {
            double from = forward ? prevPos : position;
            double to = forward ? position : prevPos;
            if (traversalCallback != null) {
                traversalCallback.accept(edge, Couple.create(from, to), forward);
            }
            return super.edgeTraversedFrom(graph, forward, edgePointListener,
                    turnListener, prevPos, totalDistance);
        }
    }

    @FunctionalInterface
    private interface TraversalCallback {
        void accept(TrackEdge edge, Couple<Double> coords, boolean forward);
    }
}
