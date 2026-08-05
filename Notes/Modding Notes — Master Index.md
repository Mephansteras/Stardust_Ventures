# Stardust Ventures — Modding Notes Master Index

Central breakdown of the loose `modding notes.txt` grab-bag (`c:\Games\Starsector\modding\modding notes.txt`).
That file is the raw source; **this doc is the organized index** — categorized into plans,
completed work, balance notes, technical references, and credits. Self-contained lore lives in
its own doc, and the Monoco questline has its own plan doc (both linked below).

Related docs:
- [Stardust Ventures Lore](Stardust%20Ventures%20Lore.md) — faction backstory, timeline, characters (source of truth)
- [Monoco Legacy Quest Plan](Monoco%20Legacy%20Quest%20Plan.md) — the Monoco's Legacy questline & faction-off contacts

---

## 1. To Do — Ships (new hulls)

| Ship idea | Notes |
|---|---|
| **Picket ship** | Built-in hullmod that reduces OP cost of point-defense weapons. |
| **Anti-Phase weapon ship** | Ship with built-in anti-phase weapon (depth-charge style). Tie-in with the "delayed EMP ring bomb" weapon idea below. |
| **Fleet-shield cruiser** | Cruiser with a StarFed-style fleet shield. See Sleepyfish's note in §6 (code lives in StarFed's Federation Design + Auxiliary Shield hullmods; messy). |
| **Normandy SR1 frigate** | Frigate with stealth + secure container. Now folded into the **Spy Ship start** plan — see §4. |
| **Ground-invasion Sunbeam Rider** | Loses most cargo/fuel; balance off the Valkyrie. Also an armored combat/secure variant for hauling valuables out of exploration sites. |
| **Hospital ship** | Fleetwide reduction of crew casualties, diminishing returns for multiples. Destroyer-size, high min crew — basically a Nebula with lower max crew. |
| **Pirate Moonlight Walker** | Pirate variant with secure cargo holds. |
| **Capital ships (line)** | Industry capitals: ore smelter, fuel refinery, factory ships. Exploration command capital (hullmod: better survey with additional survey ships in fleet?). Salvage/Repair/Refit ship. |
| **Solar Flare rework** | Give it a B deck + resprite so it earns the Fleet Carrier role. (See [[solar-flare-reveal-effect]] memory for the reveal-effect technique already explored; [[starsector-dp-from-supplies-recover]] for DP costing.) |
| **Warp Diver system** | Current version is just the Omen's. We want something interesting and unique. Need to review other mods E-War ships to see what they do. We want something interesting and hopefully fairly unique.|

## 2. To Do — Weapons

| Weapon idea | Notes |
|---|---|
| **Point-defense missile system** | Maybe use the Persean-style laser missiles. |
| **Fel Longshot & Fel Siege** | Single-shot, long range, maybe high flux but good damage. Balance around the HVD. |
| **Delayed-EMP bomb** | Small normal burst (Frag or HE?) then a slightly delayed big ring of EMP. Mostly because it'd look cool — candidate for the anti-phase weapon. |
| **Plasma Caster Array arcs** | Look at VRI's Monoblade Railgun for arcs between projectiles; could be a fun addition. |
| **Streak Barrage ammo** | Give it 48 ammo = 12 salvos. |

## 3. To Do — Hullmods & fleet systems

> **Difficulty** = technical/conceptual complexity · **Effort** = amount of work. Scales: Low / Med / High / Very High.

| Idea | Difficulty | Effort | Notes |
|---|---|---|---|
| **Neutrino false-reading remover** | High | Med | No clean vanilla hook to suppress neutrino false positives — the false readings come from the detector ability itself. Would need to intercept/override the ability or its rendering. **Feasibility uncertain** — worth a spike before committing. |
| **Accommodation hullmods (Bulk & Luxury)** | High | Very High | Effectively a mini-feature: hullmod + fleet-level presence check (campaign plugin, cf. the HTE drivefield pattern in §8) + bar-mission generation (colonist/refugee) + a colony-growth-tracker hook + new ship variants (Nebula→Bulk, Starline→Luxury) so vanilla isn't touched. Several independent systems that all have to work together. |
| **CR restoration shuttles** | Med | Med | The CR transfer itself is trivial (`repairTracker.setCR(...)`). The work is the UX — an ability or fleet-interaction dialog to pick source→target ship — plus balancing the transfer rate/cost. |

