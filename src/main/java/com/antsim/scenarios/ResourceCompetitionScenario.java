package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * ResourceCompetitionScenario - Competition for limited resources
 *
 * Generates scenarios where ants compete for limited food sources,
 * creating realistic competitive and cooperative behaviors.
 */
public class ResourceCompetitionScenario {

    private Random random = new Random(49);
    private List<LimitedResource> resources = new ArrayList<>();
    private Map<Integer, Integer> antCompetitionScores = new HashMap<>();

    public ResourceCompetitionScenario() {
        initializeLimitedResources();
    }

    /**
     * Initialize limited resources
     */
    private void initializeLimitedResources() {
        // Create scarce, high-value resources
        resources.add(new LimitedResource(550, 400, 0.98, 5));   // Very limited, high quality
        resources.add(new LimitedResource(250, 200, 0.85, 8));   // Limited, good quality
        resources.add(new LimitedResource(650, 150, 0.92, 6));   // Limited, high quality
        resources.add(new LimitedResource(180, 480, 0.75, 12));  // Moderately limited
        resources.add(new LimitedResource(620, 500, 0.88, 7));   // Limited, good quality
    }

    /**
     * Configure ant for resource competition scenario
     */
    public void configureAntForCompetition(Ant ant, int antId) {
        // Select target resource based on competition level
        LimitedResource targetResource = selectTargetResource(antId);

        if (targetResource != null && targetResource.remainingCapacity > 0) {
            // Position ant to compete for resource
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = 50 + random.nextDouble() * 100;

            ant.x = (int)(targetResource.x + Math.cos(angle) * distance);
            ant.y = (int)(targetResource.y + Math.sin(angle) * distance);

            // Set velocity toward resource
            double dx = targetResource.x - ant.x;
            double dy = targetResource.y - ant.y;
            double dist = Math.sqrt(dx * dx + dy * dy);

            if (dist > 0) {
                double urgency = 1.0 - (targetResource.remainingCapacity / targetResource.maxCapacity);
                double speed = 1.8 + urgency * 1.2; // Faster when more competition
                ant.lastDX = (dx / dist) * speed;
                ant.lastDY = (dy / dist) * speed;
            }

            ant.carryingFood = false;
            ant.hasFoodPath = true;
        } else {
            // No resources available - search behavior
            configureForSearching(ant);
        }

        // Initialize competition score
        antCompetitionScores.put(antId, 0);
    }

    /**
     * Select target resource considering competition
     */
    private LimitedResource selectTargetResource(int antId) {
        LimitedResource best = null;
        double bestScore = Double.MAX_VALUE;

        for (LimitedResource resource : resources) {
            if (resource.remainingCapacity > 0) {
                // Score considers quality, distance, and competition
                double competitionFactor = 1.0 - (resource.remainingCapacity / resource.maxCapacity);
                double distance = random.nextDouble() * 200; // Simplified distance
                double score = (distance / resource.quality) * (1.0 + competitionFactor * 2.0);

                if (score < bestScore) {
                    bestScore = score;
                    best = resource;
                }
            }
        }

        return best;
    }

    /**
     * Configure ant for searching when no resources available
     */
    private void configureForSearching(Ant ant) {
        ant.x = 50 + (int)(random.nextDouble() * 700);
        ant.y = 50 + (int)(random.nextDouble() * 500);

        ant.lastDX = (random.nextDouble() - 0.5) * 2.0;
        ant.lastDY = (random.nextDouble() - 0.5) * 2.0;

        ant.carryingFood = false;
        ant.hasFoodPath = false;
    }

    /**
     * Update simulation state
     */
    public void updateSimulation(List<Ant> ants) {
        // Update resource competition
        for (LimitedResource resource : resources) {
            // Count ants competing for this resource
            int competingAnts = 0;
            for (Ant ant : ants) {
                if (!ant.carryingFood) {
                    double distance = Math.sqrt(Math.pow(ant.x - resource.x, 2) +
                                               Math.pow(ant.y - resource.y, 2));
                    if (distance < 80) {
                        competingAnts++;
                    }
                }
            }

            // Update capacity based on competition
            resource.currentCompetition = competingAnts;

            // Resource depletion based on competition
            if (competingAnts > 0 && random.nextDouble() < 0.01) {
                resource.remainingCapacity = Math.max(0, resource.remainingCapacity - 1);
            }
        }

        // Simulate competitive interactions
        for (int i = 0; i < ants.size(); i++) {
            Ant ant = ants.get(i);
            if (!ant.carryingFood) {
                // Check for competitive interactions
                handleCompetitiveInteraction(ant, i, ants);
            }
        }
    }

