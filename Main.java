package application;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;

public class Main extends Application {

    // ── Window ──────────────────────────────────────────────
    static final int W = 600, H = 700;

    // ── Game state ──────────────────────────────────────────
    private boolean gameRunning = false;
    private boolean gameOver    = false;
    private int score = 0;
    private int lives = 3;
    private int wave  = 1;

    // ── Player ──────────────────────────────────────────────
    private double playerX = W / 2.0 - 20;
    private final double playerY = H - 80;
    private final double PLAYER_W = 40, PLAYER_H = 30;
    private boolean moveLeft = false, moveRight = false;

    // ── Bullets ─────────────────────────────────────────────
    // Each bullet: {x, y}
    private final List<double[]> playerBullets = new ArrayList<>();
    private final List<double[]> enemyBullets  = new ArrayList<>();
    private long lastShot        = 0;
    private long lastEnemyShot   = 0;
    private boolean spacePressed = false;

    // ── Enemies ─────────────────────────────────────────────
    // Each enemy: {x, y, alive(1/0)}
    private final List<double[]> enemies = new ArrayList<>();
    private double enemyDirX  = 1;       // horizontal direction
    private double enemySpeed = 40;      // increases each wave

    // ── Particles ───────────────────────────────────────────
    // Each particle: {x, y, vx, vy, life, r, g, b}
    private final List<double[]> particles = new ArrayList<>();

    private final Random rng = new Random();
    private long lastUpdate  = 0;

