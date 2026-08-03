# Stardust Ventures — Code Review (2026-07-11)

Scope: everything under `Stardust Ventures/jars/src` (42 files), cross-checked against the
vanilla 0.98a API (`starfarer.api.zip`), the mod's own data files (hull_mods.csv, .system,
.wpn, variants), and installed mod libraries (Commissioned Crews, LazyLib, MagicLib usage).
No code was changed — findings only.

---

## A. Bugs — will actively misbehave in game

### A1. Drive Field Overcharge more than doubles supply use (intended: +25–50%)
`data/hullmods/stardust_DriveFieldOvercharge.java:40`

```java
stats.getSuppliesPerMonth().modifyMult(id, (1 + SUPPLY_USE_MULT));
```

`SUPPLY_USE_MULT` is already a multiplier (`1.25f`), so this applies **×2.25 = +125% supplies/month**.
The description (`getDescriptionParam` index 2) displays `((1.25-1)*100)*2` = **50%**.
Fix is `modifyMult(id, SUPPLY_USE_MULT)` (then actual +25% vs displayed 50% — see B1 for
the ×2 display question, which affects three hullmods).

### A2. Harmonic Stabilizers / Enhancers: S-mod sensor-profile penalty never applied
`data/hullmods/stardust_HarmonicStabilizers.java`, `stardust_HarmonicEnhancers.java`

Both declare `SENSOR_PROFILE = 100f`, show it in `getSModDescriptionParam`, and return
`true` from `isSModEffectAPenalty()` — but `applyEffectsBeforeShipCreation` never touches
`stats.getSensorProfile()`, and there is no `isSMod(stats)` branch. Compare
`stardust_DriveFieldOvercharge.java:42-45`, which does it correctly. Result: the S-mod
"penalty" is display-only; building these in is free.

### A3. Storm Surge leaks +200% acceleration/deceleration permanently
`data/shipsystems/scripts/stardust_StormSurgeStats.java`

During the jets phase the script applies:
- `getMaxSpeed().modifyFlat(id, 65f)`
- `getAcceleration().modifyPercent(id, 200f * effectLevel)`
- `getDeceleration().modifyPercent(id, 200f * effectLevel)`
- `getMaxTurnRate().modifyPercent(id, 50f)`

Cleanup paths:
- `State.OUT` branch (line 18-20) unmodifies only `maxSpeed` and `maxTurnRate`.
- `unapply()` (line 74-82) unmodifies turn/weapon/RoF stats but **not** `maxSpeed`,
  `acceleration`, or `deceleration`.
- The only place accel/decel are unmodified is the 4-second switchover block (line 52-58),
  which never runs if the system is shut off (or the AI drops it) before `elapsedTime`
  reaches 4s.

So: end the system early → the ship keeps **+200% accel and decel for the rest of the
battle**, and re-activations stack the switchover state oddly. `unapply()` should
unconditionally unmodify all six movement stats. Note also that `elapsedTime` starts
accumulating during the charge-up (`State.IN`) frames, so the "4 seconds of jets" window is
shortened by the charge-up time.

### A4. FleetStatManager.applyHarmonics: NPE path + dead assignment
`jars/src/plugins/stardust_FleetStatManager.java:147-167`

```java
commanderStats = commander.getFleetCommanderStats();   // (1) immediately overwritten
if (fleet.isPlayerFleet()) { commanderStats = ...playerStats; }
else { commanderStats = fleet.getCommanderStats(); }
if (commanderStats == null) {
    commander.setStats(new CharacterStats());          // (2) local var still null
}
float currentNavPenalty = commanderStats.getDynamic()...  // (3) NPE if (2) ran
```

If `fleet.getCommanderStats()` ever returns null, line 166 sets stats on the person but the
local `commanderStats` remains null → guaranteed NPE at line 171. Also (2) instantiates
`com.fs.starfarer.campaign.CharacterStats` — an **obfuscated core class**, not API; this can
break on any game update. If needed, assign the new stats back to the local variable and
create them via API (`Global.getFactory().createPerson().getStats()` or similar).

