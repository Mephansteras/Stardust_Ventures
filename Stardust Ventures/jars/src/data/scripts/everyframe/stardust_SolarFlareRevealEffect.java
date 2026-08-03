package data.scripts.everyframe;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.EveryFrameWeaponEffectPlugin;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.util.FaderUtil;

/**
 * Decorative weapon reveal effect for the Solar Flare.
 *
 * The weapon is an animated DECORATIVE weapon with two frames:
 *   frame 0 = hidden sprite (_00)
 *   frame 1 = shown  sprite (_01)
 *
 * While the ship system is active the shown frame fades in; when the system
 * ends (or the ship vents / overloads) it fades back out and parks on the
 * hidden frame. Fade is applied through the AnimationAPI alpha mult, which is
 * the only alpha lever that persists frame-to-frame on animated weapons.
 */
public class stardust_SolarFlareRevealEffect implements EveryFrameWeaponEffectPlugin {

    private static final int FRAME_HIDDEN = 0;
    private static final int FRAME_SHOWN = 1;

    private static final float FADE_IN_DURATION = 0.4f;
    private static final float FADE_OUT_DURATION = 0.6f;

    // Starts hidden (brightness 0).
    private final FaderUtil fader = new FaderUtil(0f, FADE_IN_DURATION, FADE_OUT_DURATION);

    public void advance(float amount, CombatEngineAPI engine, WeaponAPI weapon) {
        if (engine.isPaused()) return;
        if (weapon.getAnimation() == null) return;

        ShipAPI ship = weapon.getShip();
        if (ship == null) return;

        // Keep it hidden on wrecks/pieces, dead ships, and in the refit screen.
        if (ship.isPiece() || ship.isHulk() || !ship.isAlive() || ship.getOriginalOwner() == -1) {
            hideImmediately(weapon);
            return;
        }

        boolean shouldShow = ship.getSystem() != null && ship.getSystem().isActive();

        // The flare retracts while venting or overloaded. Remove these two
        // lines if it should stay out regardless of flux state.
        if (ship.getFluxTracker().isVenting() || ship.getFluxTracker().isOverloaded()) {
            shouldShow = false;
        }

        if (shouldShow) {
            weapon.getAnimation().setFrame(FRAME_SHOWN);
            fader.fadeIn();
        } else {
            fader.fadeOut();
            // Once fully faded out, park on the hidden frame.
            if (fader.isFadedOut()) {
                weapon.getAnimation().setFrame(FRAME_HIDDEN);
            }
        }

        fader.advance(amount);
        weapon.getAnimation().setAlphaMult(fader.getBrightness());
    }

    private void hideImmediately(WeaponAPI weapon) {
        fader.forceOut();
        weapon.getAnimation().setFrame(FRAME_HIDDEN);
        weapon.getAnimation().setAlphaMult(0f);
    }
}
