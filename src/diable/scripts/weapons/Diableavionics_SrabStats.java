package diable.scripts.weapons;

import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.MutableStat.StatMod;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.CombatListenerUtil;
import com.fs.starfarer.api.combat.listeners.WeaponRangeModifier;
import com.fs.starfarer.api.loading.MissileSpecAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.combat.entities.Missile;

//strip missile bonuses except ECCM's speed, maneuverability and flare resistance
public final class Diableavionics_SrabStats implements WeaponRangeModifier {
    private static final String WEAPON_ID = "diableavionics_srab";

    public static void install(ShipAPI ship) {
        if (ship != null && !ship.hasListenerOfClass(Diableavionics_SrabStats.class)) {
            ship.addListener(new Diableavionics_SrabStats());
        }
    }

    //once at launch, before the AI caches the speed
    public static void normalizeProjectile(MissileAPI missile) {
        MutableShipStatsAPI engines = missile.getEngineStats();
        retainEccmModifier(engines.getMaxSpeed());
        retainEccmModifier(engines.getAcceleration());
        retainEccmModifier(engines.getDeceleration());
        retainEccmModifier(engines.getMaxTurnRate());
        retainEccmModifier(engines.getTurnAcceleration());
        missile.updateMaxSpeed();

        float hitpoints = missile.getSpec().getHullSpec().getHitpoints();
        //MissileAPI only sets current HP, we also need the max for the hull level
        if (missile instanceof Missile) {
            ((Missile) missile).setMaxHitpoints(hitpoints);
        }
        missile.setHitpoints(hitpoints);

        WeaponAPI weapon = missile.getWeapon();
        ShipAPI ship = missile.getSource();
        if (weapon != null && ship != null) {
            install(ship);
            //use energy range bonuses for flight time
            //the launcher speed correction would cut the flight short
            StatBonus range = ship.getMutableStats().getEnergyWeaponRangeBonus();
            float mult = range.getMult() * otherRangeMult(ship, weapon);
            float percent = range.getPercentMod()
                    + CombatListenerUtil.getWeaponRangePercentMod(ship, weapon);
            float flat = range.getFlatBonus()
                    + CombatListenerUtil.getWeaponRangeFlatMod(ship, weapon);
            missile.setMaxFlightTime(missile.getSpec().getMaxFlightTime()
                    * (1f + percent / 100f) * mult
                    + flat * mult / Math.max(1f, missile.getMaxSpeed()));
            missile.setMaxRange(weapon.getRange());
        }
        //leave guidance alone so flares and ECCM still work
    }

    private static void retainEccmModifier(MutableStat stat) {
        //keep ECCM's actual modifiers on this missile
        StatMod flat = stat.getFlatStatMod(HullMods.ECCM);
        StatMod percent = stat.getPercentStatMod(HullMods.ECCM);
        StatMod mult = stat.getMultStatMod(HullMods.ECCM);
        stat.unmodify();
        if (flat != null) stat.modifyFlat(HullMods.ECCM, flat.getValue(), flat.getDesc());
        if (percent != null) stat.modifyPercent(HullMods.ECCM, percent.getValue(), percent.getDesc());
        if (mult != null) stat.modifyMult(HullMods.ECCM, mult.getValue(), mult.getDesc());
    }

    private static float otherRangeMult(ShipAPI ship, WeaponAPI weapon) {
        float mult = 1f;
        for (WeaponRangeModifier listener : ship.getListeners(WeaponRangeModifier.class)) {
            if (!(listener instanceof Diableavionics_SrabStats)) {
                mult *= listener.getWeaponRangeMultMod(ship, weapon);
            }
        }
        return mult;
    }

    @Override
    public float getWeaponRangePercentMod(ShipAPI ship, WeaponAPI weapon) {
        return 0f;
    }

    @Override
    public float getWeaponRangeFlatMod(ShipAPI ship, WeaponAPI weapon) {
        return 0f;
    }

    @Override
    public float getWeaponRangeMultMod(ShipAPI ship, WeaponAPI weapon) {
        if (!WEAPON_ID.equals(weapon.getId())) return 1f;

        MissileSpecAPI projectile = (MissileSpecAPI) weapon.getSpec().getProjectileSpec();
        float speed = projectile.getHullSpec().getEngineSpec().getMaxSpeed();
        if (speed <= 0f) return 1f;
        float speedMult = ship.getMutableStats().getMissileMaxSpeedBonus()
                .computeEffective(speed) / speed;
        if (speedMult <= 0f || speedMult == 1f) return 1f;

        //missile speed adds range even on ENERGY launchers
        //cancel just that part or we mess up ITU's range threshold
        StatBonus range = ship.getMutableStats().getEnergyWeaponRangeBonus();
        float base = Misc.getAdjustedBaseRange(weapon.getSpec().getMaxRange(), ship, weapon);
        float percent = range.getPercentMod()
                + CombatListenerUtil.getWeaponRangePercentMod(ship, weapon);
        float flat = range.getFlatBonus()
                + CombatListenerUtil.getWeaponRangeFlatMod(ship, weapon);
        float raw = (base * (1f + percent / 100f) + flat)
                * range.getMult() * otherRangeMult(ship, weapon);
        if (raw <= 0f) return 1f / speedMult;

        MutableShipStatsAPI stats = ship.getMutableStats();
        float threshold = stats.getWeaponRangeThreshold().getModifiedValue();
        float pastThreshold = stats.getWeaponRangeMultPastThreshold().getModifiedValue();
        float intended = raw <= threshold ? raw : threshold + (raw - threshold) * pastThreshold;
        float compensated = intended / speedMult;
        if (compensated > threshold && pastThreshold > 0f) {
            compensated = threshold + (compensated - threshold) / pastThreshold;
        }
        return compensated / raw;
    }
}
