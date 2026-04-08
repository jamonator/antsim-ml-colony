package com.antsim.marl;

import ai.onnxruntime.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Multi-Agent Reinforcement Learning System for Ant Colonies
 *
 * Implements the hybrid architecture: Python training → ONNX export → Java execution
 * Designed for 10,000+ agents with sub-2ms batch inference latency.
 *
 * Architecture Components:
 * - Virtual thread orchestration for agent coordination
 * - ONNX Runtime for high-performance neural inference
 * - Centralized training, decentralized execution (CTDE) paradigm
 * - Mean Field MARL features for scalable coordination
 *
 * Performance Targets:
 * - 1-5 million actions/second (GPU)
 * - 100k+ actions/second per core (CPU)
 * - Sub-2ms batch inference latency
 * - 60+ FPS with 10,000+ neural-controlled agents
 *
 * @author AntSim Project
 * @version 1.0
 */
public class MARLAntColonySystem {

    // ONNX Runtime components
    private final OrtEnvironment ortEnvironment;
    private final OrtSession ortSession;

    // Thread management
    private final ExecutorService virtualThreadExecutor;
    private final ExecutorService inferenceExecutor;

    // Batching and coordination
    private final ArrayBlockingQueue<AgentBatch> batchQueue;
    private final int batchSize;
    private final int maxConcurrency;

    // Performance tracking
    private final AtomicInteger activeAgents;
    private final AtomicInteger processedActions;
    private volatile long lastInferenceTime;

    // System state
    private volatile boolean running;

    /**
     * Creates a new MARL ant colony system
     *
     * @param modelPath Path to trained ONNX model
     * @param batchSize Size of inference batches (8192-65536 recommended)
     * @param useGPU Enable GPU acceleration with CUDA
     */
    public MARLAntColonySystem(String modelPath, int batchSize, boolean useGPU) {
        this.batchSize = batchSize;
        this.maxConcurrency = batchSize * 2; // Allow some queue depth

        // Initialize ONNX Runtime
        this.ortEnvironment = OrtEnvironment.getEnvironment();

        OrtSession.SessionOptions sessionOptions = new OrtSession.SessionOptions();

        if (useGPU) {
            try {
                sessionOptions.addCUDA(0); // Use GPU 0
                System.out.println("[MARL] GPU acceleration enabled via CUDA");
            } catch (Exception e) {
                System.err.println("[MARL] CUDA not available, falling back to CPU");
                System.err.println("[MARL] Error: " + e.getMessage());
            }
        }

        // Configure thread count for CPU inference
        int numThreads = Runtime.getRuntime().availableProcessors();
        sessionOptions.setIntraOpNumThreads(numThreads);
        sessionOptions.setExecutionMode(ExecutionMode.SEQUENTIAL); // For better batching

        try {
            this.ortSession = ortEnvironment.createSession(modelPath, sessionOptions);
            System.out.println("[MARL] ONNX model loaded: " + modelPath);
            System.out.println("[MARL] Model inputs: " + ortSession.getInputInfo());
            System.out.println("[MARL] Model outputs: " + ortSession.getOutputInfo());
        } catch (OrtException e) {
            throw new RuntimeException("Failed to load ONNX model", e);
        }

        // Initialize thread pools
        this.virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
        this.inferenceExecutor = Executors.newFixedThreadPool(Math.max(1, numThreads / 2));

        // Initialize batch queue
        this.batchQueue = new ArrayBlockingQueue<>(8); // Allow up to 8 pending batches

        // Initialize counters
        this.activeAgents = new AtomicInteger(0);
        this.processedActions = new AtomicInteger(0);

        System.out.println("[MARL] MARL Ant Colony System initialized");
        System.out.println("[MARL] Batch size: " + batchSize);
        System.out.println("[MARL] Inference threads: " + (numThreads / 2));
    }

    /**
     * Start the MARL system
     */
    public void start() {
        running = true;

        // Launch inference consumer
        inferenceExecutor.submit(this::inferenceConsumer);

        System.out.println("[MARL] System started");
    }

