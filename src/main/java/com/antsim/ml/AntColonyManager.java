import java.awt.Point;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * AntColonyManager - Manages colony-level emergent behaviors
 *
 * This class implements colony-level coordination that emerges from individual ant behaviors:
 * - Task allocation (foraging vs. other tasks)
 * - Recruitment to food sources
 * - Trail maintenance and optimization
 * - Energy distribution and resource management
 * - Colony growth and reproduction
 *
 * Based on research into ant colony optimization and emergent design principles.
 */
public class AntColonyManager {

    private final List<RealisticAnt> foragers;
    private final Point nestLocation;
    private final Nest nest;

    // Colony statistics
    private int totalFoodCollected;
    private int colonySize;
    private double averageEnergy;

    // Task allocation thresholds (emergent from individual behaviors)
    private double recruitmentThreshold = 5.0;      // Pheromone strength to trigger recruitment
    private double abandonmentThreshold = 2.0;      // Pheromone strength to abandon trail

    // Colony state
    private enum ColonyState {
        EXPLORATION,     // Initial phase, ants spreading out
        EXPLOITATION,    // Found food, actively foraging
        STARVATION,      // Low energy, need food urgently
        EXPANSION        // Growing colony
    }

    private ColonyState currentColonyState;

    // Trail management
    private Map<Integer, TrailInfo> activeTrails;
    private static class TrailInfo {
        int trailID;
        Point foodLocation;
        int antCount;
        double avgPheromoneStrength;
        long lastUpdated;

        TrailInfo(int trailID, Point foodLocation) {
            this.trailID = trailID;
            this.foodLocation = foodLocation;
            this.antCount = 0;
            this.avgPheromoneStrength = 0;
            this.lastUpdated = System.currentTimeMillis();
        }
    }

    // Configuration based on research
    private static final int CRITICAL_COLONY_SIZE = 20;  // Minimum ants for stable trails
    private static final double STARVATION_THRESHOLD = 30.0; // Average energy below this is starvation

    public AntColonyManager(Point nestLocation, Nest nest) {
        this.foragers = new ArrayList<>();
        this.nestLocation = new Point(nestLocation);
        this.nest = nest;
        this.totalFoodCollected = 0;
        this.colonySize = 0;
        this.averageEnergy = 100.0;
        this.currentColonyState = ColonyState.EXPLORATION;
        this.activeTrails = new HashMap<>();
    }

    /**
     * Add a new forager ant to the colony
     */
    public void addForager(RealisticAnt ant) {
        foragers.add(ant);
        colonySize = foragers.size();
    }

    /**
     * Update colony-level state and coordination
     */
    public void updateColony(EnhancedTile[][] world) {
        // Update colony statistics
        updateColonyStatistics();

        // Determine colony state based on statistics
        updateColonyState();

        // Manage active trails
        manageTrails(world);

        // Adjust task allocation based on colony state
        adjustTaskAllocation();

        // Check for colony growth
        checkForGrowth(world);
    }

    /**
     * Update colony-wide statistics
     */
    private void updateColonyStatistics() {
        if (foragers.isEmpty()) {
            averageEnergy = 100.0;
            return;
        }

        double totalEnergy = 0;
        for (RealisticAnt ant : foragers) {
            totalEnergy += ant.getEnergy();
        }
        averageEnergy = totalEnergy / foragers.size();

        colonySize = foragers.size();
    }

    /**
     * Determine colony state based on current conditions
     */
    private void updateColonyState() {
        // State transitions based on biological triggers
        switch (currentColonyState) {
            case EXPLORATION:
                // Transition to exploitation if we have enough ants and food is being found
                if (colonySize >= CRITICAL_COLONY_SIZE && totalFoodCollected > 5) {
                    currentColonyState = ColonyState.EXPLOITATION;
                    System.out.println("[COLONY] State change: EXPLORATION -> EXPLOITATION");
                }
                break;

            case EXPLOITATION:
                // Transition to starvation if energy is low
                if (averageEnergy < STARVATION_THRESHOLD) {
                    currentColonyState = ColonyState.STARVATION;
                    System.out.println("[COLONY] State change: EXPLOITATION -> STARVATION");
                }
                // Transition to expansion if food is abundant
                else if (totalFoodCollected > colonySize * 10 && nest.getStoredFood() > 50) {
                    currentColonyState = ColonyState.EXPANSION;
                    System.out.println("[COLONY] State change: EXPLOITATION -> EXPANSION");
                }
                break;

            case STARVATION:
                // Transition back to exploitation if energy recovers
                if (averageEnergy > STARVATION_THRESHOLD * 1.5) {
                    currentColonyState = ColonyState.EXPLOITATION;
                    System.out.println("[COLONY] State change: STARVATION -> EXPLOITATION");
                }
                break;

            case EXPANSION:
                // Return to exploitation after growth period
                if (nest.getStoredFood() < 30) {
                    currentColonyState = ColonyState.EXPLOITATION;
                    System.out.println("[COLONY] State change: EXPANSION -> EXPLOITATION");
                }
                break;
        }
    }

