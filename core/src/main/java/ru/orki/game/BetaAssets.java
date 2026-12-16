package ru.orki.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Animation;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Circle;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

import java.util.EnumMap;
import java.util.Locale;

public class BetaAssets implements Disposable {
    private final EnumMap<Enemy.Type, Texture> enemies = new EnumMap<>(Enemy.Type.class);
    private final EnumMap<Bullet.Type, Texture> projectiles = new EnumMap<>(Bullet.Type.class);
    private final EnumMap<GameRun.Cue, Sound> sounds = new EnumMap<>(GameRun.Cue.class);
    private final Texture player = smoothTexture("player.png");
    private final Texture turbineSheet = smoothTexture("turbine.png");
    public final Animation<TextureRegion> turbine;
    public final TextureRegion softSpot;
    private final Texture pit = smoothTexture("pit.png");
    private final Texture[] iceShard = frames("ice_shard");
    public final Texture[] roads = {road("road"), road("docks"), road("bridge")};
    public final Texture menuBackdrop = smoothTexture("menu-hero.jpg");
    public final BitmapFont menuFontSmall = loadMenuFont("menu-font-small");
    public final BitmapFont menuFont = loadMenuFont("menu-font");
    public final BitmapFont menuFontDisplay = loadMenuFont("menu-font-display");

    // Загружает общие спрайты и звуки один раз на всё приложение.
    public BetaAssets() {
        // Первые восемь ячеек — цикл пламени, последняя — мягкая маска для частиц.
        TextureRegion[] row = TextureRegion.split(turbineSheet, 48, 80)[0];
        turbine = new Animation<>(0.06f, java.util.Arrays.copyOf(row, 8));
        turbine.setPlayMode(Animation.PlayMode.LOOP);
        softSpot = row[8];
        for (Enemy.Type type : Enemy.Type.values()) enemies.put(type, smoothTexture(fileName(type) + ".png"));
        for (Bullet.Type type : Bullet.Type.values()) {
            if (type != Bullet.Type.ICE_BEAM && type != Bullet.Type.ICE_SHARD) {
                projectiles.put(type, smoothTexture(fileName(type) + ".png"));
            }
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

    private Texture road(String file) {
        Texture tile = texture(file);
        tile.setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.Repeat);
        return tile;
    }

    private Texture[] frames(String name) {
        return new Texture[]{texture(name + "0"), texture(name + "1")};
    }

    // Сглаживание сохраняет детали новых спрайтов при уменьшении.
    private Texture smoothTexture(String file) {
        Texture texture = new Texture(Gdx.files.classpath("beta/" + file));
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return texture;
    }

    private BitmapFont loadMenuFont(String name) {
        BitmapFont font = new BitmapFont(Gdx.files.classpath("beta/" + name + ".fnt"));
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        font.setUseIntegerPositions(false);
        return font;
    }

    public void drawEnemy(SpriteBatch batch, Enemy enemy, float animationTime) {
        float bounce = enemy.isDisabled() || enemy.isCastingIceBeam()
                ? 0 : MathUtils.sin(animationTime * 12 + enemy.bounds.x * 0.06f) * 0.55f;
        drawVehicle(batch, enemies.get(enemy.type), enemy.bounds, bounce);
    }

    public void drawPlayer(SpriteBatch batch, Rectangle bounds, float bounce, float angle) {
        batch.draw(player, bounds.x, bounds.y + bounce, bounds.width / 2, bounds.height / 2,
                bounds.width, bounds.height, 1, 1, angle, 0, 0, player.getWidth(), player.getHeight(), false, false);
    }

    private void drawVehicle(SpriteBatch batch, Texture sprite, Rectangle bounds, float bounce) {
        batch.draw(sprite, bounds.x, bounds.y + bounce, bounds.width, bounds.height);
    }

    public void drawPothole(SpriteBatch batch, Circle hole) {
        batch.draw(pit, hole.x - hole.radius, hole.y - hole.radius, hole.radius * 2, hole.radius * 2);
    }

    public void drawProjectile(SpriteBatch batch, Bullet bullet, int frame) {
        Texture sprite = bullet.type == Bullet.Type.ICE_SHARD ? iceShard[frame] : projectiles.get(bullet.type);
        Rectangle b = bullet.bounds;
        if (bullet.type == Bullet.Type.BARREL && bullet.getBarrelHp() == 1) {
            batch.setColor(1f, 0.62f, 0.49f, 1f);
        }
        switch (bullet.type) {
            case PLAYER_SHOT -> drawTracer(batch, sprite, bullet, 0.78f, b.height + 16 + frame * 2);
            case ENEMY_SHOT -> drawTracer(batch, sprite, bullet, 0.23f, b.height + 14 + frame * 2);
            case ROCKET -> drawTracer(batch, sprite, bullet, 0.37f, b.height + 9 + frame * 2);
            default -> draw(batch, sprite, b);
        }
        batch.setColor(1f, 1f, 1f, 1f);
    }

    // Корпус снаряда совпадает с центром попадания, а хвост тянется за ним.
    private void drawTracer(SpriteBatch batch, Texture sprite, Bullet bullet, float anchor, float height) {
        Rectangle b = bullet.bounds;
        float angle = bullet.type == Bullet.Type.PLAYER_SHOT ? 0 : bullet.getRotation();
        batch.draw(sprite, b.x, b.y + b.height / 2 - height * anchor, b.width / 2, height * anchor,
                b.width, height, 1, 1, angle, 0, 0, sprite.getWidth(), sprite.getHeight(), false, false);
    }

    public void draw(SpriteBatch batch, Texture texture, Rectangle bounds) {
        batch.draw(texture, bounds.x, bounds.y, bounds.width, bounds.height);
    }

    public void play(GameRun.Cue cue) {
        sounds.get(cue).play(cue == GameRun.Cue.SHOT ? 0.19f : 0.42f);
    }

    @Override
    public void dispose() {
        for (Texture road : roads) road.dispose();
        menuBackdrop.dispose();
        menuFontSmall.dispose();
        menuFont.dispose();
        menuFontDisplay.dispose();
        player.dispose();
        turbineSheet.dispose();
        pit.dispose();
        disposeFrames(iceShard);
        for (Texture enemy : enemies.values()) enemy.dispose();
        for (Texture projectile : projectiles.values()) projectile.dispose();
        for (Sound sound : sounds.values()) sound.dispose();
    }

    private void disposeFrames(Texture[] frames) {
        for (Texture texture : frames) texture.dispose();
    }
}

