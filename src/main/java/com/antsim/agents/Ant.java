package com.antsim.agents;

import com.antsim.core.AntPathfinder;
import com.antsim.core.GamePanel;
import com.antsim.environment.Tile;
import com.antsim.ml.TrainedCNNIntegration;
import java.awt.Color;
import java.util.List;
import java.util.Random;

public class Ant {
    public int x, y;
    public boolean carryingFood = false;
    private final AntPathfinder pathfinder;
    private List<int[]> path = null;
    private static int nextTrailID = 1;  // shared across all ants
    private int myTrailID = -1;
    protected Color color = Color.RED;  // Default ant color
    private long stopTime = 0;
    private static final Random random = new Random();

    // CNN behavior classification attributes
    public double lastDX = 0.0;  // X velocity component
    public double lastDY = 0.0;  // Y velocity component
    public double pheromoneStrength = 0.0;  // Pheromone detection strength
    public boolean hasFoodPath = false;  // Has path to food
    public double diggingProgress = 0.0;  // Digging task progress
    public int idleTime = 0;  // Time spent idle
    public double energy = 1.0;  // Energy level (0.0-1.0)

    public Ant(int x, int y, AntPathfinder pathfinder) {
        this.x = x;
        this.y = y;
        this.pathfinder = pathfinder;
    }

    public Color getColor() {
        return carryingFood ? Color.YELLOW : color;
    }

    public long getStopTime() {
        return stopTime;
    }

    public boolean isQueen() {
        return false;
    }

    public void update(Tile[][] world) {
        if (System.currentTimeMillis() < stopTime) {
            return;
        }

        int newX = x, newY = y;

        if (carryingFood) {
            if (path == null || path.isEmpty()) {
                path = pathfinder.findPathToNest(world, x, y);
                if (path == null || path.isEmpty()) {
                    // Path finding failed - drop food and try again later
                    System.out.println("[!] Ant at (" + x + "," + y + ") can't find path to nest, dropping food");
                    carryingFood = false;
                    path = null;
                    return;
                }
            }

            int[] step = path.remove(0);
            newX = step[0];
            newY = step[1];

            Tile current = world[x][y];
            current.pheromoneStrength = 100;
            current.addPheromoneTrailID(myTrailID);

            if (newX == pathfinder.getNestX() && newY == pathfinder.getNestY()) {
                carryingFood = false;
                path = null;

                // Increment food counter only when food is dropped at the nest
                GamePanel.totalFoodCollected++;
                System.out.println("[*] Deposited Food");
            }

        } else {
            // Check if the assigned trail has disappeared
            if (myTrailID != -1) {
                boolean trailStillExists = false;

                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        int checkX = x + dx;
                        int checkY = y + dy;

                        if (isValid(world, checkX, checkY)) {
                            if (world[checkX][checkY].getPheromoneTrailIDs().contains(myTrailID)) {
                                trailStillExists = true;
                                break;
                            }
                        }
                    }
                    if (trailStillExists) break;
                }

                if (!trailStillExists) {
                    myTrailID = -1;  // Trail is gone — allow joining a new one
                }
            }

            if (path == null || path.isEmpty()) {
                path = pathfinder.findTrailToFood(world, x, y, myTrailID);
                if (path == null || path.isEmpty()) {
                    int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                    int[] dir = dirs[random.nextInt(dirs.length)];
                    newX = x + dir[0];
                    newY = y + dir[1];

                    if (isValid(world, newX, newY) && world[newX][newY].type == Tile.Type.DIRT) {
                        GamePanel.totalTilesDug++;
                        world[newX][newY].type = Tile.Type.TUNNEL;

                        if (random.nextDouble() < 0.09) {
                            stopTime = System.currentTimeMillis() + (long) (500 + random.nextDouble() * 2500);
                        }
                    }
                }
            } else {
                int[] step = path.remove(0);
                newX = step[0];
                newY = step[1];
            }
        }

        if (isValid(world, newX, newY)) {
            Tile tile = world[newX][newY];

            if (!carryingFood && tile.type == Tile.Type.FOOD && tile.foodAmount > 0) {
                carryingFood = true;
                System.out.println("[*] Ant at (" + newX + "," + newY + ") picked up food!");

                tile.foodAmount--;

                if (tile.foodAmount <= 0) {
                    tile.type = Tile.Type.TUNNEL;
                }

                if (!tile.getPheromoneTrailIDs().contains(myTrailID)) {
                    if (myTrailID == -1) {
                        myTrailID = nextTrailID++;
                    }
                }

                path = pathfinder.findPathToNest(world, newX, newY);
            }

            if (tile.type == Tile.Type.DIRT) {
                tile.type = Tile.Type.TUNNEL;
            }

            x = newX;
            y = newY;
        }
    }

    public void clearPath() {
        path = null;
    }

    /**
     * Get current behavior classification using trained CNN
     * Returns the classified behavior state for this ant
     */
    public String getCurrentBehavior(int nestX, int nestY) {
        try {
            TrainedCNNIntegration.ClassificationResult result =
                TrainedCNNIntegration.classifyAntBehavior(this, nestX, nestY);
            return result.behaviorName;
        } catch (Exception e) {
            // Fallback to simple behavior classification
            if (carryingFood) return "RETURNING_WITH_FOOD";
            else if (hasFoodPath) return "TRAIL_FOLLOWING";
            else if (idleTime > 10) return "IDLE";
            else return "FORAGING";
        }
    }

    /**
     * Get detailed behavior classification with confidence
     */
    public TrainedCNNIntegration.ClassificationResult getDetailedBehavior(int nestX, int nestY) {
        try {
            return TrainedCNNIntegration.classifyAntBehavior(this, nestX, nestY);
        } catch (Exception e) {
            // Return fallback result
            String behaviorName;
            int behaviorClass;
            if (carryingFood) {
                behaviorName = "RETURNING_WITH_FOOD";
                behaviorClass = 1;
            } else if (hasFoodPath) {
                behaviorName = "TRAIL_FOLLOWING";
                behaviorClass = 3;
            } else if (idleTime > 10) {
                behaviorName = "IDLE";
                behaviorClass = 7;
            } else {
                behaviorName = "FORAGING";
                behaviorClass = 0;
            }

            double[] probs = new double[8];
            probs[behaviorClass] = 0.8;
            for (int i = 0; i < 8; i++) {
                if (i != behaviorClass) probs[i] = 0.1 / 7;
            }

            return new TrainedCNNIntegration.ClassificationResult(
                behaviorName, behaviorClass, 0.8, probs, 1);
        }
    }

    private boolean isValid(Tile[][] world, int x, int y) {
        return x >= 0 && y >= 0 && x < world.length && y < world[0].length;
    }
}
