package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * TrailFollowingScenario - Specialized scenario for TRAIL_FOLLOWING behavior
 *
 * Generates scenarios where ants follow pheromone trails, creating realistic
 * trail-following behavior patterns for training data collection.
 */
public class TrailFollowingScenario {

    private Random random = new Random(42);
    private List<PheromoneTrail> trails = new ArrayList<>();

    public TrailFollowingScenario() {
        initializeTrails();
    }

    /**
     * Initialize pheromone trails for the scenario
     */
    private void initializeTrails() {
        // Create main trail from nest to food source
        PheromoneTrail mainTrail = new PheromoneTrail(400, 300, 600, 450, 0.9);
        trails.add(mainTrail);

        // Create secondary trails branching from main trail
        PheromoneTrail branch1 = new PheromoneTrail(500, 375, 550, 200, 0.7);
        PheromoneTrail branch2 = new PheromoneTrail(500, 375, 250, 500, 0.6);
        trails.add(branch1);
        trails.add(branch2);
    }

    /**
     * Configure an ant for trail-following behavior
     */
    public void configureAntForTrailFollowing(Ant ant, int nestX, int nestY) {
        // Place ant near a trail
        PheromoneTrail targetTrail = trails.get(random.nextInt(trails.size()));

        // Place ant at random position along trail
        double trailPosition = random.nextDouble();
        double[] position = targetTrail.getPositionAt(trailPosition);

        ant.x = (int) (position[0] + (random.nextDouble() - 0.5) * 30); // Near trail
        ant.y = (int) (position[1] + (random.nextDouble() - 0.5) * 30);

        // Set velocity toward trail
        double[] nextPosition = targetTrail.getPositionAt(Math.min(1.0, trailPosition + 0.1));
        double dx = nextPosition[0] - ant.x;
        double dy = nextPosition[1] - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            ant.lastDX = (dx / distance) * 2.0; // Moderate speed
            ant.lastDY = (dy / distance) * 2.0;
        }

        // Ensure not carrying food
        ant.carryingFood = false;

        // Set pheromone-related attributes
        ant.pheromoneStrength = random.nextDouble() * 30 + 20; // Strong pheromone detection
    }

    /**
     * Update the simulation state for trail following
     */
    public void updateSimulation(List<Ant> ants, Object world) {
        // Strengthen trails over time (simulating active pheromone deposition)
        for (PheromoneTrail trail : trails) {
            trail.strengthen();
        }

        // Move ants along trails
        for (Ant ant : ants) {
            if (shouldFollowTrail(ant)) {
                followNearestTrail(ant);
            }
        }
    }

    /**
     * Check if ant should follow trail
     */
    private boolean shouldFollowTrail(Ant ant) {
        // Ants follow trails when not carrying food and near trail
        return !ant.carryingFood && isNearTrail(ant);
    }

    /**
     * Check if ant is near any trail
     */
    private boolean isNearTrail(Ant ant) {
        for (PheromoneTrail trail : trails) {
            if (trail.distanceTo(ant.x, ant.y) < 50) {
                return true;
            }
        }
        return false;
    }

    /**
     * Make ant follow nearest trail
     */
    private void followNearestTrail(Ant ant) {
        PheromoneTrail nearestTrail = findNearestTrail(ant);

        if (nearestTrail != null) {
            double[] nearestPoint = nearestTrail.findNearestPoint(ant.x, ant.y);

            // Move toward trail
            double dx = nearestPoint[0] - ant.x;
            double dy = nearestPoint[1] - ant.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance > 5) {
                double speed = 1.5 + random.nextDouble() * 1.0;
                ant.x += (dx / distance) * speed;
                ant.y += (dy / distance) * speed;
            } else {
                // Follow trail direction
                double trailPosition = nearestTrail.findPositionAt(ant.x, ant.y);
                double[] nextPoint = nearestTrail.getPositionAt(Math.min(1.0, trailPosition + 0.05));

                double tdx = nextPoint[0] - ant.x;
                double tdy = nextPoint[1] - ant.y;
                double tdistance = Math.sqrt(tdx * tdx + tdy * tdy);

                if (tdistance > 0) {
                    ant.x += (tdx / tdistance) * 2.0;
                    ant.y += (tdy / tdistance) * 2.0;
                }
            }
        }
    }

    /**
     * Find nearest trail to ant
     */
    private PheromoneTrail findNearestTrail(Ant ant) {
        PheromoneTrail nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (PheromoneTrail trail : trails) {
            double distance = trail.distanceTo(ant.x, ant.y);
            if (distance < minDistance) {
                minDistance = distance;
                nearest = trail;
            }
        }

        return nearest;
    }

    /**
     * Get trail information for ground truth classification
     */
    public boolean isAntTrailFollowing(Ant ant) {
        return !ant.carryingFood && isNearTrail(ant);
    }

    /**
     * Pheromone trail representation
     */
    private static class PheromoneTrail {
        private double startX, startY;
        private double endX, endY;
        private double strength;

        public PheromoneTrail(double startX, double startY, double endX, double endY, double strength) {
            this.startX = startX;
            this.startY = startY;
            this.endX = endX;
            this.endY = endY;
            this.strength = strength;
        }

        public double[] getPositionAt(double t) {
            double x = startX + (endX - startX) * t;
            double y = startY + (endY - startY) * t;
            return new double[]{x, y};
        }

        public double[] findNearestPoint(double px, double py) {
            // Find nearest point on line segment
            double dx = endX - startX;
            double dy = endY - startY;
            double lengthSquared = dx * dx + dy * dy;

            double t = Math.max(0, Math.min(1, ((px - startX) * dx + (py - startY) * dy) / lengthSquared));

            return getPositionAt(t);
        }

        public double findPositionAt(double px, double py) {
            double[] nearest = findNearestPoint(px, py);
            double dx = endX - startX;
            double dy = endY - startY;

            if (Math.abs(dx) > Math.abs(dy)) {
                return (nearest[0] - startX) / dx;
            } else {
                return (nearest[1] - startY) / dy;
            }
        }

        public double distanceTo(double px, double py) {
            double[] nearest = findNearestPoint(px, py);
            double dx = nearest[0] - px;
            double dy = nearest[1] - py;
            return Math.sqrt(dx * dx + dy * dy);
        }

        public void strengthen() {
            strength = Math.min(1.0, strength + 0.01);
        }

        public double getStrength() {
            return strength;
        }
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("trailCount", trails.size());
        stats.put("averageTrailStrength", trails.stream()
            .mapToDouble(t -> t.getStrength()).average().orElse(0.0));
        return stats;
    }
}
