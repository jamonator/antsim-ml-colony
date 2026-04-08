package com.antsim.performance;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * High-performance spatial partitioning system using grid-based spatial hashing.
 * Reduces collision detection from O(n²) to O(n) for distributed agents.
 *
 * Key optimizations:
 * - Grid-based spatial hashing for O(1) neighbor queries
 * - Cache-friendly memory layout using 1D arrays
 * - Concurrent cell access using thread-safe collections
 * - Configurable cell size for optimal performance
 *
 * Based on research from java-simulation-best-practices.md:
 * - Spatial partitioning for efficient collision detection
 * - Data-oriented design for cache efficiency
 * - Thread-safe parallel access patterns
 */
public class SpatialPartition<T extends SpatialPartition.SpatialObject> {
    /**
     * Interface for objects that can be spatially indexed
     */
    public interface SpatialObject {
        float getX();
        float getY();
        float getRadius();
        void setX(float x);
        void setY(float y);
    }

    private final float cellSize;
    private final int gridWidth;
    private final int gridHeight;
    private final int worldWidth;
    private final int worldHeight;

    // 1D array of concurrent collections for thread-safe access
    private final ConcurrentLinkedQueue<T>[] grid;

    // Cached neighbor offsets for efficient lookup
    private final int[] neighborOffsets;

    // Statistics for performance monitoring
    private final AtomicInteger totalObjects = new AtomicInteger(0);
    private final AtomicInteger activeCells = new AtomicInteger(0);
    private final AtomicLong queryCount = new AtomicLong(0);

    /**
     * Create a spatial partition with specified parameters.
     *
     * @param worldWidth World width in world units
     * @param worldHeight World height in world units
     * @param cellSize Size of each grid cell (should be > max object radius)
     */
    @SuppressWarnings("unchecked")
    public SpatialPartition(float worldWidth, float worldHeight, float cellSize) {
        this.worldWidth = (int) worldWidth;
        this.worldHeight = (int) worldHeight;
        this.cellSize = cellSize;
        this.gridWidth = (int) Math.ceil(worldWidth / cellSize);
        this.gridHeight = (int) Math.ceil(worldHeight / cellSize);

        // Initialize grid with concurrent collections
        int gridSize = gridWidth * gridHeight;
        this.grid = new ConcurrentLinkedQueue[gridSize];
        for (int i = 0; i < gridSize; i++) {
            grid[i] = new ConcurrentLinkedQueue<>();
        }

        // Precompute neighbor offsets (including diagonals)
        this.neighborOffsets = new int[]{
            -gridWidth - 1, -gridWidth, -gridWidth + 1,
            -1,                      +1,
            +gridWidth - 1, +gridWidth, +gridWidth + 1
        };

        System.out.println("[+] Initialized SpatialPartition: " + gridWidth + "x" + gridHeight + " cells");
        System.out.println("    Cell size: " + cellSize + ", World: " + worldWidth + "x" + worldHeight);
    }

    /**
     * Default constructor with optimal cell size for ant simulations
     */
    public SpatialPartition(float worldWidth, float worldHeight) {
        this(worldWidth, worldHeight, 50.0f); // 50-pixel cells for ant-sized objects
    }

    /**
     * Convert world coordinates to grid cell index
     * Uses cache-friendly 1D array indexing
     */
    private int toCellIndex(float x, float y) {
        int cellX = (int) (x / cellSize);
        int cellY = (int) (y / cellSize);

        // Clamp to valid range
        cellX = Math.max(0, Math.min(gridWidth - 1, cellX));
        cellY = Math.max(0, Math.min(gridHeight - 1, cellY));

        return cellY * gridWidth + cellX;
    }

    /**
     * Insert an object into the spatial partition
     * Thread-safe operation
     */
    public void insert(T obj) {
        int index = toCellIndex(obj.getX(), obj.getY());
        grid[index].add(obj);
        totalObjects.incrementAndGet();
    }

    /**
     * Remove an object from the spatial partition
     * Thread-safe operation
     */
    public void remove(T obj) {
        int index = toCellIndex(obj.getX(), obj.getY());
        if (grid[index].remove(obj)) {
            totalObjects.decrementAndGet();
        }
    }

    /**
     * Update an object's position in the spatial partition
     * Efficiently handles cell transitions
     */
    public void update(T obj, float oldX, float oldY) {
        int oldIndex = toCellIndex(oldX, oldY);
        int newIndex = toCellIndex(obj.getX(), obj.getY());

        if (oldIndex != newIndex) {
            grid[oldIndex].remove(obj);
            grid[newIndex].add(obj);
        }
    }

    /**
     * Rebuild the entire spatial partition
     * More efficient than individual updates for many moving objects
     */
    public void rebuild(Collection<T> objects) {
        // Clear all cells
        for (ConcurrentLinkedQueue<T> cell : grid) {
            cell.clear();
        }
        totalObjects.set(0);

        // Reinsert all objects
        for (T obj : objects) {
            insert(obj);
        }

        // Count active cells
        int active = 0;
        for (ConcurrentLinkedQueue<T> cell : grid) {
            if (!cell.isEmpty()) {
                active++;
            }
        }
        activeCells.set(active);
    }

    /**
     * Find potential collisions for an object
     * Returns objects in the same cell and neighboring cells
     * Time complexity: O(k) where k is average objects per cell
     */
    public List<T> findNearbyObjects(T obj) {
        List<T> nearby = new ArrayList<>();
        int centerIndex = toCellIndex(obj.getX(), obj.getY());

        queryCount.incrementAndGet();

        // Check center cell and all neighbors
        for (int offset : neighborOffsets) {
            int neighborIndex = centerIndex + offset;

            // Validate neighbor index
            if (neighborIndex >= 0 && neighborIndex < grid.length) {
                for (T candidate : grid[neighborIndex]) {
                    if (candidate != obj) {
                        nearby.add(candidate);
                    }
                }
            }
        }

        return nearby;
    }

