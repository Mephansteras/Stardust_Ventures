package data.shipsystems.scripts.ai;

import org.lwjgl.util.vector.Vector2f;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAIScript;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipwideAIFlags;
import com.fs.starfarer.api.util.IntervalUtil;

import data.shipsystems.scripts.stardust_SolarWindBoostStats;

/**
 * Custom AI for the Solar Wind ship system.
 *
 * Goal: keep the fleet-wide fighter buff up as continuously as possible by ROTATING
 * carriers instead of firing them all at once. A carrier activates only when no other
 * friendly Solar Wind carrier is currently covering, so the fleet staggers naturally:
 * one covers while the rest hold (their cooldowns draining via the refund in
 * stardust_SolarWindBoostStats), and the next ready carrier takes over the instant
 * coverage lapses. The IntervalUtil jitter keeps two carriers from firing on the same
 * frame when a gap opens.
 *
 * Only runs on AI-controlled ships; the player still triggers their own flagship manually.
 */
public class stardust_SolarWindAI implements ShipSystemAIScript {

    private static final String SYSTEM_ID = stardust_SolarWindBoostStats.SYSTEM_ID;
    private static final float MAX_FLUX_LEVEL_TO_FIRE = 0.9f;

    private ShipAPI ship;
    private ShipSystemAPI system;
    private CombatEngineAPI engine;

    private final IntervalUtil tracker = new IntervalUtil(0.5f, 1f);

    public void init(ShipAPI ship, ShipSystemAPI system, ShipwideAIFlags flags, CombatEngineAPI engine) {
        this.ship = ship;
        this.system = system;
        this.engine = engine;
    }

    public void advance(float amount, Vector2f missileDangerDir, Vector2f collisionDangerDir, ShipAPI target) {
        tracker.advance(amount);
        if (!tracker.intervalElapsed()) return;

        if (system.isActive()) return;
        if (system.getCooldownRemaining() > 0f) return;
        if (system.isOutOfAmmo()) return;
        if (ship.getFluxTracker().getFluxLevel() > MAX_FLUX_LEVEL_TO_FIRE) return;

        // Worth firing only if there are fighters to buff and enemies to fight.
        if (!hasLivingFriendlyFighters()) return;
        if (!hasLivingEnemies()) return;

        // Rotation: hold if a teammate is already covering the fleet.
        if (isAnyOtherCarrierActive()) return;

        ship.useSystem();
    }

    private boolean hasLivingFriendlyFighters() {
        for (ShipAPI other : engine.getShips()) {
            if (!other.isFighter()) continue;
            if (other.isHulk()) continue;
            if (other.getOwner() == ship.getOwner()) return true;
        }
        return false;
    }

    private boolean hasLivingEnemies() {
        for (ShipAPI other : engine.getShips()) {
            if (other.isHulk() || !other.isAlive()) continue;
            int owner = other.getOwner();
            if ((owner == 0 || owner == 1) && owner != ship.getOwner()) return true;
        }
        return false;
    }

    private boolean isAnyOtherCarrierActive() {
        for (ShipAPI other : engine.getShips()) {
            if (other == ship) continue;
            if (other.getOwner() != ship.getOwner()) continue;
            ShipSystemAPI sys = other.getSystem();
            if (sys == null || !SYSTEM_ID.equals(sys.getId())) continue;
            if (sys.getEffectLevel() > 0f) return true;
        }
        return false;
    }
}
