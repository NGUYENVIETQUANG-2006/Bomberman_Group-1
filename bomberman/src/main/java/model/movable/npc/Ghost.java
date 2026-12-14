package model.movable.npc;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Queue;

import javafx.scene.image.Image;

import component.Enemy;
import core.input.Direction;
import model.nonmovable.Wall;
import model.movable.Player;

/** An enemy that wanders through walls and bricks, but still avoids bombs and map edges. */
public class Ghost extends Enemy {
    private static final double SPEED = 75;
    private static final int DETECT_RANGE = 5;
    private static final Image MOVING_IMAGE = new Image(Ghost.class.getResource("/animation/enemy3_animation/moving.gif").toExternalForm());
    private static final Image DEAD_IMAGE = new Image(Ghost.class.getResource("/animation/enemy3_animation/dead.png").toExternalForm());

    public Ghost(double x, double y) {
        super(x, y, SPEED);
        setAnimationImages(MOVING_IMAGE, DEAD_IMAGE);
    }

    @Override
    public Direction targetSearch(Player player) {
        if (player != null && player.isAlive()) {
            Direction step = bfsFirstStep(getRow(), getCol(), player.getRow(), player.getCol());
            if (step != null) {
                return step;
            }
        }
        return wander();
    }

    private Direction bfsFirstStep(int sr, int sc, int tr, int tc) {
        int rows = map.getRows();
        int cols = map.getColumns();
        if (!map.inBounds(sr, sc) || !map.inBounds(tr, tc)) {
            return null;
        }

        int[][] distance = new int[rows][cols];
        Direction[][] firstStep = new Direction[rows][cols];
        for (int[] row : distance) {
            Arrays.fill(row, -1);
        }

        Queue<int[]> frontier = new ArrayDeque<>();
        frontier.add(new int[] {sr, sc});
        distance[sr][sc] = 0;

        while (!frontier.isEmpty()) {
            int[] current = frontier.remove();
            int r = current[0];
            int c = current[1];
            if (r == tr && c == tc) {
                return firstStep[r][c];
            }
            if (distance[r][c] >= DETECT_RANGE) {
                continue;
            }

            for (Direction direction : Direction.values()) {
                int nr = r + direction.dy;
                int nc = c + direction.dx;
                if (!map.inBounds(nr, nc) || distance[nr][nc] != -1
                        || map.getTile(nr, nc) instanceof Wall) {
                    continue;
                }
                boolean target = nr == tr && nc == tc;
                if (!target && map.hasBombAt(nr, nc)) {
                    continue;
                }

                distance[nr][nc] = distance[r][c] + 1;
                firstStep[nr][nc] = (r == sr && c == sc) ? direction : firstStep[r][c];
                if (target) {
                    return firstStep[nr][nc];
                }
                frontier.add(new int[] {nr, nc});
            }
        }
        return null;
    }

    @Override
    protected boolean canEnter(Direction direction) {
        int row = getRow() + direction.dy;
        int column = getCol() + direction.dx;
        return map.inBounds(row, column)
                && !(map.getTile(row, column) instanceof Wall)
                && !map.hasBombAt(row, column);
    }
}
