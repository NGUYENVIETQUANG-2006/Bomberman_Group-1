package core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import component.*;
import core.input.*;
import core.map.*;
import model.item.*;
import model.movable.Player;
import model.movable.npc.*;
import model.nonmovable.*;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.input.KeyCode;
import javafx.scene.Cursor;
import javafx.scene.input.MouseButton;

public class Game {
    public static final int COLS = 20;
    public static final int ROWS = 15;
    public static final int HUD_HEIGHT = 48;
    public static final int WIDTH = COLS * GameMap.TILE_SIZE;
    public static final int HEIGHT = ROWS * GameMap.TILE_SIZE + HUD_HEIGHT;
    private static final int MAX_LEVEL = 5;
    private static final String LEVEL_PATH = "/maps/level%d.txt";
    private static final int GRUNT_SCORE = 100;
    private static final int JUGGERNAUT_SCORE = 300;
    private static final double MAX_DT = 0.05;
    private static final double COUNTDOWN_SECONDS = 3.0;
    enum State { COUNTDOWN, PLAYING, PAUSED, GAME_OVER, VICTORY }
    private final Canvas canvas;
    private final GameRenderer renderer;
    private final InputHandler input;
    private final LevelLoader loader = new LevelLoader(new EntityFactory());
    private final AnimationTimer timer;
    private GameMap map;
    private Player player;
    private Player player2;
    private final int playerCount;
    private int level = 1;
    private State state;
    private final KeysBinding keys;
    private Runnable onExit;
    private static final String[] PAUSE_OPTIONS = {"Tiếp tục", "Lưu ván", "Chơi lại", "Về menu chính"};
    private int pauseIndex;
    private static final double PAUSE_TOP = HEIGHT / 2.0 - 55;
    private static final double PAUSE_ITEM_H = 44;
    private static final double PAUSE_ITEM_W = 320;
    private boolean scoreRecorded;
    private long elapsedNanos;
    private String playerName = "Người chơi";
    private String playerName2 = "Người chơi 2";
    private double countdownRemaining;

