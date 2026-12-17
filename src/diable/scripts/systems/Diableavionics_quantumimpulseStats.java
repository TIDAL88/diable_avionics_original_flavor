package diable.scripts.systems;

import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import static diable.scripts.util.Diableavionics_stringsManager.txt;

public class Diableavionics_quantumimpulseStats extends BaseShipSystemScript {
    private final String status = txt("quantum");

    @Override
    public StatusData getStatusData(int index, State state, float effectLevel) {
        return index == 0 ? new StatusData(status, false) : null;
    }
}
