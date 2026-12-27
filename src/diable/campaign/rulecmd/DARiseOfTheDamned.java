package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.fleets.DAFleetConfigurator;
import diable.scripts.campaign.fleets.DAFleetValidator;
import org.json.JSONException;
import org.json.JSONObject;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class DARiseOfTheDamned extends BaseCommandPlugin {
    private static final String TANIA_MOD_ID = "navarchy_of_tania";
    private static final String PAINTJOB_PREFIX = "ML_paintjob-diableavionics_carinasentinel_";

    public static void updateAvailability() {
        Global.getSector().getMemoryWithoutUpdate().set("$da_damned_tania_enabled",
                Global.getSettings().getModManager().isModEnabled(TANIA_MOD_ID));
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog,
                           List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        String bountyId = params.get(0).getString(memoryMap);
        ActiveBounty bounty = MagicBountyCoordinator.getInstance().getActiveBounty(bountyId);
        if (bounty == null) return false;

        try {
            configureFleet(bounty);
            return true;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DARiseOfTheDamned.class).error("Unable to load Rise Of The Damned crews", ex);
            return false;
        }
    }

    public static void configureFleet(ActiveBounty bounty) throws IOException, JSONException {
        JSONObject crews = DAFleetValidator.load("damned");
        String edition = bounty.getKey().endsWith("_tania") ? "tania" : "diable";
        String variantPrefix = "diableavionics_damned_" + edition + "_";
        CampaignFleetAPI fleet = bounty.getFleet();
        var assignments = new JSONObject();
        for (var it = crews.keys(); it.hasNext();) {
            String fit = (String) it.next();
            assignments.put(variantPrefix + fit, crews.getJSONArray(fit));
        }

        var spec = bounty.getSpec();
        var plan = DAFleetConfigurator.prepare(fleet, bounty.getKey(), null, assignments, false);
        plan.install(bounty.getCaptain(), fleet.getFlagship(), spec.target_level, spec.target_skills);

        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            var variant = member.getVariant();
            if (variant.getHullVariantId().equals(variantPrefix + "pandemonium")) {
                variant.addTag(Tags.VARIANT_ALWAYS_RECOVERABLE);
            }
            //MagicLib skips the variant tags when loading optional variants
            variant.addTag(PAINTJOB_PREFIX + member.getHullId().substring("diableavionics_".length()));
        }
    }
}
