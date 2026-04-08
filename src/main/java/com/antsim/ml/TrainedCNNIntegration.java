package com.antsim.ml;

import com.antsim.agents.Ant;

import java.util.*;
import java.io.*;

/**
 * TrainedCNNIntegration - Integrates the real trained CNN model into simulation
 * This replaces the mock CNN with the actual trained model
 */
public class TrainedCNNIntegration {

    private static final int INPUT_SIZE = 8;
    private static final int HIDDEN1_SIZE = 64;
    private static final int HIDDEN2_SIZE = 32;
    private static final int OUTPUT_SIZE = 8;

    // Neural network weights (loaded from trained model)
    private double[][] weights1;
    private double[][] weights2;
    private double[][] weights3;
    private double[] bias1;
    private double[] bias2;
    private double[] bias3;

    private boolean modelLoaded = false;
    private static TrainedCNNIntegration instance;

    private String[] behaviorNames = {
        "FORAGING", "RETURNING_WITH_FOOD", "EXPLORING", "TRAIL_FOLLOWING",
        "NEST_BOUND", "FOOD_BOUND", "DIGGING", "IDLE"
    };

    private TrainedCNNIntegration() {
        loadModel();
    }

    public static synchronized TrainedCNNIntegration getInstance() {
        if (instance == null) {
            instance = new TrainedCNNIntegration();
        }
        return instance;
    }

    private void loadModel() {
        try {
            File modelFile = new File("models/real_cnn/trained_model.dat");
            if (!modelFile.exists()) {
                System.err.println("[CNN] Trained model not found at: " + modelFile.getAbsolutePath());
                System.err.println("[CNN] Using fallback classification");
                modelLoaded = false;
                return;
            }

            DataInputStream dis = new DataInputStream(new FileInputStream(modelFile));

            // Load weights
            weights1 = readMatrix(dis, INPUT_SIZE, HIDDEN1_SIZE);
            weights2 = readMatrix(dis, HIDDEN1_SIZE, HIDDEN2_SIZE);
            weights3 = readMatrix(dis, HIDDEN2_SIZE, OUTPUT_SIZE);

            // Load biases
            bias1 = readArray(dis, HIDDEN1_SIZE);
            bias2 = readArray(dis, HIDDEN2_SIZE);
            bias3 = readArray(dis, OUTPUT_SIZE);

            dis.close();

            modelLoaded = true;
            System.out.println("✅ [CNN] Real trained CNN model loaded successfully!");
            System.out.println("   Architecture: " + INPUT_SIZE + " -> " + HIDDEN1_SIZE + " -> " + HIDDEN2_SIZE + " -> " + OUTPUT_SIZE);
            System.out.println("   Model file: " + modelFile.getAbsolutePath());

        } catch (Exception e) {
            System.err.println("[CNN] Error loading trained model: " + e.getMessage());
            System.err.println("[CNN] Using fallback classification");
            modelLoaded = false;
        }
    }

    private double[][] readMatrix(DataInputStream dis, int rows, int cols) throws IOException {
        int r = dis.readInt();
        int c = dis.readInt();
        double[][] matrix = new double[r][c];
        for (int i = 0; i < r; i++) {
            for (int j = 0; j < c; j++) {
                matrix[i][j] = dis.readDouble();
            }
        }
        return matrix;
    }

    private double[] readArray(DataInputStream dis, int size) throws IOException {
        int s = dis.readInt();
        double[] array = new double[s];
        for (int i = 0; i < s; i++) {
            array[i] = dis.readDouble();
        }
        return array;
    }

