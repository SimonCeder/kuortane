package com.kuortane.ai;
import com.kuortane.core.*;
import java.util.*;
public final class KuortaneAi{
 public enum Difficulty{ NORMAL,HARD }
 public final Difficulty diff; public Evaluator eval=new Evaluator();
 // Russian tuning defaults (correct 95-hex board); Swedish keeps base weights.
 public static final double RUSSIAN_TEMPO=1.2;
 public Side side;
 public KuortaneAi forSide(Side s){side=s;if(s==Side.RUSSIAN){eval.tempo=RUSSIAN_TEMPO;eval.spearW=2.0;eval.countEarly=16;}return this;}
 final Random rng; public boolean heuristicSetupOnly=false;
 public double markThresh=0.3, advanceThresh=0.2; // aggression thresholds
 public int setupCandidates=0, setupGames=0; // 0 = difficulty default
 public KuortaneAi(Difficulty d,long seed){diff=d;rng=new Random(seed);}
 public KuortaneAi(Difficulty d,long seed,double tempo){this(d,seed);eval.tempo=tempo;}

 void installRetreatChooser(Engine e){
  e.retreatChooser=(eng,u,exact,shorter)->{
   List<Hex> opts=!exact.isEmpty()?exact:shorter;Hex best=null;double bs=-1e9;
   for(Hex h:opts){Engine c=eng.copy();Unit cu=c.unit(u.id);cu.hex=h;double s=eval.forSide(c,u.side)+rng.nextDouble()*0.01;
    if(s>bs){bs=s;best=h;}}
   return best;
  };
 }
 public void act(Engine e){
  installRetreatChooser(e);
  switch(e.phase){
   case SETUP_RUSSIAN->doSetup(e,Side.RUSSIAN);
   case SETUP_SWEDISH->doSetup(e,Side.SWEDISH);
   case FIRE,REACTION_FIRE->doFire(e);
   case MOVE,NIGHT_MOVE->doMove(e);
   case MARK_ADVANCING->doMark(e);
   case ADVANCE->doAdvance(e);
   case MELEE->doMelee(e);
   case GAME_OVER->{}
  }
 }
 // ---------- setup search ----------
 void doSetup(Engine e,Side side){
  Map<Integer,Hex> best=heuristicSetupOnly?heuristicSetup(e,side,rng):searchSetup(e,side);
  for(var en:best.entrySet())e.placeSetup(en.getKey(),en.getValue());
 }
 Map<Integer,Hex> heuristicSetup(Engine e,Side side,Random r){
  List<Unit> pool=new ArrayList<>(e.setupPool(side));
  List<Hex> hexes=new ArrayList<>(e.setupHexes(side));
  // score hexes per side
  hexes.sort((a,b)->Double.compare(hexScore(side,b,r),hexScore(side,a,r)));
  if(side==Side.SWEDISH)hexes=new ArrayList<>(hexes.subList(0,Math.min(10,hexes.size())));
  pool.sort((a,b)->Double.compare(unitValue(b),unitValue(a)));
  Map<Integer,Hex> out=new LinkedHashMap<>();Set<Hex> used=new HashSet<>();
  for(Unit u:pool){
   Hex best=null;double bs=-1e9;
   for(Hex h:hexes)if(!used.contains(h)){
    double s=hexScore(side,h,r)+unitHexFit(u,h)+r.nextDouble()*2;
    if(s>bs){bs=s;best=h;}
   }
   out.put(u.id,best);used.add(best);
  }
  return out;
 }
 double unitValue(Unit u){return u.fire*2+u.morale*2+u.move*0.3;}
 double hexScore(Side side,Hex h,Random r){
  Terrain t=GameMap.terrain(h);double s=t.fireDef*2+t.meleeDef*1.5;
  if(side==Side.RUSSIAN){
   s-=h.distance(GameMap.SALMI)*3*eval.tempo;
   if(GameMap.road(h))s+=2;
  }else{
   s-=Math.abs(h.distance(GameMap.SALMI)-2)*1.2;
   if(h.equals(GameMap.SALMI))s+=8;if(h.equals(GameMap.RUONA))s+=6;
   if(t==Terrain.FORTIFICATION)s+=5;if(t==Terrain.VILLAGE)s+=4;
  }
  return s;
 }
 double unitHexFit(Unit u,Hex h){
  double s=0;Terrain t=GameMap.terrain(h);
  if(u.kind==UnitKind.ARTILLERY)s+=h.distance(GameMap.SALMI)*0.8+(GameMap.road(h)?2:0);
  if(u.kind==UnitKind.CAVALRY&&t==Terrain.CLEAR)s+=3;
  if(u.morale>=3&&(t==Terrain.FORTIFICATION||t==Terrain.VILLAGE))s+=3;
  if(u.side==Side.RUSSIAN&&u.move>=5)s-=h.distance(GameMap.SALMI)*0.7;
  return s;
 }
 Map<Integer,Hex> searchSetup(Engine e,Side side){
  int candidates=setupCandidates>0?setupCandidates:(diff==Difficulty.HARD?16:10);
  int games=setupGames>0?setupGames:(diff==Difficulty.HARD?3:2);
  Map<Integer,Hex> best=null;double bestScore=-1e18;
  Set<String> seen=new HashSet<>();
  for(int i=0;i<candidates;i++){
   Random r=new Random(rng.nextLong());
   Map<Integer,Hex> cand;
   if(i==0)cand=heuristicSetup(e,side,new Random(42));
   else{
    cand=heuristicSetup(e,side,r);
    // random swaps for diversity
    List<Integer> ids=new ArrayList<>(cand.keySet());
    for(int k=0;k<3;k++){int a=ids.get(r.nextInt(ids.size())),b=ids.get(r.nextInt(ids.size()));
     Hex tmp=cand.get(a);cand.put(a,cand.get(b));cand.put(b,tmp);}
   }
   if(!seen.add(cand.toString()))continue;
   double total=0;
   for(int g=0;g<games;g++){
    Engine sim=e.copy();
    for(var en:cand.entrySet())sim.placeSetup(en.getKey(),en.getValue());
    // complete opponent setup heuristically if needed
    KuortaneAi opp=new KuortaneAi(Difficulty.NORMAL,1000+g);opp.eval=eval.copy();opp.markThresh=markThresh;opp.advanceThresh=advanceThresh;opp.heuristicSetupOnly=true;
    KuortaneAi self=new KuortaneAi(Difficulty.NORMAL,2000+g);self.eval=eval.copy();self.markThresh=markThresh;self.advanceThresh=advanceThresh;self.heuristicSetupOnly=true;
    int guard=0;
    while(sim.phase!=Phase.GAME_OVER&&guard++<300){
     Side actor=sim.phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:sim.phase==Phase.SETUP_SWEDISH?Side.SWEDISH:
       sim.phase==Phase.REACTION_FIRE?sim.active.other():sim.active;
     (actor==side?self:opp).act(sim);
     if(sim.phase!=Phase.GAME_OVER&&sim.phase!=Phase.SETUP_RUSSIAN&&sim.phase!=Phase.SETUP_SWEDISH)sim.endPhase();
    }
    double s=eval.forSide(sim,side);
    if(sim.winner==side)s+=500;else if(sim.winner!=null)s-=500;else if(sim.draw)s+=(side==Side.RUSSIAN?-80:80);
    total+=s;
   }
   if(total>bestScore){bestScore=total;best=cand;}
  }
  return best;
 }
 // ---------- fire ----------
 void doFire(Engine e){
  Side shooter=e.phase==Phase.REACTION_FIRE?e.active.other():e.active;
  while(true){
   double base=eval.forSide(e,shooter);
   List<Integer> bestAtk=null;int bestDef=-1;double bestGain=0.25;
   for(Unit def:e.fireTargets(shooter)){
    List<Unit> shooters=e.eligibleShooters(def,shooter);
    int n=shooters.size();
    for(int mask=1;mask<(1<<n);mask++){
     List<Integer> atk=new ArrayList<>();
     for(int i=0;i<n;i++)if((mask>>i&1)==1)atk.add(shooters.get(i).id);
     List<Unit> atkU=new ArrayList<>();for(int id:atk)atkU.add(e.unit(id));
     int diff=e.fireDiff(atkU,def,e.phase==Phase.REACTION_FIRE);
     double pRetreat=0;for(int die=1;die<=6;die++){CrtResult r=Engine.crt(diff,die);if(r==CrtResult.DR||r==CrtResult.DD)pRetreat+=1.0/6;}
     double retreatValue=5+unitValue(def)*0.35+(e.retreatSafe(def)?0:7)+(def.advancing?4:0);
     double gain=pRetreat*retreatValue-atk.size()*0.55;
     if(gain>bestGain){bestGain=gain;bestAtk=atk;bestDef=def.id;}
    }
   }
   if(bestAtk==null)break;
   e.fire(bestAtk,bestDef);
   if(e.phase==Phase.GAME_OVER)break;
  }
 }
 // ---------- move ----------
 void doMove(Engine e){
  List<Unit> units=new ArrayList<>();
  for(Unit u:e.units)if(u.side==e.active&&!u.moved&&(u.hex!=null||e.night))units.add(u);
  units.sort((a,b)->Double.compare(unitValue(b),unitValue(a)));
  for(Unit u:units){
   if(e.phase==Phase.GAME_OVER)return;
   Unit cur=e.unit(u.id);if(cur.moved)continue;
   Map<Hex,Integer> dests=cur.hex!=null?e.moveDestinations(cur):e.entryDestinations(cur);
   // night: entering is usually good; evaluate stay (not enter) as baseline
   double base=eval.forSide(e,e.active)+(cur.hex==null?-2:0);
   Hex best=null;double bs=base;
   List<Map.Entry<Hex,Integer>> cand=new ArrayList<>(dests.entrySet());
   // Hard: shortlist by 1-ply then rollout
   List<Hex> shortlist=new ArrayList<>();
   for(var en:cand){
    Engine c=e.copy();installRetreatChooser(c);
    try{c.move(cur.id,en.getKey());}catch(Exception ex){continue;}
    double s=eval.forSide(c,e.active)+rng.nextDouble()*(diff==Difficulty.HARD?0.05:0.6);
    if(diff==Difficulty.HARD)shortlist.add(en.getKey());
    if(s>bs){bs=s;best=en.getKey();}
   }
   if(diff==Difficulty.HARD&&best!=null){
    // Monte Carlo: playout rest of game with Normal AI for top moves by 1-ply
    // (keep it bounded: evaluate best + up to 4 alternatives)
    List<Hex> tops=new ArrayList<>();tops.add(best);
    for(Hex h:shortlist)if(!h.equals(best)&&tops.size()<5)tops.add(h);
    Hex bestMc=best;double bestMcScore=-1e18;
    for(Hex h:tops){
     double total=0;int rollouts=3;
     for(int i=0;i<rollouts;i++){
      Engine c=e.copy();c.move(cur.id,h);
      total+=playout(c,e.active,3000+i*17+cur.id);
     }
     if(total>bestMcScore){bestMcScore=total;bestMc=h;}
    }
    best=bestMc;
   }
   if(best!=null)e.move(cur.id,best);
   else if(cur.hex!=null)cur.moved=true;
  }
 }
 double playout(Engine sim,Side perspective,long seed){
  KuortaneAi a=new KuortaneAi(Difficulty.NORMAL,seed);a.eval=eval.copy();a.markThresh=markThresh;a.advanceThresh=advanceThresh;a.heuristicSetupOnly=true;
  KuortaneAi b=new KuortaneAi(Difficulty.NORMAL,seed+1);b.eval=eval.copy();b.markThresh=markThresh;b.advanceThresh=advanceThresh;b.heuristicSetupOnly=true;
  int guard=0;
  // finish current phase first via endPhase in loop structure below
  while(sim.phase!=Phase.GAME_OVER&&guard++<300){
   Side actor=sim.phase==Phase.REACTION_FIRE?sim.active.other():sim.active;
   (actor==perspective?a:b).act(sim);
   if(sim.phase!=Phase.GAME_OVER)sim.endPhase();
  }
  double s=eval.forSide(sim,perspective);
  if(sim.winner==perspective)s+=500;else if(sim.winner!=null)s-=500;
  return s;
 }
 // ---------- mark / advance / melee ----------
 void doMark(Engine e){
  for(Unit u:new ArrayList<>(e.onMap(e.active))){
   if(u.kind==UnitKind.ARTILLERY)continue;
   boolean adj=false;for(Hex n:u.hex.neighbors()){Unit o=e.at(n);if(o!=null&&o.side!=u.side)adj=true;}
   if(!adj)continue;
   // mark if some advance destination looks good in expectation
   Engine c=e.copy();Unit cu=c.unit(u.id);cu.advancing=true;
   double base=eval.forSide(e,e.active);double best=base;
   for(Hex dest:c.advanceDestinations(cu)){
    Engine c2=c.copy();installRetreatChooser(c2);c2.phase=Phase.ADVANCE;
    try{c2.advance(cu.id,dest);}catch(Exception ex){continue;}
    double s=expectedMelee(c2,e.active);
    best=Math.max(best,s);
   }
   if(best>base+markThresh)e.toggleAdvancing(u.id);
  }
 }
 double expectedMelee(Engine e,Side perspective){
  double base=eval.forSide(e,perspective);
  for(var en:e.pendingMelee.entrySet()){
   Unit atk=e.unit(en.getKey()),def=e.unit(en.getValue());
   if(atk.hex==null||def.hex==null||!atk.hex.equals(def.hex))continue;
   int diff=e.meleeDiff(atk,def);double exp=0;
   for(int die=1;die<=6;die++){
    double delta=switch(Engine.crt(diff,die)){
     case AD->-unitValue(atk)-4; case AR->-4-(e.retreatSafe(atk)?0:7);
     case EX->unitValue(def)-unitValue(atk); case DR->4+(e.retreatSafe(def)?0:7);
     case DD->unitValue(def)+4;};
    exp+=delta/6;
   }
   base+=(perspective==atk.side?exp:-exp);
  }
  return base;
 }
 void doAdvance(Engine e){
  for(Unit u:new ArrayList<>(e.onMap(e.active))){
   if(e.phase==Phase.GAME_OVER)return;
   Unit cur=e.unit(u.id);if(cur.hex==null||cur.advanced)continue;
   double base=eval.forSide(e,e.active);Hex best=null;double bs=base+advanceThresh;
   for(Hex dest:e.advanceDestinations(cur)){
    Engine c=e.copy();installRetreatChooser(c);
    try{c.advance(cur.id,dest);}catch(Exception ex){continue;}
    double s=expectedMelee(c,e.active);
    if(s>bs){bs=s;best=dest;}
   }
   if(best!=null)e.advance(cur.id,best);else cur.advanced=true;
  }
 }
 void doMelee(Engine e){
  while(!e.pendingMelee.isEmpty()&&e.phase!=Phase.GAME_OVER){
   int bestAtk=-1;double bs=-1e18;
   for(int atk:new ArrayList<>(e.pendingMelee.keySet())){
    double exp=0;
    for(int die=1;die<=6;die++){Engine c=e.copy();installRetreatChooser(c);c.scriptDice(die);
     try{c.resolveMelee(atk);}catch(Exception ex){}
     exp+=eval.forSide(c,e.active)/6;}
    if(exp>bs){bs=exp;bestAtk=atk;}
   }
   e.resolveMelee(bestAtk);
  }
 }
}
