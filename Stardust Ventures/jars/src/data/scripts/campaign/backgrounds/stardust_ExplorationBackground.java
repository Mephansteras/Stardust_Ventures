package data.scripts.campaign.backgrounds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FactionSpecAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.DerelictShipEntityPlugin;
import com.fs.starfarer.api.impl.campaign.ids.Items;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.intel.misc.BreadcrumbIntelV2;
import com.fs.starfarer.api.impl.campaign.rulecmd.salvage.special.BaseSalvageSpecial;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.util.WeightedRandomPicker;

import exerelin.campaign.backgrounds.BaseCharacterBackground;
import exerelin.utilities.NexFactionConfig;

/**
 * Stardust Ventures "Prospector" exploration background (Nexerelin pick-a-background step).
 *
 * Grants three passive, obfuscated exploration leads at new game — no reward mission, no timer,
 * no accept step. Each is a {@link BreadcrumbIntelV2} marker (auto-cleared once the target is
 * salvaged/recovered):
 *   - two existing cruiser-or-larger derelict warships, breadcrumbed in place
 *   - one rare, currently-unknown weapon blueprint planted into an undiscovered salvageable entity
 *
 * Reuses vanilla picking logic (cf. BlueprintIntel.pickItem for the BP roll, AnalyzeEntityIntelCreator
 * for the salvageable-entity scan) but deliberately NOT their reward/ambush/timer machinery.
 * Registered via data/config/exerelin/character_backgrounds.csv (Nex merges that path across mods).
 */
public class stardust_ExplorationBackground extends BaseCharacterBackground {

    public static final int NUM_DERELICTS = 2;

    @Override
    public boolean shouldShowInSelection(FactionSpecAPI factionSpec, NexFactionConfig factionConfig) {
        return true;
    }

    @Override
    public void onNewGameAfterTimePass(FactionSpecAPI factionSpec, NexFactionConfig factionConfig) {
        Random random = new Random();

        List<SectorEntityToken> candidates = collectSalvageableEntities();
        if (candidates.isEmpty()) return;
        Collections.shuffle(candidates, random);

        // Two cruiser-or-larger derelict warships.
        List<SectorEntityToken> chosenDerelicts = new ArrayList<SectorEntityToken>();
        for (SectorEntityToken entity : candidates) {
            if (chosenDerelicts.size() >= NUM_DERELICTS) break;
            if (isCruiserPlusDerelictWarship(entity)) {
                chosenDerelicts.add(entity);
            }
        }
        for (SectorEntityToken derelict : chosenDerelicts) {
            addBreadcrumb(derelict,
                    "Salvage Lead: Derelict Warship",
                    "Old survey logs place a derelict warship — cruiser-sized or larger — adrift somewhere "
                            + inSystem(derelict) + ". Your old boss never managed to take the time to check. Maybe you should.");
        }

        // One rare, unknown weapon blueprint planted into a separate salvageable site.
        WeaponSpecAPI bp = pickRareUnknownWeaponBP(random);
        if (bp != null) {
            SectorEntityToken bpSite = null;
            for (SectorEntityToken entity : candidates) {
                if (!chosenDerelicts.contains(entity)) {
                    bpSite = entity;
                    break;
                }
            }
            if (bpSite != null) {
                SpecialItemData item = new SpecialItemData(Items.WEAPON_BP, bp.getWeaponId());
                CargoAPI cargo = Global.getFactory().createCargo(true);
                cargo.addSpecial(item, 1);
                BaseSalvageSpecial.addExtraSalvage(bpSite, cargo);

                addBreadcrumb(bpSite,
                        "Salvage Lead: Unidentified Blueprint",
                        "A contact once swore there was an intact weapon blueprint hidden in some wreckage "
                                + inSystem(bpSite) + ". What it is, exactly, you'll have to find out for yourself.");
            }
        }
    }

    // All salvageable entities eligible to be a lead: skips expiring/reserved/cache targets, far orbits,
    // hidden systems, and anything in the player's starting location (leads should point outward).
    private List<SectorEntityToken> collectSalvageableEntities() {
        List<SectorEntityToken> result = new ArrayList<SectorEntityToken>();
        LocationAPI startLoc = Global.getSector().getPlayerFleet() != null
                ? Global.getSector().getPlayerFleet().getContainingLocation() : null;

        for (StarSystemAPI system : Global.getSector().getStarSystems()) {
            if (system.hasTag(Tags.THEME_HIDDEN)) continue;
            if (system == startLoc) continue;
            for (SectorEntityToken entity : system.getEntitiesWithTag(Tags.SALVAGEABLE)) {
                if (entity.hasTag(Tags.EXPIRES)) continue;
                if (entity.hasTag(Tags.NOT_RANDOM_MISSION_TARGET)) continue;
                if (entity.getCircularOrbitRadius() > 10000f) continue;
                if (entity.getMemoryWithoutUpdate() != null
                        && entity.getMemoryWithoutUpdate().getBoolean("$ttWeaponsCache")) continue;
                result.add(entity);
            }
        }
        return result;
    }

    private boolean isCruiserPlusDerelictWarship(SectorEntityToken entity) {
        if (!(entity.getCustomPlugin() instanceof DerelictShipEntityPlugin)) return false;
        DerelictShipEntityPlugin dsep = (DerelictShipEntityPlugin) entity.getCustomPlugin();
        ShipVariantAPI variant = dsep.getData().ship.variant;
        if (variant == null && dsep.getData().ship.variantId != null) {
            variant = Global.getSettings().getVariant(dsep.getData().ship.variantId);
        }
        if (variant == null) return false;
        if (variant.isCivilian()) return false; // warships only - exclude freighters/tankers/liners
        return variant.getHullSize().ordinal() >= HullSize.CRUISER.ordinal();
    }

    // Full vanilla rare-BP pool (not SDV-only) — the background is SDV-flavored but the find can be anything.
    private WeaponSpecAPI pickRareUnknownWeaponBP(Random random) {
        WeightedRandomPicker<WeaponSpecAPI> picker = new WeightedRandomPicker<WeaponSpecAPI>(random);
        for (WeaponSpecAPI spec : Global.getSettings().getAllWeaponSpecs()) {
            if (!spec.hasTag(Items.TAG_RARE_BP)) continue;
            if (spec.hasTag(Tags.NO_DROP)) continue;
            if (Global.getSector().getPlayerFaction().knowsWeapon(spec.getWeaponId())) continue;
            float w = spec.getRarity();
            if (w <= 0f) w = 1f;
            picker.add(spec, w);
        }
        return picker.pick();
    }

    private void addBreadcrumb(SectorEntityToken target, String title, String text) {
        BreadcrumbIntelV2 intel = new BreadcrumbIntelV2(target);
        intel.setTitle(title);
        intel.setText(text);
        // forceNoMessage = true: added silently at new game; the background description already
        // tells the player they have leads, and they show up in the intel/map screens.
        Global.getSector().getIntelManager().addIntel(intel, true);
    }

    private String inSystem(SectorEntityToken entity) {
        StarSystemAPI sys = entity.getStarSystem();
        if (sys == null) return "out in the deep black";
        return "in the " + sys.getNameWithLowercaseTypeShort();
    }
}