## 4. To Do — Content / questlines / world

> **Difficulty** = technical/conceptual complexity · **Effort** = amount of work. Scales: Low / Med / High / Very High.

| Item | Difficulty | Effort | Notes |
|---|---|---|---|
| **Crisis questline** | High | Very High | The biggest item here. Multi-stage: deliver setup items → defend the settlement from a Deserter invasion fleet → branching world-state outcome (new hostile faction / pirate base if it succeeds) → later step to set up an SDV shop. Realistically wants `BaseHubMission` (**not yet used anywhere in the mod** — first-time framework adoption, same call as the [Monoco plan](Monoco%20Legacy%20Quest%20Plan.md) §Section B). Shares debris/fleet-spawn plumbing with Monoco. |
| **Exploration background** | Low | Low | A **Nexerelin character background** (the pick-a-background step at new-game), *not* a custom start like Golden Ticket. Framework = one row in `data/config/exerelin/character_backgrounds.csv` + a class extending `exerelin.campaign.backgrounds.BaseCharacterBackground`; effect applied in `onNewGameAfterTimePass()`. RAT's `src/assortment_of_things/backgrounds/*.kt` are copy-paste templates. All three sites are plain **breadcrumb markers** (`BreadcrumbIntelV2`) — no reward, no timeout — reusing vanilla picker logic. See the implementation sketch below. Soft-depends on Nex (the faction already does). |
| **Combat chatter** | Low | Med | No integration exists yet, but the Combat Chatter mod is **data-driven** — add a character set (JSON/CSV) and map SDV pilots to it. Almost no new code; the bulk of the effort is *writing* the chatter lines (a lot of them, in voice). |
| **SDV station reps** | Med | Med | Reuses the existing submarket footprint (`openSubMarkets()`). Add a rep person + a Rules.csv interaction menu for production orders / surplus-ship sales / buying. The "let them buy Stabilized Cargo container locations" sub-idea is more novel and unproven — treat that piece as **High** difficulty and scope it separately. |
| **Danlia → exploration contact** | Med | Med | Retag Danlia from a bounty-giving *military* contact to an *exploration* one (scan derelict/station, survey planet). **Not a drop-in reuse of old vanilla code** — see the sketch below. Keep her buy/sell-ship options (those come from the submarket + Rules.csv, not the contact tag). First-time `BaseHubMission` use for the mod (same framework flagged for the Crisis/Monoco plans). |
| **Ravenna buys colony items → redistributes** | Med | Med | Player sells a colony item (nanoforge, synchrotron, etc.) to Ravenna **tax-free**; code finds a market that can use it (SDV colonies first, then other factions) and installs it there, so exploration loot ends up where it's useful. Lore hook: SDV as an explorers' hub. **Strong vanilla reuse** — the per-market install is a verbatim copy of the `CoreScript` sell-installs-item loop; only the cross-sector market *search* is new. See the sketch below. |
| **Spy Ship start + Mirkwood contact** | Med | High | New custom start, sibling to Golden Ticket (see [Golden Ticket Java](../Stardust%20Ventures/jars/src/data/scripts/campaign/customstart/stardust_GoldenTicketStart.java) for the pattern: custom ship, starting gear, now also routes into Nex background selection). **Initial notes (2026-08-02):** (1) grants a new Spy Frigate — Normandy SR1-inspired, built for stealth rather than combat, meant to make the sensor-satellite / secret-drop-off style missions actually approachable (most fleets are too loud to attempt them). Naturally very low sensor profile, near-invisible unless in full/sustained burn. **Feasibility confirmed (vanilla reuse):** `MutableShipStatsAPI.getSensorProfile()` is a standard mutable stat — a low base value via the hull/variant does most of the work, and vanilla already has a burn-triggered sensor-profile spike concept (`Stats.SENSOR_BURST_BURN_PENALTY_MULT`), so "quiet unless burning hard" may need zero custom code, just tuning; a hullmod is the fallback only if the built-in burn penalty doesn't behave as wanted. (2) needs the frigate hull/sprite/variant designed from scratch (no existing SDV hull to reuse — unlike Golden Ticket's Storm Seeker). (3) pairs with a new **contact, codename Mirkwood**, **unique to this start** (not available from other starts/backgrounds), who offers subterfuge/stealth-flavored missions — likely wants `BaseHubMission` (same framework gap flagged for Crisis/Monoco/Danlia) or a person + Rules.csv menu if the missions are simpler one-offs. |

