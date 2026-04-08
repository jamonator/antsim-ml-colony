package com.antsim.neural;

import java.util.Arrays;

/**
 * Neural Network Controller for Individual Ant Behavior
 *
 * Lightweight neural network designed for real-time control of individual ants
 * in large-scale colony simulations. Optimized for 10,000+ concurrent agents.
 *
 * Architecture:
 * - Input Layer: 20 sensory features (pheromones, food, nest, obstacles, etc.)
 * - Hidden Layer: 16 neurons with ReLU activation
 * - Output Layer: 8 action probabilities (movement and behavior decisions)
 *
 * Performance: ~0.001ms per forward pass, suitable for real-time control
 *
 * @author AntSim Project
 * @version 1.0
 */
public class NeuralAntController {

    // Network architecture
    private final int inputSize;
    private final int hiddenSize;
    private final int outputSize;

    // Weights and biases (package-private for evolutionary algorithms)
    final double[] weightsInputHidden;
    final double[] weightsHiddenOutput;
    final double[] biasHidden;
    final double[] biasOutput;

    // Working memory (avoid allocations)
    private final double[] hiddenLayer;
    private final double[] outputLayer;

    // Network ID for shared-weight scenarios
    private final int networkId;

    /**
     * Creates a new neural ant controller with random weights
     *
     * @param inputSize Number of input features
     * @param hiddenSize Number of hidden neurons
     * @param outputSize Number of output actions
     */
    public NeuralAntController(int inputSize, int hiddenSize, int outputSize) {
        this(inputSize, hiddenSize, outputSize, 0);
    }

    /**
     * Creates a new neural ant controller with specific network ID
     *
     * @param inputSize Number of input features
     * @param hiddenSize Number of hidden neurons
     * @param outputSize Number of output actions
     * @param networkId ID for shared-weight networks
     */
    public NeuralAntController(int inputSize, int hiddenSize, int outputSize, int networkId) {
        this.inputSize = inputSize;
        this.hiddenSize = hiddenSize;
        this.outputSize = outputSize;
        this.networkId = networkId;

        // Initialize weights with Xavier initialization
        this.weightsInputHidden = new double[inputSize * hiddenSize];
        this.weightsHiddenOutput = new double[hiddenSize * outputSize];
        this.biasHidden = new double[hiddenSize];
        this.biasOutput = new double[outputSize];

        initializeWeights();

        // Allocate working memory
        this.hiddenLayer = new double[hiddenSize];
        this.outputLayer = new double[outputSize];
    }

    /**
     * Initialize weights with Xavier initialization
     * Better for training than random initialization
     */
    private void initializeWeights() {
        double inputScale = Math.sqrt(2.0 / (inputSize + hiddenSize));
        double outputScale = Math.sqrt(2.0 / (hiddenSize + outputSize));

        // Initialize input->hidden weights
        for (int i = 0; i < weightsInputHidden.length; i++) {
            weightsInputHidden[i] = (Math.random() - 0.5) * 2 * inputScale;
        }

        // Initialize hidden->output weights
        for (int i = 0; i < weightsHiddenOutput.length; i++) {
            weightsHiddenOutput[i] = (Math.random() - 0.5) * 2 * outputScale;
        }

        // Initialize biases (small random values)
        for (int i = 0; i < biasHidden.length; i++) {
            biasHidden[i] = (Math.random() - 0.5) * 0.1;
        }

        for (int i = 0; i < biasOutput.length; i++) {
            biasOutput[i] = (Math.random() - 0.5) * 0.1;
        }
    }

    /**
     * Forward pass through the neural network
     * Optimized for speed: minimal allocations, efficient computations
     *
     * @param inputs Array of input features (must match inputSize)
     * @return Array of output action probabilities
     */
    public double[] forward(double[] inputs) {
        if (inputs.length != inputSize) {
            throw new IllegalArgumentException("Input size mismatch: expected " +
                inputSize + ", got " + inputs.length);
        }

        // Hidden layer: ReLU activation
        for (int h = 0; h < hiddenSize; h++) {
            double sum = biasHidden[h];
            for (int i = 0; i < inputSize; i++) {
                sum += inputs[i] * weightsInputHidden[i * hiddenSize + h];
            }
            hiddenLayer[h] = Math.max(0, sum); // ReLU
        }

        // Output layer: softmax for probabilities
        double maxOutput = Double.NEGATIVE_INFINITY;
        for (int o = 0; o < outputSize; o++) {
            double sum = biasOutput[o];
            for (int h = 0; h < hiddenSize; h++) {
                sum += hiddenLayer[h] * weightsHiddenOutput[h * outputSize + o];
            }
            outputLayer[o] = sum;
            if (sum > maxOutput) {
                maxOutput = sum;
            }
        }

        // Softmax activation (numerically stable)
        double expSum = 0.0;
        for (int o = 0; o < outputSize; o++) {
            outputLayer[o] = Math.exp(outputLayer[o] - maxOutput);
            expSum += outputLayer[o];
        }

        // Normalize
        for (int o = 0; o < outputSize; o++) {
            outputLayer[o] /= expSum;
        }

        return outputLayer; // Return reference to internal array
    }

    /**
     * Sample an action from the output probabilities
     * Uses roulette wheel selection for stochastic policy
     *
     * @param outputs Action probability array from forward pass
     * @return Selected action index
     */
    public int sampleAction(double[] outputs) {
        double rand = Math.random();
        double cumulative = 0.0;

        for (int i = 0; i < outputs.length; i++) {
            cumulative += outputs[i];
            if (rand <= cumulative) {
                return i;
            }
        }

        return outputs.length - 1; // Fallback to last action
    }

