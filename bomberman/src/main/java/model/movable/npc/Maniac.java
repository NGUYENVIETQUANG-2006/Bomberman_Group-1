package model.movable.npc;

import java.util.Comparator;
import java.util.PriorityQueue;

import javafx.scene.image.Image;

import component.Enemy;
import core.input.Direction;
import core.map.GameMap;
import model.movable.Player;
import model.nonmovable.Bomb;

/** Địch tìm người chơi bằng A* và đặt bom khi áp sát. */
public class Maniac extends Enemy {
    private static final double SPEED = 85;
    private static final int SEARCH_RANGE = 6;
    private static final int BOMB_RANGE = 1;
    private static final int BOMB_TRIGGER_DISTANCE = 3;
    private static final double BOMB_COOLDOWN = 2.5;
    private static final Image MOVING_IMAGE = new Image(Maniac.class.getResource("/animation/enemy4_animation/moving.gif").toExternalForm());
    private static final Image DEAD_IMAGE = new Image(Maniac.class.getResource("/animation/enemy4_animation/dead.png").toExternalForm());
    private double bombCooldown;

    public Maniac(double x, double y) {
        super(x, y, SPEED);
        setAnimationImages(MOVING_IMAGE, DEAD_IMAGE);
    }

    @Override
    public Direction targetSearch(Player player) {
        if (player == null || !player.isAlive()) {
            return wander();
        }
        Direction step = aStarFirstStep(getRow(), getCol(), player.getRow(), player.getCol());
        return step != null ? step : wander();
    }

    @Override
    public void update(double dt) {
        super.update(dt);
        bombCooldown = Math.max(0, bombCooldown - dt);
        Player player = map == null ? null : map.getPlayer();
        if (isAlive() && player != null && player.isAlive()
                && Math.abs(getRow() - player.getRow()) + Math.abs(getCol() - player.getCol()) <= BOMB_TRIGGER_DISTANCE
                && bombCooldown <= 0 && !map.hasBombAt(getRow(), getCol())) {
            map.addBomb(new Bomb(getCol() * GameMap.TILE_SIZE, getRow() * GameMap.TILE_SIZE, BOMB_RANGE));
            bombCooldown = BOMB_COOLDOWN;
        }
    }

    private Direction aStarFirstStep(int sr, int sc, int tr, int tc) {
        if (!map.inBounds(sr, sc) || !map.inBounds(tr, tc)) return null;

        int rows = map.getRows();
        int cols = map.getColumns();
        int[][] bestCost = new int[rows][cols];
        Direction[][] firstStep = new Direction[rows][cols];
        for (int[] row : bestCost) java.util.Arrays.fill(row, Integer.MAX_VALUE);

        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.cost + n.heuristic));
        bestCost[sr][sc] = 0;
        open.add(new Node(sr, sc, 0, heuristic(sr, sc, tr, tc)));

        while (!open.isEmpty()) {
            Node current = open.poll();
            if (current.cost != bestCost[current.row][current.col]) continue;
            if (current.row == tr && current.col == tc) return firstStep[current.row][current.col];
            if (current.cost >= SEARCH_RANGE) continue;

            for (Direction direction : Direction.values()) {
                int nr = current.row + direction.dy;
                int nc = current.col + direction.dx;
                if (!map.inBounds(nr, nc)) continue;
                boolean target = nr == tr && nc == tc;
                if (!target && (map.isBlockedAt(nr, nc) || map.hasBombAt(nr, nc))) continue;

                int nextCost = current.cost + 1;
                if (nextCost >= bestCost[nr][nc]) continue;
                bestCost[nr][nc] = nextCost;
                firstStep[nr][nc] = current.cost == 0 ? direction : firstStep[current.row][current.col];
                open.add(new Node(nr, nc, nextCost, heuristic(nr, nc, tr, tc)));
            }
        }
        return null;
    }

    private int heuristic(int row, int col, int targetRow, int targetCol) {
        return Math.abs(row - targetRow) + Math.abs(col - targetCol);
    }

    private static final class Node {
        private final int row;
        private final int col;
        private final int cost;
        private final int heuristic;

        private Node(int row, int col, int cost, int heuristic) {
            this.row = row;
            this.col = col;
            this.cost = cost;
            this.heuristic = heuristic;
        }
    }
}
