//by Tartiflette, Anti-missile missile AI: precise and able to randomly choose a target between nearby enemy missiles.
//feel free to use it, credit is appreciated but not mandatory
//V2 done
package diable.scripts.ai.missiles;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import org.lazywizard.lazylib.FastTrig;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.VectorUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lazywizard.lazylib.combat.CombatUtils;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicRender;

import java.awt.*;
import java.util.List;

public class Diableavionics_antiMissileAI implements MissileAIPlugin, GuidedMissileAI {
    private CombatEngineAPI engine;
    private final MissileAPI missile;
    private CombatEntityAPI target;
    private final static Vector2f lead = new Vector2f();
    //data
    private final float MAX_SPEED;
    private final Color EXPLOSION_COLOR = new Color(255, 0, 0, 255);
    private final Color PARTICLE_COLOR = new Color(240, 200, 50, 255);
    private final static Vector2f vel = new Vector2f();
    public Diableavionics_antiMissileAI(MissileAPI missile) {
        this.missile = missile;
        MAX_SPEED = missile.getMaxSpeed() * 1.25f; //slight over lead
    }

    @Override
    public void advance(float amount) {

        if (engine != Global.getCombatEngine()) {
            this.engine = Global.getCombatEngine();
        }

        if (Global.getCombatEngine().isPaused() || missile.isFading() || missile.isFizzling()) {
            return;
        }

        // if there is no target, assign one
        if (target == null
                || !Global.getCombatEngine().isEntityInPlay(target)
                || target.getOwner() == missile.getOwner()
        ) {
            missile.giveCommand(ShipCommand.ACCELERATE);

            int targetSearchRange = (int) (missile.getWeapon().getRange() * 1.5f * (missile.getMaxFlightTime() - missile.getFlightTime()) / missile.getMaxFlightTime());
            WeightedRandomPicker<MissileAPI> targetPicker = getTargetPicker(missile.getSource(), missile.getLocation(), targetSearchRange);
            List<MissileAPI> near = CombatUtils.getMissilesWithinRange(missile.getLocation(), targetSearchRange);
            if (!near.isEmpty()) {
                for (MissileAPI m : near) {
                    if (m == missile) continue;
                    if (m.getOwner() == missile.getOwner()) {
                        if (m.getWeaponSpec() != null && m.getWeaponSpec().getWeaponId().equals(missile.getWeaponSpec().getWeaponId())) {
                            if (m.getMissileAI() instanceof Diableavionics_antiMissileAI ai) {
                                if (ai.target instanceof MissileAPI otherMissileTarget) {
                                    int index = targetPicker.getItems().indexOf(otherMissileTarget);
                                    if (index >= 0) {
                                        targetPicker.setWeight(index, targetPicker.getWeight(index) * 0.66f);
                                    }
                                }
                            }
                        }
                    }
                }
            }

            target = targetPicker.pick();

            return;
        }

        //finding lead point to aim to    
        float dist = MathUtils.getDistanceSquared(missile.getLocation(), target.getLocation());
        if (dist < 2500) {
            proximityFuse();
            return;
        }
        var point = AIUtils.getBestInterceptPoint(
                missile.getLocation(),
                MAX_SPEED,
                target.getLocation(),
                target.getVelocity()
        );
        lead.set(point);
        if (lead.x == 0 || lead.y == 0){
            lead.set(target.getLocation());
        }
        //best velocity vector angle for interception
        float correctAngle = VectorUtils.getAngle(
                missile.getLocation(),
                lead
        );
        float correction = MathUtils.getShortestRotation(VectorUtils.getFacing(missile.getVelocity()), correctAngle);
        if (correction > 0) {
            correction = -11.25f * ((float) Math.pow(FastTrig.cos(MathUtils.FPI * correction / 90) + 1, 2) - 4);
        } else {
            correction = 11.25f * ((float) Math.pow(FastTrig.cos(MathUtils.FPI * correction / 90) + 1, 2) - 4);
        }
        correctAngle += correction;

        //turn the missile
        float aimAngle = MathUtils.getShortestRotation(missile.getFacing(), correctAngle);
        if (aimAngle < 0) {
            missile.giveCommand(ShipCommand.TURN_RIGHT);
        } else {
            missile.giveCommand(ShipCommand.TURN_LEFT);
        }
        if (Math.abs(aimAngle) < 45) {
            missile.giveCommand(ShipCommand.ACCELERATE);
        }

        // Damp angular velocity if we're getting close to the target angle
        float DAMPING = 0.05f;
        if (Math.abs(aimAngle) < Math.abs(missile.getAngularVelocity()) * DAMPING) {
            missile.setAngularVelocity(aimAngle / DAMPING);
        }
    }

