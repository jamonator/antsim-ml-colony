package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * IdleRestingScenario - Specialized scenario for IDLE behavior
 *
 * Generates scenarios where ants are idle or resting, creating realistic
 * idle behavior patterns for training data collection.
 */
public class IdleRestingScenario {

    private Random random = new Random(45);
    private List<RestingSite> restingSites = new ArrayList<>();
    private double nestX, nestY;

    public IdleRestingScenario(double nestX, double nestY) {
        this.nestX = nestX;
        this.nestY = nestY;

        initializeRestingSites();
    }

    /**
     * Initialize resting sites around nest
     */
    private void initializeRestingSites() {
        // Create resting sites (chambers) inside nest area
        for (int i = 0; i < 8; i++) {
            double angle = (i * Math.PI * 2) / 8;
            double distance = 20 + random.nextDouble() * 40; // Inside nest area
            double siteX = nestX + Math.cos(angle) * distance;
            double siteY = nestY + Math.sin(angle) * distance;

            restingSites.add(new RestingSite(siteX, siteY, 15 + random.nextDouble() * 10));
        }
    }

    /**
     * Configure ant for idle behavior
     */
    public void configureAntForIdle(Ant ant) {
        // Place ant at resting site
        RestingSite site = restingSites.get(random.nextInt(restingSites.size()));

        double offsetX = (random.nextDouble() - 0.5) * site.radius;
        double offsetY = (random.nextDouble() - 0.5) * site.radius;

        ant.x = (int) (site.x + offsetX);
        ant.y = (int) (site.y + offsetY);

        // Set very low velocity (idle ants are mostly stationary)
        ant.lastDX = (random.nextDouble() - 0.5) * 0.05;
        ant.lastDY = (random.nextDouble() - 0.5) * 0.05;

        // Not carrying food when idle
        ant.carryingFood = false;

        // Set idle-specific attributes
        ant.idleTime = 50 + random.nextInt(100); // Already idle for some time
        ant.energy = 0.3 + random.nextDouble() * 0.4; // Lower energy
    }

    /**
     * Update simulation state for idle behavior
     */
    public void updateSimulation(List<Ant> ants, Object world) {
        for (Ant ant : ants) {
            if (isAtRestingSite(ant)) {
                // Ant at resting site becomes idle
                makeAntIdle(ant);
            } else if (shouldBecomeIdle(ant)) {
                // Ants that are tired become idle
                findRestingSiteAndIdle(ant);
            } else if (ant.idleTime > 0) {
                // Continue being idle
                continueIdleBehavior(ant);
            }
        }
    }

    /**
     * Check if ant is at resting site
     */
    private boolean isAtRestingSite(Ant ant) {
        for (RestingSite site : restingSites) {
            double dx = ant.x - site.x;
            double dy = ant.y - site.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance < site.radius) {
                return true;
            }
        }
        return false;
    }

    /**
     * Make ant idle
     */
    private void makeAntIdle(Ant ant) {
        // Very low or zero velocity
        ant.lastDX = (random.nextDouble() - 0.5) * 0.03;
        ant.lastDY = (random.nextDouble() - 0.5) * 0.03;

        // Minimal movement
        ant.x += ant.lastDX;
        ant.y += ant.lastDY;

        // Increase idle time
        ant.idleTime += 1;

        // Decrease energy
        ant.energy = Math.max(0.2, ant.energy - 0.001);

        // Occasionally wake up
        if (ant.idleTime > 100 && random.nextDouble() < 0.01) {
            ant.idleTime = 0;
            ant.energy = 0.8 + random.nextDouble() * 0.2;
        }
    }

    /**
     * Check if ant should become idle
     */
    private boolean shouldBecomeIdle(Ant ant) {
        // Ant becomes idle if energy is low and near nest
        double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

        return ant.energy < 0.4 && distanceToNest < 80 && !ant.carryingFood;
    }

    /**
     * Find resting site and become idle
     */
    private void findRestingSiteAndIdle(Ant ant) {
        RestingSite nearestSite = findNearestRestingSite(ant);

        if (nearestSite != null) {
            double dx = nearestSite.x - ant.x;
            double dy = nearestSite.y - ant.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance > nearestSite.radius) {
                // Move toward resting site
                double speed = 0.5; // Slow movement
                ant.x += (dx / distance) * speed;
                ant.y += (dy / distance) * speed;
                ant.lastDX = (dx / distance) * speed;
                ant.lastDY = (dy / distance) * speed;
            } else {
                // Arrived at resting site, become idle
                ant.idleTime = 1;
            }
        }
    }

    /**
     * Continue idle behavior
     */
    private void continueIdleBehavior(Ant ant) {
        // Minimal movement
        ant.lastDX = (random.nextDouble() - 0.5) * 0.02;
        ant.lastDY = (random.nextDouble() - 0.5) * 0.02;

        ant.x += ant.lastDX;
        ant.y += ant.lastDY;

        ant.idleTime++;

        // Wake up if idle long enough
        if (ant.idleTime > 80 + random.nextInt(40)) {
            ant.idleTime = 0;
            ant.energy = 0.7 + random.nextDouble() * 0.3;
        }
    }

    /**
     * Find nearest resting site
     */
    private RestingSite findNearestRestingSite(Ant ant) {
        RestingSite nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (RestingSite site : restingSites) {
            double distance = Math.sqrt(Math.pow(ant.x - site.x, 2) + Math.pow(ant.y - site.y, 2));
            if (distance < minDistance) {
                minDistance = distance;
                nearest = site;
            }
        }

        return nearest;
    }

    /**
     * Get ground truth behavior for ant
     */
    public boolean isAntIdle(Ant ant) {
        // Ant is idle if velocity is very low and not carrying food
        double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

        return !ant.carryingFood && velocity < 0.2;
    }

    /**
     * Check if position is at resting site
     */
    public boolean isAtRestingSite(double x, double y) {
        for (RestingSite site : restingSites) {
            double distance = Math.sqrt(Math.pow(x - site.x, 2) + Math.pow(y - site.y, 2));
            if (distance < site.radius) {
                return true;
            }
        }
        return false;
    }

    /**
     * Resting site representation
     */
    private static class RestingSite {
        double x, y;
        double radius;

        public RestingSite(double x, double y, double radius) {
            this.x = x;
            this.y = y;
            this.radius = radius;
        }
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("restingSiteCount", restingSites.size());
        stats.put("nestX", nestX);
        stats.put("nestY", nestY);
        return stats;
    }
}
