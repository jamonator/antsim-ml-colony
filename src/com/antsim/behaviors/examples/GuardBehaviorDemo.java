package com.antsim.behaviors.examples;

import com.antsim.behaviors.GuardBehavior;
import com.antsim.model.Ant;
import com.antsim.engine.Environment;
import com.antsim.engine.SimulationEngine;
import java.util.List;

/**
 * Guard Behavior Demonstration
 *
 * <p>This class demonstrates how to use the GuardBehavior in your AntSim simulation.
 * It shows setup, execution, and monitoring of guard ants defending the colony.</p>
 *
 * <p>Key Features Demonstrated:</p>
 * <ul>
 *   <li>Guard ant initialization and deployment</li>
 *   <li>Perimeter patrolling behavior</li>
 *   <li>Threat detection and response</li>
 *   <li>Guard coordination and defense</li>
 *   <li>Performance monitoring</li>
 * </ul>
 *
 * @author AntSim Development Team
 * @version 1.0
 * @since 2026
 */
public class GuardBehaviorDemo {

    /**
     * Main demonstration method showing complete guard deployment.
     */
    public static void demonstrateGuardDeployment() {
        System.out.println("=== Guard Behavior Demonstration ===\n");

        // 1. Create simulation environment
        Environment env = createDemoEnvironment();

        // 2. Deploy guard ants
        List<Ant> guards = deployGuardAnts(env, 12); // 12 guards for full coverage
        System.out.println("Deployed " + guards.size() + " guard ants");

        // 3. Start patrolling
        System.out.println("\n=== Starting Patrol Phase ===");
        simulatePatrolPhase(guards, env, 100);

        // 4. Simulate threat detection
        System.out.println("\n=== Simulating Threat Detection ===");
        simulateThreatScenario(guards, env);

        // 5. Monitor defense response
        System.out.println("\n=== Monitoring Defense Response ===");
        simulateDefensePhase(guards, env, 50);

        // 6. Display performance statistics
        System.out.println("\n=== Performance Statistics ===");
        displayPerformanceStatistics(guards);
    }

    /**
     * Create a demonstration environment for guard testing.
     */
    private static Environment createDemoEnvironment() {
        // In a real implementation, you would initialize your actual environment
        Environment env = new Environment();

        // Set up nest location at center
        env.setNestPosition(new Position(500.0, 500.0));

        // Add some food sources
        env.addFoodSource(new Position(300.0, 400.0), 100);
        env.addFoodSource(new Position(700.0, 600.0), 150);

        return env;
    }

    /**
     * Deploy guard ants around the colony.
     */
    private static List<Ant> deployGuardAnts(Environment env, int guardCount) {
        List<Ant> guards = new java.util.ArrayList<>();

        for (int i = 0; i < guardCount; i++) {
            // Create guard ant
            Ant guard = new Ant();
            guard.setColonyId(1); // Set colony ID

            // Assign guard behavior
            GuardBehavior behavior = new GuardBehavior();
            guard.setBehavior(behavior);

            // Position guard around nest
            double angle = (2 * Math.PI * i) / guardCount;
            double radius = 50.0; // Start near nest
            Position nestPos = env.getNestPosition();

            guard.setPosition(new Position(
                nestPos.getX() + Math.cos(angle) * radius,
                nestPos.getY() + Math.sin(angle) * radius
            ));

            guards.add(guard);
        }

        return guards;
    }

    /**
     * Simulate patrol phase where guards systematically cover perimeter.
     */
    private static void simulatePatrolPhase(List<Ant> guards, Environment env, int ticks) {
        System.out.println("Simulating " + ticks + " ticks of patrol behavior...");

        for (int tick = 0; tick < ticks; tick++) {
            for (Ant guard : guards) {
                guard.update(env);

                // Display guard status every 20 ticks
                if (tick % 20 == 0) {
                    GuardBehavior behavior = (GuardBehavior) guard.getBehavior();
                    System.out.println("Guard " + guards.indexOf(guard) + ": " +
                        behavior.getStatus());
                }
            }
        }
    }

    /**
     * Simulate a threat scenario and guard response.
     */
    private static void simulateThreatScenario(List<Ant> guards, Environment env) {
        // Create threat at position
        Position threatLocation = new Position(650.0, 450.0);
        System.out.println("THREAT DETECTED at: (" +
            threatLocation.getX() + ", " + threatLocation.getY() + ")");

        // Simulate threat detection by nearest guard
        Ant nearestGuard = findNearestGuard(guards, threatLocation);
        if (nearestGuard != null) {
            GuardBehavior behavior = (GuardBehavior) nearestGuard.getBehavior();

            // Manually trigger threat detection for demo
            behavior.respondToAlarm(threatLocation, GuardBehavior.ThreatLevel.HIGH);

            System.out.println("Guard " + guards.indexOf(nearestGuard) +
                " detected threat and raised alarm!");
        }
    }

