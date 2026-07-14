package application;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
 
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.Set;
 
/**
 * Simple Space Shooter game in JavaFX.
 *
 * Controls:
 *   Left / Right / A / D  - move
 *   Space                 - shoot
 *
 * Enemies stay put in a grid instead of drifting down, and there's no
 * lives/game-over system — once a wave is cleared, the next wave spawns
 * automatically (and gets a bit bigger every couple of waves).
 *
 * To run (requires a JavaFX SDK, since JavaFX is no longer bundled with the JDK
 * from Java 11 onward):
 *   javac --module-path /path/to/javafx-sdk/lib --add-modules javafx.controls SpaceShooter.java
 *   java  --module-path /path/to/javafx-sdk/lib --add-modules javafx.controls SpaceShooter
 */
public class Main extends Application {
 
    private static final int WIDTH = 480;
    private static final int HEIGHT = 700;
 
    private final Set<KeyCode> keysDown = new HashSet<>();
 
    private Player player;
    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Particle> particles = new ArrayList<>();
 
    private final Random random = new Random();
 
    private int score;
    private int wave;
    private double shootCooldown;
 
    private GraphicsContext gc;
 
    @Override
    public void start(Stage stage) {
        Pane root = new Pane();
        Canvas canvas = new Canvas(WIDTH, HEIGHT);
        gc = canvas.getGraphicsContext2D();
        root.getChildren().add(canvas);
 
        Scene scene = new Scene(root, WIDTH, HEIGHT);
        scene.setOnKeyPressed(e -> keysDown.add(e.getCode()));
        scene.setOnKeyReleased(e -> keysDown.remove(e.getCode()));
 
        stage.setTitle("JavaFX Space Shooter");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
 
        resetGame();
 
        AnimationTimer timer = new AnimationTimer() {
            private long lastTime = -1;
 
            @Override
            public void handle(long now) {
                if (lastTime < 0) {
                    lastTime = now;
                    return;
                }
                double dt = (now - lastTime) / 1_000_000_000.0;
                lastTime = now;
                // Clamp dt in case of hiccups/breakpoints
                if (dt > 0.05) dt = 0.05;
 
                update(dt);
                render();
            }
        };
        timer.start();
    }
 
    private void resetGame() {
        player = new Player(WIDTH / 2.0 - 20, HEIGHT - 80);
        bullets.clear();
        enemies.clear();
        particles.clear();
        score = 0;
        wave = 0;
        shootCooldown = 0;
        spawnWave();
    }
 
    private void update(double dt) {
        handleInput(dt);
 
        // Update bullets
        Iterator<Bullet> bulletIt = bullets.iterator();
        while (bulletIt.hasNext()) {
            Bullet b = bulletIt.next();
            b.y -= b.speed * dt;
            if (b.y < -20) bulletIt.remove();
        }
 
        // Enemies hold their position (no downward movement). Once they're
        // all destroyed, bring in a fresh wave.
        if (enemies.isEmpty()) {
            spawnWave();
        }
 
        // Bullet vs enemy collisions
        for (Bullet b : bullets) {
            Iterator<Enemy> it = enemies.iterator();
            while (it.hasNext()) {
                Enemy en = it.next();
                if (b.bounds().intersects(en.bounds())) {
                    it.remove();
                    b.y = -9999; // mark for removal
                    score += 10;
                    spawnExplosion(en.x + en.size / 2, en.y + en.size / 2);
                    break;
                }
            }
        }
        bullets.removeIf(b -> b.y < -1000);
 
        // Update particles (explosion effects)
        Iterator<Particle> pIt = particles.iterator();
        while (pIt.hasNext()) {
            Particle p = pIt.next();
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.life -= dt;
            if (p.life <= 0) pIt.remove();
        }
    }
 
    private void handleInput(double dt) {
        double moveSpeed = 260;
        if (keysDown.contains(KeyCode.LEFT) || keysDown.contains(KeyCode.A)) {
            player.x -= moveSpeed * dt;
        }
        if (keysDown.contains(KeyCode.RIGHT) || keysDown.contains(KeyCode.D)) {
            player.x += moveSpeed * dt;
        }
        if (keysDown.contains(KeyCode.UP) || keysDown.contains(KeyCode.W)) {
            player.y -= moveSpeed * dt;
        }
        if (keysDown.contains(KeyCode.DOWN) || keysDown.contains(KeyCode.S)) {
            player.y += moveSpeed * dt;
        }
        player.x = clamp(player.x, 0, WIDTH - player.width);
        player.y = clamp(player.y, 0, HEIGHT - player.height);
 
        shootCooldown -= dt;
        if (keysDown.contains(KeyCode.SPACE) && shootCooldown <= 0) {
            bullets.add(new Bullet(player.x + player.width / 2 - 3, player.y - 10));
            shootCooldown = 0.22;
        }
    }
 
