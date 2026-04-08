package com.antsim.core;

import javax.swing.*;
import java.awt.Dimension;

public class AntSimulator {
    public static void main(String[] args) {
        JFrame frame = new JFrame("Ant Simulator with Pheromones");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        GamePanel gamePanel = new GamePanel();
        frame.add(gamePanel);
        frame.pack();

        // Make the frame resizable
        frame.setResizable(true);

        // Set minimum size to prevent too small windows
        frame.setMinimumSize(new Dimension(200, 200));

        frame.setVisible(true);
    }
} 


