package com.antsim.performance;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * High-performance object pooling system to minimize garbage collection overhead.
 * Implements thread-safe pooling for frequently allocated objects in hot loops.
 *
 * Key optimizations:
 * - Pre-allocated object pools to avoid allocations in hot paths
 * - Thread-safe concurrent access using ConcurrentLinkedQueue
 * - Automatic pool expansion when needed
 * - Configurable pool sizes per object type
 * - Statistics for monitoring pool efficiency
 *
 * Based on research from java-simulation-best-practices.md:
 * - "Minimize allocations in performance-critical loops"
 * - "Flyweight pattern for transient objects"
 * - "Object reuse to reduce GC pressure"
 */
public class ObjectPool<T> {
    /**
     * Factory interface for creating new pool objects
     */
    public interface Factory<T> {
        T create();
        void reset(T obj);
    }

    private final Factory<T> factory;
    private final Queue<T> pool;
    private final AtomicInteger totalCreated = new AtomicInteger(0);
    private final AtomicInteger totalReused = new AtomicInteger(0);
    private final AtomicInteger currentSize = new AtomicInteger(0);
    private final int maxSize;

    /**
     * Create an object pool with specified parameters.
     *
     * @param factory Factory for creating and resetting objects
     * @param initialSize Initial number of objects to pre-allocate
     * @param maxSize Maximum pool size (0 for unlimited)
     */
    public ObjectPool(Factory<T> factory, int initialSize, int maxSize) {
        this.factory = factory;
        this.maxSize = maxSize;
        this.pool = new ConcurrentLinkedQueue<>();

        // Pre-allocate initial objects
        for (int i = 0; i < initialSize; i++) {
            T obj = factory.create();
            pool.offer(obj);
            totalCreated.incrementAndGet();
        }
        currentSize.set(initialSize);

        System.out.println("[+] Initialized ObjectPool: " + initialSize + " objects, max=" + maxSize);
    }

    /**
     * Create an object pool with unlimited maximum size
     */
    public ObjectPool(Factory<T> factory, int initialSize) {
        this(factory, initialSize, 0);
    }

    /**
     * Acquire an object from the pool
     * Creates new object if pool is empty
     */
    public T acquire() {
        T obj = pool.poll();

        if (obj == null) {
            // Pool empty, create new object
            obj = factory.create();
            totalCreated.incrementAndGet();
        } else {
            totalReused.incrementAndGet();
            currentSize.decrementAndGet();
        }

        return obj;
    }

    /**
     * Release an object back to the pool
     * Resets object state before returning to pool
     */
    public void release(T obj) {
        if (obj == null) {
            return;
        }

        // Reset object state
        factory.reset(obj);

        // Return to pool if space available
        if (maxSize == 0 || currentSize.get() < maxSize) {
            pool.offer(obj);
            currentSize.incrementAndGet();
        }
        // Otherwise, let it be garbage collected
    }

    /**
     * Get pool statistics
     */
    public PoolStatistics getStatistics() {
        return new PoolStatistics(
            totalCreated.get(),
            totalReused.get(),
            currentSize.get(),
            pool.size()
        );
    }

    /**
     * Clear the pool
     */
    public void clear() {
        pool.clear();
        currentSize.set(0);
    }

    /**
     * Statistics container for pool analysis
     */
    public static class PoolStatistics {
        public final int totalCreated;
        public final int totalReused;
        public final int currentSize;
        public final int pooledSize;

        public PoolStatistics(int created, int reused, int current, int pooled) {
            this.totalCreated = created;
            this.totalReused = reused;
            this.currentSize = current;
            this.pooledSize = pooled;
        }

        public double getReuseRate() {
            int total = totalCreated + totalReused;
            return total > 0 ? (double) totalReused / total : 0.0;
        }

        @Override
        public String toString() {
            return String.format(
                "PoolStats[Created: %d, Reused: %d (%.1f%%), Size: %d/%d]",
                totalCreated,
                totalReused,
                getReuseRate() * 100.0,
                pooledSize,
                currentSize
            );
        }
    }

    /**
     * Predefined pools for common simulation objects
     */
    public static class SimulationPools {
        // Pool for float[2] position arrays
        public static final ObjectPool<float[]> POSITION_ARRAY = new ObjectPool<>(
            new Factory<float[]>() {
                @Override
                public float[] create() {
                    return new float[2];
                }

                @Override
                public void reset(float[] obj) {
                    obj[0] = 0.0f;
                    obj[1] = 0.0f;
                }
            },
            1000,  // Initial size
            10000  // Max size
        );

        // Pool for float[3] RGB color arrays
        public static final ObjectPool<float[]> COLOR_ARRAY = new ObjectPool<>(
            new Factory<float[]>() {
                @Override
                public float[] create() {
                    return new float[3];
                }

                @Override
                public void reset(float[] obj) {
                    obj[0] = 0.0f;
                    obj[1] = 0.0f;
                    obj[2] = 0.0f;
                }
            },
            500,
            5000
        );

        // Pool for ArrayList<Agent> for temporary collections
        public static final ObjectPool<ArrayList<Object>> AGENT_LIST = new ObjectPool<>(
            new Factory<ArrayList<Object>>() {
                @Override
                public ArrayList<Object> create() {
                    return new ArrayList<>(100);
                }

                @Override
                public void reset(ArrayList<Object> obj) {
                    obj.clear();
                }
            },
            100,
            1000
        );

        /**
         * Get all pool statistics
         */
        public static Map<String, PoolStatistics> getAllStatistics() {
            Map<String, PoolStatistics> stats = new HashMap<>();
            stats.put("PositionArray", POSITION_ARRAY.getStatistics());
            stats.put("ColorArray", COLOR_ARRAY.getStatistics());
            stats.put("AgentList", AGENT_LIST.getStatistics());
            return stats;
        }

        /**
         * Print all pool statistics
         */
        public static void printStatistics() {
            System.out.println("╔════════════════════════════════════════════════════════════╗");
            System.out.println("║  OBJECT POOL STATISTICS                                   ║");
            System.out.println("╚════════════════════════════════════════════════════════════╝");
            for (Map.Entry<String, PoolStatistics> entry : getAllStatistics().entrySet()) {
                System.out.println("  " + entry.getKey() + ": " + entry.getValue());
            }
            System.out.println();
        }
    }
}
