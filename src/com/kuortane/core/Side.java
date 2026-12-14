package com.kuortane.core;
import java.util.*;
public enum Side{ RUSSIAN, SWEDISH; public Side other(){return this==RUSSIAN?SWEDISH:RUSSIAN;} public String label(){return this==RUSSIAN?"Russian":"Swedish";} }
