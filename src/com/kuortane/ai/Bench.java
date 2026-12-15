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
 // Graded-victory measurement (profile<0 = faithful baseline, same seeds
 // and proxies). Normal vs Normal, setup search both sides, adopted
 // Russian tempo schedule + fort bypass via forSide defaults.
 public static String runStats(int games,long seed0,int profile,int handicap){
  long t0=System.currentTimeMillis();
  int[] levels=new int[5]; int ruWin=0,seWin=0,draw=0,salmiRu=0,salmiSe=0;
  double pts=0,ruUnits=0,seUnits=0,ruVill=0,seVill=0,pen=0,counter=0,westQ=0;
  int decided5=0,decided6=0,levelFlip6=0,played6=0; int[] hist=new int[31];
  for(int g=0;g<games;g++){
   Engine e=new Engine(seed0+g*7919);
   if(profile>=0){e.gradedVictory=true;e.gradedProfile=profile;e.gradedHandicap=handicap;}
   KuortaneAi ra=new KuortaneAi(KuortaneAi.Difficulty.NORMAL,seed0+g).forSide(Side.RUSSIAN);
   KuortaneAi sa=new KuortaneAi(KuortaneAi.Difficulty.NORMAL,seed0+10000+g).forSide(Side.SWEDISH);
   if(profile>=0){ra.eval.graded=true;sa.eval.graded=true;}
   int lvlAt5=Integer.MIN_VALUE,lvlAt6=Integer.MIN_VALUE,guard=0;
   while(e.phase!=Phase.GAME_OVER&&guard++<400){
    if(e.turn==5&&lvlAt5==Integer.MIN_VALUE)lvlAt5=Engine.gradedLevelIndex(e.gradedPoints());
    if(e.turn==6&&lvlAt6==Integer.MIN_VALUE)lvlAt6=Engine.gradedLevelIndex(e.gradedPoints());
    Side actor=e.phase==Phase.SETUP_RUSSIAN?Side.RUSSIAN:e.phase==Phase.SETUP_SWEDISH?Side.SWEDISH:
      e.phase==Phase.REACTION_FIRE?e.active.other():e.active;
    (actor==Side.RUSSIAN?ra:sa).act(e);
    if(e.phase!=Phase.GAME_OVER&&e.phase!=Phase.SETUP_RUSSIAN&&e.phase!=Phase.SETUP_SWEDISH)e.endPhase();
   }
   int p=e.gradedPoints(),lvl=Engine.gradedLevelIndex(p); hist[Math.max(-15,Math.min(15,p))+15]++;
   levels[lvl+2]++;pts+=p;
   if(e.winner==Side.RUSSIAN)ruWin++;else if(e.winner==Side.SWEDISH)seWin++;else draw++;
   if(lvlAt5!=Integer.MIN_VALUE&&lvlAt5==lvl)decided5++;
   if(lvlAt6!=Integer.MIN_VALUE){played6++;if(lvlAt6==lvl)decided6++;else levelFlip6++;}
   ruUnits+=e.onMap(Side.RUSSIAN).size();seUnits+=e.onMap(Side.SWEDISH).size();
   for(Hex h:new Hex[]{GameMap.SALMI,GameMap.RUONA,GameMap.JYLHA,GameMap.HEROJA}){
    Unit u=e.at(h);if(u!=null){if(u.side==Side.RUSSIAN)ruVill++;else seVill++;}
   }
   Unit s=e.at(GameMap.SALMI);
   if(s!=null){if(s.side==Side.RUSSIAN)salmiRu++;else salmiSe++;}
   int west=99;
   for(Unit u:e.onMap(Side.RUSSIAN)){if(u.hex.q()<=5)pen++;west=Math.min(west,u.hex.q());}
   for(Unit u:e.onMap(Side.SWEDISH))if(u.hex.q()>=9)counter++;
   westQ+=west==99?14:west;
  }
  StringBuilder hs=new StringBuilder("hist(diff:count) ");
  for(int i=0;i<31;i++)if(hist[i]>0)hs.append(i-15).append(':').append(hist[i]).append(' ');
  String[] names={"SE major","SE minor","draw","RU minor","RU major"};
  StringBuilder lv=new StringBuilder();
  for(int i=0;i<5;i++)lv.append(String.format("%s %d (%.1f%%)  ",names[i],levels[i],100.0*levels[i]/games));
  return String.format(
   "%s games=%d seeds=%d | levels: %s| winner RU %d SE %d draw %d | avg points %.2f"
   +" | Salmi RU %.1f%% SE %.1f%% | units on map RU %.2f SE %.2f | villages RU %.2f SE %.2f"
   +" | RU q<=5 %.2f, SE q>=9 %.2f, westmost RU q %.2f"
   +" | level same as start turn5 %.1f%%, start turn6 %.1f%% (of %d reaching turn 6) | %.1fs",
   profile<0?"baseline":("graded profile "+profile+" handicap "+handicap),games,seed0,lv,ruWin,seWin,draw,pts/games,
   100.0*salmiRu/games,100.0*salmiSe/games,ruUnits/games,seUnits/games,ruVill/games,seVill/games,
   pen/games,counter/games,westQ/games,100.0*decided5/games,
   played6>0?100.0*decided6/played6:0,played6,(System.currentTimeMillis()-t0)/1000.0)+"\n  "+hs;
 }
 public static void main(String[] args){
  if(args.length>0&&args[0].equals("graded")){
   int games=args.length>1?Integer.parseInt(args[1]):40;
   int profile=args.length>2?Integer.parseInt(args[2]):0;
   long seed0=args.length>3?Long.parseLong(args[3]):70000;
   int handicap=args.length>4?Integer.parseInt(args[4]):0;
   System.out.println(runStats(games,seed0,profile,handicap));return;
  }
  if(args.length>0&&args[0].equals("stats")){
   int games=args.length>1?Integer.parseInt(args[1]):40;
   long seed0=args.length>2?Long.parseLong(args[2]):70000;
   System.out.println(runStats(games,seed0,-1,0));return;
  }
  int games=args.length>0?Integer.parseInt(args[0]):40;
  double tempo=args.length>1?Double.parseDouble(args[1]):1.0;
  System.out.println(run(games,KuortaneAi.Difficulty.NORMAL,KuortaneAi.Difficulty.NORMAL,1000,tempo,true));
 }
}
