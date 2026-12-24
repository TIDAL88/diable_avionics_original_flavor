package diable.scripts.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DeployedFleetMemberAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.combat.listeners.FleetMemberDeploymentListener;
import com.fs.starfarer.api.combat.listeners.HullDamageAboutToBeTakenListener;
import diable.scripts.campaign.DiasporaWithdrawal;
import diable.scripts.campaign.gulf.DiableGulfPart2Intel;
import diable.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

public final class EmergencyTransverseJump extends BaseHullMod implements FleetMemberDeploymentListener {
    public static final String ID = "diableavionics_emergency_transverse_jump";
    private static final Color JUMP_COLOR = new Color(255, 128, 255);
    private static final float FADE_TIME = 0.5f;

    //apply on deployment so salvaged ships don't keep the hullmod
    public static void install(CombatEngineAPI engine) {
        if (!engine.isInCampaign() || engine.getListenerManager().hasListenerOfClass(EmergencyTransverseJump.class)) return;
        engine.getListenerManager().addListener(Global.getSettings().getHullModSpec(ID).getEffect());
    }

    @Override
    public void reportFleetMemberDeployed(DeployedFleetMemberAPI deployed) {
        if (deployed.isFighterWing()) return;
        applyEffectsAfterShipCreation(deployed.getShip(), ID);
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        if (ship == null || ship.getOriginalOwner() != 1 || ship.isFighter() || ship.isStation()
                || ship.isStationModule() || ship.getFleetMember() == null || ship.hasListenerOfClass(Jump.class)) return;
        if (Global.getSector() == null || Global.getSector().getPlayerFleet() == null) return;
        BattleAPI battle = Global.getSector().getPlayerFleet().getBattle();
        if (battle == null) return;
        CampaignFleetAPI source = battle.getSourceFleet(ship.getFleetMember());
        if (source == null || source.isPlayerFleet() || battle.isOnPlayerSide(source)) return;
        var flags = source.getMemoryWithoutUpdate();
        if (flags.getBoolean(DiableSignalLostFleetFactory.FLEET_KEY)
                || flags.getBoolean(DiableGulfPart2Intel.DEFENDER_MEMKEY)) {
            ship.addListener(new Jump(source));
        }
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return false;
    }

    @Override
    public boolean showInRefitScreenModPickerFor(ShipAPI ship) {
        return false;
    }

    private static final class Jump implements HullDamageAboutToBeTakenListener {
        private final CampaignFleetAPI fleet;
        private boolean jumping;
        private float brightness = 1f;

        private Jump(CampaignFleetAPI fleet) {
            this.fleet = fleet;
        }

        @Override
        public boolean notifyAboutToTakeHullDamage(Object source, ShipAPI ship, Vector2f point, float damage) {
            if (jumping) return true;
            if (damage < ship.getHitpoints()) return false;
            jumping = true;
            ship.setHitpoints(1f);
            //phase anchor exit without the cloak
            Global.getSoundPlayer().playSound("phase_anchor_vanish", 1f, 1f, ship.getLocation(), ship.getVelocity());
            if (ship.getShield() != null && ship.getShield().isOn()) ship.getShield().toggleOff();
            ship.setApplyExtraAlphaToEngines(true);
            ship.addListener((AdvanceableListener) amount -> {
                ship.setRetreating(true, false);
                ship.setPhased(true);
                ship.setHoldFireOneFrame(true);
                ship.blockCommandForOneFrame(ShipCommand.USE_SYSTEM);
                ship.blockCommandForOneFrame(ShipCommand.TOGGLE_SHIELD_OR_PHASE_CLOAK);
                brightness = Math.max(0f, brightness - amount / FADE_TIME);
                ship.setExtraAlphaMult2(brightness);
                ship.setJitter(this, JUMP_COLOR, brightness, 20, ship.getCollisionRadius() * 5f * (1f - brightness));
                if (brightness <= 0f) ship.getLocation().set(0f, 1000000f);
            });
            //only the station's escorts disappear here
            if (fleet.getMemoryWithoutUpdate().getBoolean(DiableGulfPart2Intel.DEFENDER_MEMKEY)
                    && Global.getCombatEngine().getCustomData().putIfAbsent(ID + fleet.getId(), true) == null) {
                Global.getSector().addTransientListener(new DiasporaWithdrawal(fleet));
            }
            return true;
        }
    }
}
