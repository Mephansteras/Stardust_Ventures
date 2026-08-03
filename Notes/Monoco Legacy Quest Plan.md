# Monoco's Legacy — Questline & Faction-Off Contacts Plan

Planning doc. Nothing here is built yet. Two related features:

1. **Faction-off SDV presence** — let the three SDV contacts appear in independent
   space when the SDV faction is disabled. Tangential to the quest, but it also
   provides the quest's alternate entry point, so the two features share work.
2. **Monoco's Legacy questline** — a multi-stage salvage quest chasing the fate of
   the original Monoco Stormbringer.

---

## Original quest notes (source of truth for intent)

> Monoco's Legacy questline (Should/Can this show up without the Faction? If so, figure out how/where)
> - Talk with Sarval with welcoming or greater rep with SDV
>   - Talk with him about the Monoco Stormbringer and what happened to the original
>   - This spawns a debris field in the Talia system with a stripped hulk that you scan for data on the pirates
>   - Scanning it spawns a debris field in a nearby, unvisited system, with some SDV and pirate ships. A ship there needs to be scanned.
>     (coordinates given to the fleet showing where to run, but this one was crippled?)
>   - Scanning that second ship spawns another debris field in the closest unvisited medium threat beacon. High if no unvisited medium. If none to both, then spawn in the closest medium anyway.
>     - That field has the Monoco, some other SDV ships, and some remnant ships.
>   - If you return to Sarval with the ship in your fleet he'll offer to buy it for 1.5x the market rate, or you can keep it as legitimate salvage and he'll wish you good use with her.

---

## Current state of the pieces (what already exists)

| Piece | Where | State |
|---|---|---|
| **Sarval Kaan** person (`stardust_sarval`) | `stardust_InitialColonies.kt:277-299` | Created, added to Important People only. Not in any comm directory. Reachable only by hailing his roaming fleet. |
| **Sarval's personal fleet** (flagship = the Monoco, "SDV Tiger Lord") | `stardust_PersonalFleetSarvalKaan.java` | Patrols the Stardust Hall system. Where you'd talk to him (faction on). |
| **Debris field #2** — SDV + pirate wrecks | `generateDebrisIndy()` in `stardust_Gen.java:125` | Written. Targets nearest dwarf system to core. |
| **Debris field #3** — two fields; second holds the **Monoco Stormbringer** (`stardust_stormbringer_m_lancer`, BATTERED, recoverable) + SDV + Remnant wrecks | `generateDebrisMonoco()` in `stardust_Gen.java:257` | Written. Targets closest **medium**-beacon system to Talia (Zagan/near-core fallback exists). |
| Talia system, Stardust Hall market | faction gen | Exist only when faction is enabled. |
| Rules.csv contact templates (Danlia, Ravenna) | `data/campaign/Rules.csv` | Good pattern to copy for Sarval / add-as-contact flows. |
| Proximity-survey everyframe scripts | `stardust_RuinsSurvey.java`, `stardust_PartialSurvey.java` | Scan *planets for ruins* — NOT derelict ships. Reference only. |

### What's missing / wrong for a questline
1. **Debris methods fire unconditionally at game load** (`stardust_ModPlugin.kt:62-70`) — both fields spawn once per save regardless of quest progress. Must be gated behind stages and spawned on demand.
2. **No step-1 Talia stripped hulk** — no `generateDebrisTaliaHulk()` yet.
3. **No scan-detection wiring** — nothing ties "scan the ship" → "spawn next field."
4. **No Sarval conversations** in Rules.csv.
5. **No turn-in logic** (detect Monoco in fleet, offer 1.5× buy vs keep).
6. **No quest state tracking / intel.**
7. **Field #3 targeting incomplete** vs notes — only does *medium* beacon near Talia; notes want *closest unvisited medium → high fallback → closest medium anyway*.

---

## Decisions made (locked unless we revisit)

