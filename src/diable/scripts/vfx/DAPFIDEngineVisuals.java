package diable.scripts.vfx;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

public class DAPFIDEngineVisuals extends BaseEveryFrameCombatPlugin {
    private static final String CONFIG = "data/config/pfid_engine_profiles.json";
    private static final String LENGTH_EFFECT = "diableavionics_pfid_flame_length";
    private static final float EXTEND_TIME = 0.12f;
    private static final float RELEASE_TIME = 0.25f;
    private CombatEngineAPI engine;
    private float shipLengthBonus;
    private float fighterLengthBonus;

    @Override
    public void init(CombatEngineAPI engine) {
        DAPaintjobFamily.reset();
        this.engine = null;
        if (engine == null) return;
        try {
            JSONObject config = Global.getSettings().loadJSON(CONFIG, "diableavionics");
            shipLengthBonus = readLengthBonus(config, "shipLengthBonus");
            fighterLengthBonus = readLengthBonus(config, "fighterLengthBonus");
            this.engine = engine;
        } catch (Exception ex) {
            Global.getLogger(DAPFIDEngineVisuals.class).error(
                    "Recompilers exhaust disabled for this combat. Check " + CONFIG, ex);
        }
    }

    private static float readLengthBonus(JSONObject config, String key) throws JSONException {
        float bonus = (float) config.getDouble(key);
        if (!Float.isFinite(bonus) || bonus < 0f) {
            throw new IllegalArgumentException("Invalid Recompilers flame length bonus: " + key);
        }
        return bonus;
    }

    static boolean isPFID(ShipAPI ship) {
        return "PFID".equals(DAPaintjobFamily.of(ship));
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (engine == null || engine.isPaused()) return;
        for (ShipAPI ship : engine.getShips()) {
            if (!ship.isAlive() || ship.isPhased()) continue;
            ShipEngineControllerAPI controller = ship.getEngineController();
            if (controller == null || !controller.isAccelerating() || controller.isFlamedOut() || !isPFID(ship)) continue;

            ShipSystemAPI system = ship.getSystem();
            //let Temporal Shell shorten the flames
            if (system != null && system.isOn() && "diableavionics_temporalshell".equals(system.getId())) continue;

            float bonus = ship.isFighter() || ship.isDrone() ? fighterLengthBonus : shipLengthBonus;
            if (bonus > 0f) {
                //extendFlame() would also change the width and glow
                controller.getExtendLengthFraction().shift(LENGTH_EFFECT, bonus, EXTEND_TIME, RELEASE_TIME, 1f);
            }
            //the shift fades on its own once we stop refreshing it
        }
    }

}
