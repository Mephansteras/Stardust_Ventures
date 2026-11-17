package plugins;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.MutableFleetStatsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.util.IntervalUtil;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.characters.MutableCharacterStatsAPI;
import com.fs.starfarer.api.characters.PersonAPI;

import data.hullmods.*;
import data.scripts.everyframe.stardust_PartialSurvey;
import data.scripts.everyframe.stardust_RuinsSurvey;

public class stardust_FleetStatManager implements EveryFrameScript
{
    // Based on theDragn's drgFleetStatManager from High Tech expansion since it does something similar
    private static float accelBonus = 0;
    private static IntervalUtil timer = new IntervalUtil(0.25f,0.5f);
    public static final String HARMONIC_ID = "stardust_harmonics_temp";
    public static final String HARMONIC_DESC = "Stardust Harmonics Active";
    public static final String HARMONIC_ENH_ID = "stardust_harmonics_enh_temp";
    public static final String HARMONIC_DESC_ENH = "Stardust Harmonics Enhanced";


    private stardust_PartialSurvey surveyor = new stardust_PartialSurvey();
    private stardust_RuinsSurvey ruin_marker = new stardust_RuinsSurvey();

    public boolean runWhilePaused()
    {
        return false;
    }

    public boolean isDone()
    {
        return false;
    }

    public void advance(float amount)
    {   
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        calcAgilityBonus(playerFleet);
        applyHarmonics(playerFleet);
        applyCommissionBonus(playerFleet);


        if (surveyor == null) { surveyor = new stardust_PartialSurvey(); }
        if (ruin_marker == null) { ruin_marker = new stardust_RuinsSurvey(); }

        // really no need to check every frame
        timer.advance(amount);
        if (timer.intervalElapsed())
        {
            float surveyProbeDist = getFleetSurveyProbes();
            float narrowBandDist = getFleetNarrowBand();
            if (surveyProbeDist > 0) {  surveyor.setSurveyDistance(surveyProbeDist); }
            if (narrowBandDist > 0) {  ruin_marker.setSurveyDistance(narrowBandDist); }
            // Only do these if not in hyperspace
            if (!playerFleet.isInHyperspace()) {
                if (surveyProbeDist > 0) { surveyor.advance(amount); }
                if (narrowBandDist > 0) { ruin_marker.advance(amount); }
            }
            if (playerFleet.isInHyperspaceTransition()) {
                if (narrowBandDist > 0) { ruin_marker.clear_list(); }
            }
            for (CampaignFleetAPI fleet : Misc.getVisibleFleets(playerFleet, true))
            {
                    calcAgilityBonus(fleet);
                    applyHarmonics(fleet);
            }
        }
    }

    // can't set a static variable inside a non-static function
    private static void setAccelBonus(float bonus)
    {
        accelBonus = bonus;
    }

    // called when the hullmod text gets displayed
    public static float getBonus()
    {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();
        calcAgilityBonus(playerFleet);

        return accelBonus;
    }

    private static float calcAgilityBonus(CampaignFleetAPI fleet) {

        int numStardustCores = 0;
        int numHarmonicResonators = 0;
        int numHarmonicStabilizers = 0;
        int numShips = fleet.getNumShips();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy())
        {
            if (member.getVariant().hasHullMod("stardust_StardustCore"))
                numStardustCores++;
            if (member.getVariant().hasHullMod("stardust_WarpHarmonicResonator"))
                numHarmonicResonators++;
            if (member.getVariant().hasHullMod("stardust_HarmonicStabilizers"))
                numHarmonicStabilizers++;
        }
        if (numStardustCores > 0 && numShips > 0)
            accelBonus = stardust_StardustCore.ACCELERATION_BONUS * ((float)numStardustCores / numShips);
        else
            accelBonus = 0;
        if (numHarmonicResonators > 0 && numShips > 0)
            accelBonus = accelBonus + stardust_WarpHarmonicResonator.ACCELERATION_BONUS;
        if (numHarmonicStabilizers > 0 && numShips > 0)
            accelBonus = accelBonus + stardust_HarmonicStabilizers.ACCELERATION_BONUS;
        if (accelBonus > 0)
        {
            fleet.getStats().getAccelerationMult().modifyMult("stardust_StardustCore", 1f + accelBonus, "Stardust Core Field");
            setAccelBonus(accelBonus);
        } else {
            fleet.getStats().getAccelerationMult().unmodify("stardust_StardustCore");
        }

