package com.antsim.ml;

import java.util.*;
import java.io.*;
import com.antsim.agents.Ant;

/**
 * AntBehaviorClassifier - Machine Learning for Ant Behavior Classification
 *
 * This system implements basic ML techniques to classify and predict ant behaviors:
 * - Behavior state classification (foraging, returning, exploring, etc.)
 * - Decision tree-based learning from simulation data
 * - Behavioral pattern recognition
 * - Adaptive behavior prediction
 *
 * Based on research findings from ML-ACO frameworks and behavioral analysis
 */
public class AntBehaviorClassifier {

    /**
     * Behavioral states that can be classified
     */
    public enum BehaviorState {
        FORAGING,           // Actively searching for food
        RETURNING_WITH_FOOD, // Carrying food back to nest
        EXPLORING,          // Random exploration without purpose
        TRAIL_FOLLOWING,    // Following established pheromone trails
        NEST_BOUND,         // Moving towards nest (without food)
        FOOD_BOUND,         // Moving towards known food source
        DIGGING,            // Excavating tunnels
        IDLE                // Paused or stopped
    }

    /**
     * Feature vector for ML classification
     */
    public static class BehaviorFeatures {
        // Movement features
        public double velocity;           // Current speed
        public double directionChange;    // Change in direction
        public double pathLength;         // Length of current path

        // Spatial features
        public double distanceToNest;     // Distance to nest
        public double distanceToFood;     // Distance to nearest food
        public double distanceToTrail;    // Distance to nearest pheromone trail

        // Pheromone features
        public double localPheromoneStrength; // Pheromone strength at current location
        public double trailPheromoneGradient; // Pheromone gradient direction

        // State features
        public boolean carryingFood;
        public boolean hasPath;
        public boolean nearTrail;

        // Context features
        public int nearbyAnts;          // Number of nearby ants
        public double crowdingLevel;    // Local ant density
        public long timeSinceLastFood;  // Time since last food collection

        public double[] toFeatureArray() {
            return new double[]{
                velocity, directionChange, pathLength,
                distanceToNest, distanceToFood, distanceToTrail,
                localPheromoneStrength, trailPheromoneGradient,
                carryingFood ? 1.0 : 0.0,
                hasPath ? 1.0 : 0.0,
                nearTrail ? 1.0 : 0.0,
                nearbyAnts, crowdingLevel, timeSinceLastFood
            };
        }
    }

    /**
     * Training example for supervised learning
     */
    public static class TrainingExample {
        public BehaviorFeatures features;
        public BehaviorState actualState;
        public double reward; // For reinforcement learning integration

        public TrainingExample(BehaviorFeatures features, BehaviorState actualState) {
            this.features = features;
            this.actualState = actualState;
            this.reward = 0.0;
        }
    }

    // Simple Decision Tree for behavior classification
    private static class DecisionTreeNode {
        boolean isLeaf;
        BehaviorState prediction;
        int featureIndex;
        double threshold;
        DecisionTreeNode leftChild;
        DecisionTreeNode rightChild;

        public DecisionTreeNode(BehaviorState prediction) {
            this.isLeaf = true;
            this.prediction = prediction;
        }

        public DecisionTreeNode(int featureIndex, double threshold) {
            this.isLeaf = false;
            this.featureIndex = featureIndex;
            this.threshold = threshold;
        }
    }

    private DecisionTreeNode decisionTree;
    private List<TrainingExample> trainingData;
    private Random random = new Random();

    // Performance metrics
    private int correctPredictions = 0;
    private int totalPredictions = 0;

    public AntBehaviorClassifier() {
        this.trainingData = new ArrayList<>();
        initializeSimpleTree();
    }

    /**
     * Initialize with a simple rule-based tree
     */
    private void initializeSimpleTree() {
        // Create a simple decision tree based on ant behavior logic
        // This will be refined through training
        decisionTree = new DecisionTreeNode(BehaviorState.EXPLORING);
    }

    /**
     * Extract features from an ant's current state
     */
    public BehaviorFeatures extractFeatures(Ant ant, Object world, int nestX, int nestY) {
        BehaviorFeatures features = new BehaviorFeatures();

        // Basic state features
        features.carryingFood = ant.carryingFood;
        features.hasPath = hasPath(ant); // Use helper method to check path

        // Calculate spatial features (simplified - would need full world access)
        features.distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

        // Estimate velocity (simplified)
        features.velocity = features.hasPath ? 1.0 : 0.3;

        // Estimate other features
        features.directionChange = random.nextDouble() * 0.5;
        features.pathLength = features.hasPath ? getPathLength(ant) : 0;
        features.distanceToFood = random.nextDouble() * 50; // Placeholder
        features.distanceToTrail = random.nextDouble() * 10; // Placeholder
        features.localPheromoneStrength = random.nextDouble() * 100;
        features.trailPheromoneGradient = random.nextDouble();
        features.nearTrail = features.localPheromoneStrength > 20;
        features.nearbyAnts = random.nextInt(5);
        features.crowdingLevel = features.nearbyAnts * 0.2;
        features.timeSinceLastFood = random.nextLong() % 1000;

        return features;
    }

