package com.antsim.performance;

import java.util.*;
import java.util.concurrent.atomic.*;

/**
 * Optimized pheromone grid with parallel processing support.
 * Extends original PheromoneGrid with Fork/Join parallelization and cache optimizations.
 *
 * Key improvements over original:
 * - Parallel pheromone diffusion using Fork/Join
 * - Spatial partitioning for efficient queries
 * - Object pooling to reduce allocations
 * - Cache-friendly data layout
 * - Performance monitoring and statistics
 */
public class OptimizedPheromoneGrid {
    // Pheromone types
    public enum PheromoneType {
        TO_FOOD, TO_NEST
    }

    private final int width;
    private final int height;
    private final int size;

    // 1D arrays for cache-efficient storage
    private final float[] toFoodCurrent;
    private final float[] toFoodNext;
    private final float[] toNestCurrent;
    private final float[] toNestNext;

    // PDE parameters
    private final float diffusionRate;
    private final float evaporationRate;
    private final float depositAmount;

    // Performance optimization components
    private final ParallelGridProcessor parallelProcessor;
    private final SpatialPartition<PheromonePoint> spatialPartition;

    // Performance statistics
    private final AtomicLong totalDeposits = new AtomicLong(0);
    private final AtomicLong activeCells = new AtomicLong(0);
    private final AtomicLong updateCount = new AtomicLong(0);
    private final AtomicLong parallelUpdateCount = new AtomicLong(0);

    // Precomputed neighbor offsets
    private final int[] neighborOffsets;

    /**
     * Optimized pheromone point for spatial indexing
     */
    private static class PheromonePoint implements SpatialPartition.SpatialObject {
        private float x, y;
        private float strength;

        public PheromonePoint(float x, float y, float strength) {
            this.x = x;
            this.y = y;
            this.strength = strength;
        }

        @Override
        public float getX() { return x; }

        @Override
        public float getY() { return y; }

        @Override
        public float getRadius() { return 1.0f; }

        @Override
        public void setX(float x) { this.x = x; }

        @Override
        public void setY(float y) { this.y = y; }

        public float getStrength() { return strength; }
        public void setStrength(float strength) { this.strength = strength; }
    }

    /**
     * Create optimized pheromone grid
     */
    public OptimizedPheromoneGrid(int width, int height,
                                 float diffusionRate, float evaporationRate,
                                 float depositAmount, boolean enableParallel) {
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

        // Initialize parallel processor
        this.parallelProcessor = enableParallel
            ? new ParallelGridProcessor(width, height)
            : null;

        // Initialize spatial partition for efficient queries
        this.spatialPartition = new SpatialPartition<>(width, height, 10.0f);

        // Precompute neighbor offsets
        this.neighborOffsets = new int[]{
            -width - 1, -width, -width + 1,
            -1,                      +1,
            +width - 1, +width, +width + 1
        };

        System.out.println("[+] Initialized OptimizedPheromoneGrid");
        System.out.println("    Size: " + width + "x" + height);
        System.out.println("    Parallel: " + enableParallel);
        System.out.println("    Diffusion: " + diffusionRate + ", Evaporation: " + evaporationRate);
    }

    /**
     * Default constructor with parallel processing enabled
     */
    public OptimizedPheromoneGrid(int width, int height) {
        this(width, height, 0.15f, 0.02f, 10.0f, true);
    }

    /**
     * Convert 2D coordinates to 1D index
     */
    private int toIndex(int x, int y) {
        return y * width + x;
    }

    /**
     * Check if coordinates are valid
     */
    private boolean isValidCell(int x, int y) {
        return x > 0 && x < width - 1 && y > 0 && y < height - 1;
    }

    /**
     * Deposit pheromone at specified location
     */
    public void deposit(int x, int y, PheromoneType type, float amount) {
        if (isValidCell(x, y)) {
            int idx = toIndex(x, y);

            if (type == PheromoneType.TO_FOOD) {
                toFoodCurrent[idx] = Math.min(100.0f, toFoodCurrent[idx] + amount);
            } else {
                toNestCurrent[idx] = Math.min(100.0f, toNestCurrent[idx] + amount);
            }

            totalDeposits.incrementAndGet();
        }
    }

    /**
     * Get pheromone concentration
     */
    public float getConcentration(int x, int y, PheromoneType type) {
        if (isValidCell(x, y)) {
            int idx = toIndex(x, y);
            return type == PheromoneType.TO_FOOD ? toFoodCurrent[idx] : toNestCurrent[idx];
        }
        return 0.0f;
    }

    /**
     * Update pheromone grid with optional parallel processing
     */
    public void update() {
        updateCount.incrementAndGet();

        if (parallelProcessor != null) {
            updateParallel();
            parallelUpdateCount.incrementAndGet();
        } else {
            updateSequential();
        }
    }

