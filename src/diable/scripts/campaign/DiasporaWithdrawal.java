package diable.scripts.campaign;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCampaignEventListener;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetGoal;

public final class DiasporaWithdrawal extends BaseCampaignEventListener {
    private final CampaignFleetAPI fleet;

    public DiasporaWithdrawal(CampaignFleetAPI fleet) {
        super(false);
        this.fleet = fleet;
    }

    @Override
    public void reportPlayerEngagement(EngagementResultAPI result) {
        Global.getSector().removeListener(this);
        if (!result.didPlayerWin() || result.isPlayerOutBeforeEnd()
                || result.getWinnerResult().getGoal() != FleetGoal.ATTACK
                || result.getBattle() == null || !result.getBattle().isInvolved(fleet)) return;
        var enemy = result.getLoserResult();
        if (enemy.getRetreated().isEmpty()) return;

        //leave the ships in the battle report but prevent pursuit
        for (var member : fleet.getFleetData().getMembersListCopy()) {
            if (!enemy.getRetreated().contains(member) && !enemy.getReserves().contains(member)) continue;
            fleet.getFleetData().removeFleetMember(member);
            if (enemy.getFleet() != fleet) enemy.getFleet().getFleetData().removeFleetMember(member);
            member.setFleetCommanderForStats(null, null);
        }
    }
}
