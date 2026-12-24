package diable.plugins.combat;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import diable.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import diable.scripts.campaign.gulf.DiableGulfPart2Music;
import diable.scripts.hullmods.EmergencyTransverseJump;

public final class DASignalLostBattleCreationPlugin extends DABountyBattleCreationPlugin {
    public static boolean isBountyFleet(CampaignFleetAPI fleet) {
        return fleet.getMemoryWithoutUpdate().getBoolean(DiableSignalLostFleetFactory.FLEET_KEY);
    }

    @Override
    public void afterDefinitionLoad(CombatEngineAPI engine) {
        super.afterDefinitionLoad(engine);
        EmergencyTransverseJump.install(engine);
        //last chance before combat
        Global.getSector().addTransientScript(new RestoreCampaignMusic());
        DiableGulfPart2Music.start();
    }

    private static final class RestoreCampaignMusic implements EveryFrameScript {
        private boolean done;

        @Override
        public void advance(float amount) {
            if (Global.getCurrentState() != GameState.CAMPAIGN) return;
            done = true;
            DiableGulfPart2Music.stopAndRestoreCampaignMusic();
        }

        @Override
        public boolean isDone() {
            return done;
        }

        @Override
        public boolean runWhilePaused() {
            return true;
        }
    }
}
