package diable.scripts.vfx;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import org.magiclib.paintjobs.MagicPaintjobManager;
import org.magiclib.paintjobs.MagicPaintjobSpec;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class DAPaintjobFamily {
    static final List<String> SUPPORTED = List.of("carinasentinel", "PFID", "arctic", "DRA",
            "lilium", "royalblue", "snowblast", "sunrise", "ornate");

    // MagicLib can paint fighters without tagging their shared variant. Cache by
    // hull and current texture so a later swap is detected without retaining ships.
    private static final Map<String, Map<Integer, String>> fighterFamilies = new HashMap<>();

    private DAPaintjobFamily() {}

    static void reset() {
        fighterFamilies.clear();
    }

    static String of(ShipAPI ship) {
        if (ship == null) return null;
        String pod = DAPaintjobDeepStrikeSprites.podFamily(ship);
        if (pod != null) return pod;
        if (DAPaintjobDroneSprites.isCarinaDrone(ship)) return "carinasentinel";
        if (DAPaintjobDroneSprites.isPFIDDrone(ship)) return "PFID";
        if (ship.getVariant() != null) {
            MagicPaintjobSpec spec = MagicPaintjobManager.getCurrentShipPaintjob(ship.getVariant());
            if (spec != null) return spec.getPaintjobFamily();
        }
        if (!ship.isFighter() || ship.getHullSpec() == null) return null;
        String hullId = ship.getHullSpec().getHullId();
        SpriteAPI sprite = ship.getSpriteAPI();
        if (hullId == null || sprite == null || sprite.getTextureId() == 0) return null;
        int texture = sprite.getTextureId();
        Map<Integer, String> families = fighterFamilies.computeIfAbsent(hullId, id -> new HashMap<>());
        if (!families.containsKey(texture)) {
            String family = null;
            for (MagicPaintjobSpec spec : MagicPaintjobManager.getPaintjobsForHull(hullId, true, true)) {
                if (spec.getPaintjobFamily() == null || !SUPPORTED.contains(spec.getPaintjobFamily())) continue;
                SpriteAPI painted = Global.getSettings().getSprite(spec.getSpriteId());
                if (painted != null && painted.getTextureId() == texture) {
                    family = spec.getPaintjobFamily();
                    break;
                }
            }
            families.put(texture, family);
        }
        return families.get(texture);
    }
}
