package com.antsim.agents;

import com.antsim.core.AntPathfinder;
import com.antsim.core.GamePanel;
import com.antsim.environment.Tile;
import com.antsim.ml.AntBehaviorSystem;
import java.awt.Point;

import java.awt.Point;
import java.util.List;
import java.util.ArrayList;
import java.util.Random;

/**
 * RealisticAnt - Enhanced ant agent implementing biologically-inspired behaviors
 *
 * This class integrates the AntBehaviorSystem with the existing simulation architecture,
 * providing ants with realistic behaviors based on research into ant colony simulations.
 *
 * Key improvements over basic Ant:
 * - State machine with realistic behavior transitions
 * - Correlated random walk for natural movement
 * - Dual-pheromone system (to-food and to-nest)
 * - Energy system affecting behavior
 * - Memory for food sources and path integration
 * - Non-linear response to pheromone concentrations
 * - Individual variability in behavior
 */
public class RealisticAnt {
    public int x, y;
    private final AntPathfinder pathfinder;
    private final AntBehaviorSystem behaviorSystem;
    private boolean carryingFood;
    private final Random random;
    private final long id;

    // Pheromone tracking
    private int currentTrailID;
    private static int nextTrailID = 1;

    // Statistics for analysis
    private int stepsTaken;
    private int foodCollected;
    private double totalDistanceTraveled;

    public RealisticAnt(int x, int y, AntPathfinder pathfinder) {
        this.x = x;
        this.y = y;
        this.pathfinder = pathfinder;
        Point nestLocation = new Point(pathfinder.getNestX(), pathfinder.getNestY());
        this.behaviorSystem = new AntBehaviorSystem(nestLocation);
        this.carryingFood = false;
        this.random = new Random();
        this.id = System.currentTimeMillis() + random.nextInt(1000);
        this.currentTrailID = -1;
        this.stepsTaken = 0;
        this.foodCollected = 0;
        this.totalDistanceTraveled = 0;
    }

    /**
     * Main update method - integrates behavior system with simulation
     */
    public void update(Tile[][] world) {
        // Create context for behavior system
        BehaviorContext context = new BehaviorContext(world);

        // Update behavior system
        behaviorSystem.updateBehavior(context);

        // Update position based on behavior
        stepsTaken++;
    }

    /**
     * Implementation of AgentContext for behavior system
     */
    private class BehaviorContext implements AntBehaviorSystem.AgentContext {
        private final Tile[][] world;

        BehaviorContext(Tile[][] world) {
            this.world = world;
        }

        @Override
        public Point getCurrentPosition() {
            return new Point(x, y);
        }

        @Override
        public List<Point> getNeighborPositions() {
            List<Point> neighbors = new ArrayList<>();
            int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};

            for (int[] dir : directions) {
                int nx = x + dir[0];
                int ny = y + dir[1];
                if (isValid(world, nx, ny)) {
                    neighbors.add(new Point(nx, ny));
                }
            }
            return neighbors;
        }

        @Override
        public double getPheromoneStrength(Point location) {
            if (isValid(world, location.x, location.y)) {
                return world[location.x][location.y].pheromoneStrength;
            }
            return 0;
        }

        @Override
        public double getMaxPheromoneStrength() {
            double maxStrength = 0;
            List<Point> neighbors = getNeighborPositions();

            for (Point neighbor : neighbors) {
                double strength = getPheromoneStrength(neighbor);
                if (strength > maxStrength) {
                    maxStrength = strength;
                }
            }
            return maxStrength;
        }

        @Override
        public boolean hasFood() {
            return carryingFood;
        }

