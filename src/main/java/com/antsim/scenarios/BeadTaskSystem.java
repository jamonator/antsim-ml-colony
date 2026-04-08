import java.util.*;
import java.awt.Color;

/**
 * BeadTaskSystem - Challenge and evaluation tasks for ant simulation
 *
 * "Bead Tasks" are specific challenge scenarios that test and demonstrate
 * the CNN behavior classifier's capabilities while providing engaging
 * evaluation benchmarks and gamification elements.
 */
public class BeadTaskSystem {

    private List<BeadTask> availableTasks;
    private Map<String, BeadTaskResult> completedTasks;
    private Random random = new Random(100);

    public enum TaskDifficulty {
        BEGINNER(1, 100),
        INTERMEDIATE(2, 200),
        ADVANCED(3, 500),
        EXPERT(4, 1000);

        final int level;
        final int baseReward;

        TaskDifficulty(int level, int baseReward) {
            this.level = level;
            this.baseReward = baseReward;
        }
    }

    public enum TaskCategory {
        COLLECTION("Food Collection"),
        NAVIGATION("Navigation Challenge"),
        COLLABORATION("Team Coordination"),
        OPTIMIZATION("Efficiency Challenge"),
        ADAPTATION("Environmental Adaptation");

        final String displayName;

        TaskCategory(String displayName) {
            this.displayName = displayName;
        }
    }

    public BeadTaskSystem() {
        this.availableTasks = new ArrayList<>();
        this.completedTasks = new HashMap<>();
        initializeDefaultTasks();
    }

    /**
     * Initialize default bead tasks
     */
    private void initializeDefaultTasks() {
        // BEGINNER TASKS
        addTask(new BeadTask(
            "First Forage",
            TaskCategory.COLLECTION,
            TaskDifficulty.BEGINNER,
            "Collect 10 food items and return to nest",
            createFirstForageCriteria()
        ));

        addTask(new BeadTask(
            "Path Finder",
            TaskCategory.NAVIGATION,
            TaskDifficulty.BEGINNER,
            "Guide 5 ants to food source using pheromone trails",
            createPathFinderCriteria()
        ));

        // INTERMEDIATE TASKS
        addTask(new BeadTask(
            "Efficient Collector",
            TaskCategory.OPTIMIZATION,
            TaskDifficulty.INTERMEDIATE,
            "Collect 50 food items with <20% idle time",
            createEfficientCollectorCriteria()
        ));

        addTask(new BeadTask(
            "Team Coordination",
            TaskCategory.COLLABORATION,
            TaskDifficulty.INTERMEDIATE,
            "Coordinate 10 ants to collect from 3 food sources simultaneously",
            createTeamCoordinationCriteria()
        ));

        // ADVANCED TASKS
        addTask(new BeadTask(
            "Obstacle Course",
            TaskCategory.NAVIGATION,
            TaskDifficulty.ADVANCED,
            "Navigate through environmental obstacles to reach distant food",
            createObstacleCourseCriteria()
        ));

        addTask(new BeadTask(
            "Resource Competition",
            TaskCategory.COLLECTION,
            TaskDifficulty.ADVANCED,
            "Outperform competitor ants for limited resources",
            createResourceCompetitionCriteria()
        ));

        // EXPERT TASKS
        addTask(new BeadTask(
            "Perfect Efficiency",
            TaskCategory.OPTIMIZATION,
            TaskDifficulty.EXPERT,
            "Achieve 95% classification accuracy with <5% idle time",
            createPerfectEfficiencyCriteria()
        ));

        addTask(new BeadTask(
            "Master Adapter",
            TaskCategory.ADAPTATION,
            TaskDifficulty.EXPERT,
            "Maintain high performance across all 8 scenarios",
            createMasterAdapterCriteria()
        ));
    }

    /**
     * Add task to system
     */
    public void addTask(BeadTask task) {
        availableTasks.add(task);
    }

    /**
     * Get available tasks
     */
    public List<BeadTask> getAvailableTasks() {
        return new ArrayList<>(availableTasks);
    }