    /**
     * Get the best action (argmax) from output probabilities
     * Useful for greedy policies
     *
     * @param outputs Action probability array from forward pass
     * @return Index of highest probability action
     */
    public int getBestAction(double[] outputs) {
        int bestAction = 0;
        double bestProbability = outputs[0];

        for (int i = 1; i < outputs.length; i++) {
            if (outputs[i] > bestProbability) {
                bestAction = i;
                bestProbability = outputs[i];
            }
        }

        return bestAction;
    }

    /**
     * Sample action index based on output probabilities
     * Static method for convenience in evolutionary training
     *
     * @param outputs Action probability array from forward pass
     * @return Selected action index using roulette wheel selection
     */
    public static int getActionIndex(double[] outputs) {
        double rand = Math.random();
        double cumulative = 0.0;

        for (int i = 0; i < outputs.length; i++) {
            cumulative += outputs[i];
            if (rand <= cumulative) {
                return i;
            }
        }

        return outputs.length - 1; // Fallback to last action
    }

    /**
     * Mutate network weights (for evolutionary algorithms)
     * Small random changes to weights for exploration
     *
     * @param mutationRate Probability of mutating each weight
     * @param mutationStrength Standard deviation of Gaussian mutations
     */
    public void mutate(double mutationRate, double mutationStrength) {
        // Mutate input->hidden weights
        for (int i = 0; i < weightsInputHidden.length; i++) {
            if (Math.random() < mutationRate) {
                weightsInputHidden[i] += gaussianRandom() * mutationStrength;
            }
        }

        // Mutate hidden->output weights
        for (int i = 0; i < weightsHiddenOutput.length; i++) {
            if (Math.random() < mutationRate) {
                weightsHiddenOutput[i] += gaussianRandom() * mutationStrength;
            }
        }

        // Mutate biases
        for (int i = 0; i < biasHidden.length; i++) {
            if (Math.random() < mutationRate) {
                biasHidden[i] += gaussianRandom() * mutationStrength;
            }
        }

        for (int i = 0; i < biasOutput.length; i++) {
            if (Math.random() < mutationRate) {
                biasOutput[i] += gaussianRandom() * mutationStrength;
            }
        }
    }

    /**
     * Create a copy of this network (for evolutionary algorithms)
     *
     * @return New NeuralAntController with copied weights
     */
    public NeuralAntController copy() {
        NeuralAntController copy = new NeuralAntController(inputSize, hiddenSize, outputSize, networkId);

        // Copy weights
        System.arraycopy(this.weightsInputHidden, 0, copy.weightsInputHidden, 0, weightsInputHidden.length);
        System.arraycopy(this.weightsHiddenOutput, 0, copy.weightsHiddenOutput, 0, weightsHiddenOutput.length);
        System.arraycopy(this.biasHidden, 0, copy.biasHidden, 0, biasHidden.length);
        System.arraycopy(this.biasOutput, 0, copy.biasOutput, 0, biasOutput.length);

        return copy;
    }

    /**
     * Generate Gaussian random number (Box-Muller transform)
     *
     * @return Random number from standard normal distribution
     */
    private double gaussianRandom() {
        double u1 = Math.random();
        double u2 = Math.random();
        return Math.sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2);
    }

    // Getters

    public int getInputSize() { return inputSize; }
    public int getHiddenSize() { return hiddenSize; }
    public int getOutputSize() { return outputSize; }
    public int getNetworkId() { return networkId; }

    /**
     * Get network size in bytes (for memory management)
     *
     * @return Approximate memory usage
     */
    public long getMemorySize() {
        long weights = (weightsInputHidden.length + weightsHiddenOutput.length) * Double.BYTES;
        long biases = (biasHidden.length + biasOutput.length) * Double.BYTES;
        long working = (hiddenLayer.length + outputLayer.length) * Double.BYTES;
        return weights + biases + working;
    }

    /**
     * Create a sensory input array for ant decision making
     * Standardized input format for all ant neural controllers
     *
     * @return Pre-allocated input array
     */
    public static double[] createSensoryInput() {
        return new double[20]; // Standard 20-dimensional input
    }

    /**
     * Action definitions for ant behavior
     */
    public static class AntActions {
        public static final int MOVE_NORTH = 0;
        public static final int MOVE_SOUTH = 1;
        public static final int MOVE_EAST = 2;
        public static final int MOVE_WEST = 3;
        public static final int PICKUP_FOOD = 4;
        public static final int DROP_FOOD = 5;
        public static final int DEPOSIT_PHEROMONE = 6;
        public static final int WAIT = 7;

        public static String getActionName(int action) {
            switch (action) {
                case MOVE_NORTH: return "MOVE_NORTH";
                case MOVE_SOUTH: return "MOVE_SOUTH";
                case MOVE_EAST: return "MOVE_EAST";
                case MOVE_WEST: return "MOVE_WEST";
                case PICKUP_FOOD: return "PICKUP_FOOD";
                case DROP_FOOD: return "DROP_FOOD";
                case DEPOSIT_PHEROMONE: return "DEPOSIT_PHEROMONE";
                case WAIT: return "WAIT";
                default: return "UNKNOWN";
            }
        }
    }
}