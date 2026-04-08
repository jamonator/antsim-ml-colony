import java.util.*;
import java.io.*;

/**
 * AIParameterTuner - AI-driven parameter tuning for Ant Colony Optimization
 *
 * Implements advanced parameter optimization techniques:
 * - Bayesian Optimization for global parameter search
 * - Self-adaptive parameter control during simulation
 * - Multi-objective optimization for competing goals
 * - Automated hyperparameter tuning
 *
 * Based on research: "AI-driven techniques such as Bayesian Optimization
 * and self-adaptive methods are automating the complex process of parameter tuning"
 */
public class AIParameterTuner {

    /**
     * Simulation parameters that can be tuned
     */
    public static class SimulationParameters {
        // ACO parameters
        public double alpha;           // Pheromone influence (0-5)
        public double beta;            // Heuristic information influence (0-5)
        public double rho;             // Evaporation rate (0-1)
        public double q0;              // Exploration vs exploitation (0-1)

        // Colony parameters
        public int antCount;           // Number of ants (1-500)
        public double pheromoneDecay;  // Pheromone decay rate (0-1)
        public double explorationRate; // Random exploration rate (0-1)

        // Environment parameters
        public int foodCount;          // Number of food sources (1-50)
        public double foodQuality;     // Food quality multiplier (0.5-2.0)

        public SimulationParameters() {
            // Default values based on research
            this.alpha = 1.0;
            this.beta = 2.0;
            this.rho = 0.1;
            this.q0 = 0.9;
            this.antCount = 50;
            this.pheromoneDecay = 0.3;
            this.explorationRate = 0.1;
            this.foodCount = 5;
            this.foodQuality = 1.0;
        }

        public SimulationParameters(double alpha, double beta, double rho, double q0,
                                   int antCount, double pheromoneDecay, double explorationRate) {
            this.alpha = alpha;
            this.beta = beta;
            this.rho = rho;
            this.q0 = q0;
            this.antCount = antCount;
            this.pheromoneDecay = pheromoneDecay;
            this.explorationRate = explorationRate;
            this.foodCount = 5;
            this.foodQuality = 1.0;
        }

        /**
         * Create a copy of these parameters
         */
        public SimulationParameters copy() {
            SimulationParameters copy = new SimulationParameters();
            copy.alpha = this.alpha;
            copy.beta = this.beta;
            copy.rho = this.rho;
            copy.q0 = this.q0;
            copy.antCount = this.antCount;
            copy.pheromoneDecay = this.pheromoneDecay;
            copy.explorationRate = this.explorationRate;
            copy.foodCount = this.foodCount;
            copy.foodQuality = this.foodQuality;
            return copy;
        }

        /**
         * Convert to array for optimization algorithms
         */
        public double[] toArray() {
            return new double[]{
                alpha, beta, rho, q0,
                antCount / 500.0, // Normalize to 0-1
                pheromoneDecay, explorationRate,
                foodCount / 50.0, foodQuality / 2.0
            };
        }

        /**
         * Create from array
         */
        public static SimulationParameters fromArray(double[] array) {
            SimulationParameters params = new SimulationParameters();
            params.alpha = array[0];
            params.beta = array[1];
            params.rho = array[2];
            params.q0 = array[3];
            params.antCount = (int) (array[4] * 500);
            params.pheromoneDecay = array[5];
            params.explorationRate = array[6];
            params.foodCount = (int) (array[7] * 50);
            params.foodQuality = array[8] * 2.0;
            return params;
        }

        @Override
        public String toString() {
            return String.format(
                "α=%.2f, β=%.2f, ρ=%.2f, q₀=%.2f, ants=%d, decay=%.2f, exploration=%.2f",
                alpha, beta, rho, q0, antCount, pheromoneDecay, explorationRate);
        }
    }

