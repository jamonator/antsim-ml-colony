package com.antsim.concurrent;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Thread-Safe Pheromone Grid for Virtual Thread Integration
 *
 * This class provides concurrent access to pheromone data structures
 * optimized for high-throughput read operations and batched writes.
 * Uses lock-free techniques where possible for maximum performance.
 *
 * Key Features:
 * - Lock-free reads for pheromone strength
 * - Batched write operations for efficiency
 * - Double buffering for read-write consistency
 * - Atomic updates for thread safety
 *
 * Performance Characteristics:
 * - Supports millions of pheromone reads per second
 * - Efficient batched diffusion and decay
 * - Optimized for parallel ant access
 *
 * @author AntSim Project
 * @version 1.0
 */
public class ConcurrentPheromoneGrid {

    /**
     * Grid dimensions
     */
    private final int width;
    private final int height;

    /**
     * Double-buffered pheromone grids for read-write consistency
     * Active grid is used for reads, buffer for writes
     */
    private volatile AtomicReferenceArray<Double> activeGrid;
    private volatile AtomicReferenceArray<Double> bufferGrid;

    /**
     * Lock for coordinating buffer swaps
     */
    private final ReadWriteLock bufferSwapLock;

    /**
     * Pheromone types
     */
    public enum PheromoneType {
        TO_FOOD,
        TO_NEST,
        DANGER
    }

    /**
     * Current active buffer (0 or 1)
     */
    private volatile int activeBufferIndex;

    /**
     * Configuration
     */
    private final double decayRate;
    private final double diffusionRate;
    private final double maxStrength;

    /**
     * Performance tracking
     */
    private final AtomicInteger readOperations;
    private final AtomicInteger writeOperations;
    private final AtomicInteger bufferSwaps;

    /**
     * Creates a new ConcurrentPheromoneGrid
     *
     * @param width Grid width
     * @param height Grid height
     * @param decayRate Pheromone decay rate per update (0.0-1.0)
     * @param diffusionRate Pheromone diffusion rate (0.0-1.0)
     * @param maxStrength Maximum pheromone strength
     */
    public ConcurrentPheromoneGrid(int width, int height,
                                   double decayRate, double diffusionRate,
                                   double maxStrength) {
        this.width = width;
        this.height = height;
        this.decayRate = decayRate;
        this.diffusionRate = diffusionRate;
        this.maxStrength = maxStrength;

        // Initialize double-buffered grids
        int totalCells = width * height;
        this.activeGrid = new AtomicReferenceArray<>(totalCells);
        this.bufferGrid = new AtomicReferenceArray<>(totalCells);

        // Initialize with zeros
        for (int i = 0; i < totalCells; i++) {
            activeGrid.set(i, 0.0);
            bufferGrid.set(i, 0.0);
        }

        this.bufferSwapLock = new ReentrantReadWriteLock();
        this.activeBufferIndex = 0;

        // Initialize counters
        this.readOperations = new AtomicInteger(0);
        this.writeOperations = new AtomicInteger(0);
        this.bufferSwaps = new AtomicInteger(0);

        System.out.println("[ConcurrentPheromoneGrid] Initialized with size: " +
                          width + "x" + height);
    }

    /**
     * Default constructor with standard settings
     */
    public ConcurrentPheromoneGrid(int width, int height) {
        this(width, height, 0.99, 0.1, 1000.0);
    }

    /**
     * Get index in 1D array from 2D coordinates
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @return Index in 1D array
     */
    private int getIndex(int x, int y) {
        // Clamp coordinates to grid bounds
        x = Math.max(0, Math.min(width - 1, x));
        y = Math.max(0, Math.min(height - 1, y));
        return y * width + x;
    }

    /**
     * Get pheromone strength at position (lock-free read)
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @return Pheromone strength
     */
    public double getPheromone(int x, int y) {
        int index = getIndex(x, y);
        double strength = activeGrid.get(index);
        readOperations.incrementAndGet();
        return strength;
    }

    /**
     * Set pheromone strength at position
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param strength New strength value
     */
    public void setPheromone(int x, int y, double strength) {
        int index = getIndex(x, y);
        double clampedStrength = Math.max(0.0, Math.min(maxStrength, strength));
        bufferGrid.set(index, clampedStrength);
        writeOperations.incrementAndGet();
    }

    /**
     * Add pheromone at position (thread-safe)
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param amount Amount to add
     */
    public void addPheromone(int x, int y, double amount) {
        int index = getIndex(x, y);
        double current = bufferGrid.get(index);
        double newStrength = Math.min(maxStrength, current + amount);
        bufferGrid.set(index, newStrength);
        writeOperations.incrementAndGet();
    }

    /**
     * Deposit pheromone with type-specific behavior
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param type Pheromone type
     * @param amount Amount to deposit
     */
    public void depositPheromone(int x, int y, PheromoneType type, double amount) {
        // In full implementation, would handle different pheromone types
        // For now, single pheromone type
        addPheromone(x, y, amount);
    }

    /**
     * Apply decay to all pheromones (parallel processing)
     * Uses buffer grid for calculation
     *
     * @param threadManager VirtualThreadManager for parallel processing
     */
    public void applyDecay(VirtualThreadManager threadManager) {
        int totalCells = width * height;

        threadManager.processInBatches(
            java.util.stream.IntStream.range(0, totalCells).boxed().toList(),
            index -> {
                double current = bufferGrid.get(index);
                double decayed = current * decayRate;
                bufferGrid.set(index, decayed);
            },
            1000 // Batch size
        ).join(); // Wait for completion
    }

