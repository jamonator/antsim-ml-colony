package com.antsim.environment;

/**
 * High-performance dual-pheromone grid system using 1D arrays for cache efficiency.
 * Implements PDE-based diffusion and evaporation for realistic ant trail formation.
 *
 * Based on research from:
 * - "Ant Behavior Simulations" - Stigmergy, emergence, and PDE modeling
 * - "Java Pixel Simulations" - 1D array optimization and cache efficiency
 *
 * Key features:
 * - Dual pheromone system: TO_FOOD and TO_NEST
 * - 1D array storage for cache-friendly linear traversal
 * - Double-buffering for deterministic updates
 * - Configurable diffusion and evaporation rates
 * - Spatial indexing for efficient neighbor queries
 * - Branched flow support for realistic trail formation
 */
public class PheromoneGrid {
    // Pheromone types for dual-pheromone system
    public enum PheromoneType {
        TO_FOOD,   // Pheromones deposited by ants returning to nest with food
        TO_NEST    // Pheromones deposited by ants exploring (faint nest scent)
    }

    // Grid dimensions
    private final int width;
    private final int height;
    private final int size;

    // 1D arrays for cache-efficient storage (current and next state for double buffering)
    private final float[] toFoodCurrent;
    private final float[] toFoodNext;
    private final float[] toNestCurrent;
    private final float[] toNestNext;

    // PDE parameters for diffusion and evaporation
    private final float diffusionRate;
    private final float evaporationRate;
    private final float depositAmount;

    // Branched flow parameters
    private final float branchProbability;
    private final float minPheromoneThreshold;

    // Spatial indexing for efficient neighbor queries
    private final int[] neighborOffsets;
    private final int[] diagonalOffsets;

    // Statistics for monitoring
    private long totalDeposits = 0;
    private long activeCells = 0;

    /**
     * Create a new pheromone grid with specified dimensions and parameters.
     *
     * @param width Grid width in cells
     * @param height Grid height in cells
     * @param diffusionRate Rate of pheromone spread (0.0-1.0)
     * @param evaporationRate Rate of pheromone decay (0.0-1.0)
     * @param depositAmount Amount of pheromone deposited per ant
     */
    public PheromoneGrid(int width, int height, float diffusionRate, float evaporationRate, float depositAmount) {
        this.width = width;
        this.height = height;
        this.size = width * height;

        this.toFoodCurrent = new float[size];
        this.toFoodNext = new float[size];
        this.toNestCurrent = new float[size];
        this.toNestNext = new float[size];

        this.diffusionRate = diffusionRate;
        this.evaporationRate = evaporationRate;
        this.depositAmount = depositAmount;

        // Branched flow parameters (configurable for experimentation)
        this.branchProbability = 0.15f;
        this.minPheromoneThreshold = 0.5f;

        // Precompute neighbor offsets for efficient access
        this.neighborOffsets = computeNeighborOffsets(false);
        this.diagonalOffsets = computeNeighborOffsets(true);

        System.out.println("[+] Initialized PheromoneGrid: " + width + "x" + height);
        System.out.println("    Diffusion: " + diffusionRate + ", Evaporation: " + evaporationRate);
    }

    /**
     * Default constructor with research-backed parameters.
     * These values are based on linear stability analysis from PDE research.
     */
    public PheromoneGrid(int width, int height) {
        this(width, height, 0.15f, 0.02f, 10.0f);
    }

    /**
     * Precompute neighbor offsets for efficient grid traversal.
     * Cache-friendly approach avoiding repeated calculations.
     */
    private int[] computeNeighborOffsets(boolean includeDiagonals) {
        if (includeDiagonals) {
            return new int[]{
                -width - 1, -width, -width + 1,  // Top-left, top, top-right
                -1,                      +1,                 // Left, right
                +width - 1, +width, +width + 1   // Bottom-left, bottom, bottom-right
            };
        } else {
            return new int[]{
                -width,      // Top
                -1,     +1,  // Left, right
                +width       // Bottom
            };
        }
    }

    /**
     * Convert 2D coordinates to 1D array index.
     * Cache-friendly mapping: index = y * width + x
     */
    private int toIndex(int x, int y) {
        return y * width + x;
    }

    /**
     * Check if coordinates are valid and not on grid boundary.
     * Boundary cells are excluded from diffusion calculations.
     */
    private boolean isValidCell(int x, int y) {
        return x > 0 && x < width - 1 && y > 0 && y < height - 1;
    }

