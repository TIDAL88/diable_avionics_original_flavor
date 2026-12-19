package diable.plugins.combat;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.impl.combat.BattleCreationPluginImpl;
import com.fs.starfarer.api.mission.MissionDefinitionAPI;
import diable.plugins.campaign.DALastLineOpeningEscortPlugin;

//shared by the regular Last Line fight and the simulator
public class DASubject71BattleCreationPlugin extends BattleCreationPluginImpl {
    public static final String SIMULATION_RUNNING_KEY = "$simulationRunning";
    private static final String SIMULACRUM_BACKGROUND =
            "graphics/da/backgrounds/diableavionics_simulacrum.png";
    private static final String COMBAT_SETUP_KEY =
            "diableavionics_lastline_combat_setup";

    private static LocationAPI swappedLocation;
    private static String originalBackground;

    private boolean simulation;

    //swap the background before startBattle() copies the old one
    public static void prepareSimulationBattle(
            BattleCreationContext context,
            LocationAPI location
    ) {
        restoreSimulationBackground();
        context.getOtherFleet().getMemoryWithoutUpdate().set(SIMULATION_RUNNING_KEY, true);
        if (location == null) return;

        swappedLocation = location;
        originalBackground = location.getBackgroundTextureFilename();
        location.setBackgroundTextureFilename(SIMULACRUM_BACKGROUND);
    }

    public static void restoreSimulationBackground() {
        if (swappedLocation != null) {
            swappedLocation.setBackgroundTextureFilename(originalBackground);
        }
        swappedLocation = null;
        originalBackground = null;
    }

    public static boolean isSimulationBattleActive(CampaignFleetAPI fleet) {
        //leave the sim flag alone, backFromEngagement() still needs it to reset ships and rep
        return fleet != null && fleet.getMemoryWithoutUpdate().getBoolean(SIMULATION_RUNNING_KEY);
    }

    @Override
    public void initBattle(
            BattleCreationContext context,
            MissionDefinitionAPI loader
    ) {
        context.aiRetreatAllowed = false;
        context.fightToTheLast = true;
        context.objectivesAllowed = true;
        simulation = isSimulationBattleActive(context.getOtherFleet());
        if (!simulation) {
            //in case the last sim got interrupted
            restoreSimulationBackground();
        }
        super.initBattle(context, loader);
    }

    @Override
    public void afterDefinitionLoad(CombatEngineAPI engine) {
        super.afterDefinitionLoad(engine);
        if (engine.getCustomData().containsKey(COMBAT_SETUP_KEY)) return;
        engine.getCustomData().put(COMBAT_SETUP_KEY, Boolean.TRUE);
        engine.addPlugin(new DASubject71CombatMusic());
        engine.addPlugin(new DALastLineOpeningEscortPlugin());
        if (simulation) {
            engine.addPlugin(
                    new DASimulacrumScanlineOverlay()
            );
        }
    }

    @Override
    protected void addClosestPlanet() {
        if (!simulation) {
            super.addClosestPlanet();
        }
    }

}
