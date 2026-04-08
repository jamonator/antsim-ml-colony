package com.antsim.engine;

import com.antsim.model.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Integration layer that connects the TimeManagementEngine with all simulation components.
 * Coordinates ant behavior, environmental systems, and rendering.
 *
 * This class provides the bridge between:
 * - Time management engine
 * - Ant behavior system (RealisticAnt, AntBehaviorSystem)
 * - Environmental systems (PheromoneGrid, FoodSystem, ObstacleSystem)
 * - Rendering system (HighPerformanceRenderer)
 */
public class SimulationIntegrator {
    private final TimeManagementEngine engine;
    private final Configuration config;

    // Component references
    private PheromoneGrid pheromoneGrid;
    private FoodSystem foodSystem;
    private ObstacleSystem obstacleSystem;
    private Environment integratedEnvironment;

    // Agent management
    private final Map<Integer, RealisticAnt> antAgents;
    private final AntColonyManager colonyManager;

    // Event scheduling
    private final Map<Integer, List<Long>> agentEventIds;

    /**
     * Creates a new simulation integrator.
     */
    public SimulationIntegrator(TimeManagementEngine engine) {
        this.engine = engine;
        this.config = engine.getConfig();
        this.antAgents = new ConcurrentHashMap<>();
        this.colonyManager = new AntColonyManager();
        this.agentEventIds = new ConcurrentHashMap<>();

        initializeComponents();
        registerObservers();
        setupEventHandlers();
    }

    /**
     * Initialize all simulation components.
     */
    private void initializeComponents() {
        int width = config.getWorldWidth();
        int height = config.getWorldHeight();

        // Initialize environmental systems
        this.pheromoneGrid = new PheromoneGrid(width, height,
            config.getPheromoneDecayRate(), config.getPheromoneDiffusionRate());

        this.foodSystem = new FoodSystem(width, height,
            width / 2, height / 2, // nest location
            FoodSystem.DistributionPattern.CLUSTERED,
            40); // 40 food sources

        this.obstacleSystem = new ObstacleSystem(width, height);
        obstacleSystem.generateRandomObstacles(15); // 15 random obstacles

        // Create integrated environment
        this.integratedEnvironment = new Environment(
            pheromoneGrid, foodSystem, obstacleSystem
        );

        // Initialize colony manager
        colonyManager.initialize(width / 2, height / 2, 100); // 100 initial ants
    }

    /**
     * Register observers for state changes.
     */
    private void registerObservers() {
        // Post-update observer to synchronize components
        engine.addPostUpdateObserver(this::synchronizeComponents);

        // Pre-update observer to prepare next state
        engine.addPreUpdateObserver(this::prepareNextUpdate);
    }

    /**
     * Setup event handlers for simulation events.
     */
    private void setupEventHandlers() {
        // Schedule food regeneration
        engine.scheduleRecurringEvent(
            10000, // initial delay 10s
            30000, // every 30s
            this::regenerateFood
        );

        // Schedule pheromone diffusion
        engine.scheduleRecurringEvent(
            100, // initial delay 100ms
            100, // every 100ms
            this::diffusePheromones
        );
    }

    /**
     * Synchronize components after each update.
     */
    private void synchronizeComponents(SimulationState state) {
        // Update pheromone grid from world state
        WorldState world = state.getWorldState();
        syncPheromoneGrid(world);

        // Update agent positions
        syncAgentPositions(state.getAgentStates());

        // Update colony statistics
        updateColonyStatistics(state);
    }

    /**
     * Prepare next update cycle.
     */
    private void prepareNextUpdate(SimulationState state) {
        // Prepare double buffers
        state.getWorldState().prepareNextState();
        pheromoneGrid.prepareNextState();
    }

    /**
     * Synchronize pheromone grid with world state.
     */
    private void syncPheromoneGrid(WorldState world) {
        for (int y = 0; y < world.getHeight(); y++) {
            for (int x = 0; x < world.getWidth(); x++) {
                double strength = world.getPheromoneStrength(x, y);
                pheromoneGrid.setPheromoneStrength(x, y, strength);
            }
        }
    }

