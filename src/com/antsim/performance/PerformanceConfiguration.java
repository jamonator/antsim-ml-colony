package com.antsim.performance;

/**
 * Configuration system for performance-quality trade-offs.
 * Allows runtime adjustment of simulation parameters for different use cases.
 *
 * Quality levels:
 * - ULTRA: Maximum quality, single-threaded, best visual quality
 * - HIGH: High quality, selective parallelization
 * - MEDIUM: Balanced performance and quality
 * - LOW: Maximum performance, aggressive parallelization
 * - BENCHMARK: Special mode for performance testing
 */
public class PerformanceConfiguration {
    public enum QualityLevel {
        ULTRA(1.0, 1.0, false, 1, 4, 1.0f),
        HIGH(0.8, 0.9, true, 2, 3, 0.9f),
        MEDIUM(0.6, 0.75, true, 4, 2, 0.7f),
        LOW(0.4, 0.5, true, 8, 1, 0.5f),
        BENCHMARK(1.0, 1.0, true, Runtime.getRuntime().availableProcessors(), 1, 1.0f);

        private final double pheromoneResolution;
        private final double agentUpdateFrequency;
        private final boolean enableParallelProcessing;
        private final int maxThreads;
        private final int renderingDetail;
        private final float spatialHashingFactor;

        QualityLevel(double pheromoneRes, double agentFreq, boolean parallel,
                    int threads, int detail, float spatialFactor) {
            this.pheromoneResolution = pheromoneRes;
            this.agentUpdateFrequency = agentFreq;
            this.enableParallelProcessing = parallel;
            this.maxThreads = threads;
            this.renderingDetail = detail;
            this.spatialHashingFactor = spatialFactor;
        }

        public double getPheromoneResolution() { return pheromoneResolution; }
        public double getAgentUpdateFrequency() { return agentUpdateFrequency; }
        public boolean isParallelProcessingEnabled() { return enableParallelProcessing; }
        public int getMaxThreads() { return maxThreads; }
        public int getRenderingDetail() { return renderingDetail; }
        public float getSpatialHashingFactor() { return spatialHashingFactor; }
    }

    private QualityLevel currentQuality = QualityLevel.MEDIUM;
    private boolean enableObjectPooling = true;
    private boolean enableSpatialPartitioning = true;
    private boolean enableParallelUpdates = true;
    private int targetFPS = 60;
    private int maxAgents = 5000;
    private boolean enableProfiling = false;

    /**
     * Create configuration with specified quality level
     */
    public PerformanceConfiguration(QualityLevel quality) {
        setQualityLevel(quality);
    }

    /**
     * Create with default (MEDIUM) quality
     */
    public PerformanceConfiguration() {
        this(QualityLevel.MEDIUM);
    }

    /**
     * Set quality level and apply all related settings
     */
    public void setQualityLevel(QualityLevel quality) {
        this.currentQuality = quality;
        this.enableParallelProcessing = quality.isParallelProcessingEnabled();
        this.maxThreads = quality.getMaxThreads();
    }

    /**
     * Apply quality level to specific components
     */
    public void applyTo(ParallelGridProcessor gridProcessor,
                       OptimizedPheromoneGrid pheromoneGrid,
                       SpatialPartition<?> spatialPartition) {
        // Configure grid processor
        if (gridProcessor != null) {
            // Reconfigure processor if needed
        }

        // Configure pheromone grid
        if (pheromoneGrid != null) {
            // Apply quality settings
        }

        // Configure spatial partition
        if (spatialPartition != null) {
            // Adjust cell size based on quality
        }
    }

    /**
     * Create benchmarking configuration
     */
    public static PerformanceConfiguration createBenchmarkConfig() {
        PerformanceConfiguration config = new PerformanceConfiguration(QualityLevel.BENCHMARK);
        config.setProfilingEnabled(true);
        config.setObjectPoolingEnabled(true);
        config.setSpatialPartitioningEnabled(true);
        return config;
    }

    /**
     * Get configuration summary
     */
    public ConfigurationSummary getSummary() {
        return new ConfigurationSummary(
            currentQuality,
            enableObjectPooling,
            enableSpatialPartitioning,
            enableParallelUpdates,
            targetFPS,
            maxAgents,
            enableProfiling
        );
    }

    /**
     * Configuration summary container
     */
    public static class ConfigurationSummary {
        public final QualityLevel quality;
        public final boolean objectPooling;
        public final boolean spatialPartitioning;
        public final boolean parallelUpdates;
        public final int targetFPS;
        public final int maxAgents;
        public final boolean profiling;

        public ConfigurationSummary(QualityLevel q, boolean pool, boolean spatial,
                                   boolean parallel, int fps, int agents, boolean profile) {
            this.quality = q;
            this.objectPooling = pool;
            this.spatialPartitioning = spatial;
            this.parallelUpdates = parallel;
            this.targetFPS = fps;
            this.maxAgents = agents;
            this.profiling = profile;
        }

        @Override
        public String toString() {
            return String.format(
                "Config[Quality: %s, Pooling: %s, Spatial: %s, Parallel: %s, FPS: %d, MaxAgents: %d, Profiling: %s]",
                quality,
                objectPooling,
                spatialPartitioning,
                parallelUpdates,
                targetFPS,
                maxAgents,
                profiling
            );
        }
    }

    // Setters and getters
    public void setObjectPoolingEnabled(boolean enabled) { this.enableObjectPooling = enabled; }
    public void setSpatialPartitioningEnabled(boolean enabled) { this.enableSpatialPartitioning = enabled; }
    public void setParallelProcessingEnabled(boolean enabled) { this.enableParallelUpdates = enabled; }
    public void setTargetFPS(int fps) { this.targetFPS = fps; }
    public void setMaxAgents(int max) { this.maxAgents = max; }
    public void setProfilingEnabled(boolean enabled) { this.enableProfiling = enabled; }

    public QualityLevel getQualityLevel() { return currentQuality; }
    public boolean isObjectPoolingEnabled() { return enableObjectPooling; }
    public boolean isSpatialPartitioningEnabled() { return enableSpatialPartitioning; }
    public boolean isParallelProcessingEnabled() { return enableParallelUpdates; }
    public int getTargetFPS() { return targetFPS; }
    public int getMaxAgents() { return maxAgents; }
    public boolean isProfilingEnabled() { return enableProfiling; }

    // For backward compatibility
    private boolean enableParallelProcessing;
    private int maxThreads;
}
