package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static diable.scripts.util.Diableavionics_stringsManager.txt;

public final class DAFleetJson {
    public record Ship(String variant, String name, JSONObject officer) {}

    private DAFleetJson() {}

    public static JSONObject load(String id) throws IOException, JSONException {
        if (id == null || !id.matches("[A-Za-z0-9_-]+")) throw error(id, "invalid fleet ID");
        return Global.getSettings().loadJSON("data/config/fleets/" + id + ".json", "diableavionics");
    }

    static JSONException error(String where, String reason) {
        return new JSONException(where + " - " + reason);
    }

    static String text(JSONObject obj, String key, String where) throws JSONException {
        if (obj.opt(key) instanceof String value && !value.isBlank()) return value;
        throw error(where, "missing or invalid " + key);
    }

    static int number(JSONObject obj, String key, String where, int minimum) throws JSONException {
        if (obj.opt(key) instanceof Number value
                && value.intValue() == value.doubleValue() && value.intValue() >= minimum) {
            return value.intValue();
        }
        throw error(where, key + " must be an integer >= " + minimum);
    }

    //some lookups throw on a bad id, others return null
    private static <T> T lookup(String where, String reason, Supplier<T> fetch) throws JSONException {
        try {
            T value = fetch.get();
            if (value != null) return value;
        } catch (RuntimeException ex) {
            throw error(where, reason + " (" + ex.getMessage() + ")");
        }
        throw error(where, reason);
    }

    static FactionAPI faction(String id, String where) throws JSONException {
        return lookup(where, "unknown faction " + id, () -> Global.getSector().getFaction(id));
    }

    static ShipVariantAPI variant(String id) throws JSONException {
        if (!Global.getSettings().doesVariantExist(id)) throw error("fleet", "missing variant " + id);
        return Global.getSettings().getVariant(id).clone();
    }

    static Map<String, Integer> skills(JSONObject obj, String where) throws JSONException {
        if (obj == null) throw error(where, "missing skills");
        Map<String, Integer> levels = new LinkedHashMap<>();
        for (var it = obj.keys(); it.hasNext();) {
            String id = (String) it.next();
            levels.put(id, number(obj, id, where, 0));
        }
        checkSkills(levels, where);
        return levels;
    }

    static void checkSkills(Map<String, Integer> skills, String where) throws JSONException {
        for (var skill : skills.entrySet()) {
            String id = skill.getKey();
            if (skill.getValue() == null || skill.getValue() < 0 || skill.getValue() > 2) {
                throw error(where, "invalid skill level for " + id);
            }
            lookup(where, "unknown skill " + id, () -> Global.getSettings().getSkillSpec(id));
        }
    }

    static void checkProfile(JSONObject obj, String where) throws JSONException {
        if (obj.has("personality")) {
            String id = text(obj, "personality", where);
            lookup(where, "unknown personality " + id, () -> Global.getSettings().getPersonaltySpec(id));
        }
        if (obj.has("portrait")) {
            String path = text(obj, "portrait", where);
            lookup(where, "missing portrait " + path, () -> Global.getSettings().getSprite(path));
        }
    }

    static String name(JSONObject row, String field, String where) throws JSONException {
        if (row.has(field + "_key")) return txt(text(row, field + "_key", where));
        return row.has(field) ? text(row, field, where) : null;
    }

    private static void copy(JSONObject from, JSONObject to) throws JSONException {
        if (from == null) return;
        for (var it = from.keys(); it.hasNext();) {
            String key = (String) it.next();
            to.put(key, from.get(key));
        }
    }

    //a ship can override its pilot's name without copying the whole skill list
    static JSONObject profile(JSONObject config, Object value, String where) throws JSONException {
        if (value == JSONObject.NULL) return null;
        JSONObject row = value instanceof JSONObject obj ? obj : null;
        String key = value instanceof String ref ? ref : null;
        if (row != null && row.has("profile")) key = text(row, "profile", where);
        var result = new JSONObject();
        copy(config.optJSONObject("identity"), result);
        if (key != null) {
            var profiles = config.optJSONObject("officers");
            if (profiles == null || profiles.optJSONObject(key) == null) throw error(where, "missing profile " + key);
            copy(profiles.getJSONObject(key), result);
        } else if (row == null) {
            throw error(where, "missing officer (use null for an empty seat)");
        }
        copy(row, result);
        return result;
    }

    public static Ship flagship(String id, JSONObject config) throws JSONException {
        var row = config.getJSONObject("flagship");
        String where = id + " flagship";
        return new Ship(text(row, "variant", where), name(row, "ship_name", where),
                row.has("officer") ? profile(config, row.get("officer"), where) : null);
    }

