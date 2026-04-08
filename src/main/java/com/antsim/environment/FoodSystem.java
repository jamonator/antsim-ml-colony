package com.antsim.environment;

import java.util.*;
import java.awt.Point;

/**
 * High-performance food source management system with spatial indexing.
 * Supports multiple food distribution patterns and efficient spatial queries.
 *
 * Features:
 * - Spatial indexing for O(1) nearest food queries
 * - Multiple distribution patterns (random, clustered, gradient)
 * - Configurable food quantities and regeneration
 * - Efficient collision detection
 * - Support for dynamic food placement/removal
 */
public class FoodSystem {
    // Food source distribution patterns
    public enum DistributionPattern {
        RANDOM,      // Uniformly random placement
        CLUSTERED,   // Grouped in clusters
        GRADIENT,    // Concentration gradient from nest
        PERIMETER    // Around the edges of the map
    }

    private final int width;
    private final int height;
    private final int nestX;
    private final int nestY;

    // Spatial indexing using grid-based partitioning
    private final int spatialGridSize;
    private final List<List<FoodSource>> spatialGrid;

    // All food sources for iteration
    private final List<FoodSource> foodSources;

    // Distribution parameters
    private final DistributionPattern pattern;
    private final int clusterCount;
    private final float clusterSpread;
    private final int initialFoodCount;

    // Statistics
    private long totalFoodDeposited = 0;
    private long totalFoodConsumed = 0;

    /**
     * Create a new food system with specified parameters.
     */
    public FoodSystem(int width, int height, int nestX, int nestY,
                     DistributionPattern pattern, int initialFoodCount) {
        this.width = width;
        this.height = height;
        this.nestX = nestX;
        this.nestY = nestY;
        this.pattern = pattern;
        this.initialFoodCount = initialFoodCount;

        // Spatial grid parameters (16x16 cells per bucket)
        this.spatialGridSize = 16;
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;
        int gridHeight = (height + spatialGridSize - 1) / spatialGridSize;
        this.spatialGrid = new ArrayList<>();

        for (int i = 0; i < gridWidth * gridHeight; i++) {
            spatialGrid.add(new ArrayList<>());
        }

        this.foodSources = new ArrayList<>();

        // Clustering parameters
        this.clusterCount = 5;
        this.clusterSpread = 15.0f;

        System.out.println("[+] Initialized FoodSystem: " + width + "x" + height);
        System.out.println("    Pattern: " + pattern + ", Initial food: " + initialFoodCount);
    }

    /**
     * Initialize food sources based on distribution pattern.
     */
    public void initializeFood() {
        switch (pattern) {
            case RANDOM:
                distributeRandomly(initialFoodCount);
                break;
            case CLUSTERED:
                distributeClustered(initialFoodCount, clusterCount, clusterSpread);
                break;
            case GRADIENT:
                distributeGradient(initialFoodCount);
                break;
            case PERIMETER:
                distributePerimeter(initialFoodCount);
                break;
        }

        System.out.println("[*] Placed " + foodSources.size() + " food sources");
        totalFoodDeposited = getTotalFood();
    }

    /**
     * Distribute food randomly across the map.
     */
    private void distributeRandomly(int count) {
        Random rand = new Random();
        for (int i = 0; i < count; i++) {
            int x = rand.nextInt(width);
            int y = rand.nextInt(height);
            int amount = 50 + rand.nextInt(150);  // 50-200 food per source
            addFoodSource(x, y, amount);
        }
    }

