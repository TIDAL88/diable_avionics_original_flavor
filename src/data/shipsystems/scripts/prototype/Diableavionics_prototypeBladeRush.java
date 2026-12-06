package data.shipsystems.scripts.prototype;

import com.fs.starfarer.api.AnimationAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.plugins.ShipSystemStatsScript.State;
import org.lazywizard.lazylib.CollisionUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicAnim;
import org.magiclib.util.MagicRender;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;

public final class Diableavionics_prototypeBladeRush {
    private static final String BLADE_SLOT = "BLADE";
    private static final String SWING_KEY = "diableavionics_prototype_bladeSwing";
    private static final String SOUND_PREFIX = "diableavionics_blade_";
    private static final int SOUND_COUNT = 10;

    private static final float WINDUP_SPEED_MULT = 0.25f;
    private static final float WINDUP_TURN_BONUS = 300f;
    private static final float LUNGE_SPEED_BONUS = 400f;
    private static final float LUNGE_ACCEL_BONUS = 3000f;
    private static final float LUNGE_TIME = 0.4f;
    private static final float FACING_DEADZONE = 3f;

    private static final float WINDUP_ANGLE = -60f;
    private static final float SWING_ARC = 200f;
    private static final float SWING_SPEED = 5f;
    private static final int WINDUP_FRAMES = 6;
    private static final int SWING_FRAME = 7;

    private static final float BLADE_LENGTH = 90f;
    private static final float BLADE_DAMAGE = 800f;
    private static final Color TRAIL_COLOR = new Color(255, 255, 255, 100);
    private static final Color TIP_COLOR = new Color(100, 165, 255, 255);

    private static final class Swing {
        float activeTime = 0f;
        float progress = 0f;
        final Set<ShipAPI> hit = new HashSet<>();
    }

    private Diableavionics_prototypeBladeRush() {
    }

    public static void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (!(stats.getEntity() instanceof ShipAPI ship)) return;

        WeaponAPI blade = findWeapon(ship);
        Swing swing = swing(ship);
        CombatEngineAPI engine = Global.getCombatEngine();