    /**
     * Lays out a fresh grid of stationary enemies. Each wave adds one extra
     * row so the game gradually gets busier.
     */
    private void spawnWave() {
        wave++;
        int cols = 6;
        int rows = Math.min(6, 2 + wave / 2);
        double size = 34;
        double gapX = 14, gapY = 16;
        double totalWidth = cols * size + (cols - 1) * gapX;
        double startX = (WIDTH - totalWidth) / 2.0;
        double startY = 50;
 
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double x = startX + c * (size + gapX);
                double y = startY + r * (size + gapY);
                enemies.add(new Enemy(x, y, size));
            }
        }
    }
 
    private void spawnExplosion(double cx, double cy) {
        int count = 14;
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double speed = 60 + random.nextDouble() * 120;
            Particle p = new Particle(
                    cx, cy,
                    Math.cos(angle) * speed,
                    Math.sin(angle) * speed,
                    0.5 + random.nextDouble() * 0.3
            );
            particles.add(p);
        }
    }
 
    private void render() {
        // Background
        gc.setFill(Color.rgb(8, 8, 20));
        gc.fillRect(0, 0, WIDTH, HEIGHT);
 
        // Player
        drawPlayer();
 
        // Bullets
        gc.setFill(Color.YELLOW);
        for (Bullet b : bullets) {
            gc.fillRect(b.x, b.y, b.width, b.height);
        }
 
        // Enemies
        gc.setFill(Color.CRIMSON);
        for (Enemy en : enemies) {
            gc.fillOval(en.x, en.y, en.size, en.size);
            gc.setFill(Color.rgb(255, 120, 120));
            gc.fillOval(en.x + en.size * 0.25, en.y + en.size * 0.25, en.size * 0.3, en.size * 0.3);
            gc.setFill(Color.CRIMSON);
        }
 
        // Particles
        for (Particle p : particles) {
            double alpha = Math.max(0, p.life / p.maxLife);
            gc.setFill(Color.rgb(255, 200, 60, alpha));
            gc.fillOval(p.x, p.y, 4, 4);
        }
 
        // HUD
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font(18));
        gc.fillText("Score: " + score, 12, 24);
        gc.fillText("Wave: " + wave, WIDTH - 90, 24);
    }
 
    private void drawPlayer() {
        double x = player.x, y = player.y, w = player.width, h = player.height;
        gc.setFill(Color.DEEPSKYBLUE);
        // Triangle-ish ship
        double[] xs = {x + w / 2, x, x + w};
        double[] ys = {y, y + h, y + h};
        gc.fillPolygon(xs, ys, 3);
        gc.setFill(Color.LIGHTBLUE);
        gc.fillRect(x + w / 2 - 3, y + h - 12, 6, 12);
    }
 
    private double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }
 
    // ---- Simple entity classes ----
 
    private static class Player {
        double x, y;
        final double width = 40, height = 36;
 
        Player(double x, double y) {
            this.x = x;
            this.y = y;
        }
 
        Rectangle2D bounds() {
            return new Rectangle2D(x + 6, y + 6, width - 12, height - 12);
        }
    }
 
    private static class Bullet {
        double x, y;
        final double width = 6, height = 14;
        final double speed = 480;
 
        Bullet(double x, double y) {
            this.x = x;
            this.y = y;
        }
 
        Rectangle2D bounds() {
            return new Rectangle2D(x, y, width, height);
        }
    }
 
    private static class Enemy {
        double x, y, size;
 
        Enemy(double x, double y, double size) {
            this.x = x;
            this.y = y;
            this.size = size;
        }
 
        Rectangle2D bounds() {
            return new Rectangle2D(x, y, size, size);
        }
    }
 
    private static class Particle {
        double x, y, vx, vy, life, maxLife;
 
        Particle(double x, double y, double vx, double vy, double life) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = life;
            this.maxLife = life;
        }
    }
 
    public static void main(String[] args) {
        launch(args);
    }
}