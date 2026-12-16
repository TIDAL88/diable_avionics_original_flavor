package data.scripts.world;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.*;
import com.fs.starfarer.api.campaign.econ.Industry;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.characters.FullName;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.campaign.listeners.FleetEventListener;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.events.OfficerManagerEvent;
import com.fs.starfarer.api.impl.campaign.ids.*;
import com.fs.starfarer.api.impl.campaign.shared.SharedData;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.WeightedRandomPicker;
import data.campaign.ids.Diableavionics_ids;
import data.campaign.industry.DALastLineFleetIndustry;
import data.campaign.special.Diableavionics_gulfLoot;
import data.campaign.special.Diableavionics_virtuousLoot;
import data.scripts.DAModPlugin;
import data.scripts.DAOptionalLunaSettings;
import data.scripts.campaign.gulf.DiableGulfBountyFleetFactory;
import data.scripts.campaign.lastline.DiableLastLineFleetFactory;
import data.scripts.world.systems.Diableavionics_blackSite;
import data.scripts.world.systems.Diableavionics_fob;
import data.scripts.world.systems.Diableavionics_outerTerminus;
import data.scripts.world.systems.Diableavionics_stagging;
import data.scripts.campaign.signallost.DiableSignalLostFleetFactory;
import org.magiclib.bounty.ActiveBounty;
import org.magiclib.bounty.MagicBountyCoordinator;
import org.magiclib.bounty.MagicBountySpec;
import org.magiclib.util.MagicCampaign;

import java.util.ArrayList;
import java.util.List;

import static data.scripts.util.Diableavionics_stringsManager.txt;

public class DiableavionicsGen implements SectorGeneratorPlugin {
    private static final String SIGNAL_LOST_SPAWNED = "$da_signal_lost_spawned";
    private static final String LUNALIB_ID = "lunalib";
    private static final String VIRTUOUS_CLAIMED_MEMKEY =
            "$da_lastline_virtuous_claimed";
    private static final String RELATIONSHIPS_INITIALIZED_MEMKEY =
            "$diableavionics_relationships_initialized";

