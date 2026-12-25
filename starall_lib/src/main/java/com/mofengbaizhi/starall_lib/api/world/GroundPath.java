package com.mofengbaizhi.starall_lib.api.world;

import net.minecraft.core.BlockPos;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** Bounded eight-way search with one-block steps. The caller tests terrain and clearance. */
public final class GroundPath {
    private static final int[] HEIGHT_OFFSETS = {0, 1, -1};
    private GroundPath() {}

    private static final class ANode {
        final long key;
        final BlockPos pos;
        final double g;
        final double f;
        final long came;
        ANode(long key, BlockPos pos, double g, double f, long came) {
            this.key = key;
            this.pos = pos;
            this.g = g;
            this.f = f;
            this.came = came;
        }
    }

    private static double hCost(BlockPos a, BlockPos b) {
        int dx = Math.abs(a.getX() - b.getX());
        int dz = Math.abs(a.getZ() - b.getZ());
        int dy = Math.abs(a.getY() - b.getY());
        return Math.max(dx, dz) + (1.41421356 - 1.0) * Math.min(dx, dz) + dy;
    }

    /** A*锛氫粠 start锛堢珯绔嬫牸锛夊埌 goal锛堢珯绔嬫牸锛夛紝杩斿洖璺緞鑺傜偣锛堜笉鍚捣鐐癸級锛涘け璐ヨ繑鍥?null */
    public static List<BlockPos> find(BlockPos start, BlockPos goal, int budget, Predicate<BlockPos> walkable) {
        if (!walkable.test(goal)) return null;
        java.util.HashMap<Long, ANode> open = new java.util.HashMap<>();
        java.util.HashSet<Long> closed = new java.util.HashSet<>();
        java.util.PriorityQueue<ANode> queue = new java.util.PriorityQueue<>(
                (a, b) -> a.f == b.f ? Double.compare(a.g, b.g) : Double.compare(a.f, b.f));
        long startKey = start.asLong();
        ANode s = new ANode(startKey, start, 0, hCost(start, goal), 0);
        open.put(startKey, s);
        queue.add(s);
        int expanded = 0;
        while (!queue.isEmpty()) {
            ANode cur = queue.poll();
            if (closed.contains(cur.key)) continue;
            if (cur.pos.equals(goal)) {
                // 鍥炴函璺緞
                List<BlockPos> result = new ArrayList<>();
                ANode node = cur;
                while (node.key != startKey) {
                    result.add(node.pos);
                    ANode prev = open.get(node.came);
                    if (prev == null) break;
                    node = prev;
                }
                Collections.reverse(result);
                return result;
            }
            closed.add(cur.key);
            if (++expanded > budget) return null;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    double step = (dx != 0 && dz != 0) ? 1.41421356 : 1.0;
                    // 鍚岄珮搴?鈫?涓婅烦涓€绾?鈫?涓嬭蛋涓€绾?
                    for (int dy : HEIGHT_OFFSETS) {
                        BlockPos nb = new BlockPos(cur.pos.getX() + dx, cur.pos.getY() + dy, cur.pos.getZ() + dz);
                        if (!walkable.test(nb)) continue;
                        long key = nb.asLong();
                        if (closed.contains(key)) continue;
                        double g = cur.g + step;
                        ANode old = open.get(key);
                        if (old != null && old.g <= g) continue;
                        ANode next = new ANode(key, nb, g, g + hCost(nb, goal), cur.key);
                        open.put(key, next);
                        queue.add(next);
                    }
                }
            }
        }
        return null;
    }
}
