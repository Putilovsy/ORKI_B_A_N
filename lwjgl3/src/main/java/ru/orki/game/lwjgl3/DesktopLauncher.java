// Пакет lwjgl3 содержит точку запуска настольной версии игры.
package ru.orki.game.lwjgl3;

// Lwjgl3Application создаёт окно, запускает цикл обработки кадров и вызывает методы игры.
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
// Lwjgl3ApplicationConfiguration хранит параметры окна и темпа обновления кадров.
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
// MainGame находится в общем модуле core и содержит само приложение.
import ru.orki.game.MainGame;

// DesktopLauncher связывает общий код игры с настольным запуском.
/**
 * Точка входа для запуска игры.
 */
public class DesktopLauncher {
    // Java начинает выполнение с метода main. Параметр args содержит аргументы командной строки, которые здесь не используются.
    public static void main(String[] args) {
        // Создаём объект настроек перед запуском настольного приложения.
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        // Устанавливаем текст в заголовке окна.
        config.setTitle("Gotham: After Dark - Alpha");
        // Задаём начальный размер окна 720 × 1200 пикселей с теми же пропорциями, что у игрового поля.
        config.setWindowedMode(720, 1200);
        // Включаем вертикальную синхронизацию, чтобы вывод кадров синхронизировался с обновлением монитора.
        config.useVsync(true);
        // Задаём ограничение в 30 кадров в секунду для окна на переднем плане.
        config.setForegroundFPS(30);
        
        // Передаём экземпляр игры и настройки в LWJGL3. Этот вызов запускает окно и игровой цикл libGDX.
        new Lwjgl3Application(new MainGame(), config);
    // После выхода из цикла настольного приложения работа main завершается.
    }
// Закрываем класс настольного запуска.
}
