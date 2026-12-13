package model.movable.npc;

import java.util.Arrays;
import java.util.PriorityQueue;

import javafx.scene.image.Image;

import model.movable.Player;
import component.Enemy;
import core.input.Direction;

public class Juggernaut extends Enemy {
    private static final double SPEED = 100;
    private static final int DETECT_RANGE = 3;
    private static final Image MOVING_IMAGE = new Image(Juggernaut.class.getResource("/animation/enemy2_animation/moving.gif").toExternalForm());
    private static final Image DEAD_IMAGE = new Image(Juggernaut.class.getResource("/animation/enemy2_animation/dead.png").toExternalForm());

    public Juggernaut(double x, double y) {
        super(x, y, SPEED);
        setAnimationImages(MOVING_IMAGE, DEAD_IMAGE);
    }

    @Override
    public Direction targetSearch(Player player) {
        if (player == null || !player.isAlive()) {
            return wander();
        }
        int sr = getRow();
        int sc = getCol();
        int tr = player.getRow();
        int tc = player.getCol();
        if (sr == tr && sc == tc) {
            return null;
        }

        Direction step = ucsFirstStep(sr, sc, tr, tc);
        return step != null ? step : wander();
    }

    /** Uniform Cost Search: mỗi bước sang ô kế cận có chi phí bằng 1. */
    private Direction ucsFirstStep(int sr, int sc, int tr, int tc) {
        int rows = map.getRows();
        int cols = map.getColumns();
        if (!map.inBounds(sr, sc) || !map.inBounds(tr, tc)) {
            return null;
        }

        int[][] cost = new int[rows][cols];
        Direction[][] first = new Direction[rows][cols];
        for (int[] row : cost) {
            Arrays.fill(row, Integer.MAX_VALUE);
        }

        PriorityQueue<Node> frontier = new PriorityQueue<>((a, b) -> Integer.compare(a.cost, b.cost));
        cost[sr][sc] = 0;
        frontier.add(new Node(sr, sc, 0));

        while (!frontier.isEmpty()) {
            Node current = frontier.poll();
            int r = current.row;
            int c = current.col;
            if (current.cost != cost[r][c]) {
                continue;
            }
            if (r == tr && c == tc) {
                return first[r][c];
            }
            if (current.cost >= DETECT_RANGE) {
                continue;
            }

            for (Direction d : Direction.values()) {
                int nr = r + d.dy;
                int nc = c + d.dx;
                if (!map.inBounds(nr, nc)) {
                    continue;
                }
                boolean isTarget = nr == tr && nc == tc;
                if (!isTarget && (map.isBlockedAt(nr, nc) || map.hasBombAt(nr, nc))) {
                    continue;
                }
                int nextCost = current.cost + 1;
                if (nextCost < cost[nr][nc]) {
                    cost[nr][nc] = nextCost;
                    first[nr][nc] = (r == sr && c == sc) ? d : first[r][c];
                    frontier.add(new Node(nr, nc, nextCost));
                }
            }
        }
        return null;
    }

    private static final class Node {
        private final int row;
        private final int col;
        private final int cost;

        private Node(int row, int col, int cost) {
            this.row = row;
            this.col = col;
            this.cost = cost;
        }
    }
}
