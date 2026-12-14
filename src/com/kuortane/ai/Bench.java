package com.kuortane.ai;
import com.kuortane.core.*;
public final class Bench{
 public static String run(int games,KuortaneAi.Difficulty ruDiff,KuortaneAi.Difficulty seDiff,long seed0,double tempo,boolean searchSetup){
  int ru=0,se=0,draw=0;long t0=System.currentTimeMillis();
  for(int g=0;g<games;g++){
   Engine e=new Engine(seed0+g*7919);
   KuortaneAi ra=new KuortaneAi(ruDiff,seed0+g).forSide(Side.RUSSIAN);
   ra.eval.tempo=tempo;ra.eval.tempoEarly=tempo/1.2;ra.eval.tempoLate=tempo/1.2*1.6; // tempo=1.2 = adopted schedule
   KuortaneAi sa=new KuortaneAi(seDiff,seed0+10000+g).forSide(Side.SWEDISH);
   if(!searchSetup){ra.heuristicSetupOnly=true;sa.heuristicSetupOnly=true;}
   int guard=0;
   while(e.phase!=Phase.GAME_OVER&&guard++<400){
    Side actor=e.phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:e.phase==Phase.SETUP_SWEDISH?Side.SWEDISH:
      e.phase==Phase.REACTION_FIRE?e.active.other():e.active;
    (actor==Side.RUSSIAN?ra:sa).act(e);
    if(e.phase!=Phase.GAME_OVER&&e.phase!=Phase.SETUP_RUSSIAN&&e.phase!=Phase.SETUP_SWEDISH)e.endPhase();
   }
   if(e.winner==Side.RUSSIAN)ru++;else if(e.winner==Side.SWEDISH)se++;else draw++;
  }
  return String.format("games=%d Russian %d (%.1f%%) Swedish %d (%.1f%%) draw %d | %s vs %s tempo=%.2f setup=%s | %.1fs",
   games,ru,100.0*ru/games,se,100.0*se/games,draw,ruDiff,seDiff,tempo,searchSetup?"search":"heuristic",(System.currentTimeMillis()-t0)/1000.0);
 }
 public static void main(String[] args){
  int games=args.length>0?Integer.parseInt(args[0]):40;
  double tempo=args.length>1?Double.parseDouble(args[1]):1.0;
  System.out.println(run(games,KuortaneAi.Difficulty.NORMAL,KuortaneAi.Difficulty.NORMAL,1000,tempo,true));
 }
}
