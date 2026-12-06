package data.scripts.prototype;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.drones.DroneFormation;
import org.magiclib.subsystems.drones.MagicDroneSubsystem;
import org.magiclib.subsystems.drones.PIDController;

import java.awt.Color;
import java.util.Map;

public class Diableavionics_prototypeDroneSubsystem extends MagicDroneSubsystem {
    private static final String DRONE_WING = "diableavionics_prototype_drone_wing";

    private static final float REBUILD_TIME = 20f;
    private static final float GUARD_DISTANCE_MULT = 0.8f;
    private static final float GUARD_ANGLE_OFFSET = -20f;

    private static final float SHIELD_LINGER = 0.5f;
    private static final float QUICK_BOOST_EXTENSION = 0.75f;

    private static final float RAM_CONTACT_MULT = 0.6f;
    private static final float RAM_DAMAGE = 1000f;
    private static final float RAM_EMP = 1500f;
    private static final Color RAM_EXPLOSION_COLOR = new Color(100, 165, 255, 255);

    private float shieldTimer = 0f;
    private boolean wasQuickBoosting = false;

    private boolean hasStoredDrone = false;
    private float storedHullLevel = 1f;
    private float storedFlux = 0f;

    public Diableavionics_prototypeDroneSubsystem(ShipAPI ship) {
        super(ship);
    }

    @Override
    public String getDroneVariant() {
        return DRONE_WING;
    }

    @Override
    public int getMaxDeployedDrones() {
        return 1;
    }

    @Override
    public float getBaseChargeRechargeDuration() {
        return REBUILD_TIME;
    }

    @Override
    public boolean canAssignKey() {
        return false;
    }

    @Override
    public float getBaseActiveDuration() {
        return 0f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return 0f;
    }

    @Override
    public boolean canActivate() {
        return false;
    }

    @Override
    public boolean shouldActivateAI(float amount) {
        return false;
    }

    @Override
    public int getOrder() {
        return ORDER_SHIP_UNIQUE;
    }

    @Override
    public String getDisplayText() {
        return "Shield Drone";
    }

    @Override
    public String getStateText() {
        return "";
    }

    @Override
    public boolean dronesExplodeWhenShipDies() {
        return true;
    }

    @Override
    public DroneFormation getDroneFormation() {
        return new GuardFormation();
    }

    @Override
    public boolean shouldSpawnDrone() {
        return !Diableavionics_prototypeState.isDroneRecalled(ship);
    }

    @Override
    public ShipAPI spawnDrone() {
        ShipAPI drone = super.spawnDrone();
        Diableavionics_prototypeState.setDrone(ship, drone);
        Diableavionics_prototypeState.setDroneDetonated(ship, false);
        copyShieldStats(ship.getMutableStats(), drone);

        if (hasStoredDrone) {
            hasStoredDrone = false;
            drone.setHitpoints(drone.getMaxHitpoints() * storedHullLevel);
            drone.getFluxTracker().setCurrFlux(storedFlux);
        }
        return drone;
    }

    private static void copyShieldStats(MutableShipStatsAPI from, ShipAPI drone) {
        MutableShipStatsAPI to = drone.getMutableStats();

        to.getShieldDamageTakenMult().applyMods(from.getShieldDamageTakenMult());
        to.getBeamShieldDamageTakenMult().applyMods(from.getBeamShieldDamageTakenMult());
        to.getMissileShieldDamageTakenMult().applyMods(from.getMissileShieldDamageTakenMult());
        to.getProjectileShieldDamageTakenMult().applyMods(from.getProjectileShieldDamageTakenMult());
        to.getEnergyShieldDamageTakenMult().applyMods(from.getEnergyShieldDamageTakenMult());
        to.getKineticShieldDamageTakenMult().applyMods(from.getKineticShieldDamageTakenMult());
        to.getHighExplosiveShieldDamageTakenMult().applyMods(from.getHighExplosiveShieldDamageTakenMult());
        to.getFragmentationShieldDamageTakenMult().applyMods(from.getFragmentationShieldDamageTakenMult());
        to.getShieldUpkeepMult().applyMods(from.getShieldUpkeepMult());
        to.getShieldAbsorptionMult().applyMods(from.getShieldAbsorptionMult());
        to.getShieldTurnRateMult().applyMods(from.getShieldTurnRateMult());
        to.getShieldUnfoldRateMult().applyMods(from.getShieldUnfoldRateMult());
        to.getShieldSoftFluxConversion().applyMods(from.getShieldSoftFluxConversion());
        to.getShieldMalfunctionChance().applyMods(from.getShieldMalfunctionChance());
        to.getShieldMalfunctionFluxLevel().applyMods(from.getShieldMalfunctionFluxLevel());

        StatBonus toArc = getStatBonus(from, to);

        ShieldAPI shield = drone.getShield();
        if (shield != null) shield.setArc(toArc.computeEffective(shield.getArc()));
    }

