import javax.swing.*;
import java.awt.*;

/**
 * GuardAntSimulator - Enhanced Ant Simulator with Guard Integration
 *
 * This version adds guard ants to your existing AntSim while maintaining
 * full compatibility with the current Tile[][] world system.
 */
public class GuardAntSimulator {
    public static void main(String[] args) {
        JFrame frame = new JFrame("Ant Simulator with Guard Protection");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        // Create enhanced game panel with guard support
        GuardGamePanel gamePanel = new GuardGamePanel();
        frame.add(gamePanel);
        frame.pack();

        // Make the frame resizable
        frame.setResizable(true);
        frame.setMinimumSize(new Dimension(200, 200));
        frame.setVisible(true);

        // Display simulation info
        System.out.println("🐜 Ant Simulator with Guard Protection");
        System.out.println("=======================================");
        System.out.println("Guards are now protecting your colony!");
        System.out.println("Watch for:");
        System.out.println("🔵 Blue ants = Guards patrolling");
        System.out.println("🔴 Red ants = Worker ants");
        System.out.println("🟡 Yellow ants = Workers carrying food");
    }
}