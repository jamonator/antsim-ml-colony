package com.antsim.ml.data;

import java.util.*;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.nio.file.*;

/**
 * Comprehensive ML Data Logger - Intense logging for ML implementation analysis
 * Tracks all data points, model performance, and potential issues
 */
public class MLDataLogger {

    private static MLDataLogger instance;
    private final String logDirectory = "logs/ml_analysis/";
    private final String dataDirectory = "ml_data_analysis/";
    private final DateTimeFormatter timestampFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    // Logging categories
    public enum LogLevel { DEBUG, INFO, WARN, ERROR, CRITICAL }
    public enum LogCategory { MODEL, DATA, PERFORMANCE, VALIDATION, INTEGRATION, SYSTEM }

    // Performance tracking
    private long totalClassifications = 0;
    private long totalInferenceTime = 0;
    private long maxInferenceTime = 0;
    private long minInferenceTime = Long.MAX_VALUE;
    private final Map<String, Integer> behaviorCounts = new HashMap<>();
    private final Map<String, List<Double>> confidenceScores = new HashMap<>();

    // Data quality tracking
    private final List<DataQualityReport> qualityReports = new ArrayList<>();
    private int totalDataPoints = 0;
    private int invalidDataPoints = 0;
    private int missingFeatures = 0;

    // Error tracking
    private final List<ErrorReport> errorReports = new ArrayList<>();
    private final Map<String, Integer> errorCounts = new HashMap<>();

    // System monitoring
    private Runtime runtime = Runtime.getRuntime();
    private long startMemory = 0;
    private long peakMemory = 0;

    private MLDataLogger() {
        initializeLogger();
    }

    public static synchronized MLDataLogger getInstance() {
        if (instance == null) {
            instance = new MLDataLogger();
        }
        return instance;
    }

    private void initializeLogger() {
        try {
            // Create directories
            Files.createDirectories(Paths.get(logDirectory));
            Files.createDirectories(Paths.get(dataDirectory));

            // Initialize behavior tracking
            String[] behaviors = {"FORAGING", "RETURNING_WITH_FOOD", "EXPLORING",
                "TRAIL_FOLLOWING", "NEST_BOUND", "FOOD_BOUND", "DIGGING", "IDLE"};
            for (String behavior : behaviors) {
                behaviorCounts.put(behavior, 0);
                confidenceScores.put(behavior, new ArrayList<>());
            }

            // Record initial memory
            startMemory = runtime.totalMemory() - runtime.freeMemory();

            log(LogLevel.INFO, LogCategory.SYSTEM, "ML Data Logger initialized",
                "Log directory: " + logDirectory + ", Data directory: " + dataDirectory);

        } catch (Exception e) {
            System.err.println("[CRITICAL] Failed to initialize ML Data Logger: " + e.getMessage());
        }
    }

    // ==================== CORE LOGGING METHODS ====================

    public void log(LogLevel level, LogCategory category, String event, String details) {
        String timestamp = LocalDateTime.now().format(timestampFormat);
        String logMessage = String.format("[%s] [%s] [%s] %s: %s",
            timestamp, level, category, event, details);

        // Console output with color coding
        String consoleMessage = logMessage;
        switch (level) {
            case ERROR: consoleMessage = "❌ " + logMessage; break;
            case WARN: consoleMessage = "⚠️  " + logMessage; break;
            case CRITICAL: consoleMessage = "🚨 " + logMessage; break;
            case INFO: consoleMessage = "ℹ️  " + logMessage; break;
            case DEBUG: consoleMessage = "🔍 " + logMessage; break;
        }
        System.out.println(consoleMessage);

        // File logging
        try {
            String filename = logDirectory + "ml_analysis_" +
                LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE) + ".log";
            Files.write(Paths.get(filename),
                (logMessage + System.lineSeparator()).getBytes(),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            System.err.println("[ERROR] Failed to write log: " + e.getMessage());
        }
    }

    // ==================== ML-SPECIFIC LOGGING ====================

    public void logModelLoad(String modelPath, boolean success, String details) {
        if (success) {
            log(LogLevel.INFO, LogCategory.MODEL, "MODEL_LOAD_SUCCESS",
                "Model loaded from: " + modelPath + ", Details: " + details);
        } else {
            log(LogLevel.ERROR, LogCategory.MODEL, "MODEL_LOAD_FAILURE",
                "Failed to load model from: " + modelPath + ", Details: " + details);
            trackError("MODEL_LOAD_FAILURE", details);
        }
    }

