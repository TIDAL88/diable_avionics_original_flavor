package diable.scripts.campaign.gulf;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import diable.scripts.campaign.fleets.DAFleetBuilder;
import diable.scripts.campaign.fleets.DAFleetJson;
import org.json.JSONException;
import org.lwjgl.util.vector.Vector2f;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class DiableGulfPart2Encounter {

    public static final String FLEET_ID = "diableavionics_gulf_part2_encounter_fleet";
    public static final String SITE_FLEET_MEMKEY = "$da_gulf_part2_encounter_fleet";
    private static final float SPAWN_DISTANCE = 850f;
    private static final String ROSTER = "gulf_part2";

    private DiableGulfPart2Encounter() {}

    public static CampaignFleetAPI getOrCreateFleet(SectorEntityToken site) {
        if (site == null || site.getContainingLocation() == null || Global.getSector() == null) {
            return null;
        }
        if (Global.getSector().getMemoryWithoutUpdate()
                .getBoolean(DiableGulfPart2Intel.COMPLETE_MEMKEY)) {
            return null;
        }

        CampaignFleetAPI existing = findFleet(site);
        if (isUsable(existing)) {
            site.getMemoryWithoutUpdate().set(SITE_FLEET_MEMKEY, existing);
            prepareForDialog(existing);
            return existing;
        }

        removeFleet(site);

        CampaignFleetAPI fleet;
        try {
            fleet = DAFleetBuilder.create(ROSTER);
        } catch (IOException | JSONException ex) {
            throw new IllegalStateException("Unable to create Gulf II escorts", ex);
        }
        fleet.getCommander().getMemoryWithoutUpdate().set("$exceptionalSleeperPodOfficer", true);
        fleet.setId(FLEET_ID);
        fleet.setNoAutoDespawn(true);
        configureMemory(fleet);

        LocationAPI location = site.getContainingLocation();
        location.addEntity(fleet);
        placeBeyondStation(fleet, site);
        prepareForDialog(fleet);
        site.getMemoryWithoutUpdate().set(SITE_FLEET_MEMKEY, fleet);

        return fleet;
    }

    public static CampaignFleetAPI findFleet(SectorEntityToken site) {
        if (site == null) return null;

        Object stored = site.getMemoryWithoutUpdate().get(SITE_FLEET_MEMKEY);
        if (stored instanceof CampaignFleetAPI && isUsable((CampaignFleetAPI) stored)) {
            return (CampaignFleetAPI) stored;
        }

        LocationAPI location = site.getContainingLocation();
        if (location == null) return null;
        for (CampaignFleetAPI fleet : location.getFleets()) {
            if (fleet == null || fleet.isPlayerFleet()) continue;
            if (FLEET_ID.equals(fleet.getId())
                    || fleet.getMemoryWithoutUpdate()
                    .getBoolean(DiableGulfPart2Intel.DEFENDER_MEMKEY)) {
                if (isUsable(fleet)) return fleet;
            }
        }
        return null;
    }

    public static void prepareForDialog(CampaignFleetAPI fleet) {
        if (fleet == null) return;
        fleet.setDoNotAdvanceAI(true);
        fleet.clearAssignments();
        fleet.setVelocity(0f, 0f);
    }

    public static void resumeIntercept(CampaignFleetAPI fleet) {
        if (!isUsable(fleet) || Global.getSector() == null
                || Global.getSector().getPlayerFleet() == null) {
            return;
        }

        fleet.setDoNotAdvanceAI(false);
        fleet.clearAssignments();
        fleet.addAssignment(
                FleetAssignment.INTERCEPT,
                Global.getSector().getPlayerFleet(),
                Float.MAX_VALUE,
                "intercepting your fleet"
        );
    }

    public static void removeFleet(SectorEntityToken site) {
        if (site == null) return;

        LocationAPI location = site.getContainingLocation();
        if (location != null) {
            List<CampaignFleetAPI> fleets = new ArrayList<CampaignFleetAPI>(location.getFleets());
            for (CampaignFleetAPI fleet : fleets) {
                if (fleet == null || fleet.isPlayerFleet()) continue;
                if (FLEET_ID.equals(fleet.getId())
                        || fleet.getMemoryWithoutUpdate()
                        .getBoolean(DiableGulfPart2Intel.DEFENDER_MEMKEY)) {
                    location.removeEntity(fleet);
                }
            }
        }
        site.getMemoryWithoutUpdate().unset(SITE_FLEET_MEMKEY);
    }

    private static void configureMemory(CampaignFleetAPI fleet) {
        fleet.getMemoryWithoutUpdate().set(DiableGulfPart2Intel.DEFENDER_MEMKEY, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_ALWAYS_PURSUE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MAKE_PREVENT_DISENGAGE, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_FIGHT_TO_THE_LAST, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_DO_NOT_IGNORE_PLAYER, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_JUMP, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_REP_IMPACT, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_NO_SHIP_RECOVERY, true);
        fleet.getMemoryWithoutUpdate().set(MemFlags.MEMORY_KEY_MISSION_IMPORTANT, true);
        fleet.getMemoryWithoutUpdate().set("$nex_noKeepSMods", true);
    }

    //the same commander flies the station
    public static PersonAPI createStationCommander() {
        try {
            var commander = DAFleetBuilder.createCommander(ROSTER, DAFleetJson.load(ROSTER));
            commander.getMemoryWithoutUpdate().set("$exceptionalSleeperPodOfficer", true);
            return commander;
        } catch (IOException | JSONException ex) {
            throw new IllegalStateException("Invalid Gulf II station commander", ex);
        }
    }

    private static void placeBeyondStation(CampaignFleetAPI fleet, SectorEntityToken site) {
        Vector2f siteLocation = site.getLocation();
        Vector2f playerLocation = Global.getSector().getPlayerFleet() == null
                ? null
                : Global.getSector().getPlayerFleet().getLocation();

        float x = 1f;
        float y = 0f;
        if (playerLocation != null) {
            x = siteLocation.x - playerLocation.x;
            y = siteLocation.y - playerLocation.y;
            float length = (float) Math.sqrt(x * x + y * y);
            if (length > 0.001f) {
                x /= length;
                y /= length;
            } else {
                x = 1f;
                y = 0f;
            }
        }

        fleet.setLocation(
                siteLocation.x + x * SPAWN_DISTANCE,
                siteLocation.y + y * SPAWN_DISTANCE
        );
    }

    private static boolean isUsable(CampaignFleetAPI fleet) {
        return fleet != null
                && !fleet.isEmpty()
                && !fleet.isDespawning()
                && fleet.getContainingLocation() != null;
    }
}
