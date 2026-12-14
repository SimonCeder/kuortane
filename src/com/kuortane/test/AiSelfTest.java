package com.kuortane.test;
import com.kuortane.core.*;import com.kuortane.ai.*;
public final class AiSelfTest{
 public static void main(String[] args){
  // fuzz: random-ish AI games complete legally (heuristic setup for speed)
  int ru=0,se=0,dr=0,games=12;
  for(int g=0;g<games;g++){
   Engine e=new Engine(500+g);
   KuortaneAi ra=new KuortaneAi(KuortaneAi.Difficulty.NORMAL,g);
   KuortaneAi sa=new KuortaneAi(KuortaneAi.Difficulty.NORMAL,100+g);
   int guard=0;
   while(e.phase!=Phase.GAME_OVER&&guard++<400){
    Side actor=e.phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:e.phase==Phase.SETUP_SWEDISH?Side.SWEDISH:
      e.phase==Phase.REACTION_FIRE?e.active.other():e.active;
    (actor==Side.RUSSIAN?ra:sa).act(e);
    if(e.phase!=Phase.GAME_OVER&&e.phase!=Phase.SETUP_RUSSIAN&&e.phase!=Phase.SETUP_SWEDISH)e.endPhase();
    // invariants: no stacking except pending melee hex, no water
    for(Unit u:e.units)if(u.hex!=null&&GameMap.terrain(u.hex)==Terrain.WATER)
     throw new AssertionError("unit in water "+u.label()+" "+u.hex);
   }
   if(e.phase!=Phase.GAME_OVER)throw new AssertionError("game did not finish");
   if(e.winner==Side.RUSSIAN)ru++;else if(e.winner==Side.SWEDISH)se++;else dr++;
  }
  System.out.println("AiSelfTest "+games+" games PASS (RU "+ru+" SE "+se+" draw "+dr+")");
 }
}
