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

## Retreat-through-friendly clarification (2026-12-14)

Simon clarified: a retreating unit may pass through friendly units,
and if no empty 2-step hex is reachable the retreat continues in the
allowed directions through friendly units until an empty hex — longer
than 2 steps if needed; eliminated only if no empty hex is reachable.
Implemented in engine/UI/AI (`retreatSafe` uses the same options).
All balance numbers above predate this and are superseded; see the
Russian-AI tuning rerun below.

## Russian AI deeper tuning (2026-12-14, retreat-through-friendly rule)

Simon hypotheses: (1) better setup search, (2) conservative early ->
aggressive after a few turns, (3) sometimes bypass the fortifications.
Screening 60 paired games/config, seeds from 30000, setup search both
sides, Swedish unchanged. Score = RU wins + half draws.

| Config | RU | SE | Draw | Score |
|---|---|---|---|---|
| base (tempo 1.2 const) | 20 | 29 | 11 | 0.425 |
| setup: correct-opp eval + structured candidates | 20 | 24 | 16 | 0.467 |
| setup: + local search | 19 | 26 | 15 | 0.442 (2.8x slower) |
| schedule tempo 1.0 (t1-3) -> 1.6 (t4+) | 19 | 21 | 20 | 0.483 |
| threshold schedule only | 16 | 23 | 21 | 0.442 |
| fort bypass path distance fortW=2 | 15 | 20 | 25 | 0.458 |
| fort bypass fortW=4 | 18 | 18 | 24 | 0.500 |
| schedule + fortW=4 | 20 | 14 | 26 | 0.550 |
| schedule + fortW=2 | 24 | 8 | 28 | 0.633 |
| schedule + setup improvements | 20 | 17 | 23 | 0.525 |
| all three | 15 | 19 | 26 | 0.467 |

Wider setup search (24 candidates) showed no gain in pre-clarification
screening (0.450 vs 0.458); local search is slow and no better.
Correct-opponent setup evaluation + structured candidates help alone
but combine poorly with the schedule/fort changes, so they stay
available as knobs, default off.

Held-out validation, 240 games, seeds from 50000, setup search both:

| Config | RU | SE | Draw | Score |
|---|---|---|---|---|
| base | 91 (37.9%) | 108 | 41 | 0.465 |
| schedule + fortW=4 | 78 (32.5%) | 53 | 109 | 0.552 |
| schedule + setup improvements | 83 (34.6%) | 88 | 69 | 0.490 |
| schedule + fortW=2 | 88 (36.7%) | 55 | 97 | 0.569 |

Adopted as Russian defaults: tempo schedule 1.0 (turns 1-3) -> 1.6
(turn 4+), fortW=2 path distance. Reading: hypotheses 2+3 work
together — the Russians stop bleeding units against the forts early,
then push after the night reinforcements. Russian wins are roughly
unchanged (36.7% vs 37.9%) but Swedish wins halve (45% -> 23%),
converted mostly to draws: the Russian AI now rarely loses, but
still takes Salmi only about a third of the time.

## Graded-victory variant (2026-12-15)

Simon's scheme, opt-in variant (original rules remain the default):
no instant Salmi win — all VP counted at the end of turn 6. Each side
scores 1 VP per own unit remaining on the map, plus VP for holding
Ruona and Salmi at the end. The AI optimises the VP differential in
variant mode (evaluator utility scaled up over turns 4-6, village
swing valued in fire/melee decisions, terminal value = differential,
not binary win/loss), so the measurement is of AI playing for margin.

Margin bands on the differential (Russian VP - Swedish VP, after
handicap): >=5 Russian major, 2-4 Russian minor, -1..1 draw,
-4..-2 Swedish minor, <=-5 Swedish major.

Screening, Normal vs Normal, setup search both sides, 60 games per
config, seeds from 70000, no handicap:

| Config | RU win | SE win | Draw | Avg diff | Salmi RU | Villages RU/SE |
|---|---|---|---|---|---|---|
| baseline (faithful) | 20 | 10 | 30 | +0.88 raw | 33% | 0.40 / 1.57 |
| Ruona 2 / Salmi 3 | 27 | 17 | 16 | +1.57 | 38% | 0.93 / 1.80 |
| Ruona 2 / Salmi 2 | 33 | 12 | 15 | +1.68 | 33% | 0.95 / 1.83 |
| Ruona 3 / Salmi 3 | 29 | 15 | 16 | +1.15 | 30% | 1.03 / 1.83 |

Raw differential is Russian-leaning (Russians end with more units on
the map, ~6.8 vs ~5.0), so the handicap goes to the Swedish side.
From the Ruona 2 / Salmi 3 histogram, a 1 VP Swedish handicap centres
win chances best (screening: RU 23 / SE 25 / draw 12); 2 VP overshoots
(RU 20 / SE 30). Integer handicap is fine — no half-point needed.

Validation, fresh held-out seeds from 90000, 240 games, Ruona 2 /
Salmi 3, Swedish handicap 1 VP, AI aware of the handicap:

| Level | Games |
|---|---|
| Russian major | 57 (23.8%) |
| Russian minor | 39 (16.3%) |
| Draw | 60 (25.0%) |
| Swedish minor | 55 (22.9%) |
| Swedish major | 29 (12.1%) |

Russian wins 96 (40.0%), Swedish 84 (35.0%), draws 60 (25.0%),
average adjusted differential +0.66. Same-seed faithful baseline:
Russian 71 (29.6%), Swedish 53 (22.1%), draws 116 (48.3%) — the
variant roughly halves draws and gives both sides wins to play for.
(With a 2 VP handicap the same histogram would read RU 85 / SE 105 /
draw 50, so 1 VP is the better centre; the 5-point RU/SE gap at
1 VP is within noise at n=240.)

Behaviour vs same-seed baseline: Salmi held by Russians at the end
35.4% vs 29.6%; villages held RU 1.05 vs 0.39 (Ruona is now fought
over), SE 1.76 vs 1.53; units remaining RU 6.76 vs 6.91, SE 5.14 vs
5.41 (more fighting, both sides bleed a little more); Swedish units
east of the line (q>=9) 0.26 per game vs 0.00 — the Swedish
counterattack into the Russian rear exists only in the variant.
Russian penetration unchanged (units q<=5: 3.28 vs 3.31).
The final level differs from the level at the start of turn 6 in
31% of games, and from the start of turn 5 in 48% — the last turns
are live, not a formality.

Caveats: AI mirror play, not human balance; the Swedish AI may use
the counterattack option better or worse than a human. The variant
is default-off (checkbox in the UI / `--graded`); adopting it as the
default is Simon's decision.