- **Faction-off availability:** YES — quest and contacts available when faction is disabled, via alternate entry. (SDV reads as a corporation/venture, not a nation, so operating out of independent space fits.)
- **Scan mechanic:** vanilla interaction. Interacting with a specific flagged ship in the debris field triggers the next step (no proximity auto-scan).
- **Contact placement (faction off):** HQ + frontier satellite.
- **Discovery (faction off):** Mixed — Ravenna in HQ comm directory; Sarval & Danlia via bar events; Sarval's bar event doubles as the quest's faction-off entry hook.
- **Contacts don't all need pre-placing:** only Ravenna is deterministically placed. Sarval & Danlia spawn via bar events and register as contacts where met (Sarval at HQ/core-ish indy, Danlia gated to frontier indy).

### Still open
- **Quest framework:** Section A (lightweight) vs Section B (BaseHubMission). Leaning: build **A** first for a playable version; treat **B** as a possible later refactor. Debris-gen + rules.csv work is shared either way.
- **Narrative:** exact Sarval dialog wording; the "coordinates given… but this one was crippled?" line (read as flavor for the stage 2→3 intel — the second ship's nav log points to where survivors fled; the Monoco was the crippled one). Confirm wording.
- **HQ market selection edge cases:** Nexerelin random mode, no-indy-markets fallback.

---

## Feature 1 — Faction-off SDV presence

### The anchor: reuse the existing SDV footprint
`openSubMarkets()` (`stardust_ModPlugin.kt:120`) already picks independent markets for SDV submarkets (`ilm → agreus → baetis`, else biggest indy, minus the Kassadar/Galatia blacklist). Make the **primary SDV-submarket market double as the corporate HQ** ("Stardust Ventures Liaison Office"): shop + office + Ravenna in one coherent footprint. Refactor the "primary SDV market" pick out of `openSubMarkets()` so both share one selection.

### Contact placement & discovery
| NPC | Role | Placement | Discovery |
|---|---|---|---|
| **Ravenna Silverlight** | Corporate leader, `CONTACT_TRADE`, VERY_HIGH importance | HQ (deterministic) | HQ comm directory |
| **Sarval Kaan** | Combat fleet commander, quest-giver | Not pre-placed | Bar event at HQ / core-ish indy — **also the quest's faction-off entry** |
| **Danlia Star Seeker** | Star Seeker Initiative (exploration hiring), cautious spacer | Not pre-placed | Bar event gated to frontier indy markets |

### Implementation touchpoints
- New `initContactsIndependent()` mirroring `stardust_InitialColonies` (people creation) but placing at the HQ indy market. Called from `ModPlugin` when `GEN_FACTION` is false; guarded by a spawned-once persistent flag so it back-fills existing saves.
- Refactor primary-SDV-market selection to shared helper.
- Existing Danlia/Ravenna "add as contact" rules key on `$id`, not faction ownership — should work at an indy market with a minor condition review.
- Bar-event class(es) for Sarval & Danlia (Sarval's doubles as quest faction-off entry).

---

## Feature 2 — Monoco's Legacy questline

### Scan mechanism (vanilla interaction)
When a debris field spawns, tag **one specific entity** with an entity-memory flag
(e.g. `$stardust_monocoScan1 = true`) and `Misc.makeImportant(...)` for a marker.
A Rules.csv rule keyed on `OpenInteractionDialog` with that flag as a condition
injects an **"Access the ship's data core"** option. Selecting it advances the stage,
spawns the next field, and updates intel. Same entity-memory pattern vanilla uses
for scripted derelicts; keeps everything in Rules.csv.

### Stage flow
| Stage | Trigger | Effect |
|---|---|---|
| **1 – Start** | Hail Sarval (rep ≥ WELCOMING) / Sarval bar event; ask about the Monoco | Spawn Talia stripped hulk (`generateDebrisTaliaHulk()`), flag it as scan target, intel: "Investigate the wreck in Talia" |
| **2 – Scan Talia hulk** | Interact → "Access data core" | Spawn `generateDebrisIndy()` (SDV+pirate) in a **nearby unvisited** system, flag its target ship, intel w/ coordinates |
| **3 – Scan ship #2** | Interact → "Access data core" | Spawn `generateDebrisMonoco()` in **closest unvisited medium → high fallback → closest medium** beacon system, intel: "The Monoco was last seen here" |
| **4 – Recover the Monoco** | Salvage `stardust_stormbringer_m_lancer` (already recoverable) | Intel: "Return to Sarval" (passive; recovery detection is optional polish) |
| **5 – Turn in** | Hail Sarval / contact **with Monoco in fleet** | Branch: **sell at 1.5× market** (removes ship + grants credits) **or keep as salvage**; quest complete |

- Two entry points (Sarval hail vs bar event) set the **same stage flag**; stages 2–5 are entry-agnostic.
- Faction-off Talia substitute: reuse the Zagan/near-core fallback already in `generateDebrisMonoco` (`stardust_Gen.java:287-296`).
- **Stage-4 note:** turn-in only needs a "does player fleet contain the Monoco hull?" check when hailing, so recovery detection isn't strictly required.

---

## Section A — Lightweight implementation (matches current mod style)

**State:** single persistent int `$stardust_monocoQuest` (0–5).

**Files / work:**
- `stardust_Gen.java`: add `generateDebrisTaliaHulk()`; add unvisited-system preference to `generateDebrisIndy`; add high-beacon fallback + unvisited preference to `generateDebrisMonoco`; in each, set the scan-target entity's mem flag + `makeImportant`.
- `stardust_ModPlugin.kt`: remove the unconditional debris spawns (`:62-70`); nothing spawns until the quest starts; register faction-off contact init.
- `Rules.csv`: Sarval start convo (+ indie-contact/bar-event start for faction-off), scan-interaction rules (one per stage, keyed on entity mem flag), turn-in convo with buy/keep branch.
- `Commands.csv` + 3 command-plugin classes:
  - `stardust_AdvanceMonocoQuest` — spawn next field, set stage, add/update intel.
  - `stardust_PlayerHasMonoco` — set mem flag if `stardust_stormbringer_m_lancer` in player fleet (gates turn-in option).
  - `stardust_SellMonoco` — compute 1.5× base value, remove member, grant credits.
- Bar-event class(es) for faction-off entry / contacts.
- Simple `MessageIntel`/`BaseIntelPlugin` quest log (reuse the pattern in `stardust_RuinsSurvey`).

**Effort:** low-moderate. Reuses everything. Intel is basic (message-style, no stage UI).

---

## Section B — Vanilla `BaseHubMission` implementation

**State:** a `stardust_MonocoLegacy extends HubMissionWithBarEvent` (or `BaseHubMission`) owns stages, markers, and a proper `IntelPlugin` (polished quest panel, objectives, map markers with distance).

**Files / work:**
- `stardust_MonocoLegacy.java`: stages `START → SCAN_1 → SCAN_2 → RECOVER → TURN_IN → COMPLETED`; `beginStageTrigger` + entity/fleet spawns; framework handles `makeImportant`; scan step via interaction/entity-scan triggers.
- `BarEventCreator` (`stardust_MonocoBarEvent`) — natural fit for the faction-off rumor AND the "meet Sarval" hook (framework has first-class bar-event support).
- Keep debris-gen methods in `stardust_Gen.java` (called from stage triggers) or port into the mission.
- `Rules.csv` shrinks to mostly Sarval/contact dialog nodes; mission drives spawning + intel instead of command plugins.

**Effort:** higher — adopt/learn the HubMission API, restructure spawns to be mission-driven. **Payoff:** built-in intel UI, map markers, automatic cleanup/abandonment, save-compat handling; the scan→spawn→turn-in wiring comes mostly for free instead of hand-rolled command plugins. Amortizes if more questlines follow.

---

## Recommendation
Build **Section A** for a first playable version; treat **Section B** as a possible
later refactor. The debris-gen and Rules.csv work is shared, so A isn't wasted if we
later move to B. Feature 1 (faction-off contacts) is worth doing regardless and unblocks
the faction-off quest entry.

---

## Open questions log
- [ ] Commit to framework A or B (or A-now / B-later)?
- [ ] Exact Sarval quest dialog wording; resolve the "crippled coordinates" line.
- [ ] HQ market selection edge cases (Nexerelin random mode, no indy markets).
- [ ] Does the frontier-satellite gating for Danlia need a hard-coded market, or is a bar-event condition enough? (Leaning: condition only.)
