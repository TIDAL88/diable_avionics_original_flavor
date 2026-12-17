package diable.scripts.campaign.signallost;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.OfficerDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import java.io.IOException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;
import org.magiclib.bounty.MagicBountyLoader;
import org.magiclib.bounty.MagicBountySpec;
import org.magiclib.util.MagicCampaign;

public final class DiableSignalLostFleetFactory {
    public static final String BOUNTY_ID = "diable_pressure_check";
    private static final String OFFICER_CONFIG = "data/config/modFiles/pressure_check_officers.json";
    private static final List<String> SHIP_DESIGNATIONS = List.of(
            "Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta", "Eta", "Theta",
            "Iota", "Kappa", "Lambda", "Mu", "Nu", "Xi", "Omicron", "Pi",
            "Rho", "Sigma", "Tau", "Upsilon", "Phi", "Chi", "Psi", "Omega"
    );

    public static final String FLEET_KEY = "$da_signal_lost_fleet";
    private DiableSignalLostFleetFactory() { }

    public static CampaignFleetAPI createFleet() {
        MagicBountySpec spec = MagicBountyLoader.BOUNTIES.get(BOUNTY_ID);
        if (spec == null) return null;

        PersonAPI commander = MagicCampaign.createCaptainBuilder(spec.fleet_composition_faction)
                .setPortraitId(spec.target_portrait)
                .setGender(spec.target_gender)
                .setRankId(spec.target_rank)
                .setPostId(spec.target_post)
                .setPersonality(spec.target_personality)
                .setLevel(spec.target_level)
                .setSkillLevels(spec.target_skills)
                .create();
        CampaignFleetAPI fleet = MagicCampaign.createFleetBuilder()
                .setFleetName(spec.fleet_name)
                .setFleetFaction(spec.fleet_faction)
                .setFleetType(FleetTypes.PERSON_BOUNTY_FLEET)
                .setFlagshipName(spec.fleet_flagship_name)
                .setFlagshipVariant(spec.fleet_flagship_variant)
                .setFlagshipAutofit(false)
                .setFlagshipAlwaysRecoverable(spec.fleet_flagship_alwaysRecoverable)
                .setCaptain(commander)
                .setSupportFleet(spec.fleet_preset_ships)
                .setSupportAutofit(false)
                .setQualityOverride(spec.fleet_composition_quality)
                .setMinFP(0)
                .setTransponderOn(spec.fleet_transponder)
                .create();
        if (fleet == null || !configureOfficers(fleet, spec)) return null;
        return fleet;
    }

    public static boolean configureOfficers(CampaignFleetAPI fleet, MagicBountySpec spec) {
        try {
            JSONObject profiles = Global.getSettings().loadJSON(OFFICER_CONFIG, "diableavionics");
            configureFleet(fleet, fleet.getCommander(), spec.target_level, spec.target_skills, profiles);
            fleet.forceSync();
            for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
                member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
            }
            return true;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DiableSignalLostFleetFactory.class).error("Unable to load SIGNAL LOST officers", ex);
            return false;
        }
    }

    private static void configureFleet(CampaignFleetAPI fleet, PersonAPI commander, int commanderLevel,
                               Map<String, Integer> commanderSkills, JSONObject profiles) throws JSONException {
        FleetDataAPI data = fleet.getFleetData();
        FleetMemberAPI flagship = fleet.getFlagship();
        List<FleetMemberAPI> members = data.getMembersListCopy();
        FactionAPI faction = fleet.getFaction();

        Map<FleetMemberAPI, PersonAPI> escorts = new LinkedHashMap<>();
        for (FleetMemberAPI member : members) {
            if (member == flagship) continue;
            JSONObject profile = profiles.optJSONObject(member.getVariant().getHullVariantId());
            if (profile != null) {
                escorts.put(member, createOfficer(faction, profile));
            }
        }

        // Replace MagicLib's generated escorts and any extra doctrine skills on the commander.
        for (OfficerDataAPI officer : data.getOfficersCopy()) {
            if (officer.getPerson() != commander) {
                data.removeOfficer(officer.getPerson());
            }
        }

        commander.setFaction(faction.getId());
        applySkills(commander, commanderLevel, commanderSkills);
        fleet.setCommander(commander);
        String fleetPortrait = commander.getPortraitSprite();
        int gauntletIndex = 0;
        int velvetIndex = 0;
        int ironIndex = 0;
        for (FleetMemberAPI member : members) {
            PersonAPI captain = member == flagship ? commander : escorts.get(member);
            if (captain != null && captain != commander) {
                captain.setPortraitSprite(fleetPortrait);
                data.addOfficer(captain);
            }
            member.setCaptain(captain);
            if (member == flagship) {
                member.setShipName("Gauntlet Actual");
            } else if ("diableavionics_maelstrom".equals(member.getHullId())) {
                member.setShipName(getShipName("Gauntlet", gauntletIndex++));
            } else if (captain != null) {
                member.setShipName(getShipName("Velvet Recon", velvetIndex++));
            } else {
                member.setShipName(getShipName("Iron Recon", ironIndex++));
            }
        }
    }

    private static String getShipName(String group, int index) {
        int count = SHIP_DESIGNATIONS.size();
        String designation = SHIP_DESIGNATIONS.get(index % count);
        int series = index / count + 1;
        return group + " " + designation + (series == 1 ? "" : " " + series);
    }

    private static PersonAPI createOfficer(FactionAPI faction, JSONObject profile) throws JSONException {
        JSONObject configuredSkills = profile.getJSONObject("officer_skills");
        Map<String, Integer> skills = new LinkedHashMap<>();
        for (Iterator<?> it = configuredSkills.keys(); it.hasNext(); ) {
            String id = (String) it.next();
            skills.put(id, configuredSkills.getInt(id));
        }

        PersonAPI officer = faction.createRandomPerson();
        officer.setRankId(Ranks.SPACE_LIEUTENANT);
        officer.setPostId(Ranks.POST_OFFICER);
        officer.setPersonality(profile.getString("officer_personality"));
        applySkills(officer, profile.getInt("officer_level"), skills);
        return officer;
    }

    private static void applySkills(PersonAPI person, int level, Map<String, Integer> skills) {
        MutableCharacterStatsAPI stats = person.getStats();
        stats.setSkipRefresh(true);
        try {
            stats.setLevel(level);
            for (MutableCharacterStatsAPI.SkillLevelAPI skill : stats.getSkillsCopy()) {
                String id = skill.getSkill().getId();
                if (!skills.containsKey(id)) {
                    stats.setSkillLevel(id, 0);
                }
            }
            skills.forEach(stats::setSkillLevel);
        } finally {
            stats.setSkipRefresh(false);
        }
        stats.refreshCharacterStatsEffects();
    }
}
