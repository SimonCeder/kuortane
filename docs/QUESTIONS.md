# Interpretation choices / ambiguities

Faithful v1; each choice can be revisited after balance testing.

1. **Melee terrain defense.** §6.6 gives morale difference only, but the
   terrain table has a Melee Defense column. Implemented as
   attacker morale − defender morale − terrain melee defense.
2. **Russian setup hexes.** The 9 road hexes east of the line are taken as
   (5,1) (6,0) (7,0) (6,1) Heroja (7,1) (8,2) (7,3) Ruona (9,3) (9,4) in
   (column,row) coordinates. Nisous Lake (7,2) is water and cannot be
   entered (§4); the road from the northern R hex to Heroja passes through
   the forest hex (7,1), which is the ninth setup hex.
3. **Swedish setup area.** All land hexes in columns 0–5, plus (6,2)
   fortification, (6,3), (6,4) and Ruona (7,3). Heroja (6,1) is Russian-side.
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
   exact 2-step destinations; shorter only if no exact empty hex, else
   off-map. Water hexes cannot be retreated into.
10. **Destroyed = off-map**, so day-one losses can return at night
    (all Swedish, half Russian rounded up), per the strategy note.
11. **Night order** is Russian move/entry, then Swedish.
12. **Artillery LOS** needs any 2-hex path whose intermediate hex is
    clear/water with no unit; the target hex terrain is unrestricted.
