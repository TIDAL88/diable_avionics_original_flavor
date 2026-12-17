package diable.scripts.weapons;

import com.fs.starfarer.api.combat.CollisionClass;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamagingProjectileAPI;
import com.fs.starfarer.api.combat.OnFireEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.loading.DamagingExplosionSpec;
import org.lazywizard.lazylib.MathUtils;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class Diableavionics_artassaultPdFire extends Diableavionics_artdeuxFire implements OnFireEffectPlugin {
    private static final float FUSE_RADIUS = 10f;
    private static final float SEARCH_SIZE = FUSE_RADIUS * 2f;
    private static final Color PARTICLE_COLOR = new Color(255, 155, 155, 255);

    private final List<DamagingProjectileAPI> rounds = new ArrayList<>();

    @Override
    public void onFire(DamagingProjectileAPI projectile, WeaponAPI weapon, CombatEngineAPI engine) {
        rounds.add(projectile);
    }

    @Override
    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        super.advance(amount, engine, weapon);
        if (engine.isPaused()) return;

        for (Iterator<DamagingProjectileAPI> iterator = rounds.iterator(); iterator.hasNext();) {
            DamagingProjectileAPI round = iterator.next();
            if (!engine.isEntityInPlay(round) || round.didDamage()) {
                iterator.remove();
            } else if (isNearEnemyFighter(round, engine)) {
                burst(round, engine);
                iterator.remove();
            }
        }
    }

    private static boolean isNearEnemyFighter(DamagingProjectileAPI round, CombatEngineAPI engine) {
        Vector2f position = round.getLocation();
        Iterator<Object> nearby = engine.getShipGrid().getCheckIterator(position, SEARCH_SIZE, SEARCH_SIZE);
        while (nearby.hasNext()) {
            Object entity = nearby.next();
            if (entity instanceof ShipAPI fighter
                    && fighter.getCollisionClass() == CollisionClass.FIGHTER
                    && fighter.getOwner() != round.getOwner()
                    && fighter.isAlive()
                    && MathUtils.isWithinRange(position, fighter.getLocation(), FUSE_RADIUS + fighter.getCollisionRadius())) {
                return true;
            }
        }
        return false;
    }

    private static void burst(DamagingProjectileAPI round, CombatEngineAPI engine) {
        float damage = round.getDamageAmount();
        DamagingExplosionSpec spec = new DamagingExplosionSpec(
                0.1f, FUSE_RADIUS, FUSE_RADIUS, damage, damage,
                CollisionClass.PROJECTILE_FF, CollisionClass.PROJECTILE_FIGHTER,
                1.5f, 1.5f, 0.8f, 80, PARTICLE_COLOR, null);
        spec.setDamageType(round.getDamageType());
        spec.setUseDetailedExplosion(false);
        DamagingProjectileAPI explosion = engine.spawnDamagingExplosion(
                spec, round.getSource(), new Vector2f(round.getLocation()), false);
        explosion.setWeapon(round.getWeapon());
        engine.removeEntity(round);
    }
}
