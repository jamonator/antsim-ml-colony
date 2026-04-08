package com.antsim.performance;

import com.antsim.model.*;
import com.antsim.engine.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Integration test for all performance optimizations.
 * Tests complete simulation pipeline with all optimizations enabled.
 */
public class PerformanceIntegration {
    private final PerformanceConfiguration config;
    private final OptimizedPheromoneGrid pheromoneGrid;
    private final ParallelGridProcessor gridProcessor;
    private final SpatialPartition<AgentSpatialWrapper> spatialPartition;
    private final ObjectPool<float[]> positionPool;

    private final int worldWidth;
    private final int worldHeight;
    private final List<AgentState> agents;

    /**
     * Wrapper for agents to support spatial partitioning
     */
    private static class AgentSpatialWrapper implements SpatialPartition.SpatialObject {
        private final AgentState agent;
        private float radius;

        public AgentSpatialWrapper(AgentState agent, float radius) {
            this.agent = agent;
            this.radius = radius;
        }

        @Override
        public float getX() { return agent.getX(); }
        @Override
        public float getY() { return agent.getY(); }
        @Override
        public float getRadius() { return radius; }
        @Override
        public void setX(float x) { agent.setX(x); }
        @Override
        public void setY(float y) { agent.setY(y); }

        public AgentState getAgent() { return agent; }
    }

    public PerformanceIntegration(int worldWidth, int worldHeight, int agentCount) {
        this.worldWidth = worldWidth;
        this.worldHeight = worldHeight;

        // Initialize performance configuration
        this.config = new PerformanceConfiguration(PerformanceConfiguration.QualityLevel.MEDIUM);

        // Initialize optimized components
        this.pheromoneGrid = new OptimizedPheromoneGrid(worldWidth, worldHeight);
        this.gridProcessor = new ParallelGridProcessor(worldWidth, worldHeight);
        this.spatialPartition = new SpatialPartition<>(worldWidth, worldHeight, 50.0f);
        this.positionPool = ObjectPool.SimulationPools.POSITION_ARRAY;

        // Create test agents
        this.agents = createTestAgents(agentCount);

        System.out.println("[+] Initialized Performance Integration Test");
        System.out.println("    World: " + worldWidth + "x" + worldHeight);
        System.out.println("    Agents: " + agentCount);
        System.out.println("    Config: " + config.getSummary());
    }

