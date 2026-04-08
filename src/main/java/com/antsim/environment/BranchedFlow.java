import java.util.*;
import java.awt.Point;

/**
 * Branched flow mechanisms for realistic ant trail formation.
 * Based on research connecting ant trails to active random walk transport phenomena.
 *
 * Features:
 * - Probabilistic branching for trail exploration
 * - Trail reinforcement and pruning
 * - Scale-free network properties
 * - Noise-resistant trail maintenance
 * - Adaptive branching based on resource distribution
 */
public class BranchedFlow {
    // Branch configuration
    private final float branchProbability;
    private final float minTrailStrength;
    private final float reinforcementFactor;
    private final float pruningThreshold;

    // Trail network tracking
    private final Map<Integer, TrailNetwork> trailNetworks;
    private int nextNetworkId = 1;

    // Branch statistics
    private long totalBranches = 0;
    private long totalPrunes = 0;

    /**
     * Create branched flow system with default parameters.
     */
    public BranchedFlow() {
        // Research-backed parameters for natural trail formation
        this.branchProbability = 0.15f;
        this.minTrailStrength = 1.0f;
        this.reinforcementFactor = 1.5f;
        this.pruningThreshold = 0.3f;

        this.trailNetworks = new HashMap<>();

        System.out.println("[+] Initialized BranchedFlow system");
        System.out.println("    Branch probability: " + branchProbability);
        System.out.println("    Reinforcement factor: " + reinforcementFactor);
    }

    /**
     * Create branched flow with custom parameters.
     */
    public BranchedFlow(float branchProb, float minStrength,
                       float reinforcement, float pruning) {
        this.branchProbability = branchProb;
        this.minTrailStrength = minStrength;
        this.reinforcementFactor = reinforcement;
        this.pruningThreshold = pruning;

        this.trailNetworks = new HashMap<>();

        System.out.println("[+] Initialized BranchedFlow with custom parameters");
    }

    /**
     * Create a new trail network.
     */
    public TrailNetwork createNetwork(Point start, Point end) {
        TrailNetwork network = new TrailNetwork(nextNetworkId++, start, end);
        trailNetworks.put(network.getId(), network);
        System.out.println("[*] Created trail network " + network.getId());
        return network;
    }

    /**
     * Calculate branch decision based on local conditions.
     * Returns true if ant should create a branch.
     */
    public boolean shouldBranch(float trailStrength, float resourceGradient,
                               boolean hasCompetition, int distanceFromMain) {
        // Base probability decreases with distance from main trail
        float distanceFactor = 1.0f / (1.0f + distanceFromMain * 0.1f);

        // Increase branching if strong resource gradient
        float gradientFactor = resourceGradient > 0.5f ? 1.3f : 1.0f;

        // Decrease branching if competition (other trails nearby)
        float competitionFactor = hasCompetition ? 0.7f : 1.0f;

        // Trail must be strong enough to support branching
        if (trailStrength < minTrailStrength) {
            return false;
        }

        float probability = branchProbability * distanceFactor *
                           gradientFactor * competitionFactor;

        return Math.random() < probability;
    }

    /**
     * Calculate branch direction using gradient and noise.
     * Returns new direction vector as float[2].
     */
    public float[] calculateBranchDirection(float currentDirX, float currentDirY,
                                           float gradientX, float gradientY,
                                           float noiseLevel) {
        // Blend current direction with gradient
        float blendFactor = 0.7f;  // Prefer current direction
        float dirX = blendFactor * currentDirX + (1 - blendFactor) * gradientX;
        float dirY = blendFactor * currentDirY + (1 - blendFactor) * gradientY;

        // Add noise for realistic exploration
        float noiseX = (float) (Math.random() - 0.5) * noiseLevel;
        float noiseY = (float) (Math.random() - 0.5) * noiseLevel;

        dirX += noiseX;
        dirY += noiseY;

        // Normalize
        float magnitude = (float) Math.sqrt(dirX * dirX + dirY * dirY);
        if (magnitude > 0.01f) {
            return new float[]{dirX / magnitude, dirY / magnitude};
        }

        return new float[]{currentDirX, currentDirY};
    }

    /**
     * Reinforce trail based on successful foraging.
     */
    public void reinforceTrail(TrailNetwork network, Point position,
                              float amount) {
        if (network != null) {
            network.addStrength(position, amount * reinforcementFactor);
        }
    }

