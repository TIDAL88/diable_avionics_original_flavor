package diable.scripts.campaign.signallost;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import diable.scripts.campaign.fleets.DAFleetConfigurator;
import diable.scripts.campaign.fleets.DAFleetValidator;
import org.json.JSONException;
import org.json.JSONObject;
import org.magiclib.bounty.MagicBountyLoader;
import org.magiclib.bounty.MagicBountySpec;
import org.magiclib.util.MagicCampaign;

import java.io.IOException;
import java.util.Map;

public final class DiableSignalLostFleetFactory {
    public static final String BOUNTY_ID = "diable_signal_lost";
    public static final String FLEET_KEY = "$da_signal_lost_fleet";

    private DiableSignalLostFleetFactory() { }

    public static CampaignFleetAPI createFleet() {
        MagicBountySpec spec = MagicBountyLoader.BOUNTIES.get(BOUNTY_ID);
        if (spec == null) return null;

        PersonAPI commander = MagicCampaign.createCaptainBuilder(spec.fleet_composition_faction)
                .setFirstName(spec.target_first_name)
                .setLastName(spec.target_last_name)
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
        if (fleet == null) return null;
        try {
            JSONObject config = DAFleetValidator.load("signal_lost");
            configureFleet(fleet, fleet.getCommander(), spec.target_level, spec.target_skills, config);
            DAFleetConfigurator.finish(fleet);
            return fleet;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DiableSignalLostFleetFactory.class).error("Unable to configure SIGNAL LOST fleet", ex);
            return null;
        }
    }

    private static void configureFleet(CampaignFleetAPI fleet, PersonAPI commander, int commanderLevel,
                                       Map<String, Integer> commanderSkills, JSONObject config) throws JSONException {
        var flagship = fleet.getFlagship();
        var plan = DAFleetConfigurator.prepare(fleet, BOUNTY_ID, config);
        plan.install(commander, flagship, commanderLevel, commanderSkills);

        String fleetPortrait = commander.getPortraitSprite();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member == flagship) continue;
            PersonAPI captain = member.getCaptain();
            if (captain != null && !captain.isDefault()) captain.setPortraitSprite(fleetPortrait);
        }
    }
}
