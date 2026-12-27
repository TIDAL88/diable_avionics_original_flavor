package diable.scripts.campaign.lastline;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.characters.PersonAPI;

//Fleet Trials 0.3 calls this directly
public final class DiableLastLineFleetFactory {
    private DiableLastLineFleetFactory() {}

    public static CampaignFleetAPI createFleet(SectorEntityToken target, PersonAPI subject71) {
        return LastLineGuardian.spawn(target, subject71);
    }
}