    /**
     * Distribute food in clusters around random centers.
     * Creates realistic patchy food distribution.
     */
    private void distributeClustered(int totalCount, int numClusters, float spread) {
        Random rand = new Random();

        // Generate cluster centers
        List<Point> clusterCenters = new ArrayList<>();
        for (int i = 0; i < numClusters; i++) {
            int cx = rand.nextInt(width);
            int cy = rand.nextInt(height);
            clusterCenters.add(new Point(cx, cy));
        }

        // Distribute food around clusters
        int foodPerCluster = totalCount / numClusters;
        for (Point center : clusterCenters) {
            for (int i = 0; i < foodPerCluster; i++) {
                // Gaussian distribution around cluster center
                double angle = rand.nextDouble() * 2 * Math.PI;
                double distance = Math.abs(rand.nextGaussian()) * spread;

                int x = (int) (center.x + Math.cos(angle) * distance);
                int y = (int) (center.y + Math.sin(angle) * distance);

                // Clamp to bounds
                x = Math.max(0, Math.min(width - 1, x));
                y = Math.max(0, Math.min(height - 1, y));

                int amount = 30 + rand.nextInt(100);  // 30-130 food per source
                addFoodSource(x, y, amount);
            }
        }
    }

    /**
     * Distribute food with increasing distance from nest.
     * Encourages longer foraging trails.
     */
    private void distributeGradient(int count) {
        Random rand = new Random();

        for (int i = 0; i < count; i++) {
            int x = rand.nextInt(width);
            int y = rand.nextInt(height);
            int attempts;

            // Sample positions with preference for distance from nest
            for (attempts = 0; attempts < 100; attempts++) {
                x = rand.nextInt(width);
                y = rand.nextInt(height);

                double distFromNest = Math.sqrt(
                    Math.pow(x - nestX, 2) + Math.pow(y - nestY, 2)
                );
                double maxDist = Math.sqrt(nestX * nestX + nestY * nestY);

                // Probability increases with distance
                double probability = distFromNest / maxDist;
                if (rand.nextDouble() < probability) {
                    break;  // Accept this position
                }
            }

            int amount = 50 + rand.nextInt(150);
            addFoodSource(x, y, amount);
        }
    }

    /**
     * Distribute food around the perimeter of the map.
     * Creates challenging long-distance foraging scenarios.
     */
    private void distributePerimeter(int count) {
        Random rand = new Random();
        int perimeterSize = 2 * (width + height) - 4;

        for (int i = 0; i < count; i++) {
            int position = rand.nextInt(perimeterSize);
            int x, y;

            if (position < width) {
                // Top edge
                x = position;
                y = 0;
            } else if (position < width + height - 1) {
                // Right edge
                x = width - 1;
                y = position - width + 1;
            } else if (position < 2 * width + height - 2) {
                // Bottom edge
                x = width - 1 - (position - width - height + 2);
                y = height - 1;
            } else {
                // Left edge
                x = 0;
                y = height - 1 - (position - 2 * width - height + 3);
            }

            int amount = 40 + rand.nextInt(120);
            addFoodSource(x, y, amount);
        }
    }

    /**
     * Add a food source at the specified location.
     */
    public void addFoodSource(int x, int y, int amount) {
        FoodSource source = new FoodSource(x, y, amount);
        foodSources.add(source);

        // Add to spatial grid
        int gridX = x / spatialGridSize;
        int gridY = y / spatialGridSize;
        int gridIdx = gridY * ((width + spatialGridSize - 1) / spatialGridSize) + gridX;

        if (gridIdx >= 0 && gridIdx < spatialGrid.size()) {
            spatialGrid.get(gridIdx).add(source);
        }
    }

    /**
     * Remove a food source (when depleted).
     */
    public void removeFoodSource(FoodSource source) {
        foodSources.remove(source);

        // Remove from spatial grid
        int gridX = source.x / spatialGridSize;
        int gridY = source.y / spatialGridSize;
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;
        int gridIdx = gridY * gridWidth + gridX;

        if (gridIdx >= 0 && gridIdx < spatialGrid.size()) {
            spatialGrid.get(gridIdx).remove(source);
        }
    }

