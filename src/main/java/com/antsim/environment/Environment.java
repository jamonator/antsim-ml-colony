package com.antsim.environment;

import java.util.*;
import java.awt.Point;

/**
 * Environmental substrate management system combining pheromones, food, and obstacles.
 * Provides unified interface for environmental state and collision detection.
 *
 * This is the main environmental system that enables emergent ant behavior through:
 * - Dual-pheromone grid for stigmergic communication
 * - Food distribution with spatial indexing
 * - Obstacle and nest placement with collision detection
 * - Environmental state persistence
 * - Parameter tuning for emergence identification
 */
public class Environment {
    // Environmental dimensions
    private final int width;
    private final int height;

    // Core environmental components
    private final PheromoneGrid pheromoneGrid;
    private final FoodSystem foodSystem;
    private final ObstacleSystem obstacleSystem;
    private final Nest nest;

    // Tile types for backward compatibility
    private final TileType[] tiles;

    // Performance parameters
    private final float timestep;
    private long updateCount = 0;

    // State management
    private boolean initialized = false;

    /**
     * Create environment with specified dimensions.
     */
    public Environment(int width, int height, int nestX, int nestY) {
        this.width = width;
        this.height = height;

        // Initialize pheromone grid with research-backed parameters
        this.pheromoneGrid = new PheromoneGrid(width, height, 0.15f, 0.02f, 10.0f);

        // Initialize food system with clustered distribution
        this.foodSystem = new FoodSystem(width, height, nestX, nestY,
                                        FoodSystem.DistributionPattern.CLUSTERED, 40);

        // Initialize obstacle system
        this.obstacleSystem = new ObstacleSystem(width, height);

        // Initialize nest
        this.nest = new Nest(nestX, nestY, 15, 15);

        // Initialize tiles for backward compatibility (1D array)
        this.tiles = new TileType[width * height];
        Arrays.fill(tiles, TileType.DIRT);

        // Set nest area as tunnel
        setNestArea(nestX, nestY, 15, 15);

        this.timestep = 0.05f;  // 50ms timestep

        System.out.println("[+] Initialized Environment: " + width + "x" + height);
    }

    /**
     * Initialize all environmental systems.
     */
    public void initialize() {
        if (initialized) return;

        // Generate obstacles
        obstacleSystem.generateRandomObstacles(8, 10, 25);

        // Initialize food
        foodSystem.initializeFood();

        initialized = true;
        System.out.println("[*] Environment initialization complete");
    }

    /**
     * Update all environmental systems.
     */
    public void update() {
        updateCount++;

        // Update pheromone dynamics
        pheromoneGrid.update();

        // Periodic food regeneration (every 1000 ticks)
        if (updateCount % 1000 == 0) {
            int foodCount = foodSystem.getAllFoodSources().size();
            if (foodCount < 20) {
                foodSystem.regenerateFood(15);
                System.out.println("[*] Food regenerated: " + updateCount);
            }
        }

        // Log statistics every 500 ticks
        if (updateCount % 500 == 0) {
            logStatistics();
        }
    }

    /**
     * Set nest area as tunnel tiles.
     */
    private void setNestArea(int centerX, int centerY, int nestWidth, int nestHeight) {
        int halfW = nestWidth / 2;
        int halfH = nestHeight / 2;

        for (int dx = -halfW; dx <= halfW; dx++) {
            for (int dy = -halfH; dy <= halfH; dy++) {
                int x = centerX + dx;
                int y = centerY + dy;

                if (isValidPosition(x, y)) {
                    setTileType(x, y, TileType.TUNNEL);
                }
            }
        }
    }

    // ===== Pheromone Interface =====

    public void depositPheromone(int x, int y, PheromoneGrid.PheromoneType type, float amount) {
        pheromoneGrid.deposit(x, y, type, amount);
    }

    public float getPheromoneConcentration(int x, int y, PheromoneGrid.PheromoneType type) {
        return pheromoneGrid.getConcentration(x, y, type);
    }

    public float[] getPheromoneGradient(int x, int y, PheromoneGrid.PheromoneType type) {
        return pheromoneGrid.getGradient(x, y, type);
    }

    public int[] getStrongestPheromoneNeighbor(int x, int y, PheromoneGrid.PheromoneType type) {
        return pheromoneGrid.getStrongestNeighbor(x, y, type);
    }

    // ===== Food Interface =====

    public FoodSystem.FoodSource findNearestFood(int x, int y, int searchRadius) {
        return foodSystem.findNearestFood(x, y, searchRadius);
    }

    public int consumeFood(FoodSystem.FoodSource source, int amount) {
        return foodSystem.consumeFood(source, amount);
    }

    public boolean hasFoodAt(int x, int y) {
        return foodSystem.hasFoodAt(x, y);
    }

    public FoodSystem.FoodSource getFoodAt(int x, int y) {
        return foodSystem.getFoodAt(x, y);
    }

    // ===== Obstacle Interface =====

    public boolean hasObstacleAt(int x, int y) {
        return obstacleSystem.hasObstacleAt(x, y);
    }

    public ObstacleSystem.Obstacle getObstacleAt(int x, int y) {
        return obstacleSystem.getObstacleAt(x, y);
    }

