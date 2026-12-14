package com.kuortane.core;
import java.util.*;
public final class Unit{
 public final int id; public final Side side; public final UnitKind kind; public final int fire,morale,move;
 public Hex hex; public boolean advancing,fired,moved,advanced;
 Unit(int id,Side s,UnitKind k,int f,int m,int mv){this.id=id;side=s;kind=k;fire=f;morale=m;move=mv;}
 Unit copy(){Unit u=new Unit(id,side,kind,fire,morale,move);u.hex=hex;u.advancing=advancing;u.fired=fired;u.moved=moved;u.advanced=advanced;return u;}
 public String label(){return side.label()+" "+kind.name().toLowerCase()+" "+fire+"-"+morale+"-"+move+(kind==UnitKind.CAVALRY||kind==UnitKind.ARTILLERY?"*":"");}
}
