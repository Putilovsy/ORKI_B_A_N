// Главный класс находится в корневом пакете игры.
package ru.orki.game;

// Game реализует жизненный цикл приложения libGDX и передаёт вызовы активному экрану.
import com.badlogic.gdx.Game;
// BitmapFont рисует текст с помощью заранее подготовленных изображений символов.
import com.badlogic.gdx.graphics.g2d.BitmapFont;
// GlyphLayout измеряет строки, чтобы экраны могли размещать текст по центру.
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
// SpriteBatch группирует отрисовку текста и других текстур.
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
// ShapeRenderer рисует фигуры, из которых собраны экран меню и игровое поле.
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
// FitViewport вписывает игровое поле в окно с сохранением пропорций.
import com.badlogic.gdx.utils.viewport.FitViewport;
// Из GameRun берём общие виртуальные ширину и высоту игрового поля.
import ru.orki.game.systems.GameRun;
// MainMenuScreen — первый экран приложения.
import ru.orki.game.screens.MainMenuScreen;

// MainGame создаёт общие графические объекты и даёт доступ к ним обоим экранам.
/**
 * Главный класс приложения Gotham: After Dark.
 * Наследует com.badlogic.gdx.Game для поддержки переключения экранов (Screen).
 * Хранит общие рендереры (ShapeRenderer, SpriteBatch, BitmapFont).
 */
public class MainGame extends Game {

    // Инструмент рисования геометрии, например прямоугольников, кругов и контуров.
    private ShapeRenderer shapeRenderer;
    // Пакет рисования текстур, которым экраны пользуются для вывода текста.
    private SpriteBatch batch;
    // Общий растровый шрифт меню и панели заезда.
    private BitmapFont font;
    // Переиспользуемый объект для измерения текста без создания нового измерителя на каждую надпись.
    private GlyphLayout glyphLayout;
    // Храним общий viewport, чтобы рисование и обработка мыши использовали одну систему координат.
    private FitViewport viewport;

    // Компилятор проверяет, что create переопределяет метод жизненного цикла libGDX.
    @Override
    // libGDX вызывает create при запуске, когда графические ресурсы уже можно создавать.
    public void create() {
        // Задаём виртуальное поле 480 × 800. При другом соотношении сторон окна viewport оставит свободные поля по краям.
        viewport = new FitViewport(GameRun.WIDTH, GameRun.HEIGHT);
        // Создаём ресурс рисования фигур после запуска графического контекста.
        shapeRenderer = new ShapeRenderer();
        // Создаём SpriteBatch для рисования текста через шрифт.
        batch = new SpriteBatch();
        // Создаём растровый шрифт по умолчанию, который поставляется с libGDX.
        font = new BitmapFont(); // Встроенный шрифт LibGDX Arial
        // Создаём общий измеритель для расчёта ширины и высоты надписей.
        glyphLayout = new GlyphLayout();

        // Запуск с экрана главного меню
        // Передаём this, чтобы меню смогло получить только что созданные ресурсы и впоследствии открыть игру.
        setScreen(new MainMenuScreen(this));
    // К концу create общие ресурсы готовы и первый экран назначен.
    }

    // Предоставляем экранам доступ к общему инструменту рисования фигур.
    public ShapeRenderer getShapeRenderer() {
        // Возвращаем созданный в create ShapeRenderer.
        return shapeRenderer;
    // Завершаем выдачу инструмента рисования фигур.
    }

    // Предоставляем доступ к общему пакету рисования текстур.
    public SpriteBatch getBatch() {
        // Возвращаем созданный в create SpriteBatch.
        return batch;
    // Завершаем выдачу пакета рисования текстур.
    }

    // Предоставляем доступ к общему шрифту.
    public BitmapFont getFont() {
        // Возвращаем созданный в create BitmapFont.
        return font;
    // Завершаем выдачу шрифта.
    }

    // Предоставляем доступ к общему измерителю строк.
    public GlyphLayout getGlyphLayout() {
        // Возвращаем созданный в create GlyphLayout.
        return glyphLayout;
    // Завершаем выдачу измерителя строк.
    }

    // Предоставляем доступ к viewport для перевода координат мыши.
    public FitViewport getViewport() {
        // Возвращаем viewport, которым пользуется весь проект.
        return viewport;
    // Завершаем выдачу viewport.
    }

    // Компилятор проверяет, что resize переопределяет метод Game с такими параметрами.
    @Override
    // При изменении размера libGDX передаёт новые ширину и высоту окна в пикселях области рисования.
    public void resize(int width, int height) {
        // Пересчитываем размеры viewport, а true помещает камеру в центр виртуального поля.
        viewport.update(width, height, true);
        // Передаём общую матрицу камеры в SpriteBatch, чтобы текст использовал координаты игрового поля.
        batch.setProjectionMatrix(viewport.getCamera().combined);
        // Передаём ту же матрицу в ShapeRenderer, чтобы фигуры совпадали с текстом по масштабу и положению.
        shapeRenderer.setProjectionMatrix(viewport.getCamera().combined);
        // Вызываем Game.resize, чтобы текущий экран тоже получил событие изменения размеров.
        super.resize(width, height);
    // Завершаем обработку изменения размеров.
    }

    // Компилятор проверяет, что dispose переопределяет метод Game.
    @Override
    // При завершении приложения освобождаем ресурсы, созданные самим MainGame.
    public void dispose() {
        // Базовый Game скрывает текущий экран через его hide().
        super.dispose();
        // Проверяем, был ли ShapeRenderer создан, прежде чем вызвать его освобождение.
        if (shapeRenderer != null) {
            // Освобождаем графические ресурсы для рисования геометрии.
            shapeRenderer.dispose();
        // Завершаем освобождение ShapeRenderer.
        }
        // Проверяем наличие SpriteBatch.
        if (batch != null) {
            // Освобождаем графические ресурсы SpriteBatch.
            batch.dispose();
        // Завершаем освобождение SpriteBatch.
        }
        // Проверяем наличие BitmapFont.
        if (font != null) {
            // Освобождаем внутренние ресурсы шрифта, включая принадлежащую ему текстуру.
            font.dispose();
        // Завершаем освобождение шрифта.
        }
    // Завершаем очистку основных графических ресурсов приложения.
    }
// Закрываем главный класс игры.
}
