package com.helloluckyhuang.betterroller.util;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

public class CurveRoute {
    // 内部接口：曲线片段
    public interface CurveSegment {
        double getLength();
        default double getDistanceAt(double u) {
            return Math.max(0, Math.min(1, u)) * getLength();
        }
        Vec3 getPointAt(double u); // u 范围 [0, 1]
        Vec3 getTangentAt(double u);
    }

    // 内部类：采样点信息
    public static class SamplePoint {
        Vec3 position;
        Vec3 tangent;
        double u;          // 在当前片段内的参数
        int segmentIndex;  // 片段索引
        double globalT;    // 在整条曲线上的参数 [0, 1]
        double routeDistance;

        public SamplePoint(Vec3 pos, Vec3 tan, double u, int segmentIndex, double globalT, double routeDistance) {
            this.position = new Vec3(pos.x, 0, pos.z); // 强制 y 为 0
            this.tangent = tan;
            this.u = u;
            this.segmentIndex = segmentIndex;
            this.globalT = globalT;
            this.routeDistance = routeDistance;
        }
    }

    // --- 成员变量 ---
    private final List<CurveSegment> segments = new ArrayList<>();
    private final List<SamplePoint> samplePoints = new ArrayList<>();
    private double totalLength = 0;
    private double patternOffset = 0;
    private final int SAMPLES_PER_SEGMENT = 20;
    private KDNode kdTreeRoot;

    // --- 核心方法 ---

    public void addSegment(CurveSegment segment) {
        segments.add(segment);
        buildSamplePoints();
    }

    public CurveSegment getSegment(int index) {
        return segments.get(index);
    }

    public double getTotalLength() {
        return totalLength;
    }

    public void buildSamplePoints() {
        samplePoints.clear();
        totalLength = 0;

        // 计算总长度
        for (CurveSegment seg : segments) {
            totalLength += seg.getLength();
        }

        double accumulatedLength = 0;
        for (int i = 0; i < segments.size(); i++) {
            CurveSegment seg = segments.get(i);
            double segLen = seg.getLength();

            for (int j = 0; j <= SAMPLES_PER_SEGMENT; j++) {
                double u = (double) j / SAMPLES_PER_SEGMENT;
                Vec3 pos = seg.getPointAt(u);
                Vec3 tan = seg.getTangentAt(u);

                double currentGlobalDist = accumulatedLength + seg.getDistanceAt(u);
                double globalT = totalLength > 0 ? currentGlobalDist / totalLength : 0;

                samplePoints.add(new SamplePoint(pos, tan, u, i, globalT, currentGlobalDist));
            }
            accumulatedLength += segLen;
        }

        // 构建用于快速查找的 KD-Tree
        kdTreeRoot = buildKDTree(new ArrayList<>(samplePoints), 0);
    }

    public Frame getFrame(Vec3 queryPoint) {
        try {
            Vec3 p = new Vec3(queryPoint.x, 0, queryPoint.z);

            // 1. 寻找最近的样本点
            SamplePoint best = findNearestNeighbor(kdTreeRoot, p, 0, null);

            // 2. 在同一个片段上寻找第二近的点（用于插值）
            SamplePoint secondBest = findSecondNearestOnSameSegment(best, p);

            if (best != null && secondBest != null) {
                // 计算投影插值比例
                Vec3 line = secondBest.position.subtract(best.position);
                double lineLenSq = line.lengthSqr();
                double factor = 0;
                if (lineLenSq > 1e-6) {
                    factor = p.subtract(best.position).dot(line) / lineLenSq;
                }
                factor = Math.max(0, Math.min(1, factor));

                // 插值计算结果
                Vec3 nearestPos = best.position.add(line.scale(factor));
                Vec3 nearestTan = best.tangent.add(secondBest.tangent.subtract(best.tangent).scale(factor)).normalize();
                double finalU = best.u + (secondBest.u - best.u) * factor;
                double finalT = best.globalT + (secondBest.globalT - best.globalT) * factor;
                double routeDistance = best.routeDistance + (secondBest.routeDistance - best.routeDistance) * factor;

//            System.out.println("--- Nearest Point Found ---");
//            System.out.println("Segment Index: " + best.segmentIndex);
//            System.out.println("Position: (" + nearestPos.x + ", " + nearestPos.y + ", " + nearestPos.z + ")");
//            System.out.println("Tangent: (" + nearestTan.x + ", " + nearestTan.y + ", " + nearestTan.z + ")");
//            System.out.println("Local Param u: " + finalU);
//            System.out.println("Global Param t: " + finalT);
//            System.out.println("Point In Curve: " + segments.get(best.segmentIndex).getPointAt(finalU));
//            System.out.println();

                // 这里寻找的曲线上最近点不是真正三维中的最近点
                // 是忽略y坐标，仅考虑xz平面的最近点
                // 这样得到的结果更加合理
                Vec3 resultPos = segments.get(best.segmentIndex).getPointAt(finalU);

                return new Frame(resultPos, nearestTan, finalT, finalU, best.segmentIndex, routeDistance);
            }
        } catch (Exception e) {
            return null;
        }

        return null;
    }

