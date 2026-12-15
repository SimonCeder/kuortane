package com.kuortane.core;
import java.util.*;
import java.io.*;


public final class Engine{
 public final List<Unit> units=new ArrayList<>();
 public Phase phase=Phase.SETUP_RUSSIAN;
 public Side active=Side.RUSSIAN;
 public int turn=1; public boolean night=false;
 public Side winner=null; public boolean draw=false;
 // Graded-victory variant (opt-in, default off = faithful original):
 // Salmi does not end the game; at the end of turn 6 victory points
 // (gradedPoints) map to Russian major/minor, draw, Swedish minor/major.
 public boolean gradedVictory=false; public int gradedProfile=0;
 // VP handicap to the Swedish side in graded mode (subtracted from the
 // differential), chosen so both sides have similar winning chances.
 public int gradedHandicap=0;
 public static final int GRADED_DEFAULT_HANDICAP=1; // calibrated in BALANCE.md
 public String victoryLevel=null; public int victoryPoints=0;
 boolean salmiAnnounced=false;
 public final List<String> log=new ArrayList<>();
 final Random rng; final Deque<Integer> scripted=new ArrayDeque<>();
 int nightRussianAllowance=0; int nightEnteredRussian=0;
 // pending melee pairs attackerId -> defenderId
 public boolean quiet=false; // sims: skip log strings
 public final Map<Integer,Integer> pendingMelee=new LinkedHashMap<>();
 public interface RetreatChooser{ Hex choose(Engine e,Unit u,List<Hex> exact,List<Hex> shorter); }
 public RetreatChooser retreatChooser=null;
 // Legal retreat destinations with a concrete path (from..dest), set by
 // retreat() before the chooser is consulted; exact 2-step options only
 // only (Simon ruling QUESTIONS #9: no partial retreat; a unit that
 // cannot retreat the full 2 steps is eliminated/off-map).
 public record RetreatOption(Hex dest,List<Hex> path){}
 public List<RetreatOption> lastRetreatOptions=List.of();

