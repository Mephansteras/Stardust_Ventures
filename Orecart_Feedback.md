# Orecart Feedback — Stardust Ventures session, 2026-07-03

Dogfooding notes from a real working session: two feasibility investigations (Danlia → exploration
contact; Ravenna buys/redistributes colony items) followed by a tooling task (index the Starsector
vanilla API + Nexerelin into Orecart Code). Covers **both** Orecart Memory (`mcp__orecart__*`) and
Orecart Code (`mcp__orecart-code__*`).

Bottom line up front: **Orecart Memory's passive index did the orientation work well; its active
`session_context` call misfired on a project-id mismatch. Orecart Code did essentially nothing for the
actual tasks — because the code I needed (the game API) lived outside the one repo it indexes — but once
I reverse-engineered how to point it at external corpora, it worked extremely well and is now set up to
pay off going forward.**

---

## 1. Orecart Memory

### What worked
- **The passive auto-memory index (`MEMORY.md` injected into context) was the workhorse.** Orientation
  for this session — the dual-install/sync setup, where the Notes planning docs live, the DP-costing
  convention, the Nex-background how-to — all came from the injected index at turn zero, *before* I
  called any tool. This is the highest-value, lowest-effort surface. It just works and I used it
  constantly without thinking about it.
- **Write-through is fast and reliable.** `orecart_index` after each memory write ran in ~0.2–0.3s and
  correctly picked up new/edited files (stardust went 5→6 files as I added the vanilla-API note). No
  friction, did exactly what the global instruction says.
- **`include_content=true` on `session_context`** let me read memory bodies inline without extra Read
  calls — good design.

### What misfired (concrete bug-ish finding)
- **`session_context` returned an EMPTY `project_specific` bucket even though this project has 5+
  memories.** Root cause: **project-id mismatch.** I passed `current_project="stardust_ventures"`
  (following the CamelCase-normalization recipe in my global CLAUDE.md, but I over-shortened it). The
  index actually keys this project as **`games_starsector_modding_stardust_ventures`** (confirmed in the
  `orecart_index` output). So the lookup silently matched nothing.
  - **This is both my error and a usability trap.** The normalization (strip `c--`, strip leading
    `Programming`, split CamelCase, lowercase, hyphens→underscores) is fiddly, and *the failure mode is a
    silent empty result*, not an error. An empty `project_specific` bucket reads as "this project has no
    memories" — actively misleading. If the user hadn't later had me run `orecart_index` (which printed
    the real key), I'd never have noticed.
  - **Wanted:** fuzzy/suffix matching on `current_project` (so `stardust_ventures` resolves to the one
    project whose key ends in it), OR a warning field when the id matches zero indexed projects
    (`"warning": "no project matched 'stardust_ventures'; closest: games_starsector_modding_stardust_ventures"`),
    OR just accept the raw project path and normalize server-side so the caller can't get it wrong.

### Net helpfulness (Memory): **moderate–good.**
The passive layer carried orientation. The active `session_context` call mostly surfaced *cross-project*
universal feedback (the write-through convention, the dogfooding-log convention) — useful, but the
project-specific value I should have gotten from it was lost to the id mismatch.

---

## 2. Orecart Code

### The core mismatch: it indexes the wrong repo for this kind of work
For a **game-mod** project, the code you most need to search is not your own — it's the **game API** and
your **dependency mods**. None of that lives in the project repo. Orecart Code indexes exactly one root
(the SDV git repo), so for today's two feasibility tasks — both of which were 95% *"where in the vanilla
API is X, and what calls it"* — **the indexed corpus was irrelevant and I never queried it.** I fell back
to `unzip -p … | grep` over `starfarer.api.zip` (many round-trips, and one whole-tree grep timed out at
2 min). Orecart Code would have been the perfect tool; it just wasn't pointed at the right thing.

### Discoverability was poor — I had to read the source to learn the escape hatch
The MCP tools (`orecart_code_index/status/query/session_context`) take **no root argument** and describe
themselves as acting on "the project." Nothing in the tool descriptions hints that:
- the root is resolved from cwd/`.git` (or `DEVCTX_ROOT`),
- the index is stored in `<root>/.varve/`,
- the CLI `python -m latent_knowledge.devctx index --root <PATH>` can index **any** directory,
- and therefore multi-corpus is possible at all.

I only figured out how to index the vanilla API by reading `mcp_server.py`, `__main__.py`, `registry.py`,
`indexer.py`, and `boundary.py`. **A user who isn't also the tool's author could not have done this.**
The capability exists but is invisible from the interface.