    public void alignPatternOffset(CurveRoute previous, Vec3 referencePoint) {
        if (previous == null || previous.segments.isEmpty() || segments.isEmpty())
            return;

        Frame previousFrame = previous.getFrame(referencePoint);
        Frame currentFrame = getFrame(referencePoint);
        if (previousFrame == null || currentFrame == null)
            return;

        patternOffset = previous.getPatternDistance(previousFrame) - currentFrame.routeDistance;
    }

    public double getPatternDistance(Frame frame) {
        return frame.routeDistance + patternOffset;
    }

    public Vec3 getPointAt(double t) {
        if (segments.isEmpty()) return new Vec3(0, 0, 0);
        double targetDist = t * totalLength;
        double currentDist = 0;

        for (CurveSegment seg : segments) {
            double segLen = seg.getLength();
            if (currentDist + segLen >= targetDist || seg == segments.get(segments.size() - 1)) {
                double u = (targetDist - currentDist) / segLen;
                return seg.getPointAt(Math.max(0, Math.min(1, u)));
            }
            currentDist += segLen;
        }
        return segments.get(segments.size() - 1).getPointAt(1.0);
    }

    // --- 内部类实现 ---

    public static class LineSegment implements CurveSegment {
        public final Vec3 start, end;
        public LineSegment(Vec3 start, Vec3 end) { this.start = start; this.end = end; }
        public double getLength() { return start.distanceTo(end); }
        public double getDistanceAt(double u) { return Math.max(0, Math.min(1, u)) * getLength(); }
        public Vec3 getPointAt(double u) { return start.add(end.subtract(start).scale(u)); }
        public Vec3 getTangentAt(double u) { return end.subtract(start).normalize(); }
    }

    public static class BezierSegment implements CurveSegment {
        public final Vec3 p0, p1, p2, p3;
        private static final int LENGTH_SAMPLES = 32;
        private final double[] lengthLut = new double[LENGTH_SAMPLES + 1];
        private final double length;

        public BezierSegment(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3) {
            this.p0 = p0; this.p1 = p1; this.p2 = p2; this.p3 = p3;
            this.length = buildLengthLut();
        }
        public double getLength() {
            return length;
        }
        public double getDistanceAt(double u) {
            double clamped = Math.max(0, Math.min(1, u));
            double scaled = clamped * LENGTH_SAMPLES;
            int index = (int) Math.floor(scaled);
            if (index >= LENGTH_SAMPLES)
                return length;
            double partial = scaled - index;
            return lengthLut[index] + (lengthLut[index + 1] - lengthLut[index]) * partial;
        }
        public Vec3 getPointAt(double u) {
            double invU = 1 - u;
            return p0.scale(invU * invU * invU)
                    .add(p1.scale(3 * invU * invU * u))
                    .add(p2.scale(3 * invU * u * u))
                    .add(p3.scale(u * u * u));
        }
        public Vec3 getTangentAt(double u) {
            double invU = 1 - u;
            return p1.subtract(p0).scale(3 * invU * invU)
                    .add(p2.subtract(p1).scale(6 * invU * u))
                    .add(p3.subtract(p2).scale(3 * u * u)).normalize();
        }

        private double buildLengthLut() {
            double accumulated = 0;
            Vec3 previous = getPointAt(0);
            lengthLut[0] = 0;
            for (int i = 1; i <= LENGTH_SAMPLES; i++) {
                double u = (double) i / LENGTH_SAMPLES;
                Vec3 current = getPointAt(u);
                accumulated += current.distanceTo(previous);
                lengthLut[i] = accumulated;
                previous = current;
            }
            return accumulated;
        }
    }

    // --- KD-Tree 辅助结构与算法 ---

    private static class KDNode {
        SamplePoint point;
        KDNode left, right;
        int axis; // 0 for X, 1 for Z

