package com.antsim.ml;

import java.awt.Point;
import java.util.Random;
import java.util.List;
import java.util.ArrayList;

/**
 * AntBehaviorSystem - Implements biologically-inspired ant agent behaviors
 * based on research into ant colony simulations and emergent design.
 *
 * Key features:
 * - Stochastic movement with correlated random walk
 * - State-dependent behavior (foraging, returning, exploring)
 * - Pheromone detection and deposition (dual-pheromone model)
 * - Energy system affecting behavior
 * - Memory for food source location and path integration
 * - Non-linear response to pheromone concentrations
 */
public class AntBehaviorSystem {

    // Ant states based on biological research
    public enum AntState {
        FORAGING,        // Searching for food
        RETURNING,       // Returning to nest with food
        EXPLORING,       // Random exploration without pheromone following
        FOLLOWING_TRAIL, // Actively following pheromone trail
        RESTING          // Low energy state
    }

    // Movement patterns based on research
    public enum MovementPattern {
        RANDOM_WALK,     // Brownian motion
        CORRELATED_WALK, // Direction persists with some randomness
        GOAL_DIRECTED,   // Moving toward specific target
        TRAIL_FOLLOWING  // Following pheromone gradient
    }

    // Pheromone types (dual-pheromone model from research)
    public enum PheromoneType {
        TO_FOOD,         // Deposited when returning with food
        TO_NEST,         // Deposited when exploring/finding food
        EXPLORATION      // General exploration marker
    }

    // Configuration parameters based on research
    private static final double PHEROMONE_DETECTION_THRESHOLD = 5.0;
    private static final double PHEROMONE_DEPOSIT_RATE_FOOD = 15.0;
    private static final double PHEROMONE_DEPOSIT_RATE_EXPLORE = 5.0;
    private static final double ENERGY_DECAY_RATE = 0.1;
    private static final double ENERGY_THRESHOLD = 20.0;
    private static final double CORRELATION_STRENGTH = 0.7; // For correlated random walk
    private static final double NON_LINEAR_RESPONSE = 2.0;  // Weber-like sensitivity

    private final Random random;
    private AntState currentState;
    private MovementPattern currentMovement;
    private double energy;
    private int age;

    // Memory systems
    private Point lastFoodLocation;
    private List<Point> recentPath; // For path integration
    private int pathIntegrationSteps;
    private Point nestLocation;

    // Movement state for correlated random walk
    private double lastDirection;

    // Pheromone sensitivity
    private double pheromoneSensitivity;

    public AntBehaviorSystem(Point nestLocation) {
        this.random = new Random();
        this.currentState = AntState.FORAGING;
        this.currentMovement = MovementPattern.CORRELATED_WALK;
        this.energy = 100.0;
        this.age = 0;
        this.nestLocation = new Point(nestLocation);
        this.lastDirection = random.nextDouble() * 2 * Math.PI;
        this.pheromoneSensitivity = 1.0 + (random.nextDouble() * 0.5); // Individual variation
        this.recentPath = new ArrayList<>();
        this.pathIntegrationSteps = 0;
    }

    /**
     * Main behavior update - implements state machine and decision making
     */
    public void updateBehavior(AgentContext context) {
        age++;
        decayEnergy();

        // State transitions based on biological rules
        updateState(context);

        // Execute behavior based on current state
        executeStateBehavior(context);

        // Update path integration memory
        updatePathIntegration(context.getCurrentPosition());
    }

    /**
     * State machine based on biological research
     */
    private void updateState(AgentContext context) {
        boolean hasFood = context.hasFood();
        boolean nearNest = distanceTo(context.getCurrentPosition(), nestLocation) < 10;
        boolean nearFood = context.isNearFood();
        double trailStrength = context.getMaxPheromoneStrength();

        switch (currentState) {
            case FORAGING:
                if (hasFood) {
                    currentState = AntState.RETURNING;
                    currentMovement = MovementPattern.GOAL_DIRECTED;
                    rememberFoodLocation(context.getCurrentPosition());
                } else if (trailStrength > PHEROMONE_DETECTION_THRESHOLD && energy > ENERGY_THRESHOLD) {
                    currentState = AntState.FOLLOWING_TRAIL;
                    currentMovement = MovementPattern.TRAIL_FOLLOWING;
                } else if (energy < ENERGY_THRESHOLD) {
                    currentState = AntState.RESTING;
                }
                break;

            case RETURNING:
                if (nearNest) {
                    currentState = AntState.FORAGING;
                    currentMovement = MovementPattern.CORRELATED_WALK;
                    depositFood(context);
                }
                break;

            case FOLLOWING_TRAIL:
                if (hasFood) {
                    currentState = AntState.RETURNING;
                    currentMovement = MovementPattern.GOAL_DIRECTED;
                    rememberFoodLocation(context.getCurrentPosition());
                } else if (trailStrength < PHEROMONE_DETECTION_THRESHOLD / 2) {
                    // Trail too weak, switch to exploration
                    currentState = AntState.EXPLORING;
                    currentMovement = MovementPattern.RANDOM_WALK;
                }
                break;

            case EXPLORING:
                if (hasFood) {
                    currentState = AntState.RETURNING;
                    currentMovement = MovementPattern.GOAL_DIRECTED;
                    rememberFoodLocation(context.getCurrentPosition());
                } else if (trailStrength > PHEROMONE_DETECTION_THRESHOLD) {
                    currentState = AntState.FOLLOWING_TRAIL;
                    currentMovement = MovementPattern.TRAIL_FOLLOWING;
                } else if (energy < ENERGY_THRESHOLD) {
                    currentState = AntState.RESTING;
                }
                break;

            case RESTING:
                if (energy > 80.0) {
                    currentState = AntState.FORAGING;
                    currentMovement = MovementPattern.CORRELATED_WALK;
                }
                break;
        }
    }

