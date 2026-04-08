package com.antsim.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Configuration object for simulation parameters.
 * Implements dependency injection pattern for testability and reproducibility.
 * Uses immutable value object pattern for thread safety.
 */
public class Configuration implements Serializable {
    private static final long serialVersionUID = 1L;

    // World dimensions
    private final int worldWidth;
    private final int worldHeight;
    private final int tileSize;

    // Simulation timing
    private final int updateIntervalMs;
    private final double pheromoneDecayRate;
    private final double pheromoneDiffusionRate;

    // Agent behavior
    private final int initialWorkerCount;
    private final int initialNurseCount;
    private final double antSpeed;
    private final double randomMovementProbability;

    // Food system
    private final int initialFoodSources;
    private final int foodAmountPerSource;
    private final int foodEnergyValue;

    // Nest configuration
    private final int nestX;
    private final int nestY;
    private final int nestRadius;

    // Random seed for reproducibility
    private final long randomSeed;

    // Additional configuration for engine
    private final int initialAgentCount;
    private final int maxHistorySize;

    private Configuration(Builder builder) {
        this.worldWidth = builder.worldWidth;
        this.worldHeight = builder.worldHeight;
        this.tileSize = builder.tileSize;
        this.updateIntervalMs = builder.updateIntervalMs;
        this.pheromoneDecayRate = builder.pheromoneDecayRate;
        this.pheromoneDiffusionRate = builder.pheromoneDiffusionRate;
        this.initialWorkerCount = builder.initialWorkerCount;
        this.initialNurseCount = builder.initialNurseCount;
        this.antSpeed = builder.antSpeed;
        this.randomMovementProbability = builder.randomMovementProbability;
        this.initialFoodSources = builder.initialFoodSources;
        this.foodAmountPerSource = builder.foodAmountPerSource;
        this.foodEnergyValue = builder.foodEnergyValue;
        this.nestX = builder.nestX;
        this.nestY = builder.nestY;
        this.nestRadius = builder.nestRadius;
        this.randomSeed = builder.randomSeed;
        this.initialAgentCount = builder.initialAgentCount;
        this.maxHistorySize = builder.maxHistorySize;
    }

    // Getters
    public int getWorldWidth() { return worldWidth; }
    public int getWorldHeight() { return worldHeight; }
    public int getTileSize() { return tileSize; }
    public int getUpdateIntervalMs() { return updateIntervalMs; }
    public double getPheromoneDecayRate() { return pheromoneDecayRate; }
    public double getPheromoneDiffusionRate() { return pheromoneDiffusionRate; }
    public int getInitialWorkerCount() { return initialWorkerCount; }
    public int getInitialNurseCount() { return initialNurseCount; }
    public double getAntSpeed() { return antSpeed; }
    public double getRandomMovementProbability() { return randomMovementProbability; }
    public int getInitialFoodSources() { return initialFoodSources; }
    public int getFoodAmountPerSource() { return foodAmountPerSource; }
    public int getFoodEnergyValue() { return foodEnergyValue; }
    public int getNestX() { return nestX; }
    public int getNestY() { return nestY; }
    public int getNestRadius() { return nestRadius; }
    public long getRandomSeed() { return randomSeed; }
    public int getInitialAgentCount() { return initialAgentCount; }
    public int getMaxHistorySize() { return maxHistorySize; }

    /**
     * Creates a default configuration for standard ant simulation
     */
    public static Configuration createDefault() {
        return new Builder()
            .worldWidth(280)
            .worldHeight(988)
            .tileSize(6)
            .updateIntervalMs(50)
            .pheromoneDecayRate(0.3)
            .pheromoneDiffusionRate(0.1)
            .initialWorkerCount(10)
            .initialNurseCount(5)
            .antSpeed(1.0)
            .randomMovementProbability(0.1)
            .initialFoodSources(45)
            .foodAmountPerSource(200)
            .foodEnergyValue(10)
            .nestX(140)
            .nestY(494)
            .nestRadius(20)
            .randomSeed(System.currentTimeMillis())
            .build();
    }

    /**
     * Creates a configuration for testing with smaller world
     */
    public static Configuration createForTesting() {
        return new Builder()
            .worldWidth(50)
            .worldHeight(50)
            .tileSize(10)
            .updateIntervalMs(100)
            .pheromoneDecayRate(0.5)
            .pheromoneDiffusionRate(0.0)
            .initialWorkerCount(5)
            .initialNurseCount(2)
            .antSpeed(1.0)
            .randomMovementProbability(0.0)
            .initialFoodSources(3)
            .foodAmountPerSource(50)
            .foodEnergyValue(10)
            .nestX(25)
            .nestY(25)
            .nestRadius(5)
            .randomSeed(42L)
            .build();
    }

    public static class Builder {
        private int worldWidth = 280;
        private int worldHeight = 988;
        private int tileSize = 6;
        private int updateIntervalMs = 50;
        private double pheromoneDecayRate = 0.3;
        private double pheromoneDiffusionRate = 0.1;
        private int initialWorkerCount = 10;
        private int initialNurseCount = 5;
        private double antSpeed = 1.0;
        private double randomMovementProbability = 0.1;
        private int initialFoodSources = 45;
        private int foodAmountPerSource = 200;
        private int foodEnergyValue = 10;
        private int nestX = 140;
        private int nestY = 494;
        private int nestRadius = 20;
        private long randomSeed = System.currentTimeMillis();
        private int initialAgentCount = 100;
        private int maxHistorySize = 1000;

        public Builder worldWidth(int width) { this.worldWidth = width; return this; }
        public Builder worldHeight(int height) { this.worldHeight = height; return this; }
        public Builder tileSize(int size) { this.tileSize = size; return this; }
        public Builder updateIntervalMs(int interval) { this.updateIntervalMs = interval; return this; }
        public Builder pheromoneDecayRate(double rate) { this.pheromoneDecayRate = rate; return this; }
        public Builder pheromoneDiffusionRate(double rate) { this.pheromoneDiffusionRate = rate; return this; }
        public Builder initialWorkerCount(int count) { this.initialWorkerCount = count; return this; }
        public Builder initialNurseCount(int count) { this.initialNurseCount = count; return this; }
        public Builder antSpeed(double speed) { this.antSpeed = speed; return this; }
        public Builder randomMovementProbability(double prob) { this.randomMovementProbability = prob; return this; }
        public Builder initialFoodSources(int sources) { this.initialFoodSources = sources; return this; }
        public Builder foodAmountPerSource(int amount) { this.foodAmountPerSource = amount; return this; }
        public Builder foodEnergyValue(int value) { this.foodEnergyValue = value; return this; }
        public Builder nestX(int x) { this.nestX = x; return this; }
        public Builder nestY(int y) { this.nestY = y; return this; }
        public Builder nestRadius(int radius) { this.nestRadius = radius; return this; }
        public Builder randomSeed(long seed) { this.randomSeed = seed; return this; }
        public Builder initialAgentCount(int count) { this.initialAgentCount = count; return this; }
        public Builder maxHistorySize(int size) { this.maxHistorySize = size; return this; }

        public Configuration build() {
            return new Configuration(this);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Configuration that = (Configuration) o;
        return randomSeed == that.randomSeed &&
            worldWidth == that.worldWidth &&
            worldHeight == that.worldHeight;
    }

    @Override
    public int hashCode() {
        return Objects.hash(randomSeed, worldWidth, worldHeight);
    }

    @Override
    public String toString() {
        return String.format("Configuration[world=%dx%d, seed=%d]", worldWidth, worldHeight, randomSeed);
    }
}