    /**
     * Deposit pheromone at specified location.
     * Supports both discrete and continuous deposition.
     */
    public void deposit(int x, int y, PheromoneType type, float amount) {
        if (isValidCell(x, y)) {
            int idx = toIndex(x, y);

            // Branched flow: occasionally deposit in neighboring cells
            if (Math.random() < branchProbability && amount > minPheromoneThreshold) {
                // Deposit in random adjacent cell (creates trail branches)
                int offset = neighborOffsets[(int) (Math.random() * neighborOffsets.length)];
                int branchIdx = idx + offset;

                if (branchIdx >= 0 && branchIdx < size) {
                    if (type == PheromoneType.TO_FOOD) {
                        toFoodCurrent[branchIdx] += amount * 0.3f;
                    } else {
                        toNestCurrent[branchIdx] += amount * 0.3f;
                    }
                }
            }

            // Main deposit
            if (type == PheromoneType.TO_FOOD) {
                toFoodCurrent[idx] = Math.min(100.0f, toFoodCurrent[idx] + amount);
            } else {
                toNestCurrent[idx] = Math.min(100.0f, toNestCurrent[idx] + amount);
            }

            totalDeposits++;
        }
    }

    /**
     * Get pheromone concentration at specified location.
     */
    public float getConcentration(int x, int y, PheromoneType type) {
        if (isValidCell(x, y)) {
            int idx = toIndex(x, y);
            return type == PheromoneType.TO_FOOD ? toFoodCurrent[idx] : toNestCurrent[idx];
        }
        return 0.0f;
    }

    /**
     * Get gradient direction (steepest ascent) for pheromone following.
     * Returns normalized direction vector or null if no gradient.
     */
    public float[] getGradient(int x, int y, PheromoneType type) {
        if (!isValidCell(x, y)) {
            return null;
        }

        int idx = toIndex(x, y);
        float currentVal = type == PheromoneType.TO_FOOD ? toFoodCurrent[idx] : toNestCurrent[idx];

        if (currentVal < 0.1f) {
            return null;  // No significant pheromone
        }

        float gradX = 0.0f;
        float gradY = 0.0f;
        float[] grid = type == PheromoneType.TO_FOOD ? toFoodCurrent : toNestCurrent;

        // Compute gradient using central differences
        gradX += grid[idx + 1] - grid[idx - 1];      // East - West
        gradY += grid[idx + width] - grid[idx - width]; // South - North

        // Normalize
        float magnitude = (float) Math.sqrt(gradX * gradX + gradY * gradY);
        if (magnitude < 0.01f) {
            return null;
        }

        return new float[]{gradX / magnitude, gradY / magnitude};
    }

    /**
     * Find strongest pheromone direction among neighbors.
     * Used by ants for trail following.
     */
    public int[] getStrongestNeighbor(int x, int y, PheromoneType type) {
        if (!isValidCell(x, y)) {
            return null;
        }

        int bestX = x, bestY = y;
        float maxConcentration = getConcentration(x, y, type);

        for (int offset : neighborOffsets) {
            int idx = toIndex(x, y) + offset;
            int nx = x + (offset % width == 0 ? 0 : (offset > 0 ? 1 : -1));
            int ny = y + (Math.abs(offset) >= width ? (offset > 0 ? 1 : -1) : 0);

            if (isValidCell(nx, ny)) {
                float concentration = type == PheromoneType.TO_FOOD ?
                    toFoodCurrent[idx] : toNestCurrent[idx];

                if (concentration > maxConcentration) {
                    maxConcentration = concentration;
                    bestX = nx;
                    bestY = ny;
                }
            }
        }

        if (maxConcentration > getConcentration(x, y, type) + 0.1f) {
            return new int[]{bestX, bestY};
        }
        return null;
    }

