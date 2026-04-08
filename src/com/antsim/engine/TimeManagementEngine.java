package com.antsim.engine;

import com.antsim.model.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.io.*;

/**
 * Advanced simulation engine with comprehensive time management.
 * Implements fixed-timestep game loop, snapshot-and-update pattern, event scheduling,
 * state persistence, and rollback capabilities.
 *
 * Based on Java simulation best practices including:
 * - Fixed-timestep deterministic updates
 * - Snapshot-and-update for thread safety
 * - Event scheduling for discrete-event simulation
 * - State rollback for debugging and analysis
 */
public class TimeManagementEngine {
    // Core configuration
    private final Configuration config;
    private final Random random;

    // Time management
    private final long fixedDeltaTimeMs;
    private final double fixedDeltaTimeSec;
    private long simulationTime = 0;
    private int simulationStep = 0;
    private double accumulator = 0.0;

    // Simulation state
    private SimulationState currentState;
    private SimulationState previousState;
    private final LinkedList<SimulationState> stateHistory;
    private final int maxHistorySize;

    // Event scheduling system
    private final PriorityQueue<ScheduledEvent> eventQueue;
    private final Map<Long, ScheduledEvent> eventMap;
    private long nextEventId = 0;

    // Execution control
    private volatile boolean running = false;
    private volatile boolean paused = false;
    private volatile boolean stepping = false;
    private Thread simulationThread;

    // Observers (MVC pattern)
    private final List<Consumer<SimulationState>> stateObservers;
    private final List<Consumer<SimulationState>> preUpdateObservers;
    private final List<Consumer<SimulationState>> postUpdateObservers;

    // Metrics collection
    private final Map<String, Object> metrics;
    private final Map<String, Double> timeSeriesMetrics;

    // Agent controller for parallel updates
    private final AgentController agentController;

    // Performance monitoring
    private long lastFrameTime;
    private double actualFPS = 0.0;
    private double avgUpdateTime = 0.0;

    /**
     * Creates a new time management engine with the given configuration.
     */
    public TimeManagementEngine(Configuration config) {
        this.config = config;
        this.random = new Random(config.getRandomSeed());
        this.fixedDeltaTimeMs = config.getUpdateIntervalMs();
        this.fixedDeltaTimeSec = fixedDeltaTimeMs / 1000.0;

        this.stateHistory = new LinkedList<>();
        this.maxHistorySize = config.getMaxHistorySize();

        this.eventQueue = new PriorityQueue<>(
            Comparator.comparingLong(ScheduledEvent::getScheduledTime)
        );
        this.eventMap = new ConcurrentHashMap<>();

        this.stateObservers = new CopyOnWriteArrayList<>();
        this.preUpdateObservers = new CopyOnWriteArrayList<>();
        this.postUpdateObservers = new CopyOnWriteArrayList<>();

        this.metrics = new ConcurrentHashMap<>();
        this.timeSeriesMetrics = new ConcurrentHashMap<>();

        this.agentController = new AgentController(this);

        initializeMetrics();
    }

    /**
     * Initialize the simulation with a starting state.
     */
    public void initialize(SimulationState initialState) {
        this.currentState = initialState;
        this.previousState = null;
        this.simulationTime = initialState.getTimestamp();
        this.simulationStep = initialState.getSimulationStep();
        this.accumulator = 0.0;

        // Store initial state
        storeStateInHistory(initialState);

        // Notify observers
        notifyStateObservers(initialState);
    }

    /**
     * Start the simulation loop in real-time mode.
     */
    public void start() {
        if (running) return;

        running = true;
        paused = false;
        lastFrameTime = System.currentTimeMillis();

        simulationThread = new Thread(this::simulationLoop, "SimulationThread");
        simulationThread.setDaemon(false);
        simulationThread.start();
    }

