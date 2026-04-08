package com.antsim.experiment;

import com.antsim.engine.SimulationEngine;
import com.antsim.model.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Manages simulation experiments including parameter sweeps and multiple replications.
 * Implements the experiment/analysis layer from the layered architecture.
 * Supports batch runs and systematic parameter exploration.
 */
public class ExperimentRunner {
    private final List<ExperimentResult> results;
    private final ExecutorService executorService;

    public ExperimentRunner() {
        this.results = new CopyOnWriteArrayList<>();
        this.executorService = Executors.newFixedThreadPool(
            Runtime.getRuntime().availableProcessors()
        );
    }

    /**
     * Run a single experiment with the given configuration
     */
    public ExperimentResult runExperiment(String name, Configuration config, long durationMs) {
        System.out.println("Starting experiment: " + name);
        long startTime = System.currentTimeMillis();

        try {
            // Create simulation engine
            SimulationEngine engine = new SimulationEngine(config);

            // Create initial state
            SimulationState initialState = createInitialState(config);
            engine.initialize(initialState);

            // Metrics collector
            MetricsCollector collector = new MetricsCollector();
            engine.addStateObserver(collector);

            // Run simulation
            engine.start();

            // Wait for specified duration
            Thread.sleep(durationMs);

            // Stop simulation
            engine.stop();

            // Collect results
            ExperimentResult result = collector.generateResult(name, config);
            results.add(result);

            System.out.println("Completed experiment: " + name + " in " +
                (System.currentTimeMillis() - startTime) + "ms");

            return result;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Experiment interrupted: " + name, e);
        } catch (Exception e) {
            throw new RuntimeException("Experiment failed: " + name, e);
        }
    }

    /**
     * Run multiple replications of the same experiment for statistical validity
     */
    public List<ExperimentResult> runReplications(String name, Configuration config,
                                                   long durationMs, int replications) {
        System.out.println("Running " + replications + " replications of: " + name);

        List<ExperimentResult> replicationResults = new ArrayList<>();

        for (int i = 0; i < replications; i++) {
            // Vary the random seed for each replication
            Configuration configWithSeed = new Configuration.Builder()
                .worldWidth(config.getWorldWidth())
                .worldHeight(config.getWorldHeight())
                .tileSize(config.getTileSize())
                .updateIntervalMs(config.getUpdateIntervalMs())
                .pheromoneDecayRate(config.getPheromoneDecayRate())
                .pheromoneDiffusionRate(config.getPheromoneDiffusionRate())
                .initialWorkerCount(config.getInitialWorkerCount())
                .initialNurseCount(config.getInitialNurseCount())
                .antSpeed(config.getAntSpeed())
                .randomMovementProbability(config.getRandomMovementProbability())
                .initialFoodSources(config.getInitialFoodSources())
                .foodAmountPerSource(config.getFoodAmountPerSource())
                .foodEnergyValue(config.getFoodEnergyValue())
                .nestX(config.getNestX())
                .nestY(config.getNestY())
                .nestRadius(config.getNestRadius())
                .randomSeed(config.getRandomSeed() + i)
                .build();

            ExperimentResult result = runExperiment(
                name + "_rep" + i,
                configWithSeed,
                durationMs
            );

            replicationResults.add(result);
        }

        System.out.println("Completed all replications for: " + name);
        return replicationResults;
    }

    /**
     * Run a parameter sweep across a range of values
     */
    public Map<String, List<ExperimentResult>> runParameterSweep(
        String baseName,
        Configuration baseConfig,
        String parameterName,
        ParameterValues parameterValues,
        long durationMs
    ) {
        System.out.println("Running parameter sweep for: " + parameterName);

        Map<String, List<ExperimentResult>> sweepResults = new ConcurrentHashMap<>();

        List<Configuration> configurations = parameterValues.applyToConfigurations(baseConfig);

        // Run experiments in parallel
        List<Future<ExperimentResult>> futures = new ArrayList<>();

        for (int i = 0; i < configurations.size(); i++) {
            Configuration config = configurations.get(i);
            String experimentName = baseName + "_" + parameterName + "_" + i;

            Future<ExperimentResult> future = executorService.submit(() ->
                runExperiment(experimentName, config, durationMs)
            );

            futures.add(future);
        }

        // Collect results
        for (int i = 0; i < futures.size(); i++) {
            try {
                ExperimentResult result = futures.get(i).get();
                String key = parameterValues.getValueLabel(i);
                sweepResults.computeIfAbsent(key, k -> new ArrayList<>()).add(result);
            } catch (InterruptedException | ExecutionException e) {
                System.err.println("Error in parameter sweep experiment " + i + ": " + e.getMessage());
            }
        }

        System.out.println("Completed parameter sweep for: " + parameterName);
        return sweepResults;
    }

