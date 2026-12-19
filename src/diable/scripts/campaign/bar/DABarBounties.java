package diable.scripts.campaign.bar;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountyLoader;
import org.magiclib.bounty.MagicBountySpec;
import org.magiclib.util.MagicCampaign;

public final class DABarBounties {
    private DABarBounties() {}

    public static boolean hasLiveTarget(String id, MagicBountySpec spec) {
        MagicBountyCoordinator coordinator = MagicBountyCoordinator.getInstance();
        if (coordinator == null || coordinator.getCompletedBounties().contains(id)) return false;
        ActiveBounty active = coordinator.getActiveBounty(id);
        if (active != null && active.getStage() != ActiveBounty.Stage.NotAccepted) return false;
        CampaignFleetAPI target = active == null
                ? MagicBountyCoordinator.getExistingTarget(spec.existing_target_memkey) : active.getFleet();
        return target != null && target.isAlive() && target.getFlagship() != null
                && target.getMemoryWithoutUpdate().getBoolean(spec.existing_target_memkey);
    }

    public static boolean meetsRequirements(MarketAPI market, MagicBountySpec spec) {
        if (market == null || spec == null) return false;
        return MagicCampaign.isAvailableAtMarket(market, spec.trigger_market_id, spec.trigger_marketFaction_any,
                spec.trigger_marketFaction_alliedWith, spec.trigger_marketFaction_none,
                spec.trigger_marketFaction_enemyWith, spec.trigger_market_minSize)
                && MagicCampaign.isAvailableToPlayer(spec.trigger_player_minLevel, spec.trigger_min_days_elapsed,
                spec.trigger_min_fleet_size, spec.trigger_memKeys_all, spec.trigger_memKeys_any,
                spec.trigger_memKeys_none, spec.trigger_playerRelationship_atLeast, spec.trigger_playerRelationship_atMost);
    }

    public static ActiveBounty prepare(String id) {
        MagicBountyCoordinator coordinator = MagicBountyCoordinator.getInstance();
        ActiveBounty active = coordinator.getActiveBounty(id);
        if (active == null) {
            active = coordinator.createActiveBounty(id, MagicBountyLoader.getBountyData(id));
        }
        if (active == null || active.getStage() != ActiveBounty.Stage.NotAccepted) {
            throw new IllegalStateException("Unable to prepare " + id);
        }
        return active;
    }
}
