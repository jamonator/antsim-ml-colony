import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.util.ArrayList;

/**
 * AIParameterTunerDemo - Demonstration of AI-driven parameter tuning
 *
 * Shows how to use the AI parameter tuner to optimize simulation parameters:
 * - Bayesian optimization for finding best parameters
 * - Self-adaptive parameter control during simulation
 * - Performance monitoring and comparison
 * - Automated parameter search
 */
public class AIParameterTunerDemo extends JFrame {

    private AIParameterTuner tuner;
    private JTextArea outputArea;
    private JButton startOptimizationButton;
    private JButton stopOptimizationButton;
    private JButton useBestParametersButton;
    private JButton saveResultsButton;
    private JProgressBar optimizationProgress;
    private JLabel bestScoreLabel;
    private JLabel currentParamsLabel;

    // Demo settings
    private int maxIterations = 50;

    public AIParameterTunerDemo() {
        tuner = new AIParameterTuner();
        initializeUI();
    }

    /**
     * Initialize the user interface
     */
    private void initializeUI() {
        setTitle("AI Parameter Tuner Demo");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 700);

        setLayout(new BorderLayout());

        // Control panel
        JPanel controlPanel = createControlPanel();
        add(controlPanel, BorderLayout.NORTH);

        // Output area
        outputArea = new JTextArea();
        outputArea.setEditable(false);
        outputArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(outputArea);
        add(scrollPane, BorderLayout.CENTER);

