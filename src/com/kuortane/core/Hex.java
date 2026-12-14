package com.kuortane.core;
import java.util.*;
public record Hex(int q,int r){
 public boolean onMap(){return q>=0&&q<14&&r>=0&&r<7&&!(r==6&&(q==0||q==2||q==4));} // (0,6),(2,6),(4,6) cut by turn track
 public List<Hex> neighbors(){
  List<Hex> out=new ArrayList<>();
  out.add(new Hex(q,r-1)); out.add(new Hex(q,r+1));
  if(q%2==1){ // odd columns shifted up
   out.add(new Hex(q-1,r-1)); out.add(new Hex(q-1,r));
   out.add(new Hex(q+1,r-1)); out.add(new Hex(q+1,r));
  }else{
   out.add(new Hex(q-1,r)); out.add(new Hex(q-1,r+1));
   out.add(new Hex(q+1,r)); out.add(new Hex(q+1,r+1));
  }
  out.removeIf(h->!h.onMap()); return out;
 }
 // Directions: 0=N,1=NE,2=SE,3=S,4=SW,5=NW (clock 12,2,4,6,8,10)
 public Hex dir(int d){
  return switch(d){
   case 0->new Hex(q,r-1); case 3->new Hex(q,r+1);
   case 1-> q%2==1?new Hex(q+1,r-1):new Hex(q+1,r);
   case 2-> q%2==1?new Hex(q+1,r):new Hex(q+1,r+1);
   case 4-> q%2==1?new Hex(q-1,r):new Hex(q-1,r+1);
   case 5-> q%2==1?new Hex(q-1,r-1):new Hex(q-1,r);
   default->throw new IllegalArgumentException("dir "+d);
  };
 }
 private static final int[][][][] DIST=new int[14][7][14][7];
 static{ // precompute BFS distances once (AI evaluator calls distance heavily)
  for(int q=0;q<14;q++)for(int r=0;r<7;r++){
   Hex src=new Hex(q,r); int[][] d=DIST[q][r];
   for(int[] row:d)Arrays.fill(row,99);
   if(!src.onMap())continue;
   Queue<Hex> bfs=new ArrayDeque<>();d[q][r]=0;bfs.add(src);
   while(!bfs.isEmpty()){Hex h=bfs.poll();for(Hex n:h.neighbors())
    if(d[n.q()][n.r()]==99){d[n.q()][n.r()]=d[h.q()][h.r()]+1;bfs.add(n);}}
  }
 }
 public int distance(Hex o){
  if(!onMap()||!o.onMap())return 99;
  return DIST[q][r][o.q()][o.r()];
 }
 public String toString(){return "("+q+","+r+")";}
}
