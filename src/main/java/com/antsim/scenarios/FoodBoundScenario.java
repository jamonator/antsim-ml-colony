package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * FoodBoundScenario - Specialized scenario for FOOD_BOUND behavior
 *
 * Generates scenarios where ants actively move toward food sources,
 * creating realistic food-bound behavior patterns.
 */
public class FoodBoundScenario {

    private Random random = new Random(44);
    private List<FoodSource> foodSources = new ArrayList<>();

    public FoodBoundScenario() {
        initializeFoodSources();
    }

    /**
     * Initialize food sources across the environment
     */
    private void initializeFoodSources() {
        // Create multiple food sources at different locations
        foodSources.add(new FoodSource(600, 450, 0.95)); // Large food source
        foodSources.add(new FoodSource(200, 150, 0.7));  // Medium source
        foodSources.add(new FoodSource(700, 100, 0.8));  // Medium source
        foodSources.add(new FoodSource(150, 500, 0.6));  // Small source
        foodSources.add(new FoodSource(650, 550, 0.75)); // Medium source
    }

    /**
     * Configure ant for food-bound behavior
     */
    public void configureAntForFoodBound(Ant ant, int nestX, int nestY) {
        // Select a target food source
        FoodSource targetFood = foodSources.get(random.nextInt(foodSources.size()));

        // Place ant away from food source, moving toward it
        double angle = random.nextDouble() * Math.PI * 2;
        double distance = 100 + random.nextDouble() * 150;

        ant.x = (int) (targetFood.x - Math.cos(angle) * distance);
        ant.y = (int) (targetFood.y - Math.sin(angle) * distance);

        // Keep within bounds
        ant.x = Math.max(50, Math.min(750, ant.x));
        ant.y = Math.max(50, Math.min(550, ant.y));

        // Set velocity toward food
        double dx = targetFood.x - ant.x;
        double dy = targetFood.y - ant.y;
        double distToFood = Math.sqrt(dx * dx + dy * dy);

        if (distToFood > 0) {
            double speed = 1.8 + random.nextDouble() * 1.2; // Fast movement toward food
            ant.lastDX = (dx / distToFood) * speed;
            ant.lastDY = (dy / distToFood) * speed;
        }

        // Not carrying food when food-bound
        ant.carryingFood = false;

        // Set food awareness
        ant.hasFoodPath = true;
    }

    /**
     * Update simulation state for food-bound behavior
     */
    public void updateSimulation(List<Ant> ants, Object world) {
        for (Ant ant : ants) {
            if (!ant.carryingFood) {
                // Guide ant toward nearest food source
                guideTowardFood(ant);
            }
        }

        // Update food sources
        updateFoodSources();
    }

    /**
     * Guide ant toward nearest food source
     */
    private void guideTowardFood(Ant ant) {
        FoodSource nearestFood = findNearestFoodSource(ant);

        if (nearestFood != null) {
            double dx = nearestFood.x - ant.x;
            double dy = nearestFood.y - ant.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance > 10) {
                // Continue toward food
                double speed = 2.0 + random.nextDouble() * 0.5;
                ant.x += (dx / distance) * speed;
                ant.y += (dy / distance) * speed;

                // Update velocity
                ant.lastDX = (dx / distance) * speed;
                ant.lastDY = (dy / distance) * speed;

                ant.hasFoodPath = true;
            } else {
                // At food source - pick up food
                if (random.nextDouble() < 0.05) {
                    ant.carryingFood = true;
                }
            }
        }
    }

    /**
     * Find nearest food source to ant
     */
    private FoodSource findNearestFoodSource(Ant ant) {
        FoodSource nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (FoodSource food : foodSources) {
            double distance = Math.sqrt(Math.pow(ant.x - food.x, 2) + Math.pow(ant.y - food.y, 2));
            if (distance < minDistance) {
                minDistance = distance;
                nearest = food;
            }
        }

        // Only return if within reasonable detection range
        if (minDistance < 300) {
            return nearest;
        }
        return null;
    }

    /**
     * Update food sources
     */
    private void updateFoodSources() {
        for (FoodSource food : foodSources) {
            // Food sources slowly deplete
            if (random.nextDouble() < 0.0005) {
                food.quality = Math.max(0.3, food.quality - 0.05);
            }

            // Depleted sources get replenished occasionally
            if (food.quality < 0.5 && random.nextDouble() < 0.001) {
                food.quality = 0.6 + random.nextDouble() * 0.4;
            }
        }
    }

    /**
     * Get ground truth behavior for ant
     */
    public boolean isAntFoodBound(Ant ant) {
        if (ant.carryingFood) {
            return false;
        }

        FoodSource nearestFood = findNearestFoodSource(ant);
        if (nearestFood != null) {
            double dx = nearestFood.x - ant.x;
            double dy = nearestFood.y - ant.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            // Check if moving toward food
            if (distance > 10) {
                double towardFoodDot = (ant.lastDX * dx + ant.lastDY * dy) / distance;
                double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

                return towardFoodDot > 0.3 && velocity > 0.8;
            }
        }

        return false;
    }

    /**
     * Get distance to nearest food source
     */
    public double getDistanceToNearestFood(Ant ant) {
        FoodSource nearest = findNearestFoodSource(ant);
        if (nearest != null) {
            return Math.sqrt(Math.pow(ant.x - nearest.x, 2) + Math.pow(ant.y - nearest.y, 2));
        }
        return Double.MAX_VALUE;
    }

    /**
     * Check if position is near any food source
     */
    public boolean isNearFoodSource(double x, double y) {
        for (FoodSource food : foodSources) {
            double distance = Math.sqrt(Math.pow(x - food.x, 2) + Math.pow(y - food.y, 2));
            if (distance < 50) {
                return true;
            }
        }
        return false;
    }

    /**
     * Food source representation
     */
    private static class FoodSource {
        double x, y;
        double quality;

        public FoodSource(double x, double y, double quality) {
            this.x = x;
            this.y = y;
            this.quality = quality;
        }
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("foodSourceCount", foodSources.size());
        stats.put("averageFoodQuality", foodSources.stream()
            .mapToDouble(f -> f.quality).average().orElse(0.0));
        return stats;
    }
}
