package data.shipsystems.scripts;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import data.scripts.prototype.Diableavionics_prototypeState;
import data.shipsystems.scripts.prototype.Diableavionics_prototypeAssaultDrive;

public class Diableavionics_prototypeStats extends BaseShipSystemScript {
    private static final String NAME_ASSAULT_DRIVE = "ASSAULT DRIVE";
    private static final String NAME_BLADE_RUSH = "BLADE RUSH";

    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        switch (state) {
            case IN:
            case ACTIVE:
            case OUT:
                Diableavionics_prototypeAssaultDrive.apply(stats, id, state, effectLevel);
                break;
            default:
                break;
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        Diableavionics_prototypeAssaultDrive.unapply(stats, id);
    }

    @Override
    public String getInfoText(ShipSystemAPI system, ShipAPI ship) {
        return Diableavionics_prototypeState.isDroneAlive(ship) ? NAME_ASSAULT_DRIVE : NAME_BLADE_RUSH;
    }
}
