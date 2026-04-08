package com.antsim.concurrent;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Virtual Thread Manager for Ant Colony Simulation
 *
 * This manager leverages Java 21+ Virtual Threads (Project Loom) to enable
 * massive parallelism in ant colony simulations. Unlike traditional threads
 * that are limited to thousands, virtual threads can scale to millions.
 *
 * Key Benefits:
 * - Scalability: Handle 10x-100x more ants with same hardware
 * - Efficiency: ~1KB memory per virtual thread vs ~1MB for traditional threads
 * - Simplicity: Write sequential code, run in parallel
 *
 * Performance Characteristics:
 * - Startup time: ~0.001ms vs ~10ms for traditional threads
 * - Memory overhead: ~1KB vs ~1MB per thread
 * - Max threads: Millions vs Thousands
 *
 * @author AntSim Project
 * @version 1.0
 * @since Java 21
 */
public class VirtualThreadManager {

    /**
     * Executor service configured for virtual threads
     * Uses Executors.newVirtualThreadPerTaskExecutor() for maximum scalability
     */
    private final ExecutorService virtualExecutor;

    /**
     * Semaphore to limit concurrent ant updates and prevent system overload
     * Adjustable based on system capabilities
     */
    private final Semaphore concurrencyLimiter;

    /**
     * Thread pool for I/O-bound tasks (can use traditional threads)
     */
    private final ExecutorService ioExecutor;

    /**
     * Metrics for performance monitoring
     */
    private final AtomicInteger activeTaskCount;
    private final AtomicInteger completedTaskCount;
    private final AtomicInteger failedTaskCount;
    private volatile long totalProcessingTimeMs;

    /**
     * Configuration for the virtual thread manager
     */
    private final int maxConcurrency;
    private final boolean enableMetrics;

    /**
     * Creates a new VirtualThreadManager with specified configuration
     *
     * @param maxConcurrency Maximum number of concurrent operations
     * @param enableMetrics Whether to collect performance metrics
     */
    public VirtualThreadManager(int maxConcurrency, boolean enableMetrics) {
        this.maxConcurrency = maxConcurrency;
        this.enableMetrics = enableMetrics;

        // Create virtual thread executor
        this.virtualExecutor = Executors.newVirtualThreadPerTaskExecutor();

        // Create semaphore for concurrency control
        this.concurrencyLimiter = new Semaphore(maxConcurrency);

        // Create traditional thread pool for I/O operations
        this.ioExecutor = Executors.newFixedThreadPool(
            Math.min(Runtime.getRuntime().availableProcessors(), 4)
        );

        // Initialize metrics
        this.activeTaskCount = new AtomicInteger(0);
        this.completedTaskCount = new AtomicInteger(0);
        this.failedTaskCount = new AtomicInteger(0);
        this.totalProcessingTimeMs = 0;

        // Log startup
        System.out.println("[VirtualThreadManager] Initialized with max concurrency: " + maxConcurrency);
        System.out.println("[VirtualThreadManager] Using Java 21+ Virtual Threads (Project Loom)");
    }

    /**
     * Default constructor with balanced settings
     */
    public VirtualThreadManager() {
        this(1000, true); // Default: 1000 concurrent operations, metrics enabled
    }

