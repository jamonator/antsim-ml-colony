package com.antsim.engine;

import com.antsim.model.*;
import java.awt.*;

/**
 * Integrated environment that combines all environmental systems.
 * Provides a unified interface for agents to interact with the world.
 */
public class Environment {
    private final PheromoneGrid pheromoneGrid;
    private final FoodSystem foodSystem;
    private final ObstacleSystem obstacleSystem;

    public Environment(PheromoneGrid pheromoneGrid, FoodSystem foodSystem,
                      ObstacleSystem obstacleSystem) {
        this.pheromoneGrid = pheromoneGrid;
        this.foodSystem = foodSystem;
        this.obstacleSystem = obstacleSystem;
    }

    public PheromoneGrid getPheromoneGrid() {
        return pheromoneGrid;
    }

    public FoodSystem getFoodSystem() {
        return foodSystem;
    }

    public ObstacleSystem getObstacleSystem() {
        return obstacleSystem;
    }

    // Convenience methods for agent interaction

    public void depositPheromone(int x, int y, PheromoneGrid.PheromoneType type, float amount) {
        pheromoneGrid.depositPheromone(x, y, type, amount);
    }

    public float[] getPheromoneGradient(int x, int y, PheromoneGrid.PheromoneType type) {
        return pheromoneGrid.getPheromoneGradient(x, y, type);
    }

    public FoodSystem.FoodSource findNearestFood(int x, int y, int radius) {
        return foodSystem.findNearestFood(x, y, radius);
    }

    public int consumeFood(FoodSystem.FoodSource food, int amount) {
        return foodSystem.consumeFood(food, amount);
    }

    public boolean hasObstacleAt(int x, int y) {
        return obstacleSystem.hasObstacleAt(x, y);
    }

    public boolean isValidMove(int x, int y) {
        return !hasObstacleAt(x, y);
    }
}
