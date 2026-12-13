package core;

import java.util.Random;
import java.util.List;
import component.*;
import core.map.GameMap;
import model.item.*;
import model.movable.Player;
import model.movable.npc.*;
import model.nonmovable.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

final class GameRenderer {
    private static final int SNOWFLAKE_COUNT = 220;
    private static final double SNOW_AREA_HEIGHT = Game.ROWS * GameMap.TILE_SIZE;
    private static final int MAX_LEVEL = 5;
    private static final String[] PAUSE_OPTIONS = {"Tiếp tục", "Lưu ván", "Chơi lại", "Về menu chính"};
    private static final double PAUSE_TOP = Game.HEIGHT / 2.0 - 55;
    private static final double PAUSE_ITEM_H = 44;
    private static final double PAUSE_ITEM_W = 320;
    private final Canvas canvas;
    private final GraphicsContext gc;
    private final Snowflake[] snowflakes = new Snowflake[SNOWFLAKE_COUNT];
    private final Random weatherRandom = new Random();
    GameRenderer(Canvas canvas) { this.canvas = canvas; this.gc = canvas.getGraphicsContext2D(); initializeSnow(); }
    void render(GameMap map, List<Player> players, List<String> playerNames, int level, long elapsedNanos, Game.State state, double countdownRemaining, int pauseIndex) {
        double scaleX = canvas.getWidth() / Game.WIDTH, scaleY = canvas.getHeight() / Game.HEIGHT;
        gc.save(); gc.setTransform(1, 0, 0, 1, 0, 0); gc.scale(scaleX, scaleY);
        int tile = GameMap.TILE_SIZE; gc.setFill(Color.web("#2e7d32")); gc.fillRect(0, 0, Game.WIDTH, Game.ROWS * tile);
        for (int r=0; r<map.getRows(); r++) for (int col=0; col<map.getColumns(); col++) { Entity e=map.getTile(r,col); if(e!=null) draw(e); }
        map.getFlames().forEach(this::draw); map.getBombs().forEach(this::draw); map.getEnemies().forEach(this::draw);
        for (int i = 0; i < players.size(); i++) {
            Player player = players.get(i);
            if (!player.isAlive()) continue;
            draw(player);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Arial", FontWeight.BOLD, 10));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.fillText(playerNames.get(i), player.getX() + GameMap.TILE_SIZE / 2.0, player.getY() + 8);
        }
        drawSnow(); drawHud(players.get(0), level, elapsedNanos);
        if(state==Game.State.PAUSED) drawPauseMenu(pauseIndex); else if(state==Game.State.COUNTDOWN) drawCountdown(countdownRemaining); else if(state!=Game.State.PLAYING) drawOverlay(player,state,elapsedNanos);
        gc.restore();
    }
    void updateSnow(double dt) {
        for (Snowflake s : snowflakes) { s.x+=s.drift*dt; s.y+=s.speed*dt; if(s.y>SNOW_AREA_HEIGHT){s.y=-s.size;s.x=weatherRandom.nextDouble()*Game.WIDTH;} if(s.x>Game.WIDTH)s.x=0; }
    }
    private void initializeSnow() {
        for (int i = 0; i < snowflakes.length; i++) {
            snowflakes[i] = new Snowflake(
                    weatherRandom.nextDouble() * Game.WIDTH,
                    weatherRandom.nextDouble() * SNOW_AREA_HEIGHT,
                    24 + weatherRandom.nextDouble() * 38,
                    5 + weatherRandom.nextDouble() * 15,
                    2 + weatherRandom.nextDouble() * 2);
        }
    }



    private void drawSnow() {
        gc.setFill(Color.color(0.88, 0.96, 1.0, 0.72));
        for (Snowflake snowflake : snowflakes) {
            gc.fillOval(snowflake.x, snowflake.y, snowflake.size, snowflake.size);
        }
    }

    private static final class Snowflake {
        private double x;
        private double y;
        private final double speed;
        private final double drift;
        private final double size;

        private Snowflake(double x, double y, double speed, double drift, double size) {
            this.x = x;
            this.y = y;
            this.speed = speed;
            this.drift = drift;
            this.size = size;
        }
    }

    private void draw(Entity e) {
        if (e.img != null) {
            e.render(gc);
        } else {
            drawPlaceholder(e);
        }
        if (e instanceof Brick brick && brick.getDrop() != null) {
            drawBrickDropIndicator(brick);
        }
    }

