package com.antsim.scenarios;

import java.util.*;
import com.antsim.agents.Ant;

/**
 * NestBuildingScenario - Specialized scenario for NEST_BOUND and DIGGING behaviors
 *
 * Generates scenarios where ants return to nest for building and digging activities,
 * creating realistic nest-bound and digging behavior patterns.
 */
public class NestBuildingScenario {

    private Random random = new Random(43);
    private double nestX, nestY;
    private double nestRadius;
    private List<DiggingSite> diggingSites = new ArrayList<>();

    public NestBuildingScenario(double nestX, double nestY, double nestRadius) {
        this.nestX = nestX;
        this.nestY = nestY;
        this.nestRadius = nestRadius;

        initializeDiggingSites();
    }

    /**
     * Initialize digging sites around nest
     */
    private void initializeDiggingSites() {
        // Create digging sites at different angles around nest
        for (int i = 0; i < 6; i++) {
            double angle = (i * Math.PI * 2) / 6;
            double distance = nestRadius * 0.8;
            double siteX = nestX + Math.cos(angle) * distance;
            double siteY = nestY + Math.sin(angle) * distance;

            diggingSites.add(new DiggingSite(siteX, siteY, 30 + random.nextDouble() * 20));
        }
    }

    /**
     * Configure ant for nest-bound behavior
     */
    public void configureAntForNestBound(Ant ant) {
        // Place ant away from nest, moving toward it
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = nestRadius * (1.5 + random.nextDouble() * 0.5);

        ant.x = (int) (nestX + Math.cos(angle) * distance);
        ant.y = (int) (nestY + Math.sin(angle) * distance);

        // Set velocity toward nest
        double dx = nestX - ant.x;
        double dy = nestY - ant.y;
        double distToNest = Math.sqrt(dx * dx + dy * dy);

        if (distToNest > 0) {
            double speed = 1.5 + random.nextDouble() * 1.0;
            ant.lastDX = (dx / distToNest) * speed;
            ant.lastDY = (dy / distToNest) * speed;
        }

        // Nest-bound ants may or may not carry food
        ant.carryingFood = random.nextDouble() < 0.3; // 30% carrying food
    }

    /**
     * Configure ant for digging behavior
     */
    public void configureAntForDigging(Ant ant) {
        // Place ant at or near digging site
        DiggingSite site = diggingSites.get(random.nextInt(diggingSites.size()));

        double offsetX = (random.nextDouble() - 0.5) * site.radius * 2;
        double offsetY = (random.nextDouble() - 0.5) * site.radius * 2;

        ant.x = (int) (site.x + offsetX);
        ant.y = (int) (site.y + offsetY);

        // Set low velocity (digging ants move slowly)
        ant.lastDX = (random.nextDouble() - 0.5) * 0.3;
        ant.lastDY = (random.nextDouble() - 0.5) * 0.3;

        // Not carrying food when digging
        ant.carryingFood = false;

        // Set digging-specific attributes
        ant.diggingProgress = random.nextDouble() * 0.5;
    }

    /**
     * Update simulation state for nest building
     */
    public void updateSimulation(List<Ant> ants, Object world) {
        for (Ant ant : ants) {
            if (ant.carryingFood) {
                // Carrying food ants head toward nest
                guideToNest(ant);
            } else if (isAtDiggingSite(ant)) {
                // Ants at digging sites engage in digging
                performDigging(ant);
            } else if (shouldReturnToNest(ant)) {
                // Some ants return to nest
                guideToNest(ant);
            }
        }

        // Update digging sites
        updateDiggingSites();
    }

    /**
     * Guide ant toward nest
     */
    private void guideToNest(Ant ant) {
        double dx = nestX - ant.x;
        double dy = nestY - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 5) {
            double speed = 2.0;
            ant.x += (dx / distance) * speed;
            ant.y += (dy / distance) * speed;
        }
    }

    /**
     * Check if ant is at digging site
     */
    private boolean isAtDiggingSite(Ant ant) {
        for (DiggingSite site : diggingSites) {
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
     * Perform digging behavior
     */
    private void performDigging(Ant ant) {
        // Low velocity when digging
        ant.lastDX = (random.nextDouble() - 0.5) * 0.2;
        ant.lastDY = (random.nextDouble() - 0.5) * 0.2;

        // Small movements around digging site
        ant.x += ant.lastDX;
        ant.y += ant.lastDY;

        // Update digging progress
        if (ant.diggingProgress < 1.0) {
            ant.diggingProgress += 0.01;
        }
    }

    /**
     * Check if ant should return to nest
     */
    private boolean shouldReturnToNest(Ant ant) {
        double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

        // Return if far from nest and random chance
        return distanceToNest > nestRadius * 1.2 && random.nextDouble() < 0.02;
    }

    /**
     * Update digging sites
     */
    private void updateDiggingSites() {
        for (DiggingSite site : diggingSites) {
            // Sites occasionally get "completed" and new ones appear
            if (random.nextDouble() < 0.001) {
                // Relocate site
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = nestRadius * 0.8;
                site.x = nestX + Math.cos(angle) * distance;
                site.y = nestY + Math.sin(angle) * distance;
            }
        }
    }

    /**
     * Get ground truth behavior for ant
     */
    public String getGroundTruthBehavior(Ant ant) {
        if (isAtDiggingSite(ant) && !ant.carryingFood) {
            double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);
            if (velocity < 0.5) {
                return "DIGGING";
            }
        }

        double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));
        double dx = nestX - ant.x;
        double dy = nestY - ant.y;
        double distToNest = Math.sqrt(dx * dx + dy * dy);

        // Check if moving toward nest
        if (distToNest > 0) {
            double towardNestDot = (ant.lastDX * dx + ant.lastDY * dy) / distToNest;
            if (towardNestDot > 0.5 && distanceToNest < nestRadius * 2) {
                return "NEST_BOUND";
            }
        }

        return null;
    }

    /**
     * Check if position is near nest
     */
    public boolean isNearNest(double x, double y) {
        double distance = Math.sqrt(Math.pow(x - nestX, 2) + Math.pow(y - nestY, 2));
        return distance < nestRadius * 1.5;
    }

    /**
     * Digging site representation
     */
    private static class DiggingSite {
        double x, y;
        double radius;

        public DiggingSite(double x, double y, double radius) {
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
        stats.put("nestX", nestX);
        stats.put("nestY", nestY);
        stats.put("nestRadius", nestRadius);
        stats.put("diggingSiteCount", diggingSites.size());
        return stats;
    }
}
