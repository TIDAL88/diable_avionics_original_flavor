package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.VariantSource;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

import static diable.scripts.campaign.fleets.DAFleetValidator.*;

public final class DAFleetBuilder {
    private DAFleetBuilder() {}

    public static CampaignFleetAPI create(String id) throws IOException, JSONException {
        return create(id, load(id));
    }

    public static CampaignFleetAPI create(String id, JSONObject config) throws JSONException {
        String name = text(config, "fleet_name", id);
        var faction = faction(text(config, "faction", id), id);
        var profiles = config.optJSONObject("officers");
        var commander = DAOfficerFactory.resolve(profiles, config.opt("commander"), faction, id + " commander", true);
        if (commander == null) throw error(id, "missing commander");

        var fleet = Global.getFactory().createEmptyFleet(faction.getId(), name, true);
        fleet.setName(name);
        var plan = new DAFleetConfigurator(fleet, id, profiles);
        var flagshipConfig = config.getJSONObject("flagship");
        var flagship = add(fleet, text(flagshipConfig, "variant", id + " flagship"), id);
        plan.assign(flagship, flagshipConfig.opt("ship_name"), JSONObject.NULL, id + " flagship");

        var ships = config.getJSONArray("ships");
        for (int i = 0; i < ships.length(); i++) {
            var row = ships.getJSONObject(i);
            String where = id + " / ships[" + i + "]";
            String variantId = text(row, "variant", where);
            int count = row.has("count") ? number(row, "count", where, 1) : 1;
            for (int j = 0; j < count; j++) {
                var member = add(fleet, variantId, where);
                plan.assign(member, row.opt("ship_name"), row.opt("officer"), where + " " + variantId);
            }
        }

        plan.nameEscorts(config, flagship);
        fleet.setInflated(true);
        plan.install(commander, flagship, 0, null);
        DAFleetConfigurator.finish(fleet);
        return fleet;
    }

    private static FleetMemberAPI add(CampaignFleetAPI fleet, String variantId, String where) throws JSONException {
        var fit = variant(variantId, where);
        fit.addTag(Tags.TAG_NO_AUTOFIT);
        fit.setSource(VariantSource.REFIT);
        var member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, fit);
        fleet.getFleetData().addFleetMember(member);
        return member;
    }
}
