package com.antsim.neural;

import java.util.Random;

/**
 * Comprehensive Demo for Neural Ant Controllers
 *
 * Demonstrates the complete workflow:
 * 1. Creating neural ant controllers
 * 2. Processing sensory inputs
 * 3. Making decisions with neural networks
 * 4. Training with evolutionary algorithms
 * 5. Evaluating performance
 *
 * @author AntSim Project
 * @version 1.0
 */
public class NeuralAntControllerDemo {

    public static void main(String[] args) {
        System.out.println("╔═══════════════════════════════════════════════════════════════╗");
        System.out.println("║   Neural Ant Controller Demonstration                          ║");
        System.out.println("║   Evolutionary Training + Neural Network Control              ║");
        System.out.println("╚═══════════════════════════════════════════════════════════════╝");
        System.out.println();

        // Demo 1: Individual Neural Controller
        System.out.println("┌─────────────────────────────────────────────────────────────┐");
        System.out.println("│ Demo 1: Individual Neural Controller                       │");
        System.out.println("└─────────────────────────────────────────────────────────────┘");
        demoIndividualController();
        System.out.println();

        // Demo 2: Sensory Processing
        System.out.println("┌─────────────────────────────────────────────────────────────┐");
        System.out.println("│ Demo 2: Sensory Input Processing                           │");
        System.out.println("└─────────────────────────────────────────────────────────────┘");
        demoSensoryProcessing();
        System.out.println();

        // Demo 3: Evolutionary Training
        System.out.println("┌─────────────────────────────────────────────────────────────┐");
        System.out.println("│ Demo 3: Evolutionary Training                              │");
        System.out.println("└─────────────────────────────────────────────────────────────┘");
        demoEvolutionaryTraining();
        System.out.println();

        System.out.println("╔═══════════════════════════════════════════════════════════════╗");
        System.out.println("║   Demo Complete!                                            ║");
        System.out.println("║   Neural ant controllers are ready for integration!         ║");
        System.out.println("╚═══════════════════════════════════════════════════════════════╝");
    }

    /**
     * Demo 1: Show how individual neural controllers work
     */
    private static void demoIndividualController() {
        System.out.println("Creating neural ant controller...");

        // Create a neural controller: 20 inputs, 16 hidden, 8 outputs
        NeuralAntController controller = new NeuralAntController(20, 16, 8);

        System.out.println("✓ Controller created");
        System.out.println("  Input size: " + controller.getInputSize());
        System.out.println("  Hidden size: " + controller.getHiddenSize());
        System.out.println("  Output size: " + controller.getOutputSize());
        System.out.println("  Memory usage: " + controller.getMemorySize() + " bytes");
        System.out.println();

        // Create sample inputs
        double[] inputs = new double[20];
        Random random = new Random();
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = random.nextDouble();
        }

        System.out.println("Processing neural decision...");
        long startTime = System.nanoTime();

        // Forward pass
        double[] outputs = controller.forward(inputs);

        long duration = System.nanoTime() - startTime;
        double durationMs = duration / 1_000_000.0;

        System.out.println("✓ Decision made in " + String.format("%.4f", durationMs) + " ms");
        System.out.println();

        System.out.println("Action probabilities:");
        for (int i = 0; i < outputs.length; i++) {
            String actionName = NeuralAntController.AntActions.getActionName(i);
            System.out.printf("  %2d: %-20s %.4f%n", i, actionName, outputs[i]);
        }
        System.out.println();

        // Sample an action
        int sampledAction = controller.sampleAction(outputs);
        int bestAction = controller.getBestAction(outputs);

