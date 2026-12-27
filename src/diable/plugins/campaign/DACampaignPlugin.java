package diable.plugins.campaign;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.PluginPick;
import com.fs.starfarer.api.campaign.BaseCampaignPlugin;
import com.fs.starfarer.api.campaign.BattleCreationPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogPlugin;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import diable.plugins.combat.DABountyBattleCreationPlugin;
import diable.plugins.combat.DASignalLostBattleCreationPlugin;
import diable.plugins.combat.DASubject71BattleCreationPlugin;
import diable.plugins.combat.DiableGulfPart2BattleCreationPlugin;
import diable.scripts.campaign.gulf.DiableGulfPart2Intel;
import diable.scripts.campaign.lastline.DiableLastLineFleetFactory;
import diable.scripts.world.systems.Diableavionics_blackSite;

public class DACampaignPlugin extends BaseCampaignPlugin {
    @Override
    public PluginPick<BattleCreationPlugin> pickBattleCreationPlugin(
            SectorEntityToken opponent
    ) {
        if (opponent instanceof CampaignFleetAPI fleet) {
            if (fleet.getMemoryWithoutUpdate().getBoolean(
                    DiableGulfPart2Intel.DEFENDER_MEMKEY
            )) {
                return new PluginPick<BattleCreationPlugin>(
                        new DiableGulfPart2BattleCreationPlugin(fleet.getCommander()),
                        PickPriority.HIGHEST
                );
            }

            boolean isLastLineEncounter =
                    hasMemoryInFleet(fleet, "$virtuous")
                    && (DASubject71BattleCreationPlugin.isSimulationBattleActive(fleet)
                        || fleet.getMemoryWithoutUpdate().contains(
                            DiableLastLineFleetFactory.FLEET_VERSION_MEMKEY
                    ));
            if (isLastLineEncounter) {
                return new PluginPick<>(
                        new DASubject71BattleCreationPlugin(),
                        PickPriority.HIGHEST
                );
            }
            if (DASignalLostBattleCreationPlugin.isBountyFleet(fleet)) {
                return new PluginPick<>(
                        new DASignalLostBattleCreationPlugin(),
                        PickPriority.HIGHEST
                );
            }
            //both versions of Rise of the Damned share this MagicBounty key
            if (fleet.getMemoryWithoutUpdate().getBoolean("$diable_damned")) {
                return new PluginPick<>(new DABountyBattleCreationPlugin(), PickPriority.HIGHEST);
            }
        }
        return super.pickBattleCreationPlugin(opponent);
    }

    @Override
    public PluginPick<InteractionDialogPlugin> pickInteractionDialogPlugin(SectorEntityToken interactionTarget) {
        if (Diableavionics_blackSite.RUPTURED_GATE_ID.equals(interactionTarget.getId())) {
            return new PluginPick<>(
                    new DiableBlacksiteGateInteractionPlugin(),
                    PickPriority.MOD_SPECIFIC
            );
        }
        if (interactionTarget instanceof CampaignFleetAPI fleet && DASignalLostBattleCreationPlugin.isBountyFleet(fleet)) {
            return new PluginPick<>(new DAAnswerInteraction(fleet), PickPriority.HIGHEST);
        }
        boolean isLastLineInteraction = interactionTarget
                .getMemoryWithoutUpdate().contains("$virtuous")
                || interactionTarget.getMemoryWithoutUpdate().getBoolean(
                DiableLastLineFleetFactory.GUARDIAN_FLEET_MEMKEY
        );
        if (isLastLineInteraction) {
            //MagicLib also uses MOD_SPECIFIC for bounties
            //we need our own dialog to reset the sim even if there's a bounty on the flagship
            if (Global.getSettings().getModManager().isModEnabled("nexerelin")) {
                return new PluginPick<InteractionDialogPlugin>(new DANexVirtuousFleetInteractionDialogPluginImpl(), PickPriority.HIGHEST);
            } else {
                return new PluginPick<InteractionDialogPlugin>(new DAVirtuousFleetInteractionDialogPluginImpl(), PickPriority.HIGHEST);

            }
        }
        return super.pickInteractionDialogPlugin(interactionTarget);
    }

    public static boolean hasMemoryInFleet(CampaignFleetAPI fleet, String key) {
        if (fleet.getActivePerson() != null) {
            if (fleet.getActivePerson().getMemoryWithoutUpdate().contains(key)) {
                return true;
            }
        }
        if (fleet.getCommander() != null) {
            if (fleet.getCommander().getMemoryWithoutUpdate().contains(key)) {
                return true;
            }
        }
        if (fleet.getFlagship() != null && fleet.getFlagship().getCaptain() != null) {
            if (fleet.getFlagship().getCaptain().getMemoryWithoutUpdate().contains(key)) {
                return true;
            }
        }
        return fleet.getMemoryWithoutUpdate().contains(key);
    }
}
