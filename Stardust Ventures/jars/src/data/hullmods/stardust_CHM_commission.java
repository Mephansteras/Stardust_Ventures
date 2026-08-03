package data.hullmods;

import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import java.awt.Color;

/**
 * Commissioned Hull Mods (CHM) bonus for Stardust Ventures.
 * Applied automatically to every fleet ship while commissioned by stardust_ventures.
 * Registered via data/config/CommissionBonus/TechpriestCommission.csv (CHM merges that
 * fixed path across all mods via getMergedSpreadsheetDataForMod, so our identically-named
 * file adds our faction row alongside the vanilla ones rather than overriding them).
 *
 * Bonus: increased fleet sensor range. Chosen to fill a niche unused by any other
 * commission (vanilla or modded) - Pirate reduces sensor *profile* (stealth); no
 * faction increases sensor *range*. Fits Stardust Ventures' prospector/explorer identity.
 *
 * NOTE: sensor range is a *fleet* stat (MutableFleetStatsAPI.getSensorRangeMod()), not a
 * per-ship stat, so it cannot be applied from a hullmod's MutableShipStatsAPI. This hullmod
 * is display-only; the actual fleet sensor bonus is applied by stardust_FleetStatManager,
 * which detects this hullmod on fleet members (CHM adds it while commissioned).
 */
public class stardust_CHM_commission extends BaseHullMod {

    public static final String SENSOR_RANGE_ID = "stardust_commission_sensor";
    public static final float SENSOR_RANGE_BONUS = 20f; // percent

    @Override
    public String getDescriptionParam(int index, HullSize hullSize) {
        if (index == 0) return "" + (int) SENSOR_RANGE_BONUS + "%";
        return null;
    }

    @Override
    public void addPostDescriptionSection(final TooltipMakerAPI tooltip, final HullSize hullSize, final ShipAPI ship, final float width, final boolean isForModSpec) {
        tooltip.addPara("%s", 6f, Misc.getGrayColor(),
                "\"The deep gives up its secrets to those who go looking.\"").italicize();
    }

    @Override
    public Color getBorderColor() {
        return new Color(56, 153, 153, 0);
    }

    @Override
    public Color getNameColor() {
        return new Color(189, 255, 255, 255);
    }
}
