package com.antsim.model;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents the complete state of the simulation at a point in time.
 * This class is serializable and allows for saving, loading, and debugging simulation states.
 * Implements the Model layer in the MVC architecture.
 */
public class SimulationState implements Serializable {
    private static final long serialVersionUID = 1L;

    private final long timestamp;
    private final int simulationStep;
    private final WorldState worldState;
    private final List<AgentState> agentStates;
    private final Map<String, Object> metrics;
    private final Configuration configuration;

    public SimulationState(long timestamp, int simulationStep, WorldState worldState,
                          List<AgentState> agentStates, Map<String, Object> metrics,
                          Configuration configuration) {
        this.timestamp = timestamp;
        this.simulationStep = simulationStep;
        this.worldState = worldState;
        this.agentStates = new ArrayList<>(agentStates);
        this.metrics = new HashMap<>(metrics);
        this.configuration = configuration;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public int getSimulationStep() {
        return simulationStep;
    }

    public WorldState getWorldState() {
        return worldState;
    }

    public List<AgentState> getAgentStates() {
        return new ArrayList<>(agentStates);
    }

    public Map<String, Object> getMetrics() {
        return new HashMap<>(metrics);
    }

    public Configuration getConfiguration() {
        return configuration;
    }

    /**
     * Creates a deep copy of this simulation state
     */
    public SimulationState copy() {
        return new SimulationState(
            timestamp,
            simulationStep,
            worldState.copy(),
            new ArrayList<>(agentStates),
            new HashMap<>(metrics),
            configuration
        );
    }
}