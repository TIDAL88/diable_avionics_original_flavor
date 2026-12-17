package diable.campaign.rulecmd;

import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;

import java.util.List;
import java.util.Map;

/** Compatibility for older bounty offers that still fire DAPressureCheckPicked. */
public class DASignalLost extends BaseCommandPlugin {
    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog,
                           List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        ActiveBounty bounty = MagicBountyCoordinator.getInstance()
                .getActiveBounty(DiableSignalLostFleetFactory.BOUNTY_ID);
        if (bounty == null) return false;
        if (bounty.getFleet().getMemoryWithoutUpdate().getBoolean(DiableSignalLostFleetFactory.FLEET_KEY)) {
            return true;
        }
        return DiableSignalLostFleetFactory.configureOfficers(bounty.getFleet(), bounty.getSpec());
    }
}
