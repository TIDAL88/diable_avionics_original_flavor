package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static diable.scripts.campaign.fleets.DAFleetValidator.*;

public final class DAFleetConfigurator {
    private record Seat(String name, PersonAPI officer) {}

    private final CampaignFleetAPI fleet;
    private final String id;
    private final JSONObject profiles;
    private final Map<FleetMemberAPI, Seat> seats = new LinkedHashMap<>();
    private final Set<String> names = new HashSet<>();

    DAFleetConfigurator(CampaignFleetAPI fleet, String id, JSONObject profiles) {
        this.fleet = fleet;
        this.id = id;
        this.profiles = profiles;
    }

    public static void apply(CampaignFleetAPI fleet, String id) throws IOException, JSONException {
        apply(fleet, id, 0, null);
    }

    public static void apply(CampaignFleetAPI fleet, String id, int level, Map<String, Integer> skills)
            throws IOException, JSONException {
        var plan = prepare(fleet, id, load(id));
        plan.install(fleet.getCommander(), fleet.getFlagship(), level, skills);
    }

    public static DAFleetConfigurator prepare(CampaignFleetAPI fleet, String id, JSONObject config) throws JSONException {
        var plan = prepare(fleet, id, config.optJSONObject("officers"), config.getJSONObject("assignments"), false);
        plan.nameEscorts(config, fleet.getFlagship());
        return plan;
    }

    public static DAFleetConfigurator prepare(CampaignFleetAPI fleet, String id, JSONObject profiles,
                                              JSONObject assignments, boolean includeFlagship) throws JSONException {
        //a bad profile shouldn't leave half the fleet without captains
        var plan = new DAFleetConfigurator(fleet, id, profiles);
        var counts = new HashMap<String, Integer>();
        FleetMemberAPI flagship = fleet.getFlagship();

        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member == flagship && !includeFlagship) continue;
            String variant = member.getVariant().getHullVariantId();
            int number = counts.merge(variant, 1, Integer::sum);
            String where = id + " / " + variant + " #" + number;
            Object seat = assignments.opt(variant);
            if (seat instanceof JSONArray list) seat = list.opt(number - 1);
            if (seat == null) throw error(where, "missing assignment (use null for an empty seat)");
            if (seat instanceof JSONObject entry) {
                plan.assign(member, entry.opt("ship_name"), entry.opt("officer"), where);
            } else {
                plan.assign(member, null, seat, where);
            }
        }

        for (var it = assignments.keys(); it.hasNext();) {
            String variant = (String) it.next();
            if (!counts.containsKey(variant)) throw error(id, "no matching ship for " + variant);
            if (assignments.opt(variant) instanceof JSONArray list && list.length() != counts.get(variant)) {
                throw error(id, "wrong crew count for " + variant);
            }
        }
        return plan;
    }

    void assign(FleetMemberAPI member, Object name, Object profile, String where) throws JSONException {
        String shipName = name == null ? null : checkedName(name, where);
        var officer = DAOfficerFactory.resolve(profiles, profile, fleet.getFaction(), where, false);
        seats.put(member, new Seat(shipName, officer));
    }

    private String checkedName(Object name, String where) throws JSONException {
        if (!(name instanceof String value) || value.isBlank() || !names.add(value)) {
            throw error(where, "duplicate or invalid ship name " + name);
        }
        return value;
    }

    void nameEscorts(JSONObject config, FleetMemberAPI flagship) throws JSONException {
        if (!config.has("naming")) return;
        if (!(config.opt("naming") instanceof JSONObject naming)) throw error(id, "invalid naming section");

        //the flagship can have the same fit as its escorts
        Map<String, List<FleetMemberAPI>> groups = new HashMap<>();
        for (var member : seats.keySet()) {
            if (member == flagship) continue;
            String variant = member.getVariant().getHullVariantId();
            groups.computeIfAbsent(variant, key -> new ArrayList<>()).add(member);
        }
        if (flagship != null && !seats.containsKey(flagship)) names.add(flagship.getShipName());

        for (var it = naming.keys(); it.hasNext();) {
            String variant = (String) it.next();
            String where = id + " / naming / " + variant;
            var group = groups.get(variant);
            if (group == null) throw error(where, "no matching escort");

            Object rule = naming.get(variant);
            if (rule instanceof JSONArray list) {
                if (list.length() != group.size()) throw error(where, "expected " + group.size() + " ship names");
                for (int i = 0; i < group.size(); i++) {
                    nameEscort(group.get(i), list.get(i), where);
                }
            } else if (rule instanceof JSONObject series) {
                String prefix = text(series, "prefix", where).strip();
                String numbering = text(series, "numbering", where);
                for (int i = 0; i < group.size(); i++) {
                    String suffix = switch (numbering) {
                        case "roman" -> Global.getSettings().getRoman(i + 1);
                        case "arabic" -> Integer.toString(i + 1);
                        default -> throw error(where, "unknown numbering " + numbering);
                    };
                    nameEscort(group.get(i), prefix + " " + suffix, where);
                }
            } else {
                throw error(where, "expected a list of names or a numbered prefix");
            }
        }
    }

    private void nameEscort(FleetMemberAPI member, Object name, String where) throws JSONException {
        var seat = seats.get(member);
        if (seat.name != null) throw error(where, "use either ship_name or naming for this variant");
        seats.put(member, new Seat(checkedName(name, where), seat.officer));
    }

    public void install(PersonAPI commander, FleetMemberAPI flagship, int level, Map<String, Integer> skills)
            throws JSONException {
        if (commander == null || flagship == null) throw error(id, "missing commander or flagship");
        if (skills != null) {
            if (level < 1) throw error(id, "invalid commander level");
            checkSkills(skills, id + " commander");
        }

        var data = fleet.getFleetData();
        for (var officer : data.getOfficersCopy()) {
            if (officer.getPerson() != commander) data.removeOfficer(officer.getPerson());
        }

        if (skills != null) {
            commander.setFaction(fleet.getFaction().getId());
            DAOfficerFactory.applySkills(commander, level, skills, true);
        }
        data.setFlagship(flagship);
        fleet.setCommander(commander);

        for (var entry : seats.entrySet()) {
            var member = entry.getKey();
            var seat = entry.getValue();
            if (seat.name != null) member.setShipName(seat.name);
            if (member == flagship) continue;
            if (seat.officer != null) data.addOfficer(seat.officer);
            member.setCaptain(seat.officer);
        }
        flagship.setCaptain(commander);
    }

    public static void finish(CampaignFleetAPI fleet) {
        fleet.forceSync();
        fleet.updateCounts();
        for (var member : fleet.getFleetData().getMembersListCopy()) {
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
        }
    }
}