        @Override
        public boolean isNearFood() {
            List<Point> neighbors = getNeighborPositions();
            for (Point neighbor : neighbors) {
                if (isValid(world, neighbor.x, neighbor.y) &&
                    world[neighbor.x][neighbor.y].type == Tile.Type.FOOD &&
                    world[neighbor.x][neighbor.y].foodAmount > 0) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean attemptMove(int newX, int newY) {
            if (!isValid(world, newX, newY)) {
                return false;
            }

            Tile targetTile = world[newX][newY];

            // Check if can move based on tile type
            boolean canMove = false;
            switch (targetTile.type) {
                case TUNNEL:
                    canMove = true;
                    break;
                case DIRT:
                    // Can dig through dirt with some probability
                    if (random.nextDouble() < 0.3) {
                        targetTile.type = Tile.Type.TUNNEL;
                        GamePanel.totalTilesDug++;
                        canMove = true;
                    }
                    break;
                case FOOD:
                    canMove = true;
                    break;
            }

            if (canMove) {
                // Record distance traveled
                double distance = Math.sqrt(Math.pow(newX - x, 2) + Math.pow(newY - y, 2));
                totalDistanceTraveled += distance;

                // Check for food pickup
                if (!carryingFood && targetTile.type == Tile.Type.FOOD && targetTile.foodAmount > 0) {
                    pickupFood(targetTile, newX, newY);
                }

                // Move
                x = newX;
                y = newY;
                return true;
            }

            return false;
        }

        @Override
        public void depositPheromone(Point location, AntBehaviorSystem.PheromoneType type, double amount) {
            if (isValid(world, location.x, location.y)) {
                Tile tile = world[location.x][location.y];

                // Update pheromone strength
                tile.pheromoneStrength = Math.min(100, tile.pheromoneStrength + amount);

                // Update trail ID
                if (currentTrailID == -1) {
                    currentTrailID = nextTrailID++;
                }
                tile.addPheromoneTrailID(currentTrailID);
            }
        }

        @Override
        public void depositFood() {
            carryingFood = false;
            foodCollected++;
            GamePanel.totalFoodCollected++;
            System.out.println("[*] Ant " + id + " deposited food. Total collected: " + foodCollected);
        }

        private void pickupFood(Tile tile, int foodX, int foodY) {
            carryingFood = true;
            tile.foodAmount--;

            if (tile.foodAmount <= 0) {
                tile.type = Tile.Type.TUNNEL;
            }

            System.out.println("[*] Ant " + id + " picked up food at (" + foodX + "," + foodY + ")");

            // Set trail ID if not already set
            if (currentTrailID == -1) {
                currentTrailID = nextTrailID++;
            }
        }
    }

    /**
     * Fallback method for compatibility with existing code
     * Uses pathfinding for goal-directed movement
     */
    public List<int[]> findPathTo(Tile[][] world, int targetX, int targetY) {
        return pathfinder.findPathToNest(world, x, y);
    }

    /**
     * Clear cached paths (e.g., after world resize)
     */
    public void clearPath() {
        // Paths are handled internally by behavior system
    }

    /**
     * Get ant color based on state
     */
    public java.awt.Color getColor() {
        AntBehaviorSystem.AntState state = behaviorSystem.getCurrentState();

        // Color coding based on state and food-carrying status
        if (carryingFood) {
            return java.awt.Color.YELLOW; // Carrying food
        }

        switch (state) {
            case FORAGING:
                return java.awt.Color.RED;
            case RETURNING:
                return java.awt.Color.ORANGE;
            case EXPLORING:
                return java.awt.Color.PINK;
            case FOLLOWING_TRAIL:
                return java.awt.Color.MAGENTA;
            case RESTING:
                return java.awt.Color.GRAY;
            default:
                return java.awt.Color.RED;
        }
    }

    /**
     * Check if this ant is a queen (always false for worker ants)
     */
    public boolean isQueen() {
        return false;
    }

    /**
     * Get stop time (not used in realistic ant, but kept for compatibility)
     */
    public long getStopTime() {
        return 0;
    }

    /**
     * Utility method to check if position is valid
     */
    private boolean isValid(Tile[][] world, int x, int y) {
        return x >= 0 && y >= 0 && x < world.length && y < world[0].length;
    }

    // Getters for statistics and state
    public AntBehaviorSystem.AntState getCurrentState() {
        return behaviorSystem.getCurrentState();
    }

    public double getEnergy() {
        return behaviorSystem.getEnergy();
    }

    public int getAge() {
        return behaviorSystem.getAge();
    }

    public int getStepsTaken() {
        return stepsTaken;
    }

    public int getFoodCollected() {
        return foodCollected;
    }

    public double getTotalDistanceTraveled() {
        return totalDistanceTraveled;
    }

    public long getId() {
        return id;
    }

    /**
     * Get detailed behavior information for debugging/analysis
     */
    public String getBehaviorInfo() {
        return String.format(
            "Ant %d | State: %s | Energy: %.1f | Age: %d | Steps: %d | Food: %d | Distance: %.1f",
            id, getCurrentState(), getEnergy(), getAge(), stepsTaken, foodCollected, totalDistanceTraveled
        );
    }
}
