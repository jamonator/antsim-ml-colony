package com.antsim.ml.data;

import java.util.*;
import java.io.*;
import com.antsim.agents.Ant;
import com.antsim.ml.AntBehaviorClassifier;

/**
 * BehaviorDataCollector - Automated data collection for ML training
 *
 * Collects behavioral data from running simulations to train ML models:
 * - Tracks individual ant behaviors over time
 * - Records environmental context and features
 * - Generates labeled training datasets
 * - Supports both online and offline learning
 */
public class BehaviorDataCollector {

    private List<AntBehaviorClassifier.TrainingExample> collectedExamples;
    private Set<Integer> trackedAntIds;
    private int collectionInterval = 10; // Collect every N ticks
    private int tickCounter = 0;
    private boolean isCollecting = false;
    private Random random = new Random();

    // Statistics
    private Map<AntBehaviorClassifier.BehaviorState, Integer> stateCounts;
    private long collectionStartTime;
    private long totalCollectionTime;

    public BehaviorDataCollector() {
        this.collectedExamples = new ArrayList<>();
        this.trackedAntIds = new HashSet<>();
        this.stateCounts = new HashMap<>();
    }

    /**
     * Start data collection
     */
    public void startCollection() {
        isCollecting = true;
        collectionStartTime = System.currentTimeMillis();
        System.out.println("[ML] Started behavior data collection");
    }

    /**
     * Stop data collection
     */
    public void stopCollection() {
        isCollecting = false;
        totalCollectionTime = System.currentTimeMillis() - collectionStartTime;
        System.out.println("[ML] Stopped behavior data collection. Collected " +
                          collectedExamples.size() + " examples.");
    }

    /**
     * Collect behavior data from an ant
     */
    public void collectBehaviorData(Ant ant, Object world, int nestX, int nestY,
                                    AntBehaviorClassifier classifier) {
        if (!isCollecting) return;

        tickCounter++;
        if (tickCounter % collectionInterval != 0) return;

        try {
            // Extract features from ant's current state
            AntBehaviorClassifier.BehaviorFeatures features =
                classifier.extractFeatures(ant, world, nestX, nestY);

            // Determine actual behavior state based on ant's current actions
            AntBehaviorClassifier.BehaviorState actualState =
                determineActualBehaviorState(ant, features);

            // Create training example
            AntBehaviorClassifier.TrainingExample example =
                new AntBehaviorClassifier.TrainingExample(features, actualState);

            collectedExamples.add(example);

            // Update statistics
            stateCounts.merge(actualState, 1, Integer::sum);

            // Track this ant ID for longitudinal analysis
            int antId = System.identityHashCode(ant);
            trackedAntIds.add(antId);

        } catch (Exception e) {
            System.err.println("[ML] Error collecting behavior data: " + e.getMessage());
        }
    }

    /**
     * Determine the actual behavior state from ant's actions
     * This serves as ground truth labeling for supervised learning
     */
    private AntBehaviorClassifier.BehaviorState determineActualBehaviorState(
            Ant ant, AntBehaviorClassifier.BehaviorFeatures features) {

        // Primary determination based on ant's state
        if (ant.carryingFood) {
            return AntBehaviorClassifier.BehaviorState.RETURNING_WITH_FOOD;
        }

        // Check if ant has a path (indicating purposeful movement)
        boolean hasPath = hasPath(ant);
        if (hasPath) {
            // Determine direction based on path destination
            if (features.distanceToFood < features.distanceToNest) {
                return AntBehaviorClassifier.BehaviorState.FOOD_BOUND;
            } else {
                return AntBehaviorClassifier.BehaviorState.NEST_BOUND;
            }
        }

        // Check if ant is near pheromone trails
        if (features.nearTrail && features.localPheromoneStrength > 20) {
            return AntBehaviorClassifier.BehaviorState.TRAIL_FOLLOWING;
        }

        // Check if ant is moving slowly (might be digging)
        if (features.velocity < 0.2 && features.distanceToNest > 5) {
            return AntBehaviorClassifier.BehaviorState.DIGGING;
        }

        // Check if ant is stationary
        if (features.velocity < 0.1) {
            return AntBehaviorClassifier.BehaviorState.IDLE;
        }

        // Default: exploring
        return AntBehaviorClassifier.BehaviorState.EXPLORING;
    }

    /**
     * Get all collected examples
     */
    public List<AntBehaviorClassifier.TrainingExample> getCollectedExamples() {
        return new ArrayList<>(collectedExamples);
    }

    /**
     * Export collected data to CSV format for external analysis
     */
    public void exportToCSV(String filename) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            // Write header
            writer.println("velocity,directionChange,pathLength,distanceToNest,distanceToFood," +
                          "distanceToTrail,localPheromoneStrength,trailPheromoneGradient," +
                          "carryingFood,hasPath,nearTrail,nearbyAnts,crowdingLevel," +
                          "timeSinceLastFood,behaviorState");

