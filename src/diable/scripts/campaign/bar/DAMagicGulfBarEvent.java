package diable.scripts.campaign.bar;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.intel.bar.PortsideBarEvent;
import com.fs.starfarer.api.impl.campaign.intel.bar.events.BaseBarEvent;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import org.json.JSONArray;
import org.json.JSONObject;
import org.lwjgl.input.Keyboard;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountyLoader;
import org.magiclib.bounty.MagicBountySpec;

import java.util.Map;

public class DAMagicGulfBarEvent extends BaseBarEvent {
    public static final String BOUNTY_ID = "diable_gulf";
    public static final String ACCEPT_OPTION = "da_magic_gulf_accept";
    public static final String POSTING_OPTION = "da_magic_gulf_posting";
    public static final String LEAVE_OPTION = "da_magic_gulf_leave";

    private final ActiveBounty bounty;
    private final JSONObject dialogue;
    private boolean accessKeyGiven;
    private boolean briefingShown;

    private DAMagicGulfBarEvent(ActiveBounty bounty, JSONObject dialogue) {
        this.bounty = bounty;
        this.dialogue = dialogue;
    }

    public static boolean isAvailable() {
        if (DAGulfBountyState.useIBB()) return false;
        MagicBountyCoordinator coordinator = MagicBountyCoordinator.getInstance();
        MagicBountySpec spec = MagicBountyLoader.getBountyData(BOUNTY_ID);
        if (spec == null || !"$gulf".equals(spec.existing_target_memkey)) return false;
        if (coordinator.getCompletedBounties().contains(BOUNTY_ID)) return false;
        ActiveBounty active = coordinator.getActiveBounty(BOUNTY_ID);
        if (active != null && active.getStage() != ActiveBounty.Stage.NotAccepted) return false;
        if (DAGulfBountyState.playerAcquiredGulf()) return false;
        if (active != null) {
            CampaignFleetAPI target = active.getFleet();
            return isTarget(target) && target.getContainingLocation() != null
                    && target.getContainingLocation().getFleets().contains(target);
        }
        return findTarget() != null;
    }

    private static boolean isTarget(CampaignFleetAPI fleet) {
        return fleet != null && fleet.getMemoryWithoutUpdate().getBoolean("$gulf")
                && DAGulfBountyState.isGulf(fleet.getFlagship());
    }

    private static CampaignFleetAPI findTarget() {
        for (StarSystemAPI system : Global.getSector().getStarSystems()) {
            for (CampaignFleetAPI fleet : system.getFleets()) {
                if (isTarget(fleet)) {
                    return fleet;
                }
            }
        }
        return null;
    }

    public static boolean canOfferAt(MarketAPI market) {
        return DABarBounties.meetsRequirements(market, MagicBountyLoader.getBountyData(BOUNTY_ID)) && isAvailable();
    }

    static boolean canOfferSignalLost(MarketAPI market) {
        String id = DiableSignalLostFleetFactory.BOUNTY_ID;
        MagicBountySpec spec = MagicBountyLoader.getBountyData(id);
        if (spec == null || !DiableSignalLostFleetFactory.FLEET_KEY.equals(spec.existing_target_memkey)
                || !DABarBounties.meetsRequirements(market, spec) || !DAGulfBountyState.acceptedGulf()) return false;
        return DABarBounties.hasLiveTarget(id, spec);
    }

    public static PortsideBarEvent create(MarketAPI market, JSONObject dialogue) {
        if (!canOfferAt(market)) throw new IllegalStateException("Standalone Gulf contract is not available");
        return prepare(BOUNTY_ID, dialogue);
    }

    static PortsideBarEvent createSignalLost(MarketAPI market, JSONObject dialogue) {
        if (!canOfferSignalLost(market)) throw new IllegalStateException("SIGNAL LOST is unavailable");
        return prepare(DiableSignalLostFleetFactory.BOUNTY_ID, dialogue);
    }

    private static PortsideBarEvent prepare(String id, JSONObject dialogue) {
        ActiveBounty active = DABarBounties.prepare(id);
        return new DAMagicGulfBarEvent(active, dialogue);
    }

    private boolean canAccept(MarketAPI market) {
        boolean available = BOUNTY_ID.equals(bounty.getKey()) ? canOfferAt(market) : canOfferSignalLost(market);
        return available && MagicBountyCoordinator.getInstance().getActiveBounty(bounty.getKey()) == bounty;
    }

    @Override
    public void init(InteractionDialogAPI dialog, Map<String, MemoryAPI> memoryMap) {
        super.init(dialog, memoryMap);
        done = false;
        noContinue = false;
        accessKeyGiven = false;
        briefingShown = false;
        if (!canAccept(dialog.getInteractionTarget().getMarket())) {
            finishUnavailable();
        }
    }

    private void showBriefing() {
        text.addPara(bounty.getSpec().job_name, Misc.getHighlightColor());
        bounty.addDescriptionToTextPanel(text);
        Float credits = bounty.getRewardCredits();
        if (credits != null && credits > 0) {
            String reward = Misc.getDGSCredits(credits);
            text.addPara(String.format(line("magicReward"), reward), Misc.getHighlightColor(), reward);
        }
        MagicBountySpec spec = bounty.getSpec();
        if (spec.job_reputation_reward > 0 && spec.job_forFaction != null) {
            text.addPara(line("magicReputation"));
        }
        dialog.getVisualPanel().showMapMarker(bounty.getFleetSpawnLocation(), null, null, false, null, null, null);
        text.addPara(line("magicBriefingEnd"));
        options.clearOptions();
        options.addOption(line("magicBriefingExit"), LEAVE_OPTION);
        options.setShortcut(LEAVE_OPTION, Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        if (done) return;
        if (LEAVE_OPTION.equals(optionData)) {
            done = true;
            noContinue = true;
        } else if (POSTING_OPTION.equals(optionData) && accessKeyGiven && !briefingShown) {
            //setting done here turns Leave into Continue
            briefingShown = true;
            showBriefing();
        } else if (ACCEPT_OPTION.equals(optionData)) {
            if (accessKeyGiven) return;
            if (!canAccept(dialog.getInteractionTarget().getMarket())) {
                finishUnavailable();
                return;
            }
            MagicBountySpec spec = bounty.getSpec();
            bounty.acceptBounty(dialog.getInteractionTarget(), spec.job_reputation_reward, spec.job_forFaction);
            accessKeyGiven = true;
            options.clearOptions();
            if (BOUNTY_ID.equals(bounty.getKey())) {
                DAGulfBountyState.recordAcceptance();
                text.addPara(line("magicAccessKey"));
            } else {
                JSONArray acceptance = dialogue.optJSONArray("signalLostAcceptance");
                for (int i = 0; i < acceptance.length(); i++) {
                    text.addPara(acceptance.optString(i));
                }
            }
            options.addOption(line("magicOpenPosting"), POSTING_OPTION);
        }
    }

    private void finishUnavailable() {
        text.addPara(line("bountyUnavailable"));
        done = true;
        noContinue = false;
    }

    private String line(String key) {
        return dialogue.optString(key);
    }
}