    // ════════════════════════════════════════════════════════
    @Override
    public void start(Stage stage) {
        Canvas canvas = new Canvas(W, H);
        GraphicsContext gc = canvas.getGraphicsContext2D();

        Scene scene = new Scene(new StackPane(canvas), W, H);
        scene.setFill(Color.BLACK);

        // ── Key handling ────────────────────────────────────
        scene.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.LEFT)  moveLeft  = true;
            if (e.getCode() == KeyCode.RIGHT) moveRight = true;
            if (e.getCode() == KeyCode.SPACE) {
                spacePressed = true;
                if (!gameRunning && !gameOver) startGame();   // start from menu
                if (gameOver)                  resetGame();   // restart after death
            }
        });
        scene.setOnKeyReleased(e -> {
            if (e.getCode() == KeyCode.LEFT)  moveLeft  = false;
            if (e.getCode() == KeyCode.RIGHT) moveRight = false;
            if (e.getCode() == KeyCode.SPACE) spacePressed = false;
        });

        spawnEnemies();

        // ── Main game loop ──────────────────────────────────
        new AnimationTimer() {
            @Override public void handle(long now) {
                if (lastUpdate == 0) { lastUpdate = now; return; }
                double dt = (now - lastUpdate) / 1_000_000_000.0; // seconds
                lastUpdate = now;
                if (gameRunning) update(now, dt);
                render(gc, now);
            }
        }.start();

        stage.setTitle("Space Shooter");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
        canvas.requestFocus();
    }

    // ── Start / Reset ────────────────────────────────────────
    private void startGame() { gameRunning = true; }

    private void resetGame() {
        score = 0; lives = 3; wave = 1;
        playerX   = W / 2.0 - 20;
        moveLeft  = false; moveRight = false;
        playerBullets.clear(); enemyBullets.clear(); particles.clear();
        enemies.clear();
        enemyDirX = 1; enemySpeed = 40;
        spawnEnemies();
        gameOver    = false;
        gameRunning = true;
    }

    // ── Spawn a full grid of enemies ─────────────────────────
    private void spawnEnemies() {
        enemies.clear();
        int cols = 10, rows = 4;
        double startX = 40, startY = 60, gapX = 52, gapY = 46;
        for (int r = 0; r < rows; r++)
            for (int c = 0; c < cols; c++)
                enemies.add(new double[]{ startX + c * gapX, startY + r * gapY, 1 });
    }

    // ════════════════════════════════════════════════════════
    //  UPDATE
    // ════════════════════════════════════════════════════════
    private void update(long now, double dt) {

        // ── Move player ──────────────────────────────────────
        double pSpeed = 300;
        if (moveLeft)  playerX -= pSpeed * dt;
        if (moveRight) playerX += pSpeed * dt;
        playerX = Math.max(0, Math.min(W - PLAYER_W, playerX));

        // ── Player shoots ────────────────────────────────────
        long SHOOT_COOLDOWN = 250_000_000L; // 250 ms
        if (spacePressed && now - lastShot > SHOOT_COOLDOWN) {
            playerBullets.add(new double[]{ playerX + PLAYER_W / 2 - 2, playerY });
            lastShot = now;
        }

        // ── Move player bullets & check enemy hits ───────────
        Iterator<double[]> bIter = playerBullets.iterator();
        while (bIter.hasNext()) {
            double[] b = bIter.next();
            b[1] -= 520 * dt;
            if (b[1] < 0) { bIter.remove(); continue; }

            boolean hit = false;
            for (double[] e : enemies) {
                if (e[2] == 0) continue;
                if (b[0] > e[0] - 4 && b[0] < e[0] + 30
                 && b[1] > e[1] - 4 && b[1] < e[1] + 25) {
                    e[2] = 0;                                    // kill enemy
                    score += 10;
                    spawnExplosion(e[0] + 12, e[1] + 12, Color.ORANGE);
                    hit = true;
                    break;
                }
            }
            if (hit) bIter.remove();
        }

        // ── Move enemies ─────────────────────────────────────
        double minX = Double.MAX_VALUE, maxX = -Double.MAX_VALUE;
        for (double[] e : enemies) {
            if (e[2] == 0) continue;
            minX = Math.min(minX, e[0]);
            maxX = Math.max(maxX, e[0]);
        }

        boolean dropDown = false;
        if (maxX != -Double.MAX_VALUE) {
            if (maxX + 30 >= W - 10 && enemyDirX > 0) { dropDown = true; enemyDirX = -1; }
            if (minX       <=     10 && enemyDirX < 0) { dropDown = true; enemyDirX =  1; }
        }

        for (double[] e : enemies) {
            if (e[2] == 0) continue;
            e[0] += enemyDirX * enemySpeed * dt;
            if (dropDown) e[1] += 22;
            if (e[1] + 25 >= playerY) {          // enemies reached player row
                triggerGameOver();
                return;
            }
        }

        // ── All enemies dead → next wave ─────────────────────
        long alive = enemies.stream().filter(e -> e[2] == 1).count();
        if (alive == 0) {
            wave++;
            enemySpeed += 18;
            spawnEnemies();
        }

        // ── Enemy shooting ───────────────────────────────────
        long ENEMY_SHOOT_INTERVAL = Math.max(400_000_000L, 1_500_000_000L - wave * 100_000_000L);
        if (now - lastEnemyShot > ENEMY_SHOOT_INTERVAL) {
            List<double[]> aliveList = enemies.stream()
                .filter(e -> e[2] == 1).collect(Collectors.toList());
            if (!aliveList.isEmpty()) {
                double[] shooter = aliveList.get(rng.nextInt(aliveList.size()));
                enemyBullets.add(new double[]{ shooter[0] + 12, shooter[1] + 25 });
                lastEnemyShot = now;
            }
        }

        // ── Move enemy bullets & check player hit ────────────
        Iterator<double[]> ebIter = enemyBullets.iterator();
        while (ebIter.hasNext()) {
            double[] b = ebIter.next();
            b[1] += 300 * dt;
            if (b[1] > H) { ebIter.remove(); continue; }
            // Hit player?
            if (b[0] > playerX && b[0] < playerX + PLAYER_W
             && b[1] > playerY && b[1] < playerY + PLAYER_H) {
                ebIter.remove();
                lives--;
                spawnExplosion(playerX + PLAYER_W / 2, playerY + PLAYER_H / 2, Color.CYAN);
                if (lives <= 0) { triggerGameOver(); return; }
            }
        }

        // ── Update particles ─────────────────────────────────
        particles.removeIf(p -> {
            p[0] += p[2] * dt; p[1] += p[3] * dt; p[4] -= dt * 2;
            return p[4] <= 0;
        });
    }

    private void triggerGameOver() {
        spawnExplosion(playerX + PLAYER_W / 2, playerY + PLAYER_H / 2, Color.WHITE);
        gameOver = true; gameRunning = false;
    }

    private void spawnExplosion(double x, double y, Color c) {
        for (int i = 0; i < 20; i++) {
            double a = rng.nextDouble() * Math.PI * 2;
            double s = 50 + rng.nextDouble() * 160;
            particles.add(new double[]{
                x, y, Math.cos(a) * s, Math.sin(a) * s,
                1.0, c.getRed(), c.getGreen(), c.getBlue()
            });
        }
    }

    // ════════════════════════════════════════════════════════
    //  RENDER
    // ════════════════════════════════════════════════════════
    private void render(GraphicsContext gc, long now) {

        // ── Background ───────────────────────────────────────
        gc.setFill(Color.rgb(5, 5, 20));
        gc.fillRect(0, 0, W, H);

        // ── Stars ────────────────────────────────────────────
        gc.setFill(Color.WHITE);
        for (int i = 0; i < 80; i++) {
            double sx = (i * 137 + 50) % W;
            double sy = (i * 97  + 30) % H;
            gc.fillOval(sx, sy, i % 3 == 0 ? 2 : 1, i % 3 == 0 ? 2 : 1);
        }

        // ── Start screen ─────────────────────────────────────
        if (!gameRunning && !gameOver) {
            gc.setFill(Color.CYAN);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 36));
            gc.fillText("SPACE SHOOTER", W / 2.0 - 145, H / 2.0 - 70);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Courier New", 18));
            gc.fillText("← → Arrow Keys  —  Move",  W / 2.0 - 105, H / 2.0 + 10);
            gc.fillText("SPACE           —  Shoot",  W / 2.0 - 105, H / 2.0 + 38);
            gc.setFill(Color.YELLOW);
            gc.fillText("Press SPACE to start",       W / 2.0 - 100, H / 2.0 + 90);
            return;
        }

        // ── Enemies ──────────────────────────────────────────
        for (double[] e : enemies) {
            if (e[2] == 0) continue;
            double x = e[0], y = e[1];
            gc.setFill(Color.rgb(180, 60, 220));
            gc.fillRect(x + 5, y,      20, 10);
            gc.fillRect(x,     y + 10, 30, 10);
            gc.fillRect(x + 8, y + 20, 14,  5);
            gc.setFill(Color.YELLOW);
            gc.fillOval(x + 7,  y + 3, 5, 5);
            gc.fillOval(x + 18, y + 3, 5, 5);
        }

        // ── Player ship ──────────────────────────────────────
        if (!gameOver || lives > 0) {
            gc.setFill(Color.CYAN);
            gc.fillRect(playerX + 15, playerY,      10, 10); // nose
            gc.fillRect(playerX + 5,  playerY + 10, 30, 10); // mid
            gc.fillRect(playerX,      playerY + 20, 40, 10); // base
            gc.setFill(Color.rgb(0, 180, 220));
            gc.fillRect(playerX - 10, playerY + 15, 15, 10); // left wing
            gc.fillRect(playerX + 35, playerY + 15, 15, 10); // right wing
            gc.setFill(Color.WHITE);
            gc.fillOval(playerX + 17, playerY + 2, 6, 6);    // cockpit
        }

        // ── Player bullets ───────────────────────────────────
        gc.setFill(Color.YELLOW);
        for (double[] b : playerBullets) gc.fillRect(b[0], b[1], 4, 14);

        // ── Enemy bullets ────────────────────────────────────
        gc.setFill(Color.RED);
        for (double[] b : enemyBullets)  gc.fillRect(b[0], b[1], 4, 14);

        // ── Particles ────────────────────────────────────────
        for (double[] p : particles) {
            double alpha = Math.max(0, p[4]);
            gc.setFill(Color.color(p[5], p[6], p[7], alpha));
            gc.fillOval(p[0] - 3, p[1] - 3, 6, 6);
        }

        // ── HUD ──────────────────────────────────────────────
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Courier New", FontWeight.BOLD, 16));
        gc.fillText("SCORE: " + score,    10,      25);
        gc.fillText("WAVE:  " + wave,     10,      46);
        gc.fillText("LIVES: " + lives,    W - 120, 25);

        // ── Game over overlay ────────────────────────────────
        if (gameOver) {
            gc.setFill(Color.color(0, 0, 0, 0.65));
            gc.fillRect(0, 0, W, H);
            gc.setFill(Color.RED);
            gc.setFont(Font.font("Courier New", FontWeight.BOLD, 42));
            gc.fillText("GAME OVER", W / 2.0 - 120, H / 2.0 - 30);
            gc.setFill(Color.WHITE);
            gc.setFont(Font.font("Courier New", 20));
            gc.fillText("Score : " + score, W / 2.0 - 70, H / 2.0 + 20);
            gc.fillText("Wave  : " + wave,  W / 2.0 - 70, H / 2.0 + 48);
            gc.setFill(Color.YELLOW);
            gc.fillText("Press SPACE to retry", W / 2.0 - 115, H / 2.0 + 90);
        }
    }

    public static void main(String[] args) { launch(args); }
}