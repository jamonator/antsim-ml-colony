package com.antsim.environment;

import com.antsim.ml.AntBehaviorSystem;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * EnhancedTile - Advanced tile system supporting dual-pheromone model
 *
 * Based on research into ant colony simulations, this tile class implements:
 * - Dual pheromone system (to-food and to-nest)
 * - Pheromone diffusion between adjacent tiles
 * - Realistic evaporation rates
 * - Support for multiple trail IDs
 * - Enhanced food management
 *
 * This enables more realistic emergent behaviors like:
 * - Traffic organization (lanes on trails)
 * - Multiple trail formation
 * - Symmetry breaking in bridge experiments
 */
public class EnhancedTile {
    public enum Type { DIRT, TUNNEL, FOOD, NEST }

    public Type type;
    public double pheromoneStrength = 0;
    private Set<Integer> pheromoneTrailIDs;

    // Dual pheromone system (based on research)
    private double toFoodPheromone = 0;      // Deposited when returning with food
    private double toNestPheromone = 0;      // Deposited when exploring/found food

    // Enhanced food properties
    public int foodAmount = 200;
    private double foodQuality = 1.0;        // Quality affects attraction

    // Physical properties
    private double diffusivity = 0.1;        // Rate of pheromone spread
    private double evaporationRate = 0.3;    // Base evaporation rate

    public EnhancedTile(Type type) {
        this.type = type;
        this.pheromoneTrailIDs = new HashSet<>();
    }

    /**
     * Enhanced pheromone management with dual-pheromone support
     */
    public void addPheromone(AntBehaviorSystem.PheromoneType pheromoneType, double amount) {
        switch (pheromoneType) {
            case TO_FOOD:
                toFoodPheromone = Math.min(100, toFoodPheromone + amount);
                break;
            case TO_NEST:
                toNestPheromone = Math.min(100, toNestPheromone + amount);
                break;
            case EXPLORATION:
                toNestPheromone = Math.min(100, toNestPheromone + amount * 0.5);
                break;
        }

        // Update legacy pheromone strength for compatibility
        pheromoneStrength = Math.max(toFoodPheromone, toNestPheromone);
    }

    /**
     * Get specific pheromone strength
     */
    public double getPheromone(AntBehaviorSystem.PheromoneType pheromoneType) {
        switch (pheromoneType) {
            case TO_FOOD:
                return toFoodPheromone;
            case TO_NEST:
            case EXPLORATION:
                return toNestPheromone;
            default:
                return 0;
        }
    }

    /**
     * Enhanced trail management
     */
    public boolean hasTrail() {
        return pheromoneStrength > 0;
    }

    public void addPheromoneTrailID(int trailID) {
        pheromoneTrailIDs.add(trailID);
    }

    public Set<Integer> getPheromoneTrailIDs() {
        return pheromoneTrailIDs;
    }

    /**
     * Advanced pheromone decay with realistic dynamics
     */
    public void decayTrail() {
        // Different evaporation rates for different pheromone types
        // Based on research: to-nest pheromones evaporate faster than to-food
        toFoodPheromone = Math.max(0, toFoodPheromone - evaporationRate * 0.8);
        toNestPheromone = Math.max(0, toNestPheromone - evaporationRate * 1.2);

        // Update legacy pheromone strength
        pheromoneStrength = Math.max(toFoodPheromone, toNestPheromone);

        // Clear trail IDs when pheromone fades completely
        if (pheromoneStrength <= 0) {
            pheromoneTrailIDs.clear();
        }
    }

    /**
     * Pheromone diffusion - spreads pheromones to adjacent tiles
     * Called by the world update system
     */
    public void diffuse(EnhancedTile[][] world, int x, int y) {
        if (pheromoneStrength <= 0) return;

        int width = world.length;
        int height = world[0].length;
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

        for (int[] dir : directions) {
            int nx = x + dir[0];
            int ny = y + dir[1];

            if (nx >= 0 && ny >= 0 && nx < width && ny < height) {
                EnhancedTile neighbor = world[nx][ny];

                // Diffuse both pheromone types
                double toFoodDiffusion = (toFoodPheromone - neighbor.toFoodPheromone) * diffusivity * 0.25;
                double toNestDiffusion = (toNestPheromone - neighbor.toNestPheromone) * diffusivity * 0.25;

                if (toFoodDiffusion > 0) {
                    neighbor.toFoodPheromone = Math.min(100, neighbor.toFoodPheromone + toFoodDiffusion);
                    this.toFoodPheromone = Math.max(0, this.toFoodPheromone - toFoodDiffusion);
                }

                if (toNestDiffusion > 0) {
                    neighbor.toNestPheromone = Math.min(100, neighbor.toNestPheromone + toNestDiffusion);
                    this.toNestPheromone = Math.max(0, this.toNestPheromone - toNestDiffusion);
                }
            }
        }

        // Update legacy pheromone strength after diffusion
        pheromoneStrength = Math.max(toFoodPheromone, toNestPheromone);
    }

    /**
     * Enhanced food management
     */
    public void setFoodQuality(double quality) {
        this.foodQuality = Math.max(0.1, Math.min(2.0, quality));
    }

    public double getFoodQuality() {
        return foodQuality;
    }

    public double getEffectiveFoodAmount() {
        return foodAmount * foodQuality;
    }

    /**
     * Physical property configuration
     */
    public void setDiffusivity(double value) {
        this.diffusivity = Math.max(0, Math.min(1.0, value));
    }

    public void setEvaporationRate(double value) {
        this.evaporationRate = Math.max(0, Math.min(1.0, value));
    }

    public double getDiffusivity() {
        return diffusivity;
    }

    public double getEvaporationRate() {
        return evaporationRate;
    }

    /**
     * Get combined pheromone information for rendering/debugging
     */
    public String getPheromoneInfo() {
        return String.format("ToFood: %.1f, ToNest: %.1f, Trails: %d",
            toFoodPheromone, toNestPheromone, pheromoneTrailIDs.size());
    }

    /**
     * Check if tile is navigable for ants
     */
    public boolean isNavigable() {
        return type == Type.TUNNEL || type == Type.FOOD || type == Type.NEST;
    }

    /**
     * Get terrain difficulty (affects movement cost)
     */
    public double getMovementCost() {
        switch (type) {
            case TUNNEL:
            case NEST:
                return 1.0;
            case DIRT:
                return 3.0; // Harder to move through dirt
            case FOOD:
                return 1.2;
            default:
                return 1.0;
        }
    }
}