        // Status panel
        JPanel statusPanel = createStatusPanel();
        add(statusPanel, BorderLayout.SOUTH);
    }

    /**
     * Create control panel with buttons
     */
    private JPanel createControlPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new FlowLayout());

        startOptimizationButton = new JButton("Start Optimization");
        startOptimizationButton.addActionListener(e -> startOptimization());
        panel.add(startOptimizationButton);

        stopOptimizationButton = new JButton("Stop Optimization");
        stopOptimizationButton.setEnabled(false);
        stopOptimizationButton.addActionListener(e -> stopOptimization());
        panel.add(stopOptimizationButton);

        useBestParametersButton = new JButton("Use Best Parameters");
        useBestParametersButton.setEnabled(false);
        useBestParametersButton.addActionListener(e -> useBestParameters());
        panel.add(useBestParametersButton);

        saveResultsButton = new JButton("Save Results");
        saveResultsButton.setEnabled(false);
        saveResultsButton.addActionListener(e -> saveResults());
        panel.add(saveResultsButton);

        return panel;
    }

    /**
     * Create status panel
     */
    private JPanel createStatusPanel() {
        JPanel panel = new JPanel(new GridLayout(2, 1));

        // Progress bar
        optimizationProgress = new JProgressBar(0, 100);
        optimizationProgress.setStringPainted(true);
        panel.add(optimizationProgress);

        // Labels
        JPanel labelPanel = new JPanel(new GridLayout(1, 2));
        bestScoreLabel = new JLabel("Best Score: N/A");
        currentParamsLabel = new JLabel("Current Parameters: Default");
        labelPanel.add(bestScoreLabel);
        labelPanel.add(currentParamsLabel);
        panel.add(labelPanel);

        return panel;
    }

    /**
     * Start the optimization process
     */
    private void startOptimization() {
        startOptimizationButton.setEnabled(false);
        stopOptimizationButton.setEnabled(true);
        useBestParametersButton.setEnabled(false);
        saveResultsButton.setEnabled(false);

        appendOutput("=== Starting AI Parameter Optimization ===");
        appendOutput("This will run " + maxIterations + " optimization iterations...");
        appendOutput("Each iteration tests different parameter combinations.\n");

        // Run optimization in background thread
        new Thread(() -> {
            try {
                runOptimization();
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    appendOutput("Error during optimization: " + e.getMessage());
                    e.printStackTrace();
                    optimizationControlsFinished(false);
                });
            }
        }).start();
    }

    /**
     * Run the optimization process
     */
    private void runOptimization() {
        // Create a simple parameter evaluator for demonstration
        AIParameterTuner.ParameterEvaluator evaluator = new AIParameterTuner.ParameterEvaluator() {
            @Override
            public AIParameterTuner.PerformanceMetrics evaluate(
                    AIParameterTuner.SimulationParameters params) {

                // Simulate evaluation (in real use, this would run actual simulation)
                AIParameterTuner.PerformanceMetrics metrics =
                    new AIParameterTuner.PerformanceMetrics();

                // Simulate performance based on parameter quality
                // This is a simplified fitness function for demonstration
                double qualityScore = calculateParameterQuality(params);

                metrics.foodCollectionRate = qualityScore * 5.0;
                metrics.averagePathLength = 100.0 / qualityScore;
                metrics.convergenceTime = 1000.0 / qualityScore;
                metrics.energyEfficiency = qualityScore * 0.8;
                metrics.trailQuality = qualityScore * 0.7;

                metrics.calculateOverallScore();

                return metrics;
            }

            /**
             * Calculate parameter quality (simulated fitness function)
             * In real use, this would come from actual simulation results
             */
            private double calculateParameterQuality(AIParameterTuner.SimulationParameters params) {
                // This is a simplified fitness function for demonstration
                // In real use, this would be based on actual simulation performance

                double score = 0.0;

                // Good balance of alpha and beta
                double alphaBetaBalance = 1.0 - Math.abs(params.alpha - params.beta) / 5.0;
                score += alphaBetaBalance * 0.3;

                // Moderate evaporation rate is usually better
                double optimalRho = 1.0 - Math.abs(params.rho - 0.1) / 0.5;
                score += optimalRho * 0.2;

                // Moderate exploration rate
                double explorationScore = 1.0 - Math.abs(params.explorationRate - 0.1) / 0.5;
                score += explorationScore * 0.2;

                // More ants (up to a point)
                double antScore = Math.min(1.0, params.antCount / 200.0);
                score += antScore * 0.15;

                // High exploitation (q0)
                score += params.q0 * 0.15;

                return score;
            }
        };

        // Run optimization
        final int[] iteration = {0};
        AIParameterTuner.ParameterEvaluator wrappedEvaluator =
            new AIParameterTuner.ParameterEvaluator() {
                @Override
                public AIParameterTuner.PerformanceMetrics evaluate(
                        AIParameterTuner.SimulationParameters params) {

                    // Update UI
                    SwingUtilities.invokeLater(() -> {
                        iteration[0]++;
                        double progress = (iteration[0] * 100.0) / maxIterations;
                        optimizationProgress.setValue((int) progress);
                        currentParamsLabel.setText("Testing: " + params);
                    });

                    // Run actual evaluation
                    AIParameterTuner.PerformanceMetrics result = evaluator.evaluate(params);

                    // Update output
                    SwingUtilities.invokeLater(() -> {
                        appendOutput(String.format("Iteration %d: Score=%.4f, Params=%s",
                            iteration[0], result.overallScore, params));

                        if (result.overallScore > tuner.getBestParameters().hashCode()) {
                            bestScoreLabel.setText(String.format("Best Score: %.4f", result.overallScore));
                        }
                    });

                    return result;
                }
            };

        AIParameterTuner.SimulationParameters bestParams = tuner.optimizeBayesian(wrappedEvaluator, maxIterations);

        // Update UI when done
        SwingUtilities.invokeLater(() -> {
            appendOutput("\n=== Optimization Complete ===");
            appendOutput(tuner.generateReport());
            optimizationControlsFinished(true);
        });
    }

    /**
     * Stop the optimization process
     */
    private void stopOptimization() {
        tuner.stopOptimization();
        appendOutput("\nOptimization stopped by user.");
        optimizationControlsFinished(true);
    }

    /**
     * Use the best parameters found
     */
    private void useBestParameters() {
        AIParameterTuner.SimulationParameters bestParams = tuner.getBestParameters();
        appendOutput("\n=== Using Best Parameters ===");
        appendOutput("Best parameters: " + bestParams);
        appendOutput("Best score: " + tuner.getBestParameters());

        // Here you would apply these parameters to your simulation
        appendOutput("\nTo apply these parameters to your simulation:");
        appendOutput("1. Create a SimulationParameters object with these values");
        appendOutput("2. Use setParameters() in your simulation class");
        appendOutput("3. Restart simulation with new parameters");
    }

    /**
     * Save optimization results
     */
    private void saveResults() {
        String filename = "parameter_tuning_results_" + System.currentTimeMillis() + ".txt";
        tuner.saveResults(filename);
        appendOutput("\nResults saved to: " + filename);
    }

    /**
     * Update UI state when optimization finishes
     */
    private void optimizationControlsFinished(boolean completedSuccessfully) {
        startOptimizationButton.setEnabled(true);
        stopOptimizationButton.setEnabled(false);
        useBestParametersButton.setEnabled(completedSuccessfully);
        saveResultsButton.setEnabled(completedSuccessfully);
        optimizationProgress.setValue(100);
    }

    /**
     * Append text to output area
     */
    private void appendOutput(String text) {
        outputArea.append(text + "\n");
        outputArea.setCaretPosition(outputArea.getDocument().getLength());
    }

    /**
     * Main method to run the demo
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            AIParameterTunerDemo demo = new AIParameterTunerDemo();
            demo.setVisible(true);

            System.out.println("=== AI Parameter Tuner Demo Started ===");
            System.out.println("This demo shows AI-driven parameter optimization for ant simulations.");
            System.out.println("");
            System.out.println("Key Features:");
            System.out.println("1. Bayesian Optimization for global parameter search");
            System.out.println("2. Automated parameter testing and evaluation");
            System.out.println("3. Performance-based parameter ranking");
            System.out.println("4. Easy integration with existing simulations");
        });
    }
}