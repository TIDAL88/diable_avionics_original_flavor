package diable.scripts.systems;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import static diable.scripts.util.Diableavionics_stringsManager.txt;
import java.awt.Color;

public class Diableavionics_temporalShellStats extends BaseShipSystemScript {

    
    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {

        final int TURN_ACC_BUFF = 60;
        final int TURN_RATE_BUFF = 0;
        final int ACCEL_BUFF = 200;
        final int DECCEL_BUFF = 200;
        final int SPEED_BUFF = 145;
        final int TIME_BUFF = 325;
        boolean player;
        if (stats.getEntity() instanceof ShipAPI ship) {
            player = ship == Global.getCombatEngine().getPlayerShip();
            id = id + "_" + ship.getId();
        } else {
            return;
        }
        
        //ship can reorient
        stats.getTurnAcceleration().modifyPercent(id, TURN_ACC_BUFF * effectLevel);
        stats.getMaxTurnRate().modifyPercent(id, TURN_RATE_BUFF * effectLevel);
        
        //ship can slightly jump forward
        stats.getMaxSpeed().modifyPercent(id, SPEED_BUFF * effectLevel);
        stats.getAcceleration().modifyPercent(id, ACCEL_BUFF);
        stats.getDeceleration().modifyPercent(id, DECCEL_BUFF);
        
        //time drif
        stats.getTimeMult().modifyPercent(id, TIME_BUFF * effectLevel);
        
        if (player) {
            //player go half speed
            float playerTimeMult = 1-(0.5f*effectLevel);
            Global.getCombatEngine().getTimeMult().modifyMult(id, playerTimeMult);
        } else {
            Global.getCombatEngine().getTimeMult().unmodify(id);
        }

        ship.getEngineController().fadeToOtherColor(this, Color.CYAN, new Color(0,0,0,0), effectLevel, 0.5f);
        ship.getEngineController().extendFlame(this, -0.25f, -0.25f, -0.25f);
        
    }
    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {
        stats.getMaxTurnRate().unmodify(id);
        stats.getTurnAcceleration().unmodify(id);
        
        stats.getMaxSpeed().unmodify(id);
        stats.getAcceleration().unmodify(id);
        stats.getDeceleration().unmodify(id);
        
        stats.getTimeMult().unmodify(id);
        Global.getCombatEngine().getTimeMult().unmodify(id);
    }
    
    private final String TXT = txt("drift");
    @Override
    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData(TXT, false);
        }
        return null;
    }
}