### A5. Harmonics nav-penalty clamp drifts after the 365-day temp mod expires
`jars/src/plugins/stardust_FleetStatManager.java:171-178, 203-215`

The "has harmonics" marker is a fleet-stat temp mod added with
`addTemporaryModMult(365f, ...)` — it expires after 365 in-game days, after which the apply
branch runs again. On re-application, the clamp reads
`getStat(NAVIGATION_PENALTY_MULT).getModifiedValue()`, which **still includes the old
HARMONIC_ID flat mod** (character-stat mods don't expire). With the Navigation skill
(base mult 0.5): first apply → 0.5 − 0.35 = 0.15 (fine). A year later the clamp sees 0.15,
computes 0.15 − 0.35 < 0, trims the reduction to −0.15, and `modifyFlat` *replaces* the old
−0.35 → total penalty mult jumps back up to 0.35. The bonus silently weakens over time.

Additionally `boostedPenaltyReduction` (−0.70 with Enhancers) is **never clamped** at all, so
with the Navigation skill the modified value can go negative (0.5 − 0.7 = −0.2), i.e. an
inverted terrain "penalty".

Suggested approach: compute the clamp from the stat's value *excluding* HARMONIC_ID (or
unmodify first, then read), and clamp the boosted value the same way. Consider whether the
365-day expiry is wanted at all — a permanent marker plus explicit removal would avoid the
re-application path entirely.

### A6. FleetStatManager.isVIP compares fleet-member instance ID to a hull ID
`jars/src/plugins/stardust_FleetStatManager.java:50`

```java
if (member.getId().equals("stardust_stormseeker_c_ig"))
```

`FleetMemberAPI.getId()` is a unique per-instance ID; it will never equal a hull ID, so this
always returns false. The correct version already exists in
`stardust_subMarketPlugin.isVIP()` (`member.getHullId()`). Currently nothing calls the
FleetStatManager copy (dead code), but it's a landmine — either delete it or fix it to
`getHullId()`.

### A7. InitialColonies gives portmasters the literal rank ID "null"
`data/scripts/world/systems/stardust_InitialColonies.kt:131`

```kotlin
if (setRank == "none") { setRank = null.toString() }
```

`null.toString()` in Kotlin returns the **string "null"**, so the person gets
`rankId = "null"` — a nonexistent rank ID — rather than no rank. Should be
`person.rankId = null` (make `setRank` a `String?`).

### A8. InitialColonies candidate filter is a per-axis box, not a distance ring
`data/scripts/world/systems/stardust_InitialColonies.kt:51-54`

```kotlin
if ( (abs(sys_x) < MinDist) or (abs(sys_x) > MaxDist) ) skip = true
if ( (abs(sys_y) < MinDist) or (abs(sys_y) > MaxDist) ) skip = true
```

Intent (per comments) is "15k–40k from the core", but this requires **both** |x| and |y| to
be in range independently. Consequences: a system at (30000, 2000) — squarely in the target
ring — is rejected because |y| < 15000; a corner system at (40000, 40000) ≈ 56.6k from core
is accepted. Systems along either axis can never be colonized. Use radial distance
(`stardust_WorldUtils.getDistance(0,0,x,y)`) against Min/Max instead.

---

## B. Logic issues / description–effect mismatches

### B1. Supply-use display doubled on Harmonic Stabilizers & Enhancers
`stardust_HarmonicStabilizers.java:40`, `stardust_HarmonicEnhancers.java:43`
(and `stardust_DriveFieldOvercharge.java:51`)

All three use `((SUPPLY_USE_MULT - 1) * 100) * 2` for the description while applying
`modifyMult(id, SUPPLY_USE_MULT)` (×1.125 = +12.5% actual vs **25% displayed**). Either the
`* 2` is a copy-paste artifact (display should say 12.5%/13%) or the intended effect is
double what's applied. Whichever way, players are being told the wrong number.

### B2. Harmonic Silencers is a flat −200 stealth buff, not a "negation"
`data/hullmods/stardust_HarmonicSilencers.java:34-36`