### Once set up, it worked excellently
- Indexed the vanilla API (1946 `.java` → 15,475 concepts / 25,491 edges) and Nexerelin v0.12.1e
  (658 files → 4,958 concepts) quickly.
- Query relevance was **spot-on**: `wantsToUseSpecialItem` → `Industry.java` + the industry impls that
  call it; `BaseHubMission` → the hub-mission files; `background` → `BaseCharacterBackground.java` +
  `Nex_HasBackground.java` (the exact files behind the exploration-background to-do). The two-tier
  direct/related design is thoughtful and the scores were sensible.
- This is genuinely the query I wanted all session — I just got it working an hour too late to help the
  tasks that needed it.

### The multi-server workaround
Because the MCP query tool is hardwired to `_root()`, I made each external corpus queryable by
**registering a separate MCP server** (`orecart-code-vanilla`, `orecart-code-nex`) with `DEVCTX_ROOT`
set. It works and future sessions get namespaced tools — but it's a workaround: N servers, N tool sets,
manual `.claude.json` editing, and they only go live *next* session (so they couldn't help the session
that set them up; I had to use the CLI to verify).

### Net helpfulness (Code): **~zero for today's tasks, high latent value now.**

---

## 3. What we wanted vs. what I could actually do

| Wanted | Could do today |
|---|---|
| Fast "where is X / what calls X" over the **vanilla API** during feasibility research | Raw `grep`/`unzip` over the zip (slow, a timeout). Orecart Code not applicable until manually set up. |
| Same over **Nexerelin** (backgrounds, faction hooks) | Same — grep, then indexed it after the fact. |
| Query my **own** SDV code | Didn't need to this session (had precise anchors like `Danlia`; plain Grep nailed it instantly). Orecart Code's sweet spot ("what relates to concept X") didn't come up. |
| Orient on the project | ✅ Passive memory index did this well. |

---

## 4. Features / skills / instructions I'd have wanted

1. **First-class multi-corpus / reference-corpus support in Orecart Code.** The single most impactful
   change. Let one project register read-only "reference corpora" (game SDK, dependency source) and query
   them through **one** MCP toolset with a `corpus`/`root` selector — instead of one MCP server per corpus.
   This isn't niche: any project built on a large external API/SDK (game modding, but also apps on a big
   framework) has the same shape.
2. **Discoverability in the tool descriptions.** Mention `DEVCTX_ROOT`, the CLI `--root`, the `.varve/`
   storage, and "how to add another corpus." Right now the only documentation of the escape hatch is the
   source code.
3. **A one-command setup skill**, e.g. `/orecart-index-corpus <path-or-git-url>`: extract/clone → index →
   register the MCP server → verify, in one step. Today that was a manual 4-step dance (extract zip →
   `devctx index --root` → hand-edit `.claude.json` → CLI-verify).
4. **Robust project-id resolution in Memory `session_context`** (see §1): fuzzy/suffix match + a warning
   on zero matches, so a silent empty bucket can't masquerade as "no memories."
5. **Kotlin (`.kt`) support in the treesitter ingester.** `_EXT_SPEC` lists Java/TS/Go/C#/C/… but not
   `.kt` (worth double-checking me on this). SDV's own `jars/src` and ~30 Nex files are Kotlin; those get
   no symbol extraction. Relevant for the whole Starsector-modding ecosystem, which is Java+Kotlin.
6. **Index-storage hygiene.** Indexing writes `.varve/` *inside* the repo, which showed up as an untracked
   dir in SDV's `git status` (we had to add a `.gitignore` entry this session). Either auto-manage that
   ignore on index, or store the graph in an out-of-repo cache keyed by path.
7. **Staleness nudge.** `status` has `indexed_at`; a session-start hint when the index is older than N
   commits (the `install-hook` post-commit reindex already exists — but, again, it's undiscoverable from
   the tool surface).
8. **Promote the habit to an instruction.** I wrote a memory ([[vanilla-api-orecart-index]]) telling future
   me to query the vanilla/Nex indexes before grepping. A project-level `CLAUDE.md` line would make it
   even harder to forget.

---

## 5. One-line verdict per surface
- **Orecart Memory (passive index):** quietly excellent — the backbone of orientation.
- **Orecart Memory (`session_context`):** good idea, undercut by a silent id-mismatch failure mode.
- **Orecart Code:** wrong-corpus-by-default and hard to discover the fix, but genuinely great once pointed
  at the right code. The gap between "capability exists in the library" and "usable from the interface" is
  the thing to close.

