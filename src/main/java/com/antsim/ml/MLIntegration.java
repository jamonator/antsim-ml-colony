package com.antsim.ml;

import java.util.*;
import java.io.*;
import com.antsim.agents.Ant;
import com.antsim.ml.data.BehaviorDataCollector;

/**
 * MLIntegration - Main interface for Machine Learning integration with AntSim
 *
 * Provides a simple interface to incorporate ML capabilities into the simulation:
 * - Easy integration with existing Ant and GamePanel classes
 * - Automated data collection and training
 * - Real-time behavior prediction and analysis
 * - Performance monitoring and reporting
 */
public class MLIntegration {

    private AntBehaviorClassifier classifier;
    private BehaviorDataCollector dataCollector;
    private boolean isEnabled = false;
    private boolean isTrainingMode = false;

    // Performance monitoring
    private long lastUpdateTime = 0;
    private int updateCount = 0;
    private List<Double> accuracyHistory = new ArrayList<>();

    // Configuration
    private int autoTrainInterval = 1000; // Auto-train every N predictions
    private int predictionCount = 0;
    private boolean autoSaveData = true;
    private String dataSavePath = "ml_training_data/";

    public MLIntegration() {
        this.classifier = new AntBehaviorClassifier();
        this.dataCollector = new BehaviorDataCollector();

        // Create data directory if it doesn't exist
        new File(dataSavePath).mkdirs();
    }

    /**
     * Enable ML integration
     */
    public void enable() {
        isEnabled = true;
        System.out.println("[ML] Machine Learning integration enabled");
    }

    /**
     * Disable ML integration
     */
    public void disable() {
        isEnabled = false;
        System.out.println("[ML] Machine Learning integration disabled");
    }

    /**
     * Start training mode - collects data for ML training
     */
    public void startTrainingMode() {
        isTrainingMode = true;
        dataCollector.startCollection();
        System.out.println("[ML] Training mode started - collecting behavior data");
    }

    /**
     * Stop training mode and train the classifier
     */
    public void stopTrainingMode() {
        isTrainingMode = false;
        dataCollector.stopCollection();

        // Train the classifier with collected data
        trainClassifier();

        // Save data if auto-save is enabled
        if (autoSaveData) {
            saveCollectedData();
        }
    }

    /**
     * Train the classifier with collected data
     */
    public void trainClassifier() {
        if (dataCollector.getExampleCount() < 10) {
            System.out.println("[ML] Not enough data for training. Need at least 10 examples.");
            return;
        }

        System.out.println("[ML] Training classifier with " +
                         dataCollector.getExampleCount() + " examples...");

        // Add collected examples to classifier
        for (AntBehaviorClassifier.TrainingExample example :
             dataCollector.getCollectedExamples()) {
            classifier.addTrainingExample(example.features, example.actualState);
        }

        // Train the classifier
        classifier.train();

        System.out.println("[ML] Classifier training complete");
    }

    /**
     * Process an ant for ML data collection or prediction
     * Call this method from your main simulation loop
     */
    public void processAnt(Ant ant, Object world, int nestX, int nestY) {
        if (!isEnabled) return;

        try {
            if (isTrainingMode) {
                // Collect training data
                dataCollector.collectBehaviorData(ant, world, nestX, nestY, classifier);
            } else {
                // Make predictions
                AntBehaviorClassifier.BehaviorFeatures features =
                    classifier.extractFeatures(ant, world, nestX, nestY);

                AntBehaviorClassifier.BehaviorState predicted =
                    classifier.classifyBehavior(features);

                predictionCount++;

                // Auto-train periodically
                if (predictionCount % autoTrainInterval == 0) {
                    System.out.println("[ML] Auto-training triggered after " +
                                     predictionCount + " predictions");
                    trainClassifier();
                }
            }

            updateCount++;
            lastUpdateTime = System.currentTimeMillis();

        } catch (Exception e) {
            System.err.println("[ML] Error processing ant: " + e.getMessage());
        }
    }

    /**
     * Predict an ant's behavior state
     */
    public AntBehaviorClassifier.BehaviorState predictBehavior(Ant ant, Object world,
                                                               int nestX, int nestY) {
        if (!isEnabled) return null;

        AntBehaviorClassifier.BehaviorFeatures features =
            classifier.extractFeatures(ant, world, nestX, nestY);

        return classifier.classifyBehavior(features);
    }