Description: "Negates the field signature penalty from Drive Field Stabilizers" (vanilla DFS
adds +200 profile — the −200 matches). But the −200 is applied unconditionally, and unlike
Drive Field Overcharge, `showInRefitScreenModPickerFor` doesn't require
`drive_field_stabilizer`. The picker gate only hides it from the *picker list*; autofit,
NPC variants, or console can still install it on ships without DFS, where it becomes a
straight −200 sensor-profile bonus. Consider gating the effect on the ship actually having
`drive_field_stabilizer` (check in `applyEffectsAfterShipCreation` / use the variant), or at
least matching Overcharge's two-hullmod picker requirement.

### B3. openSubMarkets can over-provision shops
`jars/src/plugins/stardust_ModPlugin.kt:150-232`

`sdv_count` counts existing SDV submarkets sector-wide, but the quota check inside the
placement code uses `sdv_markets.size`, which only contains markets *visited by this run*
(ilm/agreus/baetis plus the fallback loop). Pre-existing shops on any other market (e.g. a
formerly-independent market that changed hands, or shops placed by an earlier version) are
counted in `sdv_count` but never in `sdv_markets`, so the fallback loop keeps adding new
shops until it alone reaches `STARDUST_SUBMARKETS`. Net result: more shops than configured.
Seed `sdv_markets` from the initial scan (or compare against `sdv_count + newly added`).

### B4. LunaLib boolean settings crash if unset
`jars/src/plugins/stardust_ModPlugin.kt:78-84`

`getBoolean("stardustventures", ...)!!` throws `NullPointerException` if LunaLib returns
null (first load before the config is written, or a renamed field). The `getInt` call has a
try/catch for exactly this, but the two `getBoolean!!` calls don't, and the surrounding
try/catch in `onGameLoad` only catches `JSONException`/`IOException` — an NPE propagates and
hard-crashes the load. Use `?: default` instead of `!!`.

### B5. Talia markets added to the economy twice
`data/scripts/world/systems/stardust_Talia.java:134, 176, 209`

`addMarketplace.addMarketplace(...)` already calls `globalEconomy.addMarket(newMarket, true)`
(`addMarketplace.java:44`). `stardust_Talia.generate` then calls
`globalEconomy.addMarket(...)` again for Venture Industries, Stardust Hall, and Brabant.
Vanilla dedupes by ID so it's currently harmless, but it's misleading and fragile — drop the
duplicate calls (or the one inside the helper).

### B6. Debris-field manual positioning is dead code
`data/scripts/world/systems/stardust_Gen.java:185-188, 337-340, 369-372`

Each debris field gets `setCircularOrbit(orbitFocus, 0f, R, T)` and then
`getLocation().set(locX, locY)`. The orbit plugin recomputes the position from the orbit
angle every frame, so the randomized `locX/locY` is overwritten immediately — every field
ends up at orbit angle 0. If the random placement matters, randomize the orbit's *start
angle* instead of setting the location.

### B7. `getEntityById("Zagan")` — case-sensitive ID likely never matches
`data/scripts/world/systems/stardust_Gen.java:292-296`

Entity IDs are conventionally lowercase (`"zagan"`); `getEntityById` is case-sensitive. The
fallback silently degrades to distance-from-(0,0), so this only mis-weights the Monoco
debris placement, but verify the actual ID of the intended system.

### B8. Submarket highlight/tooltip oddities
`data/scripts/campaign/submarkets/stardust_subMarketPlugin.java`

- `getIllegalTransferTextHighlights` (line 295): `if (isIllegalOnSubmarket(member, action))
  return null;` — this suppresses the red highlight exactly when the transfer IS illegal
  (when the "Req:" text is shown), and builds highlights only when it's legal (where the
  inner `!level.isAtWorst(req)` is false and the Highlights come back empty). The condition
  looks inverted; vanilla-style is to return highlights when the transfer is blocked.
- `getTooltipAppendix` (line 84-89): computes `getStoreRep()` then ignores it and returns
  `super` — dead code (or an unfinished VIP tooltip).

