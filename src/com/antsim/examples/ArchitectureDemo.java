package com.antsim.examples;

import com.antsim.engine.*;
import com.antsim.experiment.*;
import com.antsim.model.*;
import com.antsim.util.*;

/**
 * Demonstration of the new layered simulation architecture.
 * Shows how to set up and run simulations using the structured approach.
 */
public class ArchitectureDemo {

    public static void main(String[] args) {
        System.out.println("=== AntSim Layered Architecture Demo ===\n");

        // Example 1: Basic simulation setup
        System.out.println("1. Basic Simulation Setup");
        basicSimulationExample();

        System.out.println("\n2. Parameter Sweep Experiment");
        parameterSweepExample();

        System.out.println("\n3. State Persistence");
        statePersistenceExample();

        System.out.println("\n=== Demo Complete ===");
    }

    /**
     * Example 1: Basic simulation with custom configuration
     */
    private static void basicSimulationExample() {
        // Create custom configuration
        Configuration config = new Configuration.Builder()
            .worldWidth(100)
            .worldHeight(100)
            .initialWorkerCount(20)
            .pheromoneDecayRate(0.5)
            .randomSeed(42L)
            .build();

        // Initialize simulation engine
        SimulationEngine engine = new SimulationEngine(config);

        // Create initial world state
        WorldState world = new WorldState(config.getWorldWidth(), config.getWorldHeight());

        // Create nest
        createNest(world, config.getNestX(), config.getNestY(), config.getNestRadius());

        // Spawn some food
        spawnFood(world, 10, 100, config);

        // Create agents
        java.util.List<AgentState> agents = createAgents(config);

        // Create initial simulation state
        SimulationState initialState = new SimulationState(
            0,  // timestamp
            0,  // simulation step
            world,
            agents,
            new java.util.HashMap<>(),
            config
        );

        // Initialize engine
        engine.initialize(initialState);

        // Add a simple observer to track progress
        engine.addStateObserver(state -> {
            if (state.getSimulationStep() % 100 == 0) {
                System.out.printf("Step %d: %d agents%n",
                    state.getSimulationStep(),
                    state.getAgentStates().size());
            }
        });

        // Run simulation for a short time
        System.out.println("Starting simulation...");
        engine.start();

        try {
            Thread.sleep(2000); // Run for 2 seconds
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        engine.stop();
        System.out.println("Simulation stopped");
    }

    /**
     * Example 2: Parameter sweep to explore different configurations
     */
    private static void parameterSweepExample() {
        ExperimentRunner runner = new ExperimentRunner();

        // Create base configuration
        Configuration baseConfig = Configuration.createForTesting();

        // Define parameter values for pheromone decay rate
        ExperimentRunner.ParameterValues decaySweep = new ExperimentRunner.ParameterValues() {
            @Override
            public java.util.List<Configuration> applyToConfigurations(Configuration base) {
                java.util.List<Configuration> configs = new java.util.ArrayList<>();

                for (int i = 1; i <= 5; i++) {
                    configs.add(new Configuration.Builder(base)
                        .pheromoneDecayRate(i * 0.2)  // 0.2, 0.4, 0.6, 0.8, 1.0
                        .build());
                }

                return configs;
            }

            @Override
            public String getValueLabel(int index) {
                return String.format("decay_%.1f", (index + 1) * 0.2);
            }
        };

        // Run parameter sweep
        System.out.println("Running parameter sweep...");
        java.util.Map<String, java.util.List<ExperimentResult>> results =
            runner.runParameterSweep(
                "pheromone_decay_study",
                baseConfig,
                "pheromoneDecayRate",
                decaySweep,
                5000 // 5 seconds per experiment
            );

        // Analyze results
        System.out.println("\nResults Summary:");
        for (java.util.Map.Entry<String, java.util.List<ExperimentResult>> entry : results.entrySet()) {
            String label = entry.getKey();
            ExperimentResult result = entry.getValue().get(0);

            System.out.printf("%s: Steps=%d, Agents=%d%n",
                label,
                result.getMetricAsInt("simulationStep").orElse(0),
                result.getMetricAsInt("agentCount").orElse(0));
        }

        runner.shutdown();
    }

    /**
     * Example 3: Saving and loading simulation states
     */
    private static void statePersistenceExample() {
        System.out.println("Demonstrating state persistence...");

        // Create a simple simulation state
        Configuration config = Configuration.createForTesting();
        WorldState world = new WorldState(config.getWorldWidth(), config.getWorldHeight());

        SimulationState originalState = new SimulationState(
            System.currentTimeMillis(),
            1000,
            world,
            new java.util.ArrayList<>(),
            new java.util.HashMap<>(),
            config
        );

        // Serialize to file
        String filename = "simulation_state.dat";

        try {
            System.out.println("Saving state to " + filename);
            StateSerializer.serialize(originalState, filename);

            // Load it back
            System.out.println("Loading state from " + filename);
            SimulationState loadedState = StateSerializer.deserialize(filename);

            System.out.println("Successfully saved and loaded state:");
            System.out.println("  Original step: " + originalState.getSimulationStep());
            System.out.println("  Loaded step: " + loadedState.getSimulationStep());

            // Cleanup
            new java.io.File(filename).delete();

        } catch (Exception e) {
            System.err.println("Error during persistence demo: " + e.getMessage());
        }
    }

    // Helper methods

    private static void createNest(WorldState world, int centerX, int centerY, int radius) {
        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if (world.isValidPosition(x, y)) {
                    double distance = Math.sqrt(
                        (x - centerX) * (x - centerX) +
                        (y - centerY) * (y - centerY)
                    );
                    if (distance <= radius) {
                        world.setTileType(x, y, WorldState.TileType.TUNNEL);
                    }
                }
            }
        }
    }

    private static void spawnFood(WorldState world, int count, int amountPerSource,
                                  Configuration config) {
        java.util.Random random = new java.util.Random(config.getRandomSeed());

        for (int i = 0; i < count; i++) {
            int x = random.nextInt(world.getWidth());
            int y = random.nextInt(world.getHeight());

            double distToNest = Math.sqrt(
                (x - config.getNestX()) * (x - config.getNestX()) +
                (y - config.getNestY()) * (y - config.getNestY())
            );

            if (distToNest > config.getNestRadius() + 5) {
                world.setTileType(x, y, WorldState.TileType.FOOD);
                world.setFoodAmount(x, y, amountPerSource);
            }
        }
    }

    private static java.util.List<AgentState> createAgents(Configuration config) {
        java.util.List<AgentState> agents = new java.util.ArrayList<>();
        int nextId = 0;

        // Create queen
        agents.add(new AgentState.Builder()
            .id(nextId++)
            .x(config.getNestX())
            .y(config.getNestY())
            .type(AgentState.AgentType.QUEEN)
            .build());

        // Create workers
        for (int i = 0; i < config.getInitialWorkerCount(); i++) {
            agents.add(new AgentState.Builder()
                .id(nextId++)
                .x(config.getNestX())
                .y(config.getNestY())
                .type(AgentState.AgentType.WORKER)
                .build());
        }

        // Create nurses
        for (int i = 0; i < config.getInitialNurseCount(); i++) {
            agents.add(new AgentState.Builder()
                .id(nextId++)
                .x(config.getNestX())
                .y(config.getNestY())
                .type(AgentState.AgentType.NURSE)
                .build());
        }

        return agents;
    }
}