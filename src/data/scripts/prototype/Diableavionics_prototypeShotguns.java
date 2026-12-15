package data.scripts.prototype;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.AutofireAIPlugin;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatUIAPI;
import com.fs.starfarer.api.combat.FluxTrackerAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.WeaponGroupAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.loading.ProjectileWeaponSpecAPI;
import com.fs.starfarer.api.loading.WeaponGroupType;
import data.scripts.weapons.Diableavionics_virtuous_sniperEffect;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

public class Diableavionics_prototypeShotguns extends BaseEveryFrameCombatPlugin {
    private static final String LEFT_ID = "diableavionics_prototype_shotgun_L";
    private static final String RIGHT_ID = "diableavionics_prototype_shotgun_R";
    private static final String PUNCH_ID = "diableavionics_prototype_shotgun_punch";
    private static final String FIRE_CONTROL = "SHIP_FIRE";
    private static final String STATUS_ICON = "graphics/icons/hullsys/ammo_feeder.png";
    private static final float AI_FLUX_LIMIT = 0.65f;

    private final CombatEngineAPI engine;
    private final ShipAPI ship;
    private final List<Shotgun> shotguns;
    private final ProjectileWeaponSpecAPI punch;
    private boolean triggerDown;

    private Diableavionics_prototypeShotguns(ShipAPI ship, CombatEngineAPI engine, List<Shotgun> shotguns) {
        this.ship = ship;
        this.engine = engine;
        this.shotguns = shotguns;
        punch = (ProjectileWeaponSpecAPI) Global.getSettings().getWeaponSpec(PUNCH_ID);
    }

