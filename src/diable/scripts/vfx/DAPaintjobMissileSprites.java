package diable.scripts.vfx;

import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MissileRenderDataAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** handles sprites for paintjob missiles**/
//public instead of package private in accordance with the package restructuring
public final class DAPaintjobMissileSprites {
    private static final String LOADED_KEY = "diableavionics_carina_loaded_missiles";
    private static final String MISSILES = "graphics/carinasentinel/missiles/";
    private static final String BOOSTER = "diableavionics_booster_proj";
    private static final String STOCK_BOOSTER = "graphics/da/ships/arbitrator/diableavionics_arbitratorBoosterB.png";
    private static final String ARCTIC_BOOSTER = "graphics/arctic/ships/arbitrator/diableavionics_arbitratorBooster.png";
    private static final String PFID_BOOSTER = "graphics/PFID/ships/arbitrator/diableavionics_arbitratorBoosterB.png";
    private static final String PFID_DEEP_STRIKE = "graphics/PFID/ships/station/diableavionics_deepStrikeM.png";
    private static final Map<String, String> SPRITES = Map.ofEntries(
            Map.entry("diableavionics_deepStrikeM",
                    "graphics/carinasentinel/ships/station/diableavionics_deepStrikeM.png"),
            Map.entry("diableavionics_banishmirv", MISSILES + "diableavionics_banishmirv.png"),
            Map.entry("diableavionics_magicmissile", MISSILES + "diableavionics_magicmissile.png"),
            Map.entry("diableavionics_micromissile", MISSILES + "diableavionics_micromissile.png"),
            Map.entry("diableavionics_itanomissile", MISSILES + "diableavionics_micromissile.png"),
            Map.entry("diableavionics_virtuousmissile", MISSILES + "diableavionics_micromissile.png"),
            Map.entry("diableavionics_plover", MISSILES + "diableavionics_plover.png"),
            Map.entry("diableavionics_thrushmirv", MISSILES + "diableavionics_thrush.png"),
            Map.entry("diableavionics_thunderbolt", MISSILES + "diableavionics_thunderbolt.png"),
            Map.entry(BOOSTER,
                    "graphics/carinasentinel/ships/arbitrator/diableavionics_arbitratorBoosterB.png")
    );

    private DAPaintjobMissileSprites() {}

    private static String missileFamily(ShipAPI ship, boolean carina) {
        if (carina) return "carinasentinel";
        if (DAPFIDEngineVisuals.isPFID(ship)) return "PFID";
        if (ship != null && ship.isFighter() && ship.getHullSpec() != null
                && "diableavionics_arbitrator".equals(ship.getHullSpec().getHullId())
                && DACarinaSentinelVisuals.hasPaintjob(ship, "arctic")) return "arctic";
        return null;
    }

    public static void apply(MissileAPI missile, ShipAPI launchingShip) {
        if (missile == null || missile.getProjectileSpecId() == null) return;
        ShipAPI source = missile.getSource();
        if (source == null) source = launchingShip;
        String family = missileFamily(source, DACarinaSentinelVisuals.isCarina(source));
        String texture = texture(missile.getProjectileSpecId(), family);
        if (texture == null) return;
        missile.getSpriteAPI().setTexture(texture);
    }
    public static void updateLoaded(ShipAPI ship, boolean carina) {
        LoadedState state = (LoadedState) ship.getCustomData().get(LOADED_KEY);
        String family = missileFamily(ship, carina);
        if (state != null && !state.family.equals(family)) {
            for (LoadedSprite original : state.originals) original.sprite.setTexture(original.texture);
            ship.removeCustomData(LOADED_KEY);
            state = null;
        }
        if (family == null) return;
        List<WeaponAPI> weapons = ship.getAllWeapons();
        if (weapons == null || weapons.isEmpty()) return;
        if (state == null) {
            state = new LoadedState(family);
            ship.setCustomData(LOADED_KEY, state);
        }
        for (WeaponAPI weapon : weapons) {
            if (!state.weapons.add(weapon)) continue;
            //MagicLib's weapon paintjobs miss these sprites
            List<MissileRenderDataAPI> loaded = weapon.getMissileRenderData();
            if (loaded == null) continue;
            for (MissileRenderDataAPI data : loaded) {
                String id = data.getMissileSpecId();
                String texture = texture(id, family);
                if (texture == null) continue;
                SpriteAPI sprite = data.getSprite();
                state.originals.add(new LoadedSprite(sprite, BOOSTER.equals(id) ? STOCK_BOOSTER :
                        texture.replace("graphics/" + family + "/", "graphics/da/")));
                sprite.setTexture(texture);
            }
        }
    }

    private static String texture(String projectileId, String family) {
        if (projectileId == null) return null;
        if ("carinasentinel".equals(family)) return SPRITES.get(projectileId);
        if ("PFID".equals(family)) {
            if (BOOSTER.equals(projectileId)) return PFID_BOOSTER;
            if ("diableavionics_deepStrikeM".equals(projectileId)) return PFID_DEEP_STRIKE;
        }
        if ("arctic".equals(family) && BOOSTER.equals(projectileId)) return ARCTIC_BOOSTER;
        return null;
    }

    private record LoadedSprite(SpriteAPI sprite, String texture) {}
    // set per ship in custom data to avoid gc leaks in the static map
    private static final class LoadedState {
        final String family;
        LoadedState(String family) { this.family = family; }
        final Set<WeaponAPI> weapons = Collections.newSetFromMap(new IdentityHashMap<>());
        final List<LoadedSprite> originals = new ArrayList<>();
    }
}
