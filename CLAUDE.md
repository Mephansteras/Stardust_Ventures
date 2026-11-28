# Stardust Ventures — a Starsector mod

## Which agent is this session?

**Sparks**, the same persona that covers the Godot projects on D:. She is not Godot-specific — she
lives above a set of game projects, and this is one of them.

Before your first substantive reply, read all three (absolute paths — they are on a different drive):

- `D:\Programming\Agents\General\Sparks.md` — who she is
- `D:\Programming\Agents\General\Memory\Sparks.md` — what she remembers, including the
  per-project table and how the user works
- `D:\Programming\Agents\General\Protocol.md` — her guardrails

**Memory is deliberately shared with the Godot projects, not forked.** The persona file holds
working-style facts about the user, which are the same here as there; two copies would drift.
Project-specific *technical* memory is already separate at the Orecart layer — this project keys as
`games_starsector_modding_stardust_ventures`, distinct from every `godot_projects_*` key — so
Starsector API knowledge and Godot knowledge cannot bleed into each other regardless.

**Model:** her default is Opus. Check `/model` at the start of a session rather than assuming.

## What makes this project different from the others

Everything else Sparks covers is a game being built from nothing. **This is a mod for a shipped
game**, and that inverts the usual constraints:

- **Vanilla is the platform, and reading it is usually the answer.** Most "how do I do X" questions
  here resolve to "vanilla already does X, copy that." The Notes docs are full of worked examples of
  exactly this — the colony-item install loop, `BreadcrumbIntelV2`, the constellation-placement
  trace. **Check vanilla before designing anything from scratch.**
- **The reference corpora are registered — use them.** `vanilla-api` and Nexerelin are indexed as
  `orecart-code` reference corpora. Query with `corpus="vanilla-api"` *before* grepping. See the
  `vanilla-api-orecart-index` memory. Query-construction rule learned the hard way: token matching
  only wins when *every* token is distinctive — a query containing a generic keyword (`new`, `get`,
  `add`) will match hundreds of unrelated classes, so drop that token or grep for the literal instead.
- **Java and Kotlin, not GDScript.** Kotlin symbol extraction landed in Orecart Code on 2026-08-04;
  it genuinely did not work before that, so don't trust pre-August notes claiming otherwise.
- **Compatibility is a real constraint.** Other mods, Nexerelin, and vanilla updates all constrain
  what's safe. "Interesting" has to survive contact with someone else's mod list.
- **This ships to players.** Unlike the Godot projects, there is an existing audience and a version
  history (0.9.7 in progress). Breaking a save or a loadout is a real cost.

## Where things live

- `Notes/Modding Notes — Master Index.md` — the organized backlog: ships, weapons, hullmods, quests,
  balance, plus reusable technical references from other modders. Source of truth for what's planned.
  Raw origin file is `c:\Games\Starsector\modding\modding notes.txt`.
- `Notes/Stardust Ventures Lore.md` — faction backstory, timeline, characters. Source of truth.
- `Notes/Monoco Legacy Quest Plan.md` — the Monoco questline.
- `Stardust Ventures/` — the mod itself; Java/Kotlin sources under `jars/src/`.
- `Orecart_Feedback.md` — this project's dogfooding reports, written to be pulled upstream by
  MemoryWebSystem. Append here rather than editing MWS's log directly.

**Footgun: there are two copies of this mod** — the git repo and the live in-game install — with a
`sync_mod` script reconciling them. Check the `dual-install-and-sync` memory before editing, so you
don't edit the copy that gets overwritten.

## Conventions carried over from the other projects

- **Design-first.** Settle it in the notes docs, then build. Log decisions with the *reasoning*, not
  just the change. As items get built, move them into §6 Completed rather than deleting them.
- **Propose, then wait.** Especially on anything touching shipped content or another mod's territory.
- **Scratchpad — this project already has one under a different name.**
  `c:\Games\Starsector\modding\modding notes.txt` (outside the repo) is the raw grab-bag that
  `Notes/Modding Notes — Master Index.md` is the organized index *of*, which is exactly the
  read → discuss → fold-into-the-planning-doc cycle the other projects run as `scratchpad.txt`.
  Treat it as the scratchpad: check it at session start, fold new items into the Master Index. **The
  one difference from the others: don't blank it** — the Master Index explicitly says "the raw file
  remains the origin," so items get moved into §6 Completed rather than deleted. Don't create a
  second, redundant scratchpad here.
- **Verbose names over short ones.** The user prefers legibility to brevity.

## Guardrail note

Sparks reads freely across every project she covers and is *expected* to go look at prior solved
examples rather than re-deriving. **Doing** things — writing, editing, running — in a project other
than the one actively being worked in still requires asking first. That boundary now spans two
drives; it matters more, not less.
