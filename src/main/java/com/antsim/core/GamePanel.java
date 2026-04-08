package com.antsim.core;

import com.antsim.agents.Ant;
import com.antsim.agents.QueenAnt;
import com.antsim.agents.NurseAnt;
import com.antsim.agents.Egg;
import com.antsim.environment.Tile;
import com.antsim.environment.Nest;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

public class GamePanel extends JPanel {
    // final int width = 130, height = 510, tileSize = 2;
    // final int width = 70, height = 247, tileSize = 4;

    final int tileSize = 6; // Or whatever you want
    final int totalWidthInPixels = 280;
    final int totalHeightInPixels = 988;
    private int width = totalWidthInPixels / tileSize;
    private int height = totalHeightInPixels / tileSize;

    // Cached colors for rendering optimization
    private static final Color DIRT_COLOR = new Color(80, 60, 40);
    private static final Color TUNNEL_COLOR = Color.LIGHT_GRAY;
    private static final Color FOOD_COLOR = Color.GREEN;
    private static final Color EGG_OUTLINE_COLOR = Color.BLACK;
    private static final Color DEBUG_TEXT_COLOR = Color.WHITE;

    // Pheromone trail color cache
    private final Map<Integer, Color> trailColorCache = new HashMap<>();
    private static final float GOLDEN_ANGLE = 137.508f;

    // Debug info JLabel for optimized text rendering
    private final JLabel debugLabel;
    private int lastFoodCollected = -1;
    private int lastAntCount = -1;
    private int lastEggCount = -1;
    private int lastTilesDug = -1;

    // Resize debouncing to prevent performance issues
    private long lastResizeTime = 0;
    private static final long RESIZE_DEBOUNCE_MS = 100; // Debounce resize operations

    // Store the TRUE original nest position that never changes
    private final int originalNestX;
    private final int originalNestY;

    private Tile[][] world = new Tile[width][height];
    public static List<Ant> antsList;  // List to store ants
    final AntPathfinder pathfinder = new AntPathfinder(width / 2, height / 2);
    private boolean queenCreated = false; // Flag to ensure only one queen is created
    public static int totalFoodCollected = 0;  // Food collected counter
    public static List<Egg> eggsList = new ArrayList<>();
    private List<Point> nurseryTiles;
    private Nest nest;
    public static int totalTilesDug = 0;

