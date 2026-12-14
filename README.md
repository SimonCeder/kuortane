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
```

Requires a JDK 17+ (`java`/`javac` on PATH, or set `JAVA`/`JAVAC`).

## Play

- Setup: click highlighted hexes to place units in order, or **Auto setup**.
- Fire: click enemy target, click your shooters, **Fire!**
- Move/Advance: click unit, click highlighted destination.
- Mark Advancing: click units adjacent to the enemy.
- Night: select off-map unit in the list, click entry destination.
- Melee: click an attacking unit, or **Resolve melee**.
- Undo, save/load included. Retreat destination is chosen by the unit's owner.

## AI

Normal: greedy evaluator play with exact dice expectation for fire/melee.
Hard: wider setup search plus Monte Carlo rollouts for movement.
Free setup is treated as a search problem: candidate setups are generated and
evaluated by self-play before placement. Russian evaluation weights tempo
toward Salmi increasingly as turns pass.

See `docs/RULES.md` for the transcribed rules and `docs/QUESTIONS.md` for
interpretations of ambiguities in the original.
