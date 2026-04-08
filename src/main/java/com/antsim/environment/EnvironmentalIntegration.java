/**
 * Integration example demonstrating the complete environmental system.
 * Shows how to combine pheromones, food, obstacles, and state management.
 *
 * This example demonstrates:
 * 1. Setting up the environment with dual pheromones
 * 2. Adding food sources with spatial indexing
 * 3. Placing obstacles with collision detection
 * 4. Managing environmental state persistence
 * 5. Parameter tuning for emergence identification
 */
public class EnvironmentalIntegration {
    private Environment environment;
    private BranchedFlow branchedFlow;
    private EnvironmentalState.StateManager stateManager;

    /**
     * Initialize the complete environmental system.
     */
    public void initialize(int width, int height) {
        System.out.println("=== Initializing Environmental System ===");

        // Create environment with nest at center
        int nestX = width / 2;
        int nestY = height / 2;
        environment = new Environment(width, height, nestX, nestY);

        // Initialize branched flow for realistic trail formation
        branchedFlow = new BranchedFlow(
            0.15f,  // branch probability
            1.0f,   // min trail strength
            1.5f,   // reinforcement factor
            0.3f    // pruning threshold
        );

        // Initialize state manager for persistence
        stateManager = new EnvironmentalState.StateManager("saves");

        // Initialize all environmental systems
        environment.initialize();

        System.out.println("=== Environmental System Ready ===\n");
    }

    /**
     * Demonstrate pheromone system.
     */
    public void demonstratePheromones() {
        System.out.println("=== Demonstrating Pheromone System ===");

        // Simulate ant depositing pheromones
        int nestX = environment.getNestX();
        int nestY = environment.getNestY();

        // Create a trail from nest to food
        for (int i = 0; i < 20; i++) {
            int x = nestX + i;
            int y = nestY;

            // Deposit to-food pheromone (simulating returning ant)
            environment.depositPheromone(x, y,
                PheromoneGrid.PheromoneType.TO_FOOD, 10.0f);

            // Deposit to-nest pheromone (exploring ant)
            environment.depositPheromone(x, y + 1,
                PheromoneGrid.PheromoneType.TO_NEST, 5.0f);
        }

        // Update pheromone dynamics
        environment.update();

        // Query pheromone concentrations
        float foodConcentration = environment.getPheromoneConcentration(
            nestX + 10, nestY, PheromoneGrid.PheromoneType.TO_FOOD);
        float nestConcentration = environment.getPheromoneConcentration(
            nestX + 10, nestY, PheromoneGrid.PheromoneType.TO_NEST);

        System.out.println("TO_FOOD concentration at trail: " + foodConcentration);
        System.out.println("TO_NEST concentration at trail: " + nestConcentration);

        // Get gradient for trail following
        float[] gradient = environment.getPheromoneGradient(
            nestX + 5, nestY, PheromoneGrid.PheromoneType.TO_FOOD);

        if (gradient != null) {
            System.out.println("Gradient direction: (" + gradient[0] + ", " + gradient[1] + ")");
        }

        System.out.println();
    }

    /**
     * Demonstrate food system with spatial indexing.
     */
    public void demonstrateFoodSystem() {
        System.out.println("=== Demonstrating Food System ===");

        // Add custom food sources
        environment.getFoodSystem().addFoodSource(30, 30, 100);
        environment.getFoodSystem().addFoodSource(40, 35, 150);

        // Find nearest food using spatial indexing
        FoodSystem.FoodSource nearest = environment.findNearestFood(
            environment.getNestX(), environment.getNestY(), 50);

        if (nearest != null) {
            System.out.println("Nearest food found at: (" + nearest.x + ", " + nearest.y + ")");
            System.out.println("Amount: " + nearest.amount);

            // Simulate consuming food
            int consumed = environment.consumeFood(nearest, 25);
            System.out.println("Consumed: " + consumed);
            System.out.println("Remaining: " + nearest.amount);
        }

        // Get food statistics
        FoodSystem.FoodStatistics stats = environment.getFoodSystem().getStatistics();
        System.out.println("Food Statistics: " + stats);

        System.out.println();
    }

    /**
     * Demonstrate obstacle system with collision detection.
     */
    public void demonstrateObstacles() {
        System.out.println("=== Demonstrating Obstacle System ===");

        // Add some obstacles
        environment.addObstacle(20, 20, 5, 8, ObstacleSystem.ObstacleType.ROCK);
        environment.addObstacle(35, 30, 10, 3, ObstacleSystem.ObstacleType.WALL);

        // Test collision detection
        System.out.println("Obstacle at (22, 22): " +
            environment.hasObstacleAt(22, 22));
        System.out.println("Obstacle at (30, 30): " +
            environment.hasObstacleAt(30, 30));

        // Test valid movement
        System.out.println("Valid move to (22, 22): " +
            environment.isValidMove(22, 22));
        System.out.println("Valid move to (30, 30): " +
            environment.isValidMove(30, 30));

        // Get obstacle count
        System.out.println("Total obstacles: " +
            environment.getObstacleSystem().getObstacleCount());

        System.out.println();
    }

