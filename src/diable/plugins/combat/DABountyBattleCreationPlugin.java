package diable.plugins.combat;

import com.fs.starfarer.api.combat.BattleCreationContext;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.combat.BattleCreationPluginImpl;
import com.fs.starfarer.api.mission.MissionDefinitionAPI;

public class DABountyBattleCreationPlugin extends BattleCreationPluginImpl {
    @Override
    public void initBattle(BattleCreationContext context, MissionDefinitionAPI loader) {
        super.initBattle(context, loader);
        context.enemyDeployAll = true;
        //keep MagicLib's bounty settings
        if (context.getOtherFleet().getMemoryWithoutUpdate().getBoolean(MemFlags.FLEET_FIGHT_TO_THE_LAST)) {
            context.aiRetreatAllowed = false;
            context.fightToTheLast = true;
        }
    }
}
