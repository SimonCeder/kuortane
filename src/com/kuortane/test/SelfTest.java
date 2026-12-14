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
  Hex[] se={new Hex(5,2),new Hex(6,2),new Hex(2,4),new Hex(4,3),new Hex(3,3),new Hex(4,2)};
  pool=e.setupPool(Side.SWEDISH);
  for(int i=0;i<pool.size();i++)e.placeSetup(pool.get(i).id,se[i]);
  return e;
 }
 public static void main(String[] args){
  // map
  ok(GameMap.RUSSIAN_SETUP.size()==9,"9 Russian setup hexes");
  ok(GameMap.terrain(GameMap.SALMI)==Terrain.VILLAGE,"Salmi village");
  ok(GameMap.terrain(new Hex(5,2))==Terrain.FORTIFICATION,"fort");
  ok(GameMap.terrain(new Hex(0,4))==Terrain.WATER,"water");
  ok(new Hex(5,2).neighbors().contains(new Hex(6,2)),"adjacency");
  ok(new Hex(2,4).distance(new Hex(7,3))>3,"distance");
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
  art.hex=new Hex(6,3);tgt.hex=new Hex(4,3); // via 5,3 clear
  ok(a.inRange(art,tgt),"artillery 2-hex clear LOS");
  tgt.hex=new Hex(4,2);ok(!a.inRange(art,tgt)||art.hex.distance(tgt.hex)==2,"artillery geometry");
  // movement ZOC + road + terrain cost
  Engine m=setupGame();m.phase=Phase.MOVE;
  Unit cav=m.unit(8);cav.hex=new Hex(7,3); // Ruona road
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
  Engine rt2=setupGame();Unit rv=rt2.unit(0);rv.hex=new Hex(4,3);
  for(Unit u:rt2.units)if(u!=rv)u.hex=null;
  Unit sa=rt2.unit(11);sa.hex=new Hex(3,3);rt2.phase=Phase.FIRE;rt2.active=Side.SWEDISH;
  // brigade fire2 - morale3 - clear0 = -1 die6 DR
  rt2.scriptDice(6);rt2.fire(List.of(11),0);
  ok(rv.hex==null||rv.hex.q()>4,"Russian retreats east/off, got "+rv.hex);
  // night + victory flow via phase machine (no actions)
  Engine n=setupGame();
  int guard=0;
  while(n.phase!=Phase.GAME_OVER&&guard++<100)n.endPhase();
  ok(n.phase==Phase.GAME_OVER,"game ends");
  ok(n.winner==Side.SWEDISH||n.draw,"no Salmi -> Swedish/draw, winner="+n.winner+" draw="+n.draw);
  // Salmi victory
  Engine v=setupGame();Unit rus=v.unit(8);rus.hex=new Hex(3,4);v.phase=Phase.MOVE;v.active=Side.RUSSIAN;rus.moved=false;
  // clear Salmi occupant
  Unit occ=v.at(GameMap.SALMI);if(occ!=null)occ.hex=new Hex(1,3);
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
  c.hex=new Hex(6,3);cv.phase=Phase.ADVANCE;cv.active=Side.RUSSIAN;
  ok(cv.advanceDestinations(c).contains(new Hex(5,3)),"cavalry clear advance");
  ok(!cv.advanceDestinations(c).contains(new Hex(5,4)),"cavalry no forest advance unmarked");
  System.out.println("SelfTest "+checks+" checks PASS");
 }
}
