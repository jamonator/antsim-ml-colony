package com.antsim.neural;

/**
 * Sensory Input Processor for Neural Ant Controllers
 *
 * Converts ant state and environment information into standardized
 * neural network input features. Optimized for real-time processing
 * of 10,000+ concurrent ants.
 *
 * Input Features (20 dimensions):
 * [0-3]: Pheromone strength in 4 directions (N, S, E, W)
 * [4-7]: Food detection in 4 directions
 * [8-11]: Obstacle detection in 4 directions
 * [12]: Current pheromone strength at location
 * [13]: Distance to nearest food
 * [14]: Distance to nest
 * [15]: Current energy level
 * [16]: Whether carrying food
 * [17]: Nearby ant count (crowding)
 * [18]: Random exploration bias
 * [19]: Time since last food pickup
 *
 * @author AntSim Project
 * @version 1.0
 */
public class AntSensoryInputProcessor {

    // Direction vectors for sensory processing
    private static final int[][] DIRECTIONS = {
        {0, -1},  // North
        {0, 1},   // South
        {1, 0},   // East
        {-1, 0}   // West
    };

    // Reusable input buffer to avoid allocations
    private final double[] inputBuffer;
    private final int maxDistance;

    /**
     * Creates a new sensory input processor
     *
     * @param maxDistance Maximum sensing distance for food/nest detection
     */
    public AntSensoryInputProcessor(int maxDistance) {
        this.inputBuffer = new double[20]; // Standard 20-dimensional input
        this.maxDistance = maxDistance;
    }

    /**
     * Creates a new sensory input processor with default sensing distance
     */
    public AntSensoryInputProcessor() {
        this(50); // Default 50 tile sensing distance
    }

    /**
     * Process ant state and environment into neural network inputs
     * Optimized for speed: minimal allocations, efficient computations
     *
     * @param antState Current ant state
     * @param environment Environment state
     * @return Normalized sensory input array [20 features]
     */
    public double[] processSensoryInput(AntState antState, EnvironmentState environment) {
        int x = antState.x;
        int y = antState.y;

        // [0-3]: Pheromone strength in 4 directions
        for (int d = 0; d < 4; d++) {
            int nx = x + DIRECTIONS[d][0];
            int ny = y + DIRECTIONS[d][1];
            inputBuffer[d] = sensePheromone(nx, ny, environment);
        }

        // [4-7]: Food detection in 4 directions
        for (int d = 0; d < 4; d++) {
            int nx = x + DIRECTIONS[d][0];
            int ny = y + DIRECTIONS[d][1];
            inputBuffer[4 + d] = senseFood(nx, ny, environment);
        }

        // [8-11]: Obstacle detection in 4 directions
        for (int d = 0; d < 4; d++) {
            int nx = x + DIRECTIONS[d][0];
            int ny = y + DIRECTIONS[d][1];
            inputBuffer[8 + d] = senseObstacle(nx, ny, environment);
        }

        // [12]: Current pheromone strength at location
        inputBuffer[12] = sensePheromone(x, y, environment);

        // [13]: Distance to nearest food (normalized)
        inputBuffer[13] = normalizeDistance(environment.getNearestFoodDistance(x, y), maxDistance);

        // [14]: Distance to nest (normalized)
        inputBuffer[14] = normalizeDistance(environment.getNestDistance(x, y), maxDistance);

        // [15]: Current energy level (normalized)
        inputBuffer[15] = antState.energy / 100.0; // Assume max energy is 100

        // [16]: Whether carrying food
        inputBuffer[16] = antState.hasFood ? 1.0 : 0.0;

        // [17]: Nearby ant count (crowding)
        inputBuffer[17] = normalizeCount(environment.getNearbyAntCount(x, y, 5), 10);

        // [18]: Random exploration bias
        inputBuffer[18] = Math.random();

        // [19]: Time since last food pickup (normalized)
        inputBuffer[19] = normalizeDistance(antState.timeSinceLastFood, 1000);

        return inputBuffer;
    }

    /**
     * Sense pheromone strength at given location
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param environment Environment state
     * @return Normalized pheromone strength [0,1]
     */
    private double sensePheromone(int x, int y, EnvironmentState environment) {
        double strength = environment.getPheromoneStrength(x, y);
        return Math.min(1.0, strength / 1000.0); // Normalize to [0,1]
    }

    /**
     * Sense food presence at given location
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param environment Environment state
     * @return Food presence [0,1]
     */
    private double senseFood(int x, int y, EnvironmentState environment) {
        return environment.hasFood(x, y) ? 1.0 : 0.0;
    }

    /**
     * Sense obstacle presence at given location
     *
     * @param x X coordinate
     * @param y Y coordinate
     * @param environment Environment state
     * @return Obstacle presence [0,1]
     */
    private double senseObstacle(int x, int y, EnvironmentState environment) {
        return environment.isObstacle(x, y) ? 1.0 : 0.0;
    }

    /**
     * Normalize distance to [0,1] range
     *
     * @param distance Actual distance
     * @param maxDistance Maximum distance for normalization
     * @return Normalized distance [0,1]
     */
    private double normalizeDistance(int distance, int maxDistance) {
        return Math.min(1.0, (double) distance / maxDistance);
    }

    /**
     * Normalize count to [0,1] range
     *
     * @param count Actual count
     * @param maxCount Maximum count for normalization
     * @return Normalized count [0,1]
     */
    private double normalizeCount(int count, int maxCount) {
        return Math.min(1.0, (double) count / maxCount);
    }

    /**
     * Get the input buffer (for direct access without reallocation)
     *
     * @return Internal input buffer array
     */
    public double[] getInputBuffer() {
        return inputBuffer;
    }

    /**
     * Ant state representation
     */
    public static class AntState {
        public int x;
        public int y;
        public double energy;
        public boolean hasFood;
        public int timeSinceLastFood;

        public AntState(int x, int y) {
            this.x = x;
            this.y = y;
            this.energy = 100.0;
            this.hasFood = false;
            this.timeSinceLastFood = 0;
        }
    }

    /**
     * Environment state interface
     * Implement this to provide environment information to neural controllers
     */
    public interface EnvironmentState {
        /**
         * Get pheromone strength at location
         */
        double getPheromoneStrength(int x, int y);

        /**
         * Check if location has food
         */
        boolean hasFood(int x, int y);

        /**
         * Check if location is an obstacle
         */
        boolean isObstacle(int x, int y);

        /**
         * Get distance to nearest food
         */
        int getNearestFoodDistance(int x, int y);

        /**
         * Get distance to nest
         */
        int getNestDistance(int x, int y);

        /**
         * Check if location is the nest
         */
        boolean isNest(int x, int y);

        /**
         * Get count of nearby ants
         */
        int getNearbyAntCount(int x, int y, int radius);
    }
}