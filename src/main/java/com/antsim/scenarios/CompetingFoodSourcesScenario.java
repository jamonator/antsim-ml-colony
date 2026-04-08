package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * CompetingFoodSourcesScenario - Multiple competing food sources with varying quality
 *
 * Generates scenarios where ants must choose between multiple food sources
 * with different quality levels, creating realistic decision-making patterns.
 */
public class CompetingFoodSourcesScenario {

    private Random random = new Random(47);
    private List<CompetingFoodSource> foodSources = new ArrayList<>();

    public CompetingFoodSourcesScenario() {
        initializeCompetingSources();
    }

    /**
     * Initialize competing food sources
     */
    private void initializeCompetingSources() {
        // Create food sources with different quality levels
        foodSources.add(new CompetingFoodSource(600, 450, 0.95, 100)); // High quality, abundant
        foodSources.add(new CompetingFoodSource(200, 150, 0.6, 50));   // Low quality, scarce
        foodSources.add(new CompetingFoodSource(700, 100, 0.85, 80));  // High quality, moderate
        foodSources.add(new CompetingFoodSource(150, 500, 0.4, 30));   // Very low quality, scarce
        foodSources.add(new CompetingFoodSource(650, 550, 0.75, 70));  // Medium quality, moderate
        foodSources.add(new CompetingFoodSource(300, 200, 0.9, 90));   // High quality, abundant
    }

    /**
     * Configure ant for competing food source scenario
     */
    public void configureAntForCompetition(Ant ant) {
        // Place ant at strategic position to see multiple food sources
        ant.x = 400 + (int)((random.nextDouble() - 0.5) * 200);
        ant.y = 300 + (int)((random.nextDouble() - 0.5) * 150);

        // Choose target food source based on quality and distance
        CompetingFoodSource target = selectOptimalFoodSource(ant);

        if (target != null) {
            // Set velocity toward chosen food source
            double dx = target.x - ant.x;
            double dy = target.y - ant.y;
            double distance = Math.sqrt(dx * dx + dy * dy);

            if (distance > 0) {
                double speed = 2.0 + random.nextDouble() * 1.0;
                ant.lastDX = (dx / distance) * speed;
                ant.lastDY = (dy / distance) * speed;
            }
        }

        ant.carryingFood = false;
        ant.hasFoodPath = true;
    }

    /**
     * Select optimal food source based on quality and distance
     */
    private CompetingFoodSource selectOptimalFoodSource(Ant ant) {
        CompetingFoodSource best = null;
        double bestScore = Double.MAX_VALUE;

        for (CompetingFoodSource source : foodSources) {
            double distance = Math.sqrt(Math.pow(ant.x - source.x, 2) + Math.pow(ant.y - source.y, 2));

            // Score combines distance and quality (lower is better)
            double score = distance / (source.quality * source.amount + 1);

            if (score < bestScore) {
                bestScore = score;
                best = source;
            }
        }

        return best;
    }

    /**
     * Update simulation state
     */
    public void updateSimulation(List<Ant> ants) {
        // Dynamically adjust food source quality based on competition
        for (CompetingFoodSource source : foodSources) {
            // Quality fluctuates based on ant attention
            source.quality = Math.max(0.3, Math.min(0.98,
                source.quality + (random.nextDouble() - 0.5) * 0.02));

            // Amount depletes over time
            if (random.nextDouble() < 0.001) {
                source.amount = Math.max(10, source.amount - 1);
            }
        }

        // Ants may switch food sources based on updated information
        for (Ant ant : ants) {
            if (!ant.carryingFood && random.nextDouble() < 0.05) {
                CompetingFoodSource betterSource = selectOptimalFoodSource(ant);
                if (betterSource != null) {
                    double dx = betterSource.x - ant.x;
                    double dy = betterSource.y - ant.y;
                    double distance = Math.sqrt(dx * dx + dy * dy);

                    if (distance > 0) {
                        ant.lastDX = (dx / distance) * 2.0;
                        ant.lastDY = (dy / distance) * 2.0;
                    }
                }
            }
        }
    }

    /**
     * Check if ant is in food-bound behavior
     */
    public boolean isAntFoodBound(Ant ant) {
        if (ant.carryingFood) return false;

        for (CompetingFoodSource source : foodSources) {
            double distance = Math.sqrt(Math.pow(ant.x - source.x, 2) + Math.pow(ant.y - source.y, 2));
            if (distance < 150) {
                double dx = source.x - ant.x;
                double dy = source.y - ant.y;
                double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

                if (velocity > 1.0) {
                    double towardFood = (ant.lastDX * dx + ant.lastDY * dy) / distance;
                    if (towardFood > 0.3) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("foodSourceCount", foodSources.size());
        stats.put("averageQuality", foodSources.stream()
            .mapToDouble(s -> s.quality).average().orElse(0.0));
        stats.put("totalAmount", foodSources.stream()
            .mapToInt(s -> s.amount).sum());
        return stats;
    }

    /**
     * Competing food source representation
     */
    private static class CompetingFoodSource {
        double x, y;
        double quality;
        int amount;

        public CompetingFoodSource(double x, double y, double quality, int amount) {
            this.x = x;
            this.y = y;
            this.quality = quality;
            this.amount = amount;
        }
    }
}