    public Game(Canvas canvas, InputHandler input, KeysBinding keys, int playerCount) {
        this.canvas = canvas;
        this.renderer = new GameRenderer(canvas);
        this.input = input;
        this.keys = keys;
        this.playerCount = playerCount == 2 ? 2 : 1;
        this.timer = new AnimationTimer() {
            private long last = 0;

            @Override
            public void handle(long now) {
                if (last == 0) {
                    last = now;
                    return;
                }

                double dt = Math.min((now - last) / 1e9, MAX_DT);
                last = now;

                renderer.updateSnow(dt);
                update(dt);
                render();
                input.endFrame();
            }
        };

        canvas.setOnMouseMoved(e -> onMouseMoved(canvas, e.getX(), e.getY()));
        canvas.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY) {
                onMouseClicked(e.getX(), e.getY());
            }
        });
    }

    public void start() {
        startNewGame();
        timer.start();
    }

    public void start(String playerName) {
        start(playerName, "Người chơi 2");
    }

    public void start(String playerName, String playerName2) {
        this.playerName = playerName == null || playerName.isBlank() ? "Người chơi" : playerName.trim();
        this.playerName2 = playerName2 == null || playerName2.isBlank() ? "Người chơi 2" : playerName2.trim();
        start();
    }

    public void startSaved(GameStorage.Save save) {
        level = Math.max(1, Math.min(MAX_LEVEL, save.level()));
        beginCountdown();
        loadLevel();
        player.setPosition(save.x(), save.y());
        player.restoreState(save.health(), save.score(), save.speed(), save.blastRange(), save.bombCooldown());
        elapsedNanos = Math.max(0, save.elapsedMillis()) * 1_000_000L;
        playerName = save.playerName() == null || save.playerName().isBlank() ? "Người chơi" : save.playerName();
        playerName2 = "Người chơi 2";
        scoreRecorded = false;
        timer.start();
    }

    private void startNewGame() {
        level = 1;
        player = null;
        player2 = null;
        beginCountdown();
        scoreRecorded = false;
        elapsedNanos = 0;
        loadLevel();
    }

    private void loadLevel() {
        try {
            map = loader.load(String.format(LEVEL_PATH, level));
        } catch (IOException e) {
            throw new UncheckedIOException("Không nạp được màn " + level, e);
        }
        AudioManager.playLevelMusic(level);
        AudioManager.playEffect(AudioManager.Effect.STAGE_START);

        double px = map.getPlayerSpawnCol() * GameMap.TILE_SIZE;
        double py = map.getPlayerSpawnRow() * GameMap.TILE_SIZE;
        if (player == null) {
            player = new Player(px, py, input, keys);
        } else {
            player.setPosition(px, py);
        }
        map.setPlayer(player);
        if (playerCount == 2) {
            KeysBinding secondKeys = new KeysBinding(KeyCode.W, KeyCode.S, KeyCode.A, KeyCode.D, KeyCode.F);
            double[] spawn = findSecondSpawn(map, px, py);
            if (player2 == null) player2 = new Player(spawn[0], spawn[1], input, secondKeys);
            else player2.setPosition(spawn[0], spawn[1]);
            map.addPlayer(player2);
        }
    }

    private double[] findSecondSpawn(GameMap map, double x, double y) {
        int startRow = map.getPlayerSpawnRow(), startCol = map.getPlayerSpawnCol();
        for (int radius = 1; radius < Math.max(map.getRows(), map.getColumns()); radius++) {
            for (int r = Math.max(0, startRow-radius); r <= Math.min(map.getRows()-1, startRow+radius); r++) {
                for (int c = Math.max(0, startCol-radius); c <= Math.min(map.getColumns()-1, startCol+radius); c++) {
                    if ((r != startRow || c != startCol) && !map.isBlockedAt(r,c) && map.getTile(r,c) == null) {
                        return new double[] {c * GameMap.TILE_SIZE, r * GameMap.TILE_SIZE};
                    }
                }
            }
        }
        return new double[] {x + GameMap.TILE_SIZE, y};
    }

    private void nextLevel() {
        level++;
        if (level > MAX_LEVEL) {
            state = State.VICTORY;
            AudioManager.stopMusic();
            AudioManager.playEffect(AudioManager.Effect.FINAL_WIN);
        } else {
            AudioManager.playEffect(AudioManager.Effect.LEVEL_COMPLETE);
            loadLevel();
            beginCountdown();
        }
    }

    private void update(double dt) {
        if (state == State.COUNTDOWN) {
            countdownRemaining -= dt;
            if (countdownRemaining <= 0) {
                state = State.PLAYING;
            }
            return;
        }

        if (state == State.PAUSED) {
            updatePauseMenu();
            return;
        }

        if (state != State.PLAYING) {
            if (input.wasPressed(KeyCode.ESCAPE)) {
                exitToMenu();
                return;
            }
            if (input.wasPressed(KeyCode.ENTER)) {
                startNewGame();
            }
            return;
        }

        if (input.wasPressed(KeyCode.ESCAPE)) {
            state = State.PAUSED;
            pauseIndex = 0;
            return;
        }

        elapsedNanos += (long) (dt * 1_000_000_000L);
        int healthBeforeUpdate = player.getHealth();
        player.update(dt);
        if (player2 != null && player2.isAlive()) player2.update(dt);
        for (Enemy e : new ArrayList<>(map.getEnemies())) {
            e.update(dt);
        }

        updateBombs(dt);
        updateFlames(dt);
        if (player.getHealth() < healthBeforeUpdate && player.getHealth() > 0) {
            AudioManager.playEffect(AudioManager.Effect.LIFE_LOST);
        }
        removeDeadEnemies();
        pickUpItem();
        checkEndConditions();
    }

    private void updateBombs(double dt) {
        for (Bomb b : new ArrayList<>(map.getBombs())) {
            b.update(dt);
            if (b.isReadyToExplode()) {
                for (Flame f : b.explode(map)) {
                    map.addFlame(f);
                }
            }
        }
        map.getBombs().removeIf(Bomb::isExploded);
    }

    private void updateFlames(double dt) {
        for (Flame f : new ArrayList<>(map.getFlames())) {
            f.update(dt);
        }
        map.getFlames().removeIf(Flame::isExpired);
    }

    private void removeDeadEnemies() {
        for (Enemy e : map.getEnemies()) {
            if (!e.isAlive()) {
                if (e.markScoreAwarded()) {
                    if (e instanceof Grunt) {
                        player.addScore(GRUNT_SCORE);
                    } else if (e instanceof Juggernaut) {
                        player.addScore(JUGGERNAUT_SCORE);
                    }
                }
            }
        }
        map.getEnemies().removeIf(Enemy::isDeadDisplayExpired);
    }

    private void pickUpItem() {
        for (Player current : map.getPlayers()) {
            if (!current.isAlive()) continue;
            int r = current.getRow(), c = current.getCol();
            if (map.getTile(r, c) instanceof Item item) {
                item.applyTo(current);
                map.removeTile(r, c);
            }
        }
    }

    private void checkEndConditions() {
        if (map.getPlayers().stream().noneMatch(Player::isAlive)) {
            state = State.GAME_OVER;
            AudioManager.stopMusic();
            AudioManager.playEffect(AudioManager.Effect.GAME_OVER);
            recordScore();
            return;
        }
        boolean allPlayersOnPortal = !map.getPlayers().isEmpty()
                && map.getPlayers().stream().allMatch(p -> p.isAlive()
                        && map.getTile(p.getRow(), p.getCol()) instanceof Portal);
        if (allPlayersOnPortal && map.getEnemies().isEmpty()) {
            nextLevel();
            if (state == State.VICTORY) recordScore();
        }
    }

    private void render() {
        renderer.render(map, map.getPlayers(), List.of(playerName, playerName2), level, elapsedNanos, state, countdownRemaining, pauseIndex);
    }

    private void beginCountdown() {
        countdownRemaining = COUNTDOWN_SECONDS;
        state = State.COUNTDOWN;
    }

    public void setOnExit(Runnable onExit) {
        this.onExit = onExit;
    }

    public void stop() {
        timer.stop();
        AudioManager.stopMusic();
    }

    private void updatePauseMenu() {
        if (input.wasPressed(KeyCode.ESCAPE)) {
            state = State.PLAYING;
            return;
        }
        int n = PAUSE_OPTIONS.length;
        if (input.wasPressed(KeyCode.UP)) {
            pauseIndex = (pauseIndex + n - 1) % n;
        }
        if (input.wasPressed(KeyCode.DOWN)) {
            pauseIndex = (pauseIndex + 1) % n;
        }
        if (input.wasPressed(KeyCode.ENTER)) {
            activatePauseOption();
        }
    }

    private void exitToMenu() {
        stop();
        if (onExit != null) {
            onExit.run();
        }
    }

    private int pauseOptionAt(double mx, double my) {
        if (Math.abs(mx - WIDTH / 2.0) > PAUSE_ITEM_W / 2) {
            return -1;
        }
        int i = (int) Math.floor((my - PAUSE_TOP) / PAUSE_ITEM_H);
        return (i >= 0 && i < PAUSE_OPTIONS.length) ? i : -1;
    }

    private void onMouseMoved(Canvas canvas, double mx, double my) {
        if (state != State.PAUSED) {
            canvas.setCursor(Cursor.DEFAULT);
            return;
        }
        int i = pauseOptionAt(mx * WIDTH / canvas.getWidth(), my * HEIGHT / canvas.getHeight());
        if (i >= 0) {
            pauseIndex = i;
        }
        canvas.setCursor(i >= 0 ? Cursor.HAND : Cursor.DEFAULT);
    }

    private void onMouseClicked(double mx, double my) {
        if (state != State.PAUSED) {
            return;
        }
        int i = pauseOptionAt(mx * WIDTH / canvas.getWidth(), my * HEIGHT / canvas.getHeight());
        if (i >= 0) {
            pauseIndex = i;
            activatePauseOption();
        }
    }

    private void activatePauseOption() {
        switch (pauseIndex) {
            case 0 -> beginCountdown();
            case 1 -> saveGame();
            case 2 -> startNewGame();
            default -> exitToMenu();
        }
    }

    private void saveGame() {
        try {
            GameStorage.save(new GameStorage.Save(level, player.getX(), player.getY(), player.getHealth(),
                    player.getScore(), player.getSpeed(), player.getBlastRange(), player.getBombCooldown(),
                    elapsedNanos / 1_000_000L, playerName));
            beginCountdown();
        } catch (IOException e) {
            System.err.println("Không lưu được ván chơi: " + e.getMessage());
        }
    }

    private void recordScore() {
        if (scoreRecorded) return;
        scoreRecorded = true;
        try {
            GameStorage.recordScore(playerName, player.getScore(), elapsedNanos / 1_000_000L);
        } catch (IOException e) {
            System.err.println("Không lưu được scoreboard: " + e.getMessage());
        }
    }
}
