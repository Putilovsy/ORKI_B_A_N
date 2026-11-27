package ru.orki.game.entities;

import com.badlogic.gdx.math.Rectangle;

public class Bullet {
    public enum Type { PLAYER_SHOT, ENEMY_SHOT, BARREL }

    public final Rectangle bounds;
    public final Type type;
    private final float speedX;
    private final float speedY;
    private int barrelHp;

    public Bullet(Type type, float centerX, float centerY, float width, float height, float speedX, float speedY) {
        this.type = type;
        barrelHp = type == Type.BARREL ? 2 : 0;
        bounds = new Rectangle(centerX - width / 2, centerY - height / 2, width, height);
        this.speedX = speedX;
        this.speedY = speedY;
    }

    public int getBarrelHp() { return barrelHp; }

    public void damageBarrel() { barrelHp--; }

    public void move(float delta) {
        bounds.x += speedX * delta;
        bounds.y += speedY * delta;
    }
}