    public void logInference(String antId, String behavior, double confidence,
                            long inferenceTime, double[] features) {
        totalClassifications++;
        totalInferenceTime += inferenceTime;

        if (inferenceTime > maxInferenceTime) maxInferenceTime = inferenceTime;
        if (inferenceTime < minInferenceTime) minInferenceTime = inferenceTime;

        behaviorCounts.put(behavior, behaviorCounts.getOrDefault(behavior, 0) + 1);
        confidenceScores.get(behavior).add(confidence);

        // Detailed logging
        String featureStr = Arrays.toString(Arrays.copyOfRange(features, 0, Math.min(8, features.length)));
        log(LogLevel.DEBUG, LogCategory.PERFORMANCE, "INFERENCE",
            String.format("Ant: %s, Behavior: %s, Confidence: %.2f%%, Time: %dms, Features: %s",
                antId, behavior, confidence * 100, inferenceTime, featureStr));

        // Performance warnings
        if (inferenceTime > 10) {
            log(LogLevel.WARN, LogCategory.PERFORMANCE, "SLOW_INFERENCE",
                "Ant: " + antId + " took " + inferenceTime + "ms for classification");
            trackError("SLOW_INFERENCE", "Ant: " + antId + ", Time: " + inferenceTime + "ms");
        }

        // Low confidence warnings
        if (confidence < 0.3) {
            log(LogLevel.WARN, LogCategory.MODEL, "LOW_CONFIDENCE",
                "Ant: " + antId + " behavior: " + behavior + " confidence: " +
                String.format("%.2f%%", confidence * 100));
            trackError("LOW_CONFIDENCE", "Ant: " + antId + ", Behavior: " + behavior +
                ", Confidence: " + String.format("%.2f%%", confidence * 100));
        }

        // Memory monitoring
        monitorMemory();
    }

    public void logDataPoint(String dataSource, Map<String, Object> dataPoint) {
        totalDataPoints++;

        // Validate data point
        DataQualityReport quality = validateDataPoint(dataPoint);
        qualityReports.add(quality);

        if (!quality.isValid()) {
            invalidDataPoints++;
            log(LogLevel.WARN, LogCategory.DATA, "INVALID_DATA_POINT",
                "Source: " + dataSource + ", Issues: " + quality.getIssuesString());

            if (quality.hasMissingFeatures()) {
                missingFeatures++;
            }
        }

        // Log data point details
        log(LogLevel.DEBUG, LogCategory.DATA, "DATA_POINT",
            "Source: " + dataSource + ", Valid: " + quality.isValid() +
            ", Features: " + dataPoint.size());
    }

    // ==================== DATA VALIDATION ====================

    private DataQualityReport validateDataPoint(Map<String, Object> dataPoint) {
        DataQualityReport report = new DataQualityReport();
        List<String> issues = new ArrayList<>();

        // Check for required features
        String[] requiredFeatures = {"velocity", "distanceToFood", "distanceToNest",
            "pheromoneStrength", "energy", "hasPath", "nearTrail", "carryingFood"};

        for (String feature : requiredFeatures) {
            if (!dataPoint.containsKey(feature)) {
                issues.add("Missing feature: " + feature);
                report.setHasMissingFeatures(true);
            } else if (dataPoint.get(feature) == null) {
                issues.add("Null feature: " + feature);
            }
        }

        // Check for valid ranges
        try {
            double velocity = ((Number) dataPoint.getOrDefault("velocity", 0)).doubleValue();
            if (velocity < 0 || velocity > 10) {
                issues.add("Invalid velocity: " + velocity);
            }

            double energy = ((Number) dataPoint.getOrDefault("energy", 0)).doubleValue();
            if (energy < 0 || energy > 1) {
                issues.add("Invalid energy: " + energy);
            }

            double pheromoneStrength = ((Number) dataPoint.getOrDefault("pheromoneStrength", 0)).doubleValue();
            if (pheromoneStrength < 0 || pheromoneStrength > 1000) {
                issues.add("Invalid pheromoneStrength: " + pheromoneStrength);
            }

        } catch (ClassCastException e) {
            issues.add("Type conversion error: " + e.getMessage());
        }

        report.setIssues(issues);
        report.setValid(issues.isEmpty());

        return report;
    }

    // ==================== ERROR TRACKING ====================

    public void trackError(String errorType, String details) {
        errorCounts.put(errorType, errorCounts.getOrDefault(errorType, 0) + 1);

        ErrorReport report = new ErrorReport();
        report.setTimestamp(LocalDateTime.now());
        report.setErrorType(errorType);
        report.setDetails(details);

        errorReports.add(report);

        log(LogLevel.ERROR, LogCategory.SYSTEM, "ERROR_TRACKED",
            "Type: " + errorType + ", Count: " + errorCounts.get(errorType) +
            ", Details: " + details);
    }

