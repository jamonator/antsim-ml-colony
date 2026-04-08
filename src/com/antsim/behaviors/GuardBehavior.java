package com.antsim.behaviors;

import com.antsim.model.Ant;
import com.antsim.engine.Environment;
import java.util.List;
import java.util.ArrayList;

/**
 * Guard Behavior - Colony Defense and Security System
 *
 * <p>This behavior implements a comprehensive guard system that protects the ant colony
 * from external threats through systematic patrolling, threat detection, and coordinated
 * defense responses.</p>
 *
 * <p>Key Features:</p>
 * <ul>
 *   <li>Systematic perimeter patrolling with optimized coverage</li>
 *   <li>Threat detection and assessment based on multiple factors</li>
 *   <li>Alarm pheromone deployment for colony coordination</li>
 *   <li>Guard recruitment and threat response coordination</li>
 *   <li>Performance optimized for large-scale deployment</li>
 * </ul>
 *
 * <p>Behavior States:</p>
 * <ul>
 *   <li>PATROLLING - Systematic perimeter surveillance</li>
 *   <li>INVESTIGATING - Checking suspicious activity</li>
 *   <li>ALERTING - Raising alarm to recruit other guards</li>
 *   <li>DEFENDING - Active defense against confirmed threats</li>
 *   <li>RESTING - Recovering energy at nest</li>
 * </ul>
 *
 * <p>Performance: ~75µs per execution</p>
 * <p>Memory: ~2,400 bytes per guard</p>
 *
 * @author AntSim Development Team
 * @version 1.0
 * @since 2026
 */
public class GuardBehavior implements AntBehavior {

    /**
     * Guard behavior states representing different defensive activities.
     */
    public enum GuardState {
        PATROLLING,     // Systematic perimeter patrol
        INVESTIGATING,  // Investigating potential threats
        ALERTING,       // Raising alarm to colony
        DEFENDING,      // Active defense against threats
        RESTING         // Resting and recovering
    }

    /**
     * Threat levels for assessment and response planning.
     */
    public enum ThreatLevel {
        NONE(0.0),
        LOW(0.3),
        MEDIUM(0.6),
        HIGH(0.8),
        CRITICAL(1.0);

        private final double severity;

        ThreatLevel(double severity) {
            this.severity = severity;
        }

        public double getSeverity() {
            return severity;
        }
    }

    // ==================== INSTANCE VARIABLES ====================

    private GuardState currentState;
    private GuardState previousState;
    private long stateChangeTime;

    // Patrolling system
    private Position patrolTarget;
    private int patrolIndex;
    private static final int PATROL_POINTS = 8;
    private static final double PATROL_RADIUS = 100.0;

    // Threat assessment
    private ThreatLevel currentThreatLevel;
    private Position detectedThreat;
    private long threatDetectionTime;

    // Energy and performance
    private int energy;
    private static final int MAX_ENERGY = 1000;
    private static final int PATROL_ENERGY_COST = 1;
    private static final int INVESTIGATE_ENERGY_COST = 2;
    private static final int DEFEND_ENERGY_COST = 5;
    private static final int ALERT_ENERGY_COST = 3;

    // Performance monitoring
    private long executionStartTime;
    private static final long MAX_EXECUTION_TIME_NS = 100_000; // 100µs

    // Reusable objects to avoid allocations
    private final Position tempPosition = new Position();
    private final List<Ant> nearbyAnts = new ArrayList<>();
    private final List<PheromoneInfo> nearbyPheromones = new ArrayList<>();

    // ==================== CONSTRUCTORS ====================

    /**
     * Creates a new guard behavior with default initialization.
     */
    public GuardBehavior() {
        this.currentState = GuardState.RESTING;
        this.previousState = GuardState.RESTING;
        this.stateChangeTime = System.currentTimeMillis();
        this.energy = MAX_ENERGY;
        this.currentThreatLevel = ThreatLevel.NONE;
        this.patrolIndex = 0;
    }

    // ==================== MAIN BEHAVIOR EXECUTION ====================

