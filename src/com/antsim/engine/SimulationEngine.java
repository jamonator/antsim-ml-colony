package com.antsim.engine;

import com.antsim.model.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;

/**
 * Core simulation engine implementing time management and event scheduling.
 * Supports both fixed-timestep and event-driven simulation modes.
 * Implements the simulation loop with proper time management as recommended in best practices.
 */
public class SimulationEngine {
    private final Configuration config;
    private final Random random;
    private final ExecutorService executorService;

    private SimulationState currentState;
    private int simulationStep = 0;
    private long simulationTime = 0;
    private boolean running = false;
    private boolean paused = false;

    // Event scheduling for discrete-event simulation
    private final PriorityQueue<ScheduledEvent> eventQueue;
    private long nextEventId = 0;

    // Metrics collection
    private final Map<String, Object> metrics;
    private final List<SimulationState> stateHistory;
    private final int maxHistorySize;

    // Observers for MVC pattern
    private final List<Consumer<SimulationState>> stateObservers;

    public SimulationEngine(Configuration config) {
        this.config = config;
        this.random = new Random(config.getRandomSeed());
        this.executorService = Executors.newWorkStealingPool();

        this.eventQueue = new PriorityQueue<>(
            Comparator.comparingLong(ScheduledEvent::getScheduledTime)
        );

        this.metrics = new ConcurrentHashMap<>();
        this.stateHistory = new ArrayList<>();
        this.maxHistorySize = 1000; // Keep last 1000 states for analysis

        this.stateObservers = new CopyOnWriteArrayList<>();

        initializeMetrics();
    }

    /**
     * Initialize simulation with a starting state
     */
    public void initialize(SimulationState initialState) {
        this.currentState = initialState;
        this.simulationStep = initialState.getSimulationStep();
        this.simulationTime = initialState.getTimestamp();
        notifyStateObservers(initialState);
    }