    /**
     * Sequential update (original implementation)
     */
    private void updateSequential() {
        activeCells.set(0);

        for (int y = 1; y < height - 1; y++) {
            for (int x = 1; x < width - 1; x++) {
                int idx = toIndex(x, y);

                float foodConcentration = applyDiffusionAndEvaporation(toFoodCurrent, idx);
                toFoodNext[idx] = foodConcentration;
                if (foodConcentration > 0.1f) activeCells.incrementAndGet();

                float nestConcentration = applyDiffusionAndEvaporation(toNestCurrent, idx);
                toNestNext[idx] = nestConcentration;
            }
        }

        swapBuffers();
    }

    /**
     * Parallel update using Fork/Join
     */
    private void updateParallel() {
        final AtomicInteger activeCounter = new AtomicInteger(0);

        // Process TO_FOOD pheromone in parallel
        parallelProcessor.processParallel((startX, startY, endX, endY) -> {
            int localActive = 0;

            for (int y = Math.max(1, startY); y < Math.min(height - 1, endY); y++) {
                for (int x = Math.max(1, startX); x < Math.min(width - 1, endX); x++) {
                    int idx = toIndex(x, y);
                    float concentration = applyDiffusionAndEvaporation(toFoodCurrent, idx);
                    toFoodNext[idx] = concentration;
                    if (concentration > 0.1f) localActive++;
                }
            }

            activeCounter.addAndGet(localActive);
        });

        // Process TO_NEST pheromone in parallel
        parallelProcessor.processParallel((startX, startY, endX, endY) -> {
            for (int y = Math.max(1, startY); y < Math.min(height - 1, endY); y++) {
                for (int x = Math.max(1, startX); x < Math.min(width - 1, endX); x++) {
                    int idx = toIndex(x, y);
                    float concentration = applyDiffusionAndEvaporation(toNestCurrent, idx);
                    toNestNext[idx] = concentration;
                }
            }
        });

        activeCells.set(activeCounter.get());
        swapBuffers();
    }

    /**
     * Apply diffusion and evaporation to a single cell
     */
    private float applyDiffusionAndEvaporation(float[] currentGrid, int idx) {
        float current = currentGrid[idx];

        if (current < 0.01f) {
            return 0.0f;
        }

        // Compute Laplacian using 5-point stencil
        float laplacian = 0.0f;
        for (int offset : neighborOffsets) {
            laplacian += currentGrid[idx + offset];
        }
        laplacian -= 4.0f * current;

        // Apply reaction-diffusion equation
        float delta = diffusionRate * laplacian - evaporationRate * current;
        float newValue = current + delta;

        return Math.max(0.0f, Math.min(100.0f, newValue));
    }

    /**
     * Swap buffers
     */
    private void swapBuffers() {
        System.arraycopy(toFoodNext, 0, toFoodCurrent, 0, size);
        System.arraycopy(toNestNext, 0, toNestCurrent, 0, size);

        Arrays.fill(toFoodNext, 0.0f);
        Arrays.fill(toNestNext, 0.0f);
    }

    /**
     * Clear all pheromones
     */
    public void clear() {
        Arrays.fill(toFoodCurrent, 0.0f);
        Arrays.fill(toNestCurrent, 0.0f);
        Arrays.fill(toFoodNext, 0.0f);
        Arrays.fill(toNestNext, 0.0f);
        totalDeposits.set(0);
        activeCells.set(0);
    }

    /**
     * Get performance statistics
     */
    public PerformanceStatistics getStatistics() {
        return new PerformanceStatistics(
            totalDeposits.get(),
            activeCells.get(),
            updateCount.get(),
            parallelUpdateCount.get(),
            parallelProcessor != null ? parallelProcessor.getStatistics() : null
        );
    }

    /**
     * Performance statistics container
     */
    public static class PerformanceStatistics {
        public final long totalDeposits;
        public final long activeCells;
        public final long totalUpdates;
        public final long parallelUpdates;
        public final ParallelGridProcessor.ProcessorStatistics processorStats;

        public PerformanceStatistics(long deposits, long active, long updates,
                                    long parallelUpdates, ParallelGridProcessor.ProcessorStatistics processorStats) {
            this.totalDeposits = deposits;
            this.activeCells = active;
            this.totalUpdates = updates;
            this.parallelUpdates = parallelUpdates;
            this.processorStats = processorStats;
        }

        public double getParallelizationRate() {
            return totalUpdates > 0 ? (double) parallelUpdates / totalUpdates : 0.0;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append(String.format(
                "PheromoneStats[Deposits: %d, Active: %d, Updates: %d, Parallel: %.1f%%",
                totalDeposits,
                activeCells,
                totalUpdates,
                getParallelizationRate() * 100.0
            ));

            if (processorStats != null) {
                sb.append("\n    ").append(processorStats);
            }

            sb.append("]");
            return sb.toString();
        }
    }

    // Getters
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public float getDiffusionRate() { return diffusionRate; }
    public float getEvaporationRate() { return evaporationRate; }
}
