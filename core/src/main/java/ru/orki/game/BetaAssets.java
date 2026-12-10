package ru.orki.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

import java.util.EnumMap;
import java.util.Locale;

public class BetaAssets implements Disposable {
    private final EnumMap<Enemy.Type, Texture[]> enemies = new EnumMap<>(Enemy.Type.class);
    private final EnumMap<Bullet.Type, Texture[]> projectiles = new EnumMap<>(Bullet.Type.class);
    private final EnumMap<GameRun.Cue, Sound> sounds = new EnumMap<>(GameRun.Cue.class);
    public final Texture[] player = frames("player");
    public final Texture[] pit = frames("pit");
    public final Texture road = texture("road");

    // Загружает общие спрайты и звуки один раз на всё приложение.
    public BetaAssets() {
        for (Enemy.Type type : Enemy.Type.values()) enemies.put(type, frames(fileName(type)));
        for (Bullet.Type type : Bullet.Type.values()) {
            if (type != Bullet.Type.ICE_BEAM) projectiles.put(type, frames(fileName(type)));
        }
        for (GameRun.Cue cue : GameRun.Cue.values()) {
            sounds.put(cue, Gdx.audio.newSound(Gdx.files.classpath("beta/" + fileName(cue) + ".wav")));
        }
    }

    private String fileName(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private Texture texture(String file) {
        Texture texture = new Texture(Gdx.files.classpath("beta/" + file + ".png"));
        texture.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest);
        return texture;
    }

    private Texture[] frames(String name) {
        return new Texture[]{texture(name + "0"), texture(name + "1")};
    }

    public void drawEnemy(SpriteBatch batch, Enemy enemy, int frame) {
        draw(batch, enemies.get(enemy.type)[frame], enemy.bounds);
    }

    public void drawProjectile(SpriteBatch batch, Bullet bullet, int frame) {
        Texture sprite = projectiles.get(bullet.type)[frame];
        Rectangle b = bullet.bounds;
        if (bullet.type == Bullet.Type.BARREL && bullet.getBarrelHp() == 1) {
            batch.setColor(1f, 0.62f, 0.49f, 1f);
        }
        if (bullet.type == Bullet.Type.PLAYER_SHOT || bullet.type == Bullet.Type.ENEMY_SHOT) {
            batch.draw(sprite, b.x - 3, b.y - 5, b.width + 6, b.height + 10);
        } else {
            draw(batch, sprite, b);
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    public void draw(SpriteBatch batch, Texture texture, Rectangle bounds) {
        batch.draw(texture, bounds.x, bounds.y, bounds.width, bounds.height);
    }

    public void play(GameRun.Cue cue) {
        sounds.get(cue).play(cue == GameRun.Cue.SHOT ? 0.19f : 0.42f);
    }

    @Override
    public void dispose() {
        road.dispose();
        disposeFrames(player);
        disposeFrames(pit);
        for (Texture[] frames : enemies.values()) disposeFrames(frames);
        for (Texture[] frames : projectiles.values()) disposeFrames(frames);
        for (Sound sound : sounds.values()) sound.dispose();
    }

    private void disposeFrames(Texture[] frames) {
        for (Texture texture : frames) texture.dispose();
    }
}

