package application;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Main extends Application {

    private Pane root;
    private Rectangle player;
    private List<Circle> bullets = new ArrayList<>();
    private List<Rectangle> enemies = new ArrayList<>();
    private Random random = new Random();
    private int score = 0;

    @Override
    public void start(Stage primaryStage) {
        root = new Pane();

        player = new Rectangle(40, 20);
        player.setFill(Color.BLUE);
        player.setX(200);
        player.setY(500);
        root.getChildren().add(player);

        Scene scene = new Scene(root, 400, 600);
        scene.setOnKeyPressed(this::handleKeyPress);
        primaryStage.setScene(scene);
        primaryStage.setTitle("Space Shooter");
        primaryStage.show();

        startGameLoop();
    }

    private void handleKeyPress(KeyEvent event) {
        if (event.getCode() == KeyCode.LEFT && player.getX() > 0) {
            player.setX(player.getX() - 10);
        } else if (event.getCode() == KeyCode.RIGHT && player.getX() < 360) {
            player.setX(player.getX() + 10);
        } else if (event.getCode() == KeyCode.SPACE) {
            shoot();
        }
    }

    private void shoot() {
        Circle bullet = new Circle(5, Color.RED);
        bullet.setCenterX(player.getX() + player.getWidth() / 2);
        bullet.setCenterY(player.getY());
        bullets.add(bullet);
        root.getChildren().add(bullet);
    }

    private void startGameLoop() {
        AnimationTimer gameLoop = new AnimationTimer() {
            @Override
            public void handle(long now) {
                update();
            }
        };
        gameLoop.start();
    }

    private void update() {
        updateBullets();
        spawnEnemies();
        checkCollisions();
    }

    private void updateBullets() {
        List<Circle> bulletsToRemove = new ArrayList<>();
        for (Circle bullet : bullets) {
            bullet.setCenterY(bullet.getCenterY() - 10);
            if (bullet.getCenterY() < 0) {
                bulletsToRemove.add(bullet);
            }
        }
        bullets.removeAll(bulletsToRemove);
        root.getChildren().removeAll(bulletsToRemove);
    }

    private void spawnEnemies() {
        if (random.nextInt(100) < 3) { // Adjust spawn rate here
            Rectangle enemy = new Rectangle(40, 20, Color.GREEN);
            enemy.setX(random.nextInt(360));
            enemy.setY(0);
            enemies.add(enemy);
            root.getChildren().add(enemy);
        }
        
        List<Rectangle> enemiesToRemove = new ArrayList<>();
        for (Rectangle enemy : enemies) {
            enemy.setY(enemy.getY() + 5); // Move enemy down
            if (enemy.getY() > 600) {
                enemiesToRemove.add(enemy);
            }
        }
        enemies.removeAll(enemiesToRemove);
        root.getChildren().removeAll(enemiesToRemove);
    }

    private void checkCollisions() {
        List<Circle> bulletsToRemove = new ArrayList<>();
        List<Rectangle> enemiesToRemove = new ArrayList<>();

        for (Circle bullet : bullets) {
            for (Rectangle enemy : enemies) {
                if (bullet.getBoundsInParent().intersects(enemy.getBoundsInParent())) {
                    bulletsToRemove.add(bullet);
                    enemiesToRemove.add(enemy);
                    score += 10;
                }
            }
        }
        bullets.removeAll(bulletsToRemove);
        enemies.removeAll(enemiesToRemove);
        root.getChildren().removeAll(bulletsToRemove);
        root.getChildren().removeAll(enemiesToRemove);
    }

    public static void main(String[] args) {
        launch(args);
    }
}