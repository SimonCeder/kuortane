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
 public double score(Engine e){ // Russian perspective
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
    int d=u.hex.distance(GameMap.SALMI);
    double urgency=(0.7+e.turn*0.35)*tempo;
    s+=v - d*distW*urgency + Math.max(0,5-d)*nearW*tempo;
    if(GameMap.road(u.hex))s+=0.7;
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
  int best=99;for(Unit u:e.onMap(Side.RUSSIAN))best=Math.min(best,u.hex.distance(GameMap.SALMI));
  if(best<99)s+=Math.max(0,7-best)*spearW*tempo*(0.6+e.turn*0.25);
  return s;
 }
 public Evaluator copy(){Evaluator e=new Evaluator();e.tempo=tempo;e.distW=distW;e.spearW=spearW;e.nearW=nearW;e.drawVal=drawVal;e.countEarly=countEarly;e.countLate=countLate;e.retreatPen=retreatPen;return e;}
 public double forSide(Engine e,Side side){double s=score(e);return side==Side.RUSSIAN?s:-s;}
}
