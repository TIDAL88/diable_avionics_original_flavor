//By Tartiflette, fast and highly customizable Missile AI.
package diable.scripts.ai.missiles;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.GuidedMissileAI;
import com.fs.starfarer.api.combat.MissileAIPlugin;
import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipCommand;
import com.fs.starfarer.api.util.IntervalUtil;
import org.magiclib.util.MagicTargeting;
import java.awt.Color;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class Diableavionics_banishAI implements MissileAIPlugin, GuidedMissileAI {


    //Leading loss without ECCM hullmod. The higher, the less accurate the leading calculation will be.
    //   1: perfect leading with and without ECCM
    //   2: half precision without ECCM
    //   3: a third as precise without ECCM
    //   4, 5, 6 etc : 1/4th, 1/5th, 1/6th etc precision.
    private float ECCM = 1;   //A VALUE BELOW 1 WILL PREVENT THE MISSILE FROM EVER HITTING ITS TARGET!

    //////////////////////
    //    VARIABLES     //
    /// ///////////////////

    //max speed of the missile after modifiers.
    private final float MAX_SPEED;
    //Max range of the missile after modifiers.
    private final float DELAY;

    private final int MAX_RANGE;
    private CombatEngineAPI engine;
    private final MissileAPI MISSILE;
    private CombatEntityAPI target;
    private static final float DAMPING = 0.1f;
    private final Vector2f lead = new Vector2f();
    private final IntervalUtil timer = new IntervalUtil(0.1f, 0.15f);

    //////////////////////
    //  DATA COLLECTING //

    /// ///////////////////

    public Diableavionics_banishAI(MissileAPI missile) {
        this.MISSILE = missile;
        MAX_SPEED = 500 * MISSILE.getSource().getMutableStats().getMissileMaxSpeedBonus().getBonusMult();
        MAX_RANGE = (int) missile.getWeapon().getRange();
        if (missile.getSource().getVariant().getHullMods().contains("eccm")) {
            ECCM = 1;
            DELAY = 0.6f;
        } else {
            DELAY = 1f;
        }
    }

    //////////////////////
    //   MAIN AI LOOP   //

    /// ///////////////////

    @Override
    public void advance(float amount) {
        if (engine != Global.getCombatEngine()) {
            this.engine = Global.getCombatEngine();
        }

        //skip the AI if the game is paused, the missile is engineless or fading
        if (Global.getCombatEngine().isPaused() || MISSILE.isFading() || MISSILE.isFizzling()) {
            return;
        }

        //assigning a target if there is none, or it got destroyed
        if (target == null || target.getOwner() == MISSILE.getOwner()
                || ((target instanceof ShipAPI && ((ShipAPI) target).isHulk())
                || !engine.isEntityInPlay(target)
        )
        ) {
            setTarget(MagicTargeting.pickTarget(MISSILE, MagicTargeting.targetSeeking.NO_RANDOM, MAX_RANGE, 360, 0, 0, 1, 1, 1, false));
            //slow down while looking for a target
            MISSILE.giveCommand(ShipCommand.DECELERATE);
            timer.forceIntervalElapsed();
            return;
        }


        timer.advance(amount);
        //finding lead point to aim to
        if (timer.intervalElapsed()) {
            //best intercepting point
            var point = AIUtils.getBestInterceptPoint(
                    MISSILE.getLocation(),
                    MAX_SPEED * ECCM, //if eccm is intalled the point is accurate, otherwise it's placed closer to the target (almost tailchasing)
                    target.getLocation(),
                    target.getVelocity()
            );
            if (point == null) lead.set(target.getLocation());
            else lead.set(point);
        }

        float heading = VectorUtils.getAngle(MISSILE.getLocation(), lead);
        float aimAngle = MathUtils.getShortestRotation(MISSILE.getFacing(), heading);
        if (MISSILE.getElapsed() > DELAY && Math.abs(aimAngle) < 1f) {
            engine.spawnProjectile(MISSILE.getSource(), MISSILE.getWeapon(), "diableavionics_banishWarhead", MISSILE.getLocation(), MISSILE.getFacing(), MISSILE.getVelocity());
            engine.addHitParticle(MISSILE.getLocation(), MISSILE.getVelocity(), 50, 0.5f, 0.5f, Color.cyan);
            engine.addHitParticle(MISSILE.getLocation(), MISSILE.getVelocity(), 100, 0.5f, 0.1f, Color.white);
            Global.getSoundPlayer().playSound("diableavionics_banish_stage", 1, 1, MISSILE.getLocation(), MISSILE.getVelocity());
            engine.removeEntity(MISSILE);

            return;
        }

        MISSILE.giveCommand(ShipCommand.DECELERATE);
        MISSILE.giveCommand(aimAngle < 0f ? ShipCommand.TURN_RIGHT : ShipCommand.TURN_LEFT);
        //ease off before we swing past the target
        if (Math.abs(aimAngle) < Math.abs(MISSILE.getAngularVelocity()) * DAMPING) {
            MISSILE.setAngularVelocity(aimAngle / DAMPING);
        }
    }

    @Override
    public CombatEntityAPI getTarget() {
        return target;
    }

    @Override
    public void setTarget(CombatEntityAPI target) {
        this.target = target;
    }
}
