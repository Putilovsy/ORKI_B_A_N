// Пакет screens объединяет экраны, между которыми переключается приложение.
package ru.orki.game.screens;

// Через Gdx получаем доступ к клавиатуре, мыши и команде выхода.
import com.badlogic.gdx.Gdx;
// Input содержит коды клавиш и кнопок мыши.
import com.badlogic.gdx.Input;
// Screen задаёт методы жизненного цикла экрана, вызываемые libGDX.
import com.badlogic.gdx.Screen;
// Color содержит готовые цвета для кнопок, рамок и текста.
import com.badlogic.gdx.graphics.Color;
// BitmapFont рисует надписи растровым шрифтом.
import com.badlogic.gdx.graphics.g2d.BitmapFont;
// GlyphLayout измеряет ширину и высоту текста в текущем масштабе шрифта.
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
// SpriteBatch собирает отрисовку текста в один проход.
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
// ShapeRenderer рисует фон, кнопки, обводки и иконки из простых фигур.
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
// Vector2 хранит координаты X и Y курсора в одном объекте.
import com.badlogic.gdx.math.Vector2;
// Из GameRun берём общую высоту виртуального поля.
import ru.orki.game.systems.GameRun;
// ScreenUtils очищает изображение предыдущего кадра.
import com.badlogic.gdx.utils.ScreenUtils;
// MainGame предоставляет общие ресурсы и переключает экраны.
import ru.orki.game.MainGame;

// Экран меню реализует Screen напрямую, поэтому ниже присутствуют все обязательные методы интерфейса.
/**
 * Простейший экран главного меню с двумя кнопками:
 * 1. PLAY (Играть) -> переход в GameScreen
 * 2. EXIT (Выход) -> закрытие приложения
 * поддерживает клики мыши (с подсветкой при наведении) и быстрые клавиши (Enter/Esc/1/2).
 */
public class MainMenuScreen implements Screen {

    // Храним ссылку на игру для получения ресурсов и перехода к заезду.
    private final MainGame game;
    // Используем общий инструмент рисования геометрии.
    private final ShapeRenderer shapeRenderer;
    // Используем общий пакет рисования текста.
    private final SpriteBatch batch;
    // Используем шрифт, созданный в MainGame.
    private final BitmapFont font;
    // Переиспользуем измеритель текста при размещении каждой надписи.
    private final GlyphLayout layout;
    // Переиспользуем один вектор курсора. Каждый кадр записывает в него свежие координаты.
    private final Vector2 mouse = new Vector2();

    // Параметры геометрии кнопок
    // Ширина каждой кнопки равна 220 игровым пикселям.
    private static final float BTN_WIDTH = 220f;
    // Высота каждой кнопки равна 52 игровым пикселям.
    private static final float BTN_HEIGHT = 52f;
    // X левой стороны обеих кнопок рассчитывается в конструкторе.
    private final float btnX;
    // Координата нижней грани кнопки PLAY.
    private final float playBtnY = 440f;
    // Координата нижней грани кнопки EXIT. Она находится ниже кнопки PLAY.
    private final float exitBtnY = 350f;

    // Конструктор получает ссылку на уже запущенное приложение и подготавливает экран.
    public MainMenuScreen(MainGame game) {
        // Запоминаем ссылку, чтобы позже переключить экран или получить viewport.
        this.game = game;
        // Берём ShapeRenderer, которым владеет MainGame.
        this.shapeRenderer = game.getShapeRenderer();
        // Берём SpriteBatch для рисования всех надписей.
        this.batch = game.getBatch();
        // Берём общий BitmapFont.
        this.font = game.getFont();
        // Берём общий GlyphLayout для измерения строк.
        this.layout = game.getGlyphLayout();
        // От ширины поля 480 отнимаем ширину кнопки и делим остаток пополам, чтобы оставить равные поля по бокам.
        this.btnX = (480f - BTN_WIDTH) / 2f;
    // Завершаем подготовку меню.
    }

    // Компилятор проверяет, что show реализует метод интерфейса Screen.
    @Override
    // libGDX вызывает show при открытии меню. Подготовка здесь уже сделана в конструкторе.
    public void show() {
    // Завершаем пустой обработчик показа.
    }