    /**
     * Stop the MARL system gracefully
     */
    public void stop() {
        running = false;

        try {
            virtualThreadExecutor.shutdown();
            virtualThreadExecutor.awaitTermination(5, TimeUnit.SECONDS);

            inferenceExecutor.shutdown();
            inferenceExecutor.awaitTermination(5, TimeUnit.SECONDS);

            ortSession.close();
            ortEnvironment.close();

            System.out.println("[MARL] System stopped gracefully");
        } catch (Exception e) {
            System.err.println("[MARL] Error during shutdown: " + e.getMessage());
        }
    }

    /**
     * Process a collection of agents through the MARL system
     * Uses virtual threads for scalable agent coordination
     *
     * @param agents Array of agents to process
     * @param environment Environment state
     * @return Array of actions for each agent
     */
    public int[] processAgents(MARLAgent[] agents, MARLEnvironment environment) {
        activeAgents.set(agents.length);

        // Create completion tracking
        CompletableFuture<?>[] futures = new CompletableFuture[agents.length];
        int[] actions = new int[agents.length];

        // Submit agents for processing (virtual threads)
        for (int i = 0; i < agents.length; i++) {
            final int agentIndex = i;
            final MARLAgent agent = agents[i];

            futures[i] = CompletableFuture.runAsync(() -> {
                try {
                    // Gather observation for this agent
                    float[] observation = agent.getObservation(environment);

                    // Store observation and await action
                    agent.setPendingObservation(observation);

                } catch (Exception e) {
                    System.err.println("[MARL] Error processing agent " + agentIndex + ": " + e.getMessage());
                }
            }, virtualThreadExecutor);
        }

        // Wait for all observations to be gathered
        CompletableFuture.allOf(futures).join();

        // Process agents in batches
        processAgentsInBatches(agents, actions, environment);

        processedActions.addAndGet(agents.length);

        return actions;
    }

    /**
     * Process agents in batches for efficient inference
     *
     * @param agents Array of agents
     * @param actions Array to store resulting actions
     * @param environment Environment state
     */
    private void processAgentsInBatches(MARLAgent[] agents, int[] actions, MARLEnvironment environment) {
        for (int start = 0; start < agents.length; start += batchSize) {
            int end = Math.min(start + batchSize, agents.length);
            int currentBatchSize = end - start;

            // Build batch
            float[][] batchObservations = new float[currentBatchSize][];
            for (int i = 0; i < currentBatchSize; i++) {
                batchObservations[i] = agents[start + i].getPendingObservation();
            }

            // Run batch inference
            int[] batchActions = runBatchInference(batchObservations);

            // Dispatch actions
            for (int i = 0; i < currentBatchSize; i++) {
                actions[start + i] = batchActions[i];
                agents[start + i].clearPendingObservation();
            }
        }
    }

    /**
     * Run batch inference through ONNX model
     * This is the performance-critical path
     *
     * @param batchObservations Array of observations [batch_size, observation_size]
     * @return Array of actions [batch_size]
     */
    private int[] runBatchInference(float[][] batchObservations) {
        long startTime = System.nanoTime();

        try {
            // Flatten batch into single array
            int obsSize = batchObservations[0].length;
            int batchSize = batchObservations.length;
            float[] flattenedBatch = new float[batchSize * obsSize];

            for (int i = 0; i < batchSize; i++) {
                System.arraycopy(batchObservations[i], 0, flattenedBatch, i * obsSize, obsSize);
            }

            // Create direct buffer for zero-copy
            int numBytes = flattenedBatch.length * Float.BYTES;
            ByteBuffer byteBuffer = ByteBuffer.allocateDirect(numBytes).order(ByteOrder.nativeOrder());
            FloatBuffer floatBuffer = byteBuffer.asFloatBuffer();
            floatBuffer.put(flattenedBatch);
            floatBuffer.flip();

            // Create input tensor
            long[] shape = {batchSize, obsSize};
            String inputName = ortSession.getInputNames().iterator().next();
            OnnxTensor inputTensor = OnnxTensor.createTensor(ortEnvironment, floatBuffer, shape);

            // Run inference
            try (OrtSession.Result result = ortSession.run(Map.of(inputName, inputTensor))) {
                // Get output tensor
                OnnxValue outputValue = result.get(0);
                OnnxTensor outputTensor = (OnnxTensor) outputValue;

                // Parse actions (assuming argmax over action logits)
                float[][] actionLogits = (float[][]) outputTensor.getValue();
                int[] actions = new int[batchSize];

                for (int i = 0; i < batchSize; i++) {
                    actions[i] = argmax(actionLogits[i]);
                }

                long duration = System.nanoTime() - startTime;
                lastInferenceTime = duration / 1_000_000; // Convert to ms

                return actions;

            } finally {
                inputTensor.close();
            }

        } catch (OrtException e) {
            System.err.println("[MARL] ONNX inference error: " + e.getMessage());
            throw new RuntimeException("Inference failed", e);
        }
    }

