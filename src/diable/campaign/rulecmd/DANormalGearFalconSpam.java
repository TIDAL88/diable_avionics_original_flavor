package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountySpec;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DANormalGearFalconSpam extends BaseCommandPlugin {
    private static final String BOUNTY_ID = "diable_normal_gear_falcon_spam";
    private static final String CREW_CONFIG = "data/config/modFiles/falcon_spam_crews.json";

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog,
                           List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        ActiveBounty bounty = MagicBountyCoordinator.getInstance().getActiveBounty(BOUNTY_ID);
        if (bounty == null || bounty.getFleet() == null || bounty.getCaptain() == null) return false;

        try {
            JSONObject crews = Global.getSettings().loadJSON(CREW_CONFIG, "diableavionics");
            configureFleet(bounty.getFleet(), bounty.getCaptain(), bounty.getSpec(), crews);
            return true;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DANormalGearFalconSpam.class).error("Unable to load the Falcon Spam bounty roster", ex);
            return false;
        }
    }

    static void configureFleet(CampaignFleetAPI fleet, PersonAPI commander, MagicBountySpec spec, JSONObject crews)
            throws JSONException {
        FleetDataAPI data = fleet.getFleetData();
        FleetMemberAPI flagship = fleet.getFlagship();
        FactionAPI faction = fleet.getFaction();
        List<FleetMemberAPI> members = data.getMembersListCopy();
        if (flagship == null || !spec.fleet_flagship_variant.equals(flagship.getVariant().getHullVariantId())) {
            throw new JSONException("The saved flagship variant is missing");
        }

        JSONObject escorts = crews.getJSONObject("escorts");
        int expectedCount = 1;
        for (Iterator<?> it = escorts.keys(); it.hasNext();) {
            expectedCount += escorts.getJSONArray((String) it.next()).length();
        }
        if (members.size() != expectedCount) {
            throw new JSONException("Expected " + expectedCount + " ships, found " + members.size());
        }

        Map<String, Integer> crewIndices = new LinkedHashMap<>();
        Map<FleetMemberAPI, ShipCrew> roster = new LinkedHashMap<>();
        for (FleetMemberAPI member : members) {
            if (member == flagship) {
                roster.put(member, new ShipCrew(crews.getJSONObject("flagship"), commander));
                continue;
            }
            String variantId = member.getVariant().getHullVariantId();
            int index = crewIndices.getOrDefault(variantId, 0);
            JSONObject profile = escorts.getJSONArray(variantId).getJSONObject(index);
            crewIndices.put(variantId, index + 1);
            JSONObject officer = profile.optJSONObject("officer");
            PersonAPI captain = officer == null ? null : createOfficer(faction, officer);
            roster.put(member, new ShipCrew(profile, captain));
        }

        JSONArray reserves = crews.getJSONArray("reserve_officers");
        List<PersonAPI> reserveOfficers = new ArrayList<>();
        for (int i = 0; i < reserves.length(); i++) {
            reserveOfficers.add(createOfficer(faction, reserves.getJSONObject(i)));
        }

        for (OfficerDataAPI officer : data.getOfficersCopy()) {
            data.removeOfficer(officer.getPerson());
        }
        commander.setFaction(faction.getId());
        commander.getName().setLast("");
        DARiseOfTheDamned.applySkills(commander, spec.target_level, spec.target_skills);
        fleet.setCommander(commander);

        for (Map.Entry<FleetMemberAPI, ShipCrew> entry : roster.entrySet()) {
            FleetMemberAPI member = entry.getKey();
            ShipCrew crew = entry.getValue();
            member.setShipName(crew.shipName());
            member.getVariant().setMayAutoAssignWeapons(crew.mayAutoAssignWeapons());
            if (crew.captain() != null && crew.captain() != commander) {
                data.addOfficer(crew.captain());
            }
            member.setCaptain(crew.captain());
            member.getRepairTracker().setCR(crew.combatReadiness());
        }
        reserveOfficers.forEach(data::addOfficer);
        data.setSyncNeeded();
    }

    private static PersonAPI createOfficer(FactionAPI faction, JSONObject profile) throws JSONException {
        PersonAPI officer = DARiseOfTheDamned.createOfficer(faction, profile);
        if (profile.optBoolean("mentored")) {
            Misc.setMentored(officer, true);
        }
        if (profile.optBoolean("inactive")) {
            officer.getMemoryWithoutUpdate().set("$inactive", true);
        }
        return officer;
    }

    private record ShipCrew(String shipName, PersonAPI captain, float combatReadiness, boolean mayAutoAssignWeapons) {
        ShipCrew(JSONObject profile, PersonAPI captain) throws JSONException {
            this(profile.getString("ship_name"), captain, (float) profile.getDouble("combat_readiness"),
                    profile.getBoolean("may_auto_assign_weapons"));
        }
    }
}
