package com.antsim.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * Simple UI Test for AntSim
 * Basic interface to test compilation and basic functionality
 */
public class SimpleUI extends JFrame {
    private EnhancedGamePanel simulationPanel;

    public SimpleUI() {
        setTitle("AntSim - Simple UI");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // Create simulation panel
        simulationPanel = new EnhancedGamePanel();

        // Create control panel
        JPanel controlPanel = new JPanel();
        controlPanel.setLayout(new FlowLayout());

        JButton playButton = new JButton("Play");
        playButton.addActionListener(e -> {
            simulationPanel.startGameLoop();
        });

        JButton pauseButton = new JButton("Pause");
        pauseButton.addActionListener(e -> {
            simulationPanel.stopGameLoop();
        });

        JButton spawnButton = new JButton("Spawn Ant");
        spawnButton.addActionListener(e -> {
            System.out.println("Spawn ant clicked");
        });

        controlPanel.add(playButton);
        controlPanel.add(pauseButton);
        controlPanel.add(spawnButton);

        // Add components
        add(new JScrollPane(simulationPanel), BorderLayout.CENTER);
        add(controlPanel, BorderLayout.SOUTH);

        // Setup window
        setSize(800, 600);
        setLocationRelativeTo(null);

        // Start simulation when window opens
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowOpened(WindowEvent e) {
                simulationPanel.startGameLoop();
            }

            @Override
            public void windowClosing(WindowEvent e) {
                simulationPanel.stopGameLoop();
            }
        });
    }

    public void showUI() {
        setVisible(true);
    }

    public static void main(String[] args) {
        System.out.println("[SimpleUI] Starting simple AntSim UI");

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.err.println("[ERROR] Failed to set look and feel: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            SimpleUI ui = new SimpleUI();
            ui.showUI();
        });
    }
}
