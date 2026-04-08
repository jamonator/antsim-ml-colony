package com.antsim.model;

/**
 * Interface for environmental dynamics and spatial queries.
 * Provides methods for agents to interact with their environment.
 */
public interface Environment {

    /**
     * Get the tile type at a specific position
     */
    WorldState.TileType getTileType(int x, int y);

    /**
     * Get pheromone strength at a specific position
     */
    double getPheromoneStrength(int x, int y);

    /**
     * Add pheromone at a specific position
     */
    void addPheromone(int x, int y, double amount);

    /**
     * Check if a position is valid and traversable
     */
    boolean isTraversable(int x, int y);

    /**
     * Get the amount of food at a specific position
     */
    int getFoodAmount(int x, int y);

    /**
     * Remove food from a specific position
     */
    int removeFood(int x, int y, int amount);

    /**
     * Get the world dimensions
     */
    int getWidth();
    int getHeight();

    /**
     * Find the nearest position of a specific type
     */
    Position findNearest(int startX, int startY, WorldState.TileType type, double maxDistance);

    /**
     * Simple position class
     */
    class Position {
        public final int x;
        public final int y;

        public Position(int x, int y) {
            this.x = x;
            this.y = y;
        }

        public double distanceTo(Position other) {
            int dx = x - other.x;
            int dy = y - other.y;
            return Math.sqrt(dx * dx + dy * dy);
        }

        @Override
        public String toString() {
            return String.format("(%d,%d)", x, y);
        }
    }
}