    /**
     * Update pheromone grids using PDE-based diffusion and evaporation.
     * Uses double buffering for deterministic updates.
     *
     * Implements the reaction-diffusion equation:
     * ∂C/∂t = D∇²C - λC + S(x,y,t)
     *
     * Where:
     * - C is pheromone concentration
     * - D is diffusion coefficient
     * - λ is evaporation rate
     * - S is source term (ant deposition)
     */
    public void update() {
        activeCells = 0;

        // Process each cell (excluding boundaries)
        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int idx = toIndex(x, y);

                // Update TO_FOOD pheromone
                float foodConcentration = applyDiffusionAndEvaporation(
                    toFoodCurrent, idx, x, y
                );
                toFoodNext[idx] = foodConcentration;
                if (foodConcentration > 0.1f) activeCells++;

                // Update TO_NEST pheromone
                float nestConcentration = applyDiffusionAndEvaporation(
                    toNestCurrent, idx, x, y
                );
                toNestNext[idx] = nestConcentration;
            }
        }

        // Swap buffers
        swapBuffers();
    }

    /**
     * Apply diffusion and evaporation to a single cell.
     * Implements finite difference approximation of Laplacian.
     */
    private float applyDiffusionAndEvaporation(float[] currentGrid, int idx, int x, int y) {
        float current = currentGrid[idx];

        if (current < 0.01f) {
            return 0.0f;  // Skip very weak concentrations
        }

        // Compute Laplacian using 5-point stencil
        float laplacian = 0.0f;
        for (int offset : neighborOffsets) {
            laplacian += currentGrid[idx + offset];
        }
        laplacian -= 4.0f * current;  // Subtract 4*center for 5-point stencil

        // Apply reaction-diffusion equation: ∂C/∂t = D∇²C - λC
        float delta = diffusionRate * laplacian - evaporationRate * current;
        float newValue = current + delta;

        // Clamp to valid range
        return Math.max(0.0f, Math.min(100.0f, newValue));
    }

    /**
     * Swap current and next buffers (double buffering).
     */
    private void swapBuffers() {
        System.arraycopy(toFoodNext, 0, toFoodCurrent, 0, size);
        System.arraycopy(toNestNext, 0, toNestCurrent, 0, size);

        // Reset next buffers
        java.util.Arrays.fill(toFoodNext, 0.0f);
        java.util.Arrays.fill(toNestNext, 0.0f);
    }

    /**
     * Clear all pheromones from the grid.
     */
    public void clear() {
        java.util.Arrays.fill(toFoodCurrent, 0.0f);
        java.util.Arrays.fill(toNestCurrent, 0.0f);
        java.util.Arrays.fill(toFoodNext, 0.0f);
        java.util.Arrays.fill(toNestNext, 0.0f);
        totalDeposits = 0;
        activeCells = 0;
    }

    // Getters for statistics and parameters
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public float getDiffusionRate() { return diffusionRate; }
    public float getEvaporationRate() { return evaporationRate; }
    public long getTotalDeposits() { return totalDeposits; }
    public long getActiveCells() { return activeCells; }

    /**
     * Get pheromone statistics for parameter tuning.
     * Useful for identifying emergence conditions.
     */
    public PheromoneStatistics getStatistics() {
        float totalFood = 0.0f;
        float totalNest = 0.0f;
        float maxFood = 0.0f;
        float maxNest = 0.0f;

        for (int i = 0; i < size; i++) {
            totalFood += toFoodCurrent[i];
            totalNest += toNestCurrent[i];
            maxFood = Math.max(maxFood, toFoodCurrent[i]);
            maxNest = Math.max(maxNest, toNestCurrent[i]);
        }

        return new PheromoneStatistics(
            totalFood / size, totalNest / size,
            maxFood, maxNest,
            activeCells, totalDeposits
        );
    }

    /**
     * Statistics container for pheromone grid analysis.
     */
    public static class PheromoneStatistics {
        public final float averageToFood;
        public final float averageToNest;
        public final float maxToFood;
        public final float maxToNest;
        public final long activeCells;
        public final long totalDeposits;

        public PheromoneStatistics(float avgFood, float avgNest,
                                   float maxFood, float maxNest,
                                   long active, long deposits) {
            this.averageToFood = avgFood;
            this.averageToNest = avgNest;
            this.maxToFood = maxFood;
            this.maxToNest = maxNest;
            this.activeCells = active;
            this.totalDeposits = deposits;
        }

        @Override
        public String toString() {
            return String.format(
                "PheromoneStats[Food: avg=%.2f, max=%.2f | Nest: avg=%.2f, max=%.2f | Active: %d, Deposits: %d]",
                averageToFood, maxToFood, averageToNest, maxToNest, activeCells, totalDeposits
            );
        }
    }
}