    /**
     * Simulate defense phase where guards coordinate to eliminate threat.
     */
    private static void simulateDefensePhase(List<Ant> guards, Environment env, int ticks) {
        System.out.println("Simulating " + ticks + " ticks of defense coordination...");

        for (int tick = 0; tick < ticks; tick++) {
            int activeDefenders = 0;

            for (Ant guard : guards) {
                GuardBehavior behavior = (GuardBehavior) guard.getBehavior();
                guard.update(env);

                if (behavior.getCurrentState() == GuardBehavior.GuardState.DEFENDING) {
                    activeDefenders++;
                }
            }

            // Display defense status every 10 ticks
            if (tick % 10 == 0) {
                System.out.println("Tick " + tick + ": " + activeDefenders +
                    " guards actively defending");
            }
        }
    }

    /**
     * Display performance statistics for the guard deployment.
     */
    private static void displayPerformanceStatistics(List<Ant> guards) {
        int patrolling = 0, investigating = 0, alerting = 0, defending = 0, resting = 0;
        int totalEnergy = 0;

        for (Ant guard : guards) {
            GuardBehavior behavior = (GuardBehavior) guard.getBehavior();

            switch (behavior.getCurrentState()) {
                case PATROLLING:
                    patrolling++;
                    break;
                case INVESTIGATING:
                    investigating++;
                    break;
                case ALERTING:
                    alerting++;
                    break;
                case DEFENDING:
                    defending++;
                    break;
                case RESTING:
                    resting++;
                    break;
            }

            totalEnergy += behavior.getEnergy();
        }

        System.out.println("Guard Distribution:");
        System.out.println("  Patrolling: " + patrolling);
        System.out.println("  Investigating: " + investigating);
        System.out.println("  Alerting: " + alerting);
        System.out.println("  Defending: " + defending);
        System.out.println("  Resting: " + resting);
        System.out.println("\nAverage Energy: " + (totalEnergy / guards.size()));
        System.out.println("Total Guards: " + guards.size());
    }

    /**
     * Find the guard nearest to a given position.
     */
    private static Ant findNearestGuard(List<Ant> guards, Position pos) {
        Ant nearest = null;
        double minDistance = Double.MAX_VALUE;

        for (Ant guard : guards) {
            double distance = calculateDistance(guard.getPosition(), pos);
            if (distance < minDistance) {
                minDistance = distance;
                nearest = guard;
            }
        }

        return nearest;
    }

    /**
     * Calculate distance between two positions.
     */
    private static double calculateDistance(Position pos1, Position pos2) {
        double dx = pos1.getX() - pos2.getX();
        double dy = pos1.getY() - pos2.getY();
        return Math.sqrt(dx * dx + dy * dy);
    }

    /**
     * Simple demonstration of guard behavior in action.
     */
    public static void main(String[] args) {
        System.out.println("🛡️ Guard Behavior Demonstration 🛡️");
        System.out.println("====================================\n");

        // Run the full demonstration
        demonstrateGuardDeployment();

        System.out.println("\n✅ Guard behavior demonstration completed!");
        System.out.println("\nNext Steps:");
        System.out.println("1. Integrate guards into your main simulation");
        System.out.println("2. Adjust patrol radius and guard count based on colony size");
        System.out.println("3. Customize threat detection for your specific scenarios");
        System.out.println("4. Tune defense coordination parameters");
    }
}

/**
 * Supporting classes for demonstration.
 */
class Position {
    private double x;
    private double y;

    public Position(double x, double y) {
        this.x = x;
        this.y = y;
    }

    public double getX() { return x; }
    public double getY() { return y; }
}

class Ant {
    private Position position;
    private GuardBehavior behavior;
    private int colonyId;
    private boolean alive = true;

    public void setPosition(Position pos) { this.position = pos; }
    public Position getPosition() { return position; }
    public void setBehavior(GuardBehavior behavior) { this.behavior = behavior; }
    public GuardBehavior getBehavior() { return behavior; }
    public void setColonyId(int id) { this.colonyId = id; }
    public int getColonyId() { return colonyId; }
    public boolean isAlive() { return alive; }
    public void reduceHealth(int amount) { /* Implementation */ }
    public void update(Environment env) {
        if (behavior != null) {
            behavior.execute(this, env);
        }
    }
}

class Environment {
    private Position nestPosition;
    private List<Position> foodSources = new java.util.ArrayList<>();

    public void setNestPosition(Position pos) { this.nestPosition = pos; }
    public Position getNestPosition() { return nestPosition; }
    public void addFoodSource(Position pos, int amount) { foodSources.add(pos); }

    // Methods that would be in your real environment
    public List<PheromoneInfo> getPheromonesInRange(Position pos, double radius) {
        return new java.util.ArrayList<>();
    }

    public List<Ant> getAntsInRange(Position pos, double radius) {
        return new java.util.ArrayList<>();
    }

    public boolean isValidPosition(Position pos) { return true; }
    public void addPheromone(PheromoneInfo pheromone) {}
}

class PheromoneInfo {
    private final Position position;
    private final GuardBehavior.PheromoneType type;
    private final double strength;
    private final long timestamp;

    public PheromoneInfo(Position position, GuardBehavior.PheromoneType type,
                        double strength, long timestamp) {
        this.position = position;
        this.type = type;
        this.strength = strength;
        this.timestamp = timestamp;
    }

    public Position getPosition() { return position; }
    public GuardBehavior.PheromoneType getType() { return type; }
    public double getStrength() { return strength; }
    public long getTimestamp() { return timestamp; }
}