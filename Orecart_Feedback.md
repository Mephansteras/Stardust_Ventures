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