    // Компилятор проверяет сигнатуру метода render из Screen.
    @Override
    // libGDX вызывает render каждый кадр. Меню использует текущий ввод и рисует статичные элементы, поэтому delta здесь не читается.
    public void render(float delta) {
        // Переводим координаты окна в игровое поле 480 × 800.
        // Записываем пиксельные координаты мыши и изменяем вектор через unproject. Преобразование учитывает масштаб, поля по краям и направление оси Y.
        game.getViewport().unproject(mouse.set(Gdx.input.getX(), Gdx.input.getY()));
        // Читаем преобразованную горизонтальную координату курсора.
        float mouseX = mouse.x;
        // Читаем преобразованную вертикальную координату курсора.
        float mouseY = mouse.y;

        // Сначала проверяем, находится ли X между левым и правым краями кнопки PLAY включительно.
        boolean playHovered = mouseX >= btnX && mouseX <= btnX + BTN_WIDTH &&
                              // Одновременно проверяем Y между нижним и верхним краями той же кнопки.
                              mouseY >= playBtnY && mouseY <= playBtnY + BTN_HEIGHT;

        // Проверяем тот же горизонтальный диапазон для кнопки EXIT.
        boolean exitHovered = mouseX >= btnX && mouseX <= btnX + BTN_WIDTH &&
                              // Для EXIT берём собственное положение по вертикали и общую высоту кнопок.
                              mouseY >= exitBtnY && mouseY <= exitBtnY + BTN_HEIGHT;

        // Обработка клика мыши и клавиатуры
        // Клик по PLAY засчитывается, если курсор находится над ней и левую кнопку нажали в этом кадре.
        if ((playHovered && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) ||
            // Нажатие Enter также запускает заезд при любом положении мыши.
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER) ||
            // Нажатие пробела также запускает заезд.
            Gdx.input.isKeyJustPressed(Input.Keys.SPACE) ||
            // Клавиша 1 — ещё один способ запустить заезд. Достаточно любого условия, соединённого через ||.
            Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            // Создаём игровой экран и делаем его текущим.
            game.setScreen(new GameScreen(game));
            // Завершаем кадр меню сразу после переключения экрана.
            return;
        // Если PLAY не выбрана, переходим к проверке выхода.
        }

        // Клик по EXIT засчитывается, если курсор находится над ней и левую кнопку нажали в этом кадре.
        if ((exitHovered && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) ||
            // Escape тоже запрашивает выход из меню.
            Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            // Клавиша 2 — ещё один способ запросить выход.
            Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            // Сообщаем libGDX, что приложение нужно закрыть.
            Gdx.app.exit();
            // Выходим из render без дальнейшей отрисовки меню.
            return;
        // Продолжаем рисование только если в этом кадре остались в меню.
        }

        // 1. Очистка экрана (темный фон ночного Готэма)
        // Заливаем фон тёмным цветом. Значения задают красный, зелёный, синий и непрозрачность от 0 до 1.
        ScreenUtils.clear(0.08f, 0.09f, 0.12f, 1.0f);

