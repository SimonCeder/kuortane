package com.kuortane.core;
import java.util.*;
public final class GameMap{
 static final Terrain[][] T=new Terrain[10][5];
 static final Set<Hex> ROAD=new HashSet<>(), STREAM=new HashSet<>();
 public static final Hex SALMI=new Hex(2,4), RUONA=new Hex(7,3), HEROJA=new Hex(6,1), JYLHA=new Hex(2,2);
 public static final List<Hex> RUSSIAN_ENTRY=List.of(new Hex(7,0),new Hex(9,4));
 public static final Hex SWEDISH_ENTRY=new Hex(0,2);
 public static final List<Hex> RUSSIAN_SETUP=List.of(new Hex(5,1),new Hex(6,0),new Hex(7,0),new Hex(6,1),new Hex(8,2),new Hex(7,3),new Hex(9,3),new Hex(9,4),new Hex(7,1));
 public static final Set<Hex> SWEDISH_SETUP=new HashSet<>();
 static{
  String[] cols={
   "FFCCW","FFFCW","FFVCV","CFFFF","CFCCF","FCFTF","CVFTCC","FFWVC","FFFFW","FFFFC"};
  // cols indexed [q], chars r0..r4 ; T=fortification (use F for forest, T fort) fix q4/q6 strings:
  cols[4]="CFCFC"; cols[6]="CVTCC"; cols[5]="FCTCF";
  for(int q=0;q<10;q++)for(int r=0;r<5;r++){
   char c=cols[q].charAt(r);
   T[q][r]=switch(c){case 'F'->Terrain.FOREST;case 'C'->Terrain.CLEAR;case 'V'->Terrain.VILLAGE;case 'T'->Terrain.FORTIFICATION;default->Terrain.WATER;};
  }
  int[][] roads={{0,2},{1,3},{2,3},{3,4},{4,3},{5,3},{6,3},{7,3},{3,3},{3,2},{4,2},{5,1},{6,0},{7,0},{6,1},{7,1},{8,2},{9,3},{9,4}};
  for(int[] a:roads)ROAD.add(new Hex(a[0],a[1]));
  STREAM.addAll(List.of(new Hex(6,0),new Hex(6,1),new Hex(6,2),new Hex(7,2)));
  for(int q=0;q<10;q++)for(int r=0;r<5;r++){Hex h=new Hex(q,r);
   if(terrain(h)==Terrain.WATER)continue;
   if(q<=5||h.equals(new Hex(6,2))||h.equals(new Hex(6,3))||h.equals(new Hex(6,4))||h.equals(RUONA))SWEDISH_SETUP.add(h);
  }
 }
 public static Terrain terrain(Hex h){return T[h.q()][h.r()];}
 public static boolean road(Hex h){return ROAD.contains(h);}
 public static String name(Hex h){
  if(h.equals(SALMI))return "Salmi"; if(h.equals(RUONA))return "Ruona";
  if(h.equals(HEROJA))return "Heroja"; if(h.equals(JYLHA))return "Jylhä"; return h.toString();
 }
}
