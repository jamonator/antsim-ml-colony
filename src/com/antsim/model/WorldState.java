package com.antsim.model;

import java.io.Serializable;

/**
 * Represents the state of the world/environment in the simulation.
 * Uses 1D primitive array for cache-friendly performance as recommended in pixel simulations research.
 * Implements double buffering pattern for safe concurrent updates.
 */
public class WorldState implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int width;
    private final int height;
    private final TileType[] tiles;
    private final double[] pheromoneStrength;
    private final int[] foodAmounts;

    // Double buffering for concurrent updates
    private transient TileType[] nextTiles;
    private transient double[] nextPheromoneStrength;

    public enum TileType implements Serializable {
        DIRT, TUNNEL, FOOD, OBSTACLE
    }

    public WorldState(int width, int height) {
        this.width = width;
        this.height = height;
        int size = width * height;

        this.tiles = new TileType[size];
        this.pheromoneStrength = new double[size];
        this.foodAmounts = new int[size];

        // Initialize with dirt
        for (int i = 0; i < size; i++) {
            tiles[i] = TileType.DIRT;
            pheromoneStrength[i] = 0.0;
            foodAmounts[i] = 0;
        }
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Convert 2D coordinates to 1D index
     * Uses formula: index = y * width + x
     */
    private int toIndex(int x, int y) {
        return y * width + x;
    }

    public TileType getTileType(int x, int y) {
        validateBounds(x, y);
        return tiles[toIndex(x, y)];
    }

    public void setTileType(int x, int y, TileType type) {
        validateBounds(x, y);
        tiles[toIndex(x, y)] = type;
    }

    public double getPheromoneStrength(int x, int y) {
        validateBounds(x, y);
        return pheromoneStrength[toIndex(x, y)];
    }

    public void setPheromoneStrength(int x, int y, double strength) {
        validateBounds(x, y);
        pheromoneStrength[toIndex(x, y)] = Math.max(0.0, Math.min(100.0, strength));
    }

    public void addPheromone(int x, int y, double amount) {
        validateBounds(x, y);
        int index = toIndex(x, y);
        pheromoneStrength[index] = Math.max(0.0, Math.min(100.0, pheromoneStrength[index] + amount));
    }

    public int getFoodAmount(int x, int y) {
        validateBounds(x, y);
        return foodAmounts[toIndex(x, y)];
    }

    public void setFoodAmount(int x, int y, int amount) {
        validateBounds(x, y);
        foodAmounts[toIndex(x, y)] = Math.max(0, amount);
    }

    public boolean isValidPosition(int x, int y) {
        return x >= 0 && x < width && y >= 0 && y < height;
    }

    private void validateBounds(int x, int y) {
        if (!isValidPosition(x, y)) {
            throw new IllegalArgumentException("Position out of bounds: (" + x + ", " + y + ")");
        }
    }

    /**
     * Prepare double buffers for next state computation
     */
    public void prepareNextState() {
        if (nextTiles == null || nextTiles.length != tiles.length) {
            nextTiles = new TileType[tiles.length];
            nextPheromoneStrength = new double[pheromoneStrength.length];
        }

        System.arraycopy(tiles, 0, nextTiles, 0, tiles.length);
        System.arraycopy(pheromoneStrength, 0, nextPheromoneStrength, 0, pheromoneStrength.length);
    }

    /**
     * Swap buffers to apply the next state
     */
    public void swapBuffers() {
        if (nextTiles != null) {
            System.arraycopy(nextTiles, 0, tiles, 0, tiles.length);
            System.arraycopy(nextPheromoneStrength, 0, pheromoneStrength, 0, pheromoneStrength.length);
        }
    }

    /**
     * Creates a deep copy of this world state
     */
    public WorldState copy() {
        WorldState copy = new WorldState(width, height);
        System.arraycopy(this.tiles, 0, copy.tiles, 0, tiles.length);
        System.arraycopy(this.pheromoneStrength, 0, copy.pheromoneStrength, 0, pheromoneStrength.length);
        System.arraycopy(this.foodAmounts, 0, copy.foodAmounts, 0, foodAmounts.length);
        return copy;
    }
}