package diable.plugins.combat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.impl.combat.BattleCreationPluginImpl;
import diable.scripts.campaign.gulf.DiableGulfPart2CombatPlugin;
import diable.scripts.hullmods.TransverseFailsafe;

//only jump the First Relay in for this fight
public final class DiableGulfPart2BattleCreationPlugin
        extends BattleCreationPluginImpl {

    private static final String INSTALL_KEY =
            "diableavionics_gulf_part2_combat_plugin_installed";
    private final PersonAPI commander;

    public DiableGulfPart2BattleCreationPlugin(PersonAPI commander) {
        this.commander = commander;
    }

    @Override
    public void afterDefinitionLoad(CombatEngineAPI engine) {
        super.afterDefinitionLoad(engine);
        if (engine.getCustomData().containsKey(INSTALL_KEY)) return;

        engine.getCustomData().put(INSTALL_KEY, Boolean.TRUE);
        TransverseFailsafe.install(engine);
        engine.addPlugin(new DiableGulfPart2CombatPlugin(commander));
        Global.getLogger(DiableGulfPart2BattleCreationPlugin.class).info(
                "Installed First Relay combat sequence"
        );
    }
}
