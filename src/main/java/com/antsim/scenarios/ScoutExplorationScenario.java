package com.antsim.scenarios;
import com.antsim.agents.Ant;

import java.util.*;

/**
 * ScoutExplorationScenario - Long-distance exploration and scouting
 *
 * Generates scenarios where ants perform long-distance scouting missions,
 * creating realistic exploration and discovery behavior patterns.
 */
public class ScoutExplorationScenario {

    private Random random = new Random(50);
    private List<ExplorationTarget> explorationTargets = new ArrayList<>();
    private Map<Integer, ScoutState> scoutStates = new HashMap<>();
    private double nestX = 400;
    private double nestY = 300;

    public ScoutExplorationScenario() {
        initializeExplorationTargets();
    }

    /**
     * Initialize exploration targets
     */
    private void initializeExplorationTargets() {
        // Create distant exploration targets
        explorationTargets.add(new ExplorationTarget(750, 550, "Far Corner"));
        explorationTargets.add(new ExplorationTarget(100, 100, "Far Northwest"));
        explorationTargets.add(new ExplorationTarget(700, 100, "Far Northeast"));
        explorationTargets.add(new ExplorationTarget(150, 500, "Far South"));
        explorationTargets.add(new ExplorationTarget(400, 50, "Far North"));

        // Medium-distance targets
        explorationTargets.add(new ExplorationTarget(600, 300, "East"));
        explorationTargets.add(new ExplorationTarget(200, 400, "Southwest"));
        explorationTargets.add(new ExplorationTarget(500, 150, "Northeast"));
    }

    /**
     * Configure ant as scout
     */
    public void configureAntAsScout(Ant ant, int antId) {
        // Assign exploration target
        ExplorationTarget target = explorationTargets.get(
            random.nextInt(explorationTargets.size()));

        // Start scout from nest area
        double startAngle = random.nextDouble() * Math.PI * 2;
        double startDistance = 20 + random.nextDouble() * 40;

        ant.x = (int)(nestX + Math.cos(startAngle) * startDistance);
        ant.y = (int)(nestY + Math.sin(startAngle) * startDistance);

        // Calculate direction to target
        double dx = target.x - ant.x;
        double dy = target.y - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            double speed = 2.0 + random.nextDouble() * 0.5; // Fast scouting
            ant.lastDX = (dx / distance) * speed;
            ant.lastDY = (dy / distance) * speed;
        }

        ant.carryingFood = false;
        ant.hasFoodPath = false;

