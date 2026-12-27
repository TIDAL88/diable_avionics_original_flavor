package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class DAFleetValidator {
    private DAFleetValidator() {}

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

    static ShipVariantAPI variant(String id, String where) throws JSONException {
        if (!Global.getSettings().doesVariantExist(id)) throw error(where, "missing variant " + id);
        return Global.getSettings().getVariant(id).clone();
    }

    public static Map<String, Integer> skills(JSONObject obj, String where) throws JSONException {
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
}