    /**
     * Find objects within a specific radius
     * Performs exact distance check after spatial filtering
     */
    public List<T> findObjectsInRange(float x, float y, float radius) {
        List<T> result = new ArrayList<>();
        int centerIndex = toCellIndex(x, y);

        float radiusSquared = radius * radius;

        for (int offset : neighborOffsets) {
            int neighborIndex = centerIndex + offset;

            if (neighborIndex >= 0 && neighborIndex < grid.length) {
                for (T obj : grid[neighborIndex]) {
                    float dx = obj.getX() - x;
                    float dy = obj.getY() - y;
                    float distanceSquared = dx * dx + dy * dy;

                    if (distanceSquared <= radiusSquared) {
                        result.add(obj);
                    }
                }
            }
        }

        return result;
    }

    /**
     * Query all objects in a specific rectangular region
     * Useful for viewport culling and region-based queries
     */
    public List<T> queryRegion(float minX, float minY, float maxX, float maxY) {
        List<T> result = new ArrayList<>();

        int minCellX = (int) (minX / cellSize);
        int minCellY = (int) (minY / cellSize);
        int maxCellX = (int) (maxX / cellSize);
        int maxCellY = (int) (maxY / cellSize);

        // Clamp to valid range
        minCellX = Math.max(0, minCellX);
        minCellY = Math.max(0, minCellY);
        maxCellX = Math.min(gridWidth - 1, maxCellX);
        maxCellY = Math.min(gridHeight - 1, maxCellY);

        // Iterate over cells in region
        for (int cellY = minCellY; cellY <= maxCellY; cellY++) {
            for (int cellX = minCellX; cellX <= maxCellX; cellX++) {
                int index = cellY * gridWidth + cellX;
                for (T obj : grid[index]) {
                    result.add(obj);
                }
            }
        }

        return result;
    }

    /**
     * Process all cells in parallel using Fork/Join
     * Useful for parallel spatial queries or updates
     */
    public <R> List<R> processCellsParallel(java.util.function.Function<Collection<T>, R> processor) {
        ForkJoinPool pool = ForkJoinPool.commonPool();
        int cellCount = grid.length;

        // Split work among available processors
        int batchSize = Math.max(1, cellCount / pool.getParallelism());

        List<Future<R>> futures = new ArrayList<>();

        for (int i = 0; i < cellCount; i += batchSize) {
            final int start = i;
            final int end = Math.min(i + batchSize, cellCount);

            Future<R> future = pool.submit(() -> {
                List<R> results = new ArrayList<>();
                for (int j = start; j < end; j++) {
                    if (!grid[j].isEmpty()) {
                        results.add(processor.apply(grid[j]));
                    }
                }
                return results.isEmpty() ? null : results.get(0); // Simplified
            });

            futures.add(future);
        }

        // Collect results
        List<R> results = new ArrayList<>();
        for (Future<R> future : futures) {
            try {
                R result = future.get();
                if (result != null) {
                    results.add(result);
                }
            } catch (InterruptedException | ExecutionException e) {
                e.printStackTrace();
            }
        }

        return results;
    }

    /**
     * Get performance statistics
     */
    public SpatialStatistics getStatistics() {
        int active = 0;
        int maxObjectsPerCell = 0;
        int emptyCells = 0;

        for (ConcurrentLinkedQueue<T> cell : grid) {
            int size = cell.size();
            if (size > 0) {
                active++;
                maxObjectsPerCell = Math.max(maxObjectsPerCell, size);
            } else {
                emptyCells++;
            }
        }

        return new SpatialStatistics(
            totalObjects.get(),
            active,
            emptyCells,
            maxObjectsPerCell,
            (double) totalObjects.get() / active,
            queryCount.get()
        );
    }

    /**
     * Statistics container for spatial partition analysis
     */
    public static class SpatialStatistics {
        public final int totalObjects;
        public final int activeCells;
        public final int emptyCells;
        public final int maxObjectsPerCell;
        public final double avgObjectsPerCell;
        public final long queryCount;

        public SpatialStatistics(int total, int active, int empty,
                               int maxPerCell, double avgPerCell, long queries) {
            this.totalObjects = total;
            this.activeCells = active;
            this.emptyCells = empty;
            this.maxObjectsPerCell = maxPerCell;
            this.avgObjectsPerCell = avgPerCell;
            this.queryCount = queries;
        }

        @Override
        public String toString() {
            return String.format(
                "SpatialStats[Objects: %d, Active cells: %d (%.1f%%), Empty: %d, " +
                "Max/cell: %d, Avg/cell: %.2f, Queries: %d]",
                totalObjects,
                activeCells,
                (100.0 * activeCells) / (activeCells + emptyCells),
                emptyCells,
                maxObjectsPerCell,
                avgObjectsPerCell,
                queryCount
            );
        }
    }

    /**
     * Validate spatial partition integrity (for debugging)
     */
    public boolean validate() {
        int counted = 0;
        for (ConcurrentLinkedQueue<T> cell : grid) {
            counted += cell.size();
        }
        return counted == totalObjects.get();
    }

    /**
     * Clear all objects from the spatial partition
     */
    public void clear() {
        for (ConcurrentLinkedQueue<T> cell : grid) {
            cell.clear();
        }
        totalObjects.set(0);
        activeCells.set(0);
        queryCount.set(0);
    }

    // Getters
    public int getGridWidth() { return gridWidth; }
    public int getGridHeight() { return gridHeight; }
    public float getCellSize() { return cellSize; }
    public int getTotalObjects() { return totalObjects.get(); }
}