    /**
     * Prune weak trail segments.
     * Returns list of pruned positions.
     */
    public List<Point> pruneWeakTrails(TrailNetwork network) {
        List<Point> pruned = new ArrayList<>();

        for (Map.Entry<Point, Float> entry : network.getTrailSegments().entrySet()) {
            if (entry.getValue() < pruningThreshold) {
                pruned.add(entry.getKey());
                totalPrunes++;
            }
        }

        // Remove pruned segments
        for (Point p : pruned) {
            network.removeSegment(p);
        }

        return pruned;
    }

    /**
     * Get trail network by ID.
     */
    public TrailNetwork getNetwork(int id) {
        return trailNetworks.get(id);
    }

    /**
     * Get all trail networks.
     */
    public Collection<TrailNetwork> getAllNetworks() {
        return trailNetworks.values();
    }

    /**
     * Get branch statistics.
     */
    public BranchStatistics getStatistics() {
        int totalSegments = 0;
        float totalStrength = 0.0f;

        for (TrailNetwork network : trailNetworks.values()) {
            totalSegments += network.getSegmentCount();
            totalStrength += network.getTotalStrength();
        }

        return new BranchStatistics(
            trailNetworks.size(),
            totalSegments,
            totalSegments > 0 ? totalStrength / totalSegments : 0.0f,
            totalBranches,
            totalPrunes
        );
    }

    /**
     * Trail network representation.
     */
    public static class TrailNetwork {
        private final int id;
        private final Point start;
        private final Point end;
        private final Map<Point, Float> trailSegments;
        private long lastUpdate;

        public TrailNetwork(int id, Point start, Point end) {
            this.id = id;
            this.start = start;
            this.end = end;
            this.trailSegments = new HashMap<>();
            this.lastUpdate = System.currentTimeMillis();
        }

        public int getId() { return id; }
        public Point getStart() { return start; }
        public Point getEnd() { return end; }

        /**
         * Add trail segment at position.
         */
        public void addSegment(Point position, float strength) {
            trailSegments.put(position, strength);
            lastUpdate = System.currentTimeMillis();
        }

        /**
         * Add strength to existing segment.
         */
        public void addStrength(Point position, float amount) {
            Float current = trailSegments.get(position);
            if (current != null) {
                trailSegments.put(position, Math.min(100.0f, current + amount));
            } else {
                trailSegments.put(position, amount);
            }
            lastUpdate = System.currentTimeMillis();
        }

        /**
         * Remove trail segment.
         */
        public void removeSegment(Point position) {
            trailSegments.remove(position);
            lastUpdate = System.currentTimeMillis();
        }

        /**
         * Get strength at position.
         */
        public float getStrength(Point position) {
            Float strength = trailSegments.get(position);
            return strength != null ? strength : 0.0f;
        }

        /**
         * Get all trail segments.
         */
        public Map<Point, Float> getTrailSegments() {
            return new HashMap<>(trailSegments);
        }

        /**
         * Get segment count.
         */
        public int getSegmentCount() {
            return trailSegments.size();
        }

        /**
         * Get total trail strength.
         */
        public float getTotalStrength() {
            float total = 0.0f;
            for (float strength : trailSegments.values()) {
                total += strength;
            }
            return total;
        }

        /**
         * Get average trail strength.
         */
        public float getAverageStrength() {
            if (trailSegments.isEmpty()) return 0.0f;
            return getTotalStrength() / trailSegments.size();
        }

        /**
         * Check if network is stale (no recent updates).
         */
        public boolean isStale(long maxAge) {
            return System.currentTimeMillis() - lastUpdate > maxAge;
        }
    }

    /**
     * Branch statistics container.
     */
    public static class BranchStatistics {
        public final int networkCount;
        public final int totalSegments;
        public final float averageStrength;
        public final long totalBranches;
        public final long totalPrunes;

        public BranchStatistics(int networks, int segments, float avgStrength,
                              long branches, long prunes) {
            this.networkCount = networks;
            this.totalSegments = segments;
            this.averageStrength = avgStrength;
            this.totalBranches = branches;
            this.totalPrunes = prunes;
        }

        @Override
        public String toString() {
            return String.format(
                "BranchStats[Networks: %d, Segments: %d, AvgStrength: %.2f, Branches: %d, Prunes: %d]",
                networkCount, totalSegments, averageStrength, totalBranches, totalPrunes
            );
        }
    }
}