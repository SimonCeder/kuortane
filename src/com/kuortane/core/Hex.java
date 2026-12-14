package com.kuortane.core;
import java.util.*;
public record Hex(int q,int r){
 public boolean onMap(){return q>=0&&q<10&&r>=0&&r<5;}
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
 public int distance(Hex o){ // BFS on small map
  if(equals(o))return 0; Set<Hex> seen=new HashSet<>(Set.of(this)); List<Hex> cur=List.of(this);
  for(int d=1;;d++){List<Hex> nxt=new ArrayList<>();for(Hex h:cur)for(Hex n:h.neighbors())if(seen.add(n)){if(n.equals(o))return d;nxt.add(n);}cur=nxt;}
 }
 public String toString(){return "("+q+","+r+")";}
}
