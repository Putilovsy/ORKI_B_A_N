package ru.orki.game;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import ru.orki.game.entities.Bullet;
import ru.orki.game.entities.Enemy;
import ru.orki.game.systems.GameRun;

import java.util.EnumSet;

public final class BetaChecks {
    private static final float STEP = 1f / 60;

    public static void main(String[] args) {
        MathUtils.random.setSeed(81072);
        bossRotation();
        abilities();
        enemyAttacks();
        enemyStaysOnRoad();
        bossTelegraphs();
        freezeAndGameOver();
        lethalDamagePreemptsAttack();
        ramIsSymmetric();
        trafficStopsAndResumes();
        visibleTraffic();
        chargeInTraffic();
        shotTiming();
        hitEffects();
        spikesAndSlow();
        pickupRetreat();
        System.out.println("Night checks passed: district cycle and pickup retreat.");
        System.out.println("Demo checks passed: HUD boundary, reserved lane, shot cadence, impact lifetime.");
        System.out.println("Beta checks passed: generation, boss rotation, attacks, EMP, damage order, ram timing, freeze, traffic, game over.");
    }

    private static void bossRotation() {
        GameRun run = new GameRun();
        // Здесь проверяем генерацию и счёт, а столкновения проверяем отдельно.
        run.player.y = -200;
        Enemy.Type[] order = {Enemy.Type.BOSS_VAN, Enemy.Type.BOSS_ARMORED, Enemy.Type.BOSS_ROLLER, Enemy.Type.BOSS_VAN};
        for (int victoryCount = 0; victoryCount < order.length; victoryCount++) {
            Enemy.Type expected = order[victoryCount];
            EnumSet<Enemy.Type> regulars = EnumSet.noneOf(Enemy.Type.class);
            EnumSet<Enemy.Type> unlocked = EnumSet.of(Enemy.Type.MOTORCYCLE, Enemy.Type.PICKUP);
            if (victoryCount >= 1) unlocked.add(Enemy.Type.ARMORED_VAN);
            if (victoryCount >= 2) unlocked.add(Enemy.Type.SMUGGLER);
            for (int i = 0; i < 13_000 && run.getBoss() == null; i++) {
                run.bullets.clear();
                run.soundCues.clear();
                if (run.getPothole() != null) run.getPothole().x = GameRun.ROAD_LEFT + 24;
                // Сохраняем естественную генерацию и периодически освобождаем одно место.
                if (i % 200 == 199 && run.enemies.notEmpty()) run.enemies.pop();
                if (expected == Enemy.Type.BOSS_ROLLER && run.getScore() >= run.getNextBossScore() - 1) {
                    for (int j = run.enemies.size - 1; j >= 0; j--) {
                        if (run.enemies.get(j).type == Enemy.Type.SMUGGLER) run.enemies.removeIndex(j);
                    }
                }
                run.update(STEP, 0, false, false, false);
                require(run.enemies.size <= GameRun.MAX_ENEMIES, "enemy cap");
                requireSeparatedTraffic(run);
                for (Enemy enemy : run.enemies) if (!enemy.type.isBoss()) regulars.add(enemy.type);
            }
            Enemy boss = run.getBoss();
            require(boss != null && boss.type == expected, "boss order " + expected);
            require(regulars.equals(unlocked), "stage roster " + unlocked + " vs " + regulars);
            run.enemies.clear();
            run.enemies.add(boss);
            boss.bounds.y = 610; // Проверяем попадания по уже видимой машине.
            if (expected == Enemy.Type.BOSS_ROLLER) freezeReinforcements(run);
            run.bullets.clear();
            run.player.y = 95;
            run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, run.player.x + 16, run.player.y + 24));
            run.update(0, 0, false, false, false);
            require(run.getHp() == GameRun.MAX_HP - 1, "damage before boss reward");
            run.player.y = -200;
            for (int i = 0; i < boss.type.maxHp; i++) {
                run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, boss.bounds.x + 10, boss.bounds.y + 10));
                run.update(0, 0, false, false, false);
            }
            require(run.getBoss() == null, "destroy boss");
            require(run.getBossesDefeated() == victoryCount + 1 && run.getDistrictDistance() == 0,
                    "district starts only on victory");
            require(run.getHp() == GameRun.MAX_HP, "boss victory heals up to cap");
            require(run.getNextBossScore() == run.getScore() + GameRun.BOSS_INTERVAL, "next threshold");
        }
    }

    private static void abilities() {
        GameRun run = new GameRun();
        Enemy target = new Enemy(Enemy.Type.ARMORED_VAN, 224, 370);
        run.enemies.add(target);
        run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, 240, 450));
        run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, 180, 400));
        run.update(STEP, 0, false, true, false);
        require(target.isDisabled() && target.bounds.y == 370, "EMP disables movement");
        require(run.bullets.size == 1 && run.bullets.first().type == Bullet.Type.PLAYER_SHOT, "EMP filters shots");
        float remaining = run.getEmpCooldown();
        run.update(STEP, 0, false, true, false);
        require(run.getEmpCooldown() < remaining, "EMP cannot restart on cooldown");

        run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, 240, 124));
        run.update(STEP, 0, false, false, true);
        require(run.getHp() == GameRun.MAX_HP && run.player.y > 80, "ram shield and forward movement");
        for (int i = 0; i < 78; i++) run.update(STEP, 0, false, false, false);
        require(!run.enemies.contains(target, true) && run.getScore() >= target.type.points, "ram destroys and rewards");
        require(!run.isRamming() && run.player.y == 80 && run.getRamCooldown() > 0, "ram ends and cools down");
    }

    private static void enemyAttacks() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        for (Enemy.Type type : EnumSet.of(Enemy.Type.SMUGGLER, Enemy.Type.BOSS_VAN, Enemy.Type.BOSS_ARMORED, Enemy.Type.BOSS_ROLLER)) {
            Enemy enemy = new Enemy(type, 200, 580);
            Array<Bullet> attacks = new Array<>();
            for (int i = 0; i < 220; i++) {
                stepEnemy(enemy, player, attacks);
                for (Bullet attack : attacks) attack.move(STEP);
            }
            require(switch (type) {
                case SMUGGLER -> hasAttack(attacks, Bullet.Type.SPIKES) && !hasAttack(attacks, Bullet.Type.BARREL);
                case BOSS_VAN -> hasAttack(attacks, Bullet.Type.ROCKET);
                case BOSS_ARMORED -> attacks.size >= 5;
                case BOSS_ROLLER -> hasAttack(attacks, Bullet.Type.ICE_BEAM) && hasAttack(attacks, Bullet.Type.ICE_SHARD);
                default -> false;
            }, "attack for " + type);
        }
    }

    private static void enemyStaysOnRoad() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        for (Enemy.Type type : EnumSet.of(Enemy.Type.MOTORCYCLE, Enemy.Type.PICKUP,
                Enemy.Type.ARMORED_VAN, Enemy.Type.SMUGGLER)) {
            Enemy enemy = new Enemy(type, 200, 800);
            Array<Bullet> attacks = new Array<>();
            int duration = type == Enemy.Type.MOTORCYCLE ? 60 : 8;
            for (int i = 0; i < duration * 60; i++) stepEnemy(enemy, player, attacks);
            require(enemy.bounds.y >= 430 && enemy.bounds.y + enemy.bounds.height <= 800, "retention " + type);
            require(!hasAttack(attacks, Bullet.Type.BARREL), "no regular enemy barrels");
        }
    }

    private static void bossTelegraphs() {
        Rectangle player = new Rectangle(70, 80, 32, 48);
        Enemy bane = new Enemy(Enemy.Type.BOSS_ARMORED, 200, 610);
        Array<Bullet> attacks = new Array<>();
        int warnings = 0;
        boolean firedAfterRam = false;
        float bottom = 610;
        for (int i = 0; i < 440; i++) {
            float previousX = bane.bounds.x;
            int previousShots = attacks.size;
            stepEnemy(bane, player, attacks);
            if (bane.isWarningOfRam()) {
                warnings++;
                require(bane.bounds.x == previousX && bane.bounds.y == 610, "stable warning lane");
            }
            if (bane.isWarningOfRam() || bane.bounds.y < 610) {
                require(attacks.size == previousShots, "Bane cannot fire while preparing, charging or returning");
            } else if (bottom < 100 && attacks.size > previousShots) {
                firedAfterRam = true;
            }
            bottom = Math.min(bottom, bane.bounds.y);
        }
        require(warnings >= 71 && bottom < 100, "Bane warns for 1.2 s then charges");
        require(firedAfterRam, "Bane resumes firing after the charge cycle");

        Enemy freeze = new Enemy(Enemy.Type.BOSS_ROLLER, 200, 610);
        attacks.clear();
        int stopped = 0;
        for (int i = 0; i < 200; i++) {
            float x = freeze.bounds.x;
            float y = freeze.bounds.y;
            boolean casting = freeze.isCastingIceBeam();
            stepEnemy(freeze, player, attacks);
            if (casting) {
                stopped++;
                require(freeze.bounds.x == x && freeze.bounds.y == y, "Freeze stands still during cast");
            }
            for (Bullet attack : attacks) attack.move(STEP);
        }
        require(stopped >= 82, "Freeze stops through warning and beam");
    }

    private static void freezeReinforcements(GameRun run) {
        run.bullets.clear();
        int maxTrucks = 0;
        boolean beamAndSpikes = false;
        for (int i = 0; i < 540; i++) {
            run.update(STEP, 0, false);
            requireSeparatedTraffic(run);
            int trucks = 0;
            for (Enemy enemy : run.enemies) {
                if (enemy.type == Enemy.Type.SMUGGLER) trucks++;
            }
            require(trucks <= 2 && run.enemies.size <= GameRun.MAX_ENEMIES, "Freeze reinforcement caps");
            maxTrucks = Math.max(maxTrucks, trucks);
            if (hasAttack(run.bullets, Bullet.Type.SPIKES)) {
                for (Bullet attack : run.bullets) {
                    if (attack.type == Bullet.Type.ICE_BEAM && attack.getAge() >= 0.85f) beamAndSpikes = true;
                }
            }
        }
        require(maxTrucks == 2 && beamAndSpikes, "Freeze spawns two trucks and combines beam with spikes");
        for (int i = run.enemies.size - 1; i >= 0; i--) {
            if (run.enemies.get(i).type == Enemy.Type.SMUGGLER) run.enemies.removeIndex(i);
        }
        for (int i = 0; i < 240; i++) {
            run.update(STEP, 0, false);
            require(run.enemies.size == 1, "Freeze has no further reinforcement waves");
        }
    }

    private static void freezeAndGameOver() {
        GameRun run = new GameRun();
        Bullet beam = new Bullet(Bullet.Type.ICE_BEAM, 240, 310, 92, 620, 0, 0);
        run.bullets.add(beam);
        for (int i = 0; i < 48; i++) run.update(STEP, 0, false, false, false);
        require(!run.isFrozen(), "warning phase");
        for (int i = 0; i < 8; i++) run.update(STEP, 0, false, false, false);
        require(run.isFrozen() && run.getHp() == GameRun.MAX_HP, "beam slows without damage");
        float x = run.player.x;
        run.update(STEP, 1, false, false, false);
        require(Math.abs(run.player.x - x - 105 * STEP) < 0.01f, "slow movement");
        for (int hit = 0; hit < GameRun.MAX_HP; hit++) {
            for (int frame = 0; frame < 50; frame++) {
                run.enemies.clear();
                run.bullets.clear();
                if (run.getPothole() != null) run.getPothole().x = GameRun.ROAD_LEFT + 24;
                run.update(STEP, 0, false, false, false);
            }
            run.bullets.add(projectile(Bullet.Type.ENEMY_SHOT, run.player.x + 16, 104));
            run.update(STEP, 0, false, false, false);
        }
        require(run.getHp() == 0, "game over");
        int score = run.getScore();
        run.update(0.05f, 0, true, true, true);
        require(run.getScore() == score && !run.isRamming(), "defeat freezes gameplay");
    }

    private static void lethalDamagePreemptsAttack() {
        GameRun control = new GameRun();
        control.enemies.add(armMotorcycle(control));
        control.update(0.05f, 0, false);
        require(hasAttack(control.bullets, Bullet.Type.ENEMY_SHOT), "control enemy was ready to shoot");

        GameRun hit = new GameRun();
        Enemy shotTarget = armMotorcycle(hit);
        hit.enemies.add(shotTarget);
        float targetY = shotTarget.bounds.y;
        hit.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, shotTarget.bounds.x + 10, targetY + 10));
        hit.update(0.05f, 0, false);
        require(hit.enemies.isEmpty() && shotTarget.getHp() == 0, "lethal shot removes target");
        require(shotTarget.bounds.y == targetY && hit.bullets.isEmpty(), "destroyed target neither moves nor shoots");

        GameRun ram = new GameRun();
        Enemy ramTarget = armMotorcycle(ram);
        ramTarget.bounds.setPosition(ram.player.x, ram.player.y + 26);
        ram.enemies.add(ramTarget);
        ram.update(0.05f, 0, false, false, true);
        require(ram.enemies.isEmpty() && ram.bullets.isEmpty(), "ram removes target before its shot");
    }

    private static Enemy armMotorcycle(GameRun run) {
        Enemy enemy = new Enemy(Enemy.Type.MOTORCYCLE, 200, 500);
        for (int i = 0; i < 35; i++) stepEnemy(enemy, run.player, run.bullets);
        require(run.bullets.isEmpty(), "motorcycle has not fired yet");
        return enemy;
    }

    private static void ramIsSymmetric() {
        GameRun run = new GameRun();
        float base = run.player.y;
        float[] positions = new float[27];
        positions[0] = base;
        for (int i = 1; i < positions.length; i++) {
            run.update(0.05f, 0, false, false, i == 1);
            positions[i] = run.player.y;
        }
        require(Math.abs(positions[13] - base - 530) < 0.1f, "ram peaks at 0.65 s");
        for (int i = 0; i < 13; i++) {
            require(Math.abs(positions[i] - positions[26 - i]) < 0.5f, "symmetric ram movement");
        }
        require(run.player.y == base && !run.isRamming(), "ram ends at 1.3 s");
    }

    private static void stepEnemy(Enemy enemy, Rectangle player, Array<Bullet> attacks) {
        if (enemy.updateMovement(STEP, 1, player, 60, 420)) {
            enemy.updateAttacks(STEP, 1, player, attacks, 60, 420, 800);
        }
    }

    private static void trafficStopsAndResumes() {
        GameRun run = new GameRun();
        run.player.y = -200;
        Enemy blocker = new Enemy(Enemy.Type.SMUGGLER, 170, 645);
        blocker.disableByEmp();
        Enemy following = new Enemy(Enemy.Type.BOSS_ARMORED, 94, 745);
        run.enemies.add(blocker);
        run.enemies.add(following);
        for (int i = 0; i < 30; i++) {
            run.update(STEP, 0, false);
            requireSeparatedTraffic(run);
        }
        float waitingY = following.bounds.y;
        require(waitingY >= blocker.bounds.y + blocker.bounds.height, "vehicle stops behind traffic");
        run.enemies.removeValue(blocker, true);
        for (int i = 0; i < 45; i++) {
            run.update(STEP, 0, false);
            requireSeparatedTraffic(run);
        }
        require(following.bounds.y < waitingY - 30, "vehicle resumes after the path clears");
    }

    private static void requireSeparatedTraffic(GameRun run) {
        for (int i = 0; i < run.enemies.size; i++) {
            for (int j = i + 1; j < run.enemies.size; j++) {
                require(!run.enemies.get(i).bounds.overlaps(run.enemies.get(j).bounds), "enemy traffic overlap");
            }
        }
    }

    private static boolean hasAttack(Array<Bullet> attacks, Bullet.Type type) {
        for (Bullet attack : attacks) if (attack.type == type) return true;
        return false;
    }

    private static Bullet projectile(Bullet.Type type, float x, float y) {
        return new Bullet(type, x, y, 8, 8, 0, 0);
    }

    // Под панелью мотоцикл невидим, а частично выехавший уже уязвим.
    private static void visibleTraffic() {
        GameRun run = new GameRun();
        Enemy bike = new Enemy(Enemy.Type.MOTORCYCLE, 200, GameRun.ROAD_TOP + 1);
        run.enemies.add(bike);
        run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, 210, GameRun.ROAD_TOP + 2));
        run.update(0, 0, false);
        require(bike.getHp() == 1 && run.getScore() == 0, "hidden bike survives");
        bike.updateAttacks(1, 1, run.player, run.bullets, 60, 420, GameRun.ROAD_TOP);
        require(!hasAttack(run.bullets, Bullet.Type.ENEMY_SHOT), "hidden bike cannot shoot");
        bike.bounds.y = GameRun.ROAD_TOP - 14;
        run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, 210, GameRun.ROAD_TOP - 8));
        run.update(0, 0, false);
        require(run.getScore() == 25 && run.enemies.isEmpty(), "visible portion takes damage");
    }

    private static void chargeInTraffic() {
        GameRun run = new GameRun();
        Enemy bane = new Enemy(Enemy.Type.BOSS_ARMORED, 100, 610);
        Array<Bullet> shots = new Array<>();
        for (int i = 0; i < 239; i++) stepEnemy(bane, run.player, shots);
        Enemy bike = new Enemy(Enemy.Type.MOTORCYCLE, bane.bounds.x + 5, 460);
        bike.disableByEmp();
        run.enemies.add(bane);
        run.enemies.add(bike);
        for (int i = 0; i < 5; i++) run.update(STEP, 0, false);
        require(!bane.reservesLane(), "blocked lane delays warning");
        bike.bounds.x = bane.bounds.x - bike.bounds.width - 3;
        run.update(STEP, 0, false);
        require(bane.isWarningOfRam(), "free lane triggers warning");
        bane.disableByEmp();
        float low = 610;
        for (int i = 0; i < 215; i++) {
            run.update(STEP, 0, false);
            requireSeparatedTraffic(run);
            low = Math.min(low, bane.bounds.y);
        }
        require(low < 100 && !bane.reservesLane(), "charge completes after EMP and releases lane");
    }

    // Считаем только новые выстрелы, в том числе при ускорении после побед.
    private static void pickupRetreat() {
        for (float strength : new float[]{1, 1.4f, 2}) {
            Enemy pickup = new Enemy(Enemy.Type.PICKUP, 200, 540);
            Array<Bullet> shots = new Array<>();
            Rectangle player = new Rectangle(210, 80, 32, 48);
            for (int i = 0; i < 16 * 60; i++) {
                pickup.updateMovement(STEP, strength, player, 60, 420);
                if (i == 720) {
                    require(shots.notEmpty(), "pickup fires on patrol");
                    shots.clear();
                }
                pickup.updateAttacks(STEP, strength, player, shots, 60, 420, GameRun.ROAD_TOP);
            }
            require(shots.isEmpty(), "retreating pickup cannot fire");
        }
    }

    private static void shotTiming() {
        for (int fps : new int[]{20, 30, 60, 144}) {
            GameRun run = new GameRun();
            for (int i = 0; i < fps * 10; i++) {
                run.enemies.clear();
                run.update(1f / fps, 0, true);
            }
            int shots = 0;
            for (GameRun.Cue cue : run.soundCues) if (cue == GameRun.Cue.SHOT) shots++;
            require(shots == 32, "shot cadence " + fps);
            for (int i = 0; i < fps; i++) run.update(1f / fps, 0, false);
            run.soundCues.clear();
            run.update(STEP, 0, true);
            run.update(STEP, 0, true);
            require(run.soundCues.size == 1 && run.soundCues.first() == GameRun.Cue.SHOT, "no stored volley");
        }
    }

    private static void spikesAndSlow() {
        GameRun run = new GameRun();
        Enemy truck = new Enemy(Enemy.Type.SMUGGLER, 200, 540);
        truck.updateAttacks(1, 1, run.player, run.bullets, 60, 420, GameRun.ROAD_TOP);
        Bullet spikes = run.bullets.first();
        require(spikes.type == Bullet.Type.SPIKES && Math.abs(spikes.bounds.height - 20.3f) < 0.01f, "spike height");
        spikes.bounds.setCenter(240, 140);
        run.update(0, 0, false);
        require(run.getHp() == 5, "transparent margin is safe");
        Bullet beam = new Bullet(Bullet.Type.ICE_BEAM, 240, 310, 92, 620, 0, 0);
        beam.move(0.9f);
        run.bullets.add(beam);
        run.update(STEP, 0, false);
        require(run.getHp() == 4 && run.getDamageTimer() > 0 && run.isFrozen(), "damage while slowed");
    }

    private static void hitEffects() {
        GameRun run = new GameRun();
        Enemy pickup = new Enemy(Enemy.Type.PICKUP, 200, 500);
        run.enemies.add(pickup);
        for (int i = 0; i < 3; i++) {
            run.bullets.add(projectile(Bullet.Type.PLAYER_SHOT, 210, 510));
            run.update(STEP, 0, false);
            if (i < 2) require(pickup.isFlashing() && run.bursts.isEmpty(), "nonlethal flash");
        }
        require(run.enemies.isEmpty() && run.getScore() == 60 && run.bursts.size == 1, "independent burst");
        for (int i = 0; i < 16; i++) run.update(STEP, 0, false);
        require(run.bursts.isEmpty(), "burst expires");
    }

    private static void require(boolean passed, String scenario) {
        if (!passed) throw new AssertionError(scenario);
    }
}