    public static void install(ShipAPI ship, CombatEngineAPI engine) {
        List<Shotgun> shotguns = new ArrayList<>();
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (LEFT_ID.equals(weapon.getId()) || RIGHT_ID.equals(weapon.getId())) {
                shotguns.add(new Shotgun(weapon));
            }
        }
        if (!shotguns.isEmpty()) engine.addPlugin(new Diableavionics_prototypeShotguns(ship, engine, shotguns));
    }

    @Override
    public void processInputPreCoreControls(float amount, List<InputEventAPI> events) {
        if (!ship.isAlive() || engine.isCombatOver()) {
            engine.removePlugin(this);
            return;
        }

        CombatUIAPI ui = engine.getCombatUI();
        boolean playerControlled = ship == engine.getPlayerShip() && ui != null && !ui.isAutopilotOn();
        boolean manualControls = playerControlled
                && !ui.isShowingCommandUI() && !ui.isShowingDeploymentDialog() && !engine.isUIShowingDialog()
                && !ui.isDisablePlayerShipControlOneFrame() && !engine.isPaused();
        boolean pressed = false;
        boolean released = false;
        if (manualControls) {
            for (InputEventAPI event : events) {
                if (!event.isConsumed() && !event.isRepeat() && event.isControlDownEvent(FIRE_CONTROL)) {
                    pressed |= !triggerDown;
                    triggerDown = true;
                } else if (event.isControlUpEvent(FIRE_CONTROL)) {
                    released |= triggerDown;
                    triggerDown = false;
                }
            }
        } else {
            triggerDown = false;
        }

        // RC10 consumes the one-frame fire flags before the weapon effect callback.
        float now = engine.getTotalElapsedTime(false);
        Vector2f launchVelocity = new Vector2f(ship.getVelocity());
        for (Shotgun gun : shotguns) {
            WeaponGroupAPI group = ship.getWeaponGroupFor(gun.weapon);
            // The selected group takes manual fire input even if it is set to autofire.
            boolean manualGroup = manualControls && group != null && group == ship.getSelectedGroupAPI();

            if (engine.isPaused() || now < gun.cooldownEnds) {
                if (!engine.isPaused()) gun.weapon.setForceNoFireOneFrame(true);
                gun.resetCharge();
                gun.finishManualBurst = false;
                if (manualGroup) showStatus(gun, "Cooling down");
            } else if (manualGroup) {
                advanceManual(gun, group, now, pressed, released, launchVelocity);
            } else {
                gun.manualGroup = null;
                gun.finishManualBurst = false;
                if (playerControlled || group == null || !group.isAutofiring()) gun.resetCharge();
                else advanceAI(gun, group, now, launchVelocity);
            }
        }
    }

    private void advanceManual(Shotgun gun, WeaponGroupAPI group, float now, boolean pressed,
                               boolean released, Vector2f launchVelocity) {
        WeaponAPI weapon = gun.weapon;
        gun.target = null;

        if (gun.finishManualBurst) {
            // The stock burst is interruptible. Keep the native trigger on through the burst.
            gun.finishManualBurst = weapon.isInBurst();
            if (gun.finishManualBurst) {
                weapon.setForceFireOneFrame(true);
                return;
            }
        }

        if (pressed && (group.getType() == WeaponGroupType.LINKED || group.getActiveWeapon() == weapon)) {
            gun.manualGroup = group;
            gun.chargeStarted = now;
        }
        if (gun.manualGroup != group) {
            gun.resetCharge();
            if (triggerDown && !weapon.isInBurst()) weapon.setForceNoFireOneFrame(true);
            return;
        }

        boolean fullyCharged = now - gun.chargeStarted >= punch.getChargeTime();
        if (released) {
            if (canFire(weapon)) {
                if (fullyCharged) {
                    weapon.setForceNoFireOneFrame(true);
                    firePunch(gun, now, launchVelocity);
                } else {
                    weapon.setForceFireOneFrame(true);
                    gun.finishManualBurst = true;
                }
            }
            gun.resetCharge();
        } else if (triggerDown) {
            weapon.setForceNoFireOneFrame(true);
            showStatus(gun, fullyCharged ? "Release to fire punch" : "Charging punch");
        }
    }

    private void advanceAI(Shotgun gun, WeaponGroupAPI group, float now, Vector2f launchVelocity) {
        WeaponAPI weapon = gun.weapon;
        AutofireAIPlugin ai = group.getAutofirePlugin(weapon);
        ShipAPI target = ai == null ? null : ai.getTargetShip();
        if (target == null || !target.isAlive() || target.isFighter() || target.isPhased()
                || ship.getFluxLevel() > AI_FLUX_LIMIT || !canFire(weapon) || !canPayFlux()
                || !inPunchRange(weapon, target)) {
            gun.resetCharge();
            return;
        }
        if (gun.target != target) {
            gun.resetCharge();
            if (!ai.shouldFire()) return;
            gun.target = target;
            gun.chargeStarted = now;
        }
        if (now - gun.chargeStarted < punch.getChargeTime()) {
            weapon.setForceNoFireOneFrame(true);
            return;
        }
        if (ai.shouldFire()) {
            weapon.setForceNoFireOneFrame(true);
            firePunch(gun, now, launchVelocity);
        }
        gun.resetCharge();
    }

    private boolean canFire(WeaponAPI weapon) {
        return !ship.isPhased() && !ship.getFluxTracker().isOverloadedOrVenting()
                && !ship.isHoldFire() && !ship.isHoldFireOneFrame()
                && !weapon.isDisabled() && !weapon.isForceDisabled() && !weapon.isInBurst()
                && weapon.getCooldownRemaining() <= 0f && weapon.getAmmo() > 0;
    }

    private boolean inPunchRange(WeaponAPI weapon, ShipAPI target) {
        float reach = punch.getMaxRange() + target.getCollisionRadius();
        return Vector2f.sub(target.getLocation(), weapon.getFirePoint(0), null).lengthSquared() <= reach * reach;
    }

    private float getPunchFluxCost() {
        return ship.getMutableStats().getBallisticWeaponFluxCostMod().computeEffective(punch.getEnergyPerShot());
    }

    private boolean canPayFlux() {
        FluxTrackerAPI flux = ship.getFluxTracker();
        return flux.getMaxFlux() - flux.getCurrFlux() >= getPunchFluxCost();
    }

    private void firePunch(Shotgun gun, float now, Vector2f launchVelocity) {
        if (!canPayFlux()) return;
        WeaponAPI weapon = gun.weapon;
        Vector2f origin = weapon.getFirePoint(0);
        if (engine.spawnProjectile(ship, weapon, PUNCH_ID, origin, weapon.getCurrAngle(), launchVelocity) == null) return;

        ship.getFluxTracker().increaseFlux(getPunchFluxCost(), false);
        weapon.setAmmo(weapon.getAmmo() - 1);
        gun.cooldownEnds = now + punch.getRefireDelay();
        // Vanilla clamps the displayed cooldown to the original refire delay. The lockout above covers the rest.
        weapon.setRemainingCooldownTo(Math.min(punch.getRefireDelay(), weapon.getRefireDelay()));
        engine.addSmoothParticle(origin, launchVelocity, 100f, 1f, 0.16f, Color.PINK);
        Global.getSoundPlayer().playSound("diableavionics_virtuousShotgun_fire", 0.75f, 1f, origin, launchVelocity);
        Diableavionics_virtuous_sniperEffect.applyRecoil(weapon, LEFT_ID.equals(weapon.getId()));
    }

    private void showStatus(Shotgun gun, String message) {
        String title = LEFT_ID.equals(gun.weapon.getId()) ? "Left Auto-Shotgun" : "Right Auto-Shotgun";
        engine.maintainStatusForPlayerShip(gun, STATUS_ICON, title, message, false);
    }

    private static class Shotgun {
        final WeaponAPI weapon;
        WeaponGroupAPI manualGroup;
        ShipAPI target;
        float chargeStarted;
        float cooldownEnds;
        boolean finishManualBurst;

        Shotgun(WeaponAPI weapon) {
            this.weapon = weapon;
        }

        void resetCharge() {
            manualGroup = null;
            target = null;
        }
    }
}
