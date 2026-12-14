package com.kuortane.core;
import java.util.*;
public enum Terrain{ CLEAR(1,0,0), FOREST(2,1,1), FORTIFICATION(3,1,2), VILLAGE(1,2,1), WATER(99,0,0);
 public final int moveCost,fireDef,meleeDef; Terrain(int m,int f,int md){moveCost=m;fireDef=f;meleeDef=md;} }
