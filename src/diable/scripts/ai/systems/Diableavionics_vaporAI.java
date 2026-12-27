package diable.shipsystems.scripts.ai;

import com.fs.starfarer.api.combat.*;
import com.fs.starfarer.api.util.Misc;
import org.lazywizard.lazylib.CollisionUtils;
import org.lazywizard.lazylib.MathUtils;
import org.lazywizard.lazylib.combat.AIUtils;
import org.lwjgl.util.vector.Vector2f;

public class Diableavionics_vaporAI implements ShipSystemAIScript {
    private static final float REACTION_MARGIN = 0.15f;
    private static final float UNSHIELDED_BEAM_LOOKAHEAD = 1f;
    private static final float MIN_UNSHIELDED_DAMAGE = 300f;
    private static final float SHIELD_FLUX_LIMIT = 0.95f;
    private static final float MIN_SHIELD_FLUX = 100f;
    private static final float PURSUIT_DELAY = 1.5f;
    private static final float PURSUIT_ARC = 60f;

    private ShipAPI ship;
    private ShipSystemAPI system;
    private ShipwideAIFlags flags;
    private CombatEngineAPI engine;
    private float pursuitDelay;

    @Override
    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.system = system;
        this.flags = flags;
        this.engine = engine;
    }

    @Override
    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        if (engine.isPaused() || !ship.isAlive() || ship.getShipAI() == null) return;
        if (system.getState() != ShipSystemAPI.SystemState.IDLE || !AIUtils.canUseSystemThisFrame(ship)) return;

        pursuitDelay = Math.max(0f, pursuitDelay - amount);
        if (needsEvasion() || canCloseGap(target)) {
            ship.useSystem();
            pursuitDelay = PURSUIT_DELAY;
        }
    }

    private boolean needsEvasion() {
        float lookahead = system.getChargeUpDur() + REACTION_MARGIN;
        FluxTrackerAPI flux = ship.getFluxTracker();
        float shieldBudget = Math.max(MIN_SHIELD_FLUX, flux.getMaxFlux() * SHIELD_FLUX_LIMIT - flux.getCurrFlux());
        ShieldAPI shield = ship.getShield();
        boolean shieldUp = shield != null && shield.isOn();
        float shieldCost = shieldUp ? shield.getFluxPerPointOfDamage()
                * ship.getMutableStats().getShieldDamageTakenMult().getModifiedValue() : 0f;
        float shieldFlux = 0f;
        float armorDamage = 0f;

        Vector2f shipPosition = ship.getLocation();
        Vector2f shipVelocity = ship.getVelocity();
        Vector2f end = new Vector2f();
        for (DamagingProjectileAPI shot : engine.getProjectiles()) {
            if (shot.getOwner() == ship.getOwner() || shot.isFading() || shot.didDamage()
                    || shot.getCollisionClass() == CollisionClass.NONE) continue;

            Vector2f start = shot.getLocation();
            Vector2f velocity = shot.getVelocity();
            //subtract our velocity so we can test against the hull where it is now
            end.set(start.x + (velocity.x - shipVelocity.x) * lookahead,
                    start.y + (velocity.y - shipVelocity.y) * lookahead);
            if (!CollisionUtils.getCollides(start, end, shipPosition, ship.getCollisionRadius())
                    || CollisionUtils.getCollisionPoint(start, end, ship) == null) continue;

            Vector2f shieldImpact = shieldUp ? shieldImpact(shield, start, end) : null;
            DamageType type = shot.getDamageType();
            float damage = shot.getDamageAmount();
            if (shieldImpact != null && shield.isWithinArc(shieldImpact)) {
                shieldFlux += damage * type.getShieldMult() * shieldCost;
            } else {
                armorDamage += damage * type.getArmorMult();
            }
            if (armorDamage >= MIN_UNSHIELDED_DAMAGE || shieldFlux >= shieldBudget) return true;
        }

        for (BeamAPI beam : engine.getBeams()) {
            if (beam.getDamageTarget() != ship || !beam.didDamageThisFrame()
                    || beam.getSource() == null || beam.getSource().getOwner() == ship.getOwner()) continue;

            DamageAPI damage = beam.getDamage();
            //allow a pixel for beams that stop just inside the shield
            if (shieldUp && beam.getTo() != null && shield.isWithinArc(beam.getTo())
                    && !MathUtils.isWithinRange(shield.getLocation(), beam.getTo(), shield.getRadius() - 1f)) {
                shieldFlux += damage.getDamage() * lookahead * damage.getType().getShieldMult() * shieldCost;
            } else {
                armorDamage += damage.getDamage() * UNSHIELDED_BEAM_LOOKAHEAD * damage.getType().getArmorMult();
            }
            if (armorDamage >= MIN_UNSHIELDED_DAMAGE || shieldFlux >= shieldBudget) return true;
        }

        return false;
    }

    private Vector2f shieldImpact(ShieldAPI shield, Vector2f start, Vector2f end) {
        Vector2f center = shield.getLocation();
        float radius = shield.getRadius();
        if (MathUtils.getDistanceSquared(center, start) < radius * radius) return null;
        return Misc.intersectSegmentAndCircle(start, end, center, radius);
    }

    private boolean canCloseGap(ShipAPI target) {
        int maxAmmo = system.getMaxAmmo();
        int reserve = Math.min(maxAmmo - 1, Math.round(maxAmmo * 0.5f));
        if (pursuitDelay > 0f || system.getAmmo() <= reserve
                || !flags.hasFlag(ShipwideAIFlags.AIFlags.PURSUING)
                || target == null || !target.isAlive() || target.isFighter() || target.getOwner() == ship.getOwner()
                || !Misc.isInArc(ship.getFacing(), PURSUIT_ARC, ship.getLocation(), target.getLocation())) return false;

        float distance = MathUtils.getDistance(ship.getLocation(), target.getLocation()) - target.getCollisionRadius();
        float gunRange = 0f;
        for (WeaponAPI weapon : ship.getAllWeapons()) {
            if (!weapon.isDecorative() && !weapon.isDisabled() && !weapon.hasAIHint(WeaponAPI.AIHints.PD)
                    && (weapon.getType() == WeaponAPI.WeaponType.BALLISTIC || weapon.getType() == WeaponAPI.WeaponType.ENERGY)) {
                gunRange = Math.max(gunRange, weapon.getRange());
            }
        }
        return gunRange > 0f && distance > gunRange;
    }
}