 public Engine(long seed){rng=new Random(seed);setupUnits();}
 Engine(Random r){rng=r;}
 void setupUnits(){
  int id=0;
  for(int i=0;i<6;i++)units.add(new Unit(id++,Side.RUSSIAN,UnitKind.LINE,1,3,3));
  for(int i=0;i<2;i++)units.add(new Unit(id++,Side.RUSSIAN,UnitKind.JAEGER,2,1,5));
  for(int i=0;i<2;i++)units.add(new Unit(id++,Side.RUSSIAN,UnitKind.CAVALRY,1,1,6));
  units.add(new Unit(id++,Side.RUSSIAN,UnitKind.ARTILLERY,3,1,2));
  for(int i=0;i<3;i++)units.add(new Unit(id++,Side.SWEDISH,UnitKind.BRIGADE,2,3,4));
  for(int i=0;i<2;i++)units.add(new Unit(id++,Side.SWEDISH,UnitKind.REGIMENT,2,2,4));
  for(int i=0;i<2;i++)units.add(new Unit(id++,Side.SWEDISH,UnitKind.MILITIA,1,1,5));
  units.add(new Unit(id++,Side.SWEDISH,UnitKind.ARTILLERY,2,1,3));
 }
 public Engine copy(){
  Engine e=new Engine(new Random(rng.nextLong()));
  for(Unit u:units)e.units.add(u.copy());
  e.phase=phase;e.active=active;e.turn=turn;e.night=night;e.winner=winner;e.draw=draw;
  e.gradedVictory=gradedVictory;e.gradedProfile=gradedProfile;e.gradedHandicap=gradedHandicap;e.victoryLevel=victoryLevel;
  e.victoryPoints=victoryPoints;e.salmiAnnounced=salmiAnnounced;
  if(log.size()<200)e.log.addAll(log);e.nightRussianAllowance=nightRussianAllowance;e.nightEnteredRussian=nightEnteredRussian;
  e.quiet=quiet;e.pendingMelee.putAll(pendingMelee);e.scripted.addAll(scripted);return e;
 }
 public void scriptDice(int... d){for(int x:d)scripted.add(x);}
 int roll(){return scripted.isEmpty()?1+rng.nextInt(6):scripted.removeFirst();}
 public Unit unit(int id){return units.get(id);}
 public List<Unit> onMap(Side s){List<Unit> o=new ArrayList<>();for(Unit u:units)if(u.side==s&&u.hex!=null)o.add(u);return o;}
 public List<Unit> offMap(Side s){List<Unit> o=new ArrayList<>();for(Unit u:units)if(u.side==s&&u.hex==null)o.add(u);return o;}
 public Unit at(Hex h){for(Unit u:units)if(h.equals(u.hex))return u;return null;}
 public List<Unit> allAt(Hex h){List<Unit> o=new ArrayList<>();for(Unit u:units)if(h.equals(u.hex))o.add(u);return o;}
 void say(String s){if(!quiet)log.add(s);}
 // Graded-victory variant (Simon's scheme): each side scores 1 VP per
 // own unit remaining on the map at game end, plus VP for holding
 // Ruona and Salmi at the end. gradedPoints() is the VP differential
 // (Russian VP - Swedish VP). Profiles: 0 = Ruona 2 / Salmi 3 (primary),
 // 1 = 2/2, 2 = 3/3 (sensitivity). Taking Salmi does NOT end the game
 // in variant mode; it is scored at the end like Ruona, so the Swedes
 // can retake it and both sides play for margin in the last turns.
 int[] gradedWeights(){ // {ruonaVp, salmiVp}
  return switch(gradedProfile){case 1->new int[]{2,2};case 2->new int[]{3,3};
   default->new int[]{2,3};};
 }
 int hexPoints(Hex h){
  int[] w=gradedWeights();
  int vp=h.equals(GameMap.RUONA)?w[0]:h.equals(GameMap.SALMI)?w[1]:0;
  if(vp==0)return 0;
  boolean ru=false,se=false;
  for(Unit u:allAt(h)){if(u.side==Side.RUSSIAN)ru=true;else se=true;}
  return ru&&!se?vp:se&&!ru?-vp:0;
 }
 // VP-differential swing if the occupant of h is dislodged (AI value).
 public int gradedHexSwing(Hex h){
  int[] w=gradedWeights();
  return h.equals(GameMap.RUONA)?2*w[0]:h.equals(GameMap.SALMI)?2*w[1]:0;
 }
 public int gradedPoints(){ // differential after handicap
  return onMap(Side.RUSSIAN).size()-onMap(Side.SWEDISH).size()
   +hexPoints(GameMap.RUONA)+hexPoints(GameMap.SALMI)-gradedHandicap;
 }
 // Margin bands on the VP differential. Provisional; calibrated against
 // the measured distribution in docs/BALANCE.md.
 public static int gradedLevelIndex(int points){ // -2 SE major .. +2 RU major
  return points>=5?2:points>=2?1:points>=-1?0:points>=-4?-1:-2;
 }
 public static String gradedLevelName(int points){
  return switch(gradedLevelIndex(points)){
   case 2->"Russian major victory";case 1->"Russian minor victory";
   case 0->"Draw";case -1->"Swedish minor victory";default->"Swedish major victory";};
 }
 void checkVictory(){
  // Simon's ruling: Russians must first win the melee and take Salmi.
  // Advancing into an occupied Salmi does not win; victory requires a
  // Russian unit in Salmi with no Swedish defender there and no pending
  // melee for the hex (i.e. after the defender retreats/is destroyed,
  // or moving/advancing into an empty Salmi).
  if(winner!=null)return;
  if(gradedVictory){ // Salmi is points, not instant victory; play to turn 6
   boolean ru=false,se=false;
   for(Unit u:allAt(GameMap.SALMI)){if(u.side==Side.RUSSIAN)ru=true;else se=true;}
   if(ru&&!se&&pendingMelee.keySet().stream().noneMatch(id->GameMap.SALMI.equals(unit(id).hex))){
    if(!salmiAnnounced){salmiAnnounced=true;say("Russians take Salmi — graded victory: play continues, Swedes may retake it");}
   }else if(se)salmiAnnounced=false;
   return;
  }
  boolean russian=false,swedish=false;
  for(Unit u:allAt(GameMap.SALMI)){if(u.side==Side.RUSSIAN)russian=true;else swedish=true;}
  if(!russian||swedish)return;
  for(var e:pendingMelee.entrySet()){
   Unit atk=unit(e.getKey()),def=unit(e.getValue());
   if(GameMap.SALMI.equals(atk.hex)||GameMap.SALMI.equals(def.hex))return;
  }
  winner=Side.RUSSIAN;phase=Phase.GAME_OVER;say("Russians take Salmi — Russians win!");
 }
 // ---------- Setup ----------
 public List<Unit> setupContingent(Side s){
  // initial on-map contingent: first N of each type; off-map reserves are the extras
  List<Unit> o=new ArrayList<>();
  if(s==Side.RUSSIAN){ // 5 line,2 jaeger,1 cav,1 art = ids 0-4,6,7,8,10
   for(int id:new int[]{0,1,2,3,4,6,7,8,10})o.add(unit(id));
  }else{ // 2 brigade,2 regiment,1 militia,1 art = 11,12,14,15,16,18
   for(int id:new int[]{11,12,14,15,16,18})o.add(unit(id));
  }
  return o;
 }
 public List<Unit> setupPool(Side s){
  List<Unit> o=setupContingent(s);
  o.removeIf(u->u.hex!=null);return o;
 }
 public Set<Hex> setupHexes(Side s){
  Set<Hex> o=new LinkedHashSet<>();
  Collection<Hex> base=s==Side.RUSSIAN?GameMap.RUSSIAN_SETUP:GameMap.SWEDISH_SETUP;
  for(Hex h:base)if(at(h)==null)o.add(h);
  return o;
 }
 public void placeSetup(int unitId,Hex h){
  Unit u=unit(unitId);
  if(phase!=Phase.SETUP_RUSSIAN&&phase!=Phase.SETUP_SWEDISH)throw new IllegalStateException("not setup");
  if(u.hex!=null)throw new IllegalStateException("already placed");
  if(!setupHexes(u.side).contains(h))throw new IllegalStateException("illegal setup hex "+h);
  u.hex=h;say(u.label()+" sets up at "+GameMap.name(h));
  if(setupPool(Side.RUSSIAN).isEmpty()&&phase==Phase.SETUP_RUSSIAN){phase=Phase.SETUP_SWEDISH;say("Swedish setup");}
  else if(setupPool(Side.SWEDISH).isEmpty()&&phase==Phase.SETUP_SWEDISH){phase=Phase.FIRE;active=Side.RUSSIAN;turn=1;say("Turn 1 — Russian fire");}
 }
 void checkSetupUnit(Unit u){
  Side want=phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:phase==Phase.SETUP_SWEDISH?Side.SWEDISH:null;
  if(want==null)throw new IllegalStateException("not setup");
  if(u.side!=want||!setupContingent(want).contains(u))throw new IllegalStateException("not a setup unit for "+want);
 }
 // Reposition an already placed setup unit to another legal empty hex.
 public void moveSetup(int unitId,Hex h){
  Unit u=unit(unitId);checkSetupUnit(u);
  if(u.hex==null)throw new IllegalStateException("not placed yet");
  if(!setupHexes(u.side).contains(h))throw new IllegalStateException("illegal setup hex "+h);
  say(u.label()+" setup moved "+GameMap.name(u.hex)+" → "+GameMap.name(h));u.hex=h;
 }
 // Take a placed setup unit back into the pool.
 public void unplaceSetup(int unitId){
  Unit u=unit(unitId);checkSetupUnit(u);
  if(u.hex==null)throw new IllegalStateException("not placed");
  say(u.label()+" taken back from "+GameMap.name(u.hex));u.hex=null;
 }
 // ---------- Fire ----------
 public boolean inRange(Unit a,Unit d){
  if(a.hex==null||d.hex==null)return false;
  if(a.hex.distance(d.hex)==1)return true;
  if(a.kind!=UnitKind.ARTILLERY||a.hex.distance(d.hex)!=2)return false;
  // 2-hex path through clear/water, no units
  for(Hex mid:a.hex.neighbors())if(mid.distance(d.hex)==1){
   Terrain t=GameMap.terrain(mid);
   if((t==Terrain.CLEAR||t==Terrain.WATER)&&at(mid)==null)return true;
  }
  return false;
 }
 public List<Unit> fireTargets(Side shooter){
  List<Unit> o=new ArrayList<>();
  for(Unit d:onMap(shooter.other())){if(phase==Phase.REACTION_FIRE&&!d.advancing)continue;for(Unit a:onMap(shooter))if(!a.fired&&inRange(a,d)){o.add(d);break;}}
  return o;
 }
 public List<Unit> eligibleShooters(Unit target,Side shooter){
  List<Unit> o=new ArrayList<>();
  for(Unit a:onMap(shooter))if(!a.fired&&inRange(a,target))o.add(a);
  return o;
 }
 public static CrtResult crt(int diff,int die){
  if(diff<-2)return CrtResult.AD;
  int col=Math.min(2,diff)+2;
  CrtResult[][] t={
   {CrtResult.AD,CrtResult.AD,CrtResult.AR,CrtResult.AR,CrtResult.EX},
   {CrtResult.AD,CrtResult.AR,CrtResult.AR,CrtResult.EX,CrtResult.DR},
   {CrtResult.AR,CrtResult.AR,CrtResult.EX,CrtResult.DR,CrtResult.DR},
   {CrtResult.AR,CrtResult.EX,CrtResult.DR,CrtResult.DR,CrtResult.DD},
   {CrtResult.EX,CrtResult.EX,CrtResult.DR,CrtResult.DD,CrtResult.DD},
   {CrtResult.DR,CrtResult.DR,CrtResult.DD,CrtResult.DD,CrtResult.DD}};
  return t[die-1][col];
 }
 public int fireDiff(List<Unit> attackers,Unit defender,boolean reaction){
  int sum=0;for(Unit a:attackers)sum+=a.fire;
  int def=defender.morale+(reaction?0:GameMap.terrain(defender.hex).fireDef);
  return sum-def;
 }
 public CrtResult fire(List<Integer> attackerIds,int defenderId){
  boolean reaction=phase==Phase.REACTION_FIRE;
  if(phase!=Phase.FIRE&&!reaction)throw new IllegalStateException("not fire phase");
  Unit def=unit(defenderId); List<Unit> atk=new ArrayList<>();
  Side shooter=reaction?active.other():active;
  if(def.side!=shooter.other())throw new IllegalStateException("target side");
  if(reaction&&!def.advancing)throw new IllegalStateException("reaction only vs advancing");
  for(int id:attackerIds){Unit a=unit(id);
   if(a.side!=shooter||a.fired||!inRange(a,def))throw new IllegalStateException("illegal shooter "+id);
   atk.add(a);}
  if(atk.isEmpty())throw new IllegalStateException("no shooters");
  for(Unit a:atk)a.fired=true;
  int diff=fireDiff(atk,def,reaction);int die=roll();CrtResult res=crt(diff,die);
  say((reaction?"Reaction fire":"Fire")+" on "+def.label()+" at "+GameMap.name(def.hex)+": diff "+diff+", die "+die+" → "+res);
  if(res==CrtResult.DR||res==CrtResult.DD){def.advancing=false;retreat(def,null);}
  checkVictory();return res;
 }
 // ---------- Movement ----------
 boolean adjacentEnemy(Hex h,Side s){for(Hex n:h.neighbors()){Unit u=at(n);if(u!=null&&u.side!=s)return true;}return false;}
 public Map<Hex,Integer> moveDestinations(Unit u){
  Map<Hex,Integer> dist=new HashMap<>();Map<Hex,Integer> out=new LinkedHashMap<>();
  if(u.hex==null||u.moved)return out;
  PriorityQueue<Hex> pq=new PriorityQueue<>(Comparator.comparingInt(h->dist.getOrDefault(h,99)));
  dist.put(u.hex,0);pq.add(u.hex);
  while(!pq.isEmpty()){Hex h=pq.poll();int c=dist.get(h);
   if(!h.equals(u.hex)&&adjacentEnemy(h,u.side))continue; // ZOC stop
   for(Hex n:h.neighbors()){
    if(GameMap.terrain(n)==Terrain.WATER)continue;
    Unit occ=at(n);if(occ!=null&&occ.side!=u.side)continue;
    int cost=(GameMap.road(h)&&GameMap.road(n))?1:GameMap.terrain(n).moveCost;
    int nc=c+cost;if(nc>u.move)continue;
    if(nc<dist.getOrDefault(n,99)){dist.put(n,nc);pq.add(n);}
   }
  }
  for(var e:dist.entrySet())if(!e.getKey().equals(u.hex)&&at(e.getKey())==null)out.put(e.getKey(),e.getValue());
  return out;
 }
 public void move(int unitId,Hex dest){
  if(phase!=Phase.MOVE&&phase!=Phase.NIGHT_MOVE)throw new IllegalStateException("not move phase");
  Unit u=unit(unitId);
  if(u.side!=active)throw new IllegalStateException("not active side");
  if(u.hex==null){enterFromOffMap(u,dest);return;}
  if(!moveDestinations(u).containsKey(dest))throw new IllegalStateException("illegal move "+dest);
  say(u.label()+" moves "+GameMap.name(u.hex)+" → "+GameMap.name(dest));
  u.hex=dest;u.moved=true;checkVictory();
 }
 public Map<Hex,Integer> entryDestinations(Unit u){
  Map<Hex,Integer> out=new LinkedHashMap<>();
  if(u.hex!=null||u.moved)return out;
  List<Hex> entries=u.side==Side.RUSSIAN?GameMap.RUSSIAN_ENTRY:List.of(GameMap.SWEDISH_ENTRY);
  for(Hex entry:entries){
   // virtual start: entering entry costs 1 (as if by road)
   Map<Hex,Integer> dist=new HashMap<>();PriorityQueue<Hex> pq=new PriorityQueue<>(Comparator.comparingInt(h->dist.getOrDefault(h,99)));
   Unit occ=at(entry);if(occ!=null&&occ.side!=u.side)continue;
   dist.put(entry,1);pq.add(entry);
   while(!pq.isEmpty()){Hex h=pq.poll();int c=dist.get(h);
    if(adjacentEnemy(h,u.side))continue;
    for(Hex n:h.neighbors()){
     if(GameMap.terrain(n)==Terrain.WATER)continue;
     Unit o=at(n);if(o!=null&&o.side!=u.side)continue;
     int cost=(GameMap.road(h)&&GameMap.road(n))?1:GameMap.terrain(n).moveCost;
     int nc=c+cost;if(nc>u.move)continue;
     if(nc<dist.getOrDefault(n,99)){dist.put(n,nc);pq.add(n);}
    }
   }
   for(var e:dist.entrySet())if(at(e.getKey())==null)out.put(e.getKey(),Math.min(e.getValue(),out.getOrDefault(e.getKey(),99)));
  }
  return out;
 }
 void enterFromOffMap(Unit u,Hex dest){
  if(!night)throw new IllegalStateException("off-map units enter only at night");
  if(u.side==Side.RUSSIAN&&nightEnteredRussian>=nightRussianAllowance)throw new IllegalStateException("Russian night allowance used");
  if(!entryDestinations(u).containsKey(dest))throw new IllegalStateException("illegal entry "+dest);
  u.hex=dest;u.moved=true;if(u.side==Side.RUSSIAN)nightEnteredRussian++;
  say(u.label()+" enters at "+GameMap.name(dest));checkVictory();
 }
 // ---------- Mark / Advance / Melee ----------
 public void toggleAdvancing(int unitId){
  if(phase!=Phase.MARK_ADVANCING)throw new IllegalStateException("not mark phase");
  Unit u=unit(unitId);
  if(u.side!=active||u.hex==null||u.kind==UnitKind.ARTILLERY)throw new IllegalStateException("cannot mark");
  if(!u.advancing&&!adjacentEnemy(u.hex,u.side))throw new IllegalStateException("must be adjacent to enemy");
  u.advancing=!u.advancing;say(u.label()+(u.advancing?" marked Advancing":" unmarked"));
 }
 public List<Hex> advanceDestinations(Unit u){
  List<Hex> o=new ArrayList<>();
  if(u.hex==null||u.advanced||u.side!=active)return o;
  boolean marked=u.advancing; boolean cav=u.kind==UnitKind.CAVALRY;
  if(!marked&&!cav)return o;
  for(Hex n:u.hex.neighbors()){
   Terrain t=GameMap.terrain(n);if(t==Terrain.WATER)continue;
   if(!marked&&t!=Terrain.CLEAR)continue; // cavalry advance only into clear
   // One attacker, one defender: a hex already containing a friendly unit
   // (including a pending-melee attacker) is illegal, even with an enemy
   // defender present. Check all occupants, not just at()'s first unit.
   boolean friendly=false;
   for(Unit occ:allAt(n))if(occ.side==u.side)friendly=true;
   if(friendly)continue;
   o.add(n);
  }
  return o;
 }
 public void advance(int unitId,Hex dest){
  if(phase!=Phase.ADVANCE)throw new IllegalStateException("not advance phase");
  Unit u=unit(unitId);
  if(!advanceDestinations(u).contains(dest))throw new IllegalStateException("illegal advance "+dest);
  Unit occ=null;for(Unit o:allAt(dest))if(o.side!=u.side){occ=o;break;}
  if(occ!=null&&pendingMelee.containsValue(occ.id))throw new IllegalStateException("defender already has an attacker");
  say(u.label()+" advances "+GameMap.name(u.hex)+" → "+GameMap.name(dest));
  u.hex=dest;u.advanced=true;
  if(occ!=null&&occ.side!=u.side)pendingMelee.put(u.id,occ.id);
  checkVictory();
 }
 public int meleeDiff(Unit atk,Unit def){return atk.morale-def.morale-GameMap.terrain(def.hex).meleeDef;}
 public CrtResult resolveMelee(int attackerId){
  if(phase!=Phase.MELEE)throw new IllegalStateException("not melee phase");
  Integer defId=pendingMelee.remove(attackerId);
  if(defId==null)throw new IllegalStateException("no such melee");
  Unit atk=unit(attackerId),def=unit(defId);
  if(atk.hex==null||def.hex==null||!atk.hex.equals(def.hex)){say("Melee fizzles (unit gone)");checkVictory();return CrtResult.EX;}
  int diff=meleeDiff(atk,def);int die=roll();CrtResult res=crt(diff,die);
  say("Melee "+atk.label()+" vs "+def.label()+" at "+GameMap.name(def.hex)+": diff "+diff+", die "+die+" → "+res);
  switch(res){
   case AD->{atk.hex=null;atk.advancing=false;say(atk.label()+" destroyed (off-map)");}
   case AR->retreat(atk,def);
   case EX->{atk.hex=null;def.hex=null;atk.advancing=false;def.advancing=false;say("Both destroyed (off-map)");}
   case DR->retreat(def,atk);
   case DD->{def.hex=null;def.advancing=false;say(def.label()+" destroyed (off-map)");}
  }
  // drop pending melees whose defender left / attacker gone handled at resolve
  checkVictory();return res;
 }
 // ---------- Retreat ----------
 // Legal retreat destinations (Simon ruling 2026-12-14, clarified):
 // 2 steps in the allowed directions, passing through friendly units.
 // If every 2-step hex is friendly-occupied (or blocked), the retreat
 // continues in the allowed directions through friendly units until an
 // empty hex is reached — it may be longer than 2 steps. Longer options
 // are offered only when no exact 2-step empty hex exists ("if needed").
 // No reachable empty hex: eliminated (off-map).
 public List<RetreatOption> retreatOptions(Unit u,Unit meleeOpponent){
  Hex from=u.hex;if(from==null)return List.of();
  int[] dirs=u.side==Side.RUSSIAN?new int[]{1,2}:new int[]{5,4}; // NE,SE / NW,SW
  record Node(Hex h,int steps){}
  List<RetreatOption> exact=new ArrayList<>(),extended=new ArrayList<>();
  Map<Hex,Hex> parent=new HashMap<>();
  Queue<Node> q=new ArrayDeque<>();q.add(new Node(from,0));
  Set<Hex> seen=new HashSet<>(Set.of(from));
  while(!q.isEmpty()){Node n=q.poll();
   // expand: always before 2 steps; beyond 2 only through friendly units
   Unit here=n.steps()==0?null:at(n.h());
   boolean throughFriendly=here!=null&&here.side==u.side;
   if(n.steps()>=2&&!throughFriendly)continue;
   if(n.steps()>=12)continue;
   for(int d:dirs){Hex nx=n.h().dir(d);
    if(!nx.onMap())continue;
    if(GameMap.terrain(nx)==Terrain.WATER)continue;
    if(retreatZocBlocked(nx,u,meleeOpponent))continue;
    Unit occ=at(nx);
    if(occ!=null&&occ.side!=u.side&&occ!=meleeOpponent)continue;
    if(seen.add(nx)){
     parent.put(nx,n.h());
     int steps=n.steps()+1;
     if(occ==null&&steps>=2){
      List<Hex> path=new ArrayList<>(List.of(nx));
      for(Hex cur=nx;parent.containsKey(cur);cur=parent.get(cur))path.add(0,parent.get(cur));
      (steps==2?exact:extended).add(new RetreatOption(nx,List.copyOf(path)));
     }
     q.add(new Node(nx,steps));
    }
   }
  }
  return exact.isEmpty()?extended:exact;
 }
 void retreat(Unit u,Unit meleeOpponent){
  Hex from=u.hex;if(from==null)return;
  List<RetreatOption> options=retreatOptions(u,meleeOpponent);
  lastRetreatOptions=List.copyOf(options);
  List<Hex> dests=options.stream().map(RetreatOption::dest).toList();
  Hex dest;
  if(retreatChooser!=null&&!options.isEmpty())dest=retreatChooser.choose(this,u,dests,List.of());
  else dest=options.isEmpty()?null:options.get(0).dest();
  Hex chosenDest=dest;
  if(dest!=null&&options.stream().noneMatch(o->o.dest().equals(chosenDest)))
   dest=options.isEmpty()?null:options.get(0).dest();
  u.advancing=false;
  if(dest==null){u.hex=null;say(u.label()+" cannot retreat — eliminated (off-map) from "+GameMap.name(from));}
  else{u.hex=dest;say(u.label()+" retreats "+GameMap.name(from)+" → "+GameMap.name(dest));}
 }
 boolean retreatZocBlocked(Hex h,Unit u,Unit meleeOpponent){
  for(Hex n:h.neighbors()){Unit e=at(n);
   if(e!=null&&e.side!=u.side&&e!=meleeOpponent&&!e.advancing)return true;}
  return false;
 }
 public boolean retreatSafe(Unit u){
  if(u.hex==null)return true;
  // fast existence check equivalent to !retreatOptions(u,null).isEmpty():
  // exact 2-step empty hex, else extended through friendly units.
  Map<Hex,Unit> occ=new HashMap<>();
  for(Unit x:units)if(x.hex!=null)occ.putIfAbsent(x.hex,x);
  int[] dirs=u.side==Side.RUSSIAN?new int[]{1,2}:new int[]{5,4};
  java.util.function.Predicate<Hex> enterable=h->{
   if(!h.onMap()||GameMap.terrain(h)==Terrain.WATER)return false;
   Unit o=occ.get(h);if(o!=null&&o.side!=u.side)return false;
   for(Hex n:h.neighbors()){Unit e=occ.get(n);
    if(e!=null&&e.side!=u.side&&!e.advancing)return false;}
   return true;};
  Set<Hex> frontier=new HashSet<>(Set.of(u.hex));
  for(int step=1;step<=12;step++){
   Set<Hex> next=new HashSet<>();
   for(Hex h:frontier)for(int d:dirs){Hex nx=h.dir(d);if(enterable.test(nx))next.add(nx);}
   if(step>=2)for(Hex h:next)if(!occ.containsKey(h))return true;
   if(step>=2)next.removeIf(h->!occ.containsKey(h)); // pass only through friendly beyond 2
   if(next.isEmpty())return false;
   frontier=next;
  }
  return false;
 }
 // ---------- Phase flow ----------
 void resetFlags(Side s){for(Unit u:units)if(u.side==s){u.fired=false;u.moved=false;u.advanced=false;}}
 public void endPhase(){
  if(phase==Phase.GAME_OVER)return;
  switch(phase){
   case SETUP_RUSSIAN,SETUP_SWEDISH->throw new IllegalStateException("finish setup first");
   case FIRE->{phase=Phase.MOVE;say(active.label()+" move");}
   case MOVE->{
     if(night){endNightMove();}
     else{phase=Phase.MARK_ADVANCING;say(active.label()+" mark advancing");}
   }
   case MARK_ADVANCING->{for(Unit u:units)if(u.side!=active)u.fired=false;phase=Phase.REACTION_FIRE;say(active.other().label()+" reaction fire");}
   case REACTION_FIRE->{phase=Phase.ADVANCE;say(active.label()+" advance");}
   case ADVANCE->{phase=Phase.MELEE;say("Resolve melee ("+pendingMelee.size()+")");}
   case MELEE->{
     if(!pendingMelee.isEmpty())throw new IllegalStateException("resolve all melees first");
     for(Unit u:units)u.advancing=false;
     if(active==Side.RUSSIAN){active=Side.SWEDISH;resetFlags(active);phase=Phase.FIRE;say("Turn "+turn+" — Swedish fire");}
     else endTurn();
   }
   case NIGHT_MOVE->endNightMove();
   case GAME_OVER->{}
  }
 }
 void endNightMove(){
  if(active==Side.RUSSIAN){active=Side.SWEDISH;resetFlags(active);phase=Phase.NIGHT_MOVE;say("Night — Swedish move / reinforcements");}
  else{night=false;turn=4;active=Side.RUSSIAN;resetFlags(active);phase=Phase.FIRE;say("Turn 4 — Russian fire");}
 }
 void endTurn(){
  if(turn==3){
   night=true;active=Side.RUSSIAN;resetFlags(active);
   int off=offMap(Side.RUSSIAN).size();nightRussianAllowance=(off+1)/2;nightEnteredRussian=0;
   phase=Phase.NIGHT_MOVE;
   say("Night turn — Russian move (may enter "+nightRussianAllowance+" of "+off+" off-map units)");
  }else if(turn>=6){
   int ru=onMap(Side.RUSSIAN).size(),se=onMap(Side.SWEDISH).size();
   phase=Phase.GAME_OVER;
   if(gradedVictory){
    victoryPoints=gradedPoints();victoryLevel=gradedLevelName(victoryPoints);
    int lvl=gradedLevelIndex(victoryPoints);
    if(lvl>0)winner=Side.RUSSIAN;else if(lvl<0)winner=Side.SWEDISH;else draw=true;
    say("Game end (graded): VP differential "+victoryPoints+" — "+victoryLevel
     +" (units RU "+ru+" vs SE "+se+", Ruona "+hexPoints(GameMap.RUONA)
     +", Salmi "+hexPoints(GameMap.SALMI)+")");
   }
   else if(se>=ru){winner=Side.SWEDISH;say("Game end: Swedish "+se+" units vs Russian "+ru+" — Swedish win");}
   else{draw=true;say("Game end: Swedish "+se+" units vs Russian "+ru+" — draw");}
  }else{
   turn++;active=Side.RUSSIAN;resetFlags(active);phase=Phase.FIRE;say("Turn "+turn+" — Russian fire");
  }
 }
 // ---------- Save / load ----------
 public String save(){
  StringBuilder b=new StringBuilder();
  b.append(phase).append(' ').append(active).append(' ').append(turn).append(' ').append(night).append(' ')
   .append(nightRussianAllowance).append(' ').append(nightEnteredRussian)
   .append(' ').append(gradedVictory?1:0).append(' ').append(gradedProfile).append(' ').append(gradedHandicap).append('\n');
  for(Unit u:units)b.append(u.id).append(' ').append(u.hex==null?"-":u.hex.q()+","+u.hex.r()).append(' ')
   .append(u.advancing?1:0).append(u.fired?1:0).append(u.moved?1:0).append(u.advanced?1:0).append('\n');
  for(var e:pendingMelee.entrySet())b.append("M ").append(e.getKey()).append(' ').append(e.getValue()).append('\n');
  return b.toString();
 }
 public static Engine load(String s,long seed){
  Engine e=new Engine(seed);String[] lines=s.strip().split("\n");
  String[] h=lines[0].split(" ");
  e.phase=Phase.valueOf(h[0]);e.active=Side.valueOf(h[1]);e.turn=Integer.parseInt(h[2]);e.night=Boolean.parseBoolean(h[3]);
  e.nightRussianAllowance=Integer.parseInt(h[4]);e.nightEnteredRussian=Integer.parseInt(h[5]);
  if(h.length>7){e.gradedVictory=h[6].equals("1");e.gradedProfile=Integer.parseInt(h[7]);}
  if(h.length>8)e.gradedHandicap=Integer.parseInt(h[8]);
  for(int i=1;i<lines.length;i++){
   String[] p=lines[i].split(" ");
   if(p[0].equals("M")){e.pendingMelee.put(Integer.parseInt(p[1]),Integer.parseInt(p[2]));continue;}
   Unit u=e.unit(Integer.parseInt(p[0]));
   if(!p[1].equals("-")){String[] qr=p[1].split(",");u.hex=new Hex(Integer.parseInt(qr[0]),Integer.parseInt(qr[1]));}
   u.advancing=p[2].charAt(0)=='1';u.fired=p[2].charAt(1)=='1';u.moved=p[2].charAt(2)=='1';u.advanced=p[2].charAt(3)=='1';
  }
  e.say("Game loaded");return e;
 }
}