    /**
     * Execute behavior based on current state
     */
    private void executeStateBehavior(AgentContext context) {
        switch (currentState) {
            case FORAGING:
                executeForagingBehavior(context);
                break;
            case RETURNING:
                executeReturningBehavior(context);
                break;
            case EXPLORING:
                executeExploringBehavior(context);
                break;
            case FOLLOWING_TRAIL:
                executeTrailFollowingBehavior(context);
                break;
            case RESTING:
                executeRestingBehavior(context);
                break;
        }
    }

    /**
     * Foraging behavior - correlated random walk with pheromone detection
     */
    private void executeForagingBehavior(AgentContext context) {
        // Check for nearby pheromones with non-linear response
        Point bestPheromoneLocation = findBestPheromoneLocation(context);

        if (bestPheromoneLocation != null && shouldFollowPheromone(context)) {
            // Move toward pheromone
            moveTowards(context, bestPheromoneLocation);
            depositPheromone(context, PheromoneType.TO_NEST, PHEROMONE_DEPOSIT_RATE_EXPLORE);
        } else {
            // Correlated random walk
            performCorrelatedRandomWalk(context);

            // Occasionally deposit exploration pheromone
            if (random.nextDouble() < 0.1) {
                depositPheromone(context, PheromoneType.EXPLORATION, PHEROMONE_DEPOSIT_RATE_EXPLORE / 2);
            }
        }
    }

    /**
     * Returning behavior - goal-directed movement with strong pheromone deposition
     */
    private void executeReturningBehavior(AgentContext context) {
        // Move directly toward nest using path integration
        moveTowards(context, nestLocation);

        // Deposit strong pheromone trail (non-linear: more when returning)
        depositPheromone(context, PheromoneType.TO_FOOD, PHEROMONE_DEPOSIT_RATE_FOOD);
    }

    /**
     * Exploring behavior - pure random walk when no trails detected
     */
    private void executeExploringBehavior(AgentContext context) {
        performRandomWalk(context);

        // Light exploration pheromone deposition
        if (random.nextDouble() < 0.05) {
            depositPheromone(context, PheromoneType.EXPLORATION, PHEROMONE_DEPOSIT_RATE_EXPLORE / 3);
        }
    }

    /**
     * Trail following behavior - gradient ascent with stochastic choice
     */
    private void executeTrailFollowingBehavior(AgentContext context) {
        Point bestLocation = findBestPheromoneLocation(context);

        if (bestLocation != null) {
            // Follow gradient with some noise (stochastic choice)
            if (random.nextDouble() < 0.85) { // 85% follow gradient, 15% explore
                moveTowards(context, bestLocation);
            } else {
                performCorrelatedRandomWalk(context);
            }

            // Reinforce the trail being followed
            depositPheromone(context, PheromoneType.TO_NEST, PHEROMONE_DEPOSIT_RATE_EXPLORE);
        } else {
            // Trail lost, switch to exploration
            currentState = AntState.EXPLORING;
            currentMovement = MovementPattern.RANDOM_WALK;
        }
    }

    /**
     * Resting behavior - conserve energy
     */
    private void executeRestingBehavior(AgentContext context) {
        // Stay in place, occasionally check surroundings
        if (random.nextDouble() < 0.1) {
            // Small exploration to check for food
            performRandomWalk(context);
        }
    }