    public void addObstacle(int x, int y, int width, int height, ObstacleSystem.ObstacleType type) {
        obstacleSystem.addObstacle(x, y, width, height, type);
    }

    // ===== Collision Detection =====

    /**
     * Check if position is valid for ant movement.
     * Considers boundaries, obstacles, and tile types.
     */
    public boolean isValidMove(int x, int y) {
        if (!isValidPosition(x, y)) {
            return false;
        }

        // Check obstacles
        if (hasObstacleAt(x, y)) {
            return false;
        }

        // Check tile type
        TileType type = getTileType(x, y);
        return type == TileType.TUNNEL || type == TileType.FOOD;
    }

    /**
     * Check if position is within world bounds.
     */
    public boolean isValidPosition(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    /**
     * Check if position is within nest boundaries.
     */
    public boolean isWithinNest(int x, int y) {
        return nest.isWithinNest(x, y);
    }

    // ===== Tile Interface (Backward Compatibility) =====

    public TileType getTileType(int x, int y) {
        if (!isValidPosition(x, y)) {
            return TileType.DIRT;
        }
        return tiles[y * width + x];
    }

    public void setTileType(int x, int y, TileType type) {
        if (isValidPosition(x, y)) {
            tiles[y * width + x] = type;
        }
    }

    /**
     * Dig tunnel at specified position.
     */
    public void digTunnel(int x, int y) {
        if (isValidPosition(x, y) && getTileType(x, y) == TileType.DIRT) {
            setTileType(x, y, TileType.TUNNEL);
        }
    }

    // ===== Nest Interface =====

    public Nest getNest() {
        return nest;
    }

    public int getNestX() {
        return nest.getCenterX();
    }

    public int getNestY() {
        return nest.getCenterY();
    }

    // ===== State Management =====

    /**
     * Save environmental state to string for persistence.
     */
    public String saveState() {
        StringBuilder state = new StringBuilder();

        state.append("Environment:").append(width).append("x").append(height).append("\n");
        state.append("UpdateCount:").append(updateCount).append("\n");

        // Save tiles
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (getTileType(x, y) != TileType.DIRT) {
                    state.append("T:").append(x).append(",").append(y)
                         .append("=").append(getTileType(x, y)).append("\n");
                }
            }
        }

        return state.toString();
    }

    /**
     * Load environmental state from string.
     */
    public void loadState(String state) {
        // Implementation would parse saved state
        System.out.println("[*] State loading not fully implemented");
    }

    /**
     * Clear all pheromones.
     */
    public void clearPheromones() {
        pheromoneGrid.clear();
    }

    /**
     * Reset environment to initial state.
     */
    public void reset() {
        clearPheromones();
        Arrays.fill(tiles, TileType.DIRT);
        setNestArea(getNestX(), getNestY(), 15, 15);
        foodSystem.initializeFood();
        obstacleSystem.clear();
        obstacleSystem.generateRandomObstacles(8, 10, 25);
        updateCount = 0;

        System.out.println("[*] Environment reset");
    }

    // ===== Statistics and Monitoring =====

    public void logStatistics() {
        PheromoneGrid.PheromoneStatistics pheromoneStats = pheromoneGrid.getStatistics();
        FoodSystem.FoodStatistics foodStats = foodSystem.getStatistics();

        System.out.println("=== Environment Statistics (Tick " + updateCount + ") ===");
        System.out.println("Pheromones: " + pheromoneStats);
        System.out.println("Food: " + foodStats);
        System.out.println("Obstacles: " + obstacleSystem.getObstacleCount());
        System.out.println("Nest position: (" + getNestX() + ", " + getNestY() + ")");
    }

    /**
     * Get comprehensive environment statistics.
     */
    public EnvironmentStatistics getStatistics() {
        return new EnvironmentStatistics(
            updateCount,
            pheromoneGrid.getStatistics(),
            foodSystem.getStatistics(),
            obstacleSystem.getObstacleCount(),
            width,
            height
        );
    }

    // Getters
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public PheromoneGrid getPheromoneGrid() { return pheromoneGrid; }
    public FoodSystem getFoodSystem() { return foodSystem; }
    public ObstacleSystem getObstacleSystem() { return obstacleSystem; }
    public long getUpdateCount() { return updateCount; }

    /**
     * Tile type enum for backward compatibility.
     */
    public enum TileType {
        DIRT, TUNNEL, FOOD
    }

    /**
     * Comprehensive environment statistics.
     */
    public static class EnvironmentStatistics {
        public final long updateCount;
        public final PheromoneGrid.PheromoneStatistics pheromoneStats;
        public final FoodSystem.FoodStatistics foodStats;
        public final int obstacleCount;
        public final int width;
        public final int height;

        public EnvironmentStatistics(long updates, PheromoneGrid.PheromoneStatistics pheromone,
                                    FoodSystem.FoodStatistics food, int obstacles,
                                    int w, int h) {
            this.updateCount = updates;
            this.pheromoneStats = pheromone;
            this.foodStats = food;
            this.obstacleCount = obstacles;
            this.width = w;
            this.height = h;
        }

        @Override
        public String toString() {
            return String.format(
                "EnvStats[Updates: %d, %s, %s, Obstacles: %d, Size: %dx%d]",
                updateCount, pheromoneStats, foodStats, obstacleCount, width, height
            );
        }
    }
}