    /**
     * Create initial simulation state
     */
    private SimulationState createInitialState(Configuration config) {
        WorldState world = new WorldState(config.getWorldWidth(), config.getWorldHeight());
        List<AgentState> agents = new ArrayList<>();
        Map<String, Object> metrics = new HashMap<>();

        // Create nest
        createNest(world, config.getNestX(), config.getNestY(), config.getNestRadius());

        // Spawn food
        spawnFood(world, config.getInitialFoodSources(), config.getFoodAmountPerSource(), config);

        // Spawn worker ants
        int agentId = 0;
        for (int i = 0; i < config.getInitialWorkerCount(); i++) {
            AgentState agent = new AgentState.Builder()
                .id(agentId++)
                .x(config.getNestX())
                .y(config.getNestY())
                .type(AgentState.AgentType.WORKER)
                .build();
            agents.add(agent);
        }

        // Spawn queen
        AgentState queen = new AgentState.Builder()
            .id(agentId++)
            .x(config.getNestX())
            .y(config.getNestY())
            .type(AgentState.AgentType.QUEEN)
            .build();
        agents.add(queen);

        // Spawn nurse ants
        for (int i = 0; i < config.getInitialNurseCount(); i++) {
            AgentState agent = new AgentState.Builder()
                .id(agentId++)
                .x(config.getNestX())
                .y(config.getNestY())
                .type(AgentState.AgentType.NURSE)
                .build();
            agents.add(agent);
        }

        return new SimulationState(
            0,
            0,
            world,
            agents,
            metrics,
            config
        );
    }

    /**
     * Create nest area
     */
    private void createNest(WorldState world, int centerX, int centerY, int radius) {
        for (int y = centerY - radius; y <= centerY + radius; y++) {
            for (int x = centerX - radius; x <= centerX + radius; x++) {
                if (world.isValidPosition(x, y)) {
                    double distance = Math.sqrt((x - centerX) * (x - centerX) +
                                               (y - centerY) * (y - centerY));
                    if (distance <= radius) {
                        world.setTileType(x, y, WorldState.TileType.TUNNEL);
                    }
                }
            }
        }
    }

    /**
     * Spawn food sources randomly
     */
    private void spawnFood(WorldState world, int count, int amountPerSource, Configuration config) {
        Random random = new Random(config.getRandomSeed());

        for (int i = 0; i < count; i++) {
            int x = random.nextInt(world.getWidth());
            int y = random.nextInt(world.getHeight());

            // Avoid spawning too close to nest
            double distToNest = Math.sqrt(
                (x - config.getNestX()) * (x - config.getNestX()) +
                (y - config.getNestY()) * (y - config.getNestY())
            );

            if (distToNest > config.getNestRadius() + 10) {
                world.setTileType(x, y, WorldState.TileType.FOOD);
                world.setFoodAmount(x, y, amountPerSource);
            }
        }
    }

    /**
     * Get all experiment results
     */
    public List<ExperimentResult> getResults() {
        return new ArrayList<>(results);
    }

    /**
     * Save results to file
     */
    public void saveResults(String filename) throws IOException {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("Experiment Results");
            writer.println("==================");
            writer.println();

            for (ExperimentResult result : results) {
                writer.println("Experiment: " + result.getName());
                writer.println("Configuration: " + result.getConfig());
                writer.println("Duration: " + result.getDurationMs() + "ms");
                writer.println("Final Metrics: " + result.getFinalMetrics());
                writer.println();
            }
        }
    }

    /**
     * Shutdown the experiment runner
     */
    public void shutdown() {
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(10, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Interface for parameter values in sweeps
     */
    public interface ParameterValues {
        List<Configuration> applyToConfigurations(Configuration base);
        String getValueLabel(int index);
    }

    /**
     * Metrics collector for experiments
     */
    private static class MetricsCollector implements Consumer<SimulationState> {
        private final List<Map<String, Object>> metricSnapshots;
        private long startTime;

        public MetricsCollector() {
            this.metricSnapshots = new ArrayList<>();
            this.startTime = System.currentTimeMillis();
        }

        @Override
        public void accept(SimulationState state) {
            metricSnapshots.add(new HashMap<>(state.getMetrics()));
        }

        public ExperimentResult generateResult(String name, Configuration config) {
            long endTime = System.currentTimeMillis();
            Map<String, Object> finalMetrics = metricSnapshots.isEmpty() ?
                new HashMap<>() : metricSnapshots.get(metricSnapshots.size() - 1);

            return new ExperimentResult(
                name,
                config,
                endTime - startTime,
                finalMetrics,
                metricSnapshots
            );
        }
    }
}