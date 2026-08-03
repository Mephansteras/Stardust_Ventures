package data.shipsystems.scripts;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.impl.combat.BaseShipSystemScript;
import com.fs.starfarer.api.util.Misc;

import java.util.ArrayList;
import java.util.List;

public class stardust_SolarWindBoostStats extends BaseShipSystemScript {

    public static final String SYSTEM_ID = "stardust_solarwind";
    // Single shared key so every Solar Wind carrier writes the SAME modifier onto a
    // fighter instead of colliding under per-carrier keys.
    public static final String BUFF_KEY = "stardust_solarwind";

    // Half of Harmonic Wind (stardust_WindBoostStats)
    public static final float SPEED_INCREASE_PERCENT = 25;
    public static final float RANGE_INCREASE_PERCENT = 16.5f;
    public static final float ACCL_INCREASE_PERCENT = 16.5f;
    public static final float DCL_INCREASE_PERCENT = 16.5f;
    public static final float TURN_INCREASE_PERCENT = 50;

    // Unique to Solar Wind: fighter weapon damage boost (like vanilla Targeting Feed)
    public static final float DAMAGE_INCREASE_PERCENT = 20;

    // While active, a carrier drains the cooldown of cooling-down teammates at this rate
    // (seconds refunded per second of coverage) so the fleet can keep continuous uptime by
    // rotating carriers instead of wasting overlapping activations.
    public static final float COOLDOWN_DRAIN_MULT = 1f;


    public void apply(MutableShipStatsAPI stats, String id, State state, float effectLevel) {
        ShipAPI ship = null;
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }

        // The Solar Flare's own visual (the flare "reveal" decorative weapon) is driven
        // separately by stardust_SolarFlareRevealEffect, keyed off the system being active.

        // Fleet-wide coordination: the buff tracks the STRONGEST active Solar Wind carrier
        // on this side, so several carriers extend uptime (union duration) rather than
        // stacking magnitude. Every active carrier computes the same value and writes the
        // same key, so frame ordering doesn't matter.
        float fleetLevel = getFleetMaxEffectLevel(ship);
        if (fleetLevel <= 0f) return;

        for (ShipAPI fighter : getFighters(ship)) {
            if (fighter.isHulk()) continue;
            MutableShipStatsAPI fStats = fighter.getMutableStats();

            fStats.getMaxSpeed().modifyMult(BUFF_KEY, 1f + 0.01f * SPEED_INCREASE_PERCENT * fleetLevel);
            fStats.getAcceleration().modifyMult(BUFF_KEY, 1f + 0.01f * ACCL_INCREASE_PERCENT * fleetLevel);
            fStats.getDeceleration().modifyMult(BUFF_KEY, 1f + 0.01f * DCL_INCREASE_PERCENT * fleetLevel);
            fStats.getTurnAcceleration().modifyMult(BUFF_KEY, 1f + 0.01f * TURN_INCREASE_PERCENT * fleetLevel);
            fStats.getMaxTurnRate().modifyMult(BUFF_KEY, 1f + 0.01f * TURN_INCREASE_PERCENT * fleetLevel);
            fStats.getFighterWingRange().modifyMult(BUFF_KEY, 1f + 0.01f * RANGE_INCREASE_PERCENT * fleetLevel);

            fStats.getBallisticWeaponDamageMult().modifyMult(BUFF_KEY, 1f + 0.01f * DAMAGE_INCREASE_PERCENT * fleetLevel);
            fStats.getEnergyWeaponDamageMult().modifyMult(BUFF_KEY, 1f + 0.01f * DAMAGE_INCREASE_PERCENT * fleetLevel);
            fStats.getMissileWeaponDamageMult().modifyMult(BUFF_KEY, 1f + 0.01f * DAMAGE_INCREASE_PERCENT * fleetLevel);
        }