    /**
     * Get tasks by difficulty
     */
    public List<BeadTask> getTasksByDifficulty(TaskDifficulty difficulty) {
        List<BeadTask> tasks = new ArrayList<>();
        for (BeadTask task : availableTasks) {
            if (task.difficulty == difficulty) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    /**
     * Get tasks by category
     */
    public List<BeadTask> getTasksByCategory(TaskCategory category) {
        List<BeadTask> tasks = new ArrayList<>();
        for (BeadTask task : availableTasks) {
            if (task.category == category) {
                tasks.add(task);
            }
        }
        return tasks;
    }

    /**
     * Attempt task with current simulation state
     */
    public BeadTaskResult attemptTask(BeadTask task, SimulationState state) {
        boolean success = task.criteria.test(state);
        double score = task.criteria.calculateScore(state);
        int reward = calculateReward(task, score);

        BeadTaskResult result = new BeadTaskResult(task, success, score, reward);
        completedTasks.put(task.name, result);

        return result;
    }

    /**
     * Calculate reward based on task and performance
     */
    private int calculateReward(BeadTask task, double score) {
        int baseReward = task.difficulty.baseReward;
        return (int) (baseReward * score);
    }

    /**
     * Get task completion status
     */
    public Map<String, BeadTaskResult> getCompletedTasks() {
        return new HashMap<>(completedTasks);
    }

    /**
     * Get total score
     */
    public int getTotalScore() {
        int total = 0;
        for (BeadTaskResult result : completedTasks.values()) {
            total += result.reward;
        }
        return total;
    }

    // Task creation methods

    private TaskCriteria createFirstForageCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.foodCollected >= 10 && state.foodDeposited >= 10;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double foodScore = Math.min(1.0, state.foodCollected / 10.0);
                double efficiencyScore = 1.0 - (state.idleTime / state.totalTime);
                return (foodScore + efficiencyScore) / 2.0;
            }
        };
    }

    private TaskCriteria createPathFinderCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.antsUsingTrails >= 5 && state.trailLength > 100;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double trailScore = Math.min(1.0, state.antsUsingTrails / 5.0);
                double lengthScore = Math.min(1.0, state.trailLength / 100.0);
                return (trailScore + lengthScore) / 2.0;
            }
        };
    }

    private TaskCriteria createEfficientCollectorCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.foodCollected >= 50 &&
                       (state.idleTime / state.totalTime) < 0.2;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double collectionScore = Math.min(1.0, state.foodCollected / 50.0);
                double efficiencyScore = 1.0 - (state.idleTime / state.totalTime);
                double accuracyScore = state.classificationAccuracy;
                return (collectionScore + efficiencyScore + accuracyScore) / 3.0;
            }
        };
    }

    private TaskCriteria createTeamCoordinationCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.simultaneousSources >= 3 &&
                       state.coordinatedAnts >= 10;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double sourceScore = Math.min(1.0, state.simultaneousSources / 3.0);
                double coordinationScore = Math.min(1.0, state.coordinatedAnts / 10.0);
                return (sourceScore + coordinationScore) / 2.0;
            }
        };
    }

    private TaskCriteria createObstacleCourseCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.obstaclesNavigated >= 5 &&
                       state.foodCollected >= 20;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double obstacleScore = Math.min(1.0, state.obstaclesNavigated / 5.0);
                double collectionScore = Math.min(1.0, state.foodCollected / 20.0);
                double accuracyScore = state.classificationAccuracy;
                return (obstacleScore + collectionScore + accuracyScore) / 3.0;
            }
        };
    }

    private TaskCriteria createResourceCompetitionCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.foodCollected >= 30 &&
                       state.competitionsWon > state.competitionsLost;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double collectionScore = Math.min(1.0, state.foodCollected / 30.0);
                double competitionScore = state.competitionsWon > 0 ?
                    (double) state.competitionsWon /
                    (state.competitionsWon + state.competitionsLost) : 0.0;
                return (collectionScore + competitionScore) / 2.0;
            }
        };
    }

    private TaskCriteria createPerfectEfficiencyCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.classificationAccuracy >= 0.95 &&
                       (state.idleTime / state.totalTime) < 0.05;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double accuracyScore = state.classificationAccuracy;
                double efficiencyScore = 1.0 - (state.idleTime / state.totalTime);
                return (accuracyScore + efficiencyScore) / 2.0;
            }
        };
    }

    private TaskCriteria createMasterAdapterCriteria() {
        return new TaskCriteria() {
            @Override
            public boolean test(SimulationState state) {
                return state.scenariosMastered >= 8 &&
                       state.averageAccuracy >= 0.80;
            }

            @Override
            public double calculateScore(SimulationState state) {
                double scenarioScore = Math.min(1.0, state.scenariosMastered / 8.0);
                double accuracyScore = Math.min(1.0, state.averageAccuracy / 0.80);
                return (scenarioScore + accuracyScore) / 2.0;
            }
        };
    }

    // Inner classes

    public static class BeadTask {
        String name;
        TaskCategory category;
        TaskDifficulty difficulty;
        String description;
        TaskCriteria criteria;

        public BeadTask(String name, TaskCategory category, TaskDifficulty difficulty,
                       String description, TaskCriteria criteria) {
            this.name = name;
            this.category = category;
            this.difficulty = difficulty;
            this.description = description;
            this.criteria = criteria;
        }

        public String toString() {
            return String.format("[%s] %s (%s) - %s",
                difficulty, name, category.displayName, description);
        }
    }

    public static class BeadTaskResult {
        BeadTask task;
        boolean completed;
        double score;
        int reward;
        long completionTime;

        public BeadTaskResult(BeadTask task, boolean completed, double score, int reward) {
            this.task = task;
            this.completed = completed;
            this.score = score;
            this.reward = reward;
            this.completionTime = System.currentTimeMillis();
        }

        public String toString() {
            return String.format("%s: %s - Score: %.2f, Reward: %d",
                task.name, completed ? "✅ COMPLETE" : "❌ FAILED", score, reward);
        }
    }

    public interface TaskCriteria {
        boolean test(SimulationState state);
        double calculateScore(SimulationState state);
    }

    public static class SimulationState {
        // Collection metrics
        public int foodCollected = 0;
        public int foodDeposited = 0;
        public int antsUsingTrails = 0;
        public int trailLength = 0;

        // Efficiency metrics
        public long idleTime = 0;
        public long totalTime = 0;

        // Team metrics
        public int simultaneousSources = 0;
        public int coordinatedAnts = 0;

        // Navigation metrics
        public int obstaclesNavigated = 0;

        // Competition metrics
        public int competitionsWon = 0;
        public int competitionsLost = 0;

        // Performance metrics
        public double classificationAccuracy = 0.8233; // From our real CNN

        // Mastery metrics
        public int scenariosMastered = 0;
        public double averageAccuracy = 0.8233;
    }

    /**
     * Demo bead task system
     */
    public static void main(String[] args) {
        BeadTaskSystem taskSystem = new BeadTaskSystem();

        System.out.println("=== Bead Task System Demo ===\n");

        System.out.println("Available Tasks:");
        for (BeadTask task : taskSystem.getAvailableTasks()) {
            System.out.println("  " + task);
        }

        System.out.println("\n=== Task Attempt Simulation ===\n");

        // Simulate attempting some tasks
        SimulationState state = new SimulationState();
        state.foodCollected = 12;
        state.foodDeposited = 10;
        state.idleTime = 100;
        state.totalTime = 1000;
        state.classificationAccuracy = 0.8233;

        // Try "First Forage" task
        BeadTask firstForage = taskSystem.availableTasks.get(0);
        BeadTaskResult result1 = taskSystem.attemptTask(firstForage, state);
        System.out.println(result1);

        // Try "Path Finder" task
        state.antsUsingTrails = 6;
        state.trailLength = 150;

        BeadTask pathFinder = taskSystem.availableTasks.get(1);
        BeadTaskResult result2 = taskSystem.attemptTask(pathFinder, state);
        System.out.println(result2);

        System.out.println("\n=== Task Summary ===");
        System.out.println("Total Score: " + taskSystem.getTotalScore());
        System.out.println("Tasks Completed: " + taskSystem.getCompletedTasks().size());

        System.out.println("\n=== Tasks by Difficulty ===");
        for (TaskDifficulty difficulty : TaskDifficulty.values()) {
            System.out.println("\n" + difficulty + " Tasks:");
            for (BeadTask task : taskSystem.getTasksByDifficulty(difficulty)) {
                System.out.println("  " + task.name);
            }
        }
    }
}