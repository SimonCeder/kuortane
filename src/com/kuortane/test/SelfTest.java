package com.kuortane.test;
import com.kuortane.core.*;
import java.util.*;
public final class SelfTest{
 static int checks=0;
 static void ok(boolean c,String msg){checks++;if(!c)throw new AssertionError(msg);}
 static Engine setupGame(){
  Engine e=new Engine(1);
  // Russians on setup hexes, Swedish defensive
  List<Hex> ru=new ArrayList<>(GameMap.RUSSIAN_SETUP);
  var pool=e.setupPool(Side.RUSSIAN);
  for(int i=0;i<pool.size();i++)e.placeSetup(pool.get(i).id,ru.get(i));
  Hex[] se={new Hex(7,3),new Hex(8,3),new Hex(3,6),new Hex(6,3),new Hex(4,3),new Hex(3,4)};
  pool=e.setupPool(Side.SWEDISH);
  for(int i=0;i<pool.size();i++)e.placeSetup(pool.get(i).id,se[i]);
  return e;
 }
 public static void main(String[] args){
  // map
  ok(GameMap.RUSSIAN_SETUP.size()==9,"9 Russian setup hexes");
  ok(GameMap.terrain(GameMap.SALMI)==Terrain.VILLAGE,"Salmi village");
  ok(GameMap.terrain(new Hex(7,3))==Terrain.FORTIFICATION&&GameMap.terrain(new Hex(8,3))==Terrain.FORTIFICATION,"forts");
  ok(GameMap.terrain(new Hex(0,5))==Terrain.WATER,"water");
  int hexCount=0;for(int q=0;q<14;q++)for(int r=0;r<7;r++)if(new Hex(q,r).onMap())hexCount++;
  ok(hexCount==95,"95 hexes, got "+hexCount);
  ok(GameMap.SWEDISH_SETUP.size()==63,"63 Swedish setup hexes, got "+GameMap.SWEDISH_SETUP.size());
  ok(GameMap.SWEDISH_SETUP.contains(GameMap.RUONA)&&!GameMap.RUSSIAN_SETUP.contains(GameMap.RUONA),"Ruona Swedish side");
  ok(GameMap.RUSSIAN_SETUP.stream().allMatch(GameMap::road),"Russian setup all road");
  ok(new Hex(7,3).neighbors().contains(new Hex(8,3)),"adjacency");
  ok(GameMap.RUONA.distance(GameMap.SALMI)==7,"Ruona-Salmi 7, got "+GameMap.RUONA.distance(GameMap.SALMI));
  // CRT exact
  ok(Engine.crt(-3,6)==CrtResult.AD,"auto AD");
  ok(Engine.crt(-2,1)==CrtResult.AD&&Engine.crt(2,6)==CrtResult.DD&&Engine.crt(0,3)==CrtResult.EX,"crt corners");
  ok(Engine.crt(5,6)==CrtResult.DD,"crt clamp high");
  // setup
  Engine e=setupGame();
  ok(e.phase==Phase.FIRE&&e.active==Side.RUSSIAN&&e.turn==1,"after setup Russian fire");
  ok(e.onMap(Side.RUSSIAN).size()==9&&e.onMap(Side.SWEDISH).size()==6,"setup counts");
  ok(e.offMap(Side.RUSSIAN).size()==2&&e.offMap(Side.SWEDISH).size()==2,"reserves");
  // illegal setup
  Engine e2=new Engine(1);boolean threw=false;
  try{e2.placeSetup(0,new Hex(0,0));}catch(Exception ex){threw=true;}ok(threw,"illegal setup rejected");
  // fire: place adjacent manually
  Engine f=setupGame();
  Unit ru=f.unit(0),se=f.unit(11);ru.hex=new Hex(4,2);se.hex=new Hex(3,2); // forest
  ok(f.inRange(ru,se),"adjacent range");
  ok(f.fireDiff(List.of(ru),se,false)==1-3-1,"fire diff terrain");
  f.scriptDice(6);CrtResult r=f.fire(List.of(0),11);
  ok(r==CrtResult.AD,"fire diff -3 auto AD (no effect in fire)");
  // artillery range 2 through clear
  Engine a=setupGame();Unit art=a.unit(10),tgt=a.unit(11);
  art.hex=new Hex(8,4);tgt.hex=new Hex(6,4); // via 7,4 clear
  ok(a.inRange(art,tgt),"artillery 2-hex clear LOS");
  tgt.hex=new Hex(4,2);ok(!a.inRange(art,tgt)||art.hex.distance(tgt.hex)==2,"artillery geometry");
  // movement ZOC + road + terrain cost
  Engine m=setupGame();m.phase=Phase.MOVE;
  Unit cav=m.unit(8);cav.hex=GameMap.RUONA;
  var dests=m.moveDestinations(cav);
  ok(!dests.isEmpty(),"cavalry destinations");
  for(Hex h:dests.keySet())ok(GameMap.terrain(h)!=Terrain.WATER,"no water move");
  // retreat directions: Swedish unit forced retreat west
  Engine rt=setupGame();Unit victim=rt.unit(11);victim.hex=new Hex(6,3);
  // clear surroundings
  for(Unit u:rt.units)if(u!=victim)u.hex=null;
  Unit attacker=rt.unit(0);attacker.hex=new Hex(7,3);
  rt.phase=Phase.FIRE;rt.active=Side.RUSSIAN;attacker.fired=false;
  // fire diff 1-3-0=-2 die6 = DR
  rt.scriptDice(6);rt.fire(List.of(0),11);
  ok(victim.hex==null||victim.hex.q()<6,"Swedish retreats west/off, got "+victim.hex);
  // Russian retreat east
  Engine rt2=setupGame();Unit rv=rt2.unit(0);rv.hex=new Hex(6,3);
  for(Unit u:rt2.units)if(u!=rv)u.hex=null;
  Unit sa=rt2.unit(11);sa.hex=new Hex(5,3);rt2.phase=Phase.FIRE;rt2.active=Side.SWEDISH;
  // brigade fire2 - morale3 - clear0 = -1 die6 DR
  rt2.scriptDice(6);rt2.fire(List.of(11),0);
  ok(rv.hex==null||rv.hex.q()>6,"Russian retreats east/off, got "+rv.hex);
  // night + victory flow via phase machine (no actions)
  Engine n=setupGame();
  int guard=0;
  while(n.phase!=Phase.GAME_OVER&&guard++<100)n.endPhase();
  ok(n.phase==Phase.GAME_OVER,"game ends");
  ok(n.winner==Side.SWEDISH||n.draw,"no Salmi -> Swedish/draw, winner="+n.winner+" draw="+n.draw);
  // Salmi victory
  Engine v=setupGame();Unit rus=v.unit(8);rus.hex=new Hex(3,5);v.phase=Phase.MOVE;v.active=Side.RUSSIAN;rus.moved=false;
  // clear Salmi occupant
  Unit occ=v.at(GameMap.SALMI);if(occ!=null)occ.hex=new Hex(1,4);
  if(v.moveDestinations(rus).containsKey(GameMap.SALMI)){v.move(8,GameMap.SALMI);ok(v.winner==Side.RUSSIAN,"Salmi win");}
  // save/load roundtrip
  Engine s=setupGame();String saved=s.save();Engine loaded=Engine.load(saved,9);
  ok(loaded.onMap(Side.RUSSIAN).size()==9&&loaded.phase==s.phase,"save/load");
  // advancing + melee
  Engine am=setupGame();Unit atk=am.unit(0),def=am.unit(14);
  for(Unit u:am.units)if(u!=atk&&u!=def)u.hex=null;
  atk.hex=new Hex(5,3);def.hex=new Hex(4,3);am.phase=Phase.MARK_ADVANCING;am.active=Side.RUSSIAN;
  am.toggleAdvancing(0);ok(atk.advancing,"marked");
  am.endPhase();ok(am.phase==Phase.REACTION_FIRE,"reaction phase");
  am.endPhase();ok(am.phase==Phase.ADVANCE,"advance phase");
  am.advance(0,new Hex(4,3));ok(am.pendingMelee.containsKey(0),"melee pending");
  am.endPhase();am.scriptDice(4);CrtResult mr=am.resolveMelee(0);
  ok(mr!=null&&am.pendingMelee.isEmpty(),"melee resolved "+mr);
  // cavalry advance into clear without marker
  Engine cv=setupGame();Unit c=cv.unit(8);
  for(Unit u:cv.units)if(u!=c)u.hex=null;
  c.hex=new Hex(7,4);cv.phase=Phase.ADVANCE;cv.active=Side.RUSSIAN;
  ok(cv.advanceDestinations(c).contains(new Hex(6,4)),"cavalry clear advance");
  ok(!cv.advanceDestinations(c).contains(new Hex(7,5)),"cavalry no forest advance unmarked");

  // Nisous Lake (10,3) is water, not a setup hex
  ok(GameMap.terrain(GameMap.NISOUS)==Terrain.WATER,"Nisous Lake water");
  ok(!GameMap.RUSSIAN_SETUP.contains(GameMap.NISOUS),"Nisous not setup");
  Engine nw=setupGame();Unit nc=nw.unit(8);
  for(Unit u:nw.units)if(u!=nc)u.hex=null;
  nc.hex=new Hex(9,3);nw.phase=Phase.MOVE;nw.active=Side.RUSSIAN;nc.moved=false;
  ok(!nw.moveDestinations(nc).containsKey(GameMap.NISOUS),"cannot move into Nisous");
  // one attacker, one defender: second attacker prohibited, both sides
  // (regression: at() first-unit bug let Swedes pile on, blocked Russians)
  for(Side side:new Side[]{Side.RUSSIAN,Side.SWEDISH}){
   Engine ma=setupGame();
   int a1=side==Side.RUSSIAN?0:11, a2=side==Side.RUSSIAN?1:12, df=side==Side.RUSSIAN?14:0;
   for(Unit u:ma.units)if(u.id!=a1&&u.id!=a2&&u.id!=df)u.hex=null;
   ma.unit(a1).hex=new Hex(5,3);ma.unit(a2).hex=new Hex(4,2);ma.unit(df).hex=new Hex(4,3);
   if(side==Side.SWEDISH){ma.unit(a1).hex=new Hex(3,3);}
   ma.phase=Phase.MARK_ADVANCING;ma.active=side;
   ma.toggleAdvancing(a1);ma.toggleAdvancing(a2);
   ma.endPhase();ma.endPhase();ok(ma.phase==Phase.ADVANCE,side+" multi-attacker advance phase");
   ok(ma.advanceDestinations(ma.unit(a1)).contains(new Hex(4,3)),side+" first attacker may advance");
   ma.advance(a1,new Hex(4,3));
   ok(!ma.advanceDestinations(ma.unit(a2)).contains(new Hex(4,3)),side+" second attacker prohibited");
   boolean threw2=false;try{ma.advance(a2,new Hex(4,3));}catch(Exception ex){threw2=true;}
   ok(threw2,side+" second advance rejected");
   ok(ma.pendingMelee.size()==1&&ma.pendingMelee.get(a1)==df,side+" exactly one pending melee vs defender");
   ma.endPhase();ma.scriptDice(3);
   ma.resolveMelee(a1);
   ok(ma.pendingMelee.isEmpty(),side+" melee resolved");
  }
  // terrain: tree icon decides (Simon), matches dominant colour.
  // Edge hexes verified against printed map: no tree icon -> clear,
  // tree icons present -> forest.
  for(int[] h:new int[][]{{5,0},{6,0},{5,2},{1,3},{3,3},{2,4},{6,2},{6,3},{8,4},{9,5}})
   ok(GameMap.terrain(new Hex(h[0],h[1]))==Terrain.CLEAR,"icon-clear ("+h[0]+","+h[1]+")");
  for(int[] h:new int[][]{{2,3},{5,3},{5,4},{9,6},{13,5}})
   ok(GameMap.terrain(new Hex(h[0],h[1]))==Terrain.FOREST,"icon-forest ("+h[0]+","+h[1]+")");
  ok(GameMap.road(new Hex(9,5))&&GameMap.road(new Hex(12,4)),"road through (9,5)/(12,4)");
  // Salmi ruling: advance into occupied Salmi does not win; must win melee.
  for(int die:new int[]{6,1}){ // diff +1: die6=DD defender destroyed -> win; die1=AR attacker retreats -> no win
   Engine sv=setupGame();Unit sa2=sv.unit(0),sd=sv.unit(16); // line morale3 vs militia morale1, village meleeDef1
   for(Unit u:sv.units)if(u!=sa2&&u!=sd)u.hex=null;
   sa2.hex=new Hex(3,5);sd.hex=GameMap.SALMI;
   sv.phase=Phase.MARK_ADVANCING;sv.active=Side.RUSSIAN;
   sv.toggleAdvancing(0);sv.endPhase();sv.endPhase();
   sv.advance(0,GameMap.SALMI);
   ok(sv.winner==null,"advance into occupied Salmi no instant win (die "+die+")");
   ok(sv.pendingMelee.get(0)==16,"Salmi melee pending");
   sv.endPhase();sv.scriptDice(die);sv.resolveMelee(0);
   if(die==6)ok(sv.winner==Side.RUSSIAN&&sv.phase==Phase.GAME_OVER,"win melee, take Salmi -> Russian win");
   else ok(sv.winner==null,"attacker repulsed from Salmi -> no win");
  }
  // advance into empty Salmi wins
  Engine ev=setupGame();Unit ea=ev.unit(0);
  for(Unit u:ev.units)if(u!=ea)u.hex=null;
  ea.hex=new Hex(3,5);ev.phase=Phase.ADVANCE;ev.active=Side.RUSSIAN;ea.advancing=true;
  ev.advance(0,GameMap.SALMI);
  ok(ev.winner==Side.RUSSIAN,"advance into empty Salmi wins");
  // setup selection support: place out of order, move, remove, replace
  Engine su=new Engine(1);
  su.placeSetup(10,new Hex(9,0)); // artillery first, chosen from list
  ok(su.unit(10).hex.equals(new Hex(9,0))&&su.setupPool(Side.RUSSIAN).size()==8,"setup out-of-order place");
  su.moveSetup(10,new Hex(9,1));
  ok(su.unit(10).hex.equals(new Hex(9,1)),"setup move placed unit");
  su.unplaceSetup(10);
  ok(su.unit(10).hex==null&&su.setupPool(Side.RUSSIAN).size()==9,"setup remove back to pool");
  su.placeSetup(8,new Hex(10,2)); // cavalry next
  boolean threw3=false;try{su.moveSetup(8,new Hex(0,0));}catch(Exception ex){threw3=true;}
  ok(threw3,"setup move to illegal hex rejected");
  boolean threw4=false;try{su.unplaceSetup(11);}catch(Exception ex){threw4=true;}
  ok(threw4,"setup remove other side rejected");
  // retreat options: paths exposed, chooser pick honoured, full 2 steps only
  Engine ro=setupGame();Unit rvictim=ro.unit(11);rvictim.hex=new Hex(6,3);
  for(Unit u:ro.units)if(u!=rvictim)u.hex=null;
  Unit ratt=ro.unit(0);ratt.hex=new Hex(7,3);
  ro.phase=Phase.FIRE;ro.active=Side.RUSSIAN;ratt.fired=false;
  List<Hex> seenOpts=new ArrayList<>();
  ro.retreatChooser=(eng,u,exact,shorter)->{
   seenOpts.addAll(exact);
   ok(!eng.lastRetreatOptions.isEmpty(),"retreat options exposed");
   for(var o:eng.lastRetreatOptions){
    ok(o.path().size()==3&&o.path().get(0).equals(new Hex(6,3))&&o.path().get(2).equals(o.dest()),
     "retreat path from..dest "+o.path());
    ok(o.dest().q()<6,"retreat dest west "+o.dest());
   }
   return exact.get(exact.size()-1); // pick last, as a map click would
  };
  ro.scriptDice(6);ro.fire(List.of(0),11); // diff -2 die6 DR
  ok(seenOpts.size()>=2,"multiple retreat options, got "+seenOpts);
  ok(rvictim.hex!=null&&rvictim.hex.equals(seenOpts.get(seenOpts.size()-1)),
   "retreat chooser pick applied, got "+rvictim.hex);
  // Retreat through friendly units (Simon clarification): all exact
  // 2-step hexes friendly-occupied -> retreat continues beyond 2 steps
  // through them to an empty hex; not eliminated, no partial retreat.
  Engine ro2=setupGame();Unit rv2=ro2.unit(11);rv2.hex=new Hex(6,3);
  for(Unit u:ro2.units)if(u!=rv2)u.hex=null;
  Unit ra2=ro2.unit(0);ra2.hex=new Hex(7,3);
  ro2.unit(12).hex=new Hex(4,2);ro2.unit(14).hex=new Hex(4,3);ro2.unit(15).hex=new Hex(4,4);
  ro2.phase=Phase.FIRE;ro2.active=Side.RUSSIAN;ra2.fired=false;
  ro2.retreatChooser=(eng,u,exact,shorter)->exact.get(0);
  ro2.scriptDice(6);ro2.fire(List.of(0),11); // diff -2 die6 DR
  ok(rv2.hex!=null&&rv2.hex.q()==3,"retreat through friendly beyond 2 steps, got "+rv2.hex);
  ok(!ro2.lastRetreatOptions.isEmpty()&&ro2.lastRetreatOptions.stream().allMatch(o->o.path().size()==4),
   "extended retreat paths are 3 steps: "+ro2.lastRetreatOptions);
  ok(ro2.retreatSafe(rv2),"retreatSafe sees extended retreat");
  // No reachable empty hex at all -> eliminated (off-map), no choice.
  Engine ro3=setupGame();Unit rv3=ro3.unit(11);rv3.hex=new Hex(1,3);
  for(Unit u:ro3.units)if(u!=rv3)u.hex=null;
  Unit ra3=ro3.unit(0);ra3.hex=new Hex(2,3);
  ro3.phase=Phase.FIRE;ro3.active=Side.RUSSIAN;ra3.fired=false;
  boolean[] chooserCalled={false};
  ro3.retreatChooser=(eng,u,exact,shorter)->{chooserCalled[0]=true;return exact.isEmpty()?null:exact.get(0);};
  ro3.scriptDice(6);ro3.fire(List.of(0),11);
  ok(rv3.hex==null,"no retreat hex -> eliminated/off-map, got "+rv3.hex);
  ok(ro3.lastRetreatOptions.isEmpty(),"no retreat options offered when impossible");
  ok(!chooserCalled[0],"no retreat choice when elimination is forced");
  ok(ro3.log.stream().anyMatch(l->l.contains("eliminated")),"elimination logged");
  // Graded-victory variant (Simon's scheme): 1 VP/unit remaining,
  // Ruona 2 / Salmi 3 VP to holder; differential, Salmi not instant.
  Engine gv=setupGame();gv.gradedVictory=true;
  for(Unit u:gv.units)u.hex=null;
  gv.unit(0).hex=GameMap.SALMI;      // RU +3
  gv.unit(1).hex=GameMap.RUONA;      // RU +2
  gv.unit(11).hex=GameMap.JYLHA;     // no VP
  gv.unit(12).hex=new Hex(7,3); // no VP
  // units 2 vs 2 diff 0 -> differential 5
  ok(gv.gradedPoints()==5,"graded VP diff 3+2=5, got "+gv.gradedPoints());
  gv.gradedProfile=1;ok(gv.gradedPoints()==4,"graded 2/2 diff 4, got "+gv.gradedPoints());
  gv.gradedProfile=2;ok(gv.gradedPoints()==6,"graded 3/3 diff 6, got "+gv.gradedPoints());
  gv.gradedProfile=0;
  ok(Engine.gradedLevelIndex(5)==2&&Engine.gradedLevelIndex(2)==1
   &&Engine.gradedLevelIndex(0)==0&&Engine.gradedLevelIndex(-2)==-1
   &&Engine.gradedLevelIndex(-5)==-2,"graded level thresholds");
  gv.phase=Phase.ADVANCE;gv.active=Side.RUSSIAN;gv.unit(0).hex=new Hex(3,5);
  gv.unit(0).advancing=true;gv.advance(0,GameMap.SALMI);
  ok(gv.winner==null&&gv.phase!=Phase.GAME_OVER,"graded: taking Salmi does not end game");
  // end of turn 6 decides by VP differential
  Engine ge=setupGame();ge.gradedVictory=true;
  for(Unit u:ge.units)u.hex=null;
  ge.unit(0).hex=GameMap.SALMI;ge.unit(11).hex=new Hex(0,0);ge.unit(12).hex=new Hex(0,1);
  ge.turn=6;ge.phase=Phase.MELEE;ge.active=Side.SWEDISH;ge.endPhase();
  // diff: units 1-2=-1, Salmi +3 -> 2 = Russian minor
  ok(ge.phase==Phase.GAME_OVER&&ge.winner==Side.RUSSIAN&&ge.victoryPoints==2,
   "graded end diff 2 RU minor, got "+ge.victoryPoints+" "+ge.victoryLevel);
  ge.gradedHandicap=2;
  ok(ge.gradedPoints()==0&&Engine.gradedLevelIndex(ge.gradedPoints())==0,
   "handicap 2 centres diff 2 to draw");
  // faithful default unchanged: Salmi still instant, flag off by default
  ok(!new Engine(1).gradedVictory,"graded variant default off");
  Engine gl=Engine.load(gv.save(),5);
  ok(gl.gradedVictory&&gl.gradedProfile==gv.gradedProfile,"save/load keeps graded flag");
  System.out.println("SelfTest "+checks+" checks PASS");
 }
}
