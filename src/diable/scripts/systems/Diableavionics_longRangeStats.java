package diable.scripts.systems;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import static diable.scripts.util.Diableavionics_stringsManager.txt;
public class Diableavionics_longRangeStats extends BaseShipSystemScript {
    @Override
    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        final float RANGE_BOOST=3000, SPEED_DAMPENING=-75f;
        if(effectLevel>0){            
            stats.getFighterWingRange().modifyFlat(id, RANGE_BOOST*effectLevel);
            stats.getMaxSpeed().modifyPercent(id, effectLevel*SPEED_DAMPENING);
        }
    }

    @Override
    public void unapply(MutableShipStatsAPI stats, String id) {        
        stats.getFighterWingRange().unmodify(id);
        stats.getMaxSpeed().unmodify(id);
    }	

    private final String PLUS = txt("+");
    private final String TXT1 = txt("range1");
    private final String TXT2 = txt("range2");
    @Override
    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData(PLUS+ (3000 * effectLevel) +TXT1, false);
        }
        if (index == 1) {
            return new StatusData((int)(-75f * effectLevel)+TXT2, true);
        }
        return null;
    }
}