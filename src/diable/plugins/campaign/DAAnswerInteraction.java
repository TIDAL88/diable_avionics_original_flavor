package diable.plugins.campaign;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.combat.EngagementResultAPI;
import com.fs.starfarer.api.fleet.FleetGoal;
import com.fs.starfarer.api.impl.campaign.FleetInteractionDialogPluginImpl;
import com.fs.starfarer.api.impl.campaign.ids.Items;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import diable.scripts.campaign.gulf.DiableGulfPart2Intel;
import diable.scripts.campaign.signallost.AnswerDeparture;
import diable.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import diable.scripts.hullmods.TransverseFailsafe;
import org.lwjgl.input.Keyboard;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyBattleListener;
import org.magiclib.bounty.MagicBountyCoordinator;

import java.util.ArrayList;

public final class DAAnswerInteraction extends FleetInteractionDialogPluginImpl {
    private enum Reply { TRUCE, CONTINUE, RELAY, PURSUIT, CLOSE, END }

    private final CampaignFleetAPI answer;
    private final String flagshipName;
    private String fleetPortrait;
    private boolean withdrawing;
    private boolean onComms;

    public DAAnswerInteraction(CampaignFleetAPI answer) {
        this.answer = answer;
        this.flagshipName = answer.getFlagship().getShipName();
    }

    @Override
    public void backFromEngagement(EngagementResultAPI result) {
        if (result.didPlayerWin() && !result.isPlayerOutBeforeEnd()
                && result.getWinnerResult().getGoal() == FleetGoal.ATTACK
                && !result.getLoserResult().getRetreated().isEmpty()) {
            withdrawing = true;
            answer.addTag(Tags.NON_CLICKABLE);
            answer.setDoNotAdvanceAI(true);
            answer.clearAssignments();
            //settle SIGNAL LOST on comms instead of checking for a kill
            var listeners = answer.getEventListeners();
            if (listeners != null) {
                for (var listener : new ArrayList<>(listeners)) {
                    if (listener instanceof MagicBountyBattleListener) answer.removeEventListener(listener);
                }
            }
            config.dismissOnLeave = false;
            config.showFleetAttitude = false;
            config.noSalvageLeaveOptionText = "Accept the hail from Answer Actual";
            config.delegate = new BaseFIDDelegate() {
                @Override
                public void notifyLeave(InteractionDialogAPI dialog) {
                    openChannel();
                }
            };
        }
        super.backFromEngagement(result);
    }

    @Override
    protected boolean isFightingOver() {
        return withdrawing || super.isFightingOver();
    }

    private void openChannel() {
        onComms = true;
        var commander = answer.getCommander();
        fleetPortrait = commander.getPortraitSprite();
        commander.setPortraitSprite(Global.getSettings().getSpriteName("characters", "da_sunowed"));
        visual.showPersonInfo(commander, true, false);
        textPanel.addParagraph("The ships that vanished from your scopes are forming up around "
                + flagshipName + ". Its captain, Commander " + commander.getNameString()
                + ", is already on the line.\n\n"
                + "\"Good fight, Captain.\" The captain takes a moment to survey the damage reports scrolling across a secondary display.\n\n"
                + "\"I reckon we could still finish this fight. Though at this point, I suspect you'd take me with you. "
                + "And I don't plan on dying here.\"");
        options.clearOptions();
        options.addOption("\"Neither do I.\"", Reply.TRUCE);
    }

    private void agreeToTruce() {
        textPanel.addParagraph("A faint smile. \"Then I suppose we're done.\"\n\n"
                + "Two files come through on the same channel. Your chief engineer recognizes the hull lines of a Haze "
                + "in the first. The second contains a set of heavily redacted jump drive schematics.\n\n"
                + "\"A little something for your trouble.\"");
        giveReward(new SpecialItemData(Items.SHIP_BP, "diableavionics_haze"));
        giveReward(new SpecialItemData(Items.MODSPEC, TransverseFailsafe.ID));
        options.addOption("Continue", Reply.CONTINUE);
    }