    // ==================== MEMORY MONITORING ====================

    private void monitorMemory() {
        long currentMemory = runtime.totalMemory() - runtime.freeMemory();
        if (currentMemory > peakMemory) {
            peakMemory = currentMemory;
        }

        // Memory warning threshold (100MB)
        if (currentMemory > 100 * 1024 * 1024) {
            log(LogLevel.WARN, LogCategory.SYSTEM, "HIGH_MEMORY_USAGE",
                String.format("Current: %.2fMB, Peak: %.2fMB",
                    currentMemory / (1024.0 * 1024.0),
                    peakMemory / (1024.0 * 1024.0)));
        }
    }

    // ==================== REPORTING ====================

    public void generateComprehensiveReport() {
        String filename = dataDirectory + "comprehensive_report_" +
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";

        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("=".repeat(80));
            writer.println("COMPREHENSIVE ML IMPLEMENTATION ANALYSIS REPORT");
            writer.println("=".repeat(80));
            writer.println("Generated: " + LocalDateTime.now().format(timestampFormat));
            writer.println();

            // SYSTEM STATUS
            writer.println("🖥️  SYSTEM STATUS");
            writer.println("-".repeat(40));
            writer.println("Logger Status: " + (instance != null ? "ACTIVE" : "INACTIVE"));
            writer.println("Log Directory: " + logDirectory);
            writer.println("Data Directory: " + dataDirectory);
            writer.println("Current Memory: " +
                String.format("%.2fMB", (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)));
            writer.println("Peak Memory: " +
                String.format("%.2fMB", peakMemory / (1024.0 * 1024.0)));
            writer.println("Available Processors: " + runtime.availableProcessors());
            writer.println();

            // MODEL PERFORMANCE
            writer.println("🧠 MODEL PERFORMANCE");
            writer.println("-".repeat(40));
            writer.println("Total Classifications: " + totalClassifications);
            if (totalClassifications > 0) {
                writer.println("Average Inference Time: " +
                    String.format("%.2fms", (double) totalInferenceTime / totalClassifications));
                writer.println("Min Inference Time: " + minInferenceTime + "ms");
                writer.println("Max Inference Time: " + maxInferenceTime + "ms");
                writer.println("Throughput: " +
                    String.format("%.0f classifications/second",
                        totalClassifications * 1000.0 / totalInferenceTime));
            }
            writer.println();

            // BEHAVIOR DISTRIBUTION
            writer.println("🐜 BEHAVIOR DISTRIBUTION");
            writer.println("-".repeat(40));
            for (Map.Entry<String, Integer> entry : behaviorCounts.entrySet()) {
                if (entry.getValue() > 0) {
                    double percentage = (entry.getValue() * 100.0) / totalClassifications;
                    double avgConfidence = confidenceScores.get(entry.getKey()).stream()
                        .mapToDouble(d -> d).average().orElse(0);
                    writer.printf("  %-20s: %6d (%5.1f%%) Avg Confidence: %.2f%%%n",
                        entry.getKey(), entry.getValue(), percentage, avgConfidence * 100);
                }
            }
            writer.println();

            // DATA QUALITY
            writer.println("📊 DATA QUALITY ANALYSIS");
            writer.println("-".repeat(40));
            writer.println("Total Data Points: " + totalDataPoints);
            writer.println("Invalid Data Points: " + invalidDataPoints);
            writer.println("Missing Features Count: " + missingFeatures);
            if (totalDataPoints > 0) {
                writer.printf("Data Quality Rate: %.2f%%%n",
                    ((totalDataPoints - invalidDataPoints) * 100.0 / totalDataPoints));
            }
            writer.println();

            // ERROR ANALYSIS
            writer.println("⚠️  ERROR ANALYSIS");
            writer.println("-".repeat(40));
            if (errorCounts.isEmpty()) {
                writer.println("No errors recorded!");
            } else {
                for (Map.Entry<String, Integer> entry : errorCounts.entrySet()) {
                    writer.printf("  %-30s: %6d occurrences%n", entry.getKey(), entry.getValue());
                }
            }
            writer.println();

            // RECENT ERRORS
            if (!errorReports.isEmpty()) {
                writer.println("📋 RECENT ERROR DETAILS");
                writer.println("-".repeat(40));
                int recentErrors = Math.min(10, errorReports.size());
                for (int i = errorReports.size() - recentErrors; i < errorReports.size(); i++) {
                    ErrorReport error = errorReports.get(i);
                    writer.printf("  [%s] %s: %s%n",
                        error.getTimestamp().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                        error.getErrorType(), error.getDetails());
                }
            }
            writer.println();

            // RECOMMENDATIONS
            writer.println("💡 RECOMMENDATIONS");
            writer.println("-".repeat(40));
            generateRecommendations(writer);
            writer.println();

            writer.println("=".repeat(80));
            writer.println("END OF REPORT");
            writer.println("=".repeat(80));

        } catch (Exception e) {
            System.err.println("[ERROR] Failed to generate report: " + e.getMessage());
        }