---
*Placement note: this file was created at the SDV repo root because that's where the session ran. It's
really feedback for the Orecart/MemoryWebSystem project (`D:/Programming/MemoryWebSystem`) — consider
moving it there, and/or appending a dated pointer to the `project_orecart_dogfooding_log` memory per the
existing dogfooding-reflection convention.*

---

# Follow-up — long build session, 2026-07-07 → 2026-08-02

A much longer, multi-day session: Solar Flare's Solar Wind ship system (multi-carrier coordination +
custom AI), the Commissioned Hull Mods integration, a new Nexerelin background, a Golden Ticket custom-
start rework, and planning-doc work. Revisits every open item from the §4 wishlist above against what
actually happened this time.

**Bottom line: several of the July 3rd asks shipped and delivered real value unprompted — the reference-
corpus system and the Memory `session_context` project-id fix both worked exactly as hoped, with zero
workaround dance. But the Memory/Code asymmetry predicted implicitly by that gap is now a confirmed,
reproducible finding: Memory's write-through is instruction-mandated and I followed it every time; Code's
has no equivalent instruction, and its own project graph sat 26+ days stale through six new source files
without a single nudge.**

## Confirmed fixed / delivered since last time

- **Multi-corpus reference support (§4 item 1, the most-wanted item) — shipped and used without friction.**
  `orecart_code_status` at session start showed `vanilla-api` (15,475 concepts) and `nexerelin` (5,483
  concepts) already registered from the prior session's manual setup, queryable via a plain `corpus=`
  parameter on the *same* `orecart_code_query` tool — no separate MCP servers, no `.claude.json` editing.
  Used this constantly (`TargetingFeedStats`, `BaseCharacterBackground`, `BreadcrumbIntelV2`-adjacent
  lookups, etc.) and it was the single most load-bearing Orecart feature this session.
- **Discoverability (§4 item 2) — also better.** The tool's own description now documents `corpus=` and
  points to `orecart_code_add_corpus` for registering new ones. Didn't need to read source this time to
  find the escape hatch.
- **Memory `session_context` project-id bug (§4 item 4) — fixed.** Passed the exact string that failed
  last time (`current_project="stardust_ventures"`) and got the correct, full `project_specific` bucket
  back (`vanilla_api_orecart_index`, `dual_install_and_sync`, `nex_character_background_howto`, etc.),
  ranked sensibly by degree. No silent-empty-bucket trap this time.
- **Kotlin ingestion (§4 item 5) — confirmed working, not just "worth checking" anymore.** Queried
  `"stardust_InitialColonies getCandidatePlanets hasFleets"` against the project's own graph and both
  `stardust_InitialColonies.kt` and `stardust_ModPlugin.kt` came back as direct File hits (scores 95.0 /
  90.5) despite the query terms being Kotlin-only symbols. Settled.

## New finding: the write-through asymmetry is real and cost something

- **Memory write-through worked perfectly, every time, all session** — `orecart_index` after every memory
  write (7+ times across Solar Wind, CHM, background, and Golden Ticket work), always fast, always picked
  up the new/edited files. This is explicitly mandated by my global CLAUDE.md instructions, and I followed
  it without having to think about it.
- **Code write-through never happened, and nothing told me it should have.** `orecart_code_status` at the
  *end* of the session still showed `"indexed_at": "2026-07-07T20:24:17"` — unchanged from the very first
  check, spanning the entire session — despite adding ~6 substantial new source files
  (`stardust_SolarWindBoostStats.java`, `stardust_SolarWindAI.java`, `stardust_ExplorationBackground.java`,
  plus real edits to `stardust_GoldenTicketStart.java`, `stardust_CHM_commission.java`,
  `stardust_FleetStatManager.java`) and re-querying the project graph multiple times along the way. None of
  that new code is in the project's own index right now. **Root cause, concretely identified this time:**
  there's an explicit CLAUDE.md instruction for Memory write-through and none for Code write-through — the
  asymmetry in behavior traces directly to an asymmetry in instructions, not tool capability. §4 item 7
  ("staleness nudge") from last time is still unbuilt — confirmed again, this time with a clean before/after
  timestamp to prove it.
- **Practical impact:** low this session, because I mostly used the reference corpora (vanilla/Nex) rather
  than the project's own small graph — but a future session asking "where's the Solar Wind rotation logic"
  via `orecart_code_query` (no `corpus=`) would get nothing, because none of it is indexed.

## Query-precision observation (new)