    public static List<Ship> ships(String id, JSONObject config, String section, String flagshipName)
            throws JSONException {
        var rows = config.getJSONArray(section);
        var ships = new ArrayList<Ship>();
        for (int i = 0; i < rows.length(); i++) {
            var row = rows.getJSONObject(i);
            String where = id + " / " + section + "[" + i + "]";
            String variant = text(row, "variant", where);
            int count = row.has("count") ? number(row, "count", where, 1) : 1;
            var ship = new Ship(variant, name(row, "ship_name", where), profile(config, row.opt("officer"), where));
            for (int n = 0; n < count; n++) ships.add(ship);
        }
        nameShips(id, ships, flagshipName, section.equals("ships") ? config.opt("naming") : null);
        return List.copyOf(ships);
    }

    //MagicLib can sort the fleet before the player accepts the job
    static List<Ship> matchEscorts(String id, JSONObject config, String prefix, List<String> variants,
                                   String flagshipName) throws JSONException {
        if (config.has("assignments")) return assignments(id, config, variants, flagshipName);
        var byVariant = new HashMap<String, ArrayDeque<Ship>>();
        for (var ship : ships(id, config, "ships", flagshipName)) {
            byVariant.computeIfAbsent(prefix + ship.variant, k -> new ArrayDeque<>()).add(ship);
        }
        var seats = new ArrayList<Ship>();
        for (String variant : variants) {
            var group = byVariant.get(variant);
            if (group == null || group.isEmpty()) throw error(id, "missing assignment for " + variant);
            seats.add(group.remove());
            if (group.isEmpty()) byVariant.remove(variant);
        }
        if (!byVariant.isEmpty()) throw error(id, "extra assignments for " + byVariant.keySet());
        return seats;
    }

    //Fleet Trials also exports assignments keyed by the variant MagicLib spawned
    private static List<Ship> assignments(String id, JSONObject config, List<String> variants, String flagshipName)
            throws JSONException {
        var rows = config.getJSONObject("assignments");
        var counts = new HashMap<String, Integer>();
        var ships = new ArrayList<Ship>();
        for (String variant : variants) {
            int n = counts.merge(variant, 1, Integer::sum);
            String where = id + " / " + variant + " #" + n;
            Object seat = rows.opt(variant);
            if (seat instanceof JSONArray list) seat = list.opt(n - 1);
            if (seat == null) throw error(where, "missing assignment (use null for an empty seat)");
            String name = null;
            if (seat instanceof JSONObject row) {
                name = name(row, "ship_name", where);
                seat = row.opt("officer");
            }
            ships.add(new Ship(variant, name, profile(config, seat, where)));
        }
        for (var it = rows.keys(); it.hasNext();) {
            String variant = (String) it.next();
            if (!counts.containsKey(variant)) throw error(id, "no matching ship for " + variant);
            if (rows.opt(variant) instanceof JSONArray list && list.length() != counts.get(variant)) {
                throw error(id, "wrong crew count for " + variant);
            }
        }
        nameShips(id, ships, flagshipName, config.opt("naming"));
        return ships;
    }

    private static void nameShips(String id, List<Ship> ships, String flagshipName, Object rules)
            throws JSONException {
        var names = new HashSet<String>();
        names.add(flagshipName);
        if (rules != null) {
            if (!(rules instanceof JSONObject naming)) throw error(id, "invalid naming section");
            var groups = new HashMap<String, List<Integer>>();
            for (int i = 0; i < ships.size(); i++) {
                groups.computeIfAbsent(ships.get(i).variant, k -> new ArrayList<>()).add(i);
            }
            for (var it = naming.keys(); it.hasNext();) {
                String variant = (String) it.next();
                String where = id + " / naming / " + variant;
                var group = groups.get(variant);
                if (group == null) throw error(where, "no matching escort");
                Object rule = naming.get(variant);
                if (rule instanceof JSONArray list && list.length() != group.size()) {
                    throw error(where, "expected " + group.size() + " ship names");
                }
                for (int i = 0; i < group.size(); i++) {
                    int index = group.get(i);
                    var ship = ships.get(index);
                    if (ship.name != null) throw error(where, "use either ship_name or naming for this variant");
                    ships.set(index, new Ship(variant, shipName(rule, i, where), ship.officer));
                }
            }
        }
        for (Ship ship : ships) {
            if (ship.name != null && !names.add(ship.name)) throw error(id, "duplicate ship name " + ship.name);
        }
    }

    private static String shipName(Object rule, int index, String where) throws JSONException {
        if (rule instanceof JSONArray list && list.get(index) instanceof String name && !name.isBlank()) return name;
        if (rule instanceof JSONObject series) {
            String prefix = text(series, "prefix", where).strip();
            String numbering = text(series, "numbering", where);
            return prefix + " " + switch (numbering) {
                case "roman" -> Global.getSettings().getRoman(index + 1);
                case "arabic" -> Integer.toString(index + 1);
                default -> throw error(where, "unknown numbering " + numbering);
            };
        }
        throw error(where, "expected a list of names or a numbered prefix");
    }
}
