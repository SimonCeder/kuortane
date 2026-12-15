package com.kuortane.ai;
import com.kuortane.core.*;
public final class Evaluator{
 public double tempo=1.0; // Russian aggression toward Salmi
 public double distW=2.2; // per-hex Salmi distance penalty (x urgency)
 public double spearW=4.0; // closest-Russian spearhead bonus
 public double nearW=3.0; // per-unit bonus within 5 of Salmi
 public double drawVal=-50; // Russian value of a draw
 public double countEarly=7, countLate=14; // unit-count weight by turn
 public double retreatPen=3.5; // unsafe-retreat penalty
 // Phase schedule (Simon hypothesis): conservative early, aggressive late.
 // scheduleTurn=0 disables; turns < scheduleTurn use tempoEarly, else tempoLate.
 public int scheduleTurn=0; public double tempoEarly=1.0, tempoLate=1.2;
 double effTempo(int turn){return scheduleTurn>0?(turn<scheduleTurn?tempoEarly:tempoLate):tempo;}
 // Fort bypass (Simon hypothesis): fortW>0 replaces hex distance to Salmi
 // with terrain-weighted path distance (Dijkstra from Salmi; entering a
 // fortification costs 1+fortW, forest 1.55, village 1.15, road 0.75,
 // water impassable), so routes around the forts score better than
 // routes through them. fortAdjW penalises Russian units next to a
 // Swedish-occupied fortification.
 public double fortW=0, fortAdjW=0;
 // Graded-victory variant: utility of the current points total, scaled
 // up as the game nears its end so late play optimises the level, not
 // the old binary Salmi outcome. Scoped to variant mode only.
 public boolean graded=false;
 public static double gradedUtility(int points){
  return points*15.0+Engine.gradedLevelIndex(points)*50.0;
 }
 public static double gradedFactor(int turn){
  return turn<=3?0.15:turn==4?0.35:turn==5?0.6:1.0;
 }
 private static final java.util.Map<Double,double[][]> PATH_CACHE=new java.util.concurrent.ConcurrentHashMap<>();
 private static volatile double lastFortW=Double.NaN; private static volatile double[][] lastPath;
 static double[][] pathDist(double fortW){
  if(fortW==lastFortW&&lastPath!=null)return lastPath;
  double[][] result=PATH_CACHE.computeIfAbsent(fortW,fw->{
   double[][] d=new double[14][7];
   for(double[] row:d)java.util.Arrays.fill(row,99);
   var pq=new java.util.PriorityQueue<Hex>(java.util.Comparator.comparingDouble(h->d[h.q()][h.r()]));
   d[GameMap.SALMI.q()][GameMap.SALMI.r()]=0;pq.add(GameMap.SALMI);
   while(!pq.isEmpty()){Hex h=pq.poll();
    for(Hex n:h.neighbors()){
     Terrain t=GameMap.terrain(n);if(t==Terrain.WATER)continue;
     double cost=GameMap.road(n)?0.75:t==Terrain.FOREST?1.55:t==Terrain.VILLAGE?1.15
       :t==Terrain.FORTIFICATION?1+fw:1.0;
     double nd=d[h.q()][h.r()]+cost;
     if(nd<d[n.q()][n.r()]-1e-9){d[n.q()][n.r()]=nd;pq.add(n);}
    }}
   return d;
  });
  lastPath=result;lastFortW=fortW;return result;
 }
 double salmiDist(Hex h){return fortW>0?pathDist(fortW)[h.q()][h.r()]:h.distance(GameMap.SALMI);}
 public double score(Engine e){ // Russian perspective
  if(graded&&(e.winner!=null||e.draw))return gradedUtility(e.gradedPoints());
  if(e.winner==Side.RUSSIAN)return 1000;
  if(e.winner==Side.SWEDISH)return -1000;
  if(e.draw)return drawVal;
  double s=0;
  int ru=e.onMap(Side.RUSSIAN).size(),se=e.onMap(Side.SWEDISH).size();
  double countW=e.turn>=5?countLate:countEarly;
  s+=(ru-se)*countW;
  for(Unit u:e.units){
   double v=4+u.fire*1.6+u.morale*1.8+u.move*0.25;
   if(u.hex==null){ s+= (u.side==Side.RUSSIAN?1:-1)*(e.turn<=3?v*0.55:0); continue; }
   Terrain t=GameMap.terrain(u.hex);
   v+=t.fireDef*0.9+t.meleeDef*0.7;
   if(u.side==Side.RUSSIAN){
    double d=salmiDist(u.hex);
    double urgency=(0.7+e.turn*0.35)*effTempo(e.turn);
    s+=v - d*distW*urgency + Math.max(0,5-d)*nearW*effTempo(e.turn);
    if(GameMap.road(u.hex))s+=0.7;
    if(fortAdjW>0)for(Hex n:u.hex.neighbors()){
     if(GameMap.terrain(n)!=Terrain.FORTIFICATION)continue;
     Unit occ=e.at(n);if(occ!=null&&occ.side==Side.SWEDISH)s-=fortAdjW;
    }
   }else{
    int d=u.hex.distance(GameMap.SALMI);
    s-=v + Math.max(0,6-d)*2.0; // blockers near Salmi
    if(u.hex.equals(GameMap.SALMI))s-=18;
    if(u.hex.equals(GameMap.RUONA))s-=3;
   }
   if(!e.retreatSafe(u))s+=(u.side==Side.RUSSIAN?-retreatPen:retreatPen);
   if(u.advancing)s+=(u.side==Side.RUSSIAN?1.2:-1.2);
  }
  // closest Russian spearhead
  double best=99;for(Unit u:e.onMap(Side.RUSSIAN))best=Math.min(best,salmiDist(u.hex));
  if(best<99)s+=Math.max(0,7-best)*spearW*effTempo(e.turn)*(0.6+e.turn*0.25);
  if(graded)s+=gradedUtility(e.gradedPoints())*gradedFactor(e.turn);
  return s;
 }
 public Evaluator copy(){Evaluator e=new Evaluator();e.tempo=tempo;e.distW=distW;e.spearW=spearW;e.nearW=nearW;e.drawVal=drawVal;e.countEarly=countEarly;e.countLate=countLate;e.retreatPen=retreatPen;
  e.scheduleTurn=scheduleTurn;e.tempoEarly=tempoEarly;e.tempoLate=tempoLate;e.fortW=fortW;e.fortAdjW=fortAdjW;e.graded=graded;return e;}
 public double forSide(Engine e,Side side){double s=score(e);return side==Side.RUSSIAN?s:-s;}
}