    /**
     * Manage active trails - maintain, reinforce, or abandon
     */
    private void manageTrails(EnhancedTile[][] world) {
        long currentTime = System.currentTimeMillis();

        // Update trail information
        for (RealisticAnt ant : foragers) {
            AntBehaviorSystem.AntState state = ant.getCurrentState();

            // Count ants on each trail
            // (In a full implementation, we'd track which trail each ant is following)
        }

        // Check trail strength and decide to maintain or abandon
        List<Integer> trailsToRemove = new ArrayList<>();
        for (Map.Entry<Integer, TrailInfo> entry : activeTrails.entrySet()) {
            TrailInfo trail = entry.getValue();

            // Check if trail is still viable
            Point foodLoc = trail.foodLocation;
            if (foodLoc.x >= 0 && foodLoc.y >= 0 &&
                foodLoc.x < world.length && foodLoc.y < world[0].length) {

                EnhancedTile tile = world[foodLoc.x][foodLoc.y];
                if (tile.type == EnhancedTile.Type.FOOD && tile.foodAmount > 0) {
                    // Trail is still good
                    trail.lastUpdated = currentTime;
                    continue;
                }
            }

            // Food source depleted or trail too weak
            if (currentTime - trail.lastUpdated > 10000 || trail.avgPheromoneStrength < abandonmentThreshold) {
                trailsToRemove.add(entry.getKey());
            }
        }

        // Remove abandoned trails
        for (Integer trailID : trailsToRemove) {
            TrailInfo removed = activeTrails.remove(trailID);
            if (removed != null) {
                System.out.println("[COLONY] Abandoned trail " + trailID + " to (" +
                    removed.foodLocation.x + "," + removed.foodLocation.y + ")");
            }
        }
    }

    /**
     * Adjust task allocation based on colony state
     */
    private void adjustTaskAllocation() {
        // Emergent task allocation through pheromone thresholds
        switch (currentColonyState) {
            case EXPLORATION:
                // Lower threshold to encourage exploration
                recruitmentThreshold = 3.0;
                break;

            case EXPLOITATION:
                // Normal operation
                recruitmentThreshold = 5.0;
                break;

            case STARVATION:
                // Aggressive foraging - lower threshold to recruit more ants
                recruitmentThreshold = 2.0;
                break;

            case EXPANSION:
                // Focus on food gathering for reproduction
                recruitmentThreshold = 6.0;
                break;
        }
    }

    /**
     * Check for colony growth (reproduction)
     */
    private void checkForGrowth(EnhancedTile[][] world) {
        if (currentColonyState == ColonyState.EXPANSION && nest.getStoredFood() > 30) {
            // Colony can grow - this would trigger queen to lay eggs
            // Implementation depends on queen and egg system
            System.out.println("[COLONY] Conditions favorable for growth");
        }
    }

    /**
     * Record a new trail to a food source
     */
    public void registerTrail(int trailID, Point foodLocation) {
        if (!activeTrails.containsKey(trailID)) {
            TrailInfo trailInfo = new TrailInfo(trailID, foodLocation);
            activeTrails.put(trailID, trailInfo);
            System.out.println("[COLONY] New trail " + trailID + " to (" +
                foodLocation.x + "," + foodLocation.y + ")");

            // If this is our first trail, transition to exploitation
            if (currentColonyState == ColonyState.EXPLORATION) {
                currentColonyState = ColonyState.EXPLOITATION;
                System.out.println("[COLONY] First trail found - switching to EXPLOITATION");
            }
        }
    }

    /**
     * Get current recruitment threshold
     */
    public double getRecruitmentThreshold() {
        return recruitmentThreshold;
    }

    /**
     * Check if colony is in starvation state
     */
    public boolean isStarving() {
        return currentColonyState == ColonyState.STARVATION;
    }

    /**
     * Get colony statistics
     */
    public int getTotalFoodCollected() {
        return totalFoodCollected;
    }

    public int getColonySize() {
        return colonySize;
    }

    public double getAverageEnergy() {
        return averageEnergy;
    }

    public ColonyState getCurrentColonyState() {
        return currentColonyState;
    }

    public int getActiveTrailCount() {
        return activeTrails.size();
    }

    /**
     * Get detailed colony report
     */
    public String getColonyReport() {
        return String.format(
            "Colony State: %s | Size: %d | Avg Energy: %.1f | Food: %d | Trails: %d",
            currentColonyState, colonySize, averageEnergy,
            totalFoodCollected, activeTrails.size()
        );
    }

    /**
     * Analyze emergent patterns in colony behavior
     */
    public String analyzeEmergence() {
        StringBuilder analysis = new StringBuilder();

        // Analyze state distribution
        Map<AntBehaviorSystem.AntState, Integer> stateCounts = new HashMap<>();
        for (RealisticAnt ant : foragers) {
            AntBehaviorSystem.AntState state = ant.getCurrentState();
            stateCounts.put(state, stateCounts.getOrDefault(state, 0) + 1);
        }

        analysis.append("State Distribution:\n");
        for (Map.Entry<AntBehaviorSystem.AntState, Integer> entry : stateCounts.entrySet()) {
            analysis.append(String.format("  %s: %d (%.1f%%)\n",
                entry.getKey(), entry.getValue(),
                (entry.getValue() * 100.0) / colonySize));
        }

        // Analyze trail patterns
        analysis.append("\nTrail Patterns:\n");
        analysis.append(String.format("  Active trails: %d\n", activeTrails.size()));
        analysis.append(String.format("  Recruitment threshold: %.2f\n", recruitmentThreshold));

        // Analyze energy distribution
        double energyVariance = 0;
        for (RealisticAnt ant : foragers) {
            double diff = ant.getEnergy() - averageEnergy;
            energyVariance += diff * diff;
        }
        energyVariance /= colonySize;
        double stdDev = Math.sqrt(energyVariance);

        analysis.append(String.format("\nEnergy Statistics:\n"));
        analysis.append(String.format("  Average: %.1f\n", averageEnergy));
        analysis.append(String.format("  Std Dev: %.1f\n", stdDev));
        analysis.append(String.format("  Min: %.1f\n",
            foragers.stream().mapToDouble(RealisticAnt::getEnergy).min().orElse(0)));
        analysis.append(String.format("  Max: %.1f\n",
            foragers.stream().mapToDouble(RealisticAnt::getEnergy).max().orElse(0)));

        return analysis.toString();
    }
}