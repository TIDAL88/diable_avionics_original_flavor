package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.OptionPanelAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.FullName.Gender;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.bar.DABarBounties;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.lwjgl.input.Keyboard;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountyLoader;
import org.magiclib.bounty.MagicBountySpec;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class DACharityCMD extends BaseCommandPlugin {
    private static final String BOUNTY = "diable_virtuous";
    private static final String STATION = "$da_charity_station";
    private static final String REPRESENTATIVE = "$da_charity_representative";
    private static final String DIALOGUE = "data/config/modFiles/charity_representative_dialogue.json";
    private static final String EXIT = "da_charity_exit";

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params,
                           Map<String, MemoryAPI> memoryMap) {
        if (dialog == null || dialog.getInteractionTarget() == null || params.isEmpty()) return false;
        MarketAPI market = dialog.getInteractionTarget().getMarket();
        if (market == null || !Factions.TRITACHYON.equals(market.getFactionId())) return false;
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        Object station = memory.get(STATION);
        boolean here = market.getId().equals(station);
        switch (params.get(0).getString(memoryMap)) {
            case "canDiscover":
                return station == null && available(market);
            case "isStationed":
                return here && available(market);
            case "open":
                showOffer(dialog, market, memory, station == null || here);
                return true;
            case "accept":
                accept(dialog, market, here);
                return true;
            default:
                return false;
        }
    }

    private boolean available(MarketAPI market) {
        MagicBountySpec spec = MagicBountyLoader.getBountyData(BOUNTY);
        return spec != null && "$virtuous".equals(spec.existing_target_memkey)
                && DABarBounties.meetsRequirements(market, spec) && DABarBounties.hasLiveTarget(BOUNTY, spec);
    }

    private void showOffer(InteractionDialogAPI dialog, MarketAPI market, MemoryAPI memory, boolean atStation) {
        JSONObject lines = dialogue();
        if (!atStation || !available(market)) {
            unavailable(dialog, lines);
            return;
        }
        ActiveBounty bounty;
        try {
            bounty = DABarBounties.prepare(BOUNTY);
        } catch (RuntimeException ex) {
            Global.getLogger(DACharityCMD.class).error("Unable to prepare Save the Children", ex);
            unavailable(dialog, lines);
            return;
        }
        PersonAPI rep = (PersonAPI) memory.get(REPRESENTATIVE);
        boolean firstMeeting = rep == null;
        if (firstMeeting) {
            rep = Global.getSector().getFaction(Factions.INDEPENDENT).createRandomPerson(Gender.FEMALE);
            rep.setRankId(Ranks.CITIZEN);
            rep.setPostId(Ranks.POST_EXECUTIVE);
            memory.set(REPRESENTATIVE, rep);
            memory.set(STATION, market.getId());
        }
        dialog.getVisualPanel().showPersonInfo(rep, true);
        if (firstMeeting) {
            JSONArray opening = lines.optJSONArray("opening");
            for (int i = 0; i < opening.length(); i++) {
                dialog.getTextPanel().addPara(opening.optString(i), Misc.getHighlightColor(),
                        "Brighter Future For Everyone", "The Last Line", "Virtuous");
            }
        } else {
            dialog.getTextPanel().addPara(lines.optString("returning"), Misc.getHighlightColor(), "The Last Line", "Virtuous");
        }
        if (bounty.getRewardCredits() != null) {
            String credits = Misc.getDGSCredits(bounty.getRewardCredits());
            dialog.getTextPanel().addPara(lines.optString("payment"), Misc.getHighlightColor(), credits);
        }
        if (MagicBountyCoordinator.getInstance().getDeadlinesEnabled() && bounty.getSpec().job_deadline > 0) {
            String deadline = bounty.getSpec().job_deadline + " days";
            dialog.getTextPanel().addPara(lines.optString("deadline"), Misc.getHighlightColor(), deadline);
        }
        OptionPanelAPI options = dialog.getOptionPanel();
        options.clearOptions();
        options.addOption(lines.optString("accept"), "da_charity_accept");
        addExit(options, lines.optString("decline"));
    }

    private void accept(InteractionDialogAPI dialog, MarketAPI market, boolean here) {
        JSONObject lines = dialogue();
        ActiveBounty bounty = MagicBountyCoordinator.getInstance().getActiveBounty(BOUNTY);
        if (!here || bounty == null || !available(market)) {
            unavailable(dialog, lines);
            return;
        }
        MagicBountySpec spec = bounty.getSpec();
        bounty.acceptBounty(dialog.getInteractionTarget(), spec.job_reputation_reward, spec.job_forFaction);
        dialog.getTextPanel().addPara(lines.optString("accepted"));
        dialog.getTextPanel().addPara(spec.job_name, Misc.getHighlightColor());
        bounty.addDescriptionToTextPanel(dialog.getTextPanel());
        dialog.getVisualPanel().showMapMarker(bounty.getFleetSpawnLocation(), null, null, false, null, null, null);
        dialog.getOptionPanel().clearOptions();
        addExit(dialog.getOptionPanel(), lines.optString("leave"));
    }

    private void unavailable(InteractionDialogAPI dialog, JSONObject lines) {
        dialog.getTextPanel().addPara(lines.optString("unavailable"));
        dialog.getOptionPanel().clearOptions();
        addExit(dialog.getOptionPanel(), lines.optString("leave"));
    }

    private void addExit(OptionPanelAPI options, String label) {
        options.addOption(label, EXIT);
        options.setShortcut(EXIT, Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    private JSONObject dialogue() {
        try {
            return Global.getSettings().loadJSON(DIALOGUE, "diableavionics");
        } catch (IOException | JSONException ex) {
            throw new IllegalStateException("Unable to load charity representative dialogue", ex);
        }
    }
}
