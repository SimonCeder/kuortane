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