    /**
     * Correlated random walk - realistic ant movement pattern
     */
    private void performCorrelatedRandomWalk(AgentContext context) {
        // Direction persists but changes gradually (correlated walk)
        double directionChange = (random.nextDouble() - 0.5) * Math.PI / 2;
        lastDirection += directionChange;

        Point currentPos = context.getCurrentPosition();
        int newX = currentPos.x + (int) Math.round(Math.cos(lastDirection));
        int newY = currentPos.y + (int) Math.round(Math.sin(lastDirection));

        context.attemptMove(newX, newY);
    }

    /**
     * Pure random walk (Brownian motion)
     */
    private void performRandomWalk(AgentContext context) {
        Point currentPos = context.getCurrentPosition();
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}};
        int[] dir = directions[random.nextInt(directions.length)];

        context.attemptMove(currentPos.x + dir[0], currentPos.y + dir[1]);
    }

    /**
     * Goal-directed movement
     */
    private void moveTowards(AgentContext context, Point target) {
        Point currentPos = context.getCurrentPosition();
        int dx = target.x - currentPos.x;
        int dy = target.y - currentPos.y;

        // Normalize and move
        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance > 0) {
            int newX = currentPos.x + (int) Math.round(dx / distance);
            int newY = currentPos.y + (int) Math.round(dy / distance);
            context.attemptMove(newX, newY);
        }
    }

    /**
     * Find best pheromone location using non-linear response
     */
    private Point findBestPheromoneLocation(AgentContext context) {
        List<Point> neighbors = context.getNeighborPositions();
        Point bestLocation = null;
        double bestStrength = 0;

        for (Point neighbor : neighbors) {
            double strength = context.getPheromoneStrength(neighbor);

            // Non-linear response (Weber-like sensitivity)
            strength = Math.pow(strength, NON_LINEAR_RESPONSE) * pheromoneSensitivity;

            if (strength > bestStrength) {
                bestStrength = strength;
                bestLocation = neighbor;
            }
        }

        return bestLocation;
    }

    /**
     * Decide whether to follow pheromone based on individual variability
     */
    private boolean shouldFollowPheromone(AgentContext context) {
        // Individual variation in pheromone sensitivity
        double threshold = PHEROMONE_DETECTION_THRESHOLD / pheromoneSensitivity;
        return context.getMaxPheromoneStrength() > threshold;
    }

    /**
     * Deposit pheromone at current location
     */
    private void depositPheromone(AgentContext context, PheromoneType type, double amount) {
        Point currentPos = context.getCurrentPosition();

        // Vary deposition based on energy and individual characteristics
        double actualAmount = amount * (energy / 100.0) * pheromoneSensitivity;

        context.depositPheromone(currentPos, type, actualAmount);
    }

    /**
     * Energy system
     */
    private void decayEnergy() {
        energy -= ENERGY_DECAY_RATE;

        // Energy varies with state
        switch (currentState) {
            case FORAGING:
            case EXPLORING:
                energy -= ENERGY_DECAY_RATE * 0.5;
                break;
            case RETURNING:
                energy -= ENERGY_DECAY_RATE * 0.3; // Less tired when returning with food
                break;
            case RESTING:
                energy += 0.5; // Recover energy
                break;
        }

        energy = Math.max(0, Math.min(100, energy));
    }

    /**
     * Memory systems
     */
    private void rememberFoodLocation(Point location) {
        lastFoodLocation = new Point(location);
        recentPath.clear();
        pathIntegrationSteps = 0;
    }

    private void updatePathIntegration(Point position) {
        if (currentState == AntState.RETURNING) {
            // Don't record path when returning
            return;
        }

        recentPath.add(new Point(position));
        pathIntegrationSteps++;

        // Keep path limited to prevent memory issues
        if (recentPath.size() > 1000) {
            recentPath.remove(0);
        }
    }

    private void depositFood(AgentContext context) {
        context.depositFood();
        energy = Math.min(100, energy + 20); // Recover energy after depositing food
    }

    /**
     * Utility methods
     */
    private double distanceTo(Point p1, Point p2) {
        return Math.sqrt(Math.pow(p1.x - p2.x, 2) + Math.pow(p1.y - p2.y, 2));
    }

    // Getters for external access
    public AntState getCurrentState() { return currentState; }
    public MovementPattern getCurrentMovement() { return currentMovement; }
    public double getEnergy() { return energy; }
    public int getAge() { return age; }
    public Point getLastFoodLocation() { return lastFoodLocation; }

    /**
     * Context interface for ant agents to interact with environment
     */
    public interface AgentContext {
        Point getCurrentPosition();
        List<Point> getNeighborPositions();
        double getPheromoneStrength(Point location);
        double getMaxPheromoneStrength();
        boolean hasFood();
        boolean isNearFood();
        boolean attemptMove(int x, int y);
        void depositPheromone(Point location, PheromoneType type, double amount);
        void depositFood();
    }
}