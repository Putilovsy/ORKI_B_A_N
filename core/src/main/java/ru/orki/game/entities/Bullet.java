package ru.orki.game.entities;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;

public class Bullet {
    public enum Type { PLAYER_SHOT, ENEMY_SHOT, BARREL, SPIKES, ROCKET, ICE_BEAM, ICE_SHARD }

    public final Rectangle bounds;
    public final Type type;
    private float speedX;
    private final float speedY;
    private int barrelHp;
    private float age;

    public Bullet(Type type, float centerX, float centerY, float width, float height, float speedX, float speedY) {
        this.type = type;
        barrelHp = type == Type.BARREL ? 2 : 0;
        bounds = new Rectangle(centerX - width / 2, centerY - height / 2, width, height);
        this.speedX = speedX;
        this.speedY = speedY;
    }

    // Исходный спрайт смотрит вниз. Учитываем и поворот самонаводящейся ракеты.
    public float getRotation() {
        return MathUtils.atan2Deg(speedX, -speedY);
    }

    public int getBarrelHp() { return barrelHp; }
    public float getAge() { return age; }
    public void expireIceBeam() { age = Enemy.ICE_BEAM_DURATION; }

    public void damageBarrel() { barrelHp--; }

    public void move(float delta) {
        age += delta;
        bounds.x += speedX * delta;
        bounds.y += speedY * delta;
    }

    // Ракета корректирует курс постепенно, оставляя время для уклонения.
    public void steerRocket(float delta, Rectangle player) {
        if (type != Type.ROCKET) return;
        float offset = player.x + player.width / 2 - bounds.x - bounds.width / 2;
        speedX += MathUtils.clamp(offset - speedX, -140 * delta, 140 * delta);
        speedX = MathUtils.clamp(speedX, -95, 95);
    }
}