    public GamePanel() {
        // Store the TRUE original nest position before anything changes
        originalNestX = width / 2;
        originalNestY = height / 2;

        setLayout(null);  // Use null layout for absolute positioning
        setPreferredSize(new Dimension(width * tileSize, height * tileSize));
        setBackground(Color.BLACK);

        // Create and add debug label for optimized text rendering
        debugLabel = new JLabel();
        debugLabel.setForeground(DEBUG_TEXT_COLOR);
        debugLabel.setBounds(10, 10, 200, 50);
        add(debugLabel);

        // Add component listener for dynamic resizing
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                handleResize();
            }
        });

        nest = new Nest(45, 255, 90, 510); // Or wherever your nest center is
        nurseryTiles = nest.getNurseryArea(5);
        antsList = new ArrayList<>();  // Initialize ants list
        eggsList = new ArrayList<>();  // Initialize eggs list

        // Initialize tiles
        System.out.println("[+] Initialize tiles");
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                world[x][y] = new Tile(Tile.Type.DIRT);
            }
        }

        // Nest center
        world[width / 2][height / 2].type = Tile.Type.TUNNEL;

        // Spawn food
        System.out.println("[+] Spawning Food");
        for (int i = 0; i < 45; i++) {
            int fx = (int)(Math.random() * width);
            int fy = (int)(Math.random() * height);
            world[fx][fy].type = Tile.Type.FOOD;
        }

        // Spawn ants
        System.out.println("[+] Spawning Ants");
        for (int i = 0; i < 10; i++) {
            System.out.println("[*] Spawning Ant: " + i);
            antsList.add(new Ant(width / 2, height / 2, pathfinder));
        }

        // Create the nest around the queen's center (width, height, nest size)
        Nest nest = new Nest(width / 2, height / 2, 20, 20); // Adjust size if needed

        // Queen Ant (Ensure only one queen is added)
        if (!queenCreated) {
            QueenAnt queen = new QueenAnt(width / 2, height / 2, pathfinder, nest);  // Pass the nest
            antsList.add(queen);
            queenCreated = true;  // Set flag to true after queen is created
        }

        // NurseAnts
        // for (int i = 0; i < 5; i++) { // Spawn 10 NurseAnts (adjust as needed)
        //     antsList.add(new NurseAnt(width / 2, height / 2, pathfinder, nest, this));
        // }

        // Main game loop
        System.out.println("[+] Starting main Sim loop!");
        new javax.swing.Timer(50, e -> {
            try {
                for (Tile[] row : world) {
                    for (Tile tile : row) {
                        tile.decayTrail();
                    }
                }

                for (Ant ant : antsList) {
                    ant.update(world);

                    // CNN behavior classification
                    try {
                        String behavior = ant.getCurrentBehavior(width / 2, height / 2);
                        // Store behavior for statistics/display (optional)
                        if (Math.random() < 0.01) { // Log 1% of classifications to avoid spam
                            System.out.println("[CNN] Ant at (" + ant.x + "," + ant.y + "): " + behavior);
                        }
                    } catch (Exception ex) {
                        // CNN classification failed, continue simulation
                    }
                }

            // Update eggs
            List<Egg> hatchedEggs = new ArrayList<>();
            for (Egg egg : eggsList) {
                if (egg.isReadyToHatch()) {
                    System.out.println("[*] Egg hatched");
                    antsList.add(new Ant(egg.getX(), egg.getY(), pathfinder));
                    hatchedEggs.add(egg);
                }
            }
            eggsList.removeAll(hatchedEggs);

            // Update debug label only when values change
            updateDebugLabel();

            repaint();
            } catch (Exception ex) {
                System.err.println("[ERROR] Update loop error: " + ex.getMessage());
                ex.printStackTrace();
            }
        }).start();
    }

    public void spawnAnt(Ant ant) {
        antsList.add(ant);  // Add a new ant to the list
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        // Get current world dimensions for rendering
        int currentWidth = world.length;
        int currentHeight = world[0].length;

        // Always render the world - the dirty system was too complex
        for (int x = 0; x < currentWidth; x++) {
            for (int y = 0; y < currentHeight; y++) {
                Tile tile = world[x][y];

                // Draw base tile using cached colors
                if (tile.type == Tile.Type.DIRT) g.setColor(DIRT_COLOR);
                else if (tile.type == Tile.Type.TUNNEL) g.setColor(TUNNEL_COLOR);
                else if (tile.type == Tile.Type.FOOD) g.setColor(FOOD_COLOR);

                g.fillRect(x * tileSize, y * tileSize, tileSize, tileSize);

                // Pheromone trail overlay
                if (tile.pheromoneStrength > 0) {
                    int alpha = Math.min(255, (int)(tile.pheromoneStrength * 2));
                    Set<Integer> trailIDs = tile.getPheromoneTrailIDs();
                    for (int trailID : trailIDs) {
                        Color trailColor = getTrailColor(trailID, alpha);
                        g.setColor(trailColor);
                        g.fillRect(x * tileSize, y * tileSize, tileSize, tileSize);
                    }
                }
            }
        }

        // Draw eggs with black outline
        for (Egg egg : eggsList) {
            int drawX = egg.getX() * tileSize;
            int drawY = egg.getY() * tileSize;

            // Fill the egg
            g.setColor(egg.getColor());
            g.fillRect(drawX, drawY, tileSize, tileSize);

            // Draw the black outline
            g.setColor(EGG_OUTLINE_COLOR);
            g.drawRect(drawX, drawY, tileSize, tileSize);
        }

        // Draw ants (always draw last to ensure they're on top)
        for (Ant ant : antsList) {
            // Make sure ant is within current world bounds before drawing
            if (ant.x >= 0 && ant.y >= 0 && ant.x < currentWidth && ant.y < currentHeight) {
                if (ant.isQueen()) {
                    QueenAnt queen = (QueenAnt) ant;
                    QueenAnt.Direction dir = queen.getFacingDirection();

                    // Draw queen with a border for better visibility
                    int drawX = queen.x * tileSize;
                    int drawY = queen.y * tileSize;

                    int w = QueenAnt.WIDTH * tileSize;
                    int h = QueenAnt.HEIGHT * tileSize;

                    // Draw border
                    g.setColor(Color.WHITE);
                    switch (dir) {
                        case UP -> g.fillRect(drawX + w / 4 - 1, drawY - 1, w / 2 + 2, h + 2);
                        case DOWN -> g.fillRect(drawX + w / 4 - 1, drawY + h / 2 - 1, w / 2 + 2, h + 2);
                        case LEFT -> g.fillRect(drawX - 1, drawY + h / 4 - 1, w + 2, h / 2 + 2);
                        case RIGHT -> g.fillRect(drawX + w / 2 - 1, drawY + h / 4 - 1, w + 2, h / 2 + 2);
                    }

                    // Draw queen body
                    g.setColor(Color.BLACK);
                    switch (dir) {
                        case UP -> g.fillRect(drawX + w / 4, drawY, w / 2, h);
                        case DOWN -> g.fillRect(drawX + w / 4, drawY + h / 2, w / 2, h);
                        case LEFT -> g.fillRect(drawX, drawY + h / 4, w, h / 2);
                        case RIGHT -> g.fillRect(drawX + w / 2, drawY + h / 4, w, h / 2);
                    }
                } else {
                    // Draw worker ants with better visibility
                    int drawX = ant.x * tileSize;
                    int drawY = ant.y * tileSize;

                    // Draw a small border for better visibility
                    g.setColor(Color.WHITE);
                    g.fillRect(drawX, drawY, tileSize, tileSize);

                    // Draw the ant
                    g.setColor(ant.getColor());
                    g.fillRect(drawX + 1, drawY + 1, tileSize - 2, tileSize - 2);
                }
            }
        }
    }


    public List<Point> getNurseryTiles() {
        return nurseryTiles;
    }

    public boolean tileHasEgg(int x, int y) {
        for (Egg egg : eggsList) {
            if (egg.getX() == x && egg.getY() == y) {
                return true;
            }
        }
        return false;
    }

    private void updateDebugLabel() {
        int currentAnts = antsList.size();
        int currentEggs = eggsList.size();

        // Debug: Check ant positions periodically
        if (currentAnts != lastAntCount) {
            System.out.println("[DEBUG] Ant count changed from " + lastAntCount + " to " + currentAnts);
            if (currentAnts < lastAntCount && currentAnts < 11) { // Should have at least 11 ants (10 + queen)
                System.out.println("[WARNING] Ant count seems low! Current ants: " + currentAnts);
                for (int i = 0; i < Math.min(5, antsList.size()); i++) {
                    Ant ant = antsList.get(i);
                    System.out.println("  Ant " + i + " at (" + ant.x + "," + ant.y + ")");
                }
            }
        }

        // Only update the label text when values actually change
        if (totalFoodCollected != lastFoodCollected ||
            currentAnts != lastAntCount ||
            currentEggs != lastEggCount ||
            totalTilesDug != lastTilesDug) {

            String debugText = String.format(
                "<html>Food collected: %d<br>Ants: %d<br>Eggs: %d<br>Tiles dug: %d<br>World: %dx%d</html>",
                totalFoodCollected, currentAnts, currentEggs, totalTilesDug, width, height
            );
            debugLabel.setText(debugText);

            lastFoodCollected = totalFoodCollected;
            lastAntCount = currentAnts;
            lastEggCount = currentEggs;
            lastTilesDug = totalTilesDug;
        }
    }

    private Color getTrailColor(int trailID, int alpha) {
        // Check cache first
        if (trailColorCache.containsKey(trailID)) {
            Color baseColor = trailColorCache.get(trailID);
            return new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha);
        }

        // Generate new color using golden angle spacing
        float hue = (trailID * GOLDEN_ANGLE) % 360;
        float saturation = 0.85f;
        float brightness = 0.95f;

        Color baseColor = Color.getHSBColor(hue / 360f, saturation, brightness);
        trailColorCache.put(trailID, baseColor);

        return new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), alpha);
    }

    private void handleResize() {
        // Debounce rapid resize operations
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastResizeTime < RESIZE_DEBOUNCE_MS) {
            return; // Skip this resize if too soon after the last one
        }
        lastResizeTime = currentTime;

        try {
            // Calculate new dimensions based on current panel size
            Dimension panelSize = getSize();
            int newWidth = Math.max(10, panelSize.width / tileSize);
            int newHeight = Math.max(10, panelSize.height / tileSize);

        // Only resize if dimensions actually changed
        if (newWidth == width && newHeight == height) {
            return;
        }

        System.out.println("[*] Resizing world from " + width + "x" + height + " to " + newWidth + "x" + newHeight);

        // Use the TRUE original nest position that never changes
        // Don't recalculate it - it stays constant throughout the simulation

        // Create new world array
        Tile[][] newWorld = new Tile[newWidth][newHeight];

        // Copy existing tiles and create new ones
        for (int x = 0; x < newWidth; x++) {
            for (int y = 0; y < newHeight; y++) {
                if (x < width && y < height) {
                    // Copy existing tile
                    newWorld[x][y] = world[x][y];
                } else {
                    // Create new tile
                    newWorld[x][y] = new Tile(Tile.Type.DIRT);
                }
            }
        }

        // Update ants that are outside the new bounds
        for (Ant ant : antsList) {
            // Clear all cached paths since world dimensions changed
            ant.clearPath();

            // If ant is carrying food, make sure it can still find a path back
            // Force it to drop food if it's in a problematic position
            if (ant.x >= 0 && ant.y >= 0 && ant.x < newWidth && ant.y < newHeight) {
                // Ensure ant is on a tunnel tile so it can move
                newWorld[ant.x][ant.y].type = Tile.Type.TUNNEL;
            }

            if (ant.x >= newWidth || ant.y >= newHeight) {
                // Push ant to the nearest valid position
                int newX = Math.min(ant.x, newWidth - 1);
                int newY = Math.min(ant.y, newHeight - 1);

                // If the ant is completely outside, move it to the ORIGINAL nest position
                if (newX < 0) newX = originalNestX;
                if (newY < 0) newY = originalNestY;

                System.out.println("[*] Moving ant from (" + ant.x + "," + ant.y + ") to (" + newX + "," + newY + ")");
                ant.x = newX;
                ant.y = newY;

                // Ensure the new position is a tunnel
                newWorld[newX][newY].type = Tile.Type.TUNNEL;
            } else {
                // Even if ant is in bounds, make sure its position is still valid
                // (This prevents ants from being lost during array operations)
                if (ant.x >= 0 && ant.y >= 0 && ant.x < newWidth && ant.y < newHeight) {
                    // Ant is in valid position, ensure the tile is a tunnel
                    newWorld[ant.x][ant.y].type = Tile.Type.TUNNEL;
                }
            }
        }

        // Update eggs that are outside the new bounds
        for (Egg egg : eggsList) {
            if (egg.getX() >= newWidth || egg.getY() >= newHeight) {
                // Push egg to the nearest valid position
                int newX = Math.min(egg.getX(), newWidth - 1);
                int newY = Math.min(egg.getY(), newHeight - 1);

                // If the egg is completely outside, move it to the ORIGINAL nest position
                if (newX < 0) newX = originalNestX;
                if (newY < 0) newY = originalNestY;

                System.out.println("[*] Moving egg from (" + egg.getX() + "," + egg.getY() + ") to (" + newX + "," + newY + ")");
                egg.setPosition(newX, newY);

                // Ensure the new position is a tunnel
                newWorld[newX][newY].type = Tile.Type.TUNNEL;
            }
        }

        // Update world reference and dimensions
        world = newWorld;
        width = newWidth;
        height = newHeight;

        // CRITICAL: Keep pathfinder pointing to the TRUE ORIGINAL nest position
        // This never changes, no matter how many times the world is resized
        pathfinder.updateDimensions(originalNestX, originalNestY);

        if (nest != null) {
            nest.updateCenter(originalNestX, originalNestY);
        }

        // Ensure the TRUE ORIGINAL nest position is still a tunnel
        // (If it's outside the new bounds, we'll handle that next)
        if (originalNestX >= 0 && originalNestY >= 0 && originalNestX < width && originalNestY < height) {
            world[originalNestX][originalNestY].type = Tile.Type.TUNNEL;
        } else {
            // The original nest position is outside the new bounds - this shouldn't happen
            // with normal resizing, but we need to handle it
            System.out.println("[!] WARNING: Original nest position (" + originalNestX + "," + originalNestY +
                             ") is outside new world bounds " + newWidth + "x" + newHeight);
        }

        // Update preferred size to match new dimensions
        setPreferredSize(new Dimension(width * tileSize, height * tileSize));

        // Force a repaint to ensure ants are visible after resize
        SwingUtilities.invokeLater(() -> {
            repaint();
            // Also update the parent frame to ensure proper layout
            if (getParent() != null) {
                getParent().validate();
            }
        });

        System.out.println("[+] Resize complete - Nest stays at (" + originalNestX + "," + originalNestY + "), Ants: " + antsList.size());
        } catch (Exception e) {
            System.err.println("[ERROR] Resize failed: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
