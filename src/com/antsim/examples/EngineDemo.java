package com.antsim.examples;

import com.antsim.engine.*;
import com.antsim.model.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Comprehensive demonstration of the TimeManagementEngine and SimulationIntegrator.
 * Shows real-time visualization, batch processing, state persistence, and rollback.
 */
public class EngineDemo {
    private final TimeManagementEngine engine;
    private final SimulationIntegrator integrator;
    private final Renderer renderer;

    public EngineDemo() {
        // Create configuration
        Configuration config = new Configuration.Builder()
            .worldWidth(800)
            .worldHeight(600)
            .updateIntervalMs(16) // ~60 FPS
            .pheromoneDecayRate(0.02)
            .pheromoneDiffusionRate(0.1)
            .initialAgentCount(100)
            .maxHistorySize(500)
            .randomSeed(42)
            .build();

        // Create engine
        this.engine = new TimeManagementEngine(config);
        this.integrator = new SimulationIntegrator(engine);
        this.renderer = new Renderer(engine, integrator);

        // Initialize simulation
        SimulationState initialState = integrator.createInitialState();
        engine.initialize(initialState);
    }

    /**
     * Run real-time visualization demo.
     */
    public void runRealTimeDemo() {
        System.out.println("Starting real-time visualization demo...");
        System.out.println("Press 'q' to quit, 'p' to pause, 's' to step");

        // Register renderer as observer
        engine.addStateObserver(state -> renderer.render(state));

        // Start engine
        engine.start();

        // Console for simple commands
        try (Scanner scanner = new Scanner(System.in)) {
            while (engine.isRunning()) {
                String input = scanner.nextLine().trim().toLowerCase();

                switch (input) {
                    case "q":
                        engine.stop();
                        break;
                    case "p":
                        if (engine.isPaused()) {
                            engine.resume();
                            System.out.println("Resumed");
                        } else {
                            engine.pause();
                            System.out.println("Paused");
                        }
                        break;
                    case "s":
                        engine.step();
                        System.out.println("Stepped to: " + engine.getSimulationStep());
                        break;
                    case "stats":
                        printStatistics();
                        break;
                    default:
                        System.out.println("Unknown command: " + input);
                }
            }
        }
    }

    /**
     * Run batch processing demo.
     */
    public void runBatchDemo() {
        System.out.println("Starting batch processing demo...");

        long startTime = System.currentTimeMillis();

        // Run for 10 simulated seconds
        engine.runBatch(10000);

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;

        System.out.println("Batch processing completed in " + duration + "ms");
        System.out.println("Final state:");
        printStatistics();
    }