    private static StatBonus getStatBonus(MutableShipStatsAPI from, MutableShipStatsAPI to) {
        StatBonus fromArc = from.getShieldArcBonus();
        StatBonus toArc = to.getShieldArcBonus();
        for (Map.Entry<String, MutableStat.StatMod> e : fromArc.getFlatBonuses().entrySet()) {
            toArc.modifyFlat(e.getKey(), e.getValue().value);
        }
        for (Map.Entry<String, MutableStat.StatMod> e : fromArc.getPercentBonuses().entrySet()) {
            toArc.modifyPercent(e.getKey(), e.getValue().value);
        }
        for (Map.Entry<String, MutableStat.StatMod> e : fromArc.getMultBonuses().entrySet()) {
            toArc.modifyMult(e.getKey(), e.getValue().value);
        }
        return toArc;
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if (isPaused) return;

        advanceRecall();

        ShipAPI drone = guardingDrone();
        advanceShieldTimer(amount, drone != null);
        if (drone == null) return;

        boolean shieldUp = holdShield(drone);
        if (shieldUp) checkRam(drone);
    }

    private void advanceShieldTimer(float amount, boolean guarding) {
        boolean boosting = Diableavionics_prototypeState.isQuickBoosting(ship);
        boolean boostStarted = boosting && !wasQuickBoosting;
        wasQuickBoosting = boosting;

        if (!guarding) {
            shieldTimer = 0f;
            return;
        }

        if (ship.getSystem() != null && ship.getSystem().isOn()) {
            shieldTimer = Math.max(shieldTimer, SHIELD_LINGER);
        } else {
            shieldTimer = Math.max(0f, shieldTimer - amount);
        }

        if (boostStarted && shieldTimer > 0f) {
            shieldTimer += QUICK_BOOST_EXTENSION;
        }
    }

    private boolean holdShield(ShipAPI drone) {
        ShieldAPI shield = drone.getShield();
        if (shield == null) return false;

        boolean wanted = shieldTimer > 0f && !drone.getFluxTracker().isOverloadedOrVenting();
        if (wanted) {
            if (shield.isOff()) shield.toggleOn();
            shield.forceFacing(ship.getFacing());
        } else if (shield.isOn()) {
            shield.toggleOff();
        }
        return wanted && shield.isOn();
    }

    private void checkRam(ShipAPI drone) {
        CombatEngineAPI engine = Global.getCombatEngine();
        float reach = drone.getShield().getRadius();

        for (ShipAPI target : engine.getShips()) {
            if (target.getOwner() == ship.getOwner() || target.getOwner() == 100) continue;
            if (!target.isAlive() || target.isHulk() || target.isFighter()) continue;

            float contact = reach + target.getCollisionRadius() * RAM_CONTACT_MULT;
            Vector2f offset = Vector2f.sub(target.getLocation(), drone.getLocation(), null);
            if (offset.lengthSquared() > contact * contact) continue;

            detonate(engine, drone, target);
            return;
        }
    }

    private void detonate(CombatEngineAPI engine, ShipAPI drone, ShipAPI target) {
        Vector2f point = new Vector2f(drone.getLocation());

        Diableavionics_prototypeState.setDroneDetonated(ship, true);
        Diableavionics_prototypeState.setDrone(ship, null);
        getActiveWings().remove(drone);
        shieldTimer = 0f;

        engine.applyDamage(target, point, RAM_DAMAGE, DamageType.KINETIC, RAM_EMP, false, false, ship, true);
        engine.spawnExplosion(point, target.getVelocity(), RAM_EXPLOSION_COLOR, drone.getShield().getRadius() * 2f, 1f);
        engine.applyDamage(drone, point, 1000000f, DamageType.ENERGY, 0f, true, false, drone, false);
    }

    private void advanceRecall() {
        boolean recalled = Diableavionics_prototypeState.isDroneRecalled(ship);
        ShipAPI drone = guardingDrone();

        if (recalled && drone != null) {
            hasStoredDrone = true;
            storedHullLevel = drone.getHullLevel();
            storedFlux = drone.getFluxTracker().getCurrFlux();
            getActiveWings().remove(drone);
            Global.getCombatEngine().removeEntity(drone);
            Diableavionics_prototypeState.setDrone(ship, null);
        } else if (!recalled && hasStoredDrone && guardingDrone() == null && getDronesToSpawn() == 0) {
            setDronesToSpawn(1);
        }
    }

    private ShipAPI guardingDrone() {
        ShipAPI drone = Diableavionics_prototypeState.getDrone(ship);
        if (drone == null || !drone.isAlive() || drone.isHulk()) return null;
        if (!getActiveWings().containsKey(drone)) return null;
        return drone;
    }

    private static final class GuardFormation extends DroneFormation {
        @Override
        public void advance(ShipAPI ship, Map<ShipAPI, ? extends PIDController> drones, float amount) {
            double rad = Math.toRadians(ship.getFacing() + GUARD_ANGLE_OFFSET);
            float distance = ship.getCollisionRadius() * GUARD_DISTANCE_MULT;
            Vector2f point = new Vector2f(
                    ship.getLocation().x + (float) Math.cos(rad) * distance,
                    ship.getLocation().y + (float) Math.sin(rad) * distance
            );

            for (Map.Entry<ShipAPI, ? extends PIDController> entry : drones.entrySet()) {
                entry.getValue().move(point, entry.getKey());
                entry.getValue().rotate(ship.getFacing(), entry.getKey());
            }
        }
    }
}
