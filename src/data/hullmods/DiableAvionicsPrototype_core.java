package data.hullmods;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatUIAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.combat.WeaponAPI;
import data.scripts.prototype.Diableavionics_prototypeDroneSubsystem;
import data.scripts.prototype.Diableavionics_prototypeShotguns;
import data.scripts.prototype.Diableavionics_prototypeState;
import data.scripts.prototype.Diableavionics_prototypeTracerSubsystem;
import data.scripts.util.MiscUtilsKt;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.subsystems.MagicSubsystemsManager;
import org.magiclib.util.MagicIncompatibleHullmods;

import java.util.ArrayList;
import java.util.List;

public class DiableAvionicsPrototype_core extends BaseHullMod {
    private static final ThreadLocal<Boolean> REFRESHING_REFIT = ThreadLocal.withInitial(() -> false);

    private static final String HEAD_SLOT = "HEAD";

    private static final List<String> HEADS = new ArrayList<>();

    static {
        HEADS.add("diableavionics_prototype_head_burchel");
        HEADS.add("diableavionics_prototype_head_winee");
        HEADS.add("diableavionics_prototype_head_plover");
    }

    private static final String CORE_ID = "diableavionics_prototypeCore";
    private static final List<String> BLOCKED_HULLMODS = new ArrayList<>();

    static {
        BLOCKED_HULLMODS.add("shield_shunt");
        BLOCKED_HULLMODS.add("frontemitter");
        BLOCKED_HULLMODS.add("adaptiveshields");
    }

    private static final String RUNTIME_KEY = "diableavionics_prototype_coreRuntime";
    private static final String COUNTERMEASURES_SLOT = "COUNTERMEASURES";

    private static final int RECALL_KEY = Keyboard.KEY_T;
    private static final float DOUBLE_TAP_WINDOW = 0.25f;

    private static final String BOOST_ID = "diableavionics_prototype_quickBoost";

    private static final float BOOST_DURATION = 0.3f;
    private static final float BOOST_COOLDOWN = 1.5f;
    private static final float BOOST_IMPULSE = 250f;
    private static final float BOOST_SPEED_BONUS = 300f;
    private static final float BOOST_ACCEL_BONUS = 3000f;
    private static final float BOOST_FLUX_COST = 200f;

    private static final String FLARE_WEAPON_ID = "flarelauncher1";
    private static final int FLARE_COUNT = 4;
    private static final float FLARE_SPREAD = 90f;

    private static final class DoubleTap {
        private boolean wasDown = false;
        private float lastTap = -1f;

        boolean poll(boolean down, float now) {
            boolean fired = false;
            if (down && !wasDown) {
                if (lastTap >= 0f && now - lastTap <= DOUBLE_TAP_WINDOW) {
                    lastTap = -1f;
                    fired = true;
                } else {
                    lastTap = now;
                }
            }
            wasDown = down;
            return fired;
        }

        void clear() {
            wasDown = false;
            lastTap = -1f;
        }
    }

    private static final class Runtime {
        final DoubleTap recallTap = new DoubleTap();
        boolean boostButtonDown = false;
        float boostRemaining = 0f;
        float boostCooldown = 0f;
        boolean droneWasAlive = false;
        boolean droneWasOverloaded = false;
        int boostForward = 0;
        int boostLeft = 0;
    }

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        if (REFRESHING_REFIT.get()) return;
        if (stats.getVariant() == null) return;

        for (String h : HEADS) {
            if (stats.getVariant().getHullMods().contains(h)) return;
        }

        int next = 0;
        String current = stats.getVariant().getWeaponId(HEAD_SLOT);
        int currentIndex = current == null ? -1 : HEADS.indexOf(current);
        if (currentIndex >= 0) next = (currentIndex + 1) % HEADS.size();

        String head = HEADS.get(next);
        stats.getVariant().addMod(head);
        stats.getVariant().clearSlot(HEAD_SLOT);
        stats.getVariant().addWeapon(HEAD_SLOT, head);