    /**
     * Performance metrics for evaluating parameter configurations
     */
    public static class PerformanceMetrics {
        public double foodCollectionRate;    // Food per time unit
        public double averagePathLength;     // Efficiency of paths
        public double convergenceTime;       // Time to find optimal paths
        public double energyEfficiency;      // Energy used per food collected
        public double trailQuality;          // Pheromone trail organization
        public double overallScore;          // Combined performance score

        public PerformanceMetrics() {
            this.foodCollectionRate = 0.0;
            this.averagePathLength = Double.MAX_VALUE;
            this.convergenceTime = Double.MAX_VALUE;
            this.energyEfficiency = 0.0;
            this.trailQuality = 0.0;
            this.overallScore = 0.0;
        }

        /**
         * Calculate overall score from individual metrics
         */
        public void calculateOverallScore() {
            // Weighted combination of metrics (adjust weights as needed)
            overallScore =
                0.3 * normalizeScore(foodCollectionRate, 0, 10) +
                0.2 * normalizeScore(1.0 / averagePathLength, 0, 1) +
                0.2 * normalizeScore(1.0 / convergenceTime, 0, 0.01) +
                0.15 * normalizeScore(energyEfficiency, 0, 1) +
                0.15 * normalizeScore(trailQuality, 0, 1);
        }

        private double normalizeScore(double value, double min, double max) {
            return Math.max(0, Math.min(1, (value - min) / (max - min)));
        }
    }

    // Bayesian Optimization components
    private List<SimulationParameters> evaluatedParameters;
    private List<Double> evaluatedScores;
    private SimulationParameters bestParameters;
    private double bestScore = Double.NEGATIVE_INFINITY;

    // Self-adaptive parameters
    private SimulationParameters currentParameters;
    private double adaptationRate = 0.1;
    private int evaluationCount = 0;

    // Optimization settings
    private boolean isOptimizing = false;
    private int maxEvaluations = 100;
    private Random random = new Random();

    public AIParameterTuner() {
        this.evaluatedParameters = new ArrayList<>();
        this.evaluatedScores = new ArrayList<>();
        this.currentParameters = new SimulationParameters();
        this.bestParameters = currentParameters.copy();
    }

    /**
     * Bayesian Optimization - Main optimization loop
     */
    public SimulationParameters optimizeBayesian(
            ParameterEvaluator evaluator, int maxIterations) {

        System.out.println("[AI Tuner] Starting Bayesian Optimization...");
        System.out.println("[AI Tuner] Initial parameters: " + currentParameters);

        isOptimizing = true;
        maxEvaluations = maxIterations;

        // Phase 1: Initial random exploration
        int initialSamples = 10;
        System.out.println("[AI Tuner] Phase 1: Random exploration (" + initialSamples + " samples)");

        for (int i = 0; i < initialSamples; i++) {
            SimulationParameters params = generateRandomParameters();
            double score = evaluateParameters(params, evaluator);
            recordEvaluation(params, score);
        }

        // Phase 2: Bayesian optimization iterations
        System.out.println("[AI Tuner] Phase 2: Bayesian optimization iterations");

        for (int iter = 0; iter < maxIterations - initialSamples; iter++) {
            // Generate next parameters using acquisition function
            SimulationParameters nextParams = generateNextParameters();
            double score = evaluateParameters(nextParams, evaluator);
            recordEvaluation(nextParams, score);

            System.out.printf("[AI Tuner] Iteration %d: Score = %.4f, Params = %s\n",
                           iter + 1, score, nextParams);

            // Adapt adaptation rate based on progress
            if (iter > 10 && iter % 10 == 0) {
                double recentProgress = calculateRecentProgress(10);
                if (recentProgress < 0.01) {
                    adaptationRate = Math.min(1.0, adaptationRate * 1.5);
                    System.out.println("[AI Tuner] Low progress, increasing adaptation rate to " +
                                     adaptationRate);
                }
            }
        }

        isOptimizing = false;
        System.out.println("[AI Tuner] Optimization complete!");
        System.out.println("[AI Tuner] Best score: " + bestScore);
        System.out.println("[AI Tuner] Best parameters: " + bestParameters);

        return bestParameters;
    }