        // 2. Фоновая дорога для сохранения атмосферы
        // Указываем X левого края декоративной дороги.
        float roadLeft = 60f;
        // Указываем X правого края декоративной дороги.
        float roadRight = 420f;
        // Начинаем рисовать сплошные фигуры, начиная с фона.
        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled);
        // Выбираем цвет асфальта чуть светлее фона окна.
        shapeRenderer.setColor(0.12f, 0.13f, 0.17f, 1.0f);
        // Рисуем асфальт от X = 60 до X = 420, от нуля до полной высоты поля.
        shapeRenderer.rect(roadLeft, 0, roadRight - roadLeft, GameRun.HEIGHT);

        // Выбираем оттенок для двух кромок дороги.
        shapeRenderer.setColor(0.22f, 0.25f, 0.32f, 1.0f);
        // Рисуем полосу шириной 4 пикселя сразу слева от асфальта.
        shapeRenderer.rect(roadLeft - 4f, 0, 4f, GameRun.HEIGHT);
        // Рисуем такую же полосу сразу справа от асфальта.
        shapeRenderer.rect(roadRight, 0, 4f, GameRun.HEIGHT);

        // 3. Заливка кнопок
        // Кнопка PLAY (с подсветкой при наведении)
        // Если курсор находится над PLAY, выбираем подсветку.
        if (playHovered) {
            // Устанавливаем яркий голубой цвет заливки выделенной кнопки.
            shapeRenderer.setColor(0.0f, 0.55f, 0.8f, 1.0f);
        // При курсоре вне PLAY используем обычную заливку.
        } else {
            // Ставим тёмный цвет обычного состояния кнопки.
            shapeRenderer.setColor(0.16f, 0.19f, 0.26f, 1.0f);
        // Цвет для PLAY выбран и применяется к следующему прямоугольнику.
        }
        // Рисуем фон PLAY по её координатам и общим размерам кнопок.
        shapeRenderer.rect(btnX, playBtnY, BTN_WIDTH, BTN_HEIGHT);

        // Иконка треугольника (Play)
        // Устанавливаем белый цвет значка запуска.
        shapeRenderer.setColor(Color.WHITE);
        // Начинаем вызов triangle, который получает координаты трёх вершин.
        shapeRenderer.triangle(
            // Ставим нижнюю левую вершину на 28 пикселей правее и 16 выше нижнего левого угла кнопки.
            btnX + 28f, playBtnY + 16f,
            // Ставим верхнюю левую вершину на той же координате X и в 16 пикселях от верхнего края кнопки.
            btnX + 28f, playBtnY + BTN_HEIGHT - 16f,
            // Ставим правую вершину дальше по X и посередине кнопки по Y, чтобы треугольник указывал вправо.
            btnX + 44f, playBtnY + BTN_HEIGHT / 2f
        // Завершаем передачу трёх вершин и рисуем значок.
        );

        // Кнопка EXIT (с подсветкой при наведении)
        // Если курсор находится над EXIT, выбираем подсветку выхода.
        if (exitHovered) {
            // Ставим красный цвет заливки выделенной кнопки.
            shapeRenderer.setColor(0.75f, 0.2f, 0.2f, 1.0f);
        // При курсоре вне EXIT используем обычную заливку.
        } else {
            // Выбираем тот же тёмный цвет, что и у обычной кнопки PLAY.
            shapeRenderer.setColor(0.16f, 0.19f, 0.26f, 1.0f);
        // Цвет EXIT выбран и применяется к следующему прямоугольнику.
        }
        // Рисуем заливку EXIT на её высоте.
        shapeRenderer.rect(btnX, exitBtnY, BTN_WIDTH, BTN_HEIGHT);

        // Иконка квадрата (Stop/Exit)
        // Возвращаем белый цвет для значка остановки.
        shapeRenderer.setColor(Color.WHITE);
        // Рисуем квадрат 16 × 16, отступив на 28 пикселей слева и 18 снизу внутри EXIT.
        shapeRenderer.rect(btnX + 28f, exitBtnY + 18f, 16f, 16f);

        // Завершаем проход сплошных фигур перед переключением на контуры.
        shapeRenderer.end();

        // 4. Обводка кнопок
        // Начинаем проход контуров. ShapeType.Line заставляет rect рисовать только границы.
        shapeRenderer.begin(ShapeRenderer.ShapeType.Line);
        // Выбираем голубой контур при наведении на PLAY, иначе серый.
        shapeRenderer.setColor(playHovered ? Color.CYAN : Color.GRAY);
        // Рисуем рамку точно по границам заливки PLAY.
        shapeRenderer.rect(btnX, playBtnY, BTN_WIDTH, BTN_HEIGHT);

        // Выбираем красный контур при наведении на EXIT, иначе серый.
        shapeRenderer.setColor(exitHovered ? Color.RED : Color.GRAY);
        // Рисуем рамку точно по границам заливки EXIT.
        shapeRenderer.rect(btnX, exitBtnY, BTN_WIDTH, BTN_HEIGHT);
        // Завершаем проход контуров перед текстом.
        shapeRenderer.end();

        // 5. Отрисовка текста
        // Открываем SpriteBatch. Шрифт будет отправлять в него символы надписей.
        batch.begin();

        // Заголовок игры
        // Выбираем голубой цвет заголовка.
        font.setColor(Color.CYAN);
        // Увеличиваем текст заголовка в полтора раза относительно обычного размера.
        font.getData().setScale(1.5f);
        // Измеряем ширину заголовка в выбранном масштабе.
        layout.setText(font, "GOTHAM: AFTER DARK");
        // Отнимаем ширину текста от ширины поля и делим остаток пополам. Рисуем заголовок на высоте 660.
        font.draw(batch, "GOTHAM: AFTER DARK", (480f - layout.width) / 2f, 660f);

        // Подзаголовок
        // Для подзаголовка выбираем серый цвет.
        font.setColor(Color.GRAY);
        // Задаём обычный масштаб, потому что предыдущая надпись увеличивала его.
        font.getData().setScale(1.0f);
        // Измеряем ширину строки подзаголовка при масштабе 1.
        layout.setText(font, "-- SCROLL SHOOTER --");
        // Рисуем подзаголовок горизонтально по центру на высоте 625.
        font.draw(batch, "-- SCROLL SHOOTER --", (480f - layout.width) / 2f, 625f);

        // Надписи на кнопках
        // Выбираем белый цвет для обеих подписей кнопок.
        font.setColor(Color.WHITE);
        // Увеличиваем масштаб до 1,3 для читаемости подписей.
        font.getData().setScale(1.3f);

        // Измеряем высоту слова PLAY в текущем масштабе.
        layout.setText(font, "PLAY");
        // Ставим текст правее значка. Прибавляем половину суммы высоты кнопки и текста, чтобы верхняя координата текста дала центрирование по вертикали.
        font.draw(batch, "PLAY", btnX + 70f, playBtnY + (BTN_HEIGHT + layout.height) / 2f);

        // Измеряем высоту слова EXIT, переиспользуя тот же layout.
        layout.setText(font, "EXIT");
        // Ставим подпись EXIT правее значка и центрируем по высоте этой кнопки.
        font.draw(batch, "EXIT", btnX + 70f, exitBtnY + (BTN_HEIGHT + layout.height) / 2f);

        // Подсказка управления в меню
        // Выбираем светло-серый цвет для пояснений под кнопками.
        font.setColor(Color.LIGHT_GRAY);
        // Слегка уменьшаем шрифт относительно обычного размера.
        font.getData().setScale(0.9f);
        // Измеряем ширину строки про мышь, Enter и Escape.
        layout.setText(font, "Click mouse or press [ENTER] / [ESC]");
        // Рисуем эту строку по центру на высоте 240.
        font.draw(batch, "Click mouse or press [ENTER] / [ESC]", (480f - layout.width) / 2f, 240f);
        // Храним подсказку по игровому управлению в переменной, чтобы использовать одну строку для измерения и вывода.
        String controls = "A / D: move     SPACE: fire";
        // Измеряем ширину подсказки про движение и стрельбу.
        layout.setText(font, controls);
        // Рисуем подсказку по центру на высоте 210, ниже строки про меню.
        font.draw(batch, controls, (480f - layout.width) / 2f, 210f);

        // Закрываем SpriteBatch и отправляем накопленный текст на отрисовку.
        batch.end();
    // Завершаем отрисовку одного кадра меню.
    }

    // Проверяем, что resize соответствует методу интерфейса Screen.
    @Override
    // libGDX передаёт сюда новый размер окна в пикселях. MainGame.resize уже обновляет общий viewport и матрицы.
    public void resize(int width, int height) {
    // На стороне меню дополнительных действий при изменении размера нет.
    }

    // Проверяем соответствие метода pause интерфейсу Screen.
    @Override
    // Этот вызов сообщает о приостановке приложения. Статичному меню здесь нечего сохранять.
    public void pause() {
    // Завершаем пустой обработчик приостановки.
    }

    // Проверяем соответствие метода resume интерфейсу Screen.
    @Override
    // Этот вызов сообщает о возобновлении приложения. Меню продолжает считывать ввод в очередном render.
    public void resume() {
    // Завершаем пустой обработчик возобновления.
    }

    // Проверяем соответствие метода hide интерфейсу Screen.
    @Override
    // Этот вызов происходит при уходе с меню. Отдельных действий при скрытии экрану не требуется.
    public void hide() {
    // Завершаем пустой обработчик скрытия.
    }

    // Проверяем соответствие метода dispose интерфейсу Screen.
    @Override
    // Метод предназначен для освобождения ресурсов самого экрана. Графические объекты меню принадлежат MainGame.
    public void dispose() {
    // Завершаем пустой обработчик освобождения ресурсов.
    }
// Закрываем класс главного меню.
}