        // Initialize scout state
        ScoutState state = new ScoutState();
        state.target = target;
        state.scoutPhase = ScoutPhase.OUTBOUND;
        state.explorationProgress = 0.0;
        scoutStates.put(antId, state);
    }

    /**
     * Update simulation state
     */
    public void updateSimulation(List<Ant> ants) {
        for (int i = 0; i < ants.size(); i++) {
            Ant ant = ants.get(i);
            ScoutState state = scoutStates.get(i);

            if (state != null) {
                updateScoutBehavior(ant, state);
            }
        }
    }

    /**
     * Update scout behavior
     */
    private void updateScoutBehavior(Ant ant, ScoutState state) {
        switch (state.scoutPhase) {
            case OUTBOUND:
                updateOutboundScouting(ant, state);
                break;
            case EXPLORING:
                updateTargetExploration(ant, state);
                break;
            case RETURNING:
                updateScoutReturn(ant, state);
                break;
        }
    }

    /**
     * Update outbound scouting phase
     */
    private void updateOutboundScouting(Ant ant, ScoutState state) {
        double dx = state.target.x - ant.x;
        double dy = state.target.y - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance < 30) {
            // Reached exploration target
            state.scoutPhase = ScoutPhase.EXPLORING;
            state.explorationProgress = 0.0;
        } else {
            // Continue toward target with exploratory movement
            double explorationDeviation = (random.nextDouble() - 0.5) * 0.5;

            // Add some exploratory deviation to path
            double perpX = -dy / distance;
            double perpY = dx / distance;

            ant.lastDX = (dx / distance) * 2.0 + perpX * explorationDeviation;
            ant.lastDY = (dy / distance) * 2.0 + perpY * explorationDeviation;

            ant.x += ant.lastDX;
            ant.y += ant.lastDY;
        }
    }

    /**
     * Update target exploration phase
     */
    private void updateTargetExploration(Ant ant, ScoutState state) {
        // Spiral exploration pattern around target
        state.explorationProgress += 0.05;

        double spiralRadius = 10 + state.explorationProgress * 20;
        double spiralAngle = state.explorationProgress * 2.0;

        double offsetX = Math.cos(spiralAngle) * spiralRadius;
        double offsetY = Math.sin(spiralAngle) * spiralRadius;

        double targetX = state.target.x + offsetX;
        double targetY = state.target.y + offsetY;

        double dx = targetX - ant.x;
        double dy = targetY - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            double speed = 1.2 + random.nextDouble() * 0.3; // Slower, thorough exploration
            ant.lastDX = (dx / distance) * speed;
            ant.lastDY = (dy / distance) * speed;
        }

        ant.x += ant.lastDX;
        ant.y += ant.lastDY;

        // Check if exploration complete
        if (state.explorationProgress > 3.0 || random.nextDouble() < 0.01) {
            state.scoutPhase = ScoutPhase.RETURNING;

            // If found "food" (random chance), return with food
            if (random.nextDouble() < 0.2) {
                ant.carryingFood = true;
                state.foundFood = true;
            }
        }
    }

    /**
     * Update scout return phase
     */
    private void updateScoutReturn(Ant ant, ScoutState state) {
        double dx = nestX - ant.x;
        double dy = nestY - ant.y;
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance < 20) {
            // Returned to nest
            scoutStates.values().removeIf(s -> s == state);
        } else {
            // Direct return to nest
            double speed = 2.2; // Fast return
            ant.lastDX = (dx / distance) * speed;
            ant.lastDY = (dy / distance) * speed;

            ant.x += ant.lastDX;
            ant.y += ant.lastDY;

            // Lay pheromone trail if found food
            if (state.foundFood) {
                ant.pheromoneStrength = 30.0;
            }
        }
    }

    /**
     * Get ground truth behavior for scout
     */
    public String getGroundTruthBehavior(Ant ant, int antId) {
        ScoutState state = scoutStates.get(antId);

        if (state == null) {
            // No scout state - use basic classification
            if (ant.carryingFood) return "RETURNING_WITH_FOOD";

            double velocity = Math.sqrt(ant.lastDX * ant.lastDX + ant.lastDY * ant.lastDY);
            if (velocity < 0.3) return "IDLE";

            double distanceToNest = Math.sqrt(Math.pow(ant.x - nestX, 2) + Math.pow(ant.y - nestY, 2));

            if (distanceToNest > 200 && velocity > 1.5) {
                return "EXPLORING"; // Long-distance exploration
            } else if (distanceToNest < 100) {
                return "NEST_BOUND";
            } else {
                return "FORAGING";
            }
        }

        // Scout-specific behavior classification
        switch (state.scoutPhase) {
            case OUTBOUND:
                double distanceToTarget = Math.sqrt(
                    Math.pow(state.target.x - ant.x, 2) +
                    Math.pow(state.target.y - ant.y, 2));

                if (distanceToTarget > 150) {
                    return "EXPLORING"; // Long-distance scouting
                } else {
                    return "FORAGING"; // Approaching target area
                }

            case EXPLORING:
                return "EXPLORING"; // Target exploration

            case RETURNING:
                if (ant.carryingFood) {
                    return "RETURNING_WITH_FOOD";
                } else {
                    return "NEST_BOUND";
                }

            default:
                return "EXPLORING";
        }
    }

    /**
     * Check if ant is performing scout behavior
     */
    public boolean isAntScouting(Ant ant, int antId) {
        ScoutState state = scoutStates.get(antId);
        return state != null;
    }

    /**
     * Get scenario statistics
     */
    public Map<String, Object> getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("explorationTargetCount", explorationTargets.size());

        int activeScouts = scoutStates.size();
        stats.put("activeScouts", activeScouts);

        Map<String, Integer> phaseCounts = new HashMap<>();
        for (ScoutState state : scoutStates.values()) {
            phaseCounts.merge(state.scoutPhase.name(), 1, Integer::sum);
        }
        stats.put("scoutPhases", phaseCounts);

        return stats;
    }

    /**
     * Scout state representation
     */
    private static class ScoutState {
        ExplorationTarget target;
        ScoutPhase scoutPhase;
        double explorationProgress;
        boolean foundFood = false;

        public ScoutState() {
            this.scoutPhase = ScoutPhase.OUTBOUND;
            this.explorationProgress = 0.0;
        }
    }

    /**
     * Scout phases
     */
    private enum ScoutPhase {
        OUTBOUND,    // Traveling to exploration target
        EXPLORING,   // Exploring target area
        RETURNING    // Returning to nest
    }

    /**
     * Exploration target representation
     */
    private static class ExplorationTarget {
        double x, y;
        String name;

        public ExplorationTarget(double x, double y, String name) {
            this.x = x;
            this.y = y;
            this.name = name;
        }
    }
}
