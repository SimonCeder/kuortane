# Interpretation choices / ambiguities

Faithful v1; each choice can be revisited after balance testing.

1. **Melee terrain defense.** §6.6 gives morale difference only, but the
   terrain table has a Melee Defense column. Implemented as
   attacker morale − defender morale − terrain melee defense.
2. **Map grid / Russian setup hexes.** The printed board is 14 columns,
   95 delineated hexes (flat-top, odd columns shifted up); (0,6), (2,6)
   and (4,6) are cut off by the turn track and off-board. The 9 road
   hexes east of the Stream–Nisous–Kuortane line are exactly (9,0) (9,1)
   Heroja (9,2) (10,2) (11,3) (11,4) (12,4) (12,5) (13,6). Nisous Lake
   (10,3) is water; Ruona (10,4) is on the Swedish side.
3. **Swedish setup area.** All land hexes in columns 0–8, plus (9,3)
   (9,4) (9,5) (9,6) and Ruona (10,4) (10,5) (10,6): 63 hexes. Heroja
   (9,2) is Russian-side.
4. **Road movement.** Cost 1 when moving from a road hex to a road hex;
   entry at night counts as from a road.
5. **ZOC on move.** Entering a hex adjacent to an enemy ends movement
   (cannot pass through); starting adjacent, a unit may move away.
6. **Cavalry advance.** Unmarked cavalry may advance 1 hex into Clear
   terrain, including into an enemy-occupied clear hex (melee).
7. **One attacker, one defender.** Only one Advancing unit may enter an
   enemy hex; a second attacker is prohibited for both sides (designer
   clarification 2026-12-14). Exactly one pending melee per defender.
8. **CRT above +2** uses the +2 column.
9. **Retreat choice** belongs to the retreating unit's owner among legal
   destinations (Simon rulings 2026-12-14). Retreat is 2 steps in the
   allowed directions, passing through friendly units; if no empty
   2-step hex is reachable, it continues in the allowed directions
   through friendly units until an empty hex is reached, so it may be
   longer than 2 steps. Longer destinations are offered only when no
   exact 2-step empty hex exists. If no empty hex is reachable at all
   the unit is eliminated (off-map) — no partial retreat. Water hexes
   cannot be retreated into.
10. **Destroyed = off-map**, so day-one losses can return at night
    (all Swedish, half Russian rounded up), per the strategy note.
11. **Night order** is Russian move/entry, then Swedish.
12. **Artillery LOS** needs any 2-hex path whose intermediate hex is
    clear/water with no unit; the target hex terrain is unrestricted.
13. **Salmi victory.** Designer clarification 2026-12-14: Russians must
    first win the melee and take Salmi. Advancing into an occupied Salmi
    does not win; victory requires a Russian unit in Salmi with no
    Swedish defender and no pending melee there (after the defender
    retreats/is destroyed, or entering an empty Salmi).
14. **Terrain classification.** Designer clarification 2026-12-14: the
    tree icon decides forest vs clear (matching dominant colour).
    Edge hexes verified: clear (5,0) (6,0) (5,2) (1,3) (3,3) (2,4)
    (6,2) (6,3) (8,4) (9,5); forest (2,3) (5,3) (5,4) (9,6) (13,5) —
    no changes needed. Salmi is a village. (9,5) and (12,4) count as
    road hexes (road passes through the hex).