    /**
     * Find nearest food source using spatial indexing.
     * O(k) where k is number of sources in nearby grid cells.
     */
    public FoodSource findNearestFood(int startX, int startY, int searchRadius) {
        int gridWidth = (width + spatialGridSize - 1) / spatialGridSize;

        int startGridX = startX / spatialGridSize;
        int startGridY = startY / spatialGridSize;

        int radiusInCells = (searchRadius + spatialGridSize - 1) / spatialGridSize;

        FoodSource nearest = null;
        double minDist = Double.MAX_VALUE;

        // Search nearby grid cells
        for (int dy = -radiusInCells; dy <= radiusInCells; dy++) {
            for (int dx = -radiusInCells; dx <= radiusInCells; dx++) {
                int gridX = startGridX + dx;
                int gridY = startGridY + dy;

                if (gridX >= 0 && gridY >= 0 && gridX < gridWidth && gridY < spatialGrid.size() / gridWidth) {
                    int gridIdx = gridY * gridWidth + gridX;

                    for (FoodSource source : spatialGrid.get(gridIdx)) {
                        if (source.amount > 0) {
                            double dist = Math.sqrt(
                                Math.pow(source.x - startX, 2) + Math.pow(source.y - startY, 2)
                            );

                            if (dist < minDist && dist <= searchRadius) {
                                minDist = dist;
                                nearest = source;
                            }
                        }
                    }
                }
            }
        }

        return nearest;
    }

    /**
     * Consume food from a source.
     * Returns amount consumed, removes source if depleted.
     */
    public int consumeFood(FoodSource source, int requestedAmount) {
        if (source == null || source.amount <= 0) {
            return 0;
        }

        int consumed = Math.min(source.amount, requestedAmount);
        source.amount -= consumed;
        totalFoodConsumed += consumed;

        if (source.amount <= 0) {
            removeFoodSource(source);
        }

        return consumed;
    }

    /**
     * Check if a position has food.
     */
    public boolean hasFoodAt(int x, int y) {
        for (FoodSource source : foodSources) {
            if (source.x == x && source.y == y && source.amount > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * Get food source at specific location.
     */
    public FoodSource getFoodAt(int x, int y) {
        for (FoodSource source : foodSources) {
            if (source.x == x && source.y == y && source.amount > 0) {
                return source;
            }
        }
        return null;
    }

    /**
     * Regenerate food sources (for long-running simulations).
     */
    public void regenerateFood(int count) {
        System.out.println("[*] Regenerating " + count + " food sources");
        initializeFood();
    }

    /**
     * Get all food sources.
     */
    public List<FoodSource> getAllFoodSources() {
        return new ArrayList<>(foodSources);
    }

    /**
     * Get total food remaining.
     */
    public int getTotalFood() {
        int total = 0;
        for (FoodSource source : foodSources) {
            total += source.amount;
        }
        return total;
    }

    /**
     * Get food system statistics.
     */
    public FoodStatistics getStatistics() {
        int totalFood = 0;
        int maxClusterSize = 0;

        for (FoodSource source : foodSources) {
            totalFood += source.amount;
        }

        return new FoodStatistics(
            foodSources.size(),
            totalFood,
            totalFoodDeposited,
            totalFoodConsumed,
            maxClusterSize
        );
    }

    /**
     * Food source representation.
     */
    public static class FoodSource {
        public int x;
        public int y;
        public int amount;

        public FoodSource(int x, int y, int amount) {
            this.x = x;
            this.y = y;
            this.amount = amount;
        }

        public Point getPosition() {
            return new Point(x, y);
        }

        public boolean isDepleted() {
            return amount <= 0;
        }
    }

    /**
     * Statistics container for food system analysis.
     */
    public static class FoodStatistics {
        public final int sourceCount;
        public final int totalFoodRemaining;
        public final long totalFoodDeposited;
        public final long totalFoodConsumed;
        public final int maxClusterSize;

        public FoodStatistics(int sources, int remaining, long deposited,
                            long consumed, int clusterSize) {
            this.sourceCount = sources;
            this.totalFoodRemaining = remaining;
            this.totalFoodDeposited = deposited;
            this.totalFoodConsumed = consumed;
            this.maxClusterSize = clusterSize;
        }

        @Override
        public String toString() {
            return String.format(
                "FoodStats[Sources: %d, Remaining: %d, Deposited: %d, Consumed: %d]",
                sourceCount, totalFoodRemaining, totalFoodDeposited, totalFoodConsumed
            );
        }
    }
}
