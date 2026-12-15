package com.kuortane.desktop;
import com.kuortane.core.*;
import com.kuortane.ai.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public final class Main extends JFrame{
 Engine engine=new Engine(42);
 final BoardPanel board=new BoardPanel();
 final JTextArea logArea=new JTextArea(16,46);
 final JLabel listLabel=new JLabel();
 final JLabel status=new JLabel();
 final JComboBox<String> ruControl=new JComboBox<>(new String[]{"Human","Normal AI","Hard AI"});
 final JComboBox<String> seControl=new JComboBox<>(new String[]{"Human","Normal AI","Hard AI"});
 final JCheckBox gradedBox=new JCheckBox("Graded victory (variant)");
 final DefaultListModel<String> offModel=new DefaultListModel<>();
 final JList<String> offList=new JList<>(offModel);
 final Deque<String> undoStack=new ArrayDeque<>();
 Integer selectedUnit=null,selectedTarget=null; final Set<Integer> selectedShooters=new HashSet<>();
 Integer setupSelectedId=null; boolean refreshing=false;
 // pending human retreat choice: highlighted on the board, click to pick
 Unit pendingRetreatUnit=null; java.util.List<Engine.RetreatOption> pendingRetreatOptions=null;
 Hex retreatChoice=null; java.awt.SecondaryLoop retreatLoop=null;
 final javax.swing.Timer aiTimer;

 Main(){
  super("The Battle of Kuortane");
  setDefaultCloseOperation(EXIT_ON_CLOSE);
  ruControl.setSelectedIndex(1);seControl.setSelectedIndex(0);
  JPanel side=new JPanel(new BorderLayout());
  JPanel controls=new JPanel(new GridLayout(0,2,4,4));
  controls.add(new JLabel("Russian:"));controls.add(ruControl);
  controls.add(new JLabel("Swedish:"));controls.add(seControl);
  JButton newGame=new JButton("New game");newGame.addActionListener(e->newGame());
  JButton end=new JButton("End phase");end.addActionListener(e->humanEndPhase());
  JButton fire=new JButton("Fire!");fire.addActionListener(e->humanFire());
  JButton auto=new JButton("Auto setup");auto.addActionListener(e->autoSetup());
  JButton undo=new JButton("Undo");undo.addActionListener(e->undo());
  JButton save=new JButton("Save");save.addActionListener(e->saveLoad(true));
  JButton load=new JButton("Load");load.addActionListener(e->saveLoad(false));
  JButton melee=new JButton("Resolve melee");melee.addActionListener(e->resolveAllMelee());
  for(JButton b:new JButton[]{newGame,end,fire,auto,undo,save,load,melee})controls.add(b);
  controls.add(gradedBox);controls.add(new JLabel("(applies on New game)"));
  side.add(controls,BorderLayout.NORTH);
  JPanel mid=new JPanel(new BorderLayout());
  mid.add(listLabel,BorderLayout.NORTH);
  offList.setVisibleRowCount(9);
  offList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
  offList.addListSelectionListener(ev->{
   if(refreshing||ev.getValueIsAdjusting())return;
   int i=offList.getSelectedIndex();if(i<0||i>=offIds.size())return;
   if(engine.phase==Phase.SETUP_RUSSIAN||engine.phase==Phase.SETUP_SWEDISH){
    setupSelectedId=offIds.get(i);refresh();
   }
  });
  mid.add(new JScrollPane(offList),BorderLayout.CENTER);
  side.add(mid,BorderLayout.CENTER);
  logArea.setEditable(false);logArea.setFont(new Font(Font.MONOSPACED,Font.PLAIN,11));
  logArea.setLineWrap(true);logArea.setWrapStyleWord(true);
  JScrollPane logScroll=new JScrollPane(logArea);
  logScroll.setPreferredSize(new Dimension(440,300));
  side.add(logScroll,BorderLayout.SOUTH);
  side.setPreferredSize(new Dimension(450,0));
  add(board,BorderLayout.CENTER);add(side,BorderLayout.EAST);add(status,BorderLayout.SOUTH);
  board.addMouseListener(new MouseAdapter(){public void mouseClicked(MouseEvent e){boardClick(e);}});
  aiTimer=new javax.swing.Timer(650,e->aiStep());
  setSize(1620,920);setLocationRelativeTo(null);
  installRetreatChooser();refresh();aiTimer.start();
 }
 boolean isAi(Side s){return (s==Side.RUSSIAN?ruControl:seControl).getSelectedIndex()>0;}
 KuortaneAi aiFor(Side s){
  int idx=(s==Side.RUSSIAN?ruControl:seControl).getSelectedIndex();
  KuortaneAi ai=new KuortaneAi(idx==2?KuortaneAi.Difficulty.HARD:KuortaneAi.Difficulty.NORMAL,System.nanoTime()).forSide(s);
  ai.eval.graded=engine.gradedVictory;return ai;
 }
 Side actor(){
  return switch(engine.phase){
   case SETUP_RUSSIAN->Side.RUSSIAN;case SETUP_SWEDISH->Side.SWEDISH;
   case REACTION_FIRE->engine.active.other();default->engine.active;};
 }
 void aiStep(){
  if(engine.phase==Phase.GAME_OVER||pendingRetreatOptions!=null)return;
  Side a=actor();if(!isAi(a))return;
  pushUndo();
  try{aiFor(a).act(engine);
   if(engine.phase!=Phase.GAME_OVER&&engine.phase!=Phase.SETUP_RUSSIAN&&engine.phase!=Phase.SETUP_SWEDISH)engine.endPhase();
  }catch(Exception ex){status.setText("AI error: "+ex.getMessage());ex.printStackTrace();}
  installRetreatChooser();refresh();
 }
 void installRetreatChooser(){
  engine.retreatChooser=(eng,u,exact,shorter)->{
   java.util.List<Hex> opts=exact; // full 2 steps only; none = eliminated
   if(opts.isEmpty())return null;
   if(isAi(u.side)||opts.size()<=1)return opts.get(0);
   // Human: highlight the legal retreat hexes/paths on the board and
   // wait (secondary event loop) for a click on one of them.
   pendingRetreatUnit=u;
   pendingRetreatOptions=eng.lastRetreatOptions.stream()
    .filter(o->opts.contains(o.dest())).toList();
   if(pendingRetreatOptions.isEmpty())
    pendingRetreatOptions=opts.stream().map(h->new Engine.RetreatOption(h,java.util.List.of(u.hex,h))).toList();
   retreatChoice=null;
   status.setText(u.label()+" must retreat — click a highlighted hex");
   board.repaint();
   retreatLoop=Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
   retreatLoop.enter();
   Hex chosen=retreatChoice;
   pendingRetreatUnit=null;pendingRetreatOptions=null;retreatLoop=null;retreatChoice=null;
   board.repaint();
   return chosen!=null?chosen:opts.get(0);
  };
 }
 boolean retreatPending(){return pendingRetreatOptions!=null;}
 void pushUndo(){undoStack.push(engine.save());if(undoStack.size()>200)undoStack.removeLast();}
 void undo(){if(retreatPending())return;if(!undoStack.isEmpty()){engine=Engine.load(undoStack.pop(),42);installRetreatChooser();clearSel();refresh();}}
 void newGame(){if(retreatPending())return;setupSelectedId=null;engine=new Engine(System.nanoTime());
  engine.gradedVictory=gradedBox.isSelected();engine.gradedHandicap=Engine.GRADED_DEFAULT_HANDICAP;
  undoStack.clear();clearSel();installRetreatChooser();refresh();}
 void clearSel(){selectedUnit=null;selectedTarget=null;selectedShooters.clear();}
 void autoSetup(){
  if(retreatPending())return;
  Side a=actor();setupSelectedId=null;if(engine.phase!=Phase.SETUP_RUSSIAN&&engine.phase!=Phase.SETUP_SWEDISH)return;
  pushUndo();KuortaneAi ai=new KuortaneAi(KuortaneAi.Difficulty.NORMAL,7).forSide(a);
  ai.eval.graded=engine.gradedVictory;ai.act(engine);refresh();
 }
 void humanEndPhase(){
  if(retreatPending()||isAi(actor()))return;pushUndo();
  try{engine.endPhase();}catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage());undoStack.pop();}
  clearSel();refresh();
 }
 void humanFire(){
  if(retreatPending())return;
  if(selectedTarget==null||selectedShooters.isEmpty()){status.setText("Select target and shooters first");return;}
  pushUndo();
  try{engine.fire(new ArrayList<>(selectedShooters),selectedTarget);}catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage());undoStack.pop();}
  clearSel();refresh();
 }
 void resolveAllMelee(){
  if(retreatPending())return;
  pushUndo();
  try{while(!engine.pendingMelee.isEmpty())engine.resolveMelee(engine.pendingMelee.keySet().iterator().next());}
  catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage());}
  refresh();
 }
 void saveLoad(boolean save){
  if(retreatPending())return;
  JFileChooser fc=new JFileChooser();
  if(save&&fc.showSaveDialog(this)==JFileChooser.APPROVE_OPTION){
   try{Files.writeString(fc.getSelectedFile().toPath(),engine.save());}catch(Exception ex){status.setText(ex.getMessage());}
  }else if(!save&&fc.showOpenDialog(this)==JFileChooser.APPROVE_OPTION){
   try{engine=Engine.load(Files.readString(fc.getSelectedFile().toPath()),42);installRetreatChooser();refresh();}
   catch(Exception ex){status.setText(ex.getMessage());}
  }
 }
 void boardClick(MouseEvent e){
  Hex h=board.hexAt(e.getX(),e.getY());if(h==null)return;
  if(pendingRetreatOptions!=null){
   for(var o:pendingRetreatOptions)if(o.dest().equals(h)){
    retreatChoice=h;if(retreatLoop!=null)retreatLoop.exit();return;
   }
   status.setText(pendingRetreatUnit.label()+" must retreat — click a highlighted hex");
   return;
  }
  Side a=actor();if(isAi(a)||engine.phase==Phase.GAME_OVER)return;
  try{
   switch(engine.phase){
    case SETUP_RUSSIAN,SETUP_SWEDISH->{
      Unit atHex=engine.at(h);
      if(SwingUtilities.isRightMouseButton(e)){
       // right-click a placed unit to take it back into the list
       if(atHex!=null&&atHex.side==a){pushUndo();engine.unplaceSetup(atHex.id);setupSelectedId=atHex.id;}
       break;
      }
      if(atHex!=null&&atHex.side==a){setupSelectedId=atHex.id;break;} // select placed unit to move it
      Unit sel=setupSelectedId!=null?engine.unit(setupSelectedId):null;
      if(sel==null||sel.side!=a){
       var pool=engine.setupPool(a);if(pool.isEmpty())return;sel=pool.get(0);
      }
      pushUndo();
      if(sel.hex==null)engine.placeSetup(sel.id,h);else engine.moveSetup(sel.id,h);
      // auto-advance selection to the next unit still to place
      var pool=engine.setupPool(a);
      setupSelectedId=pool.isEmpty()?null:pool.get(0).id;
    }
    case FIRE,REACTION_FIRE->{
      Unit u=engine.at(h);if(u==null)return;
      Side shooter=engine.phase==Phase.REACTION_FIRE?engine.active.other():engine.active;
      if(u.side!=shooter){selectedTarget=u.id;selectedShooters.clear();}
      else if(selectedTarget!=null){if(!selectedShooters.remove(u.id))selectedShooters.add(u.id);}
    }
    case MOVE,NIGHT_MOVE->{
      Unit u=engine.at(h);
      Integer offSel=offList.getSelectedIndex()>=0?offIds.get(offList.getSelectedIndex()):null;
      if(selectedUnit!=null&&u==null){pushUndo();engine.move(selectedUnit,h);selectedUnit=null;}
      else if(offSel!=null&&u==null){pushUndo();engine.move(offSel,h);offList.clearSelection();}
      else if(u!=null&&u.side==engine.active)selectedUnit=u.id;
    }
    case MARK_ADVANCING->{Unit u=engine.at(h);if(u!=null){pushUndo();engine.toggleAdvancing(u.id);}}
    case ADVANCE->{
      Unit u=engine.at(h);
      if(selectedUnit!=null&&engine.advanceDestinations(engine.unit(selectedUnit)).contains(h)){pushUndo();engine.advance(selectedUnit,h);selectedUnit=null;}
      else if(u!=null&&u.side==engine.active)selectedUnit=u.id;
    }
    case MELEE->{
      for(Unit u:engine.allAt(h))if(engine.pendingMelee.containsKey(u.id)){pushUndo();engine.resolveMelee(u.id);break;}
    }
    case GAME_OVER->{}
   }
  }catch(Exception ex){status.setText(ex.getMessage());if(!undoStack.isEmpty())undoStack.pop();}
  refresh();
 }
 java.util.List<Integer> offIds=new ArrayList<>();
 void refresh(){
  refreshing=true;
  try{
  String phaseText=engine.phase+" — Turn "+(engine.night?"Night":engine.turn)+" — "+actor().label()+" to act";
  boolean setup=engine.phase==Phase.SETUP_RUSSIAN||engine.phase==Phase.SETUP_SWEDISH;
  if(setup){
   Unit sel=setupSelectedId!=null?engine.unit(setupSelectedId):null;
   if(sel==null||sel.side!=actor()||!engine.setupContingent(actor()).contains(sel)){
    var pool=engine.setupPool(actor());
    setupSelectedId=pool.isEmpty()?null:pool.get(0).id;
    sel=setupSelectedId!=null?engine.unit(setupSelectedId):null;
   }
   if(sel!=null)phaseText+=" — "+(sel.hex==null?"place ":"move ")+sel.label()
    +" (select unit in list, click hex; right-click placed unit to remove)";
  }
  if(engine.phase==Phase.GAME_OVER)phaseText=engine.gradedVictory
   ?engine.victoryLevel+" ("+engine.victoryPoints+" points)"
   :engine.draw?"Draw":engine.winner.label()+" wins!";
  if(pendingRetreatOptions==null)
   status.setText(phaseText+"   |   Russian on map "+engine.onMap(Side.RUSSIAN).size()+" · Swedish "+engine.onMap(Side.SWEDISH).size()
    +(engine.gradedVictory?"   |   Graded points "+engine.gradedPoints()+" ("+Engine.gradedLevelName(engine.gradedPoints())+")":""));
  logArea.setText(String.join("\n",engine.log));
  logArea.setCaretPosition(logArea.getDocument().getLength());
  offModel.clear();offIds.clear();
  if(setup){
   listLabel.setText(actor().label()+" setup — click unit, then hex:");
   for(Unit u:engine.setupPool(actor())){offModel.addElement(u.label());offIds.add(u.id);}
   for(Unit u:engine.setupContingent(actor()))if(u.hex!=null){
    offModel.addElement("✓ "+u.label()+" @ "+GameMap.name(u.hex));offIds.add(u.id);
   }
   int idx=setupSelectedId!=null?offIds.indexOf(setupSelectedId):-1;
   if(idx>=0)offList.setSelectedIndex(idx);
  }else{
   listLabel.setText("Off-map units (click to select at night):");
   for(Unit u:engine.units)if(u.hex==null){offModel.addElement(u.label());offIds.add(u.id);}
  }
  board.repaint();
  }finally{refreshing=false;}
 }
 final class BoardPanel extends JPanel{
  BufferedImage map,turnMarker;final Map<String,BufferedImage> counters=new HashMap<>();
  BoardPanel(){
   setPreferredSize(new Dimension(1050,640));setBackground(new Color(240,240,230));
   try{
    map=ImageIO.read(new File("assets/map.png"));
    turnMarker=ImageIO.read(new File("assets/game_turn.png"));
    for(String n:new String[]{"ru_line","ru_jaeger","ru_cavalry","ru_artillery","se_brigade","se_regiment","se_militia","se_artillery"})
     counters.put(n,ImageIO.read(new File("assets/"+n+".png")));
   }catch(Exception ex){ex.printStackTrace();}
  }
  double scale(){return Math.min(getWidth()/848.0,getHeight()/512.0);} // embedded map raster
  Point center(Hex h){
   double s=scale();
   double x=(40+59*h.q())*s, y=((h.q()%2==1?34:68)+68*h.r())*s; // fitted to printed lines
   return new Point((int)x,(int)y);
  }
  Hex hexAt(int x,int y){
   Hex best=null;double bd=1e18;
   for(int q=0;q<14;q++)for(int r=0;r<7;r++){Hex h=new Hex(q,r);if(!h.onMap())continue;Point c=center(h);
    double d=(c.x-x)*(c.x-x)+(c.y-y)*(c.y-y);if(d<bd){bd=d;best=h;}}
   return bd<Math.pow(38*scale(),2)?best:null;
  }
  void hexPoly(Graphics2D g,Hex h,Color fill,Color line){
   Point c=center(h);double s=scale();int[] xs=new int[6],ys=new int[6];
   int[][] pts={{-40,0},{-20,-34},{20,-34},{40,0},{20,34},{-20,34}};
   for(int i=0;i<6;i++){xs[i]=c.x+(int)(pts[i][0]*s);ys[i]=c.y+(int)(pts[i][1]*s);}
   if(fill!=null){g.setColor(fill);g.fillPolygon(xs,ys,6);}
   if(line!=null){g.setColor(line);g.setStroke(new BasicStroke(2.5f));g.drawPolygon(xs,ys,6);}
  }
  String counterKey(Unit u){
   return (u.side==Side.RUSSIAN?"ru_":"se_")+u.kind.name().toLowerCase();
  }
  protected void paintComponent(Graphics gg){
   super.paintComponent(gg);Graphics2D g=(Graphics2D)gg;
   g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
   double s=scale();
   if(map!=null)g.drawImage(map,0,0,(int)(848*s),(int)(512*s),null);
   // highlights
   try{
    if(engine.phase==Phase.SETUP_RUSSIAN||engine.phase==Phase.SETUP_SWEDISH)
     for(Hex h:engine.setupHexes(actor()))hexPoly(g,h,new Color(255,255,0,70),Color.YELLOW);
    if(selectedUnit!=null){
     Unit u=engine.unit(selectedUnit);
     if(engine.phase==Phase.MOVE)for(Hex h:engine.moveDestinations(u).keySet())hexPoly(g,h,new Color(0,255,255,80),Color.CYAN);
     if(engine.phase==Phase.ADVANCE)for(Hex h:engine.advanceDestinations(u))hexPoly(g,h,new Color(255,128,0,90),Color.ORANGE);
     if(u.hex!=null)hexPoly(g,u.hex,null,Color.RED);
    }
    if(selectedTarget!=null){Unit t=engine.unit(selectedTarget);if(t.hex!=null)hexPoly(g,t.hex,new Color(255,0,0,70),Color.RED);}
    if(setupSelectedId!=null&&(engine.phase==Phase.SETUP_RUSSIAN||engine.phase==Phase.SETUP_SWEDISH)){
     Unit su=engine.unit(setupSelectedId);if(su.hex!=null)hexPoly(g,su.hex,null,Color.MAGENTA);
    }
    if(pendingRetreatOptions!=null){
     for(var o:pendingRetreatOptions){
      hexPoly(g,o.dest(),new Color(255,0,255,90),Color.MAGENTA);
      g.setColor(Color.MAGENTA);g.setStroke(new BasicStroke(3f));
      Point prev=null;
      for(Hex ph:o.path()){Point c=center(ph);
       if(prev!=null)g.drawLine(prev.x,prev.y,c.x,c.y);prev=c;}
      if(prev!=null)g.fillOval(prev.x-6,prev.y-6,12,12);
     }
     if(pendingRetreatUnit!=null&&pendingRetreatUnit.hex!=null)
      hexPoly(g,pendingRetreatUnit.hex,null,Color.RED);
    }
   }catch(Exception ignored){}
   // units (offset stacked melee attackers)
   Map<Hex,Integer> stack=new HashMap<>();
   for(Unit u:engine.units)if(u.hex!=null){
    int idx=stack.merge(u.hex,1,Integer::sum)-1;
    Point c=center(u.hex);int w=(int)(54*s),hh=(int)(54*s); // square counters
    int x=c.x-w/2+idx*(int)(18*s),y=c.y-hh/2+idx*(int)(10*s);
    BufferedImage img=counters.get(counterKey(u));
    if(img!=null)g.drawImage(img,x,y,w,hh,null);
    else{g.setColor(u.side==Side.RUSSIAN?Color.GREEN:Color.CYAN);g.fillRect(x,y,w,hh);}
    g.setColor(selectedShooters.contains(u.id)?Color.RED:Color.BLACK);
    g.setStroke(new BasicStroke(selectedShooters.contains(u.id)?3f:1.2f));g.drawRect(x,y,w,hh);
    if(u.advancing){g.setColor(Color.YELLOW);g.fillRect(x,y-14,74,14);g.setColor(Color.BLACK);
     g.setFont(new Font(Font.SANS_SERIF,Font.BOLD,10));g.drawString("ADVANCE",x+3,y-3);}
    if(u.fired||u.moved){g.setColor(new Color(0,0,0,90));g.fillRect(x,y+hh-12,w,12);}
   }
   // game-turn marker on the printed track below the map:
   // boxes 1,2,3,Night,4,5,6 are 50px wide from x=0, y=470..510 (map raster)
   {
    int idx=engine.night?3:engine.turn<=3?engine.turn-1:engine.turn; // 1,2,3 -> 0,1,2; Night 3; 4,5,6 -> 4,5,6
    int bx=(int)((idx*50+24)*s),by=(int)(472*s),bw=(int)(24*s);
    if(turnMarker!=null)g.drawImage(turnMarker,bx,by,bw,bw,null);
    else{g.setColor(Color.RED);g.fillOval(bx,by,bw,bw);}
   }
   if(pendingRetreatOptions!=null)
    for(var o:pendingRetreatOptions)hexPoly(g,o.dest(),null,Color.MAGENTA);
  }
 }
 public static void main(String[] args)throws Exception{
  SwingUtilities.invokeLater(()->{
   Main m=new Main();m.setVisible(true);
   for(String a:args)if(a.equals("--graded")){m.gradedBox.setSelected(true);m.newGame();}
   if(args.length>1&&(args[0].equals("--screenshot")||args[0].equals("--screenshot-retreat"))){
    m.ruControl.setSelectedIndex(0);m.seControl.setSelectedIndex(0);
    if(args[0].equals("--screenshot")){
     // mid-setup: some Russians placed, artillery selected in the list
     m.engine.placeSetup(0,new Hex(9,0));m.engine.placeSetup(6,new Hex(9,2));
     m.engine.placeSetup(8,new Hex(10,2));
     m.setupSelectedId=10; // artillery, chosen in the right-hand list
    }else{
     // retreat choice: Swedish brigade at (6,3) with highlighted options
     new KuortaneAi(KuortaneAi.Difficulty.NORMAL,7).act(m.engine);
     new KuortaneAi(KuortaneAi.Difficulty.NORMAL,8).act(m.engine);
     Unit victim=m.engine.unit(11);victim.hex=new Hex(6,3);
     m.pendingRetreatUnit=victim;
     m.pendingRetreatOptions=java.util.List.of(
      new Engine.RetreatOption(new Hex(4,2),java.util.List.of(new Hex(6,3),new Hex(5,3),new Hex(4,2))),
      new Engine.RetreatOption(new Hex(4,4),java.util.List.of(new Hex(6,3),new Hex(5,4),new Hex(4,4))));
     m.status.setText(victim.label()+" must retreat — click a highlighted hex");
    }
    m.refresh();
    if(args[0].equals("--screenshot-retreat"))
     m.status.setText(m.pendingRetreatUnit.label()+" must retreat — click a highlighted hex");
    javax.swing.Timer t=new javax.swing.Timer(900,e->{
     try{
      BufferedImage img=new BufferedImage(m.getWidth(),m.getHeight(),BufferedImage.TYPE_INT_RGB);
      m.paint(img.createGraphics());ImageIO.write(img,"png",new File(args[1]));
      System.out.println("screenshot "+args[1]);
     }catch(Exception ex){ex.printStackTrace();}
     System.exit(0);
    });t.setRepeats(false);t.start();
   }
  });
 }
}
