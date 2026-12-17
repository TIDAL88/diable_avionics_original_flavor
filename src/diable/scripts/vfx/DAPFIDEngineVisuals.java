package diable.scripts.vfx;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import org.json.JSONException;
import org.json.JSONObject;
import org.magiclib.paintjobs.MagicPaintjobManager;
import org.magiclib.paintjobs.MagicPaintjobSpec;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Extends the game's existing flames while PFID ships are under forward thrust. */
public class DAPFIDEngineVisuals extends BaseEveryFrameCombatPlugin {
    private static final String CONFIG = "data/config/pfid_engine_profiles.json";
    private static final String LENGTH_EFFECT = "diableavionics_pfid_flame_length";
    private static final float EXTEND_TIME = 0.12f;
    private static final float RELEASE_TIME = 0.25f;
    private static final Map<String, List<MagicPaintjobSpec>> fighterPaintjobs = new HashMap<>();
    private static final Map<String, Integer> fighterTextureIds = new HashMap<>();
    private CombatEngineAPI engine;
    private float shipLengthBonus;
    private float fighterLengthBonus;

    @Override
    public void init(CombatEngineAPI engine) {
        fighterPaintjobs.clear();
        fighterTextureIds.clear();
        this.engine = null;
        if (engine == null) return;
        try {
            JSONObject config = Global.getSettings().loadJSON(CONFIG, "diableavionics");
            shipLengthBonus = readLengthBonus(config, "shipLengthBonus");
            fighterLengthBonus = readLengthBonus(config, "fighterLengthBonus");
            this.engine = engine;
        } catch (Exception ex) {
            Global.getLogger(DAPFIDEngineVisuals.class).error(
                    "PFID exhaust disabled for this combat. Check " + CONFIG, ex);
        }
    }

    private static float readLengthBonus(JSONObject config, String key) throws JSONException {
        float bonus = (float) config.getDouble(key);
        if (!Float.isFinite(bonus) || bonus < 0f) {
            throw new IllegalArgumentException("Invalid PFID flame length bonus: " + key);
        }
        return bonus;
    }

    static boolean isPFID(ShipAPI ship) {
        if (ship == null) return false;
        if (DAPaintjobDeepStrikeSprites.isPFIDPod(ship)) return true;
        if (DAPaintjobDroneSprites.isPFIDDrone(ship)) return true;
        if (ship.getVariant() != null) {
            MagicPaintjobSpec paintjob = MagicPaintjobManager.getCurrentShipPaintjob(ship.getVariant());
            if (paintjob != null && "PFID".equals(paintjob.getPaintjobFamily())) return true;
        }
        if (!ship.isFighter() || ship.getHullSpec() == null) return false;
        SpriteAPI sprite = ship.getSpriteAPI();
        if (sprite == null) return false;
        int textureId = sprite.getTextureId();
        if (textureId == 0) return false;
        for (MagicPaintjobSpec paintjob : fighterPaintjobs.computeIfAbsent(ship.getHullSpec().getHullId(),
                id -> MagicPaintjobManager.getPaintjobsForHull(id, true, true))) {
            if (!"PFID".equals(paintjob.getPaintjobFamily())) continue;
            Integer paintedTextureId = fighterTextureIds.computeIfAbsent(paintjob.getSpriteId(),
                    DAPFIDEngineVisuals::getLoadedTextureId);
            if (paintedTextureId != null && paintedTextureId == textureId) return true;
        }
        return false;
    }

    private static Integer getLoadedTextureId(String spriteId) {
        SpriteAPI sprite = Global.getSettings().getSprite(spriteId);
        int textureId = sprite == null ? 0 : sprite.getTextureId();
        // A texture that isn't ready yet should be checked again next time.
        return textureId == 0 ? null : textureId;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (engine == null || engine.isPaused()) return;
        for (ShipAPI ship : engine.getShips()) {
            if (!ship.isAlive() || ship.isPhased()) continue;
            ShipEngineControllerAPI controller = ship.getEngineController();
            if (controller == null || !controller.isAccelerating() || controller.isFlamedOut() || !isPFID(ship)) continue;

            ShipSystemAPI system = ship.getSystem();
            // Temporal Shell already shortens its flames. Let that effect take over.
            if (system != null && system.isOn() && "diableavionics_temporalshell".equals(system.getId())) continue;

            float bonus = ship.isFighter() || ship.isDrone() ? fighterLengthBonus : shipLengthBonus;
            if (bonus > 0f) {
                // extendFlame() also registers width and glow shifts. Submit only the length shift.
                controller.getExtendLengthFraction().shift(LENGTH_EFFECT, bonus, EXTEND_TIME, RELEASE_TIME, 1f);
            }
            // When thrust or the paintjob ends, the unrefreshed shift fades out and removes itself.
        }
    }

}
