package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import com.fs.starfarer.api.util.Misc;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Map;

import static diable.scripts.campaign.fleets.DAFleetValidator.*;

public final class DAOfficerFactory {
    private DAOfficerFactory() {}

    public static PersonAPI create(String fleetId, String profileId) throws IOException, JSONException {
        JSONObject config = load(fleetId);
        return resolve(config.optJSONObject("officers"), profileId,
                faction(text(config, "faction", fleetId), fleetId), fleetId, false);
    }

    static PersonAPI resolve(JSONObject profiles, Object assignment, FactionAPI faction,
                             String where, boolean commander) throws JSONException {
        //only JSONObject.NULL means we left the seat empty on purpose
        if (assignment == JSONObject.NULL) return null;
        if (assignment instanceof String key) {
            where += " / " + key;
            assignment = profiles == null ? null : profiles.optJSONObject(key);
        }
        if (!(assignment instanceof JSONObject profile)) throw error(where, "missing officer profile");

        var pilot = create(faction, profile, where);
        if (commander) {
            if (!profile.has("rank")) pilot.setRankId(Ranks.SPACE_COMMANDER);
            if (!profile.has("post")) pilot.setPostId(Ranks.POST_FLEET_COMMANDER);
        }
        return pilot;
    }

    public static PersonAPI create(FactionAPI fallback, JSONObject profile, String where) throws JSONException {
        return create(fallback, profile, where, true);
    }

    public static PersonAPI create(FactionAPI fallback, JSONObject profile, String where, boolean replaceSkills)
            throws JSONException {
        checkProfile(profile, where);
        var faction = profile.has("faction") ? faction(text(profile, "faction", where), where) : fallback;
        if (faction == null) throw error(where, "missing faction");
        int level = number(profile, "level", where, 1);
        var officerSkills = skills(profile.optJSONObject("skills"), where);

        boolean isCore = profile.has("ai_core");
        PersonAPI person;
        if (isCore) {
            String id = text(profile, "ai_core", where);
            var plugin = Misc.getAICoreOfficerPlugin(id);
            if (plugin == null) throw error(where, "unknown AI core " + id);
            person = plugin.createPerson(id, faction.getId(), null);
        } else {
            person = faction.createRandomPerson();
            person.setRankId(Ranks.SPACE_LIEUTENANT);
            person.setPostId(Ranks.POST_OFFICER);
        }

        if (!isCore || profile.has("personality")) {
            person.setPersonality(profile.optString("personality", "steady"));
        }
        if (profile.has("first_name") || profile.has("last_name") || profile.has("gender")) {
            var gender = person.getGender();
            if (profile.has("gender")) {
                try {
                    gender = FullName.Gender.valueOf(profile.getString("gender"));
                } catch (IllegalArgumentException ex) {
                    throw error(where, "invalid gender");
                }
            }
            person.setName(new FullName(text(profile, "first_name", where),
                    profile.optString("last_name", ""), gender));
        }
        if (profile.has("portrait")) person.setPortraitSprite(profile.getString("portrait"));
        if (profile.has("rank")) person.setRankId(text(profile, "rank", where));
        if (profile.has("post")) person.setPostId(text(profile, "post", where));

        //set a skill to 0 to strip it from the core
        applySkills(person, level, officerSkills, replaceSkills && !isCore);
        return person;
    }

    public static void applySkills(PersonAPI person, int level, Map<String, Integer> skills, boolean replace) {
        var stats = person.getStats();
        stats.setSkipRefresh(true);
        try {
            stats.setLevel(level);
            if (replace) {
                for (var skill : stats.getSkillsCopy()) {
                    String id = skill.getSkill().getId();
                    if (!skills.containsKey(id)) stats.setSkillLevel(id, 0);
                }
            }
            skills.forEach(stats::setSkillLevel);
        } finally {
            stats.setSkipRefresh(false);
        }
        stats.refreshCharacterStatsEffects();
    }
}