    void proximityFuse() {
        engine.applyDamage(
                target,
                target.getLocation(),
                missile.getDamageAmount(),
                DamageType.FRAGMENTATION,
                0f,
                false,
                false,
                missile.getSource()
        );
        DamagingExplosionSpec boom = getDamagingExplosionSpec(this.missile);
        engine.spawnDamagingExplosion(boom, missile.getSource(), missile.getLocation());
        if (MagicRender.screenCheck(0.1f, missile.getLocation())) {
            engine.addHitParticle(
                    missile.getLocation(),
                    vel,
                    100,
                    1,
                    0.25f,
                    EXPLOSION_COLOR
            );
            int NUM_PARTICLES = 20;
            for (int i = 0; i < NUM_PARTICLES; i++) {
                float axis = (float) Math.random() * 360;
                float range = (float) Math.random() * 100;
                engine.addHitParticle(
                        MathUtils.getPointOnCircumference(missile.getLocation(), range / 5, axis),
                        MathUtils.getPointOnCircumference(new Vector2f(), range, axis),
                        2 + (float) Math.random() * 2,
                        1,
                        1 + (float) Math.random(),
                        PARTICLE_COLOR
                );
            }
            engine.applyDamage(
                    missile,
                    missile.getLocation(),
                    missile.getHitpoints() * 2f,
                    DamageType.FRAGMENTATION,
                    0f,
                    false,
                    false,
                    missile
            );
        } else {
            engine.removeEntity(missile);
        }
    }

    private static DamagingExplosionSpec getDamagingExplosionSpec(MissileAPI missile) {
        DamagingExplosionSpec boom = new DamagingExplosionSpec(
                0.1f,
                100,
                50,
                missile.getDamageAmount(),
                50,
                CollisionClass.PROJECTILE_NO_FF,
                CollisionClass.PROJECTILE_FIGHTER,
                2,
                5,
                5,
                25,
                new Color(225, 100, 0),
                new Color(200, 100, 25)
        );
        boom.setDamageType(DamageType.FRAGMENTATION);
        boom.setShowGraphic(false);
        boom.setSoundSetId("explosion_flak");
        return boom;
    }

    @Override
    public CombatEntityAPI getTarget() {
        return target;
    }

    @Override
    public void setTarget(CombatEntityAPI target) {
        this.target = target;
    }

    private static WeightedRandomPicker<MissileAPI> getTargetPicker(CombatEntityAPI source, Vector2f searchPos, float maxRange) {
        CombatEngineAPI engine = Global.getCombatEngine();
        WeightedRandomPicker<MissileAPI> missilePicker = new WeightedRandomPicker<>();

        List<MissileAPI> missiles = engine.getMissiles();
        for (MissileAPI m : missiles) {
            if (!m.isFading() && m.getOwner() != source.getOwner() && m.getCollisionClass() != CollisionClass.NONE && m.getSpec().isRenderTargetIndicator()) { //is the missile alive, hittable and hostile
                if (CombatUtils.isVisibleToSide(m, source.getOwner()) && MathUtils.isPointWithinCircle(searchPos, m.getLocation(), maxRange)) { //is it around
                    missilePicker.add(m, m.getDamageAmount() * (1 + m.getMoveSpeed() / MathUtils.getDistance(source, m)));
                }
            }
        }

        return missilePicker;
    }
}