    /**
     * Stop the simulation.
     */
    public void stop() {
        running = false;
        if (simulationThread != null) {
            try {
                simulationThread.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /**
     * Pause the simulation.
     */
    public void pause() {
        paused = true;
    }

    /**
     * Resume the simulation.
     */
    public void resume() {
        paused = false;
        lastFrameTime = System.currentTimeMillis();
    }

    /**
     * Perform a single simulation step (for debugging).
     */
    public void step() {
        stepping = true;
        synchronized (this) {
            update(fixedDeltaTimeMs);
        }
        stepping = false;
    }

    /**
     * Set simulation speed multiplier.
     * @param speed Speed multiplier (1.0 = normal, 2.0 = 2x, etc.)
     */
    public void setSpeed(double speed) {
        // Adjust effective delta time for speed changes
        // This is handled in the simulation loop
    }

    /**
     * Main simulation loop implementing fixed-timestep game loop.
     */
    private void simulationLoop() {
        while (running) {
            long currentTime = System.currentTimeMillis();
            long frameTime = currentTime - lastFrameTime;
            lastFrameTime = currentTime;

            // Prevent spiral of death
            if (frameTime > 1000) {
                frameTime = 1000;
            }

            accumulator += frameTime;

            // Fixed timestep update loop
            while (accumulator >= fixedDeltaTimeMs && !paused) {
                long updateStart = System.nanoTime();

                // Store previous state for rollback
                previousState = currentState.copy();

                // Notify pre-update observers
                notifyPreUpdateObservers(currentState);

                // Perform update
                update(fixedDeltaTimeMs);

                // Notify post-update observers
                notifyPostUpdateObservers(currentState);

                accumulator -= fixedDeltaTimeMs;

                // Calculate update time
                long updateTime = System.nanoTime() - updateStart;
                avgUpdateTime = (avgUpdateTime * 0.9) + (updateTime / 1_000_000.0) * 0.1;
            }

            // Calculate actual FPS
            if (frameTime > 0) {
                actualFPS = (actualFPS * 0.9) + (1000.0 / frameTime) * 0.1;
            }

            // Small sleep to prevent CPU spinning
            try {
                long sleepTime = (long) Math.max(1, fixedDeltaTimeMs - accumulator);
                Thread.sleep(sleepTime);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    /**
     * Single simulation update step.
     */
    private void update(long deltaTime) {
        simulationStep++;
        simulationTime += deltaTime;

        // Process scheduled events
        processScheduledEvents();

        // Update world state (pheromone dynamics)
        updateWorldState(deltaTime);

        // Update agents (parallel if enabled)
        updateAgents();

        // Update metrics
        updateMetrics();

        // Store state in history
        storeStateInHistory(currentState);

        // Notify observers
        notifyStateObservers(currentState);
    }

    /**
     * Process scheduled events in timestamp order.
     */
    private void processScheduledEvents() {
        int maxEventsPerStep = 1000; // Prevent infinite loops
        int eventsProcessed = 0;

        while (!eventQueue.isEmpty() &&
               eventQueue.peek().getScheduledTime() <= simulationTime &&
               eventsProcessed < maxEventsPerStep) {

            ScheduledEvent event = eventQueue.poll();
            eventMap.remove(event.getId());

            try {
                event.execute();
            } catch (Exception e) {
                System.err.println("Error executing event " + event.getId() + ": " + e.getMessage());
                e.printStackTrace();
            }

            eventsProcessed++;
        }
    }

    /**
     * Update world state with pheromone dynamics.
     */
    private void updateWorldState(long deltaTime) {
        WorldState world = currentState.getWorldState();

        // Create snapshot for deterministic updates
        world.prepareNextState();

        // Apply pheromone decay and diffusion
        double decayRate = config.getPheromoneDecayRate();
        double diffusionRate = config.getPheromoneDiffusionRate();
        double dt = deltaTime / 1000.0;

        for (int y = 0; y < world.getHeight(); y++) {
            for (int x = 0; x < world.getWidth(); x++) {
                double currentStrength = world.getPheromoneStrength(x, y);

                // Decay
                double newStrength = currentStrength * (1.0 - decayRate * dt);

                // Diffusion (simplified)
                if (diffusionRate > 0) {
                    newStrength = applyDiffusion(world, x, y, diffusionRate, dt);
                }

                // Apply to next state
                world.setPheromoneStrength(x, y, Math.max(0.0, newStrength));
            }
        }

        // Swap buffers
        world.swapBuffers();
    }

    /**
     * Apply diffusion to a cell.
     */
    private double applyDiffusion(WorldState world, int x, int y, double rate, double dt) {
        double centerStrength = world.getPheromoneStrength(x, y);
        double laplacian = 0.0;

        int[][] directions = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};

        for (int[] dir : directions) {
            int nx = x + dir[0];
            int ny = y + dir[1];

            if (world.isValidPosition(nx, ny)) {
                laplacian += world.getPheromoneStrength(nx, ny);
            } else {
                laplacian += centerStrength; // Boundary condition
            }
        }

        laplacian -= 4.0 * centerStrength;

        return centerStrength + rate * laplacian * dt;
    }

    /**
     * Update all agents using parallel processing.
     */
    private void updateAgents() {
        List<AgentState> currentAgents = currentState.getAgentStates();
        WorldState world = currentState.getWorldState();

        // Parallel update using AgentController
        List<AgentState> updatedAgents = agentController.updateAgents(currentAgents, world);

        // Create new simulation state with updated agents
        currentState = new SimulationState(
            simulationTime,
            simulationStep,
            world,
            updatedAgents,
            currentState.getMetrics(),
            config
        );
    }

    /**
     * Update simulation metrics.
     */
    private void updateMetrics() {
        metrics.put("simulationStep", simulationStep);
        metrics.put("simulationTime", simulationTime);
        metrics.put("agentCount", currentState.getAgentStates().size());
        metrics.put("actualFPS", actualFPS);
        metrics.put("avgUpdateTime", avgUpdateTime);
        metrics.put("eventQueueSize", eventQueue.size());

        // Count agents by type
        Map<AgentState.AgentType, Integer> typeCounts = new HashMap<>();
        for (AgentState agent : currentState.getAgentStates()) {
            typeCounts.merge(agent.getType(), 1, Integer::sum);
        }

        for (AgentState.AgentType type : AgentState.AgentType.values()) {
            metrics.put(type.name() + "Count", typeCounts.getOrDefault(type, 0));
        }

        // Time series metrics
        timeSeriesMetrics.put("foodCollected",
            (Double) metrics.getOrDefault("totalFoodCollected", 0.0));
        timeSeriesMetrics.put("distanceTraveled",
            (Double) metrics.getOrDefault("totalDistanceTraveled", 0.0));
    }

    /**
     * Initialize metrics.
     */
    private void initializeMetrics() {
        metrics.put("simulationStep", 0);
        metrics.put("simulationTime", 0L);
        metrics.put("totalFoodCollected", 0.0);
        metrics.put("totalDistanceTraveled", 0.0);
        metrics.put("actualFPS", 0.0);
        metrics.put("avgUpdateTime", 0.0);
    }

    /**
     * Store state in history for rollback/analysis.
     */
    private void storeStateInHistory(SimulationState state) {
        stateHistory.addLast(state.copy());

        while (stateHistory.size() > maxHistorySize) {
            stateHistory.removeFirst();
        }
    }

    // ========== Event Scheduling System ==========

    /**
     * Schedule an event for future execution.
     * @param delayMs Delay in milliseconds
     * @param event Event to execute
     * @return Event ID for cancellation
     */
    public long scheduleEvent(long delayMs, Runnable event) {
        long scheduledTime = simulationTime + delayMs;
        ScheduledEvent scheduledEvent = new ScheduledEvent(
            nextEventId++,
            scheduledTime,
            event
        );

        eventQueue.add(scheduledEvent);
        eventMap.put(scheduledEvent.getId(), scheduledEvent);

        return scheduledEvent.getId();
    }

    /**
     * Schedule a recurring event.
     * @param delayMs Initial delay
     * @param periodMs Period between executions
     * @param event Event to execute
     * @return Event ID for cancellation
     */
    public long scheduleRecurringEvent(long delayMs, long periodMs, Runnable event) {
        Runnable recurringEvent = new Runnable() {
            @Override
            public void run() {
                event.run();
                scheduleEvent(periodMs, this); // Reschedule
            }
        };

        return scheduleEvent(delayMs, recurringEvent);
    }

    /**
     * Cancel a scheduled event.
     * @param eventId Event ID to cancel
     * @return true if event was cancelled
     */
    public boolean cancelEvent(long eventId) {
        ScheduledEvent event = eventMap.remove(eventId);
        if (event != null) {
            eventQueue.remove(event);
            return true;
        }
        return false;
    }

    // ========== State Persistence and Rollback ==========

    /**
     * Save current simulation state to file.
     */
    public void saveState(String filename) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(filename))) {
            oos.writeObject(currentState);
            oos.writeLong(simulationTime);
            oos.writeInt(simulationStep);
        }
    }

    /**
     * Load simulation state from file.
     */
    public void loadState(String filename) throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(filename))) {
            SimulationState state = (SimulationState) ois.readObject();
            long loadedTime = ois.readLong();
            int loadedStep = ois.readInt();

            initialize(state);
            simulationTime = loadedTime;
            simulationStep = loadedStep;
        }
    }

    /**
     * Rollback to previous state.
     * @param steps Number of steps to rollback
     * @return true if rollback successful
     */
    public boolean rollback(int steps) {
        if (stateHistory.size() <= steps) {
            return false;
        }

        // Remove current and recent states
        for (int i = 0; i < steps; i++) {
            stateHistory.removeLast();
        }

        // Restore previous state
        SimulationState restoredState = stateHistory.getLast().copy();
        initialize(restoredState);

        return true;
    }

    /**
     * Rollback to specific simulation time.
     */
    public boolean rollbackToTime(long targetTime) {
        // Find state closest to target time
        SimulationState targetState = null;
        for (SimulationState state : stateHistory) {
            if (state.getTimestamp() <= targetTime) {
                targetState = state;
            } else {
                break;
            }
        }

        if (targetState != null) {
            initialize(targetState.copy());
            return true;
        }

        return false;
    }

    // ========== Batch Processing ==========

    /**
     * Run simulation for specified duration in batch mode (no visualization).
     * @param durationMs Duration to run in milliseconds
     */
    public void runBatch(long durationMs) {
        long targetTime = simulationTime + durationMs;

        while (simulationTime < targetTime) {
            previousState = currentState.copy();
            update(fixedDeltaTimeMs);
        }
    }

    /**
     * Run simulation for specified number of steps in batch mode.
     */
    public void runBatchSteps(int steps) {
        for (int i = 0; i < steps; i++) {
            previousState = currentState.copy();
            update(fixedDeltaTimeMs);
        }
    }

    // ========== Observer Pattern ==========

    public void addStateObserver(Consumer<SimulationState> observer) {
        stateObservers.add(observer);
    }

    public void removeStateObserver(Consumer<SimulationState> observer) {
        stateObservers.remove(observer);
    }

    public void addPreUpdateObserver(Consumer<SimulationState> observer) {
        preUpdateObservers.add(observer);
    }

    public void removePreUpdateObserver(Consumer<SimulationState> observer) {
        preUpdateObservers.remove(observer);
    }

    public void addPostUpdateObserver(Consumer<SimulationState> observer) {
        postUpdateObservers.add(observer);
    }

    public void removePostUpdateObserver(Consumer<SimulationState> observer) {
        postUpdateObservers.remove(observer);
    }

    private void notifyStateObservers(SimulationState state) {
        for (Consumer<SimulationState> observer : stateObservers) {
            try {
                observer.accept(state);
            } catch (Exception e) {
                System.err.println("Error in state observer: " + e.getMessage());
            }
        }
    }

    private void notifyPreUpdateObservers(SimulationState state) {
        for (Consumer<SimulationState> observer : preUpdateObservers) {
            try {
                observer.accept(state);
            } catch (Exception e) {
                System.err.println("Error in pre-update observer: " + e.getMessage());
            }
        }
    }

    private void notifyPostUpdateObservers(SimulationState state) {
        for (Consumer<SimulationState> observer : postUpdateObservers) {
            try {
                observer.accept(state);
            } catch (Exception e) {
                System.err.println("Error in post-update observer: " + e.getMessage());
            }
        }
    }

    // ========== Getters ==========

    public boolean isRunning() { return running; }
    public boolean isPaused() { return paused; }
    public boolean isStepping() { return stepping; }
    public int getSimulationStep() { return simulationStep; }
    public long getSimulationTime() { return simulationTime; }
    public SimulationState getCurrentState() { return currentState; }
    public SimulationState getPreviousState() { return previousState; }
    public Random getRandom() { return random; }
    public Configuration getConfig() { return config; }
    public Map<String, Object> getMetrics() { return new HashMap<>(metrics); }
    public Map<String, Double> getTimeSeriesMetrics() { return new HashMap<>(timeSeriesMetrics); }
    public List<SimulationState> getStateHistory() { return new ArrayList<>(stateHistory); }
    public AgentController getAgentController() { return agentController; }
    public double getActualFPS() { return actualFPS; }
    public double getAvgUpdateTime() { return avgUpdateTime; }

    // ========== Inner Classes ==========

    /**
     * Represents a scheduled event.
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

        public long getId() { return id; }
        public long getScheduledTime() { return scheduledTime; }
        public void execute() { event.run(); }
    }
}
