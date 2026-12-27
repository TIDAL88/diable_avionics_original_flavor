package diable.campaign;

import com.fs.starfarer.api.Global;
import org.magiclib.achievements.MagicAchievement;

public class DABountyAchievement extends MagicAchievement {
    @Override
    public void advanceAfterInterval(float amount) {
        String flag = switch (getSpecId()) {
            case "diableavionics_signal_lost" -> "$diable_signal_lost_succeeded";
            //both versions of Turner's bounty use the same key
            case "diableavionics_rise_of_the_damned" -> "$diable_damned_succeeded";
            default -> null;
        };
        if (flag != null && Global.getSector().getMemoryWithoutUpdate().getBoolean(flag)) {
            completeAchievement();
        }
    }
}
