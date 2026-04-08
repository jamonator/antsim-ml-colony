package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * EnvironmentalObstaclesScenario - Environmental barriers and obstacles
 *
 * Generates scenarios with various obstacles that require ants to navigate
 * around barriers, creating realistic pathfinding and avoidance behaviors.
 */
public class EnvironmentalObstaclesScenario {

    private Random random = new Random(48);
    private List<Obstacle> obstacles = new ArrayList<>();
    private double nestX = 400;
    private double nestY = 300;

    public EnvironmentalObstaclesScenario() {
        initializeObstacles();
    }

    /**
     * Initialize environmental obstacles
     */
    private void initializeObstacles() {
        // Create various types of obstacles
        // Rock formations (impassable)
        obstacles.add(new Obstacle(200, 200, 60, ObstacleType.ROCK));
        obstacles.add(new Obstacle(600, 400, 50, ObstacleType.ROCK));
        obstacles.add(new Obstacle(300, 500, 40, ObstacleType.ROCK));

        // Water barriers (require detour)
        obstacles.add(new Obstacle(100, 300, 80, ObstacleType.WATER));
        obstacles.add(new Obstacle(700, 250, 70, ObstacleType.WATER));

        // Dense vegetation (slows movement)
        obstacles.add(new Obstacle(500, 150, 90, ObstacleType.VEGETATION));
        obstacles.add(new Obstacle(150, 450, 85, ObstacleType.VEGETATION));
    }

    /**
     * Configure ant for obstacle navigation scenario
     */
    public void configureAntForObstacleNavigation(Ant ant, String behaviorType) {
        switch (behaviorType) {
            case "FORAGING":
                configureForForagingAroundObstacles(ant);
                break;
            case "RETURNING":
                configureForReturningAroundObstacles(ant);
                break;
            case "EXPLORING":
                configureForExploringAroundObstacles(ant);
                break;
            default:
                configureForForagingAroundObstacles(ant);
        }
    }

    /**
     * Configure ant for foraging with obstacles
     */
    private void configureForForagingAroundObstacles(Ant ant) {
        // Place ant away from obstacles, seeking food
        boolean validPosition = false;
        int attempts = 0;

        while (!validPosition && attempts < 50) {
            ant.x = 50 + (int)(random.nextDouble() * 700);
            ant.y = 50 + (int)(random.nextDouble() * 500);

            if (!isInsideObstacle(ant.x, ant.y) && !isNearNest(ant.x, ant.y)) {
                validPosition = true;
            }
            attempts++;
        }

        // Set velocity away from obstacles
        double[] avoidanceVector = calculateAvoidanceVector(ant.x, ant.y);
        ant.lastDX = avoidanceVector[0] * 1.5;
        ant.lastDY = avoidanceVector[1] * 1.5;

        ant.carryingFood = false;
        ant.hasFoodPath = false;
    }

    /**
     * Configure ant for returning with food around obstacles
     */
    private void configureForReturningAroundObstacles(Ant ant) {
        // Place ant away from nest but with food
        boolean validPosition = false;
        int attempts = 0;

        while (!validPosition && attempts < 50) {
            ant.x = 200 + (int)(random.nextDouble() * 400);
            ant.y = 150 + (int)(random.nextDouble() * 300);

            if (!isInsideObstacle(ant.x, ant.y)) {
                validPosition = true;
            }
            attempts++;
        }

        // Calculate path to nest avoiding obstacles
        double[] pathToNest = calculateAvoidancePathToNest(ant.x, ant.y);
        ant.lastDX = pathToNest[0] * 2.0;
        ant.lastDY = pathToNest[1] * 2.0;

        ant.carryingFood = true;
    }

    /**
     * Configure ant for exploring around obstacles
     */
    private void configureForExploringAroundObstacles(Ant ant) {
        // Place ant near obstacle edge for exploration
        Obstacle targetObstacle = obstacles.get(random.nextInt(obstacles.size()));

        double angle = random.nextDouble() * Math.PI * 2;
        double distance = targetObstacle.radius + 10 + random.nextDouble() * 30;

        ant.x = (int)(targetObstacle.x + Math.cos(angle) * distance);
        ant.y = (int)(targetObstacle.y + Math.sin(angle) * distance);

        // Tangential movement along obstacle edge
        ant.lastDX = -Math.sin(angle) * 1.2;
        ant.lastDY = Math.cos(angle) * 1.2;

        ant.carryingFood = false;
    }

    /**
     * Calculate avoidance vector to move away from obstacles
     */
    private double[] calculateAvoidanceVector(int x, int y) {
        double avoidX = 0;
        double avoidY = 0;

        for (Obstacle obstacle : obstacles) {
            double dx = x - obstacle.x;
            double dy = y - obstacle.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance < obstacle.radius + 30) {
                // Add repulsion vector
                double strength = 1.0 - (distance / (obstacle.radius + 30));
                avoidX += (dx / distance) * strength;
                avoidY += (dy / distance) * strength;
            }
        }

