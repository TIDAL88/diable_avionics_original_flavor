package diable.scripts.campaign.fleets;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.FleetMemberType;
import com.fs.starfarer.api.impl.campaign.fleets.FleetFactoryV3;
import com.fs.starfarer.api.impl.campaign.ids.Ranks;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.util.Misc;
import org.json.JSONException;
import org.json.JSONObject;
import second_in_command.SCUtils;
import second_in_command.specs.SCOfficer;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static diable.scripts.campaign.fleets.DAFleetJson.*;

public final class DAFleetBuilder {
    private DAFleetBuilder() {}

    public static CampaignFleetAPI create(String id) throws IOException, JSONException {
        return create(id, load(id));
    }

    public static CampaignFleetAPI create(String id, JSONObject config) throws JSONException {
        return create(id, config, null);
    }

    public static CampaignFleetAPI create(String id, JSONObject config, PersonAPI commander) throws JSONException {
        var faction = faction(text(config, "faction", id), id);
        var lead = flagship(id, config);
        var escorts = ships(id, config, "ships", lead.name());
        var members = new ArrayList<FleetMemberAPI>();
        var flagship = createMember(config, faction, lead);
        members.add(flagship);
        for (Ship ship : escorts) members.add(createMember(config, faction, ship));

        if (commander == null) {
            commander = createCommander(id, config);
        } else {
            applyCommandSkills(commander, config.getJSONObject("commander"), id);
        }

        //Gulf II's commander flies the station, the lead Coanda has its own pilot
        var row = config.getJSONObject("flagship");
        if (!row.has("officer")) flagship.setCaptain(commander);
        if (row.optBoolean("always_recoverable")) flagship.getVariant().addTag(Tags.VARIANT_ALWAYS_RECOVERABLE);
        return createFleet(config, commander, members);
    }

    public static CampaignFleetAPI createFleet(JSONObject config, PersonAPI commander, List<FleetMemberAPI> members)
            throws JSONException {
        if (members.isEmpty() || commander == null) throw error("fleet", "missing flagship or commander");
        String name = name(config, "fleet_name", "fleet");
        if (name == null) throw error("fleet", "missing fleet_name");
        String faction = text(config, "faction", name);
        var fleet = config.has("fleet_type")
                ? FleetFactoryV3.createEmptyFleet(faction, text(config, "fleet_type", name), null)
                : Global.getFactory().createEmptyFleet(faction, name, true);
        fleet.setName(name);
        fleet.setNoFactionInName(true);
        fleet.setTransponderOn(config.optBoolean("transponder"));
        fleet.setCommander(commander);
        var data = fleet.getFleetData();
        for (var member : members) {
            var captain = member.getCaptain();
            data.addFleetMember(member);
            if (captain != null && captain != commander && !captain.isDefault()) data.addOfficer(captain);
        }
        data.setFlagship(members.get(0));
        fleet.setInflated(true);
        data.sort();
        applySecondInCommand(fleet, config);
        finish(fleet);
        return fleet;
    }

    public static FleetMemberAPI createMember(JSONObject config, FactionAPI faction, Ship ship) throws JSONException {
        var fit = variant(ship.variant());
        fit.addTag(Tags.TAG_NO_AUTOFIT);
        fit.setSource(VariantSource.REFIT);
        if (config.has("retain_smods")) {
            if (config.getBoolean("retain_smods")) fit.addTag(Tags.VARIANT_ALWAYS_RETAIN_SMODS_ON_SALVAGE);
            else fit.removeTag(Tags.VARIANT_ALWAYS_RETAIN_SMODS_ON_SALVAGE);
        }
        var member = Global.getFactory().createFleetMember(FleetMemberType.SHIP, fit);
        if (ship.name() != null) member.setShipName(ship.name());
        member.setCaptain(createOfficer(faction, ship.officer(), ship.variant()));
        member.getRepairTracker().setMothballed(false);
        return member;
    }

    public static PersonAPI createCommander(String id, JSONObject config) throws JSONException {
        var profile = profile(config, config.opt("commander"), id + " commander");
        if (profile == null) throw error(id, "missing commander");
        var faction = faction(text(config, "faction", id), id);
        var person = createOfficer(faction, profile, id + " commander");
        if (!profile.has("rank")) person.setRankId(Ranks.SPACE_COMMANDER);
        if (!profile.has("post")) person.setPostId(Ranks.POST_FLEET_COMMANDER);
        return person;
    }

