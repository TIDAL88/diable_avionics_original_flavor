package diable.scripts.campaign.signallost;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import diable.scripts.world.DiableavionicsGen;

//Fleet Trials 0.3 calls this directly
public final class DiableSignalLostFleetFactory {
    private DiableSignalLostFleetFactory() {}

    public static CampaignFleetAPI createFleet() {
        return DiableavionicsGen.createSignalLostFleet();
    }
}