    @Override
    public void generate(SectorAPI sector) {
        if (sector.getStarSystem("diableavionics_outerTerminus") == null) {
            new Diableavionics_outerTerminus().generate(sector);
        }
        if (sector.getStarSystem("diableavionics_stagging") == null) {
            new Diableavionics_stagging().generate(sector);
        }
        if (sector.getStarSystem("diableavionics_fob") == null) {
            new Diableavionics_fob().generate(sector);
        }
        if (sector.getStarSystem("diable_blacksite") == null) {
            new Diableavionics_blackSite().generate(sector);
        }

        SharedData.getData().getPersonBountyEventData().addParticipatingFaction("diableavionics");

        // The generator is also called on game load to maintain DA's campaign content. Starting
        // relationships must only be applied once or they overwrite live diplomacy every load.
        MemoryAPI memory = sector.getMemoryWithoutUpdate();
        if (memory.getBoolean(RELATIONSHIPS_INITIALIZED_MEMKEY)) return;

        FactionAPI diableavionics = sector.getFaction("diableavionics");
        FactionAPI player = sector.getFaction(Factions.PLAYER);
        FactionAPI hegemony = sector.getFaction(Factions.HEGEMONY);
        FactionAPI tritachyon = sector.getFaction(Factions.TRITACHYON);
        FactionAPI pirates = sector.getFaction(Factions.PIRATES);
        FactionAPI independent = sector.getFaction(Factions.INDEPENDENT);
        FactionAPI church = sector.getFaction(Factions.LUDDIC_CHURCH);
        FactionAPI path = sector.getFaction(Factions.LUDDIC_PATH);
        FactionAPI diktat = sector.getFaction(Factions.DIKTAT);
        FactionAPI kol = sector.getFaction(Factions.KOL);
        FactionAPI persean = sector.getFaction(Factions.PERSEAN);
        FactionAPI guard = sector.getFaction(Factions.LIONS_GUARD);
        FactionAPI remnant = sector.getFaction(Factions.REMNANTS);
        FactionAPI derelict = sector.getFaction(Factions.DERELICT);

        //vanilla factions
        diableavionics.setRelationship(guard.getId(), RepLevel.FRIENDLY);

        diableavionics.setRelationship(diktat.getId(), RepLevel.FAVORABLE);


        diableavionics.setRelationship(independent.getId(), RepLevel.INHOSPITABLE);
        diableavionics.setRelationship(tritachyon.getId(), RepLevel.INHOSPITABLE);
        diableavionics.setRelationship(pirates.getId(), RepLevel.INHOSPITABLE);
        diableavionics.setRelationship(persean.getId(), RepLevel.INHOSPITABLE);
        diableavionics.setRelationship(kol.getId(), RepLevel.INHOSPITABLE);

        diableavionics.setRelationship(hegemony.getId(), RepLevel.HOSTILE);
        diableavionics.setRelationship(path.getId(), RepLevel.HOSTILE);

        diableavionics.setRelationship(church.getId(), RepLevel.VENGEFUL);

        //environment
        diableavionics.setRelationship(remnant.getId(), RepLevel.HOSTILE);
        diableavionics.setRelationship(derelict.getId(), RepLevel.FRIENDLY);

        //mods
        diableavionics.setRelationship("cabal", RepLevel.FRIENDLY);

        diableavionics.setRelationship("sun_ici", RepLevel.FAVORABLE);

        diableavionics.setRelationship("crystanite", RepLevel.NEUTRAL);
        diableavionics.setRelationship("mayorate", RepLevel.NEUTRAL);
        diableavionics.setRelationship("pirateAnar", RepLevel.NEUTRAL);
        diableavionics.setRelationship("exipirated", RepLevel.NEUTRAL);

        diableavionics.setRelationship("exigency", RepLevel.SUSPICIOUS);
        diableavionics.setRelationship("syndicate_asp", RepLevel.SUSPICIOUS);
        diableavionics.setRelationship("tiandong", RepLevel.SUSPICIOUS);
        diableavionics.setRelationship("SCY", RepLevel.SUSPICIOUS);
        diableavionics.setRelationship("neutrinocorp", RepLevel.SUSPICIOUS);

        diableavionics.setRelationship("6eme_bureau", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("dassault_mikoyan", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("pack", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("blackrock_driveyards", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("citadeldefenders", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("pn_colony", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("junk_pirates", RepLevel.INHOSPITABLE);
        diableavionics.setRelationship("sun_ice", RepLevel.INHOSPITABLE);

        diableavionics.setRelationship("shadow_industry", RepLevel.HOSTILE);
        diableavionics.setRelationship("ORA", RepLevel.HOSTILE);
        diableavionics.setRelationship("interstellarimperium", RepLevel.HOSTILE);
        diableavionics.setRelationship("blade_breakers", RepLevel.HOSTILE);

        diableavionics.setRelationship("new_galactic_order", RepLevel.VENGEFUL);
        diableavionics.setRelationship("explorer_society", RepLevel.VENGEFUL);

        diableavionics.setRelationship("Coalition", -0.2f);
        diableavionics.setRelationship("metelson", -0.2f);
        diableavionics.setRelationship("the_deserter", 0.35f);
        diableavionics.setRelationship("noir", 0.0f);
        diableavionics.setRelationship("Lte", 0.0f);
        diableavionics.setRelationship("GKSec", 0.1f);
        diableavionics.setRelationship("gmda", -0.1f);
        diableavionics.setRelationship("oculus", -0.25f);
        diableavionics.setRelationship("nomads", -0.25f);
        diableavionics.setRelationship("thulelegacy", -0.25f);
        diableavionics.setRelationship("infected", -0.99f);

        memory.set(RELATIONSHIPS_INITIALIZED_MEMKEY, true);
    }

    private static final WeightedRandomPicker<String> VIRTUOUS = new WeightedRandomPicker<>();

    static {
        VIRTUOUS.add("diableavionics_virtuous_breacher");
        VIRTUOUS.add("diableavionics_virtuous_carbine");
        VIRTUOUS.add("diableavionics_virtuous_grenadier");
        VIRTUOUS.add("diableavionics_virtuous_sniper");
    }

    public static String virtuousVariant = "diableavionics_virtuous_breacher";

    public static void spawnVirtuous() {
        SectorEntityToken target = null;
        if (Global.getSector().getEntityById("diableavionics_prison") != null && Global.getSector().getEntityById("diableavionics_prison").getFaction() == Global.getSector().getFaction("diableavionics")) {
            target = Global.getSector().getEntityById("diableavionics_prison");
        } else {
            for (MarketAPI m : Global.getSector().getEconomy().getMarketsCopy()) {
                if (m.getFaction().getId().equals("diableavionics")) {
                    if (target == null || (m.hasSubmarket(Submarkets.GENERIC_MILITARY)
                            && (!target.getMarket().hasSubmarket(Submarkets.GENERIC_MILITARY) || m.getSize() > target.getMarket().getSize()))) {
                        target = m.getPrimaryEntity();
                    }
                }
            }
        }

        spawnVirtuous(target);
    }

    /** Creates one managed Last Line fleet at the supplied source. */
    public static CampaignFleetAPI spawnVirtuous(SectorEntityToken target) {
        if (target == null) return null;

        PersonAPI virtuousCaptain = MagicCampaign.createCaptainBuilder("diableavionics")
                .setFirstName(txt("virtuousFN"))
                .setLastName(txt("virtuousLN"))
                .setPortraitId("da_subject71")
                .setGender(FullName.Gender.ANY)
                .setRankId(Ranks.SPECIAL_AGENT)
                .setPostId(Ranks.POST_UNKNOWN)
                .setPersonality(Personalities.RECKLESS)
                .setLevel(10)
                .setEliteSkillsOverride(10)
                .setSkillPreference(OfficerManagerEvent.SkillPickPreference.YES_ENERGY_YES_BALLISTIC_YES_MISSILE_YES_DEFENSE)
                .create();

        boolean virtuousClaimed = Global.getSector().getMemoryWithoutUpdate()
                .getBoolean(VIRTUOUS_CLAIMED_MEMKEY);
        boolean useClassicFleet = useClassicLastLineFleet();
        String variant = useClassicFleet
                ? VIRTUOUS.pick()
                : DiableLastLineFleetFactory.VIRTUOUS_VARIANT_ID;
        virtuousVariant = variant;
        CampaignFleetAPI virtuous;
        if (useClassicFleet) {
            virtuous = createClassicLastLineFleet(
                    target,
                    virtuousCaptain,
                    variant
            );
        } else {
            virtuous = createHandmadeLastLineFleet(
                    target,
                    virtuousCaptain
            );
        }

        if (virtuousClaimed && !useClassicFleet) {
            DiableLastLineFleetFactory.convertToGuardianFleet(virtuous);
        } else {
            configureVirtuousEncounter(virtuous, virtuousCaptain);
        }
        Misc.makeImportant(virtuous, "diableavionics_last_line");
        return virtuous;
    }

    public static void ensureLastLineFleetIndustry() {
        if (useClassicLastLineFleet()) return;

        SectorEntityToken prison = Global.getSector().getEntityById(
                "diableavionics_prison"
        );
        if (prison == null || prison.getMarket() == null) return;

        MarketAPI market = prison.getMarket();
        if (!market.hasIndustry(DALastLineFleetIndustry.INDUSTRY_ID)) {
            market.addIndustry(DALastLineFleetIndustry.INDUSTRY_ID);
        }

        Industry industry = market.getIndustry(
                DALastLineFleetIndustry.INDUSTRY_ID
        );
        if (industry instanceof DALastLineFleetIndustry) {
            ((DALastLineFleetIndustry) industry)
                    .adoptExistingFleetIfPresent();
        }
    }

    /**
     * Applies the quest and recovery hooks shared by both Last Line modes.
     */
    private static void configureVirtuousEncounter(
            CampaignFleetAPI virtuous,
            PersonAPI virtuousCaptain
    ) {
        virtuous.setDiscoverable(false);
        virtuous.addTag(Tags.NEUTRINO);
        virtuous.getMemoryWithoutUpdate().set(
                MemFlags.FLEET_FIGHT_TO_THE_LAST,
                true
        );
        virtuous.getFlagship().getVariant().addTag(Tags.VARIANT_UNBOARDABLE);
        virtuous.getFlagship().getVariant().removeTag(
                Tags.VARIANT_ALWAYS_RECOVERABLE
        );
        virtuous.getFlagship().getStats().getDynamic()
                .getMod(Stats.INDIVIDUAL_SHIP_RECOVERY_MOD)
                .modifyFlat(Diableavionics_ids.UNIQUE, -2000);

        boolean hasLootListener = false;
        for (FleetEventListener listener : virtuous.getEventListeners()) {
            if (listener instanceof Diableavionics_virtuousLoot) {
                hasLootListener = true;
                break;
            }
        }
        if (!hasLootListener) {
            virtuous.addEventListener(new Diableavionics_virtuousLoot());
        }

        virtuousCaptain.getMemoryWithoutUpdate().set("$virtuous", true);
        virtuous.getMemoryWithoutUpdate().set("$virtuous", true);
        if (!useClassicLastLineFleet()) {
            virtuous.getMemoryWithoutUpdate().set(
                    DiableLastLineFleetFactory.GUARDIAN_FLEET_MEMKEY,
                    true
            );
        }
    }

    /**
     * Tartiflette's original procedurally reinforced The Last Line encounter.
     * Keep this builder unchanged: LunaLib's easy-mode setting points here.
     */
    private static CampaignFleetAPI createClassicLastLineFleet(
            SectorEntityToken target,
            PersonAPI virtuousCaptain,
            String virtuousVariant
    ) {
        return MagicCampaign.createFleetBuilder()
                    .setFleetFaction("diableavionics")
                    .setFleetName(txt("virtuousFleet"))
                    .setFleetType(FleetTypes.TASK_FORCE)
                    .setFlagshipName(txt("virtuousShip"))
                    .setFlagshipVariant(virtuousVariant)
                    .setFlagshipAutofit(false)
                    .setCaptain(virtuousCaptain)
                    .setMinFP(300)
                    .setReinforcementFaction("diableavionics")
                    .setQualityOverride(2f)
                    .setAssignment(FleetAssignment.PATROL_SYSTEM)
                    .setAssignmentTarget(target)
                    .setSpawnLocation(target)
                    .setIsImportant(false)
                    .setTransponderOn(true)
                    .create();
    }

    /**
     * Entry point for the save-authored default encounter.
     */
    private static CampaignFleetAPI createHandmadeLastLineFleet(
            SectorEntityToken target,
            PersonAPI virtuousCaptain
    ) {
        return DiableLastLineFleetFactory.createFleet(target, virtuousCaptain);
    }

    public static boolean useClassicLastLineFleet() {
        if (!Global.getSettings().getModManager().isModEnabled(LUNALIB_ID)) {
            return false;
        }

        try {
            return DAOptionalLunaSettings.useClassicLastLineFleet();
        } catch (Throwable ignored) {
            // LunaLib is optional; the revamped handmade fleet is the default.
            return false;
        }
    }

    public static void spawnSignalLost() {
        StarSystemAPI system = Global.getSector().getStarSystem(Diableavionics_blackSite.SYSTEM_ID);
        MemoryAPI memory = Global.getSector().getMemoryWithoutUpdate();
        if (system == null) return;
        SectorEntityToken gate = system.getEntityById(Diableavionics_blackSite.RUPTURED_GATE_ID);
        if (gate == null) return;
        if (memory.getBoolean(SIGNAL_LOST_SPAWNED)) {
            for (CampaignFleetAPI fleet : system.getFleets()) {
                if (fleet.getMemoryWithoutUpdate().getBoolean(DiableSignalLostFleetFactory.FLEET_KEY)) {
                    guardRupturedGate(fleet, gate);
                    return;
                }
            }
            return;
        }

        MagicBountyCoordinator coordinator = MagicBountyCoordinator.getInstance();
        ActiveBounty active = coordinator == null ? null : coordinator.getActiveBounty(DiableSignalLostFleetFactory.BOUNTY_ID);
        CampaignFleetAPI fleet;
        if (active != null) {
            // Keep the original fleet object referenced by intel in pre-patrol saves.
            if (active.getStage() != ActiveBounty.Stage.Accepted
                    && active.getStage() != ActiveBounty.Stage.NotAccepted) return;
            fleet = active.getFleet();
            if (active.getStage() == ActiveBounty.Stage.Accepted && !fleet.isAlive()) return;
            MagicBountySpec saved = active.getSpec();
            saved.existing_target_memkey = DiableSignalLostFleetFactory.FLEET_KEY;
            saved.fleet_memory_flags = new ArrayList<>(List.of("$noRepImpact"));
            saved.job_pick_script = null;
            saved.fleet_behavior = FleetAssignment.ORBIT_PASSIVE;
            if (active.getStage() == ActiveBounty.Stage.NotAccepted
                    && !DiableSignalLostFleetFactory.configureOfficers(fleet, saved)) return;
        } else {
            if (memory.contains("$" + DiableSignalLostFleetFactory.BOUNTY_ID)) return;
            fleet = DiableSignalLostFleetFactory.createFleet();
            if (fleet == null) return;
        }

        MemoryAPI flags = fleet.getMemoryWithoutUpdate();
        flags.set(DiableSignalLostFleetFactory.FLEET_KEY, true);
        flags.unset(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE);
        flags.unset(MemFlags.MEMORY_KEY_MAKE_HOSTILE);
        flags.unset(MemFlags.MEMORY_KEY_IGNORE_PLAYER_COMMS);
        flags.unset(MemFlags.FLEET_DO_NOT_IGNORE_PLAYER);
        Misc.makeNonHostileToFaction(fleet, Global.getSector().getPlayerFaction().getId(), Float.MAX_VALUE);
        flags.set(MemFlags.MEMORY_KEY_MAKE_NON_AGGRESSIVE, true);
        flags.set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
        flags.set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        flags.set(MemFlags.MEMORY_KEY_NO_JUMP, true);
        flags.set(MemFlags.MEMORY_KEY_NO_REP_IMPACT, true);
        flags.set(MemFlags.FLEET_FIGHT_TO_THE_LAST, true);
        fleet.setNoAutoDespawn(true);
        if (fleet.getContainingLocation() != system) {
            if (fleet.getContainingLocation() != null) fleet.getContainingLocation().removeEntity(fleet);
            system.addEntity(fleet);
            fleet.setLocation(gate.getLocation().x, gate.getLocation().y);
        }
        guardRupturedGate(fleet, gate);
        memory.set(SIGNAL_LOST_SPAWNED, true);
    }

    private static void guardRupturedGate(CampaignFleetAPI fleet, SectorEntityToken gate) {
        var assignment = fleet.getCurrentAssignment();
        if (assignment != null && assignment.getAssignment() == FleetAssignment.ORBIT_PASSIVE
                && assignment.getTarget() == gate) return;

        fleet.getMemoryWithoutUpdate().unset(MemFlags.FLEET_PATROL_DISTANCE);
        fleet.clearAssignments();
        fleet.addAssignment(FleetAssignment.ORBIT_PASSIVE, gate, Float.MAX_VALUE, "Guarding the Ruptured Gate");
    }

    public static void spawnGulf() {
        //settle for the largest military market
        SectorEntityToken target = null;

        for (MarketAPI m : Global.getSector().getEconomy().getMarketsCopy()) {
            if (m.getFaction().getId().equals(Factions.TRITACHYON)) {
                if (target == null
                        || (m.hasSubmarket(Submarkets.GENERIC_MILITARY) && (!target.getMarket().hasSubmarket(Submarkets.GENERIC_MILITARY)
                        || m.getSize() > target.getMarket().getSize()))) {
                    target = m.getPrimaryEntity();
                }
            }
        }

        if (target != null) {
            CampaignFleetAPI gulf = DiableGulfBountyFleetFactory.createFleet();
            if (gulf == null) return;
            MagicCampaign.spawnFleet(gulf, target, FleetAssignment.PATROL_SYSTEM, target, true, false, false);

            gulf.setDiscoverable(false);
            gulf.addTag(Tags.NEUTRINO);
            gulf.getFlagship().getStats().getDynamic().getMod(Stats.INDIVIDUAL_SHIP_RECOVERY_MOD).modifyFlat(Diableavionics_ids.UNIQUE, -2000f);
            gulf.addEventListener(new Diableavionics_gulfLoot());

            gulf.getMemoryWithoutUpdate().set("$gulf", true);
            // Match MagicLib's bounty protection from the moment this existing target spawns.
            gulf.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORES_OTHER_FLEETS, true);
            gulf.getMemoryWithoutUpdate().set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
            gulf.getMemoryWithoutUpdate().set(MemFlags.FLEET_DO_NOT_IGNORE_PLAYER, true);
        }
    }
}
