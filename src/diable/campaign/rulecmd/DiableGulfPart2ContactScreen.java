package diable.campaign.rulecmd;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;
import diable.scripts.campaign.gulf.DiableGulfPart2FleetFactory;
import diable.scripts.campaign.gulf.DiableGulfPart2Intel;
import diable.scripts.campaign.gulf.DiableGulfPart2Music;

import java.util.List;
import java.util.Map;

//Blacksite contact after we follow the signal
public class DiableGulfPart2ContactScreen extends BaseCommandPlugin {

    public static final String ATTEMPT_CONTACT_OPTION_ID = "DAGulfPart2AttemptContact";

    @Override
    public boolean execute(
            String ruleId,
            InteractionDialogAPI dialog,
            List<Misc.Token> params,
            Map<String, MemoryAPI> memoryMap
    ) {
        if (dialog == null) return false;

        CampaignFleetAPI defenderFleet =
                DiableGulfPart2FleetFactory.getOrCreateFleet(dialog.getInteractionTarget());

        if (defenderFleet == null) {
            //let the player leave if the fleet failed to spawn
            dialog.getTextPanel().addPara(
                    "The drive signatures disappear before your sensors can resolve the contact."
            );
            dialog.getOptionPanel().clearOptions();
            dialog.getOptionPanel().addOption("Leave", "defaultLeave");
            return false;
        }

        DiableGulfPart2Music.start();

        PersonAPI contact = defenderFleet.getCommander();
        if (contact == null) {
            contact = Global.getFactory().createPerson();
            defenderFleet.setCommander(contact);
        }
        //stay in the station dialog for the portrait and scarydacrest
        //otherwise we also get the fleet comparison
        contact.setFaction(DiableGulfPart2Intel.ENEMY_FACTION_ID);
        contact.setPortraitSprite(DiableGulfPart2Intel.ENEMY_PORTRAIT);
        dialog.showVisualPanel();
        dialog.getVisualPanel().showPersonInfo(contact);

        //no going back from here
        dialog.getOptionPanel().clearOptions();
        dialog.getOptionPanel().addOption(
                "\"Recall the survey team. Now.\"",
                ATTEMPT_CONTACT_OPTION_ID
        );
        dialog.setOptionOnEscape("", null);
        return true;
    }
}