    /**
     * Get detailed behavior analysis for an ant
     */
    public String analyzeAntBehavior(Ant ant, Object world, int nestX, int nestY) {
        if (!isEnabled) return "ML integration is disabled";

        AntBehaviorClassifier.BehaviorFeatures features =
            classifier.extractFeatures(ant, world, nestX, nestY);

        AntBehaviorClassifier.BehaviorState predicted = classifier.classifyBehavior(features);

        StringBuilder analysis = new StringBuilder();
        analysis.append("=== Ant Behavior Analysis ===\n");
        analysis.append(String.format("Predicted state: %s\n", predicted));
        analysis.append(String.format("Velocity: %.2f\n", features.velocity));
        analysis.append(String.format("Distance to nest: %.1f\n", features.distanceToNest));
        analysis.append(String.format("Carrying food: %s\n", features.carryingFood));
        analysis.append(String.format("Has path: %s\n", features.hasPath));
        analysis.append(String.format("Near trail: %s\n", features.nearTrail));
        analysis.append(String.format("Pheromone strength: %.1f\n", features.localPheromoneStrength));

        return analysis.toString();
    }

    /**
     * Save collected data to files
     */
    public void saveCollectedData() {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String csvFilename = dataSavePath + "behavior_data_" + timestamp + ".csv";

        dataCollector.exportToCSV(csvFilename);

        // Also save classifier training data
        String classifierData = dataSavePath + "classifier_data_" + timestamp + ".csv";
        classifier.saveTrainingData(classifierData);

        System.out.println("[ML] Data saved to " + dataSavePath);
    }

    /**
     * Generate comprehensive ML report
     */
    public String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== Machine Learning Integration Report ===\n\n");

        report.append("Status:\n");
        report.append(String.format("  Enabled: %s\n", isEnabled ? "Yes" : "No"));
        report.append(String.format("  Training mode: %s\n", isTrainingMode ? "Yes" : "No"));
        report.append(String.format("  Processed ants: %d\n", updateCount));
        report.append(String.format("  Predictions made: %d\n", predictionCount));

        report.append("\n");
        report.append(classifier.generateStatisticsReport());

        report.append("\n");
        report.append(dataCollector.generateReport());

        if (!accuracyHistory.isEmpty()) {
            double avgAccuracy = accuracyHistory.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
            report.append(String.format("\nAverage accuracy: %.2f%%\n", avgAccuracy * 100));
        }

        return report.toString();
    }

    /**
     * Configure ML integration settings
     */
    public void setAutoTrainInterval(int interval) {
        this.autoTrainInterval = Math.max(100, interval);
    }

    public void setAutoSaveData(boolean enabled) {
        this.autoSaveData = enabled;
    }

    public void setDataSavePath(String path) {
        this.dataSavePath = path;
        new File(path).mkdirs();
    }

    /**
     * Reset ML integration
     */
    public void reset() {
        classifier.reset();
        dataCollector.clearData();
        updateCount = 0;
        predictionCount = 0;
        accuracyHistory.clear();
        System.out.println("[ML] Integration reset");
    }

    /**
     * Get statistics about collected data
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("enabled", isEnabled);
        stats.put("trainingMode", isTrainingMode);
        stats.put("processedAnts", updateCount);
        stats.put("predictions", predictionCount);
        stats.put("collectedExamples", dataCollector.getExampleCount());
        stats.put("accuracy", classifier.getAccuracy());

        return stats;
    }

    /**
     * Example usage for integration with existing simulation
     */
    public static void demonstrateUsage() {
        System.out.println("=== ML Integration Usage Example ===\n");

        MLIntegration ml = new MLIntegration();

        // Enable ML
        ml.enable();

        // Start training mode
        ml.startTrainingMode();

        // In your main simulation loop:
        // ml.processAnt(ant, world, nestX, nestY);

        // Stop training and train classifier
        ml.stopTrainingMode();

        // Now make predictions
        // AntBehaviorClassifier.BehaviorState behavior = ml.predictBehavior(ant, world, nestX, nestY);

        // Generate reports
        System.out.println(ml.generateReport());

        System.out.println("\n=== Integration Points ===");
        System.out.println("1. Call processAnt() in your main simulation loop");
        System.out.println("2. Use startTrainingMode() to collect data");
        System.out.println("3. Use predictBehavior() for real-time classification");
        System.out.println("4. Call generateReport() for performance analysis");
    }

    public static void main(String[] args) {
        demonstrateUsage();
    }
}