### Danlia exploration contact — implementation sketch (feasibility check)

**The one-line part is real but not sufficient.** Danlia's mission type is driven by a single tag in
[`stardust_InitialColonies.kt`](../Stardust%20Ventures/jars/src/data/scripts/world/systems/stardust_InitialColonies.kt) —
`stardust_danlia.addTag(Tags.CONTACT_MILITARY)`. Swapping it to `Tags.CONTACT_SCIENCE` ("science") stops the
bounty missions… but leaves her with **nothing to offer**, because:

**Why the "old vanilla contact" hope doesn't pan out.** The scan-derelict / survey-planet missions in *current*
vanilla (`AnalyzeEntityMissionIntel`, `SurveyPlanetMissionIntel`) are **generic mission-board intels** — they extend
`BaseMissionIntel` and are spawned sector-wide by `GenericMissionManager` (via `AnalyzeEntityIntelCreator` /
`SurveyPlanetIntelCreator`), *not* by any contact. They are **not** `BaseHubMission`s, so they can't be attached to a
person via a `person_missions.csv` row. And the `"science"` contact tag, though defined
(`contact_tag_data.json`, `Tags.CONTACT_SCIENCE`), is **vestigial**: no row in vanilla `data/campaign/person_missions.csv`
uses it (only `military` / `trade` / `underworld` have contact missions). So there is no existing science-contact
code to just point Danlia at.

**Actual work.** Author 2–3 `BaseHubMission` contact-mission classes that reproduce the objectives:
- *Scan a derelict / station* (AnalyzeEntity-style) and *survey a planet* (SurveyPlanet-style); optionally a
  *retrieve-from-derelict* variant for variety.
- `BaseHubMission` already provides the target-picking / `spawnDerelict*` / `setEntityMissionRef` / staged-reward
  plumbing; copy the *behavior* (target filters, reward/timer, ambush-fleet options) from the vanilla
  `AnalyzeEntityMissionIntel` / `SurveyPlanetMissionIntel` and `AnalyzeEntityIntelCreator.initPicker()` (the same
  picker referenced in the exploration-background sketch above).
- Register them via a mod `data/campaign/person_missions.csv`. **Scope them to Danlia via the `person id` column**
  (= `stardust_danlia`) rather than a shared `science` tag, so we don't accidentally arm every other faction's
  science contacts with SDV missions.
- Then flip her tag to `Tags.CONTACT_SCIENCE`.

**Net:** conceptually simple and well-scaffolded, but it's genuine new-mission authoring (first `BaseHubMission`
use), not a config toggle. **Difficulty Med · Effort Med.**

### Ravenna buys colony items → redistributes — implementation sketch (strong vanilla reuse)

**Goal.** A Rules.csv option on Ravenna, shown only when the player carries a colony item, to sell it to her
**tax-free** (the incentive). On accept, code finds a market whose industry can use that item (SDV colonies
prioritized, then other factions) and installs it there — the same end result as the player selling it at a
market that happens to need it. Lore: SDV positions itself as the hub that gets exploration loot where it belongs. Note: Normally you can't talk to Ravenna if you don't have good enough rep. A Colony item should bypass that, since it's a high-value item worth her time.

**The install itself is already written in vanilla — copy it.** Colony items are tagged `colony_item` in
`data/campaign/special_items.csv`, and each lists its target industries in the `plugin params` column
(`corrupted_nanoforge` → `heavyindustry, orbitalworks`; `catalytic_core` → `refining`; `synchrotron` → `fuelprod`;
etc.). `CoreScript` (`...impl.campaign.CoreScript`, ~lines 299–314) is the exact "install a special item into a
market's industries, handling upgrades" routine the game runs when you sell one at a market:
```java
InstallableItemEffect effect = ItemEffectsRepo.ITEM_EFFECTS.get(data.getId());
for (Industry ind : market.getIndustries()) {
    if (ind.wantsToUseSpecialItem(data)) {                 // industry wants it & it's an improvement
        List<String> unmet = effect.getUnmetRequirements(ind);  // planet eligibility (habitable / gas giant / …)
        if (unmet != null && !unmet.isEmpty()) continue;
        if (ind.getSpecialItem() != null)                  // upgrade → old item goes back to cargo
            cargo.addItems(CargoItemType.SPECIAL, ind.getSpecialItem(), 1);
        ind.setSpecialItem(data);                          // <-- the actual install
        ...
    }
}
```
`wantsToUseSpecialItem` + `getUnmetRequirements` already encode *which* industries accept an item and whether the
planet qualifies — **no per-item hardcoding.**