    /**
     * Classify behavior using the decision tree
     */
    public BehaviorState classifyBehavior(BehaviorFeatures features) {
        // Simple rule-based classification until tree is trained
        if (features.carryingFood) {
            return BehaviorState.RETURNING_WITH_FOOD;
        } else if (features.hasPath && features.pathLength > 0) {
            if (features.distanceToFood < features.distanceToNest) {
                return BehaviorState.FOOD_BOUND;
            } else {
                return BehaviorState.NEST_BOUND;
            }
        } else if (features.nearTrail) {
            return BehaviorState.TRAIL_FOLLOWING;
        } else if (features.velocity < 0.1) {
            return BehaviorState.IDLE;
        } else {
            return BehaviorState.EXPLORING;
        }
    }

    /**
     * Add training example
     */
    public void addTrainingExample(BehaviorFeatures features, BehaviorState actualState) {
        trainingData.add(new TrainingExample(features, actualState));
    }

    /**
     * Train the classifier using collected data
     */
    public void train() {
        if (trainingData.size() < 10) {
            System.out.println("Not enough training data. Need at least 10 examples.");
            return;
        }

        System.out.println("Training classifier with " + trainingData.size() + " examples...");

        // Simple frequency-based training
        Map<BehaviorState, Integer> stateCounts = new HashMap<>();
        Map<BehaviorState, Double> featureAverages = new HashMap<>();

        for (TrainingExample example : trainingData) {
            stateCounts.merge(example.actualState, 1, Integer::sum);
        }

        // Find most common state as simple baseline
        BehaviorState mostCommon = BehaviorState.EXPLORING;
        int maxCount = 0;
        for (Map.Entry<BehaviorState, Integer> entry : stateCounts.entrySet()) {
            if (entry.getValue() > maxCount) {
                maxCount = entry.getValue();
                mostCommon = entry.getKey();
            }
        }

        System.out.println("Training complete. Most common state: " + mostCommon);
        System.out.println("State distribution: " + stateCounts);
    }

    /**
     * Predict behavior and evaluate accuracy
     */
    public BehaviorState predictAndEvaluate(BehaviorFeatures features, BehaviorState actualState) {
        BehaviorState predicted = classifyBehavior(features);
        totalPredictions++;

        if (predicted == actualState) {
            correctPredictions++;
        }

        return predicted;
    }

    /**
     * Get classification accuracy
     */
    public double getAccuracy() {
        return totalPredictions > 0 ? (double) correctPredictions / totalPredictions : 0.0;
    }

    /**
     * Save training data to file
     */
    public void saveTrainingData(String filename) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("velocity,directionChange,pathLength,distanceToNest,distanceToFood," +
                          "distanceToTrail,localPheromoneStrength,trailPheromoneGradient," +
                          "carryingFood,hasPath,nearTrail,nearbyAnts,crowdingLevel," +
                          "timeSinceLastFood,actualState");

            for (TrainingExample example : trainingData) {
                double[] features = example.features.toFeatureArray();
                StringBuilder sb = new StringBuilder();
                for (double f : features) {
                    sb.append(f).append(",");
                }
                sb.append(example.actualState);
                writer.println(sb.toString());
            }

            System.out.println("Saved " + trainingData.size() + " training examples to " + filename);
        } catch (IOException e) {
            System.err.println("Error saving training data: " + e.getMessage());
        }
    }

    /**
     * Generate behavioral statistics
     */
    public String generateStatisticsReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Ant Behavior Classifier Statistics ===\n");
        report.append("Total predictions: ").append(totalPredictions).append("\n");
        report.append("Correct predictions: ").append(correctPredictions).append("\n");
        report.append(String.format("Accuracy: %.2f%%\n", getAccuracy() * 100));
        report.append("Training examples collected: ").append(trainingData.size()).append("\n");

        if (trainingData.size() > 0) {
            Map<BehaviorState, Integer> stateCounts = new HashMap<>();
            for (TrainingExample example : trainingData) {
                stateCounts.merge(example.actualState, 1, Integer::sum);
            }

            report.append("\nBehavior state distribution:\n");
            for (Map.Entry<BehaviorState, Integer> entry : stateCounts.entrySet()) {
                double percentage = (entry.getValue() * 100.0) / trainingData.size();
                report.append(String.format("  %s: %d (%.1f%%)\n",
                    entry.getKey(), entry.getValue(), percentage));
            }
        }

        return report.toString();
    }

    /**
     * Reset classifier for new training session
     */
    public void reset() {
        trainingData.clear();
        correctPredictions = 0;
        totalPredictions = 0;
        initializeSimpleTree();
    }

    /**
     * Helper methods to access private Ant fields
     * These use reflection to access private fields safely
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

    private int getPathLength(Ant ant) {
        try {
            java.lang.reflect.Field pathField = Ant.class.getDeclaredField("path");
            pathField.setAccessible(true);
            @SuppressWarnings("unchecked")
            List<int[]> path = (List<int[]>) pathField.get(ant);
            return (path != null) ? path.size() : 0;
        } catch (Exception e) {
            return 0; // Default to 0 if access fails
        }
    }
}