        KDNode(SamplePoint p, int axis) { this.point = p; this.axis = axis; }
    }

    private KDNode buildKDTree(List<SamplePoint> points, int depth) {
        if (points.isEmpty()) return null;
        int axis = depth % 2;
        points.sort((a, b) -> axis == 0 ? Double.compare(a.position.x, b.position.x) : Double.compare(a.position.z, b.position.z));
        int mid = points.size() / 2;
        KDNode node = new KDNode(points.get(mid), axis);
        node.left = buildKDTree(points.subList(0, mid), depth + 1);
        node.right = buildKDTree(points.subList(mid + 1, points.size()), depth + 1);
        return node;
    }

    private SamplePoint findNearestNeighbor(KDNode node, Vec3 target, int depth, SamplePoint best) {
        if (node == null) return best;
        double d2 = node.point.position.subtract(target).lengthSqr();
        if (best == null || d2 < best.position.subtract(target).lengthSqr()) {
            best = node.point;
        }
        int axis = depth % 2;
        double diff = (axis == 0) ? (target.x - node.point.position.x) : (target.z - node.point.position.z);
        KDNode near = diff < 0 ? node.left : node.right;
        KDNode far = diff < 0 ? node.right : node.left;
        best = findNearestNeighbor(near, target, depth + 1, best);
        if (diff * diff < best.position.subtract(target).lengthSqr()) {
            best = findNearestNeighbor(far, target, depth + 1, best);
        }
        return best;
    }

    private SamplePoint findSecondNearestOnSameSegment(SamplePoint first, Vec3 target) {
        SamplePoint second = null;
        double minDist = Double.MAX_VALUE;
        for (SamplePoint p : samplePoints) {
            if (p == first || p.segmentIndex != first.segmentIndex) continue;
            double d = p.position.distanceTo(target);
            if (d < minDist) {
                minDist = d;
                second = p;
            }
        }
        return second;
    }

    public static class Frame {
        public final Vec3 nearestPoint;
        public final Vec3 tangent;

        public final Vec3 tangent0;
        public final Vec3 normal0;
        public final Vec3 binormal0;

        public final double globalT;
        public final double localU;
        public final double routeDistance;

        public final int segmentIndex;

        public Frame(Vec3 pos, Vec3 tangent, double globalT, double localU, int segmentIndex, double routeDistance) {
            this.nearestPoint = pos;
            this.tangent = tangent;
            // 在铺路任务中，许多地方都要对y进行忽略处理。
            // 如寻找最近点、获取最近点上的标架
            this.tangent0 = new Vec3(tangent.x, 0, tangent.z).normalize();
            this.normal0 = new Vec3(0, 1, 0);
            this.binormal0 = tangent0.cross(normal0);
            this.globalT = globalT;
            this.localU = localU;
            this.segmentIndex = segmentIndex;
            this.routeDistance = routeDistance;
        }

        @Override
        public String toString() {
            return "Frame{" +
                    "nearestPoint=" + nearestPoint +
                    ", tangent=" + tangent +
                    ", tangent0=" + tangent0 +
                    ", normal0=" + normal0 +
                    ", binormal0=" + binormal0 +
                    ", globalT=" + globalT +
                    ", localU=" + localU +
                    ", routeDistance=" + routeDistance +
                    ", segmentIndex=" + segmentIndex +
                    '}';
        }
    }

    /*
    // --- 测试 Main ---
    public static void main(String[] args) {
        CurveRoute route = new CurveRoute();
        route.addSegment(new LineSegment(
                new Vec3(-126.5, -57.0, -240.0),
                new Vec3(-126.5, -57.0, -259.0)
        ));
        // 添加一段贝塞尔曲线
        route.addSegment(new BezierSegment(
                new Vec3(-126.5, -57.0, -259.0),
                new Vec3(-126.5, -57.0, -279.7106800390702),
                new Vec3(-143.28931996092982, -57.0, -296.5),
                new Vec3(-164.0, -57.0, -296.5)
        ));
        route.addSegment(new LineSegment(
                new Vec3(-164.0, -57.0, -296.5),
                new Vec3(-171.0, -57.0, -296.5)
        ));

        System.out.println("Total Length: " + route.getTotalLength());

        Vec3 test = new Vec3(-126.45, 80.0, -259.45);
        System.out.println("--- Finding Nearest to "+test+" ---");
        var f = route.getFrame(test);
        System.out.println(f);
    }*/
}