**The only genuinely new code is the market search** (vanilla only ever checks the one market you docked at):
iterate `Global.getSector().getEconomy().getMarketsCopy()`, **SDV-owned first, then the rest**, and apply the loop
above to the first market that accepts the item. Skip player-owned, and probably hostile/pirate/Pather/deciv
markets (see decisions).

**Rules.csv side (standard patterns):**
- A custom `BaseCommandPlugin` rules command that scans `playerFleet.getCargo()` for `colony_item`-tagged specials
  → enables/shows the Ravenna option and lists the items (reuse the existing Danlia/Ravenna Rules.csv block style).
- On accept: remove the item from player cargo, pay credits **with no market tax**, run the search+install, and
  report *which colony received it* (nice flavor, fully allowed via script even on an NPC market).

**Decisions to lock before building:**
- **Price.** Tax-free is the hook — pay the item's base price (`special_items.csv` `base price`), or a premium? (Lean: base price, no tax.)
- **No suitable market found.** v1 = Ravenna politely declines and the player keeps the item (search runs *before* the sale confirms). A "she stockpiles it and places it later" queue is nicer but is real extra state — defer.
- **Search scope.** SDV first, then other factions (per request). Exclude hostiles (to player *or* to SDV) and pirates/Pathers? (Lean: yes, exclude — on-theme and avoids arming enemies.)
- **Multiple colony items in cargo.** Pick-one dialog list vs. one at a time.

**Net:** the hard part (install + eligibility) is vanilla; the new work is a market-search loop, one rules command,
and the dialog/credits flow. Mod-added markets are included automatically (on-theme). **Difficulty Med · Effort Med.**

### Exploration background — implementation sketch (vanilla reuse)

**Design (locked):** all three sites are plain **breadcrumb markers** — no reward, no timeout, no accept step.
Just intel that guides the player out to explore, and **obfuscated on purpose** ("an unidentified blueprint,"
"a derelict warship") so the actual item/ship is only revealed on arrival. Applied from the background's
`onNewGameAfterTimePass()`. Vanilla API source lives in `starsector-core/starfarer.api.zip` →
`com/fs/starfarer/api/impl/campaign/...`.

**The marker: `BreadcrumbIntelV2`** (`...intel.misc.BreadcrumbIntelV2`) is exactly this — no custom intel class needed.
- `new BreadcrumbIntelV2(targetEntity)`, then `setTitle(...)` / `setText(...)` for fully custom, obfuscated
  wording; register via the intel manager. Reuse the same class for all three markers (vary title/text/target).
- It's a passive `FleetLogIntel`: **no reward, no duration, no accept**. `setRemoveTrigger(target)` auto-clears
  it once the player recovers/salvages the target. Tagged `INTEL_EXPLORATION`, has a player delete button. Map
  marker points at the target's system (or the entity itself via `setShowSpecificEntity(true)`).

**Weapon-blueprint site.** Pick a random *unknown, rare* BP by copying `BlueprintIntel.pickItem()` (weapon path:
iterate weapon specs, keep `Items.TAG_RARE_BP`, skip `NO_DROP` and already-known) — this keeps it a genuine
"unknown blueprint" without hard-coding one. Plant it into an undiscovered `Tags.SALVAGEABLE` entity via the
special-item-drop / `BaseSalvageSpecial.addExtraSalvage(...)` call `BlueprintIntel` uses, then point a
`BreadcrumbIntelV2` at that entity. BP identity is revealed only on salvage.
- **Decision (locked):** roll from the full vanilla rare-BP pool, **not** SDV-only. The background is SDV-flavored
  (an exploration-focused shipyard offers it), but the reward can be anything — same as vanilla BP finds.

**Two cruiser+ derelict ships.** No planting — reuse *existing* derelict ships. Borrow the target-scan loop from
`AnalyzeEntityIntelCreator.initPicker()` (walk `getStarSystems()`, collect `Tags.SALVAGEABLE`, skip
`EXPIRES`/claimed/`NOT_RANDOM_MISSION_TARGET`/weapon-cache/far-orbit/`THEME_HIDDEN`) and add a **cruiser+
derelict-ship filter** (keep only derelict ships; read the stored variant's `hullSize >= CRUISER` — see
`DerelictShipEntityPlugin`). Pick 2, point a `BreadcrumbIntelV2` at each. They stay recoverable through normal salvage.
- **Worst case** (few/no suitable derelicts near the start — unlikely in a fresh sector): spawn a couple via the
  existing `stardust_Gen.java` debris methods, then point the same markers at them.

