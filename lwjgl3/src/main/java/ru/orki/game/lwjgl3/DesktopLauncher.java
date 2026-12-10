package ru.orki.game.lwjgl3;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import ru.orki.game.MainGame;

/**
 * Точка входа для запуска игры.
 */
public class DesktopLauncher {
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Gotham: After Dark - Beta");
        int height = Math.min(1200, Lwjgl3ApplicationConfiguration.getDisplayMode().height - 100);
        config.setWindowedMode(height * 3 / 5, height);
        config.useVsync(true);
        config.setForegroundFPS(60);
        
        new Lwjgl3Application(new MainGame(), config);
    }
}
