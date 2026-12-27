package diable.scripts.campaign.gulf;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import diable.scripts.campaign.fleets.DAOfficerFactory;
import diable.scripts.campaign.fleets.DAFleetValidator;
import org.json.JSONException;
import org.json.JSONObject;
import org.lwjgl.util.vector.Vector2f;
import second_in_command.SCData;
import second_in_command.SCUtils;
import second_in_command.specs.SCOfficer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The station starts the dialog. The escorts are a regular campaign fleet.
 * <p>
 * DiableGulfPart2CombatPlugin jumps the Classic station in later.
 */
public final class DiableGulfPart2FleetFactory {

    public static final String FLEET_ID = "diableavionics_gulf_part2_encounter_fleet";
    public static final String SITE_FLEET_MEMKEY = "$da_gulf_part2_encounter_fleet";
    private static final String FLEET_NAME = "Unknown";

    private static final float SPAWN_DISTANCE = 850f;
    private static final String STATION_CAPTAIN_KEY = "station";
    private static final String FLEET_SKILLS_KEY = "fleet_commander_skills";

    private static final FleetEntry[] FLEET = {
            new FleetEntry(
                    "diableavionics_gulf2_coanda",
                    "Advanced Escort Alpha",
                    "diableavionics_coanda"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_coanda",
                    "Advanced Escort Beta",
                    "diableavionics_coanda"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_coanda",
                    "Advanced Escort Gamma",
                    "diableavionics_coanda"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_coanda",
                    "Advanced Escort Delta",
                    "diableavionics_coanda"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_minigust_valiant",
                    "Advanced Escort Epsilon",
                    "diableavionics_miniGust"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_minigust_valiant",
                    "Advanced Escort Zeta",
                    "diableavionics_miniGust"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_minigust_valiant",
                    "Advanced Escort Eta",
                    "diableavionics_miniGust"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_minigust_valiant",
                    "Advanced Escort Theta",
                    "diableavionics_miniGust"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_minigust_strife",
                    "Advanced Escort Iota",
                    "diableavionics_miniGust"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_vapor",
                    "Advanced Escort Kappa",
                    "diableavionics_vapor"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_vapor",
                    "Advanced Escort Lambda",
                    "diableavionics_vapor"
            ),
            new FleetEntry(
                    "diableavionics_gulf2_vapor",
                    "Advanced Escort Mu",
                    "diableavionics_vapor"
            )
    };

    private static JSONObject officerConfig;

