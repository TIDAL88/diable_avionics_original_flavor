package diable.scripts.vfx;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MissileRenderDataAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Per-instance textures for both loaded and launched missiles. */
public final class DAPaintjobMissileSprites {
    private static final String LOADED_KEY = "diableavionics_carina_loaded_missiles";
    private static final String BOOSTER = "ships/arbitrator/diableavionics_arbitratorBooster";
    private static final String DEEP_STRIKE = "ships/station/diableavionics_deepStrikeM";
    private static final String MISSILE = "missiles/diableavionics_";
    private static final Map<String, Map<String, Texture>> SPRITES = new HashMap<>();

    private record Texture(String stock, String painted) {}

    private DAPaintjobMissileSprites() {}

    public static void loadTextures() {
        SPRITES.clear();
        for (String family : DAPaintjobFamily.SUPPORTED) {
            SPRITES.put(family, new HashMap<>());
            boolean boosterB = family.equals("carinasentinel") || family.equals("PFID");
            register(family, BOOSTER + "B", boosterB ? BOOSTER + "B" : BOOSTER, "booster_proj");
            if (boosterB || family.equals("arctic")) {
                register(family, DEEP_STRIKE, DEEP_STRIKE, "deepStrikeM");
            }
            if (family.equals("PFID") || family.equals("ornate")) continue;

            missile(family, "banishmirv", "banishmirv");
            missile(family, "magicmissile", "magicmissile");
            missile(family, "micromissile", "micromissile", "itanomissile", "virtuousmissile");
            missile(family, "plover", "plover");
            missile(family, "thrush", "thrushmirv");
            missile(family, "thunderbolt", "thunderbolt");
            if (!family.equals("snowblast") && !family.equals("carinasentinel")) {
                missile(family, "banishwarhead", "banishwarhead", "cicada_shot", "virtuousGrenade_shot");
            }
            if (family.equals("DRA")) {
                missile(family, "lazyhornhole", "lazyhorn_shot");
                missile(family, "srabmissile", "srab_shot");
            }
        }
    }

    private static void missile(String family, String name, String... ids) {
        register(family, MISSILE + name, MISSILE + name, ids);
    }

    private static void register(String family, String original, String replacement, String... ids) {
        String path = "graphics/" + family + "/" + replacement + ".png";
        try {
            Global.getSettings().loadTexture(path);
        } catch (IOException ex) {
            Global.getLogger(DAPaintjobMissileSprites.class).warn("Keeping stock missile for " + path, ex);
            return;
        }
        Texture texture = new Texture("graphics/da/" + original + ".png", path);
        for (String id : ids) SPRITES.get(family).put("diableavionics_" + id, texture);
    }

    public static void apply(MissileAPI missile, ShipAPI launchingShip) {
        if (missile == null) return;
        String id = missile.getProjectileSpecId();
        if (id == null || !id.startsWith("diableavionics_")) return;
        ShipAPI source = missile.getSource();
        if (source == null) source = launchingShip;
        Map<String, Texture> sprites = SPRITES.get(DAPaintjobFamily.of(source));
        if (sprites == null) return;
        Texture texture = sprites.get(id);
        if (texture == null) return;
        SpriteAPI sprite = missile.getSpriteAPI();
        if (sprite != null) sprite.setTexture(texture.painted);
    }

    static void updateLoaded(ShipAPI ship, String family) {
        LoadedState state = (LoadedState) ship.getCustomData().get(LOADED_KEY);
        if (state != null && !state.family.equals(family)) {
            for (LoadedSprite original : state.originals) original.sprite.setTexture(original.texture);
            ship.removeCustomData(LOADED_KEY);
            state = null;
        }
        Map<String, Texture> sprites = SPRITES.get(family);
        if (sprites == null) return;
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
                Texture texture = sprites.get(data.getMissileSpecId());
                if (texture == null) continue;
                SpriteAPI sprite = data.getSprite();
                if (sprite == null) continue;
                state.originals.add(new LoadedSprite(sprite, texture.stock));
                sprite.setTexture(texture.painted);
            }
        }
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
