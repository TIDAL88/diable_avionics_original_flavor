package diable.scripts.campaign.signallost;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import diable.campaign.ids.Diableavionics_ids;

public final class AnswerDeparture implements EveryFrameScript {
    public static final String SURVIVORS = "diableavionics_signal_lost_survivors";
    private final CampaignFleetAPI fleet;
    private float delay = 2f;
    private boolean jumping;
    private boolean done;

    public AnswerDeparture(CampaignFleetAPI fleet) {
        this.fleet = fleet;
        fleet.getMemoryWithoutUpdate().unset(Diableavionics_ids.SIGNAL_LOST_FLEET);
        fleet.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_NO_JUMP);
        fleet.setNoEngaging(30f);
        fleet.setAIMode(true);
        if (!fleet.hasAbility(Abilities.TRANSVERSE_JUMP)) fleet.addAbility(Abilities.TRANSVERSE_JUMP);
        //don't damage the ships that just made it out
        fleet.getStats().getDynamic().getStat(Stats.DIRECT_JUMP_CR_MULT).modifyMult(SURVIVORS, 0f);
    }

    @Override
    public void advance(float amount) {
        if (isDone() || fleet.isInHyperspaceTransition()) return;
        if (fleet.isInHyperspace()) {
            var survivors = fleet.getFleetData().getMembersListCopy();
            for (var member : survivors) {
                fleet.getFleetData().removeFleetMember(member);
                member.setFleetCommanderForStats(null, null);
            }
            Global.getSector().getPersistentData().put(SURVIVORS, survivors);
            done = true;
            fleet.despawn();
            return;
        }
        if (jumping) return;
        delay -= amount;
        if (delay > 0f) return;
        var jump = fleet.getAbility(Abilities.TRANSVERSE_JUMP);
        if (!jump.isUsable()) return;
        jump.activate();
        jumping = true;
    }

    @Override
    public boolean isDone() {
        return done || !fleet.isAlive();
    }

    @Override
    public boolean runWhilePaused() {
        return false;
    }
}