    /**
     * Find argmax of array
     */
    private int argmax(float[] array) {
        int maxIndex = 0;
        float maxValue = array[0];

        for (int i = 1; i < array.length; i++) {
            if (array[i] > maxValue) {
                maxValue = array[i];
                maxIndex = i;
            }
        }

        return maxIndex;
    }

    /**
     * Consumer thread for batch processing
     * Prevents virtual thread pinning during compute-bound inference
     */
    private void inferenceConsumer() {
        while (running) {
            try {
                AgentBatch batch = batchQueue.take(); // Blocking call
                int[] actions = runBatchInference(batch.observations);
                batch.dispatchActions(actions);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } catch (Exception e) {
                System.err.println("[MARL] Inference consumer error: " + e.getMessage());
            }
        }
    }

    /**
     * Get performance statistics
     */
    public String getStatistics() {
        long actionsPerSecond = processedActions.get();
        long inferenceTime = lastInferenceTime;

        return String.format(
            "[MARL] Statistics:\n" +
            "  Active agents: %d\n" +
            "  Total actions processed: %d\n" +
            "  Last inference time: %dms\n" +
            "  Throughput: %d actions/second",
            activeAgents.get(),
            processedActions.get(),
            inferenceTime,
            actionsPerSecond
        );
    }

    /**
     * Reset performance counters
     */
    public void resetStatistics() {
        processedActions.set(0);
        lastInferenceTime = 0;
    }

    // Getters

    public int getActiveAgents() {
        return activeAgents.get();
    }

    public long getLastInferenceTime() {
        return lastInferenceTime;
    }

    public boolean isRunning() {
        return running;
    }

    /**
     * Container for batch of agents
     */
    private static class AgentBatch {
        final float[][] observations;
        final CompletableFuture<int[]> actionFuture;

        AgentBatch(float[][] observations) {
            this.observations = observations;
            this.actionFuture = new CompletableFuture<>();
        }

        void dispatchActions(int[] actions) {
            actionFuture.complete(actions);
        }
    }

    /**
     * Interface for MARL-capable agents
     */
    public interface MARLAgent {
        /**
         * Get current observation as float array
         */
        float[] getObservation(MARLEnvironment environment);

        /**
         * Get pending observation (for batching)
         */
        float[] getPendingObservation();

        /**
         * Set pending observation
         */
        void setPendingObservation(float[] observation);

        /**
         * Clear pending observation
         */
        void clearPendingObservation();

        /**
         * Execute action
         */
        void executeAction(int action, MARLEnvironment environment);
    }

    /**
     * Interface for MARL environment
     */
    public interface MARLEnvironment {
        /**
         * Get environment state for observation building
         */
        float[] getLocalObservation(int agentX, int agentY);

        /**
         * Get mean-field features (for centralized training)
         */
        float[] getMeanFieldFeatures(int agentX, int agentY, int radius);

        /**
         * Execute action and update environment
         */
        void stepAgentAction(int agentId, int action);
    }

    /**
     * Execution mode for ONNX Runtime
     */
    private enum ExecutionMode {
        SEQUENTIAL,
        PARALLEL
    }
}