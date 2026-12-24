package diable.scripts.campaign.signallost;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.BaseIntelPlugin;
import com.fs.starfarer.api.ui.SectorMapAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;

import java.util.Set;

public final class PursuitIntel extends BaseIntelPlugin {
    @Override
    protected String getName() {
        return "You might be pursued";
    }

    @Override
    public String getIcon() {
        return Global.getSettings().getSpriteName("diableavionics_intel", "gulfPart2SignalIcon");
    }

    @Override
    public Set<String> getIntelTags(SectorMapAPI map) {
        var tags = super.getIntelTags(map);
        tags.add(Tags.INTEL_STORY);
        return tags;
    }

    @Override
    public void createSmallDescription(TooltipMakerAPI info, float width, float height) {
        info.addPara("Before leaving 88 Ra, the captain of Gauntlet Actual warned you that someone "
                + "might be on your trail.", 0f);
        info.addPara("\"They'll look unassuming.\"", 10f);
        info.addPara("\"Don't let your guard down, Captain.\"", 10f);
    }
}