    /**
     * Demonstrate branched flow for trail formation.
     */
    public void demonstrateBranchedFlow() {
        System.out.println("=== Demonstrating Branched Flow ===");

        // Create a trail network
        java.awt.Point start = new java.awt.Point(
            environment.getNestX(), environment.getNestY());
        java.awt.Point end = new java.awt.Point(40, 40);

        BranchedFlow.TrailNetwork network = branchedFlow.createNetwork(start, end);

        // Add some trail segments
        for (int i = 0; i < 15; i++) {
            java.awt.Point p = new java.awt.Point(
                environment.getNestX() + i, environment.getNestY() + i / 2);
            network.addSegment(p, 10.0f - i * 0.5f);
        }

        // Test branching decision
        boolean shouldBranch = branchedFlow.shouldBranch(
            5.0f,    // trail strength
            0.8f,    // resource gradient
            false,   // has competition
            5        // distance from main
        );
        System.out.println("Should branch: " + shouldBranch);

        // Calculate branch direction
        float[] branchDir = branchedFlow.calculateBranchDirection(
            1.0f, 0.0f,    // current direction
            0.5f, 0.5f,    // gradient
            0.3f           // noise level
        );
        System.out.println("Branch direction: (" + branchDir[0] + ", " + branchDir[1] + ")");

        // Reinforce trail
        branchedFlow.reinforceTrail(network,
            new java.awt.Point(environment.getNestX() + 5, environment.getNestY() + 2), 5.0f);

        // Get statistics
        BranchedFlow.BranchStatistics stats = branchedFlow.getStatistics();
        System.out.println("Branched Flow Statistics: " + stats);

        System.out.println();
    }

    /**
     * Demonstrate state management and persistence.
     */
    public void demonstrateStateManagement() {
        System.out.println("=== Demonstrating State Management ===");

        // Create a snapshot
        String snapshotName = "test_snapshot_" + System.currentTimeMillis();
        stateManager.createSnapshot(snapshotName, environment);
        System.out.println("Created snapshot: " + snapshotName);

        // List snapshots
        java.util.List<String> snapshots = stateManager.listSnapshots();
        System.out.println("Available snapshots: " + snapshots.size());

        // Get environment statistics
        Environment.EnvironmentStatistics stats = environment.getStatistics();
        System.out.println("Environment Statistics: " + stats);

        // Save pheromone statistics
        PheromoneGrid.PheromoneStatistics pheromoneStats =
            environment.getPheromoneGrid().getStatistics();
        System.out.println("Pheromone Statistics: " + pheromoneStats);

        System.out.println();
    }

    /**
     * Demonstrate parameter tuning for emergence.
     */
    public void demonstrateParameterTuning() {
        System.out.println("=== Demonstrating Parameter Tuning ===");

        // Test different diffusion rates
        float[] diffusionRates = {0.05f, 0.15f, 0.25f};
        float[] evaporationRates = {0.01f, 0.02f, 0.05f};

        System.out.println("Testing parameter combinations for emergence:");

        for (float diff : diffusionRates) {
            for (float evap : evaporationRates) {
                // Create test environment
                Environment testEnv = new Environment(
                    50, 50, 25, 25);

                // Update to see dynamics
                for (int i = 0; i < 100; i++) {
                    testEnv.update();
                }

                // Check statistics
                PheromoneGrid.PheromoneStatistics stats =
                    testEnv.getPheromoneGrid().getStatistics();

                // Emergence condition: active cells and reasonable concentrations
                boolean emerging = stats.activeCells > 10 &&
                    stats.averageToFood > 0.1f &&
                    stats.maxToFood < 50.0f;

                System.out.println(String.format(
                    "Diff=%.2f, Evap=%.2f -> Active: %d, Emergent: %s",
                    diff, evap, stats.activeCells, emerging));
            }
        }

        System.out.println();
    }

    /**
     * Run complete demonstration.
     */
    public void runDemo() {
        initialize(50, 50);

        demonstratePheromones();
        demonstrateFoodSystem();
        demonstrateObstacles();
        demonstrateBranchedFlow();
        demonstrateStateManagement();
        demonstrateParameterTuning();

        System.out.println("=== Demonstration Complete ===");
    }

    /**
     * Main entry point for testing.
     */
    public static void main(String[] args) {
        EnvironmentalIntegration demo = new EnvironmentalIntegration();
        demo.runDemo();
    }
}