**Not using the reward missions.** `AnalyzeEntityMissionIntel` (the faction "scan derelict" bounty) and the full
`BlueprintIntel` mission both carry a credit reward, a 120-day timer, named targets, and scavenger/Pather ambush
fleets — all deliberately dropped here. We reuse only their *picking* logic and render with `BreadcrumbIntelV2`.

**Two separate vanilla BP-location sources (reference).** These are *different* code paths — don't conflate them:
- **Flashy Individual** = the `sitm` bar event = `BlueprintIntel` (`...missions.BlueprintIntel`, a
  `HubMissionWithBarEvent`). The flashily-dressed pirate "salvor" who buys a round and sells you a treasure map;
  picks a rare fighter/weapon/ship BP, plants it, breadcrumbs the location. All `$sitm_*` rules vars are this class.
- **Historian** = `WeaponBlueprintOffer` / `BaseHistorianOfferWithLocation` (`...intel.bar.events.historian`) —
  the recurring historian contact. Separate system.
We need neither wrapper — just `BlueprintIntel.pickItem()` + its plant call.

**Net:** no new intel class; the only new code is the background class, two small picker/filters (BP + cruiser+
derelict), the BP plant, and three `BreadcrumbIntelV2` markers. **Difficulty Low · Effort Low.**

## 5. To Do — Balance & bug checks

| Item | Notes |
|---|---|
| **Proton gun** | Revisit damage & flux — a bit too flux-efficient right now. |
| **Cloudburst missiles** | Reworked (DONE) but may still want value tweaks. |
| **Initial colonization code** | Wide Horizons has a Dark System that can apparently be colonized. Prevent if possible. |
| **Shop placement info in OP** | Put the *system* info in the OP forum post, not just planet names. |

---

## 6. Completed (from the To Do list)