        // While this carrier is covering the fleet, melt the cooldown of any benched teammate
        // so it can take over the moment this one drops — turning overlapping activations into
        // continuous rotation instead of wasted charges.
        refundCoolingTeammates(ship);
    }

    private void refundCoolingTeammates(ShipAPI carrier) {
        float dt = Global.getCombatEngine().getElapsedInLastFrame();
        if (dt <= 0f) return;
        for (ShipAPI other : Global.getCombatEngine().getShips()) {
            if (other == carrier) continue;
            if (other.getOwner() != carrier.getOwner()) continue;
            ShipSystemAPI sys = other.getSystem();
            if (sys == null || !SYSTEM_ID.equals(sys.getId())) continue;
            if (!sys.isCoolingDown()) continue;
            float cd = sys.getCooldownRemaining();
            if (cd > 0f) {
                sys.setCooldownRemaining(Math.max(0f, cd - dt * COOLDOWN_DRAIN_MULT));
            }
        }
    }


    public void unapply(MutableShipStatsAPI stats, String id) {
        ShipAPI ship = null;
        if (stats.getEntity() instanceof ShipAPI) {
            ship = (ShipAPI) stats.getEntity();
        } else {
            return;
        }

        // Only tear the buff down once the LAST carrier drops. If another friendly carrier
        // is still active it keeps refreshing BUFF_KEY every frame, so leave it alone.
        if (isAnyOtherCarrierActive(ship)) return;

        for (ShipAPI fighter : getFighters(ship)) {
            if (fighter.isHulk()) continue;
            MutableShipStatsAPI fStats = fighter.getMutableStats();
            fStats.getMaxSpeed().unmodify(BUFF_KEY);
            fStats.getAcceleration().unmodify(BUFF_KEY);
            fStats.getDeceleration().unmodify(BUFF_KEY);
            fStats.getTurnAcceleration().unmodify(BUFF_KEY);
            fStats.getMaxTurnRate().unmodify(BUFF_KEY);
            fStats.getFighterWingRange().unmodify(BUFF_KEY);
            fStats.getBallisticWeaponDamageMult().unmodify(BUFF_KEY);
            fStats.getEnergyWeaponDamageMult().unmodify(BUFF_KEY);
            fStats.getMissileWeaponDamageMult().unmodify(BUFF_KEY);
        }
    }


    // Solar Wind buffs ALL friendly fighters in the fleet, not just those launched by this carrier.
    private List<ShipAPI> getFighters(ShipAPI carrier) {
        List<ShipAPI> result = new ArrayList<ShipAPI>();

        for (ShipAPI ship : Global.getCombatEngine().getShips()) {
            if (!ship.isFighter()) continue;
            if (ship.getWing() == null) continue;
            if (ship.getOwner() == carrier.getOwner()) {
                result.add(ship);
            }
        }

        return result;
    }

    // Strongest current effect level across every friendly Solar Wind carrier (self included).
    // effectLevel > 0 naturally covers charge-up/charge-down ramps, so the fleet buff fades
    // smoothly with whichever carrier is winding down last.
    private float getFleetMaxEffectLevel(ShipAPI carrier) {
        float max = 0f;
        for (ShipAPI ship : Global.getCombatEngine().getShips()) {
            if (ship.getOwner() != carrier.getOwner()) continue;
            ShipSystemAPI sys = ship.getSystem();
            if (sys == null || !SYSTEM_ID.equals(sys.getId())) continue;
            float lvl = sys.getEffectLevel();
            if (lvl > max) max = lvl;
        }
        return max;
    }

    private boolean isAnyOtherCarrierActive(ShipAPI self) {
        for (ShipAPI ship : Global.getCombatEngine().getShips()) {
            if (ship == self) continue;
            if (ship.getOwner() != self.getOwner()) continue;
            ShipSystemAPI sys = ship.getSystem();
            if (sys == null || !SYSTEM_ID.equals(sys.getId())) continue;
            if (sys.getEffectLevel() > 0f) return true;
        }
        return false;
    }


    public StatusData getStatusData(int index, State state, float effectLevel) {
        if (index == 0) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + DAMAGE_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter damage", false);
        }
        if (index == 1) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + SPEED_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter max speed", false);
        }
        if (index == 2) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + ACCL_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter acceleration", false);
        }
        if (index == 3) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + DCL_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter deceleration", false);
        }
        if (index == 4) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + TURN_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter turn acceleration", false);
        }
        if (index == 5) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + TURN_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter turn rate", false);
        }
        if (index == 6) {
            return new StatusData("" + Misc.getRoundedValueMaxOneAfterDecimal(1f + RANGE_INCREASE_PERCENT * effectLevel * 0.01f) + "x fighter wing range", false);
        }

        return null;
    }


}