    /**
     * Start the simulation loop
     */
    public void start() {
        if (running) return;

        running = true;
        paused = false;

        Thread simulationThread = new Thread(() -> {
            long lastUpdateTime = System.currentTimeMillis();
            long accumulator = 0;
            final long fixedDeltaTime = config.getUpdateIntervalMs();

            while (running) {
                long currentTime = System.currentTimeMillis();
                long frameTime = currentTime - lastUpdateTime;
                lastUpdateTime = currentTime;

                // Prevent spiral of death
                if (frameTime > 1000) {
                    frameTime = 1000;
                }

                accumulator += frameTime;

                // Fixed timestep update loop
                while (accumulator >= fixedDeltaTime) {
                    if (!paused) {
                        update(fixedDeltaTime);
                    }
                    accumulator -= fixedDeltaTime;
                }

                try {
                    Thread.sleep(1); // Small sleep to prevent CPU spinning
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "SimulationThread");

        simulationThread.setDaemon(false);
        simulationThread.start();
    }

    /**
     * Stop the simulation
     */
    public void stop() {
        running = false;
        executorService.shutdown();
        try {
            if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                executorService.shutdownNow();
            }
        } catch (InterruptedException e) {
            executorService.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Pause the simulation
     */
    public void pause() {
        paused = true;
    }

    /**
     * Resume the simulation
     */
    public void resume() {
        paused = false;
    }

    /**
     * Single simulation step update
     */
    private void update(long deltaTime) {
        simulationStep++;
        simulationTime += deltaTime;

        // Process scheduled events
        processEvents();

        // Update world state (pheromone decay, diffusion)
        updateWorldState(deltaTime);

        // Collect metrics
        updateMetrics();

        // Notify observers
        notifyStateObservers(currentState);

        // Store state in history
        storeStateInHistory();
    }

    /**
     * Process scheduled events in timestamp order
     */
    private void processEvents() {
        while (!eventQueue.isEmpty() &&
               eventQueue.peek().getScheduledTime() <= simulationTime) {
            ScheduledEvent event = eventQueue.poll();
            try {
                event.execute();
            } catch (Exception e) {
                System.err.println("Error executing event: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    /**
     * Schedule an event for future execution
     */
    public void scheduleEvent(long delayMs, Runnable event) {
        long scheduledTime = simulationTime + delayMs;
        eventQueue.add(new ScheduledEvent(nextEventId++, scheduledTime, event));
    }

    /**
     * Update world state (pheromone dynamics)
     */
    private void updateWorldState(long deltaTime) {
        WorldState world = currentState.getWorldState();

        // Apply pheromone decay and diffusion
        // This would be the place to parallelize using Fork/Join for large worlds
        for (int y = 0; y < world.getHeight(); y++) {
            for (int x = 0; x < world.getWidth(); x++) {
                double currentStrength = world.getPheromoneStrength(x, y);

                // Decay
                double decayAmount = config.getPheromoneDecayRate() * (deltaTime / 1000.0);
                double newStrength = Math.max(0, currentStrength - decayAmount);
                world.setPheromoneStrength(x, y, newStrength);

                // Diffusion (simplified - would need proper PDE solver for accuracy)
                if (config.getPheromoneDiffusionRate() > 0) {
                    applyDiffusion(world, x, y);
                }
            }
        }
    }

    /**
     * Apply pheromone diffusion to neighboring cells
     */
    private void applyDiffusion(WorldState world, int x, int y) {
        double centerStrength = world.getPheromoneStrength(x, y);
        double diffusionRate = config.getPheromoneDiffusionRate();

        int[][] directions = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

        for (int[] dir : directions) {
            int nx = x + dir[0];
            int ny = y + dir[1];

            if (world.isValidPosition(nx, ny)) {
                double neighborStrength = world.getPheromoneStrength(nx, ny);
                double diffusion = (centerStrength - neighborStrength) * diffusionRate;

                world.addPheromone(nx, ny, diffusion);
                world.addPheromone(x, y, -diffusion);
            }
        }
    }

    /**
     * Update simulation metrics
     */
    private void updateMetrics() {
        metrics.put("simulationStep", simulationStep);
        metrics.put("simulationTime", simulationTime);
        metrics.put("agentCount", currentState.getAgentStates().size());

        // Count agents by type
        Map<AgentState.AgentType, Integer> typeCounts = new HashMap<>();
        for (AgentState agent : currentState.getAgentStates()) {
            typeCounts.merge(agent.getType(), 1, Integer::sum);
        }

        for (AgentState.AgentType type : AgentState.AgentType.values()) {
            metrics.put(type.name() + "Count", typeCounts.getOrDefault(type, 0));
        }

        // Count food-carrying agents
        long carryingCount = currentState.getAgentStates().stream()
            .filter(AgentState::isCarryingFood)
            .count();
        metrics.put("agentsCarryingFood", carryingCount);
    }

    /**
     * Initialize metrics
     */
    private void initializeMetrics() {
        metrics.put("simulationStep", 0);
        metrics.put("simulationTime", 0);
        metrics.put("totalFoodCollected", 0);
        metrics.put("totalDistanceTraveled", 0);
    }

    /**
     * Store state in history for analysis
     */
    private void storeStateInHistory() {
        stateHistory.add(currentState.copy());
        if (stateHistory.size() > maxHistorySize) {
            stateHistory.remove(0);
        }
    }

    /**
     * Register an observer to be notified of state changes
     */
    public void addStateObserver(Consumer<SimulationState> observer) {
        stateObservers.add(observer);
    }

    /**
     * Remove an observer
     */
    public void removeStateObserver(Consumer<SimulationState> observer) {
        stateObservers.remove(observer);
    }

    /**
     * Notify all observers of state change
     */
    private void notifyStateObservers(SimulationState state) {
        for (Consumer<SimulationState> observer : stateObservers) {
            try {
                observer.accept(state);
            } catch (Exception e) {
                System.err.println("Error notifying observer: " + e.getMessage());
            }
        }
    }

    // Getters
    public boolean isRunning() { return running; }
    public boolean isPaused() { return paused; }
    public int getSimulationStep() { return simulationStep; }
    public long getSimulationTime() { return simulationTime; }
    public SimulationState getCurrentState() { return currentState; }
    public Map<String, Object> getMetrics() { return new HashMap<>(metrics); }
    public List<SimulationState> getStateHistory() { return new ArrayList<>(stateHistory); }
    public Random getRandom() { return random; }
    public Configuration getConfig() { return config; }

    /**
     * Inner class representing a scheduled event
     */
    private static class ScheduledEvent {
        private final long id;
        private final long scheduledTime;
        private final Runnable event;

        public ScheduledEvent(long id, long scheduledTime, Runnable event) {
            this.id = id;
            this.scheduledTime = scheduledTime;
            this.event = event;
        }

        public long getScheduledTime() { return scheduledTime; }
        public void execute() { event.run(); }
    }
}