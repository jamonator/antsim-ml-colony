package com.antsim.model;

import java.util.Random;

/**
 * Interface for agent behaviors.
 * Implements the Strategy pattern for pluggable behaviors.
 */
public interface Behavior {
    /**
     * Execute the behavior and return the next state
     *
     * @param currentState The current agent state
     * @param world The current world state
     * @param random Random number generator for stochastic decisions
     * @return The next agent state
     */
    AgentState execute(AgentState currentState, WorldState world, Random random);

    /**
     * Check if this behavior can be applied given the current state
     */
    boolean canExecute(AgentState currentState, WorldState world);

    /**
     * Get the priority of this behavior (higher values = higher priority)
     */
    int getPriority();
}