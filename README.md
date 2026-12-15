# The Battle of Kuortane

Digital version of Simon Ceder's 2017 historical wargame *The Battle of Kuortane*
(Ruona and Salmi, 1–2 September 1808), implemented faithfully from the original
one-page rules and map/counter sheet (in `docs/`).

Java, no dependencies. Separate `core` (rules engine), `ai`, `desktop` (Swing UI)
and `test` packages under `src/com/kuortane/`.

## Run

```sh
./run.sh            # play (hotseat / AI per side, spectator = both AI)
./run.sh test       # SelfTest + AiSelfTest
./run.sh bench 40   # AI-vs-AI balance, Normal vs Normal, setup search
./run.sh bench 40 1.3   # with Russian tempo parameter
./run.sh bench graded 240 0 90000 1  # graded-victory variant measurement
```

Requires a JDK 17+ (`java`/`javac` on PATH, or set `JAVA`/`JAVAC`).

## Play

- Setup: click highlighted hexes to place units in order, or **Auto setup**.
- Fire: click enemy target, click your shooters, **Fire!**
- Move/Advance: click unit, click highlighted destination.
- Mark Advancing: click units adjacent to the enemy.
- Night: select off-map unit in the list, click entry destination.
- Melee: click an attacking unit, or **Resolve melee**.
- **Graded victory (variant)** checkbox + New game (or `./run.sh play` then
  tick it; `./run.sh play --graded` preselects): opt-in variant, original rules are the
  default. Salmi no longer ends the game; at the end of turn 6 each side
  scores 1 VP per own unit remaining on the map, +2 VP for holding Ruona,
  +3 VP for holding Salmi, and the Swedish side gets a 1 VP handicap.
  VP differential (Russian − Swedish): ≥5 Russian major, 2–4 Russian
  minor, −1..1 draw, −4..−2 Swedish minor, ≤−5 Swedish major. The AI
  optimises the VP differential in variant mode. See docs/BALANCE.md.
- Undo, save/load included. Retreat destination is chosen by the unit's owner.

## AI

Normal: greedy evaluator play with exact dice expectation for fire/melee.
Hard: wider setup search plus Monte Carlo rollouts for movement.
Free setup is treated as a search problem: candidate setups are generated and
evaluated by self-play before placement. Russian evaluation weights tempo
toward Salmi increasingly as turns pass.

See `docs/RULES.md` for the transcribed rules and `docs/QUESTIONS.md` for
interpretations of ambiguities in the original.