        // Normalize
        double magnitude = Math.sqrt(avoidX * avoidX + avoidY * avoidY);
        if (magnitude > 0) {
            return new double[]{avoidX / magnitude, avoidY / magnitude};
        }

        // Random direction if no obstacles nearby
        double angle = random.nextDouble() * Math.PI * 2;
        return new double[]{Math.cos(angle), Math.sin(angle)};
    }

    /**
     * Calculate path to nest avoiding obstacles
     */
    private double[] calculateAvoidancePathToNest(int x, int y) {
        double dx = nestX - x;
        double dy = nestY - y;
        double distanceToNest = Math.sqrt(dx * dx + dy * dy);

        // Start with direct path
        double pathX = dx / distanceToNest;
        double pathY = dy / distanceToNest;

        // Add avoidance for obstacles
        double[] avoidance = calculateAvoidanceVector(x, y);

        // Blend direct path with avoidance
        pathX = pathX * 0.6 + avoidance[0] * 0.4;
        pathY = pathY * 0.6 + avoidance[1] * 0.4;

        // Normalize
        double magnitude = Math.sqrt(pathX * pathX + pathY * pathY);
        if (magnitude > 0) {
            return new double[]{pathX / magnitude, pathY / magnitude};
        }

        return new double[]{pathX, pathY};
    }

    /**
     * Update simulation state
     */
    public void updateSimulation(List<Ant> ants) {
        for (Ant ant : ants) {
            // Check if ant needs to avoid obstacle
            if (isNearObstacle(ant.x, ant.y)) {
                // Adjust movement to avoid obstacle
                double[] avoidance = calculateAvoidanceVector(ant.x, ant.y);

                // Blend current velocity with avoidance
                ant.lastDX = ant.lastDX * 0.7 + avoidance[0] * 1.5;
                ant.lastDY = ant.lastDY * 0.7 + avoidance[1] * 1.5;

                // Normalize speed
                double speed = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);
                if (speed > 2.5) {
                    ant.lastDX = (ant.lastDX / speed) * 2.5;
                    ant.lastDY = (ant.lastDY / speed) * 2.5;
                }
            }

            // Update position
            ant.x += ant.lastDX;
            ant.y += ant.lastDY;

            // Keep in bounds
            ant.x = Math.max(10, Math.min(790, ant.x));
            ant.y = Math.max(10, Math.min(590, ant.y));
        }
    }

    /**
     * Check if position is inside obstacle
     */
    private boolean isInsideObstacle(int x, int y) {
        for (Obstacle obstacle : obstacles) {
            double distance = Math.sqrt(Math.pow(x - obstacle.x, 2) + Math.pow(y - obstacle.y, 2));
            if (distance < obstacle.radius) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if position is near obstacle
     */
    private boolean isNearObstacle(int x, int y) {
        for (Obstacle obstacle : obstacles) {
            double distance = Math.sqrt(Math.pow(x - obstacle.x, 2) + Math.pow(y - obstacle.y, 2));
            if (distance < obstacle.radius + 20) {
                return true;
            }
        }
        return false;
    }

    /**
     * Check if position is near nest
     */
    private boolean isNearNest(int x, int y) {
        double distance = Math.sqrt(Math.pow(x - nestX, 2) + Math.pow(y - nestY, 2));
        return distance < 80;
    }

    /**
     * Get ground truth behavior considering obstacles
     */
    public String getGroundTruthBehavior(Ant ant) {
        if (ant.carryingFood) {
            return "RETURNING_WITH_FOOD";
        }

        double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

        if (velocity < 0.3 && ant.idleTime > 20) {
            return "IDLE";
        }

        if (isNearObstacle(ant.x, ant.y)) {
            double[] avoidance = calculateAvoidanceVector(ant.x, ant.y);
            double avoidanceAlignment = (ant.lastDX * avoidance[0] + ant.lastDY * avoidance[1]) /
                Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

            if (avoidanceAlignment > 0.5) {
                return "EXPLORING"; // Navigating around obstacles
            }
        }

        if (velocity > 1.5) {
            double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

            if (distanceToNest < 100) {
                return "NEST_BOUND";
            } else {
                return "FORAGING";
            }
        }

        return "EXPLORING";
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("obstacleCount", obstacles.size());

        Map<String, Integer> typeCounts = new HashMap<>();
        for (Obstacle obs : obstacles) {
            typeCounts.merge(obs.type.name(), 1, Integer::sum);
        }
        stats.put("obstacleTypes", typeCounts);

        return stats;
    }

    /**
     * Obstacle representation
     */
    private static class Obstacle {
        double x, y;
        double radius;
        ObstacleType type;

        public Obstacle(double x, double y, double radius, ObstacleType type) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.type = type;
        }
    }

    /**
     * Obstacle types
     */
    private enum ObstacleType {
        ROCK,      // Impassable
        WATER,     // Requires long detour
        VEGETATION // Slows movement
    }
}