        return accelBonus;
    }

    private static void applyHarmonics(CampaignFleetAPI fleet)
    {
        PersonAPI commander = fleet.getCommander();
        //PersonAPI commander = member.getFleetCommanderForStats    Would need to get the flagship?

        MutableCharacterStatsAPI commanderStats;
        if (commander == null)
        {
            commander = Global.getFactory().createPerson();
            fleet.setCommander(commander);
        }
        if (fleet.isPlayerFleet())
        {
            commanderStats = Global.getSector().getPlayerStats();
        }
        else
        {
            commanderStats = fleet.getCommanderStats();
        }

        // No stats to modify: skip this fleet rather than dereference null below.
        if (commanderStats == null)
        {
            return;
        }

        // Permanent bonus, recomputed from the fleet on every pass. There is no stored on/off
        // state to drift: the old version kept 365-day marker mods on the fleet and re-applied
        // when they expired, reading a penalty value that still included its own reduction.
        boolean hasResonator = false;
        boolean hasEnhancers = false;
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy())
        {
            if (member.getVariant().hasHullMod("stardust_WarpHarmonicResonator")) hasResonator = true;
            if (member.getVariant().hasHullMod("stardust_HarmonicEnhancers")) hasEnhancers = true;
            if (hasResonator && hasEnhancers) break;
        }

        // Saves from earlier versions still carry the old 365-day markers; drop them.
        MutableFleetStatsAPI fleetStats = fleet.getStats();
        if (fleetStats.hasMod(HARMONIC_ID)) fleetStats.removeTemporaryMod(HARMONIC_ID);
        if (fleetStats.hasMod(HARMONIC_ENH_ID)) fleetStats.removeTemporaryMod(HARMONIC_ENH_ID);

        // Measure the penalty without our own modifier, so the clamp is always taken
        // against what the Navigation skill and everything else left.
        MutableStat navPenalty = commanderStats.getDynamic().getStat(Stats.NAVIGATION_PENALTY_MULT);
        navPenalty.unmodify(HARMONIC_ID);
        if (!hasResonator) return;

        float reduction = 0.01f * stardust_WarpHarmonicResonator.NAVIGATION_PENALTY_REDUCTION;
        if (hasEnhancers) reduction += 0.01f * stardust_HarmonicEnhancers.NAVIGATION_PENALTY_REDUCTION;

        // The penalty multiplier can't go below 0 (0 = terrain has no effect at all).
        float remainingPenalty = Math.max(0f, navPenalty.getModifiedValue());
        reduction = Math.min(reduction, remainingPenalty);

        if (reduction > 0f) navPenalty.modifyFlat(HARMONIC_ID, -reduction);
    }

    // Stardust Ventures commission bonus: +sensor range while commissioned.
    // Sensor range is a fleet stat, so it can't be applied from the stardust_CHM_commission
    // hullmod itself (that only gets per-ship MutableShipStatsAPI). Commissioned Hull Mods (CHM)
    // adds that hullmod to fleet members while commissioned; we detect it here and apply/remove
    // the fleet-level sensor range mod to match.
    private static void applyCommissionBonus(CampaignFleetAPI fleet)
    {
        boolean commissioned = false;
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy())
        {
            if (member.getVariant().hasHullMod("stardust_CHM_commission"))
            {
                commissioned = true;
                break;
            }
        }

        if (commissioned)
        {
            fleet.getStats().getSensorRangeMod().modifyPercent(stardust_CHM_commission.SENSOR_RANGE_ID,
                    stardust_CHM_commission.SENSOR_RANGE_BONUS, "Stardust Ventures Commission");
        }
        else
        {
            fleet.getStats().getSensorRangeMod().unmodify(stardust_CHM_commission.SENSOR_RANGE_ID);
        }
    }

    public static int getPlayerNavPenalty()
    {
        MutableCharacterStatsAPI commanderStats = Global.getSector().getPlayerStats();
        float navMod = commanderStats.getDynamic().getStat(Stats.NAVIGATION_PENALTY_MULT).modified;
        int navModInt = (int)(100 * navMod);
        int currentNavPenalty = 100 - navModInt;
        return currentNavPenalty;
    }

    private static float getFleetSurveyProbes()
    {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();

        float tempDist = 0f;

        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            if (member.getVariant().hasHullMod("stardust_AdvanceSurveyDrones"))
            {
                if (tempDist == 0) { tempDist = stardust_AdvanceSurveyDrones.BASEDISTANCE; }
                tempDist += stardust_AdvanceSurveyDrones.BASEADDITION;
            }
        }

        if (tempDist > stardust_AdvanceSurveyDrones.BASEMAX) { tempDist = stardust_AdvanceSurveyDrones.BASEMAX; }

        return tempDist;
    }

    private static float getFleetNarrowBand()
    {
        CampaignFleetAPI playerFleet = Global.getSector().getPlayerFleet();

        float tempDist = 0f;

        for (FleetMemberAPI member : playerFleet.getFleetData().getMembersListCopy()) {
            if (member.getVariant().hasHullMod("stardust_NarrowBandScanners"))
            {
                if (tempDist == 0) { tempDist = stardust_NarrowBandScanners.BASEDISTANCE; }
                tempDist += stardust_NarrowBandScanners.BASEADDITION;
            }
        }

        if (tempDist > stardust_NarrowBandScanners.BASEMAX) { tempDist = stardust_NarrowBandScanners.BASEMAX; }

        return tempDist;
    }
}
