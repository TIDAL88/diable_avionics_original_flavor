package diable.scripts.campaign.lastline;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import diable.plugins.campaign.LastLineFID;
import diable.campaign.special.Diableavionics_virtuousLoot;
import diable.scripts.campaign.fleets.DAFleetBuilder;
import diable.scripts.campaign.fleets.DAFleetJson;
import diable.scripts.campaign.fleets.DAFleetJson.Ship;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class LastLineGuardian {

    public static final String FLEET_ID = "diableavionics_last_line_fleet";
    public static final String FLEET_VERSION_MEMKEY =
            "$da_last_line_fleet_version";
    public static final String GUARDIAN_FLEET_MEMKEY =
            "$da_last_line_guardian";
    public static final int FLEET_VERSION = 31;

    private static final String NEX_AUTORESOLVE_STRENGTH_MULT_KEY =
            "$nex_autoresolve_strMult";
    //about 1000 FP for Nex autoresolve only
    //Sivie replaces NPC losses
    private static final float NEX_AUTORESOLVE_STRENGTH_MULT = 6f;
    private static final String NEX_NO_KEEP_SMODS_KEY = "$nex_noKeepSMods";
    private static final String ROSTER = "last_line";

    private LastLineGuardian() {}

    //the industry checks for missing escorts throughout the campaign
    private static final class Roster {
        static final JSONObject config;
        static final String virtuous;
        static final List<Ship> escorts;
        static final List<Ship> reinforcements;
        static final Ship successor;

        static {
            try {
                config = DAFleetJson.load(ROSTER);
                var flagship = DAFleetJson.flagship(ROSTER, config);
                virtuous = flagship.variant();
                escorts = DAFleetJson.ships(ROSTER, config, "ships", flagship.name());
                reinforcements = DAFleetJson.ships(ROSTER, config, "guardian_ships", flagship.name());
                String name = config.getString("guardian_flagship");
                var names = new HashSet<String>();
                for (var group : List.of(escorts, reinforcements)) {
                    for (var ship : group) {
                        if (ship.name() == null || !names.add(ship.name())) {
                            throw new JSONException("Guardian escorts need unique names: " + ship.variant());
                        }
                    }
                }
                successor = escorts.stream().filter(s -> name.equals(s.name())).findFirst()
                        .orElseThrow(() -> new JSONException("Missing guardian flagship " + name));
                if (successor.officer() == null) throw new JSONException("Missing pilot for " + name);
            } catch (IOException | JSONException ex) {
                throw new IllegalStateException("Invalid Last Line roster", ex);
            }
        }
    }

    public static String virtuousVariant() {
        return Roster.virtuous;
    }

    public static CampaignFleetAPI spawn(
            SectorEntityToken target,
            PersonAPI subject71
    ) {
        if (target == null || target.getContainingLocation() == null) {
            throw new IllegalArgumentException(
                    "The Last Line requires a valid campaign spawn target"
            );
        }
        if (subject71 == null) {
            throw new IllegalArgumentException(
                    "The Last Line requires Subject 71"
            );
        }

        CampaignFleetAPI fleet;
        try {
            fleet = DAFleetBuilder.create(ROSTER, Roster.config, subject71);
        } catch (JSONException ex) {
            throw new IllegalStateException("Unable to create The Last Line", ex);
        }
        configureFleetIdentity(fleet);
        fleet.getMemoryWithoutUpdate().set(FLEET_VERSION_MEMKEY, FLEET_VERSION);

        LocationAPI location = target.getContainingLocation();
        location.addEntity(fleet);
        fleet.setLocation(target.getLocation().x, target.getLocation().y);
        fleet.setFacing(target.getFacing());
        fleet.addAssignment(
                FleetAssignment.PATROL_SYSTEM,
                target,
                Float.MAX_VALUE
        );
        fleet.forceSync();
        return fleet;
    }

    private static void configureFleetIdentity(CampaignFleetAPI fleet) {
        fleet.setId(FLEET_ID);
        fleet.setNoAutoDespawn(true);
        fleet.getMemoryWithoutUpdate().set(
                NEX_AUTORESOLVE_STRENGTH_MULT_KEY,
                NEX_AUTORESOLVE_STRENGTH_MULT
        );
        fleet.getMemoryWithoutUpdate().set(NEX_NO_KEEP_SMODS_KEY, true);
        fleet.getMemoryWithoutUpdate().set(GUARDIAN_FLEET_MEMKEY, true);
        fleet.getMemoryWithoutUpdate().set(
                MemFlags.FLEET_INTERACTION_DIALOG_CONFIG_OVERRIDE_GEN,
                new LastLineFID()
        );
    }

    //after the simulation Sivie keeps replacing the escorts
    //the Virtuous and its special interactions are gone for good
    public static void convertToGuardianFleet(CampaignFleetAPI fleet) {
        if (fleet == null) return;

        boolean authoredFleet = FLEET_ID.equals(fleet.getId())
                || fleet.getMemoryWithoutUpdate().getInt(
                FLEET_VERSION_MEMKEY
        ) > 0;

        for (FleetMemberAPI member
                : new ArrayList<>(fleet.getFleetData().getMembersListCopy())) {
            if (member.getHullSpec() == null
                    || !member.getHullSpec().getBaseHullId()
                    .startsWith("diableavionics_virtuous")) {
                continue;
            }

            PersonAPI captain = member.getCaptain();
            if (captain != null) {
                fleet.getFleetData().removeOfficer(captain);
                captain.getMemoryWithoutUpdate().unset("$virtuous");
            }
            fleet.getFleetData().removeFleetMember(member);
        }

        removeVirtuousEncounterHooks(fleet);
        fleet.getMemoryWithoutUpdate().set(GUARDIAN_FLEET_MEMKEY, true);
        fleet.setDiscoverable(false);
        fleet.addTag(Tags.NEUTRINO);
        fleet.getMemoryWithoutUpdate().set(
                MemFlags.FLEET_FIGHT_TO_THE_LAST,
                true
        );
        fleet.getMemoryWithoutUpdate().set(
                NEX_AUTORESOLVE_STRENGTH_MULT_KEY,
                NEX_AUTORESOLVE_STRENGTH_MULT
        );
        fleet.getMemoryWithoutUpdate().set(NEX_NO_KEEP_SMODS_KEY, true);

        restore(fleet, Roster.reinforcements, presentNames(fleet));
        configureGuardianCommander(fleet);
        fleet.getFleetData().sort();
        if (authoredFleet) {
            DAFleetBuilder.finish(fleet);
            fleet.getMemoryWithoutUpdate().set(FLEET_VERSION_MEMKEY, FLEET_VERSION);
        } else {
            fleet.forceSync();
            fleet.updateCounts();
        }
    }

    public static void removeVirtuousEncounterHooks(CampaignFleetAPI fleet) {
        if (fleet == null) return;

        for (FleetEventListener listener
                : new ArrayList<>(fleet.getEventListeners())) {
            if (listener instanceof Diableavionics_virtuousLoot) {
                fleet.removeEventListener(listener);
            }
        }
        fleet.getMemoryWithoutUpdate().unset("$virtuous");
        fleet.getMemoryWithoutUpdate().unset(
                MemFlags.FLEET_INTERACTION_DIALOG_CONFIG_OVERRIDE_GEN
        );
    }

    public static void removeManagedStateForClassicFleet(
            CampaignFleetAPI fleet
    ) {
        if (fleet == null) return;

        fleet.getMemoryWithoutUpdate().unset(GUARDIAN_FLEET_MEMKEY);
        fleet.getMemoryWithoutUpdate().unset(
                NEX_AUTORESOLVE_STRENGTH_MULT_KEY
        );
        fleet.getMemoryWithoutUpdate().unset(NEX_NO_KEEP_SMODS_KEY);
        Object dialogOverride = fleet.getMemoryWithoutUpdate().get(
                MemFlags.FLEET_INTERACTION_DIALOG_CONFIG_OVERRIDE_GEN
        );
        if (dialogOverride instanceof LastLineFID) {
            fleet.getMemoryWithoutUpdate().unset(
                    MemFlags.FLEET_INTERACTION_DIALOG_CONFIG_OVERRIDE_GEN
            );
        }
    }

    private static boolean managed(CampaignFleetAPI fleet) {
        return fleet != null && fleet.getMemoryWithoutUpdate().getInt(FLEET_VERSION_MEMKEY) > 0
                && fleet.getMemoryWithoutUpdate().getBoolean(GUARDIAN_FLEET_MEMKEY);
    }

    private static Set<String> presentNames(CampaignFleetAPI fleet) {
        Set<String> names = new HashSet<>();
        for (var member : fleet.getFleetData().getMembersListCopy()) names.add(member.getShipName());
        return names;
    }

    public static boolean hasMissingAuthoredEscorts(CampaignFleetAPI fleet) {
        if (!managed(fleet)) return false;
        var names = presentNames(fleet);
        for (Ship ship : Roster.escorts) if (!names.contains(ship.name())) return true;
        if (isVirtuouslessGuardian(fleet)) {
            for (Ship ship : Roster.reinforcements) if (!names.contains(ship.name())) return true;
        }
        return false;
    }

    //several escorts use the same variant, tell them apart by name
    public static boolean restoreMissingAuthoredEscorts(CampaignFleetAPI fleet) {
        if (!managed(fleet)) return false;
        var names = presentNames(fleet);
        boolean restored = restore(fleet, Roster.escorts, names);
        if (isVirtuouslessGuardian(fleet)) {
            restored |= restore(fleet, Roster.reinforcements, names);
            configureGuardianCommander(fleet);
        }
        if (restored) {
            fleet.getFleetData().sort();
            fleet.forceSync();
            fleet.updateCounts();
        }
        return restored;
    }

    private static boolean restore(CampaignFleetAPI fleet, List<Ship> entries, Set<String> names) {
        boolean restored = false;
        for (Ship ship : entries) {
            if (!names.add(ship.name())) continue;
            try {
                var member = DAFleetBuilder.createMember(Roster.config, fleet.getFaction(), ship);
                fleet.getFleetData().addFleetMember(member);
                if (ship.officer() != null) fleet.getFleetData().addOfficer(member.getCaptain());
                member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
                restored = true;
            } catch (JSONException ex) {
                throw new IllegalStateException("Unable to restore " + ship.name(), ex);
            }
        }
        return restored;
    }

    private static boolean isVirtuouslessGuardian(CampaignFleetAPI fleet) {
        if (fleet == null
                || !fleet.getMemoryWithoutUpdate().getBoolean(
                GUARDIAN_FLEET_MEMKEY
        )) {
            return false;
        }
        for (FleetMemberAPI member
                : fleet.getFleetData().getMembersListCopy()) {
            if (member.getHullSpec() != null
                    && member.getHullSpec().getBaseHullId()
                    .startsWith("diableavionics_virtuous")) {
                return false;
            }
        }
        return true;
    }

    //the Maelstrom's D1 takes over for good
    private static void configureGuardianCommander(CampaignFleetAPI fleet) {
        FleetMemberAPI maelstrom = null;
        for (FleetMemberAPI member
                : fleet.getFleetData().getMembersListCopy()) {
            if (Roster.successor.name().equals(member.getShipName())) {
                maelstrom = member;
                break;
            }
        }
        if (maelstrom == null || maelstrom.getCaptain() == null) return;

        PersonAPI d1 = maelstrom.getCaptain();
        useSuccessorIdentity(d1);
        d1.setRankId(Ranks.SPACE_ADMIRAL);
        d1.setPostId(Ranks.POST_FLEET_COMMANDER);
        try {
            DAFleetBuilder.applyCommandSkills(d1, Roster.config.getJSONObject("commander"), ROSTER);
        } catch (JSONException ex) {
            throw new IllegalStateException("Invalid Last Line command skills", ex);
        }
        fleet.getFleetData().setFlagship(maelstrom);
        fleet.setCommander(d1);
    }

    public static FleetMemberAPI findEncounterVirtuous(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.isPlayerFleet() || fleet.isDespawning()
                || !fleet.getMemoryWithoutUpdate().getBoolean("$virtuous")
                || fleet.getMemoryWithoutUpdate().getBoolean("$da_last_line_retiring")
                || Global.getSector().getMemoryWithoutUpdate().getBoolean("$da_lastline_virtuous_claimed")) {
            return null;
        }

        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.getHullSpec() != null
                    && member.getHullSpec().getBaseHullId().startsWith("diableavionics_virtuous")) {
                return member;
            }
        }
        return null;
    }

    public static void ensureEncounterCommander(SectorEntityToken target) {
        if (!(target instanceof CampaignFleetAPI fleet)) return;
        FleetMemberAPI virtuous = findEncounterVirtuous(fleet);
        if (virtuous == null) return;

        PersonAPI pilot = virtuous.getCaptain();
        //comm rules check the commander's memory
        //reuse the same pilot so the sim keeps its D1
        if (pilot != null && pilot.getMemoryWithoutUpdate().getBoolean("$virtuous")
                && fleet.getCommander() != pilot) {
            fleet.setCommander(pilot);
        }
    }

    private static PersonAPI findSubject71(CampaignFleetAPI fleet) {
        PersonAPI commander = fleet.getCommander();
        if (commander != null
                && commander.getMemoryWithoutUpdate().getBoolean("$virtuous")) {
            return commander;
        }

        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            PersonAPI captain = member.getCaptain();
            if (captain != null
                    && captain.getMemoryWithoutUpdate().getBoolean("$virtuous")) {
                return captain;
            }
        }
        return null;
    }

    //Subject 71 dies at the end of the sim
    //keep the commander object for the encounter and turn it into the Maelstrom's D1
    public static void convertSubject71ToD1(CampaignFleetAPI fleet) {
        PersonAPI subject71 = findSubject71(fleet);
        if (subject71 == null) {
            Global.getLogger(LastLineGuardian.class).warn(
                    "Unable to convert Subject 71 to D1 after simulation"
            );
            return;
        }

        useSuccessorIdentity(subject71);
        Global.getLogger(LastLineGuardian.class).info(
                "Converted Subject 71 identity to Last Line D1"
        );
    }

    private static void useSuccessorIdentity(PersonAPI person) {
        var officer = Roster.successor.officer();
        if (officer.has("first_name")) {
            person.setName(new FullName(officer.optString("first_name"), officer.optString("last_name"), person.getGender()));
        }
        if (officer.has("portrait")) person.setPortraitSprite(officer.optString("portrait"));
    }
}