        REFRESHING_REFIT.set(true);
        try {
            MiscUtilsKt.syncVariant(stats.getFleetMember(), true);
        } finally {
            REFRESHING_REFIT.remove();
        }
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        for (String blocked : BLOCKED_HULLMODS) {
            if (ship.getVariant().getHullMods().contains(blocked)) {
                MagicIncompatibleHullmods.removeHullmodWithWarning(ship.getVariant(), blocked, CORE_ID);
            }
        }
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || engine.isPaused()) return;
        if (!ship.isAlive() || ship.isHulk()) return;

        Runtime rt = runtime(ship, engine);

        pollKeys(ship, engine, rt);
        trackDrone(ship, rt);
        advanceQuickBoost(ship, amount, rt);

        if (Diableavionics_prototypeState.isCountermeasuresRequested(ship)) {
            Diableavionics_prototypeState.setCountermeasuresRequested(ship, false);
            fireCountermeasures(ship, engine);
        }
    }

    private static Runtime runtime(ShipAPI ship, CombatEngineAPI engine) {
        Object stored = ship.getCustomData().get(RUNTIME_KEY);
        if (stored instanceof Runtime) return (Runtime) stored;

        Runtime created = new Runtime();
        ship.setCustomData(RUNTIME_KEY, created);
        ship.setShield(ShieldType.NONE, 0f, 1f, 1f);
        MagicSubsystemsManager.addSubsystemToShip(ship, new Diableavionics_prototypeDroneSubsystem(ship));
        MagicSubsystemsManager.addSubsystemToShip(ship, new Diableavionics_prototypeTracerSubsystem(ship));
        Diableavionics_prototypeShotguns.install(ship, engine);
        return created;
    }

    private void pollKeys(ShipAPI ship, CombatEngineAPI engine, Runtime rt) {
        CombatUIAPI ui = engine.getCombatUI();
        boolean piloted = engine.getPlayerShip() == ship && ui != null && !ui.isAutopilotOn()
                && !ui.isShowingCommandUI() && !ui.isShowingDeploymentDialog() && !engine.isUIShowingDialog()
                && !ui.isDisablePlayerShipControlOneFrame();
        boolean boostButtonDown = Mouse.isCreated() && Mouse.isButtonDown(1);
        boolean boostPressed = boostButtonDown && !rt.boostButtonDown;
        rt.boostButtonDown = boostButtonDown;
        if (!piloted) {
            rt.recallTap.clear();
            return;
        }

        float now = engine.getTotalElapsedTime(false);
        if (boostPressed) {
            tryStartBoost(ship, rt);
        }
        if (rt.recallTap.poll(Keyboard.isKeyDown(RECALL_KEY), now)) {
            Diableavionics_prototypeState.setDroneRecalled(ship, !Diableavionics_prototypeState.isDroneRecalled(ship));
        }
    }

    private void trackDrone(ShipAPI ship, Runtime rt) {
        ShipAPI drone = Diableavionics_prototypeState.getDrone(ship);
        boolean recalled = Diableavionics_prototypeState.isDroneRecalled(ship);
        boolean detonated = Diableavionics_prototypeState.isDroneDetonated(ship);

        boolean exists = drone != null && drone.isAlive() && !drone.isHulk();
        boolean guarding = exists && !recalled && !detonated;
        boolean overloaded = guarding && drone.getFluxTracker().isOverloaded();

        boolean destroyed = rt.droneWasAlive && !exists && !recalled && !detonated;
        boolean popped = destroyed || (overloaded && !rt.droneWasOverloaded);
        if (popped) {
            Diableavionics_prototypeState.setShieldPopped(ship, true);
            Diableavionics_prototypeState.setCountermeasuresRequested(ship, true);
        } else if (guarding && !overloaded) {
            Diableavionics_prototypeState.setShieldPopped(ship, false);
        }

        Diableavionics_prototypeState.setDroneAlive(ship, guarding);
        rt.droneWasAlive = guarding;
        rt.droneWasOverloaded = overloaded;
    }

    private void advanceQuickBoost(ShipAPI ship, float amount, Runtime rt) {
        rt.boostCooldown = Math.max(0f, rt.boostCooldown - amount);

        MutableShipStatsAPI stats = ship.getMutableStats();
        if (rt.boostRemaining > 0f) {
            rt.boostRemaining -= amount;
            float level = Math.max(0f, rt.boostRemaining / BOOST_DURATION);
            stats.getMaxSpeed().modifyFlat(BOOST_ID, BOOST_SPEED_BONUS * level);
            stats.getAcceleration().modifyFlat(BOOST_ID, BOOST_ACCEL_BONUS * level);
            steerBoost(ship, rt);
            ship.getEngineController().extendFlame(BOOST_ID, 1.5f * level, 0.5f * level, level);
            Diableavionics_prototypeState.setQuickBoosting(ship, true);
        } else if (Diableavionics_prototypeState.isQuickBoosting(ship)) {
            stats.getMaxSpeed().unmodify(BOOST_ID);
            stats.getAcceleration().unmodify(BOOST_ID);
            Diableavionics_prototypeState.setQuickBoosting(ship, false);
        }
    }

    private void tryStartBoost(ShipAPI ship, Runtime rt) {
        if (rt.boostCooldown > 0f || rt.boostRemaining > 0f) return;
        if (ship.getFluxTracker().isOverloadedOrVenting()) return;
        if (ship.getFluxTracker().getCurrFlux() + BOOST_FLUX_COST >= ship.getFluxTracker().getMaxFlux()) return;

        ship.getFluxTracker().increaseFlux(BOOST_FLUX_COST, false);
        rt.boostRemaining = BOOST_DURATION;
        rt.boostCooldown = BOOST_COOLDOWN;

        rt.boostForward = axis(Keyboard.KEY_W, Keyboard.KEY_S);
        rt.boostLeft = axis(Keyboard.KEY_A, Keyboard.KEY_D) + axis(Keyboard.KEY_Q, Keyboard.KEY_E);
        rt.boostLeft = Integer.signum(rt.boostLeft);
        if (rt.boostForward == 0 && rt.boostLeft == 0) rt.boostForward = 1;

        double forward = Math.toRadians(ship.getFacing());
        double left = Math.toRadians(ship.getFacing() + 90f);
        Vector2f direction = new Vector2f(
                (float) (Math.cos(forward) * rt.boostForward + Math.cos(left) * rt.boostLeft),
                (float) (Math.sin(forward) * rt.boostForward + Math.sin(left) * rt.boostLeft)
        );
        direction.normalise();
        direction.scale(BOOST_IMPULSE);
        Vector2f.add(ship.getVelocity(), direction, ship.getVelocity());
    }

    private static int axis(int positiveKey, int negativeKey) {
        return (Keyboard.isKeyDown(positiveKey) ? 1 : 0) - (Keyboard.isKeyDown(negativeKey) ? 1 : 0);
    }

    private static void steerBoost(ShipAPI ship, Runtime rt) {
        if (rt.boostForward > 0) ship.giveCommand(ShipCommand.ACCELERATE, null, 0);
        if (rt.boostForward < 0) ship.giveCommand(ShipCommand.ACCELERATE_BACKWARDS, null, 0);
        if (rt.boostLeft > 0) ship.giveCommand(ShipCommand.STRAFE_LEFT, null, 0);
        if (rt.boostLeft < 0) ship.giveCommand(ShipCommand.STRAFE_RIGHT, null, 0);
    }

    private void fireCountermeasures(ShipAPI ship, CombatEngineAPI engine) {
        WeaponAPI launcher = findWeapon(ship);
        if (launcher != null) launcher.setForceFireOneFrame(true);

        float start = ship.getFacing() + 180f - FLARE_SPREAD / 2f;
        float step = FLARE_COUNT > 1 ? FLARE_SPREAD / (FLARE_COUNT - 1) : 0f;
        for (int i = 0; i < FLARE_COUNT; i++) {
            engine.spawnProjectile(ship, null, FLARE_WEAPON_ID, new Vector2f(ship.getLocation()), start + step * i, ship.getVelocity());
        }
    }

    private static WeaponAPI findWeapon(ShipAPI ship) {
        for (WeaponAPI w : ship.getAllWeapons()) {
            if (DiableAvionicsPrototype_core.COUNTERMEASURES_SLOT.equals(w.getSlot().getId())) return w;
        }
        return null;
    }

    @Override
    public boolean isApplicableToShip(ShipAPI ship) {
        return ship.getHullSpec().getHullId().startsWith("diableavionics_prototype");
    }
}
