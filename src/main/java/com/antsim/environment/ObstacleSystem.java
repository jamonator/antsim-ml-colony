package com.antsim.environment;

import java.util.*;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * Obstacle management system with spatial indexing and collision detection.
 * Supports various obstacle types and efficient spatial queries.
 */
public class ObstacleSystem {
    // Obstacle types
    public enum ObstacleType {
        ROCK,       // Natural rock formation
        WALL,       // Artificial wall
        WATER,      // Water barrier
        BRANCH      // Branched obstacle
    }

    private final int width;
    private final int height;

    // Spatial indexing using uniform grid
    private final int spatialGridSize;
    private final List<List<Obstacle>> spatialGrid;

    // All obstacles for iteration
    private final List<Obstacle> obstacles;

    /**
     * Create obstacle system with specified dimensions.
     */
    public ObstacleSystem(int width, int height) {
        this.width = width;
        this.height = height;

        // Spatial grid parameters
        this.spatialGridSize = 16;
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;
        int gridHeight = (height + spatialGridSize - 1) / spatialGridSize;
        this.spatialGrid = new ArrayList<>();

        for (int i = 0; i < gridWidth * gridHeight; i++) {
            spatialGrid.add(new ArrayList<>());
        }

        this.obstacles = new ArrayList<>();

        System.out.println("[+] Initialized ObstacleSystem: " + width + "x" + height);
    }

    /**
     * Add an obstacle to the system.
     */
    public void addObstacle(int x, int y, int w, int h, ObstacleType type) {
        Obstacle obstacle = new Obstacle(x, y, w, h, type);
        obstacles.add(obstacle);

        // Add to spatial grid
        updateSpatialGrid(obstacle);
    }

    /**
     * Update spatial grid for an obstacle.
     */
    private void updateSpatialGrid(Obstacle obstacle) {
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;

        int startGridX = obstacle.x / spatialGridSize;
        int startGridY = obstacle.y / spatialGridSize;
        int endGridX = (obstacle.x + obstacle.width - 1) / spatialGridSize;
        int endGridY = (obstacle.y + obstacle.height - 1) / spatialGridSize;

        for (int gy = startGridY; gy <= endGridY; gy++) {
            for (int gx = startGridX; gx <= endGridX; gx++) {
                int gridIdx = gy * gridWidth + gx;
                if (gridIdx >= 0 && gridIdx < spatialGrid.size()) {
                    spatialGrid.get(gridIdx).add(obstacle);
                }
            }
        }
    }

    /**
     * Generate random obstacles.
     */
    public void generateRandomObstacles(int count, int minSize, int maxSize) {
        Random rand = new Random();

        for (int i = 0; i < count; i++) {
            int w = minSize + rand.nextInt(maxSize - minSize);
            int h = minSize + rand.nextInt(maxSize - minSize);
            int x = rand.nextInt(width - w);
            int y = rand.nextInt(height - h);

            ObstacleType type = ObstacleType.values()[
                rand.nextInt(ObstacleType.values().length)
            ];

            addObstacle(x, y, w, h, type);
        }

        System.out.println("[*] Generated " + count + " random obstacles");
    }

    /**
     * Check if position has an obstacle.
     */
    public boolean hasObstacleAt(int x, int y) {
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;
        int gridX = x / spatialGridSize;
        int gridY = y / spatialGridSize;
        int gridIdx = gridY * gridWidth + gridX;

        if (gridIdx >= 0 && gridIdx < spatialGrid.size()) {
            for (Obstacle obstacle : spatialGrid.get(gridIdx)) {
                if (obstacle.contains(x, y)) {
                    return true;
                }
            }
        }

        return false;
    }

    /**
     * Get obstacle at specific position.
     */
    public Obstacle getObstacleAt(int x, int y) {
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;
        int gridX = x / spatialGridSize;
        int gridY = y / spatialGridSize;
        int gridIdx = gridY * gridWidth + gridX;

        if (gridIdx >= 0 && gridIdx < spatialGrid.size()) {
            for (Obstacle obstacle : spatialGrid.get(gridIdx)) {
                if (obstacle.contains(x, y)) {
                    return obstacle;
                }
            }
        }

        return null;
    }

    /**
     * Get all obstacles.
     */
    public List<Obstacle> getAllObstacles() {
        return new ArrayList<>(obstacles);
    }

    /**
     * Get obstacle count.
     */
    public int getObstacleCount() {
        return obstacles.size();
    }

    /**
     * Clear all obstacles.
     */
    public void clear() {
        obstacles.clear();
        for (List<Obstacle> cell : spatialGrid) {
            cell.clear();
        }
    }

    /**
     * Obstacle representation.
     */
    public static class Obstacle {
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final ObstacleType type;

        public Obstacle(int x, int y, int width, int height, ObstacleType type) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.type = type;
        }

        /**
         * Check if obstacle contains point.
         */
        public boolean contains(int px, int py) {
            return px >= x && px < x + width &&
                   py >= y && py < y + height;
        }

        /**
         * Get bounding rectangle.
         */
        public Rectangle getBounds() {
            return new Rectangle(x, y, width, height);
        }

        /**
         * Get center point.
         */
        public Point getCenter() {
            return new Point(x + width / 2, y + height / 2);
        }
    }
}
