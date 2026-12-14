# The Battle of Kuortane — rules transcription

A historical wargame by Simon Ceder (2017). Transcribed from `rules.pdf`;
the map and counters are in `mount.pdf`. Interpretation choices are listed
in `QUESTIONS.md`.

## 1. Introduction and scope
The battles of Ruona and Salmi, collectively the Battle of Kuortane,
1–2 September 1808, regimental level. The Swedish-Finnish army eventually
withdrew for fear of encirclement.

## 2. Units
Values are Fire Attack – Morale – Movement. Cavalry asterisk: Cavalry
Advance (§6.5.1). Artillery asterisk: 2-hex range (§3). Markers: Game Turn,
Advancing.

## 3. Range and line of sight
Artillery may fire at a hex 2 away if a 2-hex path there contains only clear
or water terrain and no units. Other units fire on adjacent units only.

## 4. Terrain
| Terrain | Move cost | Fire defense | Melee defense |
|---|---|---|---|
| Clear | 1 | 0 | 0 |
| Forest | 2 | 1 | 1 |
| Fortification | 3 | 1 | 2 |
| Village | 1 | 2 | 1 |
Water cannot be entered. The stream has no effect.

## 5. Setup
The Stream – Nisous Lake – Kuortane Lake line separates the setup areas.
Russians set up on road hexes east of the line (there are 9), then Swedes on
any hexes west of the line (Ruona permitted). One unit per hex.
- Russian: 5 Line (1-3-3), 2 Jaegers (2-1-5), 1 Cavalry (1-1-6*),
  1 Artillery (3*-1-2). Off-map: 1 Line, 1 Cavalry.
- Swedish: 2 Brigades (2-3-4), 2 Regiments (2-2-4), 1 Militia (1-1-5),
  1 Artillery (2*-1-3). Off-map: 1 Brigade, 1 Militia.

## 6. Turn sequence
Russians first; then repeat with Swedes active; then advance the turn marker.
1. **Fire** — combined fire attack minus defender morale and terrain fire
   defense gives the CRT column. Each unit fires once per fire step.
2. **Move** — up to movement allowance; road hexes cost 1 when following a
   road; no minimum movement. Through friendly units, end on own hex.
   Moving adjacent to an enemy ends movement.
3. **Mark Advancing** — active units adjacent to enemy (not artillery).
4. **Reaction Fire** — inactive player fires on Advancing units; they get no
   terrain fire defense.
5. **Advance** — Advancing units may move 1 hex, into enemy hexes triggering
   melee. Cavalry may advance without a marker into Clear terrain.
6. **Resolve Melee** — attacker morale minus defender morale gives the CRT
   column. Remove Advancing markers afterwards.

## 7. Combat results
CRT columns −2..+2 (below −2 automatic AD), die rows 1–6:
AD AR EX / DR DD as in the original table (implemented exactly in code).
- Melee: AD attacker destroyed (off-map), AR attacker retreats, EX both
  off-map, DR defender retreats, DD defender destroyed (off-map).
- Fire: AD/AR/EX no effect; DR/DD defender retreats and loses Advancing.
- Retreat: exactly two steps in retreat directions only (Russian 2 and
  4 o'clock, Swedish 10 and 8 o'clock). May not retreat into enemy ZOC
  unless that enemy was the melee opponent or has an Advancing marker;
  if impossible without violating this, off-map. May pass through friendly
  units, must end on own hex; if no empty hex reachable in 2 steps, the
  hex reachable by the shortest permitted path. Retreating off-map makes
  the unit off-map.

## 8. Night
Between turns 3 and 4: only the Move step. Half (rounded up) of off-map
Russians and all off-map Swedes may enter: Russians via either R hex,
Swedes via S, as if moving by road. Only way off-map units enter.

## 9. Game end and victory
Russians win by taking Salmi (star): a Russian unit in Salmi with no
Swedish defender there — advancing into an occupied Salmi requires first
winning the melee (designer clarification). After 6 turns plus
night, Swedes win if they have at least as many units on the map as the
Russians; otherwise a draw.

Strategy note from the original: Swedes can afford aggression on day one
since losses return at night; Russians must advance steadily to reach
Salmi by turn 6; mind retreat paths.