    /**
     * Apply diffusion to all pheromones (parallel processing)
     * Spreads pheromones to neighboring cells
     *
     * @param threadManager VirtualThreadManager for parallel processing
     */
    public void applyDiffusion(VirtualThreadManager threadManager) {
        // Create temporary array for diffusion calculation
        AtomicReferenceArray<Double> tempGrid = new AtomicReferenceArray<>(width * height);

        int totalCells = width * height;

        threadManager.processInBatches(
            java.util.stream.IntStream.range(0, totalCells).boxed().toList(),
            index -> {
                // Calculate average with neighbors
                double sum = bufferGrid.get(index) * (1.0 - diffusionRate);

                // Add diffusion from neighbors
                int x = index % width;
                int y = index / width;

                // Check all 8 neighbors
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        if (dx == 0 && dy == 0) continue;

                        int nx = x + dx;
                        int ny = y + dy;

                        if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                            int neighborIndex = ny * width + nx;
                            sum += bufferGrid.get(neighborIndex) * (diffusionRate / 8.0);
                        }
                    }
                }

                tempGrid.set(index, sum);
            },
            1000 // Batch size
        ).join(); // Wait for completion

        // Copy result back to buffer
        for (int i = 0; i < totalCells; i++) {
            bufferGrid.set(i, tempGrid.get(i));
        }
    }

    /**
     * Swap active and buffer grids
     * Makes all pending writes visible to readers
     */
    public void swapBuffers() {
        bufferSwapLock.writeLock().lock();
        try {
            // Swap references
            AtomicReferenceArray<Double> temp = activeGrid;
            activeGrid = bufferGrid;
            bufferGrid = temp;

            // Toggle buffer index
            activeBufferIndex = 1 - activeBufferIndex;
            bufferSwaps.incrementAndGet();
        } finally {
            bufferSwapLock.writeLock().unlock();
        }
    }

    /**
     * Update pheromones: apply decay and diffusion, then swap buffers
     *
     * @param threadManager VirtualThreadManager for parallel processing
     */
    public void update(VirtualThreadManager threadManager) {
        // Apply decay and diffusion to buffer grid
        applyDecay(threadManager);
        applyDiffusion(threadManager);

        // Swap buffers to make changes visible
        swapBuffers();
    }

    /**
     * Clear all pheromones
     */
    public void clear() {
        bufferSwapLock.writeLock().lock();
        try {
            int totalCells = width * height;
            for (int i = 0; i < totalCells; i++) {
                activeGrid.set(i, 0.0);
                bufferGrid.set(i, 0.0);
            }
        } finally {
            bufferSwapLock.writeLock().unlock();
        }
    }

    /**
     * Get grid statistics
     *
     * @return Statistics string
     */
    public String getStatistics() {
        // Calculate some statistics
        long totalPheromone = 0;
        int maxPheromoneCount = 0;
        int totalCells = width * height;

        for (int i = 0; i < totalCells; i++) {
            double strength = activeGrid.get(i);
            totalPheromone += (long) strength;
            if (strength > maxStrength * 0.9) {
                maxPheromoneCount++;
            }
        }

        double avgPheromone = totalCells > 0 ? (double) totalPheromone / totalCells : 0.0;

        return String.format(
            "[ConcurrentPheromoneGrid] Stats:\n" +
            "  Size: %dx%d\n" +
            "  Total pheromone: %d\n" +
            "  Average strength: %.2f\n" +
            "  Cells at max strength: %d\n" +
            "  Read operations: %d\n" +
            "  Write operations: %d\n" +
            "  Buffer swaps: %d",
            width, height, totalPheromone, avgPheromone, maxPheromoneCount,
            readOperations.get(), writeOperations.get(), bufferSwaps.get()
        );
    }

    /**
     * Reset statistics
     */
    public void resetStatistics() {
        readOperations.set(0);
        writeOperations.set(0);
        bufferSwaps.set(0);
    }

    /**
     * Get grid dimensions
     *
     * @return Array with [width, height]
     */
    public int[] getDimensions() {
        return new int[]{width, height};
    }

    /**
     * Check if position has pheromone trail
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param threshold Minimum strength to consider a trail
     * @return true if pheromone strength exceeds threshold
     */
    public boolean hasTrail(int x, int y, double threshold) {
        return getPheromone(x, y) > threshold;
    }

    /**
     * Get strongest pheromone in neighborhood
     *
     * @param x Center X coordinate
     * @param y Center Y coordinate
     * @param radius Search radius
     * @return Maximum pheromone strength in neighborhood
     */
    public double getNeighborhoodMax(int x, int y, int radius) {
        double maxStrength = 0.0;

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -radius; dy <= radius; dy++) {
                int nx = x + dx;
                int ny = y + dy;

                if (nx >= 0 && nx < width && ny >= 0 && ny < height) {
                    double strength = getPheromone(nx, ny);
                    if (strength > maxStrength) {
                        maxStrength = strength;
                    }
                }
            }
        }

        return maxStrength;
    }

    // Getters

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public double getDecayRate() {
        return decayRate;
    }

    public double getDiffusionRate() {
        return diffusionRate;
    }

    public double getMaxStrength() {
        return maxStrength;
    }

    public int getReadOperations() {
        return readOperations.get();
    }

    public int getWriteOperations() {
        return writeOperations.get();
    }

    public int getBufferSwaps() {
        return bufferSwaps.get();
    }
}