    private void giveReward(SpecialItemData item) {
        Global.getSector().getPlayerFleet().getCargo().addSpecial(item, 1);
        AddRemoveCommodity.addItemGainText(item, 1, textPanel);
    }

    private void warnPlayer() {
        textPanel.addParagraph("\"You've seen too much of 88 Ra, Captain. I'd suggest you leave before they pick up your trail.\"\n\n"
                + "The captain pauses. \"Though I suppose you being here means it's already too late for that.\"");
        if (Global.getSector().getMemoryWithoutUpdate().getBoolean(DiableGulfPart2Intel.COMPLETE_MEMKEY)) {
            options.addOption("\"Who were those people at First Relay?\"", Reply.RELAY);
        }
        options.addOption("\"Who's going to come after me?\"", Reply.PURSUIT);
    }

    private void signOff() {
        textPanel.addParagraph("The captain gives you a knowing smile. \"They'll look unassuming.\"\n\n"
                + "The captain gestures toward the bridge windows. The feed switches to an external camera, "
                + "slowly panning across the graveyard of Diable Avionics warships littering the space around the shattered gate.\n\n"
                + "For a few seconds, neither of you says a word.\n\n"
                + "\"Don't let your guard down, Captain.\"");
        options.addOption("Cut the comm link", Reply.CLOSE);
        options.setShortcut(Reply.CLOSE, Keyboard.KEY_ESCAPE, false, false, false, true);
    }

    @Override
    public void optionMousedOver(String text, Object data) {
        if (!onComms) super.optionMousedOver(text, data);
    }

    @Override
    public void optionSelected(String text, Object data) {
        if (!onComms) {
            super.optionSelected(text, data);
            return;
        }
        if (!(data instanceof Reply reply)) return;
        if (text != null) dialog.addOptionSelectedText(reply);
        if (reply == Reply.RELAY) options.removeOption(reply);
        else options.clearOptions();
        switch (reply) {
            case TRUCE -> agreeToTruce();
            case CONTINUE -> warnPlayer();
            case RELAY -> textPanel.addParagraph("\"We are not privy to the Admiral's plans. They were not with us.\"");
            case PURSUIT -> signOff();
            case CLOSE, END -> {
                if (reply == Reply.CLOSE) {
                    answer.getCommander().setPortraitSprite(fleetPortrait);
                    if (settleContract()) {
                        options.addOption("Leave", Reply.END);
                        options.setShortcut(Reply.END, Keyboard.KEY_ESCAPE, false, false, false, true);
                        return;
                    }
                }
                dialog.dismiss();
                Global.getSector().addScript(new AnswerDeparture(answer));
            }
        }
    }

    private boolean settleContract() {
        var coordinator = MagicBountyCoordinator.getInstance();
        var bounty = coordinator == null ? null : coordinator.getActiveBounty(DiableSignalLostFleetFactory.BOUNTY_ID);
        if (bounty == null || bounty.getFleet() != answer) return false;
        if (bounty.getStage() == ActiveBounty.Stage.NotAccepted) {
            bounty.endBounty(new ActiveBounty.BountyResult.EndedWithoutPlayerInvolvement());
            return false;
        }
        if (bounty.getStage() != ActiveBounty.Stage.Accepted) return false;

        bounty.endBounty(new ActiveBounty.BountyResult.Succeeded(true));
        visual.showFleetInfo(null, Global.getSector().getPlayerFleet(), null, answer, null);
        textPanel.addParagraph("Before your comms officer can file a report, an automated receipt arrives from Diable Avionics.\n\n"
                + "\"" + bounty.getSpec().job_intel_success + "\"\n\n"
                + "Your comms officer checks the log twice. \"Captain, we haven't sent them anything.\"");
        if (bounty.getRewardCredits() != null) {
            AddRemoveCommodity.addCreditsGainText(bounty.getRewardCredits().intValue(), textPanel);
        }
        return true;
    }
}