    /**
     * Self-adaptive parameter control
     */
    public void adaptParametersOnline(PerformanceMetrics currentPerformance) {
        if (!isOptimizing) return;

        evaluationCount++;
        currentPerformance.calculateOverallScore();

        // Calculate gradient for parameter adjustment
        double scoreGradient = currentPerformance.overallScore - bestScore;

        if (scoreGradient > 0) {
            // Performance improving - continue in this direction
            bestScore = currentPerformance.overallScore;
            bestParameters = currentParameters.copy();
        }

        // Adapt parameters based on performance gradient
        adaptParameter("alpha", scoreGradient);
        adaptParameter("beta", scoreGradient);
        adaptParameter("rho", -scoreGradient); // Evaporation often inverse
        adaptParameter("q0", scoreGradient * 0.5);

        // Every 100 evaluations, report progress
        if (evaluationCount % 100 == 0) {
            System.out.printf("[AI Tuner] Online adaptation: Eval #%d, Score: %.4f, Params: %s\n",
                           evaluationCount, currentPerformance.overallScore, currentParameters);
        }
    }

    /**
     * Adapt individual parameter based on performance feedback
     */
    private void adaptParameter(String paramName, double gradient) {
        double change = gradient * adaptationRate * 0.1;

        switch (paramName) {
            case "alpha":
                currentParameters.alpha = clamp(currentParameters.alpha + change, 0.1, 5.0);
                break;
            case "beta":
                currentParameters.beta = clamp(currentParameters.beta + change, 0.1, 5.0);
                break;
            case "rho":
                currentParameters.rho = clamp(currentParameters.rho + change, 0.01, 0.99);
                break;
            case "q0":
                currentParameters.q0 = clamp(currentParameters.q0 + change, 0.0, 1.0);
                break;
        }
    }

    /**
     * Generate random parameters within valid ranges
     */
    private SimulationParameters generateRandomParameters() {
        SimulationParameters params = new SimulationParameters();
        params.alpha = 0.1 + random.nextDouble() * 4.9;
        params.beta = 0.1 + random.nextDouble() * 4.9;
        params.rho = 0.01 + random.nextDouble() * 0.98;
        params.q0 = random.nextDouble();
        params.antCount = 10 + random.nextInt(490);
        params.pheromoneDecay = 0.01 + random.nextDouble() * 0.99;
        params.explorationRate = random.nextDouble() * 0.5;
        return params;
    }

    /**
     * Generate next parameters using acquisition function (simplified)
     */
    private SimulationParameters generateNextParameters() {
        if (evaluatedParameters.isEmpty()) {
            return generateRandomParameters();
        }

        // Simple acquisition: explore around best parameters
        SimulationParameters params = bestParameters.copy();

        // Add noise proportional to adaptation rate
        params.alpha += (random.nextDouble() - 0.5) * adaptationRate;
        params.beta += (random.nextDouble() - 0.5) * adaptationRate;
        params.rho += (random.nextDouble() - 0.5) * adaptationRate * 0.5;
        params.q0 += (random.nextDouble() - 0.5) * adaptationRate * 0.3;

        // Ensure valid ranges
        params.alpha = clamp(params.alpha, 0.1, 5.0);
        params.beta = clamp(params.beta, 0.1, 5.0);
        params.rho = clamp(params.rho, 0.01, 0.99);
        params.q0 = clamp(params.q0, 0.0, 1.0);

        return params;
    }

    /**
     * Evaluate parameters using the provided evaluator
     */
    private double evaluateParameters(SimulationParameters params, ParameterEvaluator evaluator) {
        try {
            PerformanceMetrics metrics = evaluator.evaluate(params);
            metrics.calculateOverallScore();
            return metrics.overallScore;
        } catch (Exception e) {
            System.err.println("[AI Tuner] Error evaluating parameters: " + e.getMessage());
            return Double.NEGATIVE_INFINITY;
        }
    }