    /**
     * Run integrated performance test
     */
    public IntegrationResults runTest(int durationMs) {
        System.out.println("\n[+] Running integrated performance test...");
        System.out.println("    Duration: " + (durationMs / 1000) + " seconds");

        long startTime = System.currentTimeMillis();
        int frameCount = 0;
        int updateCount = 0;

        while (System.currentTimeMillis() - startTime < durationMs) {
            long frameStart = System.nanoTime();

            // Update pheromone grid
            pheromoneGrid.update();

            // Update agents with spatial partitioning
            updateAgents();

            // Rebuild spatial partition periodically
            if (frameCount % 10 == 0) {
                rebuildSpatialPartition();
            }

            frameCount++;
            updateCount++;

            // Prevent CPU spinning
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        long endTime = System.currentTimeMillis();
        double totalTime = (endTime - startTime) / 1000.0;
        double avgFPS = frameCount / totalTime;

        return new IntegrationResults(
            frameCount,
            updateCount,
            totalTime,
            avgFPS,
            pheromoneGrid.getStatistics(),
            spatialPartition.getStatistics(),
            positionPool.getStatistics(),
            gridProcessor.getStatistics()
        );
    }

    /**
     * Update agents with optimized collision detection
     */
    private void updateAgents() {
        // Update each agent
        for (AgentState agent : agents) {
            // Get nearby agents using spatial partitioning
            AgentSpatialWrapper wrapper = new AgentSpatialWrapper(agent, 5.0f);
            List<AgentSpatialWrapper> nearby = spatialPartition.findNearbyObjects(wrapper);

            // Check collisions with nearby agents only (O(k) instead of O(n))
            for (AgentSpatialWrapper other : nearby) {
                AgentState otherAgent = other.getAgent();
                if (agent.getId() != otherAgent.getId()) {
                    // Handle collision
                    handleCollision(agent, otherAgent);
                }
            }

            // Update agent position (simplified)
            Random random = new Random();
            float newX = agent.getX() + (random.nextFloat() - 0.5f) * 2.0f;
            float newY = agent.getY() + (random.nextFloat() - 0.5f) * 2.0f;

            // Clamp to world bounds
            newX = Math.max(0, Math.min(worldWidth, newX));
            newY = Math.max(0, Math.min(worldHeight, newY));

            agent.setX(newX);
            agent.setY(newY);
        }
    }

    /**
     * Handle collision between two agents
     */
    private void handleCollision(AgentState a, AgentState b) {
        // Simple collision response
        float dx = a.getX() - b.getX();
        float dy = a.getY() - b.getY();
        float distance = (float) Math.sqrt(dx * dx + dy * dy);

        if (distance < 10.0f && distance > 0) {
            // Separate agents
            float overlap = 10.0f - distance;
            float nx = dx / distance;
            float ny = dy / distance;

            a.setX(a.getX() + nx * overlap * 0.5f);
            a.setY(a.getY() + ny * overlap * 0.5f);
            b.setX(b.getX() - nx * overlap * 0.5f);
            b.setY(b.getY() - ny * overlap * 0.5f);
        }
    }

    /**
     * Rebuild spatial partition with current agent positions
     */
    private void rebuildSpatialPartition() {
        List<AgentSpatialWrapper> wrappers = new ArrayList<>(agents.size());
        for (AgentState agent : agents) {
            wrappers.add(new AgentSpatialWrapper(agent, 5.0f));
        }
        spatialPartition.rebuild(wrappers);
    }

    /**
     * Create test agents
     */
    private List<AgentState> createTestAgents(int count) {
        List<AgentState> agents = new ArrayList<>(count);
        Random random = new Random(42);

        for (int i = 0; i < count; i++) {
            AgentState agent = new AgentState(
                i,
                random.nextFloat() * worldWidth,
                random.nextFloat() * worldHeight,
                AgentState.AgentType.WORKER
            );
            agents.add(agent);
        }

        return agents;
    }

    /**
     * Integration test results
     */
    public static class IntegrationResults {
        public final int totalFrames;
        public final int totalUpdates;
        public final double totalTimeSeconds;
        public final double averageFPS;
        public final OptimizedPheromoneGrid.PerformanceStatistics pheromoneStats;
        public final SpatialPartition.SpatialStatistics spatialStats;
        public final ObjectPool.PoolStatistics poolStats;
        public final ParallelGridProcessor.ProcessorStatistics processorStats;

        public IntegrationResults(int frames, int updates, double time, double fps,
                                OptimizedPheromoneGrid.PerformanceStatistics pheromoneStats,
                                SpatialPartition.SpatialStatistics spatialStats,
                                ObjectPool.PoolStatistics poolStats,
                                ParallelGridProcessor.ProcessorStatistics processorStats) {
            this.totalFrames = frames;
            this.totalUpdates = updates;
            this.totalTimeSeconds = time;
            this.averageFPS = fps;
            this.pheromoneStats = pheromoneStats;
            this.spatialStats = spatialStats;
            this.poolStats = poolStats;
            this.processorStats = processorStats;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder();
            sb.append("\n╔════════════════════════════════════════════════════════════╗\n");
            sb.append("║  INTEGRATION TEST RESULTS                                  ║\n");
            sb.append("╚════════════════════════════════════════════════════════════╝\n\n");

            sb.append("Performance Metrics:\n");
            sb.append(String.format("  Total Frames:     %d\n", totalFrames));
            sb.append(String.format("  Total Updates:    %d\n", totalUpdates));
            sb.append(String.format("  Total Time:       %.2f seconds\n", totalTimeSeconds));
            sb.append(String.format("  Average FPS:      %.1f\n", averageFPS));
            sb.append(String.format("  Frame Time:       %.2f ms\n", 1000.0 / averageFPS));
            sb.append("\n");

            sb.append("Component Statistics:\n");
            sb.append("  Pheromone Grid:\n");
            sb.append("    ").append(pheromoneStats).append("\n");
            sb.append("  Spatial Partition:\n");
            sb.append("    ").append(spatialStats).append("\n");
            sb.append("  Object Pool:\n");
            sb.append("    ").append(poolStats).append("\n");
            if (processorStats != null) {
                sb.append("  Grid Processor:\n");
                sb.append("    ").append(processorStats).append("\n");
            }

            sb.append("\nPerformance Assessment:\n");
            sb.append("  FPS Rating:       ").append(getFPSRating()).append("\n");
            sb.append("  Optimization:     ").append(getOptimizationRating()).append("\n");

            return sb.toString();
        }

        private String getFPSRating() {
            if (averageFPS >= 60) return "✓ EXCELLENT (60+ FPS)";
            if (averageFPS >= 30) return "✓ GOOD (30-60 FPS)";
            if (averageFPS >= 15) return "○ ACCEPTABLE (15-30 FPS)";
            return "✗ POOR (<15 FPS)";
        }

        private String getOptimizationRating() {
            double parallelRate = processorStats != null ?
                processorStats.getParallelizationRate() : 0.0;
            double reuseRate = poolStats.getReuseRate();

            if (parallelRate > 0.8 && reuseRate > 0.7) {
                return "✓ EXCELLENT (High parallelization & reuse)";
            } else if (parallelRate > 0.5 && reuseRate > 0.5) {
                return "✓ GOOD (Moderate parallelization & reuse)";
            } else {
                return "○ IMPROVEMENT POSSIBLE";
            }
        }
    }

    /**
     * Main test runner
     */
    public static void main(String[] args) {
        System.out.println("╔════════════════════════════════════════════════════════════╗");
        System.out.println("║  PERFORMANCE INTEGRATION TEST                             ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝");

        // Test with different agent counts
        int[] agentCounts = {100, 500, 1000, 2000};
        int worldSize = 500;
        int testDuration = 5000; // 5 seconds per test

        for (int agentCount : agentCounts) {
            System.out.println("\n" + "=".repeat(64));
            System.out.println("Testing with " + agentCount + " agents");
            System.out.println("=".repeat(64));

            PerformanceIntegration test = new PerformanceIntegration(
                worldSize, worldSize, agentCount
            );

            IntegrationResults results = test.runTest(testDuration);
            System.out.println(results);
        }

        System.out.println("╔════════════════════════════════════════════════════════════╗");
        System.out.println("║  INTEGRATION TEST COMPLETE                                ║");
        System.out.println("╚════════════════════════════════════════════════════════════╝");
    }
}
