package data.scripts.prototype;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystem;

import java.awt.Color;

public class Diableavionics_prototypeTracerSubsystem extends MagicSubsystem {
    private static final String TRACER_SLOT = "TRACER";
    private static final String TRACER_WEAPON_ID = "diableavionics_prototype_tracer";
    private static final String SKIN_ID = "diableavionics_prototype_skinShield";
    private static final Color SKIN_COLOR = new Color(100, 165, 255, 150);

    private static final float TAG_WINDOW = 1.5f;
    private static final float SKIN_DURATION = 2f;
    private static final float SKIN_DAMAGE_MULT = 0.5f;
    private static final float COOLDOWN = 12f;

    private DamagingProjectileAPI tracer = null;
    private float skinRemaining = 0f;

    public Diableavionics_prototypeTracerSubsystem(ShipAPI ship) {
        super(ship);
    }

    @Override
    public float getBaseInDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseActiveDuration() {
        return TAG_WINDOW;
    }

    @Override
    public float getBaseOutDuration() {
        return 0.1f;
    }

    @Override
    public float getBaseCooldownDuration() {
        return COOLDOWN;
    }

    @Override
    public int getOrder() {
        return ORDER_SHIP_UNIQUE;
    }

    @Override
    public String getDisplayText() {
        return "Quantum Tracer";
    }

    @Override
    public boolean shouldActivateAI(float amount) {
        return false;
    }

    @Override
    public void onActivate() {
        WeaponAPI weapon = findTracerWeapon();
        Vector2f from = weapon != null ? new Vector2f(weapon.getLocation()) : new Vector2f(ship.getLocation());
        float angle = weapon != null ? weapon.getCurrAngle() : ship.getFacing();

        CombatEntityAPI spawned = Global.getCombatEngine().spawnProjectile(ship, weapon, TRACER_WEAPON_ID, from, angle, ship.getVelocity());
        tracer = spawned instanceof DamagingProjectileAPI ? (DamagingProjectileAPI) spawned : null;
    }

    @Override
    public void advance(float amount, boolean isPaused) {
        if (isPaused) return;

        WeaponAPI weapon = findTracerWeapon();
        if (weapon != null) weapon.setForceNoFireOneFrame(true);

        advanceTracer();
        advanceSkin(amount);
    }

    @Override
    public void onShipDeath() {
        super.onShipDeath();
        tracer = null;
        skinRemaining = 0f;
        clearSkin();
    }

    private void advanceTracer() {
        if (tracer == null) return;

        CombatEngineAPI engine = Global.getCombatEngine();
        boolean windowOpen = state == State.IN || state == State.ACTIVE;

        if (tracer.didDamage()) {
            ShipAPI target = resolveTarget(tracer.getDamageTarget());
            tracer = null;
            if (windowOpen && target != null) swap(target);
            return;
        }

        if (!windowOpen || tracer.isExpired() || !engine.isEntityInPlay(tracer)) {
            tracer = null;
        }
    }

    private ShipAPI resolveTarget(CombatEntityAPI hit) {
        if (!(hit instanceof ShipAPI target)) return null;
        if (target.isStationModule() && target.getParentStation() != null) target = target.getParentStation();

        if (!target.isAlive() || target.isHulk()) return null;
        if (target.isStation() || target.isFighter()) return null;
        if (target.getOwner() == ship.getOwner()) return null;
        return target;
    }

    private void swap(ShipAPI target) {
        Vector2f own = new Vector2f(ship.getLocation());
        ship.getLocation().set(target.getLocation());
        target.getLocation().set(own);

        skinRemaining = SKIN_DURATION;
        Diableavionics_prototypeState.setCountermeasuresRequested(ship, true);
    }

    private void advanceSkin(float amount) {
        if (skinRemaining <= 0f) return;

        skinRemaining -= amount;
        if (skinRemaining <= 0f) {
            clearSkin();
            return;
        }

        float level = skinRemaining / SKIN_DURATION;
        stats.getHullDamageTakenMult().modifyMult(SKIN_ID, SKIN_DAMAGE_MULT);
        stats.getArmorDamageTakenMult().modifyMult(SKIN_ID, SKIN_DAMAGE_MULT);
        stats.getEmpDamageTakenMult().modifyMult(SKIN_ID, SKIN_DAMAGE_MULT);
        ship.setJitterUnder(SKIN_ID, SKIN_COLOR, level, 3, 2f, 6f);
    }

    private void clearSkin() {
        stats.getHullDamageTakenMult().unmodify(SKIN_ID);
        stats.getArmorDamageTakenMult().unmodify(SKIN_ID);
        stats.getEmpDamageTakenMult().unmodify(SKIN_ID);
    }

    private WeaponAPI findTracerWeapon() {
        for (WeaponAPI w : ship.getAllWeapons()) {
            if (TRACER_SLOT.equals(w.getSlot().getId())) return w;
        }
        return null;
    }
}
