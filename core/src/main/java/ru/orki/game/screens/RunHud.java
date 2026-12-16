package ru.orki.game.screens;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import ru.orki.game.MainGame;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

/** Панели брони, счёта, цели и способностей во время заезда. */
final class RunHud {
    private static final Color BACKDROP = Color.valueOf("0C1018F7");
    private static final Color TRACK = Color.valueOf("303B49");
    private static final Color ARMOR = Color.valueOf("78E5BF");
    private static final Color ICE = Color.valueOf("9EE5FF");

    private final ShapeRenderer shapes;
    private final MenuSkin skin;

    RunHud(MainGame game, MenuSkin skin) {
        this.shapes = game.getShapeRenderer();
        this.skin = skin;
    }

    void drawPanels(GameRun run) {
        shapes.setColor(BACKDROP);
        shapes.rect(0, GameRun.ROAD_TOP, GameRun.WIDTH, GameRun.HEIGHT - GameRun.ROAD_TOP);
        shapes.rect(0, 0, GameRun.WIDTH, 53);

        card(12, 750, 119, 43, armorColor(run));
        card(139, 750, 202, 43, run.getBoss() == null ? MenuSkin.GOLD : MenuSkin.DANGER);
        card(349, 750, 119, 43, MenuSkin.GOLD);
        for (int i = 0; i < GameRun.MAX_HP; i++) {
            shapes.setColor(i < run.getHp() ? armorColor(run) : TRACK);
            shapes.rect(22 + i * 20, 757, 16, 8);
        }

        Enemy boss = run.getBoss();
        float progress = boss == null
                ? 1f - (run.getNextBossScore() - run.getScore()) / (float) GameRun.BOSS_INTERVAL
                : boss.getHp() / (float) boss.type.maxHp;
        meter(149, 757, 182, 6, MathUtils.clamp(progress, 0, 1),
                boss == null ? MenuSkin.GOLD : MenuSkin.DANGER);

        abilityPanel(12, run.getEmpCooldown(), GameRun.EMP_COOLDOWN, ICE);
        abilityPanel(144, run.getRamCooldown(), GameRun.RAM_COOLDOWN, MenuSkin.GOLD);
        if (run.isFrozen()) {
            card(276, 6, 192, 41, ICE);
            meter(288, 13, 167, 4, run.getSlowTime() / GameRun.SLOW_DURATION, ICE);
        } else {
            skin.drawKeycap(281, 16, 35, TRACK);
            skin.drawKeycap(374, 16, 46, TRACK);
        }

        if (run.getHealedHp() > 0) card(4, healY(run), 54, 24, ARMOR);
        if (boss != null && boss.isWarningOfRam()) {
            card(166, 696, 148, 29, MenuSkin.DANGER);
        }
    }

    void drawText(GameRun run) {
        skin.label("ARMOR", 22, 784, 16, MenuSkin.MUTED);
        String armorValue = run.getHp() + " / " + GameRun.MAX_HP;
        if (run.getHealedHp() > 0) {
            skin.centerLabel("+" + run.getHealedHp() + " HP", 31, healY(run) + 18, 16, ARMOR);
        }
        skin.rightLabel(armorValue, 120, 784, 16, armorColor(run));

        Enemy boss = run.getBoss();
        if (boss == null) {
            skin.label("NEXT BOSS", 149, 784, 16, MenuSkin.MUTED);
            skin.rightLabel(Integer.toString(run.getNextBossScore()), 331, 785, 19, MenuSkin.GOLD);
        } else {
            String name = switch (boss.type) {
                case BOSS_VAN -> "JOKER VAN";
                case BOSS_ARMORED -> "BANE APC";
                case BOSS_ROLLER -> "FREEZE ROLLER";
                default -> throw new IllegalStateException("Unsupported boss");
            };
            skin.label(name, 149, 784, 17, MenuSkin.PAPER);
            skin.rightLabel(boss.getHp() + " / " + boss.type.maxHp, 331, 784, 16, MenuSkin.DANGER);
            if (boss.isWarningOfRam()) {
                skin.centerLabel("RAM INCOMING", GameRun.WIDTH / 2f, 718, 20, MenuSkin.DANGER);
            }
        }

        skin.label("SCORE", 358, 785, 14, MenuSkin.MUTED);
        skin.rightLabel(Integer.toString(run.getScore()), 458, 775, 26, MenuSkin.PAPER);
        abilityText(12, "Q", "EMP", run.getEmpCooldown(), ICE);
        abilityText(144, "E", "RAM", run.getRamCooldown(), MenuSkin.GOLD);
        if (run.isFrozen()) {
            skin.label("SLOWED", 288, 39, 19, ICE);
            int tenths = MathUtils.ceil(run.getSlowTime() * 10);
            skin.rightLabel(tenths / 10 + "." + tenths % 10 + " SEC", 455, 37, 16, ICE);
        } else {
            skin.keycapText("A / D", 281, 16, 35, MenuSkin.PAPER);
            skin.label("MOVE", 322, 30, 15, MenuSkin.MUTED);
            skin.keycapText("SPACE", 374, 16, 46, MenuSkin.PAPER);
            skin.label("FIRE", 426, 30, 15, MenuSkin.MUTED);
        }
    }

    // Поднимаем уведомление рядом с бронёй, не заменяя текущие HP.
    private float healY(GameRun run) {
        return 715 - 14 * Math.min(1, run.getHealTime());
    }

    private Color armorColor(GameRun run) {
        return run.getHp() <= 1 ? MenuSkin.DANGER : ARMOR;
    }

    private void card(float x, float y, float width, float height, Color accent) {
        shapes.setColor(MenuSkin.PANEL);
        shapes.rect(x, y, width, height);
        shapes.setColor(accent);
        shapes.rect(x, y, 2, height);
    }

    private void abilityPanel(float x, float remaining, float duration, Color accent) {
        card(x, 6, 124, 41, remaining == 0 ? accent : TRACK);
        skin.drawKeycap(x + 9, 16, 22, remaining == 0 ? accent : TRACK);
        meter(x + 39, 13, 75, 4, 1 - remaining / duration, accent);
    }

    private void abilityText(float x, String key, String name, float remaining, Color accent) {
        skin.keycapText(key, x + 9, 16, 22, remaining == 0 ? accent : MenuSkin.PAPER);
        skin.label(name, x + 39, 39, 19, MenuSkin.PAPER);
        String status = remaining == 0 ? "READY" : (int) Math.ceil(remaining) + " SEC";
        skin.rightLabel(status, x + 114, 36, 14, remaining == 0 ? accent : MenuSkin.MUTED);
    }

    private void meter(float x, float y, float width, float height, float progress, Color color) {
        shapes.setColor(TRACK);
        shapes.rect(x, y, width, height);
        shapes.setColor(color);
        shapes.rect(x, y, width * progress, height);
    }
}