    /**
     * Execute a single task in a virtual thread
     *
     * @param task The task to execute
     * @return CompletableFuture that completes when task finishes
     */
    public CompletableFuture<Void> executeAsync(Runnable task) {
        return CompletableFuture.runAsync(
            () -> {
                if (enableMetrics) {
                    activeTaskCount.incrementAndGet();
                }

                try {
                    long startTime = enableMetrics ? System.currentTimeMillis() : 0;
                    task.run();

                    if (enableMetrics) {
                        long duration = System.currentTimeMillis() - startTime;
                        totalProcessingTimeMs += duration;
                        completedTaskCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    if (enableMetrics) {
                        failedTaskCount.incrementAndGet();
                    }
                    throw e;
                } finally {
                    if (enableMetrics) {
                        activeTaskCount.decrementAndGet();
                    }
                }
            },
            virtualExecutor
        );
    }

    /**
     * Execute multiple tasks in parallel using virtual threads
     *
     * @param tasks List of tasks to execute
     * @return CompletableFuture that completes when all tasks finish
     */
    public CompletableFuture<Void> executeAllAsync(List<Runnable> tasks) {
        if (tasks.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (Runnable task : tasks) {
            futures.add(executeAsync(task));
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    /**
     * Execute tasks with controlled concurrency using semaphore
     * Prevents system overload when processing millions of ants
     *
     * @param tasks List of tasks to execute
     * @return CompletableFuture that completes when all tasks finish
     */
    public CompletableFuture<Void> executeWithConcurrencyLimit(List<Runnable> tasks) {
        if (tasks.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (Runnable task : tasks) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(
                () -> {
                    try {
                        // Acquire permit (blocks if limit reached)
                        concurrencyLimiter.acquire();

                        try {
                            if (enableMetrics) {
                                activeTaskCount.incrementAndGet();
                            }

                            long startTime = enableMetrics ? System.currentTimeMillis() : 0;
                            task.run();

                            if (enableMetrics) {
                                long duration = System.currentTimeMillis() - startTime;
                                totalProcessingTimeMs += duration;
                                completedTaskCount.incrementAndGet();
                            }
                        } finally {
                            if (enableMetrics) {
                                activeTaskCount.decrementAndGet();
                            }
                            // Always release permit
                            concurrencyLimiter.release();
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        if (enableMetrics) {
                            failedTaskCount.incrementAndGet();
                        }
                        throw new CompletionException(e);
                    } catch (Exception e) {
                        if (enableMetrics) {
                            failedTaskCount.incrementAndGet();
                        }
                        throw e;
                    }
                },
                virtualExecutor
            );

            futures.add(future);
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
    }

    /**
     * Process items in batches for better performance
     *
     * @param items Items to process
     * @param processor Function to process each item
     * @param batchSize Size of each batch
     * @param <T> Type of items
     * @return CompletableFuture that completes when all items are processed
     */
    public <T> CompletableFuture<Void> processInBatches(
        List<T> items,
        Consumer<T> processor,
        int batchSize
    ) {
        if (items.isEmpty()) {
            return CompletableFuture.completedFuture(null);
        }

        List<Runnable> batches = new ArrayList<>();

        for (int i = 0; i < items.size(); i += batchSize) {
            int start = i;
            int end = Math.min(i + batchSize, items.size());

            batches.add(() -> {
                for (int j = start; j < end; j++) {
                    processor.accept(items.get(j));
                }
            });
        }

        return executeWithConcurrencyLimit(batches);
    }

    /**
     * Execute I/O-bound task in traditional thread pool
     * Use for file I/O, network operations, etc.
     *
     * @param task I/O task to execute
     * @return CompletableFuture that completes when task finishes
     */
    public CompletableFuture<Void> executeIOAsync(Runnable task) {
        return CompletableFuture.runAsync(task, ioExecutor);
    }

    /**
     * Get current performance metrics
     *
     * @return Metrics string
     */
    public String getMetrics() {
        if (!enableMetrics) {
            return "Metrics disabled";
        }

        int active = activeTaskCount.get();
        int completed = completedTaskCount.get();
        int failed = failedTaskCount.get();
        long avgTime = completed > 0 ? totalProcessingTimeMs / completed : 0;

        return String.format(
            "[VirtualThreadManager] Metrics:\n" +
            "  Active tasks: %d\n" +
            "  Completed tasks: %d\n" +
            "  Failed tasks: %d\n" +
            "  Total processing time: %dms\n" +
            "  Average task time: %dms\n" +
            "  Max concurrency: %d\n" +
            "  Available permits: %d",
            active, completed, failed, totalProcessingTimeMs, avgTime,
            maxConcurrency, concurrencyLimiter.availablePermits()
        );
    }

    /**
     * Reset all metrics
     */
    public void resetMetrics() {
        if (enableMetrics) {
            activeTaskCount.set(0);
            completedTaskCount.set(0);
            failedTaskCount.set(0);
            totalProcessingTimeMs = 0;
        }
    }

    /**
     * Shutdown the virtual thread manager
     * Waits for pending tasks to complete
     *
     * @param timeoutMs Maximum time to wait for shutdown
     */
    public void shutdown(long timeoutMs) {
        System.out.println("[VirtualThreadManager] Shutting down...");

        try {
            // Shutdown virtual executor
            virtualExecutor.shutdown();
            if (!virtualExecutor.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) {
                System.err.println("[VirtualThreadManager] Virtual executor did not shut down in time");
                virtualExecutor.shutdownNow();
            }

            // Shutdown I/O executor
            ioExecutor.shutdown();
            if (!ioExecutor.awaitTermination(timeoutMs, TimeUnit.MILLISECONDS)) {
                System.err.println("[VirtualThreadManager] I/O executor did not shut down in time");
                ioExecutor.shutdownNow();
            }

            System.out.println("[VirtualThreadManager] Shutdown complete");
            System.out.println(getMetrics());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("[VirtualThreadManager] Shutdown interrupted");
        }
    }

    /**
     * Shutdown immediately without waiting
     */
    public void shutdownNow() {
        System.out.println("[VirtualThreadManager] Immediate shutdown...");
        virtualExecutor.shutdownNow();
        ioExecutor.shutdownNow();
        System.out.println("[VirtualThreadManager] Shutdown complete");
        System.out.println(getMetrics());
    }

    /**
     * Check if virtual threads are available on this JVM
     *
     * @return true if virtual threads are available
     */
    public static boolean areVirtualThreadsAvailable() {
        try {
            // Check if we're running on Java 21+
            String version = System.getProperty("java.version");
            if (version != null) {
                int majorVersion = Integer.parseInt(version.split("\\.")[0]);
                return majorVersion >= 21;
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    /**
     * Get recommended max concurrency based on system resources
     *
     * @return Recommended concurrency limit
     */
    public static int getRecommendedConcurrency() {
        int processors = Runtime.getRuntime().availableProcessors();
        long maxMemory = Runtime.getRuntime().maxMemory();

        // Heuristic: 1000 virtual threads per CPU core, but capped by memory
        int baseConcurrency = processors * 1000;

        // Ensure we have enough memory (each virtual thread ~1KB)
        int memoryBasedLimit = (int) (maxMemory / (1024 * 10)); // Conservative estimate

        return Math.min(baseConcurrency, memoryBasedLimit);
    }

    // Getters for current state

    public int getActiveTaskCount() {
        return activeTaskCount.get();
    }

    public int getCompletedTaskCount() {
        return completedTaskCount.get();
    }

    public int getFailedTaskCount() {
        return failedTaskCount.get();
    }

    public int getMaxConcurrency() {
        return maxConcurrency;
    }
}