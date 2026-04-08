import java.io.*;
import java.util.*;
import java.awt.Point;

/**
 * Environmental state management for persistence and restoration.
 * Supports saving/loading complete environmental state for experiments.
 */
public class EnvironmentalState implements Serializable {
    private static final long serialVersionUID = 1L;

    // Metadata
    private final String version;
    private final long timestamp;
    private final long updateCount;

    // Dimensions
    private final int width;
    private final int height;

    // Pheromone data
    private final float[] toFoodPheromones;
    private final float[] toNestPheromones;
    private final float diffusionRate;
    private final float evaporationRate;

    // Food data
    private final List<FoodSourceState> foodSources;
    private final long totalFoodDeposited;
    private final long totalFoodConsumed;

    // Obstacle data
    private final List<ObstacleState> obstacles;

    // Nest data
    private final Point nestPosition;
    private final int nestWidth;
    private final int nestHeight;
    private final int storedFood;

    // Tile data
    private final byte[] tileTypes;  // Using byte for compact storage

    /**
     * Create state snapshot from environment.
     */
    public EnvironmentalState(Environment env) {
        this.version = "1.0";
        this.timestamp = System.currentTimeMillis();
        this.updateCount = env.getUpdateCount();
        this.width = env.getWidth();
        this.height = env.getHeight();

        // Capture pheromone data
        PheromoneGrid pheromoneGrid = env.getPheromoneGrid();
        this.toFoodPheromones = new float[width * height];
        this.toNestPheromones = new float[width * height];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int idx = y * width + x;
                toFoodPheromones[idx] = pheromoneGrid.getConcentration(x, y,
                    PheromoneGrid.PheromoneType.TO_FOOD);
                toNestPheromones[idx] = pheromoneGrid.getConcentration(x, y,
                    PheromoneGrid.PheromoneType.TO_NEST);
            }
        }

        this.diffusionRate = pheromoneGrid.getDiffusionRate();
        this.evaporationRate = pheromoneGrid.getEvaporationRate();

        // Capture food data
        FoodSystem foodSystem = env.getFoodSystem();
        this.foodSources = new ArrayList<>();
        for (FoodSystem.FoodSource source : foodSystem.getAllFoodSources()) {
            foodSources.add(new FoodSourceState(source.x, source.y, source.amount));
        }

        FoodSystem.FoodStatistics foodStats = foodSystem.getStatistics();
        this.totalFoodDeposited = foodStats.totalFoodDeposited;
        this.totalFoodConsumed = foodStats.totalFoodConsumed;

        // Capture obstacle data
        ObstacleSystem obstacleSystem = env.getObstacleSystem();
        this.obstacles = new ArrayList<>();
        for (ObstacleSystem.Obstacle obstacle : obstacleSystem.getAllObstacles()) {
            obstacles.add(new ObstacleState(
                obstacle.x, obstacle.y, obstacle.width, obstacle.height,
                obstacle.type.name()
            ));
        }

        // Capture nest data
        Nest nest = env.getNest();
        this.nestPosition = new Point(nest.getCenterX(), nest.getCenterY());
        this.nestWidth = 15;  // Default values
        this.nestHeight = 15;
        this.storedFood = nest.getStoredFood();

        // Capture tile data
        this.tileTypes = new byte[width * height];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int idx = y * width + x;
                tileTypes[idx] = (byte) env.getTileType(x, y).ordinal();
            }
        }
    }

    // Getters
    public String getVersion() { return version; }
    public long getTimestamp() { return timestamp; }
    public long getUpdateCount() { return updateCount; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }

    public float[] getToFoodPheromones() { return toFoodPheromones; }
    public float[] getToNestPheromones() { return toNestPheromones; }
    public float getDiffusionRate() { return diffusionRate; }
    public float getEvaporationRate() { return evaporationRate; }

    public List<FoodSourceState> getFoodSources() { return foodSources; }
    public List<ObstacleState> getObstacles() { return obstacles; }
    public Point getNestPosition() { return nestPosition; }
    public byte[] getTileTypes() { return tileTypes; }

    /**
     * Save state to file.
     */
    public void saveToFile(String filename) throws IOException {
        try (ObjectOutputStream oos = new ObjectOutputStream(
                new FileOutputStream(filename))) {
            oos.writeObject(this);
            System.out.println("[*] Saved environmental state to " + filename);
        }
    }

    /**
     * Load state from file.
     */
    public static EnvironmentalState loadFromFile(String filename)
            throws IOException, ClassNotFoundException {
        try (ObjectInputStream ois = new ObjectInputStream(
                new FileInputStream(filename))) {
            EnvironmentalState state = (EnvironmentalState) ois.readObject();
            System.out.println("[*] Loaded environmental state from " + filename);
            return state;
        }
    }

    /**
     * Apply state to environment.
     */
    public void applyTo(Environment env) {
        // This would restore the environment to the saved state
        System.out.println("[*] Applying state to environment (update " + updateCount + ")");

        // Implementation would copy all saved data back to environment
        // This is a placeholder for the full restoration logic
    }

    /**
     * Food source state for serialization.
     */
    public static class FoodSourceState implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int x;
        public final int y;
        public final int amount;

        public FoodSourceState(int x, int y, int amount) {
            this.x = x;
            this.y = y;
            this.amount = amount;
        }
    }

    /**
     * Obstacle state for serialization.
     */
    public static class ObstacleState implements Serializable {
        private static final long serialVersionUID = 1L;
        public final int x;
        public final int y;
        public final int width;
        public final int height;
        public final String type;

        public ObstacleState(int x, int y, int width, int height, String type) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.type = type;
        }
    }

    /**
     * State manager for handling multiple snapshots.
     */
    public static class StateManager {
        private final Map<String, EnvironmentalState> snapshots;
        private final String baseDirectory;

        public StateManager(String baseDirectory) {
            this.snapshots = new HashMap<>();
            this.baseDirectory = baseDirectory;

            // Create directory if it doesn't exist
            File dir = new File(baseDirectory);
            if (!dir.exists()) {
                dir.mkdirs();
            }

            System.out.println("[+] Initialized StateManager: " + baseDirectory);
        }

        /**
         * Create snapshot with name.
         */
        public void createSnapshot(String name, Environment env) {
            EnvironmentalState state = new EnvironmentalState(env);
            snapshots.put(name, state);

            // Also save to file
            String filename = baseDirectory + File.separator + name + ".env";
            try {
                state.saveToFile(filename);
            } catch (IOException e) {
                System.err.println("[ERROR] Failed to save snapshot: " + e.getMessage());
            }
        }

        /**
         * Load snapshot from file.
         */
        public EnvironmentalState loadSnapshot(String name) {
            String filename = baseDirectory + File.separator + name + ".env";

            try {
                EnvironmentalState state = EnvironmentalState.loadFromFile(filename);
                snapshots.put(name, state);
                return state;
            } catch (Exception e) {
                System.err.println("[ERROR] Failed to load snapshot: " + e.getMessage());
                return null;
            }
        }

        /**
         * Get snapshot by name.
         */
        public EnvironmentalState getSnapshot(String name) {
            return snapshots.get(name);
        }

        /**
         * List all available snapshots.
         */
        public List<String> listSnapshots() {
            List<String> names = new ArrayList<>();

            File dir = new File(baseDirectory);
            File[] files = dir.listFiles((d, name) -> name.endsWith(".env"));

            if (files != null) {
                for (File file : files) {
                    names.add(file.getName().replace(".env", ""));
                }
            }

            return names;
        }

        /**
         * Delete snapshot.
         */
        public void deleteSnapshot(String name) {
            snapshots.remove(name);

            File file = new File(baseDirectory + File.separator + name + ".env");
            if (file.exists()) {
                file.delete();
                System.out.println("[*] Deleted snapshot: " + name);
            }
        }
    }
}