        log(LogLevel.INFO, LogCategory.SYSTEM, "REPORT_GENERATED",
            "Comprehensive report saved to: " + filename);
    }

    private void generateRecommendations(PrintWriter writer) {
        List<String> recommendations = new ArrayList<>();

        // Performance recommendations
        if (totalClassifications > 0) {
            double avgTime = (double) totalInferenceTime / totalClassifications;
            if (avgTime > 5) {
                recommendations.add("⚠️  High inference time detected. Consider model optimization.");
            }
            if (maxInferenceTime > 20) {
                recommendations.add("🚨 Some classifications took >20ms. This may impact simulation performance.");
            }
        }

        // Data quality recommendations
        if (totalDataPoints > 0) {
            double qualityRate = ((totalDataPoints - invalidDataPoints) * 100.0) / totalDataPoints;
            if (qualityRate < 95) {
                recommendations.add("⚠️  Data quality below 95%. Review data validation pipeline.");
            }
            if (missingFeatures > 0) {
                recommendations.add("⚠️  Missing features detected. Ensure all required features are populated.");
            }
        }

        // Error recommendations
        if (errorCounts.containsKey("LOW_CONFIDENCE")) {
            recommendations.add("⚠️  Low confidence predictions detected. Model may need retraining.");
        }
        if (errorCounts.containsKey("MODEL_LOAD_FAILURE")) {
            recommendations.add("🚨 Model loading failures detected. Check model file integrity.");
        }

        // Memory recommendations
        long currentMemory = runtime.totalMemory() - runtime.freeMemory();
        if (currentMemory > 50 * 1024 * 1024) {
            recommendations.add("⚠️  High memory usage. Monitor for memory leaks.");
        }

        if (recommendations.isEmpty()) {
            writer.println("✅ All systems operating within normal parameters.");
        } else {
            for (String rec : recommendations) {
                writer.println(rec);
            }
        }
    }

    // ==================== BEAD TASK GENERATION ====================

    public List<BeadTask> generateBeadTasks() {
        List<BeadTask> tasks = new ArrayList<>();

        // Analyze errors and create tasks
        if (errorCounts.containsKey("MODEL_LOAD_FAILURE")) {
            tasks.add(new BeadTask(
                "CRITICAL: Fix Model Loading",
                "Model loading failures detected. Implement robust model loading with fallback mechanisms.",
                BeadTask.TaskPriority.CRITICAL,
                BeadTask.TaskCategory.INFRASTRUCTURE
            ));
        }

        if (errorCounts.containsKey("LOW_CONFIDENCE")) {
            tasks.add(new BeadTask(
                "HIGH: Improve Model Confidence",
                "Low confidence predictions detected. Investigate training data and model architecture.",
                BeadTask.TaskPriority.HIGH,
                BeadTask.TaskCategory.MODEL
            ));
        }

        if (errorCounts.containsKey("SLOW_INFERENCE")) {
            tasks.add(new BeadTask(
                "MEDIUM: Optimize Inference Performance",
                "Slow inference times detected. Implement model optimization or batch processing.",
                BeadTask.TaskPriority.MEDIUM,
                BeadTask.TaskCategory.PERFORMANCE
            ));
        }

        if (invalidDataPoints > totalDataPoints * 0.05) {
            tasks.add(new BeadTask(
                "HIGH: Fix Data Quality Issues",
                "More than 5% invalid data points detected. Review data validation and feature extraction.",
                BeadTask.TaskPriority.HIGH,
                BeadTask.TaskCategory.DATA
            ));
        }

        if (missingFeatures > 0) {
            tasks.add(new BeadTask(
                "MEDIUM: Fix Missing Features",
                "Missing features detected in data pipeline. Ensure all required features are populated.",
                BeadTask.TaskPriority.MEDIUM,
                BeadTask.TaskCategory.DATA
            ));
        }

        // Performance monitoring task
        if (totalClassifications > 100 && totalInferenceTime / totalClassifications > 2) {
            tasks.add(new BeadTask(
                "LOW: Performance Optimization",
                "Average inference time >2ms. Consider model optimization for better performance.",
                BeadTask.TaskPriority.LOW,
                BeadTask.TaskCategory.PERFORMANCE
            ));
        }

        return tasks;
    }

    public void saveBeadTasks() {
        List<BeadTask> tasks = generateBeadTasks();
        String filename = dataDirectory + "bead_tasks_" +
            LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".json";

        try (PrintWriter writer = new PrintWriter(new FileWriter(filename))) {
            writer.println("{");
            writer.println("  \"generated\": \"" + LocalDateTime.now().format(timestampFormat) + "\",");
            writer.println("  \"total_tasks\": " + tasks.size() + ",");
            writer.println("  \"tasks\": [");

            for (int i = 0; i < tasks.size(); i++) {
                BeadTask task = tasks.get(i);
                writer.println("    {");
                writer.println("      \"title\": \"" + task.getTitle() + "\",");
                writer.println("      \"description\": \"" + task.getDescription() + "\",");
                writer.println("      \"priority\": \"" + task.getPriority() + "\",");
                writer.println("      \"category\": \"" + task.getCategory() + "\"");
                writer.println("    }" + (i < tasks.size() - 1 ? "," : ""));
            }

            writer.println("  ]");
            writer.println("}");

            log(LogLevel.INFO, LogCategory.SYSTEM, "BEAD_TASKS_GENERATED",
                "Generated " + tasks.size() + " bead tasks: " + filename);

        } catch (Exception e) {
            log(LogLevel.ERROR, LogCategory.SYSTEM, "BEAD_TASKS_FAILED",
                "Failed to save bead tasks: " + e.getMessage());
        }
    }

    // ==================== INNER CLASSES ====================

    public static class DataQualityReport {
        private boolean isValid;
        private boolean hasMissingFeatures;
        private List<String> issues = new ArrayList<>();

        public boolean isValid() { return isValid; }
        public void setValid(boolean valid) { isValid = valid; }
        public boolean hasMissingFeatures() { return hasMissingFeatures; }
        public void setHasMissingFeatures(boolean hasMissingFeatures) { this.hasMissingFeatures = hasMissingFeatures; }
        public List<String> getIssuesList() { return issues; }
        public void setIssues(List<String> issues) { this.issues = issues; }
        public String getIssuesString() { return String.join(", ", issues); }
    }

    public static class ErrorReport {
        private LocalDateTime timestamp;
        private String errorType;
        private String details;

        public LocalDateTime getTimestamp() { return timestamp; }
        public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
        public String getErrorType() { return errorType; }
        public void setErrorType(String errorType) { this.errorType = errorType; }
        public String getDetails() { return details; }
        public void setDetails(String details) { this.details = details; }
    }

    public static class BeadTask {
        public enum TaskPriority { CRITICAL, HIGH, MEDIUM, LOW }
        public enum TaskCategory { MODEL, DATA, PERFORMANCE, INFRASTRUCTURE, VALIDATION }

        private String title;
        private String description;
        private TaskPriority priority;
        private TaskCategory category;
        private boolean completed = false;

        public BeadTask(String title, String description, TaskPriority priority, TaskCategory category) {
            this.title = title;
            this.description = description;
            this.priority = priority;
            this.category = category;
        }

        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public TaskPriority getPriority() { return priority; }
        public TaskCategory getCategory() { return category; }
        public boolean isCompleted() { return completed; }
        public void setCompleted(boolean completed) { this.completed = completed; }
    }

    // ==================== PUBLIC API ====================

    public void logSystemStatus() {
        log(LogLevel.INFO, LogCategory.SYSTEM, "SYSTEM_STATUS_CHECK",
            "Classifications: " + totalClassifications +
            ", Errors: " + errorReports.size() +
            ", Memory: " + String.format("%.2fMB",
                (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0)));
    }

    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalClassifications", totalClassifications);
        stats.put("totalInferenceTime", totalInferenceTime);
        stats.put("averageInferenceTime", totalClassifications > 0 ?
            (double) totalInferenceTime / totalClassifications : 0);
        stats.put("behaviorCounts", new HashMap<>(behaviorCounts));
        stats.put("totalDataPoints", totalDataPoints);
        stats.put("invalidDataPoints", invalidDataPoints);
        stats.put("errorCounts", new HashMap<>(errorCounts));
        stats.put("currentMemoryMB", (runtime.totalMemory() - runtime.freeMemory()) / (1024.0 * 1024.0));
        stats.put("peakMemoryMB", peakMemory / (1024.0 * 1024.0));
        return stats;
    }
}
