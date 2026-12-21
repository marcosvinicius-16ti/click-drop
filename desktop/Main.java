package desktop;

import core.engine.GameEngine;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        GameEngine engine = new GameEngine();
        SwingUtilities.invokeLater(() -> {
            SwingGame game = new SwingGame(engine);
            game.start();
        });
    }
}