    /**
     * Run state persistence demo.
     */
    public void runPersistenceDemo() {
        System.out.println("Starting state persistence demo...");

        try {
            // Run for some time
            System.out.println("Running simulation for 5 seconds...");
            engine.runBatch(5000);

            // Save state
            String filename = "simulation_state.ser";
            System.out.println("Saving state to " + filename + "...");
            engine.saveState(filename);
            System.out.println("State saved successfully");

            // Run more
            System.out.println("Running for another 3 seconds...");
            engine.runBatch(3000);
            System.out.println("Step: " + engine.getSimulationStep());

            // Load state
            System.out.println("Loading state from " + filename + "...");
            engine.loadState(filename);
            System.out.println("State loaded. Step: " + engine.getSimulationStep());

            // Continue from loaded state
            System.out.println("Continuing from loaded state...");
            engine.runBatch(2000);
            System.out.println("Final step: " + engine.getSimulationStep());

        } catch (IOException | ClassNotFoundException e) {
            System.err.println("Error in persistence demo: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Run rollback demo.
     */
    public void runRollbackDemo() {
        System.out.println("Starting rollback demo...");

        // Run for some time
        System.out.println("Running simulation for 10 seconds...");
        engine.runBatch(10000);
        System.out.println("Current step: " + engine.getSimulationStep());
        printStatistics();

        // Rollback 100 steps
        System.out.println("\nRolling back 100 steps...");
        boolean success = engine.rollback(100);
        System.out.println("Rollback " + (success ? "successful" : "failed"));
        System.out.println("Step after rollback: " + engine.getSimulationStep());
        printStatistics();

        // Rollback to specific time
        System.out.println("\nRolling back to 5 seconds...");
        success = engine.rollbackToTime(5000);
        System.out.println("Rollback " + (success ? "successful" : "failed"));
        System.out.println("Step after rollback: " + engine.getSimulationStep());
        printStatistics();
    }

    /**
     * Run event scheduling demo.
     */
    public void runEventSchedulingDemo() {
        System.out.println("Starting event scheduling demo...");

        // Schedule one-time events
        engine.scheduleEvent(1000, () -> {
            System.out.println("Event at 1s: Spawning extra ants!");
            spawnExtraAnts(10);
        });

        engine.scheduleEvent(3000, () -> {
            System.out.println("Event at 3s: Adding food sources!");
            addFoodSources(5);
        });

        engine.scheduleEvent(5000, () -> {
            System.out.println("Event at 5s: Obstacle course!");
            addObstacleCourse();
        });

        // Schedule recurring event
        engine.scheduleRecurringEvent(2000, 2000, () -> {
            System.out.println("Recurring event: Statistics update");
            printStatistics();
        });

        // Run in real-time to see events
        engine.start();

        try {
            Thread.sleep(10000); // Run for 10 seconds
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        engine.stop();
    }

    /**
     * Run parallel processing demo.
     */
    public void runParallelProcessingDemo() {
        System.out.println("Starting parallel processing demo...");

        // Test with different agent counts
        int[] agentCounts = {100, 500, 1000, 2000};

        for (int count : agentCounts) {
            System.out.println("\nTesting with " + count + " agents...");

            // Create new configuration
            Configuration config = new Configuration.Builder()
                .worldWidth(800)
                .worldHeight(600)
                .updateIntervalMs(16)
                .initialAgentCount(count)
                .randomSeed(42)
                .build();

            TimeManagementEngine testEngine = new TimeManagementEngine(config);
            SimulationIntegrator testIntegrator = new SimulationIntegrator(testEngine);
            testEngine.initialize(testIntegrator.createInitialState());

            // Run for 1 second and measure performance
            long startTime = System.nanoTime();
            testEngine.runBatch(1000);
            long endTime = System.nanoTime();

            double duration = (endTime - startTime) / 1_000_000.0;
            System.out.printf("  Duration: %.2fms%n", duration);
            System.out.printf("  Avg update time: %.2fms%n", testEngine.getAvgUpdateTime());
            System.out.printf("  Steps: %d%n", testEngine.getSimulationStep());

            testEngine.stop();
        }
    }

    /**
     * Run comprehensive integration demo.
     */
    public void runComprehensiveDemo() {
        System.out.println("=== AntSim Comprehensive Engine Demo ===\n");

        // 1. Real-time visualization
        System.out.println("1. Real-time Visualization Demo");
        runRealTimeDemo();

        // 2. Batch processing
        System.out.println("\n2. Batch Processing Demo");
        runBatchDemo();

        // 3. State persistence
        System.out.println("\n3. State Persistence Demo");
        runPersistenceDemo();

        // 4. Rollback
        System.out.println("\n4. Rollback Demo");
        runRollbackDemo();

        // 5. Event scheduling
        System.out.println("\n5. Event Scheduling Demo");
        runEventSchedulingDemo();

        // 6. Parallel processing
        System.out.println("\n6. Parallel Processing Demo");
        runParallelProcessingDemo();

        System.out.println("\n=== Demo Complete ===");
    }

    // ========== Helper Methods ==========

    private void printStatistics() {
        System.out.println("\n=== Simulation Statistics ===");
        System.out.println("Step: " + engine.getSimulationStep());
        System.out.println("Time: " + engine.getSimulationTime() + "ms");
        System.out.println("FPS: " + String.format("%.1f", engine.getActualFPS()));
        System.out.println("Avg Update: " + String.format("%.2fms", engine.getAvgUpdateTime()));

        Map<String, Object> stats = integrator.getStatistics();
        System.out.println("Agents: " + stats.get("activeAnts"));
        System.out.println("Food Sources: " + stats.get("foodSourceCount"));
        System.out.println("Obstacles: " + stats.get("obstacleCount"));
        System.out.println("Pheromone Coverage: " +
            String.format("%.1f%%", stats.get("pheromoneCoverage")));

        if (stats.containsKey("totalFoodCollected")) {
            System.out.println("Food Collected: " +
                String.format("%.0f", stats.get("totalFoodCollected")));
        }

        System.out.println("=============================\n");
    }

    private void spawnExtraAnts(int count) {
        for (int i = 0; i < count; i++) {
            int id = engine.getCurrentState().getAgentStates().size() + i;
            int x = engine.getConfig().getWorldWidth() / 2;
            int y = engine.getConfig().getWorldHeight() / 2;

            RealisticAnt ant = new RealisticAnt(id, x, y,
                new AntBehaviorSystem.AgentContext(
                    integrator.getPheromoneGrid(),
                    integrator.getFoodSystem(),
                    integrator.getObstacleSystem()
                ),
                engine.getRandom()
            );

            integrator.addAnt(ant);
        }
        System.out.println("  Spawned " + count + " new ants");
    }

    private void addFoodSources(int count) {
        Random random = engine.getRandom();
        for (int i = 0; i < count; i++) {
            int x = random.nextInt(engine.getConfig().getWorldWidth());
            int y = random.nextInt(engine.getConfig().getWorldHeight());
            integrator.getFoodSystem().addFoodSource(x, y, 50 + random.nextInt(100));
        }
        System.out.println("  Added " + count + " food sources");
    }

    private void addObstacleCourse() {
        // Add a wall
        int wallX = engine.getConfig().getWorldWidth() / 2;
        int wallY = engine.getConfig().getWorldHeight() / 3;
        integrator.getObstacleSystem().addObstacle(wallX - 50, wallY, 100, 10,
            ObstacleSystem.ObstacleType.WALL);
        System.out.println("  Added obstacle course");
    }

    // ========== Inner Classes ==========

    /**
     * Simple renderer for console output.
     */
    private static class Renderer implements Consumer<SimulationState> {
        private final TimeManagementEngine engine;
        private final SimulationIntegrator integrator;
        private long lastRenderTime = 0;

        public Renderer(TimeManagementEngine engine, SimulationIntegrator integrator) {
            this.engine = engine;
            this.integrator = integrator;
        }

        @Override
        public void accept(SimulationState state) {
            // Limit console output
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastRenderTime < 1000) { // Once per second
                return;
            }
            lastRenderTime = currentTime;

            // Simple ASCII visualization
            System.out.printf("\r[Step: %d | Time: %dms | FPS: %.1f | Agents: %d]    ",
                engine.getSimulationStep(),
                engine.getSimulationTime(),
                engine.getActualFPS(),
                state.getAgentStates().size()
            );
        }

        public void render(SimulationState state) {
            accept(state);
        }
    }

    // ========== Main Entry Point ==========

    public static void main(String[] args) {
        EngineDemo demo = new EngineDemo();

        if (args.length > 0) {
            switch (args[0].toLowerCase()) {
                case "realtime":
                    demo.runRealTimeDemo();
                    break;
                case "batch":
                    demo.runBatchDemo();
                    break;
                case "persistence":
                    demo.runPersistenceDemo();
                    break;
                case "rollback":
                    demo.runRollbackDemo();
                    break;
                case "events":
                    demo.runEventSchedulingDemo();
                    break;
                case "parallel":
                    demo.runParallelProcessingDemo();
                    break;
                case "all":
                default:
                    demo.runComprehensiveDemo();
                    break;
            }
        } else {
            demo.runComprehensiveDemo();
        }
    }
}