    private void drawBrickDropIndicator(Brick brick) {
        Item item = brick.getDrop();
        String label;
        Color color;
        if (item instanceof HealthItem) {
            label = "H";
            color = Color.HOTPINK;
        } else if (item instanceof CooldownItem) {
            label = "C";
            color = Color.CYAN;
        } else if (item instanceof FlameItem) {
            label = "F";
            color = Color.ORANGERED;
        } else if (item instanceof SpeedItem) {
            label = "S";
            color = Color.GOLD;
        } else {
            return;
        }

        double badgeSize = 17;
        double x = brick.getX() + GameMap.TILE_SIZE - badgeSize - 2;
        double y = brick.getY() + 2;
        gc.setFill(Color.color(0, 0, 0, 0.85));
        gc.fillRoundRect(x, y, badgeSize, badgeSize, 5, 5);
        gc.setFill(color);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 12));
        gc.setTextAlign(TextAlignment.CENTER);
        gc.fillText(label, x + badgeSize / 2, y + 13);
    }

    private void drawPlaceholder(Entity e) {
        double x = e.getX();
        double y = e.getY();
        double s = GameMap.TILE_SIZE;

        if (e instanceof Player p && p.isInvincible() && (System.nanoTime() / 100_000_000L) % 2 == 0) {
            return;
        }

        gc.setFill(placeholderColor(e));
        if (e instanceof Bomb || e instanceof GameCharacter) {
            gc.fillOval(x + 6, y + 6, s - 12, s - 12);
        } else if (e instanceof Item) {
            gc.fillRect(x + 10, y + 10, s - 20, s - 20);
        } else if (e instanceof Flame) {
            gc.fillRect(x + 4, y + 4, s - 8, s - 8);
        } else {
            gc.fillRect(x, y, s, s);
        }
    }

    private Color placeholderColor(Entity e) {
        if (e instanceof Wall) return Color.web("#424242");
        if (e instanceof Brick) return Color.web("#a1662f");
        if (e instanceof Portal) return Color.web("#1e88e5");
        if (e instanceof HealthItem) return Color.HOTPINK;
        if (e instanceof FlameItem) return Color.ORANGERED;
        if (e instanceof SpeedItem) return Color.GOLD;
        if (e instanceof CooldownItem) return Color.CYAN;
        if (e instanceof Bomb) return Color.BLACK;
        if (e instanceof Flame) return Color.ORANGE;
        if (e instanceof Player) return Color.WHITE;
        if (e instanceof Grunt) return Color.RED;
        if (e instanceof Juggernaut) return Color.PURPLE;
        if (e instanceof Maniac) return Color.ORANGERED;
        if (e instanceof Ghost) return Color.DEEPSKYBLUE;
        return Color.MAGENTA;
    }

    private void drawHud(Player player, int level, long elapsedNanos) {
        double y = Game.ROWS * GameMap.TILE_SIZE;
        gc.setFill(Color.web("#212121"));
        gc.fillRect(0, y, Game.WIDTH, Game.HUD_HEIGHT);

        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 13));
        gc.setTextAlign(TextAlignment.LEFT);
        String text = "Màn " + level + "/" + MAX_LEVEL
                + "     Máu: " + player.getHealth()
                + "     Điểm: " + player.getScore()
                + "     Tầm lửa: " + player.getBlastRange()
                + "     Thời gian: " + GameStorage.formatDuration(elapsedNanos / 1_000_000L);
        gc.fillText(text, 10, y + 18, Game.WIDTH - 20);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 10));
        gc.fillText("Dấu trên gạch: H = Máu | C = Giảm hồi bom | F = Tầm lửa | S = Tốc độ",
                10, y + 38, Game.WIDTH - 20);
    }

    private void drawOverlay(Player player, Game.State state, long elapsedNanos) {
        gc.setFill(Color.color(0, 0, 0, 0.65));
        gc.fillRect(0, 0, Game.WIDTH, Game.HEIGHT);

        String title = state == Game.State.VICTORY ? "CHIẾN THẮNG!" : "THUA RỒI!";
        gc.setFill(Color.WHITE);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.fillText(title, Game.WIDTH / 2.0, Game.HEIGHT / 2.0 - 20);
        gc.setFont(Font.font("Arial", 22));
        gc.fillText("Điểm: " + player.getScore() + "   Thời gian: "
                + GameStorage.formatDuration(elapsedNanos / 1_000_000L)
                + "   -   ENTER: chơi lại   ESC: về menu", Game.WIDTH / 2.0, Game.HEIGHT / 2.0 + 30);
    }

    private void drawCountdown(double countdownRemaining) {
        gc.setFill(Color.color(0, 0, 0, 0.55));
        gc.fillRect(0, 0, Game.WIDTH, Game.HEIGHT);
        gc.setFill(Color.WHITE);
        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 32));
        gc.fillText("BẮT ĐẦU SAU", Game.WIDTH / 2.0, Game.HEIGHT / 2.0 - 35);
        gc.setFill(Color.GOLD);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 88));
        gc.fillText(Integer.toString(Math.max(1, (int) Math.ceil(countdownRemaining))), Game.WIDTH / 2.0, Game.HEIGHT / 2.0 + 60);
    }

    private void drawPauseMenu(int pauseIndex) {
        gc.setFill(Color.color(0, 0, 0, 0.65));
        gc.fillRect(0, 0, Game.WIDTH, Game.HEIGHT);

        gc.setTextAlign(TextAlignment.CENTER);
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", FontWeight.BOLD, 48));
        gc.fillText("TẠM DỪNG", Game.WIDTH / 2.0, PAUSE_TOP - 40);

        gc.setFont(Font.font("Arial", FontWeight.BOLD, 28));
        for (int i = 0; i < PAUSE_OPTIONS.length; i++) {
            double top = PAUSE_TOP + i * PAUSE_ITEM_H;
            boolean selected = i == pauseIndex;
            if (selected) {
                gc.setFill(Color.color(1, 1, 1, 0.15));
                gc.fillRoundRect(Game.WIDTH / 2.0 - PAUSE_ITEM_W / 2, top, PAUSE_ITEM_W, PAUSE_ITEM_H - 4, 14, 14);
            }
            gc.setFill(selected ? Color.GOLD : Color.WHITE);
            gc.fillText(PAUSE_OPTIONS[i], Game.WIDTH / 2.0, top + 30);
        }

        gc.setFill(Color.LIGHTGRAY);
        gc.setFont(Font.font("Arial", 18));
        gc.fillText("Chuột hoặc Lên/Xuống: chọn    Enter / Click: xác nhận    Esc: tiếp tục", Game.WIDTH / 2.0, PAUSE_TOP + PAUSE_OPTIONS.length * PAUSE_ITEM_H + 40);
    }

}
