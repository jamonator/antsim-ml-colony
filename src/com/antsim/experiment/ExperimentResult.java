package com.antsim.experiment;

import com.antsim.model.Configuration;
import java.util.*;

/**
 * Represents the results of a single experiment run.
 * Contains metrics, configuration, and time series data for analysis.
 */
public class ExperimentResult {
    private final String name;
    private final Configuration config;
    private final long durationMs;
    private final Map<String, Object> finalMetrics;
    private final List<Map<String, Object>> metricTimeSeries;

    public ExperimentResult(String name, Configuration config, long durationMs,
                           Map<String, Object> finalMetrics,
                           List<Map<String, Object>> metricTimeSeries) {
        this.name = name;
        this.config = config;
        this.durationMs = durationMs;
        this.finalMetrics = new HashMap<>(finalMetrics);
        this.metricTimeSeries = new ArrayList<>(metricTimeSeries);
    }

    public String getName() {
        return name;
    }

    public Configuration getConfig() {
        return config;
    }

    public long getDurationMs() {
        return durationMs;
    }

    public Map<String, Object> getFinalMetrics() {
        return new HashMap<>(finalMetrics);
    }

    public List<Map<String, Object>> getMetricTimeSeries() {
        return new ArrayList<>(metricTimeSeries);
    }

    /**
     * Get a specific metric value
     */
    public Optional<Object> getMetric(String key) {
        return Optional.ofNullable(finalMetrics.get(key));
    }

    /**
     * Get a metric as a double if possible
     */
    public Optional<Double> getMetricAsDouble(String key) {
        Object value = finalMetrics.get(key);
        if (value instanceof Number) {
            return Optional.of(((Number) value).doubleValue());
        }
        return Optional.empty();
    }

    /**
     * Get a metric as an integer if possible
     */
    public Optional<Integer> getMetricAsInt(String key) {
        Object value = finalMetrics.get(key);
        if (value instanceof Number) {
            return Optional.of(((Number) value).intValue());
        }
        return Optional.empty();
    }

    /**
     * Analyze trends in a metric over time
     */
    public MetricAnalysis analyzeMetric(String metricKey) {
        List<Double> values = new ArrayList<>();

        for (Map<String, Object> snapshot : metricTimeSeries) {
            Object value = snapshot.get(metricKey);
            if (value instanceof Number) {
                values.add(((Number) value).doubleValue());
            }
        }

        if (values.isEmpty()) {
            return new MetricAnalysis(metricKey, 0, 0, 0, 0, 0);
        }

        double min = Collections.min(values);
        double max = Collections.max(values);
        double sum = values.stream().mapToDouble(Double::doubleValue).sum();
        double mean = sum / values.size();

        // Calculate standard deviation
        double variance = values.stream()
            .mapToDouble(v -> Math.pow(v - mean, 2))
            .average()
            .orElse(0.0);
        double stdDev = Math.sqrt(variance);

        return new MetricAnalysis(metricKey, min, max, mean, stdDev, values.size());
    }

    /**
     * Generate a summary report
     */
    public String generateReport() {
        StringBuilder report = new StringBuilder();
        report.append("Experiment: ").append(name).append("\n");
        report.append("Duration: ").append(durationMs).append("ms\n");
        report.append("Configuration: ").append(config).append("\n");
        report.append("\nFinal Metrics:\n");

        for (Map.Entry<String, Object> entry : finalMetrics.entrySet()) {
            report.append(String.format("  %s: %s\n", entry.getKey(), entry.getValue()));
        }

        report.append("\nMetric Analysis:\n");

        // Analyze key metrics
        String[] keyMetrics = {"simulationStep", "agentCount", "agentsCarryingFood",
                              "totalFoodCollected", "WORKERCount", "QUEENCount"};

        for (String metric : keyMetrics) {
            if (finalMetrics.containsKey(metric)) {
                MetricAnalysis analysis = analyzeMetric(metric);
                report.append(String.format("  %s: min=%.2f, max=%.2f, mean=%.2f, std=%.2f\n",
                    metric, analysis.min, analysis.max, analysis.mean, analysis.stdDev));
            }
        }

        return report.toString();
    }

    /**
     * Analysis results for a metric
     */
    public static class MetricAnalysis {
        public final String metricName;
        public final double min;
        public final double max;
        public final double mean;
        public final double stdDev;
        public final int sampleCount;

        public MetricAnalysis(String metricName, double min, double max,
                             double mean, double stdDev, int sampleCount) {
            this.metricName = metricName;
            this.min = min;
            this.max = max;
            this.mean = mean;
            this.stdDev = stdDev;
            this.sampleCount = sampleCount;
        }

        @Override
        public String toString() {
            return String.format("%s[n=%d, min=%.2f, max=%.2f, mean=%.2f, std=%.2f]",
                metricName, sampleCount, min, max, mean, stdDev);
        }
    }
}