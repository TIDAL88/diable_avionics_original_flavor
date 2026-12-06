package data.shipsystems.scripts.prototype;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.plugins.ShipSystemStatsScript.State;
import data.scripts.prototype.Diableavionics_prototypeState;
import org.lwjgl.util.vector.Vector2f;

public final class Diableavionics_prototypeAssaultDrive {
    private enum Mode {
        ASSAULT_DRIVE,
        BLADE_RUSH
    }

    private static final String MODE_KEY = "diableavionics_prototype_systemMode";

    private static final float SPEED_BONUS = 250f;
    private static final float ACCEL_BONUS = 1500f;
    private static final float TURN_PENALTY = 0.5f;
    private static final float FLUX_CUTOFF = 0.99f;

    private Diableavionics_prototypeAssaultDrive() {
    }

    public static void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        if (!(stats.getEntity() instanceof ShipAPI ship)) return;

        switch (lockMode(ship)) {
            case ASSAULT_DRIVE:
                assaultDrive(ship, stats, id, state, effectLevel);
                break;
            case BLADE_RUSH:
                Diableavionics_prototypeBladeRush.apply(stats, id, state, effectLevel);
                break;
        }
    }

    public static void unapply(MutableShipStatsAPI stats, String id) {
        if (stats.getEntity() instanceof ShipAPI) {
            stats.getEntity().removeCustomData(MODE_KEY);
        }
        unapplyAssaultDrive(stats, id);
        Diableavionics_prototypeBladeRush.unapply(stats, id);
    }

    private static Mode lockMode(ShipAPI ship) {
        Object stored = ship.getCustomData().get(MODE_KEY);
        if (stored instanceof Mode) return (Mode) stored;

        Mode mode = Diableavionics_prototypeState.isDroneAlive(ship) ? Mode.ASSAULT_DRIVE : Mode.BLADE_RUSH;
        ship.setCustomData(MODE_KEY, mode);
        return mode;
    }

    private static void assaultDrive(ShipAPI ship, MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        stats.getMaxSpeed().modifyFlat(id, SPEED_BONUS * effectLevel);
        stats.getAcceleration().modifyFlat(id, ACCEL_BONUS * effectLevel);
        stats.getDeceleration().modifyFlat(id, ACCEL_BONUS * effectLevel);
        stats.getMaxTurnRate().modifyMult(id, 1f - TURN_PENALTY * effectLevel);

        if (state != State.OUT) {
            ship.blockCommandForOneFrame(ShipCommand.DECELERATE);
            ship.blockCommandForOneFrame(ShipCommand.ACCELERATE_BACKWARDS);
            ship.giveCommand(ShipCommand.ACCELERATE, new Vector2f(0f, 1f), -1);
        }

        ship.getEngineController().extendFlame(id, 2f * effectLevel, 0.5f * effectLevel, effectLevel);

        if (state == State.ACTIVE && ship.getFluxTracker().getFluxLevel() >= FLUX_CUTOFF) {
            ship.getSystem().deactivate();
        }
    }

    private static void unapplyAssaultDrive(MutableShipStatsAPI stats, String id) {
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
        stats.getMaxTurnRate().unmodify(id);
    }
}
