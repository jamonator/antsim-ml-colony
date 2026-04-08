package com.antsim.engine;

import com.antsim.model.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Controller for managing agent behaviors and updates.
 * Implements parallel agent updates using Fork/Join framework for performance.
 * Follows the snapshot-and-update pattern to avoid race conditions.
 */
public class AgentController {
    private final SimulationEngine engine;
    private final Map<Integer, AgentBehavior> agentBehaviors;
    private final ForkJoinPool forkJoinPool;

    public AgentController(SimulationEngine engine) {
        this.engine = engine;
        this.agentBehaviors = new ConcurrentHashMap<>();
        this.forkJoinPool = ForkJoinPool.commonPool();
    }

    /**
     * Register an agent behavior
     */
    public void registerBehavior(int agentId, AgentBehavior behavior) {
        agentBehaviors.put(agentId, behavior);
    }

    /**
     * Update all agents in parallel
     */
    public List<AgentState> updateAgents(List<AgentState> currentAgents, WorldState world) {
        // Create snapshot for thread-safe parallel updates
        List<AgentState> snapshot = new ArrayList<>(currentAgents);
        WorldState worldSnapshot = world.copy();

        // Parallel update using Fork/Join
        List<AgentState> updatedAgents = forkJoinPool.invoke(
            new AgentUpdateTask(snapshot, worldSnapshot, 0, snapshot.size())
        );

        return updatedAgents;
    }

    /**
     * Fork/Join task for parallel agent updates
     */
    private class AgentUpdateTask extends RecursiveTask<List<AgentState>> {
        private static final int THRESHOLD = 100; // Split if more than 100 agents

        private final List<AgentState> agents;
        private final WorldState world;
        private final int start;
        private final int end;

        AgentUpdateTask(List<AgentState> agents, WorldState world, int start, int end) {
            this.agents = agents;
            this.world = world;
            this.start = start;
            this.end = end;
        }

        @Override
        protected List<AgentState> compute() {
            int size = end - start;

            if (size <= THRESHOLD) {
                // Compute directly
                List<AgentState> result = new ArrayList<>(size);
                for (int i = start; i < end; i++) {
                    result.add(updateAgent(agents.get(i), world));
                }
                return result;
            } else {
                // Split task
                int mid = start + size / 2;
                AgentUpdateTask left = new AgentUpdateTask(agents, world, start, mid);
                AgentUpdateTask right = new AgentUpdateTask(agents, world, mid, end);

                left.fork();
                List<AgentState> rightResult = right.compute();
                List<AgentState> leftResult = left.join();

                leftResult.addAll(rightResult);
                return leftResult;
            }
        }
    }

    /**
     * Update a single agent
     */
    private AgentState updateAgent(AgentState currentAgent, WorldState world) {
        AgentBehavior behavior = agentBehaviors.get(currentAgent.getId());

        if (behavior == null) {
            // Default behavior: no movement
            return currentAgent;
        }

        if (currentAgent.isStopped()) {
            return currentAgent;
        }

        // Apply behavior to get next state
        return behavior.update(currentAgent, world, engine.getRandom());
    }

    /**
     * Interface for agent behaviors
     */
    public interface AgentBehavior {
        AgentState update(AgentState current, WorldState world, Random random);
    }

    /**
     * Get statistics about agent behaviors
     */
    public Map<String, Integer> getBehaviorStatistics() {
        Map<String, Integer> stats = new HashMap<>();
        for (AgentBehavior behavior : agentBehaviors.values()) {
            String className = behavior.getClass().getSimpleName();
            stats.merge(className, 1, Integer::sum);
        }
        return stats;
    }
}