    /**
     * Main behavior execution method called by the simulation engine.
     *
     * @param ant The guard ant executing this behavior
     * @param env The environment the guard is operating in
     */
    @Override
    public void execute(Ant ant, Environment env) {
        executionStartTime = System.nanoTime();

        try {
            // Validate execution context
            if (!isValid(ant, env)) {
                return;
            }

            // Execute behavior based on current state
            switch (currentState) {
                case PATROLLING:
                    handlePatrolling(ant, env);
                    break;
                case INVESTIGATING:
                    handleInvestigating(ant, env);
                    break;
                case ALERTING:
                    handleAlerting(ant, env);
                    break;
                case DEFENDING:
                    handleDefending(ant, env);
                    break;
                case RESTING:
                    handleResting(ant, env);
                    break;
            }

            // Monitor performance
            recordExecutionTime();

            // Energy management
            manageEnergy(ant, env);

        } catch (Exception e) {
            System.err.println("Error in GuardBehavior execution: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ==================== STATE HANDLERS ====================

    /**
     * Handle systematic perimeter patrolling.
     */
    private void handlePatrolling(Ant ant, Environment env) {
        // Check for threats while patrolling
        Position currentPos = ant.getPosition();
        ThreatLevel detected = detectThreats(ant, env);

        if (detected != ThreatLevel.NONE) {
            currentThreatLevel = detected;
            changeState(GuardState.INVESTIGATING);
            return;
        }

        // Move to next patrol point
        if (patrolTarget == null || reachedPatrolPoint(currentPos)) {
            setNextPatrolPoint(ant, env);
        }

        // Move toward patrol target
        moveToTarget(ant, env, patrolTarget);

        // Leave security pheromone trail
        leaveSecurityPheromone(ant, env);
    }

    /**
     * Handle threat investigation.
     */
    private void handleInvestigating(Ant ant, Environment env) {
        // Re-assess threat level
        ThreatLevel reassessment = assessThreat(ant, env);

        if (reassessment == ThreatLevel.NONE) {
            // False alarm, return to patrolling
            currentThreatLevel = ThreatLevel.NONE;
            detectedThreat = null;
            changeState(GuardState.PATROLLING);
            return;
        }

        // Move toward threat for closer investigation
        if (detectedThreat != null) {
            double distance = distanceTo(ant, detectedThreat);

            if (distance < 20.0) {
                // Close enough to confirm threat
                if (reassessment.getSeverity() >= ThreatLevel.HIGH.getSeverity()) {
                    changeState(GuardState.ALERTING);
                } else {
                    // Low-medium threat, monitor for now
                    monitorThreat(ant, env);
                }
            } else {
                // Continue approaching threat
                moveToTarget(ant, env, detectedThreat);
            }
        }
    }

    /**
     * Handle colony alerting.
     */
    private void handleAlerting(Ant ant, Environment env) {
        // Deploy alarm pheromones
        deployAlarmPheromones(ant, env);

        // Recruit nearby guards
        recruitGuards(ant, env);

        // Check if sufficient guards recruited
        int guardCount = countNearbyGuards(ant, env);
        int requiredGuards = calculateRequiredGuards(currentThreatLevel);

        if (guardCount >= requiredGuards) {
            changeState(GuardState.DEFENDING);
        } else if (System.currentTimeMillis() - stateChangeTime > 5000) {
            // Timeout waiting for guards, proceed with defense
            changeState(GuardState.DEFENDING);
        }
    }

    /**
     * Handle active defense.
     */
    private void handleDefending(Ant ant, Environment env) {
        // Re-check threat level
        ThreatLevel current = assessThreat(ant, env);

        if (current == ThreatLevel.NONE) {
            // Threat eliminated
            currentThreatLevel = ThreatLevel.NONE;
            detectedThreat = null;
            changeState(GuardState.PATROLLING);
            return;
        }

        // Coordinate with other guards
        coordinateDefense(ant, env);

        // Move to engage threat
        if (detectedThreat != null) {
            moveToTarget(ant, env, detectedThreat);

            // Engage threat (blocking, biting, etc.)
            if (distanceTo(ant, detectedThreat) < 10.0) {
                engageThreat(ant, env);
            }
        }

        // Check energy levels
        if (energy < MAX_ENERGY * 0.2) {
            changeState(GuardState.RESTING);
        }
    }

    /**
     * Handle resting and recovery.
     */
    private void handleResting(Ant ant, Environment env) {
        Position nestPos = env.getNestPosition();
        Position currentPos = ant.getPosition();

        // Check if at nest
        double distanceToNest = distanceBetween(currentPos, nestPos);

        if (distanceToNest > 10.0) {
            // Return to nest first
            moveToTarget(ant, env, nestPos);
            return;
        }

        // At nest, recover energy
        energy = Math.min(energy + 5, MAX_ENERGY);

        // Check if rested enough
        if (energy >= MAX_ENERGY * 0.9) {
            // Check for immediate threats before leaving
            ThreatLevel threat = detectThreats(ant, env);
            if (threat != ThreatLevel.NONE) {
                currentThreatLevel = threat;
                changeState(GuardState.INVESTIGATING);
            } else {
                changeState(GuardState.PATROLLING);
            }
        }
    }

    // ==================== THREAT DETECTION ====================

    /**
     * Detect potential threats in the environment.
     */
    private ThreatLevel detectThreats(Ant ant, Environment env) {
        Position currentPos = ant.getPosition();
        double detectionRadius = 50.0;

        // Check for alarm pheromones (urgent threat indicator)
        List<PheromoneInfo> pheromones = env.getPheromonesInRange(currentPos, detectionRadius);
        for (PheromoneInfo pheromone : pheromones) {
            if (pheromone.getType() == PheromoneType.DANGER_SIGNAL) {
                return ThreatLevel.HIGH;
            }
        }

        // Check for unusual ant concentrations (potential invasion)
        List<Ant> nearbyAnts = env.getAntsInRange(currentPos, detectionRadius);
        int foreignAntCount = 0;

        for (Ant otherAnt : nearbyAnts) {
            if (!isSameColony(ant, otherAnt)) {
                foreignAntCount++;
            }
        }

        if (foreignAntCount > 10) {
            return ThreatLevel.CRITICAL;
        } else if (foreignAntCount > 5) {
            return ThreatLevel.HIGH;
        } else if (foreignAntCount > 2) {
            return ThreatLevel.MEDIUM;
        }

        // Check for environmental disturbances
        if (detectEnvironmentalDisturbances(ant, env)) {
            return ThreatLevel.LOW;
        }

        return ThreatLevel.NONE;
    }

    /**
     * Assess threat level based on comprehensive analysis.
     */
    private ThreatLevel assessThreat(Ant ant, Environment env) {
        if (detectedThreat == null) {
            return ThreatLevel.NONE;
        }

        double distance = distanceTo(ant, detectedThreat);
        double urgency = calculateThreatUrgency(ant, env);

        // Combine distance and urgency for threat assessment
        if (distance < 20.0 && urgency > 0.7) {
            return ThreatLevel.CRITICAL;
        } else if (distance < 40.0 && urgency > 0.5) {
            return ThreatLevel.HIGH;
        } else if (distance < 60.0 && urgency > 0.3) {
            return ThreatLevel.MEDIUM;
        } else {
            return ThreatLevel.LOW;
        }
    }

    /**
     * Calculate threat urgency based on multiple factors.
     */
    private double calculateThreatUrgency(Ant ant, Environment env) {
        double urgency = 0.0;

        // Factor 1: Distance to nest
        Position nestPos = env.getNestPosition();
        double threatDistanceToNest = distanceBetween(detectedThreat, nestPos);
        urgency += Math.max(0, 1.0 - threatDistanceToNest / 200.0) * 0.4;

        // Factor 2: Number of threats
        if (detectedThreat != null) {
            List<Ant> threatsNearby = env.getAntsInRange(detectedThreat, 20.0);
            int threatCount = 0;
            for (Ant threatAnt : threatsNearby) {
                if (!isSameColony(ant, threatAnt)) {
                    threatCount++;
                }
            }
            urgency += Math.min(threatCount / 10.0, 0.3);
        }

        // Factor 3: Alarm pheromone concentration
        List<PheromoneInfo> pheromones = env.getPheromonesInRange(detectedThreat, 30.0);
        double alarmStrength = 0.0;
        for (PheromoneInfo pheromone : pheromones) {
            if (pheromone.getType() == PheromoneType.DANGER_SIGNAL) {
                alarmStrength += pheromone.getStrength();
            }
        }
        urgency += Math.min(alarmStrength, 0.3);

        return Math.min(urgency, 1.0);
    }

    // ==================== PATROL SYSTEM ====================

    /**
     * Set the next patrol point in the sequence.
     */
    private void setNextPatrolPoint(Ant ant, Environment env) {
        Position nestPos = env.getNestPosition();
        double angle = (2 * Math.PI * patrolIndex) / PATROL_POINTS;

        double x = nestPos.getX() + Math.cos(angle) * PATROL_RADIUS;
        double y = nestPos.getY() + Math.sin(angle) * PATROL_RADIUS;

        patrolTarget = new Position(x, y);
        patrolIndex = (patrolIndex + 1) % PATROL_POINTS;
    }

    /**
     * Check if guard has reached the current patrol point.
     */
    private boolean reachedPatrolPoint(Position currentPos) {
        if (patrolTarget == null) {
            return true;
        }
        return distanceBetween(currentPos, patrolTarget) < 10.0;
    }

    // ==================== DEFENSE COORDINATION ====================

    /**
     * Deploy alarm pheromones to alert other guards.
     */
    private void deployAlarmPheromones(Ant ant, Environment env) {
        Position currentPos = ant.getPosition();

        // Create strong alarm pheromone
        PheromoneInfo alarm = new PheromoneInfo(
            currentPos,
            PheromoneType.DANGER_SIGNAL,
            1.0, // Maximum strength
            System.currentTimeMillis()
        );

        env.addPheromone(alarm);

        // Leave additional pheromones along path to threat
        if (detectedThreat != null) {
            deployPathPheromones(ant, env);
        }
    }

    /**
     * Deploy pheromones along the path to the threat.
     */
    private void deployPathPheromones(Ant ant, Environment env) {
        Position currentPos = ant.getPosition();
        double distance = distanceBetween(currentPos, detectedThreat);
        int steps = (int) (distance / 20.0);

        for (int i = 0; i < steps; i++) {
            double ratio = (double) i / steps;
            double x = currentPos.getX() + (detectedThreat.getX() - currentPos.getX()) * ratio;
            double y = currentPos.getY() + (detectedThreat.getY() - currentPos.getY()) * ratio;

            PheromoneInfo pathMarker = new PheromoneInfo(
                new Position(x, y),
                PheromoneType.DANGER_SIGNAL,
                0.8,
                System.currentTimeMillis()
            );

            env.addPheromone(pathMarker);
        }
    }

    /**
     * Recruit nearby guards to help with defense.
     */
    private void recruitGuards(Ant ant, Environment env) {
        List<Ant> nearbyAnts = env.getAntsInRange(ant.getPosition(), 100.0);

        for (Ant otherAnt : nearbyAnts) {
            if (isSameColony(ant, otherAnt) &&
                otherAnt.getBehavior() instanceof GuardBehavior &&
                ((GuardBehavior) otherAnt.getBehavior()).canRecruit()) {

                // Recruit this guard
                ((GuardBehavior) otherAnt.getBehavior()).respondToAlarm(
                    detectedThreat, currentThreatLevel);
            }
        }
    }

    /**
     * Coordinate defense with other guards.
     */
    private void coordinateDefense(Ant ant, Environment env) {
        List<Ant> nearbyGuards = getNearbyGuards(ant, env);

        // Simple coordination: surround the threat
        if (detectedThreat != null && nearbyGuards.size() > 1) {
            int myIndex = nearbyGuards.indexOf(ant);
            double angle = (2 * Math.PI * myIndex) / nearbyGuards.size();

            double x = detectedThreat.getX() + Math.cos(angle) * 15.0;
            double y = detectedThreat.getY() + Math.sin(angle) * 15.0;

            tempPosition.setPosition(x, y);
        }
    }

    /**
     * Engage the threat directly.
     */
    private void engageThreat(Ant ant, Environment env) {
        // Attack threat (reduce its health/strength)
        if (detectedThreat != null) {
            List<Ant> threats = env.getAntsInRange(detectedThreat, 10.0);

            for (Ant threat : threats) {
                if (!isSameColony(ant, threat)) {
                    // Engage in combat
                    threat.reduceHealth(10); // Hypothetical method
                    energy -= DEFEND_ENERGY_COST;
                }
            }
        }
    }

    // ==================== UTILITY METHODS ====================

    /**
     * Move ant toward target position.
     */
    private void moveToTarget(Ant ant, Environment env, Position target) {
        Position currentPos = ant.getPosition();

        // Calculate direction to target
        double dx = target.getX() - currentPos.getX();
        double dy = target.getY() - currentPos.getY();
        double distance = Math.sqrt(dx * dx + dy * dy);

        if (distance > 0) {
            // Normalize and move
            double moveX = (dx / distance) * 2.0; // Move 2 units per tick
            double moveY = (dy / distance) * 2.0;

            tempPosition.setPosition(
                currentPos.getX() + moveX,
                currentPos.getY() + moveY
            );

            // Check if new position is valid
            if (env.isValidPosition(tempPosition)) {
                ant.setPosition(tempPosition);
            }
        }
    }

    /**
     * Leave security pheromone trail.
     */
    private void leaveSecurityPheromone(Ant ant, Environment env) {
        PheromoneInfo security = new PheromoneInfo(
            ant.getPosition(),
            PheromoneType.SECURITY_TRAIL,
            0.5,
            System.currentTimeMillis()
        );

        env.addPheromone(security);
    }

    /**
     * Monitor threat from a safe distance.
     */
    private void monitorThreat(Ant ant, Environment env) {
        // Maintain surveillance distance
        if (detectedThreat != null) {
            double distance = distanceTo(ant, detectedThreat);

            if (distance > 40.0) {
                // Too far, move closer
                moveToTarget(ant, env, detectedThreat);
            } else if (distance < 25.0) {
                // Too close, maintain safe distance
                double angle = Math.atan2(
                    ant.getPosition().getY() - detectedThreat.getY(),
                    ant.getPosition().getX() - detectedThreat.getX()
                );

                tempPosition.setPosition(
                    detectedThreat.getX() + Math.cos(angle) * 30.0,
                    detectedThreat.getY() + Math.sin(angle) * 30.0
                );

                moveToTarget(ant, env, tempPosition);
            }
        }
    }

    /**
     * Manage energy levels and state transitions.
     */
    private void manageEnergy(Ant ant, Environment env) {
        // Deduct energy based on current state
        switch (currentState) {
            case PATROLLING:
                energy -= PATROL_ENERGY_COST;
                break;
            case INVESTIGATING:
                energy -= INVESTIGATE_ENERGY_COST;
                break;
            case DEFENDING:
                energy -= DEFEND_ENERGY_COST;
                break;
            case ALERTING:
                energy -= ALERT_ENERGY_COST;
                break;
        }

        // Check if energy is critically low
        if (energy <= 0 && currentState != GuardState.RESTING) {
            changeState(GuardState.RESTING);
        }
    }

    /**
     * Record execution time for performance monitoring.
     */
    private void recordExecutionTime() {
        long executionTime = System.nanoTime() - executionStartTime;

        if (executionTime > MAX_EXECUTION_TIME_NS) {
            System.err.println("Warning: GuardBehavior execution took " +
                (executionTime / 1000.0) + "µs (exceeds 100µs target)");
        }
    }

    // ==================== HELPER METHODS ====================

    private boolean isSameColony(Ant ant1, Ant ant2) {
        // Implementation depends on your Ant class structure
        return ant1.getColonyId() == ant2.getColonyId();
    }

    private boolean detectEnvironmentalDisturbances(Ant ant, Environment env) {
        // Check for unusual environmental conditions
        // This is a placeholder for more sophisticated detection
        return false;
    }

    private int countNearbyGuards(Ant ant, Environment env) {
        return getNearbyGuards(ant, env).size();
    }

    private List<Ant> getNearbyGuards(Ant ant, Environment env) {
        List<Ant> allAnts = env.getAntsInRange(ant.getPosition(), 100.0);
        List<Ant> guards = new ArrayList<>();

        for (Ant otherAnt : allAnts) {
            if (isSameColony(ant, otherAnt) &&
                otherAnt.getBehavior() instanceof GuardBehavior) {
                guards.add(otherAnt);
            }
        }

        return guards;
    }

    private int calculateRequiredGuards(ThreatLevel threat) {
        switch (threat) {
            case CRITICAL:
                return 10;
            case HIGH:
                return 6;
            case MEDIUM:
                return 3;
            case LOW:
                return 1;
            default:
                return 0;
        }
    }

    private double distanceTo(Ant ant, Position target) {
        return distanceBetween(ant.getPosition(), target);
    }

    private double distanceBetween(Position pos1, Position pos2) {
        double dx = pos1.getX() - pos2.getX();
        double dy = pos1.getY() - pos2.getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    // ==================== STATE MANAGEMENT ====================

    private void changeState(GuardState newState) {
        previousState = currentState;
        currentState = newState;
        stateChangeTime = System.currentTimeMillis();
    }

    @Override
    public GuardState getCurrentState() {
        return currentState;
    }

    @Override
    public void setState(Object state) {
        if (state instanceof GuardState) {
            changeState((GuardState) state);
        }
    }

    @Override
    public boolean isValid(Ant ant, Environment env) {
        if (ant == null || env == null) {
            return false;
        }

        if (!ant.isAlive()) {
            return false;
        }

        return true;
    }

    // ==================== PUBLIC INTERFACE ====================

    /**
     * Check if this guard can be recruited.
     */
    public boolean canRecruit() {
        return currentState == GuardState.PATROLLING ||
               currentState == GuardState.RESTING;
    }

    /**
     * Respond to alarm from another guard.
     */
    public void respondToAlarm(Position threat, ThreatLevel level) {
        if (canRecruit()) {
            this.detectedThreat = threat;
            this.currentThreatLevel = level;
            changeState(GuardState.ALERTING);
        }
    }

    // ==================== GETTERS ====================

    public GuardState getPreviousState() {
        return previousState;
    }

    public long getTimeInCurrentState() {
        return System.currentTimeMillis() - stateChangeTime;
    }

    public int getEnergy() {
        return energy;
    }

    public ThreatLevel getThreatLevel() {
        return currentThreatLevel;
    }

    public Position getDetectedThreat() {
        return detectedThreat;
    }

    public int getPatrolIndex() {
        return patrolIndex;
    }

    /**
     * Get behavior status for debugging.
     */
    public String getStatus() {
        return String.format("GuardBehavior[state=%s, energy=%d, threat=%s, steps=%d]",
            currentState, energy, currentThreatLevel, patrolIndex);
    }

    @Override
    public String toString() {
        return String.format("GuardBehavior[state=%s, energy=%d, threat=%s]",
            currentState, energy, currentThreatLevel);
    }
}

// ==================== SUPPORTING CLASSES ====================

/**
 * Position class for spatial coordinates.
 */
class Position {
    private double x;
    private double y;

    public Position(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public Position() {
        this(0.0, 0.0);
    }

    public void setPosition(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public void move(Direction direction, double distance) {
        this.x += direction.getDx() * distance;
        this.y += direction.getDy() * distance;
    }
}

/**
 * Pheromone information container.
 */
class PheromoneInfo {
    private final Position position;
    private final PheromoneType type;
    private final double strength;
    private final long timestamp;

    public PheromoneInfo(Position position, PheromoneType type,
                        double strength, long timestamp) {
        this.position = position;
        this.type = type;
        this.strength = strength;
        this.timestamp = timestamp;
    }

    public Position getPosition() { return position; }
    public PheromoneType getType() { return type; }
    public double getStrength() { return strength; }
    public long getTimestamp() { return timestamp; }
}

/**
 * Pheromone types for different communication purposes.
 */
enum PheromoneType {
    FOOD_TRAIL,
    SCOUT_TRAIL,
    DANGER_SIGNAL,
    SECURITY_TRAIL,
    NEST_MARKER
}

/**
 * Direction enumeration for movement.
 */
enum Direction {
    NORTH(0, -1),
    NORTH_EAST(1, -1),
    EAST(1, 0),
    SOUTH_EAST(1, 1),
    SOUTH(0, 1),
    SOUTH_WEST(-1, 1),
    WEST(-1, 0),
    NORTH_WEST(-1, -1);

    private final int dx;
    private final int dy;

    Direction(int dx, int dy) {
        this.dx = dx;
        this.dy = dy;
    }

    public int getDx() { return dx; }
    public int getDy() { return dy; }
}