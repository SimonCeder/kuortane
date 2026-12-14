package com.kuortane.core;
import java.util.*;
public final class GameMap{
 static final Terrain[][] T=new Terrain[14][7];
 static final Set<Hex> ROAD=new HashSet<>(), STREAM=new HashSet<>();
 public static final Hex SALMI=new Hex(3,6), RUONA=new Hex(10,4), HEROJA=new Hex(9,2), JYLHA=new Hex(3,4);
 public static final Hex NISOUS=new Hex(10,3);
 public static final List<Hex> RUSSIAN_ENTRY=List.of(new Hex(9,0),new Hex(13,6));
 public static final Hex SWEDISH_ENTRY=new Hex(0,3);
 // Road hexes east of the Stream-Nisous-Kuortane line: exactly nine.
 public static final List<Hex> RUSSIAN_SETUP=List.of(
  new Hex(9,0),new Hex(9,1),new Hex(9,2),new Hex(10,2),new Hex(11,3),
  new Hex(11,4),new Hex(12,4),new Hex(12,5),new Hex(13,6));
 public static final Set<Hex> SWEDISH_SETUP=new LinkedHashSet<>();
 static{
  // Terrain by column q0..q13, chars r0..r6:
  // F forest, C clear, V village, T fortification, W water, - off-board
  String[] cols={
   "FFFCCW-","FFFCCWW","FFFFCW-","FFFCVCV","FFFCCC-","CFCFFFF","CFCCCCC",
   "FCCTCFF","CCCTCFC","FCVCCCF","FFCWVCC","FFFCCWW","FFFFCCW","FFFFFFC"};
  for(int q=0;q<14;q++)for(int r=0;r<7;r++){
   char c=cols[q].charAt(r);
   T[q][r]=switch(c){
    case 'F'->Terrain.FOREST;case 'C'->Terrain.CLEAR;case 'V'->Terrain.VILLAGE;
    case 'T'->Terrain.FORTIFICATION;default->Terrain.WATER;};
  }
  int[][] roads={{0,3},{1,4},{2,4},{3,5},{4,3},{4,4},{4,5},{5,3},{5,5},{6,2},{6,4},
   {7,1},{7,2},{7,4},{8,0},{8,4},{9,0},{9,1},{9,2},{9,5},{10,2},{10,4},
   {11,3},{11,4},{12,4},{12,5},{13,6}};
  for(int[] a:roads)ROAD.add(new Hex(a[0],a[1]));
  STREAM.addAll(List.of(new Hex(8,0),new Hex(8,1),new Hex(8,2),new Hex(9,3)));
  // Swedish setup: land west of the line (q0-8) plus the south-eastern
  // pocket incl. Ruona. 63 hexes.
  for(int q=0;q<14;q++)for(int r=0;r<7;r++){
   Hex h=new Hex(q,r);
   if(!h.onMap()||terrain(h)==Terrain.WATER)continue;
   if(q<=8||h.equals(new Hex(9,3))||h.equals(new Hex(9,4))||h.equals(new Hex(9,5))
      ||h.equals(new Hex(9,6))||h.equals(new Hex(10,4))||h.equals(new Hex(10,5))
      ||h.equals(new Hex(10,6)))SWEDISH_SETUP.add(h);
  }
 }
 public static Terrain terrain(Hex h){return T[h.q()][h.r()];}
 public static boolean road(Hex h){return ROAD.contains(h);}
 public static boolean stream(Hex h){return STREAM.contains(h);}
 public static String name(Hex h){
  if(h.equals(SALMI))return "Salmi"; if(h.equals(RUONA))return "Ruona";
  if(h.equals(HEROJA))return "Heroja"; if(h.equals(JYLHA))return "Jylhä"; return h.toString();
 }
}
