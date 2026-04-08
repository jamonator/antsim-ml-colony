package com.antsim.model;

import java.io.Serializable;
import java.util.Random;

/**
 * Interface defining the contract for all agents in the simulation.
 * Provides extensibility for different agent types while maintaining type safety.
 */
public interface Agent extends Serializable {
    /**
     * Get the unique identifier for this agent
     */
    int getId();

    /**
     * Get the current position of the agent
     */
    Position getPosition();

    /**
     * Get the type of this agent
     */
    AgentType getType();

    /**
     * Update the agent's state based on the world state
     */
    AgentState update(WorldState world, Random random);

    /**
     * Check if this agent is currently stopped (e.g., resting, working on task)
     */
    boolean isStopped();

    /**
     * Enum for agent types
     */
    enum AgentType {
        WORKER,
        QUEEN,
        NURSE,
        SOLDIER
    }

    /**
     * Simple position class
     */
    class Position implements Serializable {
        private final int x;
        private final int y;

        public Position(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public int getX() { return x; }
        public int getY() { return y; }

        public double distanceTo(Position other) {
            int dx = x - other.x;
            int dy = y - other.y;
            return Math.sqrt(dx * dx + dy * dy);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Position position = (Position) o;
            return x == position.x && y == position.y;
        }

        @Override
        public int hashCode() {
            return 31 * x + y;
        }

        @Override
        public String toString() {
            return String.format("Position(%d, %d)", x, y);
        }
    }
}