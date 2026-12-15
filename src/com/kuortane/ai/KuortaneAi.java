package com.kuortane.ai;
import com.kuortane.core.*;
import java.util.*;
public final class KuortaneAi{
 public enum Difficulty{ NORMAL,HARD }
 public final Difficulty diff; public Evaluator eval=new Evaluator();
 // Russian tuning defaults (correct 95-hex board); Swedish keeps base weights.
 // Phase schedule + fort bypass validated 2026-12-14 (docs/BALANCE.md):
 // tempo 1.0 turns 1-3, 1.6 from turn 4; terrain-weighted Salmi path
 // distance with fortification entry cost 1+2.
 public static final double RUSSIAN_TEMPO=1.2;
 public Side side;
 public KuortaneAi forSide(Side s){side=s;if(s==Side.RUSSIAN){
  eval.tempo=RUSSIAN_TEMPO;eval.spearW=2.0;eval.countEarly=16;
  eval.scheduleTurn=4;eval.tempoEarly=1.0;eval.tempoLate=1.6;eval.fortW=2.0;
 }return this;}
 final Random rng; public boolean heuristicSetupOnly=false;
 public double markThresh=0.3, advanceThresh=0.2; // aggression thresholds
 // Phase schedule for thresholds: before threshTurn add threshEarlyDelta
 // (positive = more conservative), from threshTurn add threshLateDelta
 // (negative = more aggressive). threshTurn=0 disables.
 public int threshTurn=0; public double threshEarlyDelta=0, threshLateDelta=0;
 double threshDelta(Engine e){return threshTurn>0?(e.turn<threshTurn?threshEarlyDelta:threshLateDelta):0;}
 public int setupCandidates=0, setupGames=0; // 0 = difficulty default
 // Setup-search improvements (all default off = baseline 10x2 / Hard 16x3):
 public boolean setupWide=false;       // 24 candidates instead of 10
 public boolean setupTwoStage=false;   // screen wide, re-evaluate top 5 with more games
 public boolean setupLocal=false;      // local-search swaps around the best candidate
 public boolean setupCorrectOpp=false; // sim opponent uses its own side's eval defaults
 public boolean setupStructured=false; // add structured candidates (flank/centre/artillery variants)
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
  int candidates=setupCandidates>0?setupCandidates:(diff==Difficulty.HARD?16:setupWide||setupTwoStage?24:10);
  int games=setupGames>0?setupGames:(diff==Difficulty.HARD?3:2);
  List<Map<Integer,Hex>> cands=new ArrayList<>();
  Set<String> seen=new HashSet<>();
  for(int i=0;i<candidates;i++){
   Random r=new Random(rng.nextLong());
   Map<Integer,Hex> cand;
   if(i==0)cand=heuristicSetup(e,side,new Random(42));
   else if(setupStructured&&i<=6)cand=structuredSetup(e,side,i,r);
   else{
    cand=heuristicSetup(e,side,r);
    List<Integer> ids=new ArrayList<>(cand.keySet());
    for(int k=0;k<3;k++){int a=ids.get(r.nextInt(ids.size())),b=ids.get(r.nextInt(ids.size()));
     Hex tmp=cand.get(a);cand.put(a,cand.get(b));cand.put(b,tmp);}
   }
   if(seen.add(cand.toString()))cands.add(cand);
  }
  Map<Map<Integer,Hex>,Double> scores=new LinkedHashMap<>();
  for(var cand:cands)scores.put(cand,evaluateSetup(e,side,cand,games,0));
  if(setupTwoStage){
   var ranked=new ArrayList<>(scores.entrySet());
   ranked.sort((a,b)->Double.compare(b.getValue(),a.getValue()));
   for(int i=0;i<Math.min(5,ranked.size());i++){
    var cand=ranked.get(i).getKey();
    scores.put(cand,scores.get(cand)+evaluateSetup(e,side,cand,6,100));
   }
  }
  Map<Integer,Hex> best=null;double bestScore=-1e18;
  for(var en:scores.entrySet())if(en.getValue()>bestScore){bestScore=en.getValue();best=en.getKey();}
  if(setupLocal){
   // hill-climb: single-swap neighbours of the incumbent, 2 rounds
   for(int round=0;round<2;round++){
    List<Integer> ids=new ArrayList<>(best.keySet());
    boolean improved=false;
    for(int t=0;t<12;t++){
     Random r=new Random(rng.nextLong());
     Map<Integer,Hex> cand=new LinkedHashMap<>(best);
     int a=ids.get(r.nextInt(ids.size())),b=ids.get(r.nextInt(ids.size()));
     if(a==b)continue;
     Hex tmp=cand.get(a);cand.put(a,cand.get(b));cand.put(b,tmp);
     if(!seen.add(cand.toString()))continue;
     double sc=evaluateSetup(e,side,cand,games,200+round*50+t);
     // compare on same seed block as a fresh incumbent evaluation
     double inc=evaluateSetup(e,side,best,games,200+round*50+t);
     if(sc>inc){best=cand;bestScore=sc;improved=true;}
    }
    if(!improved)break;
   }
  }
  return best;
 }
 // Structured candidates: deterministic variants of the heuristic setup.
 // 1 cavalry north, 2 cavalry south, 3 artillery forward, 4 artillery back,
 // 5 fast units forward, 6 morale-3 units forward (Russian pool is a
 // permutation of 9 hexes; for Swedish this reorders within chosen hexes).
 Map<Integer,Hex> structuredSetup(Engine e,Side side,int variant,Random r){
  Map<Integer,Hex> cand=heuristicSetup(e,side,new Random(42));
  List<Integer> ids=new ArrayList<>(cand.keySet());
  java.util.function.ToDoubleFunction<Unit> key=u->switch(variant){
   case 1->u.kind==UnitKind.CAVALRY?-100:0;
   case 2->u.kind==UnitKind.CAVALRY?100:0;
   case 3->u.kind==UnitKind.ARTILLERY?-100:0;
   case 4->u.kind==UnitKind.ARTILLERY?100:0;
   case 5->-u.move*10;
   default->-u.morale*10;};
  // sort units by key, hexes by row (north first) or Salmi distance
  List<Unit> units=new ArrayList<>();for(int id:ids)units.add(e.unit(id));
  units.sort(Comparator.comparingDouble(key::applyAsDouble));
  List<Hex> hexes=new ArrayList<>(cand.values());
  if(variant<=2)hexes.sort(Comparator.comparingInt(Hex::r).thenComparingInt(Hex::q));
  else hexes.sort(Comparator.comparingInt(h->h.distance(GameMap.SALMI)));
  Map<Integer,Hex> out=new LinkedHashMap<>();
  for(int i=0;i<units.size();i++)out.put(units.get(i).id,hexes.get(i));
  return out;
 }
 double evaluateSetup(Engine e,Side side,Map<Integer,Hex> cand,int games,int seedBlock){
  double total=0;
  for(int g=0;g<games;g++){
   Engine sim=e.copy();sim.quiet=true;
   for(var en:cand.entrySet())sim.placeSetup(en.getKey(),en.getValue());
   KuortaneAi opp=new KuortaneAi(Difficulty.NORMAL,1000+seedBlock+g);
   KuortaneAi self=new KuortaneAi(Difficulty.NORMAL,2000+seedBlock+g);
   if(setupCorrectOpp){
    // each sim AI uses its own side's defaults (Russian tuned / Swedish base)
    self.forSide(side);opp.forSide(side.other());
    if(side==Side.RUSSIAN)self.eval=eval.copy(); // keep experiment knobs on Russian
   }else{opp.eval=eval.copy();self.eval=eval.copy();}
   opp.markThresh=markThresh;opp.advanceThresh=advanceThresh;opp.heuristicSetupOnly=true;
   self.markThresh=markThresh;self.advanceThresh=advanceThresh;self.heuristicSetupOnly=true;
   // experiment knobs that are Russian-strategy, not eval: thresholds schedule
   if(side==Side.RUSSIAN){self.threshTurn=threshTurn;self.threshEarlyDelta=threshEarlyDelta;self.threshLateDelta=threshLateDelta;}
   int guard=0;
   while(sim.phase!=Phase.GAME_OVER&&guard++<300){
    Side actor=sim.phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:sim.phase==Phase.SETUP_SWEDISH?Side.SWEDISH:
      sim.phase==Phase.REACTION_FIRE?sim.active.other():sim.active;
    (actor==side?self:opp).act(sim);
    if(sim.phase!=Phase.GAME_OVER&&sim.phase!=Phase.SETUP_RUSSIAN&&sim.phase!=Phase.SETUP_SWEDISH)sim.endPhase();
   }
   double s=eval.forSide(sim,side);
   if(!eval.graded){if(sim.winner==side)s+=500;else if(sim.winner!=null)s-=500;else if(sim.draw)s+=(side==Side.RUSSIAN?-80:80);}
   total+=s;
  }
  return total;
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
     if(eval.graded)retreatValue+=e.gradedHexSwing(def.hex)*15.0*Evaluator.gradedFactor(e.turn);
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
  if(!eval.graded){if(sim.winner==perspective)s+=500;else if(sim.winner!=null)s-=500;}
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
   if(best>base+markThresh+threshDelta(e))e.toggleAdvancing(u.id);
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
    if(eval.graded){ // village/fort points at stake in this melee
     double gf=15.0*Evaluator.gradedFactor(e.turn);
     delta+=switch(Engine.crt(diff,die)){
      case AD,AR->-e.gradedHexSwing(atk.hex)*gf*0.5; // attacker-centric delta
      case DR,DD->e.gradedHexSwing(def.hex)*gf*0.5;
      case EX->0;};
    }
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
   double base=eval.forSide(e,e.active);Hex best=null;double bs=base+advanceThresh+threshDelta(e);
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