    //the quest already has a person, keep their identity and memory
    public static void applyCommandSkills(PersonAPI person, JSONObject profile, String id) throws JSONException {
        checkProfile(profile, id);
        int level = number(profile, "level", id, 1);
        var levels = skills(profile.optJSONObject("skills"), id);
        if (profile.has("personality")) person.setPersonality(profile.getString("personality"));
        applySkills(person, level, levels, true);
    }

    public static PersonAPI createOfficer(FactionAPI fallback, JSONObject profile, String where) throws JSONException {
        if (profile == null) return null;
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
            person.setFaction(faction.getId());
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
        applySkills(person, level, officerSkills, !isCore && !profile.optBoolean("keep_faction_skills"));
        return person;
    }

    private static void applySkills(PersonAPI person, int level, Map<String, Integer> skills, boolean replace) {
        var stats = person.getStats();
        stats.setSkipRefresh(true);
        try {
            stats.setLevel(level);
            if (replace) {
                for (var skill : stats.getSkillsCopy()) {
                    if (skill.getSkill() == null) continue;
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

    //MagicLib owns the fleet, its flagship and the captain the bounty tracks
    public static void configure(CampaignFleetAPI fleet, PersonAPI commander, String id, String prefix,
                                 int level, Map<String, Integer> skills) throws IOException, JSONException {
        var config = load(id);
        var flagship = fleet.getFlagship();
        if (commander == null || flagship == null) throw error(id, "missing commander or flagship");
        if (skills != null && !skills.isEmpty()) {
            if (level < 1) throw error(id, "invalid commander level");
            checkSkills(skills, id + " commander");
        }

        var data = fleet.getFleetData();
        var escorts = data.getMembersListCopy().stream().filter(member -> member != flagship).toList();
        var variants = escorts.stream().map(m -> m.getVariant().getHullVariantId()).toList();
        var seats = matchEscorts(id, config, prefix, variants, flagship.getShipName());

        //check everybody before firing the old officers
        var pilots = new ArrayList<PersonAPI>();
        for (var seat : seats) {
            pilots.add(createOfficer(fleet.getFaction(), seat.officer(), id + " / " + seat.variant()));
        }
        for (var officer : data.getOfficersCopy()) {
            if (officer.getPerson() != commander) data.removeOfficer(officer.getPerson());
        }
        if (skills != null && !skills.isEmpty()) {
            commander.setFaction(fleet.getFaction().getId());
            applySkills(commander, level, skills, true);
        }
        data.setFlagship(flagship);
        fleet.setCommander(commander);
        flagship.setCaptain(commander);
        for (int i = 0; i < escorts.size(); i++) {
            var ship = escorts.get(i);
            var pilot = pilots.get(i);
            if (seats.get(i).name() != null) ship.setShipName(seats.get(i).name());
            if (pilot != null) data.addOfficer(pilot);
            ship.setCaptain(pilot);
        }
        applySecondInCommand(fleet, config);
        finish(fleet);
    }

    public static void finish(CampaignFleetAPI fleet) {
        fleet.forceSync();
        fleet.updateCounts();
        for (var member : fleet.getFleetData().getMembersListCopy()) {
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
        }
    }

    private static void applySecondInCommand(CampaignFleetAPI fleet, JSONObject config) {
        if (!config.has("second_in_command")
                || !Global.getSettings().getModManager().isModEnabled("second_in_command")) return;
        try {
            var rows = config.getJSONArray("second_in_command");
            var random = new Random();
            var officers = new ArrayList<SCOfficer>();
            for (int slot = 0; slot < rows.length(); slot++) {
                var row = rows.getJSONObject(slot);
                var officer = SCUtils.createRandomSCOfficer(row.getString("aptitude"), fleet.getFaction(), random);
                officer.increaseLevel(9);
                var skills = row.getJSONArray("skills");
                for (int j = 0; j < skills.length(); j++) officer.addSkill(skills.getString(j));
                if (config.has("second_in_command_portrait")) {
                    officer.getPerson().setPortraitSprite(config.getString("second_in_command_portrait"));
                }
                officers.add(officer);
            }

            fleet.addTag("sc_do_not_generate_skills");
            var data = SCUtils.getFleetData(fleet);
            for (var officer : data.getOfficersInFleet()) {
                if (officer != null) data.removeOfficerFromFleet(officer);
            }
            for (int slot = 0; slot < officers.size(); slot++) {
                data.addOfficerToFleet(officers.get(slot));
                data.setOfficerInSlot(slot, officers.get(slot));
            }
        } catch (Exception | LinkageError ex) {
            Global.getLogger(DAFleetBuilder.class).error("Unable to set Second in Command officers for " + fleet.getName(), ex);
        }
    }
}
