package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.fleets.DAFleetBuilder;
import org.json.JSONException;
import org.magiclib.bounty.MagicBountyCoordinator;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class DAConfigureBounty extends BaseCommandPlugin {
    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        if (params.isEmpty()) return false;
        String id = params.get(0).getString(memoryMap);
        var bounty = MagicBountyCoordinator.getInstance().getActiveBounty(id);
        if (bounty == null) return false;
        var spec = bounty.getSpec();
        if (spec.existing_target_memkey != null || !("DAFleetPicked_" + id).equals(spec.job_pick_script)) return false;

        var fleet = bounty.getFleet();
        try {
            DAFleetBuilder.configure(fleet, fleet.getCommander(), id, "", spec.target_level, spec.target_skills);
            return true;
        } catch (IOException | JSONException ex) {
            Global.getLogger(DAConfigureBounty.class).error("Unable to configure " + id, ex);
            return false;
        }
    }
}