    /**
     * Record evaluation results
     */
    private void recordEvaluation(SimulationParameters params, double score) {
        evaluatedParameters.add(params.copy());
        evaluatedScores.add(score);

        if (score > bestScore) {
            bestScore = score;
            bestParameters = params.copy();
        }
    }

    /**
     * Calculate recent progress in optimization
     */
    private double calculateRecentProgress(int windowSize) {
        int start = Math.max(0, evaluatedScores.size() - windowSize);
        double recentSum = 0.0;

        for (int i = start; i < evaluatedScores.size(); i++) {
            recentSum += evaluatedScores.get(i);
        }

        double recentAvg = recentSum / (evaluatedScores.size() - start);
        return Math.max(0, recentAvg - bestScore);
    }

    /**
     * Get current optimized parameters
     */
    public SimulationParameters getCurrentParameters() {
        return currentParameters.copy();
    }

    /**
     * Set parameters for simulation
     */
    public void setParameters(SimulationParameters params) {
        this.currentParameters = params.copy();
    }

    /**
     * Get best parameters found so far
     */
    public SimulationParameters getBestParameters() {
        return bestParameters.copy();
    }

    /**
     * Save optimization results to file
     */
    public void saveResults(String filename) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("AI Parameter Tuning Results");
            writer.println("==========================");
            writer.println("Total evaluations: " + evaluatedParameters.size());
            writer.println("Best score: " + bestScore);
            writer.println("Best parameters: " + bestParameters);
            writer.println();

            writer.println("Evaluation history:");
            for (int i = 0; i < evaluatedParameters.size(); i++) {
                writer.printf("%d: Score=%.4f, Params=%s\n",
                            i, evaluatedScores.get(i), evaluatedParameters.get(i));
            }

            System.out.println("[AI Tuner] Results saved to " + filename);
        } catch (IOException e) {
            System.err.println("[AI Tuner] Error saving results: " + e.getMessage());
        }
    }

    /**
     * Generate optimization report
     */
    public String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("=== AI Parameter Tuning Report ===\n");
        report.append(String.format("Evaluations: %d\n", evaluatedParameters.size()));
        report.append(String.format("Best score: %.4f\n", bestScore));
        report.append(String.format("Best parameters: %s\n", bestParameters));
        report.append(String.format("Current parameters: %s\n", currentParameters));

        if (evaluatedScores.size() > 1) {
            double avgScore = evaluatedScores.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0.0);
            report.append(String.format("Average score: %.4f\n", avgScore));

            // Find worst
            double worstScore = evaluatedScores.stream()
                .mapToDouble(Double::doubleValue)
                .min()
                .orElse(0.0);
            report.append(String.format("Worst score: %.4f\n", worstScore));
        }

        return report.toString();
    }

    // Utility method to clamp values
    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * Interface for parameter evaluation
     */
    public interface ParameterEvaluator {
        PerformanceMetrics evaluate(SimulationParameters parameters);
    }

    /**
     * Start online adaptation mode
     */
    public void startOnlineAdaptation() {
        isOptimizing = true;
        evaluationCount = 0;
        System.out.println("[AI Tuner] Started online parameter adaptation");
    }

    /**
     * Stop optimization
     */
    public void stopOptimization() {
        isOptimizing = false;
        System.out.println("[AI Tuner] Stopped optimization");
    }

    /**
     * Reset tuner state
     */
    public void reset() {
        evaluatedParameters.clear();
        evaluatedScores.clear();
        bestScore = Double.NEGATIVE_INFINITY;
        bestParameters = new SimulationParameters();
        currentParameters = new SimulationParameters();
        evaluationCount = 0;
        adaptationRate = 0.1;
        System.out.println("[AI Tuner] Reset complete");
    }
}