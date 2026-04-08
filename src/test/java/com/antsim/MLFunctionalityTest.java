package com.antsim;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import static org.junit.jupiter.api.Assertions.*;

import com.antsim.ml.cnn.CNNBehaviorClassifier;
import com.antsim.ml.AntBehaviorClassifier;

import java.awt.image.BufferedImage;

/**
 * MLFunctionalityTest - Basic functionality tests for ML components
 */
public class MLFunctionalityTest {

    @Test
    @DisplayName("Test CNN Behavior Classifier initialization")
    public void testCNNClassifierInitialization() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();

        assertNotNull(classifier, "Classifier should be initialized");
        classifier.initializeModel();

        System.out.println("✅ CNN Classifier initialized successfully");
    }

    @Test
    @DisplayName("Test basic behavior classification")
    public void testBasicClassification() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();
        classifier.initializeModel();

        // Create test features
        AntBehaviorClassifier.BehaviorFeatures features =
            new AntBehaviorClassifier.BehaviorFeatures();
        features.velocity = 1.5;
        features.carryingFood = false;
        features.hasPath = true;
        features.pathLength = 10.0;

        BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);

        CNNBehaviorClassifier.ClassificationResult result =
            classifier.classifyBehavior(features, dummyImage);

        assertNotNull(result, "Classification result should not be null");
        assertNotNull(result.predictedState, "Predicted state should not be null");
        assertTrue(result.confidence >= 0.0 && result.confidence <= 1.0,
                   "Confidence should be between 0 and 1");
        assertTrue(result.inferenceTimeMs >= 0, "Inference time should be non-negative");

        System.out.println("✅ Classification test passed: " + result);
    }

    @Test
    @DisplayName("Test deterministic behavior")
    public void testDeterministicBehavior() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();
        classifier.initializeModel();

        // Create same test features twice
        AntBehaviorClassifier.BehaviorFeatures features =
            new AntBehaviorClassifier.BehaviorFeatures();
        features.velocity = 1.0;
        features.carryingFood = true;

        BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);

        CNNBehaviorClassifier.ClassificationResult result1 =
            classifier.classifyBehavior(features, dummyImage);
        CNNBehaviorClassifier.ClassificationResult result2 =
            classifier.classifyBehavior(features, dummyImage);

        // Results should be identical (deterministic)
        assertEquals(result1.predictedState, result2.predictedState,
                     "Classification should be deterministic");
        assertEquals(result1.confidence, result2.confidence, 0.001,
                     "Confidence should be deterministic");

        System.out.println("✅ Deterministic behavior test passed");
    }

    @Test
    @DisplayName("Test statistics tracking")
    public void testStatisticsTracking() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();
        classifier.initializeModel();

        // Perform some classifications
        for (int i = 0; i < 5; i++) {
            AntBehaviorClassifier.BehaviorFeatures features =
                new AntBehaviorClassifier.BehaviorFeatures();
            features.velocity = Math.random() * 2.0;
            features.carryingFood = i % 2 == 0;

            BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
            classifier.classifyBehavior(features, dummyImage);
        }

        var stats = classifier.getStatistics();

        assertNotNull(stats, "Statistics should not be null");
        assertEquals(5, stats.get("totalPredictions"),
                     "Should track 5 predictions");
        assertTrue((Double) stats.get("avgInferenceTimeMs") >= 0.0,
                   "Average inference time should be non-negative");

        System.out.println("✅ Statistics tracking test passed");
        System.out.println("   Stats: " + stats);
    }

    @Test
    @DisplayName("Test training data management")
    public void testTrainingDataManagement() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();

        // Add some training examples
        for (int i = 0; i < 10; i++) {
            AntBehaviorClassifier.BehaviorFeatures features =
                new AntBehaviorClassifier.BehaviorFeatures();
            features.velocity = Math.random() * 2.0;

            BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
            CNNBehaviorClassifier.TrainingExample example =
                new CNNBehaviorClassifier.TrainingExample(
                    features, dummyImage,
                    CNNBehaviorClassifier.BehaviorState.EXPLORING);
            classifier.addTrainingExample(example);
        }

        var stats = classifier.getStatistics();
        assertEquals(10, stats.get("trainingExamples"),
                     "Should have 10 training examples");

        System.out.println("✅ Training data management test passed");
    }

    @Test
    @DisplayName("Test fallback classification")
    public void testFallbackClassification() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();
        classifier.initializeModel();

        // Test edge cases
        AntBehaviorClassifier.BehaviorFeatures features =
            new AntBehaviorClassifier.BehaviorFeatures();
        features.velocity = 0.0; // Very slow - should be IDLE
        features.carryingFood = false;

        BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
        CNNBehaviorClassifier.ClassificationResult result =
            classifier.classifyBehavior(features, dummyImage);

        assertNotNull(result, "Fallback should produce result");
        assertTrue(result.confidence > 0.05,
                   "Fallback should have reasonable confidence (>5%)");

        System.out.println("✅ Fallback classification test passed: " + result.predictedState +
                          " (confidence: " + (result.confidence * 100) + "%)");
    }

    @Test
    @DisplayName("Performance benchmark test")
    public void testPerformanceBenchmark() {
        CNNBehaviorClassifier classifier = new CNNBehaviorClassifier();
        classifier.initializeModel();

        AntBehaviorClassifier.BehaviorFeatures features =
            new AntBehaviorClassifier.BehaviorFeatures();
        features.velocity = 1.0;

        BufferedImage dummyImage = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);

        // Warmup
        for (int i = 0; i < 3; i++) {
            classifier.classifyBehavior(features, dummyImage);
        }

        // Benchmark
        long startTime = System.currentTimeMillis();
        for (int i = 0; i < 100; i++) {
            classifier.classifyBehavior(features, dummyImage);
        }
        long endTime = System.currentTimeMillis();

        double avgTime = (endTime - startTime) / 100.0;
        System.out.println("✅ Performance benchmark: " + avgTime + "ms per classification");
        assertTrue(avgTime < 50.0, "Classification should be fast (<50ms)");
    }
}