        System.out.println("Sampled action: " + NeuralAntController.AntActions.getActionName(sampledAction));
        System.out.println("Best action: " + NeuralAntController.AntActions.getActionName(bestAction));
    }

    /**
     * Demo 2: Show sensory input processing
     */
    private static void demoSensoryProcessing() {
        System.out.println("Creating sensory input processor...");

        AntSensoryInputProcessor sensor = new AntSensoryInputProcessor(50);

        System.out.println("✓ Sensor created with max distance: 50");
        System.out.println();

        // Create mock environment
        MockEnvironment environment = new MockEnvironment();

        // Create ant state
        AntSensoryInputProcessor.AntState antState =
            new AntSensoryInputProcessor.AntState(23, 82);

        System.out.println("Ant position: (" + antState.x + ", " + antState.y + ")");
        System.out.println("Ant energy: " + antState.energy);
        System.out.println("Has food: " + antState.hasFood);
        System.out.println();

        System.out.println("Processing sensory inputs...");
        double[] inputs = sensor.processSensoryInput(antState, environment);

        System.out.println("✓ Sensory inputs processed (20 features)");
        System.out.println();

        System.out.println("Sensory input breakdown:");
        System.out.println("  Pheromones (N,S,E,W): " + formatArray(inputs, 0, 4));
        System.out.println("  Food detection (N,S,E,W): " + formatArray(inputs, 4, 8));
        System.out.println("  Obstacles (N,S,E,W): " + formatArray(inputs, 8, 12));
        System.out.println("  Current pheromone: " + String.format("%.2f", inputs[12]));
        System.out.println("  Distance to food: " + String.format("%.2f", inputs[13]));
        System.out.println("  Distance to nest: " + String.format("%.2f", inputs[14]));
        System.out.println("  Energy level: " + String.format("%.2f", inputs[15]));
        System.out.println("  Carrying food: " + String.format("%.2f", inputs[16]));
        System.out.println("  Nearby ants: " + String.format("%.2f", inputs[17]));
        System.out.println("  Random bias: " + String.format("%.2f", inputs[18]));
        System.out.println("  Time since food: " + String.format("%.2f", inputs[19]));
    }

    /**
     * Demo 3: Show evolutionary training
     */
    private static void demoEvolutionaryTraining() {
        System.out.println("Creating evolutionary trainer...");

        // Small population for quick demo
        EvolutionaryNeuralTrainer trainer = new EvolutionaryNeuralTrainer(
            20,   // Input size
            16,   // Hidden size
            8,    // Output size
            20    // Small population for demo
        );

        System.out.println("✓ Trainer created");
        System.out.println("  Population size: " + trainer.getPopulationSize());
        System.out.println();

        // Create mock environment for training
        MockEnvironment environment = new MockEnvironment();

        // Create fitness function
        EvolutionaryNeuralTrainer.FitnessFunction fitnessFunction =
            new EvolutionaryNeuralTrainer.ForagingFitnessFunction(100, 10, environment);

        System.out.println("Starting evolutionary training (20 generations)...");
        System.out.println();

        // Train for 20 generations
        long trainingStartTime = System.currentTimeMillis();
        trainer.train(20, fitnessFunction);
        long trainingDuration = System.currentTimeMillis() - trainingStartTime;

        System.out.println("Training completed in " + trainingDuration + " ms");
        System.out.println();

        // Get best network
        NeuralAntController bestNetwork = trainer.getBestNetwork();

        System.out.println("Best network performance:");
        System.out.println("  Network ID: " + bestNetwork.getNetworkId());
        System.out.println("  Fitness: " + String.format("%.2f", trainer.getBestFitness()));
        System.out.println();

        // Test best network
        System.out.println("Testing best network on simulation...");
        AntSensoryInputProcessor sensor = new AntSensoryInputProcessor();

        double testFitness = fitnessFunction.evaluate(bestNetwork);
        System.out.println("✓ Test fitness: " + String.format("%.2f", testFitness));
        System.out.println();

        System.out.println("Fitness history:");
        for (int i = 0; i < trainer.getFitnessHistory().size(); i += 5) {
            System.out.printf("  Generation %3d: %.2f%n", i, trainer.getFitnessHistory().get(i));
        }
    }

    /**
     * Format array subset for display
     */
    private static String formatArray(double[] array, int start, int end) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = start; i < end; i++) {
            if (i > start) sb.append(", ");
            sb.append(String.format("%.2f", array[i]));
        }
        sb.append("]");
        return sb.toString();
    }

    /**
     * Mock environment for demo purposes
     */
    static class MockEnvironment implements AntSensoryInputProcessor.EnvironmentState {

        private final Random random = new Random(42); // Fixed seed for reproducibility
        private final int width = 46;
        private final int height = 164;
        private final int nestX = 23;
        private final int nestY = 82;

        @Override
        public double getPheromoneStrength(int x, int y) {
            return random.nextDouble() * 1000;
        }

        @Override
        public boolean hasFood(int x, int y) {
            return random.nextDouble() > 0.95; // 5% chance
        }

        @Override
        public boolean isObstacle(int x, int y) {
            return random.nextDouble() > 0.98; // 2% chance
        }

        @Override
        public int getNearestFoodDistance(int x, int y) {
            return random.nextInt(50);
        }

        @Override
        public int getNestDistance(int x, int y) {
            int dx = x - nestX;
            int dy = y - nestY;
            return (int) Math.sqrt(dx * dx + dy * dy);
        }

        @Override
        public int getNearbyAntCount(int x, int y, int radius) {
            return random.nextInt(10);
        }

        public boolean isNest(int x, int y) {
            int dx = x - nestX;
            int dy = y - nestY;
            return (dx * dx + dy * dy) < 25; // Within 5 tiles
        }
    }
}