            // Write data
            for (AntBehaviorClassifier.TrainingExample example : collectedExamples) {
                double[] features = example.features.toFeatureArray();
                StringBuilder line = new StringBuilder();

                for (double feature : features) {
                    line.append(feature).append(",");
                }
                line.append(example.actualState);

                writer.println(line.toString());
            }

            System.out.println("[ML] Exported " + collectedExamples.size() +
                             " examples to " + filename);

        } catch (IOException e) {
            System.err.println("[ML] Error exporting data: " + e.getMessage());
        }
    }

    /**
     * Generate collection statistics report
     */
    public String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Behavior Data Collection Report ===\n");
        report.append("Collection time: ").append(totalCollectionTime / 1000.0).append(" seconds\n");
        report.append("Examples collected: ").append(collectedExamples.size()).append("\n");
        report.append("Unique ants tracked: ").append(trackedAntIds.size()).append("\n");
        report.append("Collection interval: ").append(collectionInterval).append(" ticks\n\n");

        if (!stateCounts.isEmpty()) {
            report.append("Behavior state distribution:\n");
            for (Map.Entry<AntBehaviorClassifier.BehaviorState, Integer> entry :
                 stateCounts.entrySet()) {
                double percentage = (entry.getValue() * 100.0) / collectedExamples.size();
                report.append(String.format("  %s: %d (%.1f%%)\n",
                    entry.getKey(), entry.getValue(), percentage));
            }
        }

        // Quality assessment
        report.append("\nData quality assessment:\n");
        report.append(String.format("  Examples per ant: %.1f\n",
            (double) collectedExamples.size() / Math.max(1, trackedAntIds.size())));

        if (collectedExamples.size() < 100) {
            report.append("  Warning: Small dataset. Collect more data for better ML results.\n");
        } else {
            report.append("  Dataset size: Good for basic ML training.\n");
        }

        return report.toString();
    }

    /**
     * Balance the dataset by undersampling majority classes
     */
    public void balanceDataset() {
        if (collectedExamples.isEmpty()) return;

        // Find minimum class count
        Map<AntBehaviorClassifier.BehaviorState, Integer> counts = new HashMap<>();
        for (AntBehaviorClassifier.TrainingExample example : collectedExamples) {
            counts.merge(example.actualState, 1, Integer::sum);
        }

        int minCount = Collections.min(counts.values());

        // Undersample to balance
        Map<AntBehaviorClassifier.BehaviorState, List<AntBehaviorClassifier.TrainingExample>> classExamples = new HashMap<>();
        for (AntBehaviorClassifier.TrainingExample example : collectedExamples) {
            classExamples.computeIfAbsent(example.actualState, k -> new ArrayList<>()).add(example);
        }

        List<AntBehaviorClassifier.TrainingExample> balancedExamples = new ArrayList<>();
        Random random = new Random();

        for (Map.Entry<AntBehaviorClassifier.BehaviorState, List<AntBehaviorClassifier.TrainingExample>> entry :
             classExamples.entrySet()) {
            List<AntBehaviorClassifier.TrainingExample> examples = entry.getValue();
            Collections.shuffle(examples);

            int samplesToTake = Math.min(examples.size(), minCount);
            balancedExamples.addAll(examples.subList(0, samplesToTake));
        }

        System.out.println("[ML] Dataset balanced: " + balancedExamples.size() +
                         " examples (was " + collectedExamples.size() + ")");

        collectedExamples = balancedExamples;
    }

    /**
     * Split data for training/testing
     */
    public void splitData(double trainRatio, List<AntBehaviorClassifier.TrainingExample> trainData,
                          List<AntBehaviorClassifier.TrainingExample> testData) {
        if (trainRatio <= 0 || trainRatio >= 1) {
            throw new IllegalArgumentException("Train ratio must be between 0 and 1");
        }

        List<AntBehaviorClassifier.TrainingExample> shuffled = new ArrayList<>(collectedExamples);
        Collections.shuffle(shuffled);

        int splitPoint = (int) (shuffled.size() * trainRatio);

        trainData.addAll(shuffled.subList(0, splitPoint));
        testData.addAll(shuffled.subList(splitPoint, shuffled.size()));

        System.out.println("[ML] Data split: " + trainData.size() + " training, " +
                         testData.size() + " testing examples");
    }

    /**
     * Configure collection parameters
     */
    public void setCollectionInterval(int ticks) {
        this.collectionInterval = Math.max(1, ticks);
    }

    public boolean isCollecting() {
        return isCollecting;
    }

    public int getExampleCount() {
        return collectedExamples.size();
    }

    /**
     * Clear collected data
     */
    public void clearData() {
        collectedExamples.clear();
        trackedAntIds.clear();
        stateCounts.clear();
        tickCounter = 0;
        System.out.println("[ML] Cleared all collected data");
    }

    /**
     * Helper method to check if ant has a path
     */
    private boolean hasPath(Ant ant) {
        try {
            java.lang.reflect.Field pathField = Ant.class.getDeclaredField("path");
            pathField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<int[]> path = (List<int[]>) pathField.get(ant);
            return path != null && !path.isEmpty();
        } catch (Exception e) {
            return false; // Default to no path if access fails
        }
    }
}
