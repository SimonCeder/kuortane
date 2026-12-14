# Balance measurements (AI vs AI)

Setup method: both sides use setup search (10 candidate setups, each evaluated
by 2 self-play games with heuristic opponent setup; Hard uses 16×3).
Normal vs Normal, seeds from 1000:

| Russian tempo | Games | Russian | Swedish | Draw |
|---|---|---|---|---|
| 0.80 | 24 | 20 (83%) | 3 | 1 |
| 1.00 | 24 | 17 (71%) | 5 | 2 |
| 1.30 | 24 | 13 (54%) | 11 | 0 |

Reading: Russians are strong in AI mirror play, consistent with the designer's
memory that Russians could often win if they push aggressively to reach Salmi
in time. Higher tempo beyond 1.0 made Russians *worse* in this sample
(over-aggression / retreat traps), so default tempo stays 1.0. Caveats: small
samples, Swedish AI defence/setup may be weaker than a human's, and several
interpretation choices (docs/QUESTIONS.md) affect balance.

## After bug fixes (2026-12-14)

Nisous Lake (7,2) is now water (ninth Russian setup hex is the (7,1) road
hex), and melee is one attacker vs one defender for both sides (second
attacker prohibited). Normal vs Normal, setup search both sides, seeds
from 1000, tempo 1.00: **120 games, Russian 78 (65.0%), Swedish 37
(30.8%), draw 5** — essentially unchanged from the pre-fix 120-game
measurement (Russian 79, 65.8%).

## Correct board (2026-12-14)

The measurements above were on a compressed 10x5 board (wrong hex grid)
and are superseded. Rebuilt on the printed 14-column, 95-hex board with
re-sliced counters, terrain by tree icon, road through (9,5)/(12,4), and
Simon's Salmi ruling (Russians must win the melee and take Salmi; no
instant win advancing into an occupied Salmi). Normal vs Normal, setup
search both sides, seeds from 1000, tempo 1.00: **120 games, Russian 37
(30.8%), Swedish 58 (48.3%), draw 25 (20.8%)**.

The balance flips on the correct board: distances are longer
(Ruona-Salmi 7 hexes) and Salmi must be taken by melee, so the Russian
attack usually runs out of time or units. Caveats: AI-vs-AI only,
Swedish setup search may defend better than a human, Russian tempo/AI
not retuned for the larger board yet.

## Russian AI tuning (2026-12-14)

Russian-only tuning on the correct board (Swedish AI weights/defaults
unchanged; Swedish still uses setup search). Screening with heuristic
setup, 120 games per config, tuning seeds from 5000 (score = Russian
wins + half draws, per game):

| Config (Russian) | RU | SE | Draw | Score |
|---|---|---|---|---|
| tempo 0.8 | 32 | 66 | 22 | 0.358 |
| tempo 1.0 (old default) | 36 | 51 | 33 | 0.438 |
| tempo 1.2 | 43 | 48 | 29 | 0.479 |
| tempo 1.5 | 43 | 63 | 14 | 0.417 |
| tempo 1.2, spearW 2 (was 4) | 48 | 45 | 27 | 0.513 |
| tempo 1.2, spearW 2, countEarly 12 | 47 | 42 | 31 | 0.521 |
| tempo 1.2, spearW 2, countEarly 16 | 49 | 44 | 27 | 0.521 |

Rejected: distW 1.4/3.2, spearW 0/1/3/8, nearW 1.5/5, mark/advance
thresholds 0/-1, countEarly 3/10, countLate 7/22 (no effect),
retreatPen 0/7, drawVal 0/-200 (no effect).

Held-out validation, heuristic setup, 240 games, seeds from 9000:
old default RU 84 / SE 110 / draw 46 (score 0.446); tuned
(tempo 1.2, spearW 2, countEarly 16) RU 85 / SE 112 / draw 43
(score 0.444) — no gain without setup search, so the screening
result alone would have been overfit.

Held-out validation, full setup search both sides (the real mode),
120 games, seeds from 9000: old default RU 40 (33.3%) / SE 61 /
draw 19 (score 0.413); tuned RU 44 (36.7%) / SE 53 / draw 23
(score 0.463). Russian setup search widened to 16 candidates x 3
games scored 0.479 (RU 46 / SE 51 / draw 23) but costs ~65% more
setup time and breaks Normal compute symmetry, so it was not
adopted for Normal (Hard already searches 16x3).

Adopted as Russian defaults in `KuortaneAi.forSide`: tempo 1.2,
spearW 2.0, countEarly 16. Reading: Russians remain behind in AI
mirror play on the correct board (~37% wins vs ~44% Swedish with
setup search); the tuning recovers part of the deficit but does
not flip it. Swedish setup/defence was not weakened — if anything
its setup search is what makes the Russian attack hard.

## Retreat ruling (2026-12-14)

Simon ruled on QUESTIONS #9: a unit that cannot retreat the full
2 steps is eliminated (off-map); there is no partial/shortest-path
retreat fallback. Implemented in the engine and the click-to-retreat
UI (only full 2-step destinations are selectable). All measurements
above were taken with the partial-retreat fallback and should be
re-run before drawing balance conclusions from them.

## Retreat-rule rerun (2026-12-14)

Re-measured with Simon's full-2-step-or-eliminated retreat rule and the
tuned Russian defaults (tempo 1.2, spearW 2, countEarly 16). Normal vs
Normal, setup search both sides, 240 games, held-out seeds from 20000:
**Russian 82 (34.2%), Swedish 114 (47.5%), draw 44 (18.3%),
score 0.433**.

Compared with the tuned 120-game measurement under the old
partial-retreat fallback (Russian 36.7%, Swedish 44.2%, draw 19.2%,
score 0.463, seeds from 9000), the stricter retreat rule did not help
the Russians in this sample; if anything the Swedish edge grew,
though the samples are different seeds and the difference is within
noise. Russians remain behind in AI mirror play on the correct board.

Retreat eliminations are frequent: 1,236 units eliminated for failing
to retreat the full 2 steps across the 240 games (5.15 per game;
800 Russian, 436 Swedish), against 3,052 successful retreats. The
rule bites the attacker harder — Russian units advancing into the
Swedish position often have no legal 2-step retreat when repulsed.