- StardustCore: −10% flux and venting — **DONE**
- Flux/venting rebalance — **DONE**
- Hullmod that marks unsurveyed planets with ruins — **DONE**
- Faction (3 systems: Talia core HQ + 2 rim waystations) — **DONE** (see [Lore](Stardust%20Ventures%20Lore.md) for the system layout intent)
- Description for fighter weapons — **DONE**
- Storm Bringer system — Thunder Clap (rush-forward AOE / gravitic ripple) — **DONE**
- Storm Bringer hullmod (−10% weapon OP, +25% durability, −10% recoil) — **DONE**
- Fix streak/stream typo in ids — **DONE**
- Collapse Diana's weapons into one type per size (smart munition: +hard flux on shield, +armor dmg on armor, AOE frag on hull; actual tracking projectiles) — **DONE**
- Artemis Dart / Arrow / Javelin smart guided ballistic system (Kinetic/HE/Frag; high cost, low flux & fire rate) — **DONE** (shipped as **Diana's weapon line**)
- Upgrade Celestial Guide hazard reduction (navigation no longer does it; unique non-stacking upgrade paths) — **DONE**
- Cloudburst missile rework — **DONE** (maybe value tweaks, see §5)
- Debris field in a random red/white dwarf system (pirate DD + frigate wreck, sunbeam/stargazer/storm-seeker wreck, horizon/moonlight/ion-skimmer wreck) — **DONE**
- Diana's Dart description "Arrow"→"Dart" typo fix — **DONE**

---

## 7. Ship fit notes (loadout suggestions)

- **Storm Bringer(?):** Storm Needler + Heavy Blaster + Sabots + Unstable Injector.
- **(Mid-size fit):** Gravitron + Mk.9 + 2× Harpoon + 4× Vulcan — leaves enough OP for ITU + max vents + fit-to-fleet.

---

## 8. Technical references (from other modders — reusable code/API)

- **Fighter jitter color (ship system glow).** Fighters glow on attack runs via the ship system's jitter color. To recolor (vanilla is red):
  ```java
  public static final Color JITTER_UNDER_COLOR = new Color(255,50,0,125);
  public static final Color JITTER_COLOR       = new Color(255,50,0,75);
  ```
  *(via Unit9461)*
- **Campaign-layer fleet acceleration buff (HTE's Gloom).** Hullmods can't modify fleet stats directly. Use a campaign plugin that checks whether the fleet contains a ship with the hullmod, then:
  ```java
  fleet.getStats().getAccelerationMult().modifyMult("drg_drivefield", 1f + accelBonus, "Drive Field Compressor");
  ```
  Reference: High Tech Expansion `src/plugins/drgFleetStatManager`. *(via BadDragn)*
- **Custom UI panels (pitfalls).** `CustomPanelAPI.createUIElement` gives a `TooltipMakerAPI` for vanilla/custom elements. `TooltipMakerAPI`s must be added to a panel via `CustomPanelAPI.addCustom` (creating one doesn't add it). If a TooltipMaker has a scroller, call `addCustom` **after** all its elements are added. UI-scaling already scales panel/element size — use fixed numbers for spacing/size, no manual adjusting. *(via Lukas)*
- **StarFed fleet-shield code.** Free to reuse but messy, split across StarFed's *Federation Design* hullmod and *Auxiliary Shield* hullmod. *(via Sleepyfish)* — relevant to the fleet-shield cruiser in §1.
- **Approlight repair references.** A-L Repair Bay increases fleet CR recovery. An Academy-class w/ firelink drones boosts out-of-combat repair speed + fields repair drones in combat. GMDA firefighter ship does out-of-combat repair increase. Relevant to the Salvage/Repair capital plan in §1. *(via lovhes, mrmagolor)*
- **Navigation / terrain hazards (.97, from Alex).** `NAVIGATION_PENALTY_MULT` no longer affects the *chance* of asteroid collisions or storm strikes — it affects the *effect* of asteroid impacts (penalty 0 = no impacts at all). For hyperspace storms it does nothing (may never have). To change behavior you'd have to modify the terrain plugins — fairly complex.
- **Ship animation help offered** by *dalton* — can teach or do animations for ships that need it.

---

## 9. Contributors & credits

**Current contributor list (in-mod credits):**
- Quacken — custom portraits
- Tecrys — Midline ship version assistance
- Lylhm — Sound Effects (pending)
- Nissa / Lylhm — help with typos
- Credit to Kissa Mies for the use of some Lost_Sector source code

**License:** Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International
(https://creativecommons.org/licenses/by-nc-sa/4.0/) — read License.txt.

**Scripting-help credits** (ruddygreat, Wisp, Lukas04, PureTilt, Vanilla) — **added** (now on the web page).

---

## 10. Suggestions received (from the community)

- **Thrasher-class destroyer** and **Slasher-class frigate** (EVE-inspired). If added, make them less energy-focused — they mainly used projectile weapons in EVE, so hybrid mounts would fit.
- Diana's weapons were added to the Nex mining-strength table and given mining strength (logistic ships too). *(reporter's note)*
- **Most common player request: more quests and other reasons to leave the core worlds.** General design direction, not a single item — expect more quests/bar events built around pulling the player out to explore going forward (the Exploration background, the Candle in the Dark quest §12, and the Danlia/Ravenna exploration-contact ideas in §4 are already steps in that direction).

---

## 11. Shops / faction placement

- SDV shops should spawn in **Zagan (Ilm)**, **Arcadia (Agreus)**, and **Eos Exodus (Baetis)**.
- Document the *system* info in the OP forum post, not just planet names (also in §5).
- (Faction-off submarket selection already handled by `openSubMarkets()` — see the [Monoco plan](Monoco%20Legacy%20Quest%20Plan.md) §Feature 1.)

---

## 12. Quest - A Candle in the Dark

- Main idea: A noble family had a colony out in the rim before the collapse. When things went bad, most people were evacuated to the core but not everyone. During the 1st AI war the system was overrun with AI Ships. Fully cut off, the colony decivilized.

Now, the last remaining member of that family wants to reclaim their ancestral home. They have lost what wealth and position the family used to have, and see this as their last chance at redemption. They use their remaining wealth to acquire a Solar Flare (named The Last Light - Maybe make it unique, give it a custom paint job and system?). The find various allies, old family friends, the decendents of some of those who fled the collapse, rufugees from Maiarth, etc. But they are unsure if this ragtag fleet can liberate the system, so they want to enlist the player's assistance. They offer their flagship as payment if the mission is a success. 

- Quest chain - How does this start? What intermediate steps are involved? Probably a bar event. Independant or League market, most likely.
  Possible steps - Scouting the system, Gathering Allies, Interference (Will this new colony be independant? League? Hegemony? Other powers want to be involved.) Then the final mission to the target system and the battle against the AI ships.
  Maybe have Danlia involved with the first step around scouting, it's her purvue and a fitting role for SDV. Which means maybe the start depends on the set-up. If Talia exists and Stardust Hall is in SDV hands, then the player can get this quest via Danlia as a contact. If only the shops exist, maybe wherever she is there as a contact. If faction and shops are turned off, then maybe she just shows up on an Independant planet and it's a bar event.
  Note - we'll need to make sure that the player's fleet is strong enough to start this chain. We should check how vanilla quests determine this.
  We don't want to dictate what the player does here. They may play it streight and help, they may try to give one of the factions leverage over the new colony, they may betray the quest giver and fight them for the system once the AI threat is over. Or they could clear out the AI on their own and just plop a colony down. We'll want to handle any of those options. 
  Main reward is the ship, if the player goes along fully. If they betray, they get a nice system. If they help a Faction...what then? Credits and rep, probably.

  System: The main planet should be a habitable terran, should have decent ruins on it, maybe some nice special feature. Decivilized population, as well. Although if the player helps the heir, the planet will lose the decivilized aspect (and gain a free population level?). The system should be otherwise good but not amazing. We're not trying to build the perfect player system here, we just want it to be good enough to be tempting. Could allow for some randomness just to keep things interesting between runs. It should also be placed semi-randomly. Maybe we can have the game find a suitable constellation in a reasonable band away from the core worlds and put it there? We'll need to look into those options. 

  **Placement tech (checked against vanilla source, `StarSystemGenerator`/`Constellation`/`ConstellationGen`):** vanilla constellations aren't a fixed list — they're a `Constellation` object holding a `List<StarSystemAPI>`, and each `StarSystemAPI` just has a `getConstellation()`/`setConstellation()` back-reference. There's no "slot count" limit, so dropping a hand-built system into an existing constellation is legitimate, not a hack:
  1. Build the system normally (`Global.getSector().createStarSystem(name)` + hand-placed planets/ruins/decivilized pop, same as any custom quest system).
  2. Pick a target constellation by walking `Global.getSector().getStarSystems()`, calling `.getConstellation()` on a known vanilla system out in the rim, and sorting candidates by distance from a `sortFrom` point (core-worlds center) — this is exactly the pattern vanilla's own theme generators use (`getSortedAvailableConstellations()` in `RuinsThemeGenerator`/`DerelictThemeGenerator`/`RemnantThemeGenerator`, sorted *descending* by distance so "far from sortFrom" pops to the top). Gives us the "reasonable band away from the core worlds" behavior almost for free.
  3. Add the system to it and link it back: `constellation.getSystems().add(newSystem); newSystem.setConstellation(constellation);`
  4. Position it near that constellation's other systems — e.g. place it at `constellation.getLocation()` (centroid of existing member systems) plus a random offset respecting `StarSystemGenerator.MIN_STAR_DIST`/`MAX_STAR_DIST` from the nearest neighbor, so it doesn't overlap. Don't need to run the full spring-layout sim (`ConstellationGen.doConstellationLayout`) for one extra system — that's for laying out a whole constellation from scratch.
  5. Optional polish: `NebulaEditor.clearArc(...)` around the new system's location/hyperspace radius if the constellation is a nebula type, matching what `StarSystemGenerator.generate()` does for normal procgen systems, so it doesn't look like it's sitting in un-cleared fog.
  - Full trace of the vanilla flow (for whoever revisits this): sector-level `SectorProcGen.generate()` grid-places ~100 constellations → `StarSystemGenerator.generate()` rolls a star count (`Math.round(getNormalRandom(1,7))`) and builds that many systems → `ConstellationGen.doConstellationLayout()` spring-simulates their positions into a cluster → systems get `setConstellation(c)`'d onto the new `Constellation`. Full source: `com/fs/starfarer/api/impl/campaign/procgen/{StarSystemGenerator,Constellation,ConstellationGen}.java` in the `vanilla-api` orecart reference corpus.

---

## Notes on this index
- Items are copied/summarized from `modding notes.txt`; the raw file remains the origin. As things get built,
  move them from a To-Do section into §6 Completed rather than deleting.
- The Monoco questline block and the Lore/Timeline/Characters block were extracted into their own docs
  (linked at top) since each is large and self-contained.