### B9. Mire beam: slow effect unimplemented, class orphaned
`data/scripts/weapon_effect/stardust_MireBeamEffect.java:21-22`

`speedRed` (15, doubled on shield hit) is computed and never used — the "mire" slow the
name implies doesn't exist; the plugin only rolls a 25% EMP arc on hull hits. Separately,
**no `.wpn`/csv in `data/` references `stardust_MireBeamEffect`** — the whole class is
currently dead. Either wire it up and implement the slow (e.g. a `maxSpeed`
`modifyMult` via an `AdvanceableListener`, like vanilla `GravitonBeamEffect` does for its
bonus-damage tracking), or delete it.

### B10. Harmonic Resonance system script fully disabled and stateful
`data/shipsystems/scripts/stardust_HarmonicResonanceStats.java:33`

`if (stats.getEntity() instanceof ShipAPI && false)` — the entire apply body is compiled
out, so the system applies nothing (only `unapply`'s `unmodify` runs). No hull currently
uses `stardust_harmonicresonance`, so nothing is broken in-game, but if it's ever mounted:
- `effectedShips` is never cleared in `unapply` — it grows across activations and holds
  hulk/dead ship references for the whole battle.
- All ships with this system share the same modifier `id` on *target* ships, so two carriers
  buffing the same ally will fight over/unmodify each other's flat speed mod.
- Same-owner check buffs all ships of the same side, not "same fleet" as the comment says.

`stardust_StormSurgeStats.java:31` has the same `&& false` pattern for its engine-flame
block (visuals only). If these are intentional disables, a comment (or removing the block)
would prevent them from reading as accidents.

---

## C. Minor / robustness / cleanup

1. **stardust_StormHeraldElectricEffect** — `fader.fadeIn()/fadeOut()` are called but the
   fader is never `advance()`d and its brightness is never applied to the animation:
   the fade logic is inert (frames snap on/off). Also `ship.getSystem().isActive()` would
   NPE on a hull with no system (safe on current hulls, but a null check is one line).
   Frame indices (max 9) verified OK against `numFrames: 10` in both `.wpn` files.

2. **stardust_MissileAugmenterStats** — the SPD/RNG constants are swapped between the
   range and speed `modify` calls (`RangeBonus` gets `SPD_BONUS_MULT`, `MaxSpeedBonus` gets
   `RNG_BONUS_MULT`). All four constants are 10 so nothing is wrong *today*, but the first
   person to tune one of them will change the wrong stat. Status text order matches the
   swapped version too.

3. **stardust_WindBoostStats / stardust_SolarWindBoostStats** — fighters that are inside
   the carrier (returning/refit) aren't in `engine.getShips()` during `unapply`, so their
   stat mods can linger on those instances; low impact since replacement fighters are fresh
   instances. The Solar Wind shared-key max/no-stack design reads correctly.

4. **stardust_FleetStatManager.advance** — `surveyor.advance(amount)` /
   `ruin_marker.advance(amount)` pass a single frame's `amount` on an interval tick;
   currently harmless because neither implementation uses `amount`, but if either ever
   does time-based accumulation this will silently undercount. Passing the interval's
   elapsed time (`timer.getIntervalDuration()`) would be future-proof.

5. **stardust_FleetStatManager** — `timer` is `static`; if a second instance were ever
   added (it's guarded by `hasScript`, so unlikely), they'd share state. `accelBonus` static
   is overwritten per-NPC-fleet during the interval pass; `getBonus()` recomputes for the
   player fleet first so tooltips stay correct — fine, just fragile.

6. **stardust_RuinsSurvey.unmark_explored** — fully-surveyed planets stay in
   `FlaggedPlanetsMap` and get `makeUnimportant` re-called every tick. Harmless, but
   removing them from the map when unmarked would be cleaner.

7. **stardust_DianasWeaponScript:26** — `getAutofirePlugin(weapon)` can return null for a
   weapon the autofire AI isn't managing that frame → potential NPE on `.getTargetShip()`.
   Rare in practice (guarded by `isAutofiring()`), but a null check is cheap.
   `stardust_DianasProjectileScript:153` — `estimateMaxLife` divides by the length of
   (projVel − shipVel); if they're ever equal this is ÷0 → Infinity (benign-ish, inherited
   from the Nicke535 template). Line 257's `tahlan_daemoncore` check is leftover template
   code — harmless (string check), but confusing.

8. **stardust_GoldenTicketStart** — the CR/flagship setup on `tempFleet` only affects the
   fleet-info *display*; the real starting fleet is built from
   `data.addStartingFleetMember` + the post-start script (which sets CR to max). Works, but
   the `setCR(0.7f)` on the display fleet is dead weight.

9. **stardust_PersonalFleetSarvalKaan.spawnFleet** — relies on `canSpawnFleetNow()` having
   null-checked the market; `getPlanetEntity()` would NPE if Stardust Hall's primary entity
   ever weren't a planet. Fine for own-gen content; worth a guard if random-sector /
   Nex-invasion scenarios can hand the market to a station.

10. **stardust_CHM_commission.getBorderColor** — alpha 0 (fully transparent). Assuming
    that's the intent (hide the border), fine; flagging in case a visible teal border was
    expected.

11. **addMarketplace.java** — no `market.setSurveyLevel`/`isPlanetConditionMarketOnly(false)`
    handling; callers do it. Fine, but note the helper adds the market to the economy itself
    (see B5).

---

## D. Verified OK (so you don't have to re-check)

- **Commissioned Crews integration**: `data/config/CommissionBonus/TechpriestCommission.csv`
  matches the mod's merged-CSV convention (`faction_id,hullmod_id`), and the
  display-hullmod + fleet-level sensor bonus split in `stardust_FleetStatManager.
  applyCommissionBonus` is the right pattern (sensor range is indeed a fleet stat).
- **Drive Field Overcharge burn bonus**: `Stats.FLEET_BURN_BONUS` `modifyFlat` mirrors
  vanilla `DriveFieldStabilizer` exactly; stacking with DFS on the same hull yields +2 as
  the description claims.
- **Hullmod ID strings**: all `BLOCKED_HULLMODS` entries and
  `showInRefitScreenModPickerFor` checks match the IDs in `hull_mods.csv` and vanilla
  (`solar_shielding`, `augmentedengines`, `drive_field_stabilizer`).
- **Derelict variant IDs** in `stardust_Gen`: all 15 spot-checked mod variants exist in
  `data/variants/`.
- **API usage**: `ShipSystemAPI.setCooldownRemaining` exists;
  `Misc.setPreliminarySurveyed(market, null, true)` matches the
  `(MarketAPI, TextPanelAPI, boolean)` signature; `Misc.makeImportant/Unimportant(entity,
  reason)` correct.
- **Soft Nexerelin dependency**: the short-circuit `!isNexerelinEnabled ||
  SectorManager...` pattern is safe (class never resolved when Nex absent); LunaLib gated
  behind `HAVE_LUNALIB` the same way.
- **Solar Wind coordination** (shared BUFF_KEY max-level union + cooldown refund) — logic
  holds up under multi-carrier interleaving; unapply correctly defers while another carrier
  is active.
- **stardust_SolarFlareRevealEffect** — clean; fader advanced and applied properly (nice
  contrast to the Storm Herald effect in C1).
- **mod_info.json** — id `stardustventures` consistent with `getMergedSpreadsheetDataForMod`
  and LunaSettings calls; `stardust_settings.json` present with `numShops`/`enableShops`/
  `enableFaction` keys matching `loadSettings`.

---

## Suggested priority

1. **A3** (Storm Surge stat leak) — combat-facing, permanent buff, affects every Storm
   Herald/Storm Bringer battle.
2. **A1** (2.25× supply use) — campaign economy, silently punishing anyone using Overcharge.
3. **A5 / A4** (harmonics drift + NPE path) — long-campaign correctness of the mod's
   signature mechanic.
4. **A7 / A8** (colony gen) — affects every new game's colony placement/staffing.
5. **A2, B1, B2** (description/effect mismatches) — balance & player trust.
6. Everything else as convenient.