    private double[] relu(double[] x) {
        double[] result = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            result[i] = Math.max(0, x[i]);
        }
        return result;
    }

    private double[] softmax(double[] x) {
        double max = Arrays.stream(x).max().orElse(0);
        double sum = 0;
        double[] exp = new double[x.length];
        for (int i = 0; i < x.length; i++) {
            exp[i] = Math.exp(x[i] - max);
            sum += exp[i];
        }
        for (int i = 0; i < x.length; i++) {
            exp[i] /= sum;
        }
        return exp;
    }

    private int argmax(double[] array) {
        int maxIndex = 0;
        double maxValue = array[0];
        for (int i = 1; i < array.length; i++) {
            if (array[i] > maxValue) {
                maxValue = array[i];
                maxIndex = i;
            }
        }
        return maxIndex;
    }

    /**
     * Main classification method - can be called from simulation
     */
    public ClassificationResult classifyBehavior(AntFeatures features) {
        long startTime = System.currentTimeMillis();

        try {
            if (!modelLoaded) {
                // Fallback to rule-based classification
                return fallbackClassification(features);
            }

            // Extract features for neural network
            double[] featureVector = extractFeatureVector(features);

            // Forward pass through neural network
            double[] h1 = new double[HIDDEN1_SIZE];
            for (int i = 0; i < HIDDEN1_SIZE; i++) {
                for (int j = 0; j < INPUT_SIZE; j++) {
                    h1[i] += featureVector[j] * weights1[j][i];
                }
                h1[i] += bias1[i];
            }
            h1 = relu(h1);

            double[] h2 = new double[HIDDEN2_SIZE];
            for (int i = 0; i < HIDDEN2_SIZE; i++) {
                for (int j = 0; j < HIDDEN1_SIZE; j++) {
                    h2[i] += h1[j] * weights2[j][i];
                }
                h2[i] += bias2[i];
            }
            h2 = relu(h2);

            double[] output = new double[OUTPUT_SIZE];
            for (int i = 0; i < OUTPUT_SIZE; i++) {
                for (int j = 0; j < HIDDEN2_SIZE; j++) {
                    output[i] += h2[j] * weights3[j][i];
                }
                output[i] += bias3[i];
            }
            output = softmax(output);

            int predictedClass = argmax(output);
            double confidence = output[predictedClass];
            String behaviorName = behaviorNames[predictedClass];

            long inferenceTime = System.currentTimeMillis() - startTime;

            return new ClassificationResult(behaviorName, predictedClass, confidence, output, inferenceTime);

        } catch (Exception e) {
            System.err.println("[CNN] Error during classification: " + e.getMessage());
            return fallbackClassification(features);
        }
    }

    /**
     * Extract and normalize features for the neural network
     */
    private double[] extractFeatureVector(AntFeatures features) {
        return new double[] {
            // Normalize features to match training data distribution
            features.velocity / 5.0,                          // Normalized velocity (0-1)
            features.distanceToFood / 1000.0,                 // Distance to food (normalized)
            features.distanceToNest / 1000.0,                 // Distance to nest (normalized)
            features.pheromoneStrength / 100.0,               // Pheromone strength (normalized)
            features.hasPath ? 1.0 : 0.0,                     // Binary: has path
            features.pathLength / 100.0,                      // Path length (normalized)
            features.nearTrail ? 1.0 : 0.0,                   // Binary: near trail
            features.energyLevel                              // Energy level (already 0-1)
        };
    }

    /**
     * Fallback classification using simple rules
     */
    private ClassificationResult fallbackClassification(AntFeatures features) {
        String behaviorName;
        int predictedClass;
        double confidence = 0.8;
        double[] probabilities = new double[OUTPUT_SIZE];

        // Simple rule-based classification
        if (features.carryingFood) {
            behaviorName = "RETURNING_WITH_FOOD";
            predictedClass = 1;
        } else if (features.distanceToFood < 50 && features.velocity > 0.5) {
            behaviorName = "FORAGING";
            predictedClass = 0;
        } else if (features.hasPath && features.pathLength > 0) {
            behaviorName = "TRAIL_FOLLOWING";
            predictedClass = 3;
        } else if (features.distanceToNest < 50) {
            behaviorName = "NEST_BOUND";
            predictedClass = 4;
        } else if (features.velocity < 0.1) {
            behaviorName = "IDLE";
            predictedClass = 7;
        } else {
            behaviorName = "EXPLORING";
            predictedClass = 2;
        }

        // Set probability distribution
        Arrays.fill(probabilities, 0.1 / (OUTPUT_SIZE - 1));
        probabilities[predictedClass] = confidence;

        return new ClassificationResult(behaviorName, predictedClass, confidence, probabilities, 1);
    }

    /**
     * Check if model is loaded and ready
     */
    public boolean isModelReady() {
        return modelLoaded;
    }

    /**
     * Get model information
     */
    public String getModelInfo() {
        if (modelLoaded) {
            return "Real Trained CNN (8->64->32->8) - Ready";
        } else {
            return "Fallback Rule-Based Classifier";
        }
    }

    /**
     * Classification result class
     */
    public static class ClassificationResult {
        public String behaviorName;
        public int behaviorClass;
        public double confidence;
        public double[] probabilities;
        public long inferenceTimeMs;

        public ClassificationResult(String behaviorName, int behaviorClass,
                                  double confidence, double[] probabilities, long inferenceTimeMs) {
            this.behaviorName = behaviorName;
            this.behaviorClass = behaviorClass;
            this.confidence = confidence;
            this.probabilities = probabilities;
            this.inferenceTimeMs = inferenceTimeMs;
        }

        @Override
        public String toString() {
            return String.format("Behavior: %s, Confidence: %.2f%%, Time: %dms",
                behaviorName, confidence * 100, inferenceTimeMs);
        }
    }

    /**
     * Ant features class - matches simulation data
     */
    public static class AntFeatures {
        public double velocity;
        public double distanceToFood;
        public double distanceToNest;
        public double pheromoneStrength;
        public boolean hasPath;
        public double pathLength;
        public boolean nearTrail;
        public double energyLevel;
        public boolean carryingFood;

        public AntFeatures(double velocity, double distanceToFood, double distanceToNest,
                         double pheromoneStrength, boolean hasPath, double pathLength,
                         boolean nearTrail, double energyLevel, boolean carryingFood) {
            this.velocity = velocity;
            this.distanceToFood = distanceToFood;
            this.distanceToNest = distanceToNest;
            this.pheromoneStrength = pheromoneStrength;
            this.hasPath = hasPath;
            this.pathLength = pathLength;
            this.nearTrail = nearTrail;
            this.energyLevel = energyLevel;
            this.carryingFood = carryingFood;
        }
    }

    // ==================== MAIN SIMULATION INTEGRATION METHODS ====================

    /**
     * Classify behavior for an ant in the simulation
     * This is the main method to call from the simulation loop
     */
    public static ClassificationResult classifyAntBehavior(Ant ant, int nestX, int nestY) {
        TrainedCNNIntegration cnn = getInstance();

        // Extract features from ant state
        AntFeatures features = extractAntFeatures(ant, nestX, nestY);

        // Classify using trained CNN
        ClassificationResult result = cnn.classifyBehavior(features);

        return result;
    }

    /**
     * Extract features from Ant object for classification
     */
    private static AntFeatures extractAntFeatures(Ant ant, int nestX, int nestY) {
        // Calculate velocity
        double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);

        // Calculate distances
        double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

        // Extract other features
        double pheromoneStrength = ant.pheromoneStrength;
        boolean hasPath = ant.hasFoodPath;
        double pathLength = 0; // Could be calculated from path if available
        boolean nearTrail = pheromoneStrength > 10;
        double energyLevel = ant.energy;
        boolean carryingFood = ant.carryingFood;

        // Estimate distance to food (simplified - in real simulation this would come from world knowledge)
        double distanceToFood = 500; // Default/unknown

        return new AntFeatures(velocity, distanceToFood, distanceToNest, pheromoneStrength,
                              hasPath, pathLength, nearTrail, energyLevel, carryingFood);
    }

    /**
     * Demo/test method
     */
    public static void main(String[] args) {
        System.out.println("🧠 Real CNN Integration Test");
        System.out.println("============================");

        TrainedCNNIntegration cnn = getInstance();
        System.out.println("Model status: " + cnn.getModelInfo());
        System.out.println();

        // Test classification with sample features
        AntFeatures testFeatures = new AntFeatures(
            2.5,    // velocity
            150.0,  // distanceToFood
            300.0,  // distanceToNest
            45.0,   // pheromoneStrength
            true,   // hasPath
            25.0,   // pathLength
            true,   // nearTrail
            0.8,    // energyLevel
            false   // carryingFood
        );

        ClassificationResult result = cnn.classifyBehavior(testFeatures);

        System.out.println("Classification Result:");
        System.out.println("  Behavior: " + result.behaviorName);
        System.out.println("  Confidence: " + (result.confidence * 100) + "%");
        System.out.println("  Inference Time: " + result.inferenceTimeMs + "ms");
        System.out.println("  Probabilities:");
        for (int i = 0; i < result.probabilities.length; i++) {
            System.out.printf("    %s: %.2f%%%n", cnn.behaviorNames[i], result.probabilities[i] * 100);
        }
    }
}