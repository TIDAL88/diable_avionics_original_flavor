package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.fleets.DAFleetConfigurator;
import org.json.JSONException;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountySpec;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class DAConfigureBounty extends BaseCommandPlugin {
    public static boolean supports(String id, String trigger) {
        return ("DAFleetPicked_" + id).equals(trigger);
    }

    //Fleet Trials calls this without accepting the bounty
    public static void configure(String id, CampaignFleetAPI fleet, MagicBountySpec spec)
            throws IOException, JSONException {
        if (!supports(id, spec.job_pick_script) || spec.existing_target_memkey != null) {
            throw new JSONException("Expected a generated DAFleetPicked job for " + id);
        }

        if (spec.target_skills == null || spec.target_skills.isEmpty()) {
            DAFleetConfigurator.apply(fleet, id);
        } else {
            DAFleetConfigurator.apply(fleet, id, spec.target_level, spec.target_skills);
        }
        DAFleetConfigurator.finish(fleet);
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        if (params.isEmpty()) return false;
        String id = params.get(0).getString(memoryMap);
        var bounty = MagicBountyCoordinator.getInstance().getActiveBounty(id);
        if (bounty == null) return false;
        try {
            configure(id, bounty.getFleet(), bounty.getSpec());
            return true;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DAConfigureBounty.class).error("Unable to configure " + id, ex);
            return false;
        }
    }
}