    /**
     * Handle competitive interactions between ants
     */
    private void handleCompetitiveInteraction(Ant ant, int antId, List<Ant> allAnts) {
        for (int j = 0; j < allAnts.size(); j++) {
            if (j == antId) continue;

            Ant other = allAnts.get(j);
            if (other.carryingFood) continue;

            double distance = Math.sqrt(Math.pow(ant.x - other.x, 2) + Math.pow(ant.y - other.y, 2));

            if (distance < 20) {
                // Close proximity competition behavior
                if (random.nextDouble() < 0.1) {
                    // Aggressive maneuver - push away
                    double dx = ant.x - other.x;
                    double dy = ant.y - other.y;
                    double pushStrength = 0.5;

                    ant.lastDX += (dx / distance) * pushStrength;
                    ant.lastDY += (dy / distance) * pushStrength;

                    // Increase competition score
                    antCompetitionScores.merge(antId, 1, Integer::sum);
                }
            }
        }

        // Apply competitive behavior
        if (antCompetitionScores.getOrDefault(antId, 0) > 3) {
            // High competition - more aggressive searching
            ant.lastDX *= 1.2;
            ant.lastDY *= 1.2;

            // Reset competition score occasionally
            if (random.nextDouble() < 0.05) {
                antCompetitionScores.put(antId, 0);
            }
        }
    }

    /**
     * Get ground truth behavior considering competition
     */
    public String getGroundTruthBehavior(Ant ant, int antId) {
        if (ant.carryingFood) {
            return "RETURNING_WITH_FOOD";
        }

        double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

        if (velocity < 0.2) {
            return "IDLE";
        }

        // Check if competing for resource
        boolean competingForResource = false;
        for (LimitedResource resource : resources) {
            double distance = Math.sqrt(Math.pow(ant.x - resource.x, 2) + Math.pow(ant.y - resource.y, 2));
            if (distance < 60 && resource.currentCompetition > 1) {
                competingForResource = true;
                break;
            }
        }

        if (competingForResource) {
            if (velocity > 2.0) {
                return "FORAGING"; // Competitive foraging
            } else {
                return "EXPLORING"; // Searching around resource
            }
        }

        // Check if near depleted resource
        boolean nearDepletedResource = false;
        for (LimitedResource resource : resources) {
            double distance = Math.sqrt(Math.pow(ant.x - resource.x, 2) + Math.pow(ant.y - resource.y, 2));
            if (distance < 100 && resource.remainingCapacity < resource.maxCapacity * 0.3) {
                nearDepletedResource = true;
                break;
            }
        }

        if (nearDepletedResource) {
            return "EXPLORING"; // Search for new resources
        }

        if (velocity > 1.5) {
            return "FORAGING";
        }

        return "EXPLORING";
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("resourceCount", resources.size());
        stats.put("totalCapacity", resources.stream()
            .mapToInt(r -> r.maxCapacity).sum());
        stats.put("remainingCapacity", resources.stream()
            .mapToInt(r -> r.remainingCapacity).sum());
        stats.put("averageCompetition", resources.stream()
            .mapToDouble(r -> r.currentCompetition).average().orElse(0.0));
        return stats;
    }

    /**
     * Limited resource representation
     */
    private static class LimitedResource {
        double x, y;
        double quality;
        int maxCapacity;
        int remainingCapacity;
        int currentCompetition;

        public LimitedResource(double x, double y, double quality, int maxCapacity) {
            this.x = x;
            this.y = y;
            this.quality = quality;
            this.maxCapacity = maxCapacity;
            this.remainingCapacity = maxCapacity;
            this.currentCompetition = 0;
        }
    }
}
