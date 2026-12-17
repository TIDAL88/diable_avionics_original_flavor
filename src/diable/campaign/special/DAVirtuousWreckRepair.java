package diable.campaign.special;

import com.fs.starfarer.api.campaign.listeners.DModRepairListener;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.util.Misc;

public final class DAVirtuousWreckRepair implements DModRepairListener {
    private static final String WRECK_HULL_ID = "diableavionics_virtuous_destroyed";
    private static final String BROKEN_FRAME = "diableavionics_virtuousBroken";
    private static final String DESTROYED_MOUNTS = "destroyed_mounts";

    @Override
    public void reportDModsRepaired(FleetMemberAPI member, ShipVariantAPI variant, int parts) {
        ShipHullSpecAPI wreckHull = variant.getHullSpec();
        String hullId = wreckHull.getHullId();
        if (!WRECK_HULL_ID.equals(hullId) && !(WRECK_HULL_ID + Misc.D_HULL_SUFFIX).equals(hullId)) {
            return;
        }

        // The built-in damage can prevent the D-mod count from reaching zero.
        // Even at zero, vanilla can restore the generated D-hull to the wreck skin.
        int builtInDamage = variant.hasHullMod(DESTROYED_MOUNTS) ? 1 : 0;
        if (DModManager.getNumDMods(variant) > builtInDamage) {
            return;
        }

        ShipHullSpecAPI restoredHull = wreckHull.getBaseHull();
        if (restoredHull == null) {
            return;
        }
        variant.setHullSpecAPI(restoredHull);
        variant.removeMod(BROKEN_FRAME);
        variant.removePermaMod(DESTROYED_MOUNTS);
        variant.removeMod(DESTROYED_MOUNTS);
    }
}