    /**
     * Synchronize agent positions.
     */
    private void syncAgentPositions(List<AgentState> agentStates) {
        for (AgentState state : agentStates) {
            RealisticAnt ant = antAgents.get(state.getId());
            if (ant != null) {
                ant.updatePosition(state.getX(), state.getY());
                ant.setCarryingFood(state.isCarryingFood());
            }
        }
    }

    /**
     * Update colony statistics.
     */
    private void updateColonyStatistics(SimulationState state) {
        long carryingCount = state.getAgentStates().stream()
            .filter(AgentState::isCarryingFood)
            .count();

        colonyManager.updateForagingStatistics(
            (int) carryingCount,
            state.getAgentStates().size()
        );
    }

    /**
     * Create initial simulation state with all components.
     */
    public SimulationState createInitialState() {
        int width = config.getWorldWidth();
        int height = config.getWorldHeight();

        // Create world state
        WorldState world = new WorldState(width, height);

        // Add food sources to world
        for (FoodSystem.FoodSource food : foodSystem.getFoodSources()) {
            world.setFoodAmount(food.x, food.y, food.amount);
            world.setTileType(food.x, food.y, WorldState.TileType.FOOD);
        }

        // Add obstacles to world
        for (ObstacleSystem.Obstacle obstacle : obstacleSystem.getObstacles()) {
            for (int y = obstacle.y; y < obstacle.y + obstacle.height; y++) {
                for (int x = obstacle.x; x < obstacle.x + obstacle.width; x++) {
                    world.setTileType(x, y, WorldState.TileType.OBSTACLE);
                }
            }
        }

        // Create nest location
        int nestX = width / 2;
        int nestY = height / 2;
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                world.setTileType(nestX + dx, nestY + dy, WorldState.TileType.TUNNEL);
            }
        }

        // Create initial agents
        List<AgentState> agents = createInitialAgents(nestX, nestY);

        // Create simulation state
        Map<String, Object> metrics = new HashMap<>();
        metrics.put("simulationStep", 0);
        metrics.put("simulationTime", 0L);

        return new SimulationState(
            0, // timestamp
            0, // simulation step
            world,
            agents,
            metrics,
            config
        );
    }

    /**
     * Create initial ant agents.
     */
    private List<AgentState> createInitialAgents(int nestX, int nestY) {
        List<AgentState> agents = new ArrayList<>();
        int numAgents = config.getInitialAgentCount();

        for (int i = 0; i < numAgents; i++) {
            int id = i;
            int x = nestX;
            int y = nestY;

            AgentState agent = new AgentState.Builder()
                .id(id)
                .x(x)
                .y(y)
                .type(AgentState.AgentType.WORKER)
                .carryingFood(false)
                .build();

            agents.add(agent);

            // Create RealisticAnt for this agent
            RealisticAnt ant = new RealisticAnt(id, x, y,
                new AntBehaviorSystem.AgentContext(
                    pheromoneGrid, foodSystem, obstacleSystem
                ),
                engine.getRandom()
            );

            antAgents.put(id, ant);

            // Register agent behavior with controller
            engine.getAgentController().registerBehavior(id,
                new AgentController.AgentBehavior() {
                    @Override
                    public AgentState update(AgentState current, WorldState world, Random random) {
                        return updateAgentBehavior(current, ant, world);
                    }
                });
        }

        return agents;
    }

    /**
     * Update agent behavior using RealisticAnt.
     */
    private AgentState updateAgentBehavior(AgentState current, RealisticAnt ant,
                                          WorldState world) {
        // Update ant behavior
        ant.update(integratedEnvironment);

        // Create new agent state
        AgentState.Builder builder = current.toBuilder()
            .x(ant.getX())
            .y(ant.getY())
            .carryingFood(ant.isCarryingFood());

        // Update pheromone deposition
        if (ant.isCarryingFood()) {
            // Deposit TO_FOOD pheromone
            pheromoneGrid.depositPheromone(
                ant.getX(), ant.getY(),
                PheromoneGrid.PheromoneType.TO_FOOD,
                ant.getPheromoneDepositAmount()
            );
        } else {
            // Deposit TO_NEST pheromone
            pheromoneGrid.depositPheromone(
                ant.getX(), ant.getY(),
                PheromoneGrid.PheromoneType.TO_NEST,
                ant.getPheromoneDepositAmount() * 0.5
            );
        }

        // Check for food pickup
        if (!ant.isCarryingFood()) {
            FoodSystem.FoodSource food = foodSystem.findNearestFood(
                ant.getX(), ant.getY(), 5);
            if (food != null && food.x == ant.getX() && food.y == ant.getY()) {
                int consumed = foodSystem.consumeFood(food, 1);
                if (consumed > 0) {
                    builder.carryingFood(true);
                    ant.setCarryingFood(true);
                }
            }
        }

        // Check for food deposit at nest
        if (ant.isCarryingFood()) {
            int nestX = config.getWorldWidth() / 2;
            int nestY = config.getWorldHeight() / 2;
            if (Math.abs(ant.getX() - nestX) < 3 && Math.abs(ant.getY() - nestY) < 3) {
                builder.carryingFood(false);
                ant.setCarryingFood(false);

                // Update metrics
                Map<String, Object> metrics = engine.getMetrics();
                metrics.put("totalFoodCollected",
                    (Double) metrics.getOrDefault("totalFoodCollected", 0.0) + 1.0);
            }
        }

        return builder.build();
    }

    /**
     * Regenerate food sources periodically.
     */
    private void regenerateFood() {
        // Remove depleted sources
        foodSystem.cleanupDepletedSources();

        // Add new sources if below threshold
        if (foodSystem.getFoodSources().size() < 30) {
            foodSystem.regenerateFood(10);
        }
    }

    /**
     * Diffuse pheromones using PDE solver.
     */
    private void diffusePheromones() {
        pheromoneGrid.update();
    }

    // ========== Public API ==========

    /**
     * Get the integrated environment.
     */
    public Environment getEnvironment() {
        return integratedEnvironment;
    }

    /**
     * Get the pheromone grid.
     */
    public PheromoneGrid getPheromoneGrid() {
        return pheromoneGrid;
    }

    /**
     * Get the food system.
     */
    public FoodSystem getFoodSystem() {
        return foodSystem;
    }

    /**
     * Get the obstacle system.
     */
    public ObstacleSystem getObstacleSystem() {
        return obstacleSystem;
    }

    /**
     * Get the colony manager.
     */
    public AntColonyManager getColonyManager() {
        return colonyManager;
    }

    /**
     * Get an ant agent by ID.
     */
    public RealisticAnt getAnt(int id) {
        return antAgents.get(id);
    }

    /**
     * Get all ant agents.
     */
    public Collection<RealisticAnt> getAllAnts() {
        return antAgents.values();
    }

    /**
     * Add a new ant to the simulation.
     */
    public void addAnt(RealisticAnt ant) {
        antAgents.put(ant.getId(), ant);
    }

    /**
     * Remove an ant from the simulation.
     */
    public void removeAnt(int id) {
        antAgents.remove(id);
    }

    /**
     * Get simulation statistics.
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();

        // Engine metrics
        stats.putAll(engine.getMetrics());

        // Colony statistics
        stats.putAll(colonyManager.getColonyStatistics());

        // Environmental statistics
        stats.put("foodSourceCount", foodSystem.getFoodSources().size());
        stats.put("obstacleCount", obstacleSystem.getObstacles().size());
        stats.put("pheromoneCoverage", pheromoneGrid.getActiveCellPercentage());

        // Agent statistics
        stats.put("activeAnts", antAgents.size());

        return stats;
    }
}