        switch (state) {
            case IN:
                stats.getMaxSpeed().modifyMult(id, 1f - (1f - WINDUP_SPEED_MULT) * effectLevel);
                stats.getMaxTurnRate().modifyPercent(id, WINDUP_TURN_BONUS * effectLevel);
                stats.getTurnAcceleration().modifyPercent(id, WINDUP_TURN_BONUS * 2f * effectLevel);
                turnToTarget(ship);

                pose(ship, blade, MagicAnim.smoothNormalizeRange(effectLevel, 0f, 1f) * WINDUP_ANGLE,
                        Math.round(WINDUP_FRAMES * effectLevel));
                break;
            case ACTIVE:
                stats.getMaxSpeed().unmodifyMult(id);
                stats.getMaxSpeed().modifyFlat(id, LUNGE_SPEED_BONUS);
                stats.getAcceleration().modifyFlat(id, LUNGE_ACCEL_BONUS);
                stats.getMaxTurnRate().unmodify(id);
                stats.getTurnAcceleration().unmodify(id);

                ship.blockCommandForOneFrame(ShipCommand.DECELERATE);
                ship.blockCommandForOneFrame(ShipCommand.ACCELERATE_BACKWARDS);
                ship.giveCommand(ShipCommand.ACCELERATE, new Vector2f(0f, 1f), -1);
                ship.getEngineController().extendFlame(id, 2.5f, 0.75f, 1.5f);

                float amount = engine.getElapsedInLastFrame();
                swing.activeTime += amount;
                swing.progress = Math.min(1f, swing.progress + amount * SWING_SPEED);
                pose(ship, blade, WINDUP_ANGLE + MagicAnim.smoothNormalizeRange(swing.progress, 0f, 1f) * SWING_ARC,
                        swing.progress < 1f ? SWING_FRAME : WINDUP_FRAMES);

                trail(ship);
                if (blade != null && swing.progress < 1f) cut(engine, ship, blade, swing);

                if (swing.activeTime >= LUNGE_TIME) ship.getSystem().deactivate();
                break;
            case OUT:
                stats.getMaxSpeed().modifyFlat(id, LUNGE_SPEED_BONUS * effectLevel);
                stats.getAcceleration().modifyFlat(id, LUNGE_ACCEL_BONUS * effectLevel);
                stats.getDeceleration().modifyFlat(id, LUNGE_ACCEL_BONUS * (1f - effectLevel));

                pose(ship, blade, MagicAnim.smoothNormalizeRange(effectLevel, 0f, 1f) * (WINDUP_ANGLE + SWING_ARC),
                        Math.round(WINDUP_FRAMES * effectLevel));
                break;
            default:
                break;
        }
    }

    public static void unapply(MutableShipStatsAPI stats, String id) {
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);

        if (!(stats.getEntity() instanceof ShipAPI ship)) return;
        ship.removeCustomData(SWING_KEY);
        pose(ship, findWeapon(ship), 0f, 0);
    }

    private static Swing swing(ShipAPI ship) {
        Object stored = ship.getCustomData().get(SWING_KEY);
        if (stored instanceof Swing) return (Swing) stored;

        Swing created = new Swing();
        ship.setCustomData(SWING_KEY, created);
        return created;
    }

    private static void pose(ShipAPI ship, WeaponAPI blade, float angle, int frame) {
        if (blade == null) return;
        blade.setCurrAngle(ship.getFacing() + blade.getSlot().getAngle() + angle);

        AnimationAPI anim = blade.getAnimation();
        if (anim != null) anim.setFrame(Math.max(0, Math.min(frame, anim.getNumFrames() - 1)));
    }

    private static void trail(ShipAPI ship) {
        if (!MagicRender.screenCheck(0.1f, ship.getLocation())) return;
        ship.addAfterimage(TRAIL_COLOR, 0f, 0f, -0.5f * ship.getVelocity().x, -0.5f * ship.getVelocity().y,
                1f, 0.1f, 0.1f, 0.1f, false, true, false);
    }

    private static void cut(CombatEngineAPI engine, ShipAPI ship, WeaponAPI blade, Swing swing) {
        Vector2f root = new Vector2f(blade.getLocation());
        double rad = Math.toRadians(blade.getCurrAngle());
        Vector2f tip = new Vector2f(
                root.x + (float) Math.cos(rad) * BLADE_LENGTH,
                root.y + (float) Math.sin(rad) * BLADE_LENGTH
        );

        if (MagicRender.screenCheck(0.1f, tip)) {
            engine.addHitParticle(tip, ship.getVelocity(), 12f, 1f, 0.15f, TIP_COLOR);
        }

        for (ShipAPI target : engine.getShips()) {
            if (target == ship || target.getOwner() == ship.getOwner() || target.getOwner() == 100) continue;
            if (!target.isAlive() || target.isHulk() || swing.hit.contains(target)) continue;

            Vector2f point = CollisionUtils.getCollisionPoint(root, tip, target);
            if (point == null) continue;

            swing.hit.add(target);
            engine.applyDamage(target, point, BLADE_DAMAGE, DamageType.ENERGY, 0f, false, false, ship, true);
            impact(engine, point, target);
        }
    }

    private static void impact(CombatEngineAPI engine, Vector2f point, ShipAPI target) {
        Global.getSoundPlayer().playSound(SOUND_PREFIX + (int) (Math.random() * SOUND_COUNT), 1f, 1f, point, target.getVelocity());
        if (!MagicRender.screenCheck(0.2f, point)) return;

        engine.spawnExplosion(point, target.getVelocity(), Color.GRAY, (float) Math.random() * 15f + 5f, (float) Math.random() + 1f);
        for (int i = 0; i < 8; i++) {
            Vector2f vel = new Vector2f((float) (Math.random() - 0.5) * 200f, (float) (Math.random() - 0.5) * 200f);
            engine.addHitParticle(point, vel, (float) Math.random() * 5f + 3f, 1f, (float) Math.random() * 0.5f + 0.25f, Color.YELLOW);
        }
    }

    private static void turnToTarget(ShipAPI ship) {
        Vector2f aim = null;
        if (ship.getShipTarget() != null) {
            aim = ship.getShipTarget().getLocation();
        } else if (ship.getMouseTarget() != null) {
            aim = ship.getMouseTarget();
        }
        if (aim == null) return;

        float angle = (float) Math.toDegrees(Math.atan2(aim.y - ship.getLocation().y, aim.x - ship.getLocation().x));
        float diff = ((angle - ship.getFacing()) % 360f + 540f) % 360f - 180f;

        if (diff > FACING_DEADZONE) {
            ship.giveCommand(ShipCommand.TURN_LEFT, null, 0);
        } else if (diff < -FACING_DEADZONE) {
            ship.giveCommand(ShipCommand.TURN_RIGHT, null, 0);
        }
    }

    private static WeaponAPI findWeapon(ShipAPI ship) {
        for (WeaponAPI w : ship.getAllWeapons()) {
            if (BLADE_SLOT.equals(w.getSlot().getId())) return w;
        }
        return null;
    }
}