    private DiableGulfPart2FleetFactory() {
    }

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
            existing.setName(FLEET_NAME);
            site.getMemoryWithoutUpdate().set(SITE_FLEET_MEMKEY, existing);
            prepareForDialog(existing);
            return existing;
        }

        removeFleet(site);

        CampaignFleetAPI fleet = Global.getFactory().createEmptyFleet(
                DiableGulfPart2Intel.ENEMY_FACTION_ID,
                "task_force",
                true
        );
        if (fleet == null) return null;

        fleet.setId(FLEET_ID);
        fleet.setName(FLEET_NAME);
        fleet.setNoFactionInName(true);
        fleet.setFaction(DiableGulfPart2Intel.ENEMY_FACTION_ID, true);
        fleet.setNoAutoDespawn(true);
        fleet.setTransponderOn(true);
        fleet.setCommander(createStationCommander());

        FleetMemberAPI flagship = null;

        for (FleetEntry entry : FLEET) {
            FleetMemberAPI member = fleet.getFleetData().addFleetMember(entry.variantId);
            member.setShipName(entry.shipName);

            PersonAPI pilot = createOfficer(entry.captainType, false);
            member.setCaptain(pilot);
            member.getRepairTracker().setMothballed(false);
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());

            if (flagship == null) flagship = member;
        }

        fleet.getFleetData().setFlagship(flagship);

        fleet.getFleetData().sort();
        fleet.forceSync();
        fleet.updateCounts();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
        }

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
        PersonAPI commander = createOfficer(STATION_CAPTAIN_KEY, true);
        try {
            var skills = DAFleetValidator.skills(getOfficerConfig().getJSONObject(FLEET_SKILLS_KEY), "Gulf II command");
            DAOfficerFactory.applySkills(commander, commander.getStats().getLevel(), skills, false);
        } catch (JSONException ex) {
            throw new IllegalStateException("Invalid Gulf II command profile", ex);
        }
        commander.getMemoryWithoutUpdate().set("$exceptionalSleeperPodOfficer", true);
        return commander;
    }

    private static PersonAPI createOfficer(String specKey, boolean fleetCommander) {
        try {
            JSONObject officers = getOfficerConfig();
            JSONObject config = officers.getJSONObject(specKey);
            String faction = config.optString("officer_faction", DiableGulfPart2Intel.ENEMY_FACTION_ID);
            JSONObject profile = new JSONObject()
                    .put("faction", faction)
                    .put("rank", fleetCommander ? Ranks.SPACE_COMMANDER : Ranks.SPACE_LIEUTENANT)
                    .put("post", fleetCommander ? Ranks.POST_FLEET_COMMANDER : Ranks.POST_OFFICER)
                    .put("personality", config.optString("officer_personality", "steady"))
                    .put("level", config.getInt("officer_level"))
                    .put("skills", config.getJSONObject("officer_skills"));
            //leave missing fields to the faction
            if (officers.has("identity")) {
                JSONObject identity = officers.getJSONObject("identity");
                for (String field : List.of("first_name", "last_name", "gender", "portrait")) {
                    if (identity.has(field)) profile.put(field, identity.get(field));
                }
            }
            //keep the skills they get from their faction
            var pilot = DAOfficerFactory.create(null, profile, "Gulf II / " + specKey, false);
            pilot.setFaction(faction);
            return pilot;
        } catch (JSONException ex) {
            throw new IllegalStateException("Invalid Gulf II officer " + specKey, ex);
        }
    }

    private static JSONObject getOfficerConfig() {
        if (officerConfig != null) return officerConfig;

        try {
            officerConfig = DAFleetValidator.load("gulf_part2");
            return officerConfig;
        } catch (IOException | JSONException ex) {
            throw new IllegalStateException(
                    "Unable to load Gulf Part II officer templates",
                    ex
            );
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
        if (Global.getSettings().getModManager().isModEnabled("second_in_command")) applySecondInCommandLoadout(fleet);
    }

    private static boolean isUsable(CampaignFleetAPI fleet) {
        return fleet != null
                && !fleet.isEmpty()
                && !fleet.isDespawning()
                && fleet.getContainingLocation() != null;
    }

    private static void applySecondInCommandLoadout(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return;
        }
        try {
            fleet.addTag("sc_do_not_generate_skills");
            SCData data = SCUtils.getFleetData(fleet);
            clearExistingOfficers(data);
            addOfficer(data, fleet, 0, "sc_technology",
                    "sc_technology_flux_regulation",
                    "sc_technology_unlocked_engines",
                    "sc_technology_advanced_weaponry",
                    "sc_technology_reinforced_grid",
                    "sc_technology_optimised_shields",
                    "sc_technology_focused_lenses");
            addOfficer(data, fleet, 1, "sc_warfare",
                    "sc_warfare_iron_sight",
                    "sc_warfare_reserve_thrusters",
                    "sc_warfare_stabilised_targeting",
                    "sc_warfare_surefire_impact",
                    "sc_warfare_tenacity",
                    "sc_warfare_overwhelming_force");
            addOfficer(data, fleet, 2, "sc_smallcraft",
                    "sc_smallcraft_wolfpack_tactics",
                    "sc_smallcraft_safe_recovery",
                    "sc_smallcraft_coordinated_maneuvers",
                    "sc_smallcraft_jumpstart",
                    "sc_smallcraft_leader_of_the_pack",
                    "sc_smallcraft_quick_as_the_wind");
            Global.getLogger(DiableGulfPart2FleetFactory.class).info("Succesfully applied Second in Command Officers");
        } catch (Throwable ex) {
            Global.getLogger(DiableGulfPart2FleetFactory.class).info("Failed to apply Second In Command officers to Gulf Station.", ex);
        }
    }

    private static void clearExistingOfficers(SCData data) {
        if (data == null) {
            return;
        }
        for (SCOfficer officer : data.getOfficersInFleet()) {
            if (officer != null) {
                data.removeOfficerFromFleet(officer);
            }
        }
    }

    private static void addOfficer(SCData data, CampaignFleetAPI fleet, int slotIndex, String aptitudeId, String... skillIds) {
        if (data == null || fleet == null) {
            return;
        }
        SCOfficer officer = SCUtils.createRandomSCOfficer(aptitudeId, fleet.getFaction(), new Random());
        officer.increaseLevel(9);
        if (skillIds != null) {
            for (String skillId : skillIds) {
                if (skillId != null && !skillId.isEmpty()) {
                    officer.addSkill(skillId);
                }
            }
        }
        data.addOfficerToFleet(officer);
        data.setOfficerInSlot(slotIndex, officer);
    }
    private record FleetEntry(String variantId, String shipName, String captainType) {
    }
}