- For the project's own graph, the **direct** hits were solid, but the **related** tier was mostly noise
  drawn from planning-doc prose rather than code — e.g. querying Kotlin function names surfaced `Feature`
  nodes like `still_open`, `decisions_made_locked_unless_we_revisit`, and
  `monocos_legacy_questline_faction_off_contacts_plan` purely because they share generic tokens
  (`Faction`, `Debris`, `Discovery`) with the query. Not wrong, exactly, but low-precision enough that I
  learned to read past the `related` block rather than mine it, for this project's graph specifically. At
  61 files / 923 concepts the project is small enough that plain `Grep` with a known term was usually
  faster than the graph anyway — the graph earned its keep almost entirely on the *large* reference
  corpora, not the small home project. This matches (and reinforces) the July 3rd finding that Orecart
  Code's home-project sweet spot didn't come up much.
- Exact-token queries continued to dramatically outperform natural-language ones (confirmed again, not
  newly discovered) — e.g. `"getFlagship isFlagship setFlagship"` correctly surfaced `CampaignFleetAPI`
  as the owning file when I needed to fix a real compile error (`FleetDataAPI` doesn't have `getFlagship`,
  `CampaignFleetAPI` does). Notably, I only ran that query *after* the user's build already caught the bug
  — querying proactively, before writing uncertain API calls rather than after they fail to compile, would
  have caught it for free. That's on me as much as the tool, but it's a concrete case for a skill/habit
  nudge: "before writing a call into `com.fs.starfarer.api.*`, `orecart_code_query` the method name
  against `vanilla-api` first."

## Updated wishlist status (vs. the 8 items from 2026-07-03)

| # | Item | Status now |
|---|---|---|
| 1 | Multi-corpus / reference-corpus support | ✅ Shipped, used heavily, worked cleanly |
| 2 | Discoverability in tool descriptions | ✅ Improved — `corpus=` documented in-tool |
| 3 | One-command corpus setup skill | Untested — didn't add a new corpus this session |
| 4 | Robust project-id resolution in `session_context` | ✅ Fixed |
| 5 | Kotlin (`.kt`) treesitter support | ✅ Confirmed working |
| 6 | Index-storage hygiene (`.varve/` in-repo) | Unverified this session |
| 7 | Staleness nudge on stale `indexed_at` | ❌ Still missing — reconfirmed with a clean 26-day-stale example |
| 8 | Project-level instruction for the code-corpus habit | ❌ Still missing — and now the likely root cause of #7 in practice, given Memory's equivalent instruction demonstrably works |

**New ask (9):** a Code-side equivalent of the Memory write-through instruction — something like "after
adding/editing source files this session, call `orecart_code_index`" — would probably close #7 without any
new tool feature, since the Memory side proves the pattern works when it's actually written down.

---

# Quick session, 2026-08-04 — constellation-assignment research

Small task, not a build session: user asked how vanilla assigns star systems to constellations, then had
me write the finding into a quest-design note. Reinforces the exact-token finding from the 07-07→08-02
entry above, with a sharper wrinkle worth recording.

- `orecart_code_query("constellation", corpus="vanilla-api")` — excellent, one call. Top hits were exactly
  `ConstellationGen.java`, `Constellation.java`, and the constellation-specific symbols
  (`doConstellationLayout`, `getConstellation`, etc.), cleanly separated from a low-score noise tier. Went
  straight to the right two files without ever touching the raw/obfuscated jar.
- `orecart_code_query("new Constellation", corpus="vanilla-api")` — useless. Every top hit matched only the
  token "new" (`NewMessagesIntel`, `ANewHope`, `NewGameDialogPluginImpl`) — none about constellations.
  Fell back to `grep -rl "new Constellation("` and found the two actually-relevant call sites
  (`NameAssigner.java`, `StarSystemGenerator.java`) instantly.
- **Sharper version of the exact-token finding:** the 07-07→08-02 entry above framed the winning pattern as
  "exact-token beats natural language." This session shows the real rule is stricter: exact-token only wins
  when *every* token in the query is distinctive. `"new Constellation"` is a literal, copy-pasteable code
  fragment, not natural language, and it still failed — because "new" is a generic keyword that token-matches
  across hundreds of unrelated class names. The fix is to drop generic keywords (new/get/set/add/list/…) and
  query only the domain-specific term, or just grep directly for a literal source pattern like `"new X("` —
  the tool was never going to beat grep there regardless of token quality.

Net: unchanged conclusion, restated more precisely — `orecart_code_query` on a reference corpus is the right
first move for "what area of the vanilla API handles concept X"; plain grep is the right move for "find this
literal code pattern," even when the pattern reads like real code rather than a natural-language question.
