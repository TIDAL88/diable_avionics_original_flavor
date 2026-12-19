package diable.scripts.campaign.terrain;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.impl.campaign.terrain.NebulaTerrainPlugin;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

//just scenery, use the vanilla nebula tiles and skip the campaign effects
public class DiableBlackSiteNebulaTerrainPlugin extends NebulaTerrainPlugin {

    private static final Color SYSTEM_COLOR = new Color(255, 190, 105, 145);
    private static final Color MAP_COLOR = new Color(255, 211, 132, 225);

    @Override
    public Color getRenderColor() {
        return SYSTEM_COLOR;
    }

    //keep the spiral visible on the map without lighting up the whole system in flight
    @Override
    public void preMapRender(float alphaMult) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        int alpha = Math.max(0, Math.min(255, (int) (MAP_COLOR.getAlpha() * alphaMult)));
        GL11.glColor4ub(
                (byte) MAP_COLOR.getRed(),
                (byte) MAP_COLOR.getGreen(),
                (byte) MAP_COLOR.getBlue(),
                (byte) alpha
        );
    }

    @Override
    public void applyEffect(SectorEntityToken entity, float days) {
    }

    @Override
    public boolean hasTooltip() {
        return false;
    }

    @Override
    public boolean isTooltipExpandable() {
        return false;
    }

    @Override
    public boolean hasAIFlag(Object flag) {
        return false;
    }
}
