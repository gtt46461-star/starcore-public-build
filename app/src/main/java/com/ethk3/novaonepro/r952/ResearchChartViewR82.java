package com.ethk3.novaonepro.r952;
import android.content.Context;import android.graphics.Canvas;import android.graphics.Color;import android.graphics.Paint;import android.view.*;import android.app.AlertDialog;import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
/** Native local drawing from immutable bounded DTOs; no DB/network/model work in draw or touch. */
// Built only in code around one immutable Panel; never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
public final class ResearchChartViewR82 extends View {
 private final Panel panel;private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);private final float density;private final Map<String,float[]> nodes=new LinkedHashMap<>();private int selected=-1,selectedComponent=-1;
 private HeatGridR24 grid;
 private int heatPage;
 private boolean pressActive;
 private long layoutGeneration,downGeneration;
 private final boolean[] hidden=new boolean[12];
 private final PlotMarksR24 marks;
 private final android.graphics.Rect visible=new android.graphics.Rect();
 private final Runnable notifyDraw=this::reportObservation;
 private final ViewTreeObserver.OnScrollChangedListener scroll=this::checkSoon;
 private boolean scheduled;
 private final ViewTreeObserver.OnGlobalLayoutListener placement=this::checkSoon;
 public interface Observer {void onFrame(Frame frame);}
 public static final class Frame {
  public final long draw;
  public final int page,submitted,visible;
  public final String failure;
  public Frame(long draw,int page,int submitted,int visible,String failure){
   this.draw=draw;this.page=page;this.submitted=submitted;this.visible=visible;this.failure=failure;
  }
 }
 private Observer observer;
 public void observe(Observer callback){observer=callback;checkSoon();}
 private void checkSoon(){
  if(observer==null||!isAttachedToWindow()||scheduled)return;
  scheduled=true;postOnAnimation(notifyDraw);
 }
 private void reportObservation(){
  scheduled=false;
  if(observer==null||drawCount==0||!isAttachedToWindow()||!hasWindowFocus()||
          getWindowVisibility()!=VISIBLE||!isShown()||!getLocalVisibleRect(visible))return;
  for(View v=this;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)if(v.getAlpha()<=0)return;
  int count=marks.countVisible(visible.left,visible.top,visible.right,visible.bottom);
  String failure=lastDrawingFailure==null?"":lastDrawingFailure.getClass().getSimpleName();
  observer.onFrame(new Frame(drawCount,heatPage,drawnDataElements,count,failure));
 }
 @Override protected void onAttachedToWindow(){
  super.onAttachedToWindow(); getViewTreeObserver().addOnScrollChangedListener(scroll);
  getViewTreeObserver().addOnGlobalLayoutListener(placement);checkSoon();
 }
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)checkSoon();}
 @Override protected void onDetachedFromWindow(){
  removeCallbacks(notifyDraw); scheduled=false;
  if(getViewTreeObserver().isAlive()){
   getViewTreeObserver().removeOnScrollChangedListener(scroll);
   getViewTreeObserver().removeOnGlobalLayoutListener(placement);
  }
  changedGeometry();super.onDetachedFromWindow();
 }
 private void summaryDescription(){
  setContentDescription(panel.title+"。"+panel.note+"。点击图形选择真实样本或打开样本列表。");
 }
 private void changedGeometry(){
  if(selected>=0)summaryDescription();
  layoutGeneration++;selected=-1;selectedComponent=-1;grid=null;marks.size=0;nodes.clear();
  drawnDataElements=0;lastDrawingFailure=null;
 }
 @Override protected void onSizeChanged(int w,int h,int oldw,int oldh){
  super.onSizeChanged(w,h,oldw,oldh);changedGeometry();
 }
 private int columns(){return panel.matrixColumns.isEmpty()?Math.min(10,Math.max(1,panel.points.size())):panel.matrixColumns.size();}
 private int desiredHeight(){
  if("GRAPH".equals(panel.kind))return 340;
  if("HEATMAP".equals(panel.kind)){
   int rows=Math.max(1,(panel.points.size()+columns()-1)/columns());
   // Reserve the actual rounded grid pitch even at fractional densities.
   int cells=(int)Math.ceil(rows*dp(28)/density);
   return 84+cells;
  }
  return 270+17*(legendRows()-1);
 }
 public HeatGridR24 heatGrid(){return grid;}
 private HeatGridR24 gridFor(int page){
  return new HeatGridR24(getWidth(),getHeight(),density,columns(),panel.points.size(),page);
 }
 public int heatPages(){return getWidth()>0&&"HEATMAP".equals(panel.kind)&&panel.canDraw()?gridFor(heatPage).pages:0;}
 public int heatPage(){return Math.max(0,Math.min(heatPage,heatPages()-1));}
 public void turnHeatPage(int delta){
  int target=heatPage()+delta;
  if(target<0||target>=heatPages())return;
  heatPage=target;changedGeometry();invalidate();
 }
 public void showSeries(int index,boolean enabled){
  if(index<0||index>=hidden.length)throw new IllegalArgumentException("series index");
  hidden[index]=!enabled;
  changedGeometry();invalidate();
 }

 private int drawnDataElements;
 /** Data marks submitted by the last completed draw on this view's immutable panel. */
 public int drawnDataElements(){return drawnDataElements;}
 private long drawCount;private RuntimeException lastDrawingFailure;
 private final int blue=Color.rgb(63,181,255),green=Color.rgb(84,218,172),muted=Color.rgb(164,182,204);
 public ResearchChartViewR82(Context context,Panel panel){super(context);this.panel=panel;
 int components="LINES".equals(panel.kind)||"STACK".equals(panel.kind)?12:
     "TRIPLE".equals(panel.kind)||"LINE3".equals(panel.kind)?3:1;
 marks=new PlotMarksR24(components*panel.points.size()+panel.edges.size());
 density=getResources().getDisplayMetrics().density;summaryDescription();setFocusable(true);setClickable(true);}
 private int dp(float n){return Math.round(n*density);}private boolean finite(double v){return ChartGeometryR82.finite(v);}private String brief(String s,int n){if(s.length()<=n)return s;if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;return s.substring(0,n)+"…";}
 @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),resolveSize(dp(desiredHeight()),h));}
 private void text(Canvas c,String s,float x,float y,int color,float size){pen.setColor(color);pen.setTextSize(dp(size));pen.setStyle(Paint.Style.FILL);c.drawText(s,x,y,pen);}
 // The bounded range buffer is sized by the immutable panel and redraws are on demand, not animated.
 @android.annotation.SuppressLint("DrawAllocation")
 // R27.2: a drawing failure in one panel is shown in that panel; it never propagates to the UI thread.
 @Override protected void onDraw(Canvas c){drawCount++;drawnDataElements=0;lastDrawingFailure=null;marks.size=0;grid=null;
 try{if(getWidth()>dp(74)&&getHeight()>dp(54))draw0(c);}catch(RuntimeException failure){lastDrawingFailure=failure;drawnDataElements=0;marks.size=0;selected=-1;grid=null;nodes.clear();pen.setPathEffect(null);pen.setStyle(Paint.Style.FILL);c.drawColor(Color.rgb(19,34,53));text(c,"本图绘制失败："+failure.getClass().getSimpleName(),dp(16),dp(52),muted,13);}finally{checkSoon();}}
 @android.annotation.SuppressLint("DrawAllocation")
 private void draw0(Canvas c){c.drawColor(Color.rgb(19,34,53));if(!panel.canDraw()){text(c,"暂无真实可绘样本",dp(16),dp(52),muted,15);text(c,brief(panel.status,40),dp(16),dp(84),muted,12);return;}if(panel.kind.equals("GRAPH")){graph(c);return;}if(panel.kind.equals("HEATMAP")){heat(c);return;}if(panel.kind.equals("TRIPLE")||panel.kind.equals("LINE3")||panel.kind.equals("STACK")||panel.kind.equals("LINES")){multi(c);return;}
  float left=dp(56),right=getWidth()-dp(18),top=dp(24),bottom=getHeight()-dp(50);double[] vals=new double[panel.points.size()*4];int k=0;for(Point p:panel.points){vals[k++]=p.value;vals[k++]=p.lower;vals[k++]=p.upper;vals[k++]=p.open;}double[] range=ChartGeometryR82.range(vals,panel.refs);boolean reliability=panel.kind.equals("RELIABILITY");if(reliability)range=new double[]{0,1};double lo=range[0],hi=range[1];
  for(int i=0;i<=4;i++){double v=lo+(hi-lo)*i/4;float y=ChartGeometryR82.y(v,lo,hi,top,bottom);pen.setColor(Color.rgb(43,62,84));pen.setStrokeWidth(dp(1));c.drawLine(left,y,right,y,pen);text(c,String.format(Locale.ROOT,"%.3g",v),dp(3),y+dp(4),muted,11);}if(reliability){pen.setColor(muted);c.drawLine(left,bottom,right,top,pen);}refs(c,lo,hi,left,right,top,bottom);
  boolean bars=panel.kind.equals("BAR")||panel.kind.equals("EVENTS");float px=0,py=0;boolean previous=false;int n=panel.points.size();for(int i=0;i<n;i++){Point p=panel.points.get(i);float x=ChartGeometryR82.x(i,n,left,right);if(reliability){double expected=Panel.reliabilityPrediction(p);if(!finite(expected)){previous=false;continue;}x=left+(float)expected*(right-left);}if(!finite(p.value)){previous=false;continue;}float y=ChartGeometryR82.y(p.value,lo,hi,top,bottom);pen.setStrokeWidth(dp(2));pen.setColor(blue);
   if(panel.kind.equals("CANDLE")){if(!finite(p.open)||!finite(p.lower)||!finite(p.upper)){previous=false;continue;}pen.setColor(p.value>=p.open?green:Color.rgb(255,133,133));float open=ChartGeometryR82.y(p.open,lo,hi,top,bottom),width=Math.max(dp(2),Math.min(dp(9),(right-left)/n*.65f));c.drawLine(x,ChartGeometryR82.y(p.lower,lo,hi,top,bottom),x,ChartGeometryR82.y(p.upper,lo,hi,top,bottom),pen);c.drawRect(x-width/2,Math.min(y,open)-dp(.5f),x+width/2,Math.max(y,open)+dp(.5f),pen);}
   else {if(finite(p.lower)&&finite(p.upper)){pen.setColor(green);float a=ChartGeometryR82.y(p.lower,lo,hi,top,bottom),b=ChartGeometryR82.y(p.upper,lo,hi,top,bottom);c.drawLine(x,a,x,b,pen);c.drawLine(x-dp(3),a,x+dp(3),a,pen);c.drawLine(x-dp(3),b,x+dp(3),b,pen);pen.setColor(blue);}if(bars){float z=ChartGeometryR82.y(Math.max(lo,Math.min(hi,0)),lo,hi,top,bottom);c.drawLine(x,z,x,y,pen);}else if(previous&&!p.breakBefore)c.drawLine(px,py,x,y,pen);if(reliability && Boolean.FALSE.equals(p.supported)){
     pen.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,dp(4),pen);pen.setStyle(Paint.Style.FILL);
    }else c.drawCircle(x,y,dp(2.7f),pen);}marks.point(i,0,x,y,dp(2));drawnDataElements++;previous=true;px=x;py=y;}
  text(c,brief(panel.points.get(0).label,20),left,bottom+dp(20),muted,10);String tail=brief(panel.points.get(n-1).label,20);pen.setTextSize(dp(10));text(c,tail,Math.max(left,right-pen.measureText(tail)),bottom+dp(35),muted,10);
 }

 // R27 multi-series kinds. TRIPLE: REPLAY(open)/HOLDOUT(expected)/FUTURE(value) bars with the FUTURE Wilson whisker.
 // LINE3: three lines value/open/expected. STACK: stacked components in Point.stack. LINES: one line per stack index.
 private static final int[] PALETTE={Color.rgb(63,181,255),Color.rgb(255,170,80),Color.rgb(170,170,170),Color.rgb(255,110,110),Color.rgb(84,218,172),Color.rgb(200,140,255),Color.rgb(255,230,90),Color.rgb(255,150,210),Color.rgb(95,220,244),Color.rgb(191,224,134),Color.rgb(129,149,240),Color.rgb(241,208,172)};
 private void refs(Canvas c,double lo,double hi,float left,float right,float top,float bottom){if(panel.refs==null)return;pen.setStrokeWidth(dp(1));pen.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(5),dp(4)},0));for(int i=0;i<panel.refs.size();i++){double v=panel.refs.get(i);if(!finite(v)||v<lo||v>hi)continue;float y=ChartGeometryR82.y(v,lo,hi,top,bottom);pen.setColor(i==0?Color.rgb(150,150,150):Color.rgb(255,200,90));c.drawLine(left,y,right,y,pen);}pen.setPathEffect(null);}
 private void multi(Canvas c){float left=dp(56),right=getWidth()-dp(18),top=dp(30+17*(legendRows()-1)),bottom=getHeight()-dp(50);int n=panel.points.size();List<Double> vals=new ArrayList<>();
  for(Point p:panel.points){if(panel.kind.equals("STACK")){double s=0;if(p.stack!=null)for(double x:p.stack)if(finite(x)&&x>0)s+=x;vals.add(s);vals.add(0.0);}else if(panel.kind.equals("LINES")){if(p.stack!=null)for(double x:p.stack)vals.add(x);}else{vals.add(p.value);vals.add(p.open);vals.add(p.expected);vals.add(p.lower);vals.add(p.upper);}}
  if(panel.refs!=null)vals.addAll(panel.refs);double[] a=new double[vals.size()];for(int i=0;i<a.length;i++)a[i]=vals.get(i);double[] r=ChartGeometryR82.range(a);double lo=r[0],hi=r[1];
  for(int i=0;i<=4;i++){double v=lo+(hi-lo)*i/4;float y=ChartGeometryR82.y(v,lo,hi,top,bottom);pen.setColor(Color.rgb(43,62,84));pen.setStrokeWidth(dp(1));c.drawLine(left,y,right,y,pen);text(c,String.format(Locale.ROOT,"%.3g",v),dp(3),y+dp(4),muted,11);}
  refs(c,lo,hi,left,right,top,bottom);float slot=(right-left)/Math.max(1,n);
  if(panel.kind.equals("TRIPLE")){for(int i=0;i<n;i++){Point p=panel.points.get(i);float x0=left+i*slot+slot*.1f,w=slot*.8f/3;double[] v={p.open,p.expected,p.value};for(int k=0;k<3;k++){if(!finite(v[k]))continue;pen.setColor(PALETTE[k==0?2:k==1?1:0]);float y=ChartGeometryR82.y(v[k],lo,hi,top,bottom),z=ChartGeometryR82.y(Math.max(lo,0),lo,hi,top,bottom);float barLeft=x0+k*w,barRight=Math.max(barLeft+1,x0+(k+1)*w-dp(1));
     if(Math.abs(y-z)<1){c.drawLine(barLeft,y,barRight,y,pen);}
     else c.drawRect(barLeft,Math.min(y,z),barRight,Math.max(y,z),pen);
     marks.box(i,k,barLeft,Math.min(y,z),barRight,Math.max(Math.min(y,z)+1,Math.max(y,z)));drawnDataElements++;}
    if(finite(p.lower)&&finite(p.upper)){pen.setColor(Color.WHITE);pen.setStrokeWidth(dp(1.5f));float xm=x0+2.5f*w;c.drawLine(xm,ChartGeometryR82.y(p.lower,lo,hi,top,bottom),xm,ChartGeometryR82.y(p.upper,lo,hi,top,bottom),pen);}}
   legend(c,new String[]{"REPLAY","HOLDOUT","FUTURE"},new int[]{PALETTE[2],PALETTE[1],PALETTE[0]});}
  else if(panel.kind.equals("STACK")){for(int i=0;i<n;i++){Point p=panel.points.get(i);if(p.stack==null)continue;double base=0;float x0=left+i*slot+slot*.15f,x1=x0+slot*.7f;for(int k=0;k<p.stack.length;k++){double v=p.stack[k];if(!finite(v)||v<0)continue;pen.setColor(PALETTE[k%PALETTE.length]);
    if(v==0){float y=ChartGeometryR82.y(base,lo,hi,top,bottom);pen.setStrokeWidth(dp(2));c.drawLine(x0,y,x1,y,pen);marks.box(i,k,x0,y-1,x1,y+1);drawnDataElements++;continue;}
    float y0=ChartGeometryR82.y(base+v,lo,hi,top,bottom),y1=ChartGeometryR82.y(base,lo,hi,top,bottom);
    if(y1-y0<1)y1=y0+1;
    c.drawRect(x0,y0,x1,y1,pen);marks.box(i,k,x0,y0,x1,y1);drawnDataElements++;base+=v;}}legend(c,panel.series.toArray(new String[0]),PALETTE);}
  else{int k=panel.kind.equals("LINE3")?3:0;for(Point p:panel.points)if(p.stack!=null)k=Math.max(k,p.stack.length);for(int s=0;s<k;s++){if(hidden[s])continue;boolean prev=false;float px=0,py=0;pen.setColor(PALETTE[s%PALETTE.length]);pen.setStrokeWidth(dp(2));for(int i=0;i<n;i++){Point p=panel.points.get(i);double v=panel.kind.equals("LINE3")?(s==0?p.value:s==1?p.open:p.expected):(p.stack!=null&&s<p.stack.length?p.stack[s]:Double.NaN);if(!finite(v)){prev=false;continue;}float x=ChartGeometryR82.x(i,n,left,right),y=ChartGeometryR82.y(v,lo,hi,top,bottom);if(prev)seriesLine(c,s,px,py,x,y);c.drawCircle(x,y,dp(2),pen);marks.point(i,s,x,y,dp(2));drawnDataElements++;prev=true;px=x;py=y;}}
   String[] names=panel.series.isEmpty()?new String[0]:panel.series.toArray(new String[0]);legend(c,names,PALETTE);}
  text(c,brief(panel.points.get(0).label,20),left,bottom+dp(20),muted,10);String tail=brief(panel.points.get(n-1).label,20);pen.setTextSize(dp(10));text(c,tail,Math.max(left,right-pen.measureText(tail)),bottom+dp(35),muted,10);}
 private void seriesLine(Canvas canvas,int index,float x,float y,float x1,float y1){
  if(index%3==1)pen.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(6),dp(3)},0));
  if(index%3==2)pen.setPathEffect(new android.graphics.DashPathEffect(new float[]{dp(2),dp(2)},0));
  canvas.drawLine(x,y,x1,y1,pen);pen.setPathEffect(null);
 }
 private int legendRows(){
  return Math.max(1,panel.kind.equals("TRIPLE") ? 3 : panel.series.size());
 }
 private void legend(Canvas c,String[] names,int[] colors){
  for(int i=0;i<names.length;i++){
   float y=dp(16+i*17);
   pen.setColor(colors[i%colors.length]);
   if("LINES".equals(panel.kind)||"LINE3".equals(panel.kind)){
    pen.setStrokeWidth(dp(2));if(hidden[i])pen.setColor(muted);
    seriesLine(c,i,dp(6),y-dp(4),dp(24),y-dp(4));
   }else c.drawRect(dp(12),y-dp(9),dp(22),y+dp(1),pen);
   String label=(i+1)+" "+(hidden[i]?"隐藏 ":"")+names[i];
   pen.setTextSize(dp(11));
   int room=Math.max(1,getWidth()-dp(42));
   if(pen.measureText(label)>room)label=brief(label,Math.max(1,pen.breakText(label,true,Math.max(1,room-dp(12)),null)));
   text(c,label,dp(28),y,muted,11);
  }
 }

 // Round only the caption. Selection and accessibility details read
 // the original point from the immutable panel.
 public static String cellLabelR24(double v){
  if(!Double.isFinite(v))return "无有效观测";
  java.math.BigDecimal exact=java.math.BigDecimal.valueOf(v);
  java.math.BigDecimal shown=exact.round(new java.math.MathContext(5,java.math.RoundingMode.HALF_EVEN)).stripTrailingZeros();
  String label=shown.toPlainString();
  if(label.length()>14)label=shown.toEngineeringString();
  return (exact.compareTo(shown)==0?"":"约 ")+label;
 }
 private void heat(Canvas c){
  HeatGridR24 g=gridFor(heatPage);
  if(g.side<=0){text(c,"可用空间不足，请展开查看",dp(8),dp(42),muted,12);return;}
  if(!panel.matrixRows.isEmpty() && (g.rows!=panel.matrixRows.size() ||
        g.rows*g.columns!=panel.points.size()))throw new IllegalArgumentException("matrix axes");
  grid=g;heatPage=g.page;
  double[] values=new double[panel.points.size()];
  for(int i=0;i<values.length;i++)values[i]=panel.points.get(i).value;
  double[] range=ChartGeometryR82.range(values);
  pen.setTextSize(dp(11));
  for(int col=g.start;col<g.end;col++){
   String label=Integer.toString(col+1);
   text(c,label,g.x(col)+(g.side-pen.measureText(label))/2,g.top-dp(8),muted,11);
  }
  for(int row=0;row<g.rows;row++){
   String name=panel.matrixRows.isEmpty()?"位置 "+(row+1):brief(panel.matrixRows.get(row),6);
   text(c,name,dp(3),g.y(row*g.columns)+g.side*.67f,muted,9);
   for(int col=g.start;col<g.end;col++){
    int index=row*g.columns+col;
    if(index>=values.length)continue;
    double v=values[index];int x=g.x(index),y=g.y(index);
    float level=finite(v)?(float)((v-range[0])/(range[1]-range[0])):0;
    pen.setColor(finite(v)?Color.rgb((int)(32+30*level),(int)(70+130*level),(int)(105+125*level)):Color.rgb(47,52,62));
    c.drawRect(x,y,x+g.side,y+g.side,pen);
    if(finite(v)){
     marks.box(index,0,x,y,x+g.side,y+g.side);drawnDataElements++;
     if(values.length==1){
      String label="本格数值  "+cellLabelR24(v);
      pen.setTextSize(dp(13));
      float tx=x+g.side+dp(12);
      if(tx+pen.measureText(label)<=getWidth()-dp(6))text(c,label,tx,y+g.side*.67f,green,13);
     }
    }else text(c,"—",x+dp(7),y+dp(16),muted,10);
   }
  }
  text(c,(g.pages>1?"列 "+(g.start+1)+"–"+g.end+" / "+g.columns+"   ":"")+"灰格缺测，点格查看来源",dp(8),
       getHeight()-dp(10),muted,11);
 }
 private boolean originalPathsR24(){
  return "research-workbench".equals(panel.page)&&(panel.source.startsWith("r34_atomnet_optimizer_step /")
          ||panel.source.startsWith("r30r1_proposal /"));
 }
 private void originalPathsR24(Canvas c,List<String> names){
  nodes.putAll(ChartGeometryR82.originalPaths(names,getWidth(),getHeight()));
  int columns=1;
  for(Point point:panel.points){
   if(point.label.startsWith("2 "))columns=Math.max(columns,2);
   if(point.label.startsWith("3 "))columns=3;
  }
  int maxText=Math.max(1,getWidth()/columns-dp(12));
  pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(1.3f));
  for(Edge edge:panel.edges){
   float[] a=nodes.get(edge.from),b=nodes.get(edge.to);
   if(a==null||b==null)continue;
   pen.setColor(Color.rgb(83,158,177));float x=b[0],end=b[1]-dp(14);
   c.drawLine(a[0],a[1]+dp(14),x,end,pen);
   c.drawLine(x,end,x-dp(3),end-dp(4),pen);c.drawLine(x,end,x+dp(3),end-dp(4),pen);
   marks.point(0,0,(a[0]+x)/2,(a[1]+dp(14)+end)/2,1);drawnDataElements++;
  }
  pen.setTextSize(dp(11));
  for(Point point:panel.points){
   float[] xy=nodes.get(point.label);if(xy==null)continue;
   boolean waiting=point.label.contains("缺")||point.label.contains("待")||point.label.contains("未验证")
           ||point.label.contains("观察结算")&&!finite(point.value);
   int tone=waiting?Color.rgb(244,189,106):green;
   float x=xy[0],y=xy[1],half=maxText*.5f;
   pen.setStyle(Paint.Style.FILL);pen.setColor(waiting?Color.rgb(64,49,39):Color.rgb(23,58,70));
   c.drawRoundRect(x-half,y-dp(13),x+half,y+dp(13),dp(5),dp(5),pen);
   String label=point.label.replace("REAL","正式");
   if(pen.measureText(label)>maxText-dp(4))
    label=label.substring(0,pen.breakText(label,true,Math.max(0,maxText-dp(16)),null))+"…";
   text(c,label,x-pen.measureText(label)*.5f,y+dp(4),tone,11);
   marks.box(0,0,x-half,y-dp(13),x+half,y+dp(13));drawnDataElements++;
  }
 }
 private void graph(Canvas c){List<String> names=new ArrayList<>();for(Point p:panel.points)names.add(p.label);nodes.clear();if(originalPathsR24()){originalPathsR24(c,names);return;}nodes.putAll(panel.source.startsWith("r30r1_research_measure/")?ChartGeometryR82.researchGraph(names,getWidth(),getHeight()):ChartGeometryR82.graph(names,getWidth(),getHeight()));pen.setStrokeWidth(dp(1));for(Edge e:panel.edges){float[] f=nodes.get(e.from),t=nodes.get(e.to);if(f==null||t==null)continue;boolean solid=!panel.title.contains("谱系")||e.label.startsWith("VERIFIED");pen.setPathEffect(solid?null:new android.graphics.DashPathEffect(new float[]{dp(4),dp(4)},0));pen.setColor(solid?Color.rgb(84,218,172):Color.rgb(73,113,155));c.drawLine(f[0],f[1],t[0],t[1],pen);marks.point(0,0,(f[0]+t[0])/2,(f[1]+t[1])/2,1);drawnDataElements++;pen.setPathEffect(null);double a=Math.atan2(t[1]-f[1],t[0]-f[0]);float x=t[0]-(float)Math.cos(a)*dp(7),y=t[1]-(float)Math.sin(a)*dp(7);for(double da:new double[]{-.45,.45})c.drawLine(x,y,x-(float)Math.cos(a+da)*dp(7),y-(float)Math.sin(a+da)*dp(7),pen);}for(Map.Entry<String,float[]> e:nodes.entrySet()){float[] p=e.getValue();pen.setColor(green);c.drawCircle(p[0],p[1],dp(5),pen);marks.point(0,0,p[0],p[1],dp(4));drawnDataElements++;text(c,brief(e.getKey(),10),Math.max(dp(4),Math.min(getWidth()-dp(92),p[0]+dp(7))),p[1],muted,10);}}
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN: pressActive=true;downGeneration=layoutGeneration;return true;
   case MotionEvent.ACTION_CANCEL: pressActive=false;selected=-1;selectedComponent=-1;summaryDescription();return true;
   case MotionEvent.ACTION_UP:
    boolean obsolete=pressActive&&downGeneration!=layoutGeneration;
    pressActive=false;selected=-1;selectedComponent=-1;summaryDescription();
    if(obsolete||lastDrawingFailure!=null||marks.size==0&&grid==null)return true;
    try{select(e);}catch(RuntimeException failure){selected=-1;return true;}
    if(selected>=0)performClick();
    return true;
   default:return true;
  }
 }
 private void select(MotionEvent e){
  if(panel.points.isEmpty())return;
  float x=e.getX(),y=e.getY();
  if(!(x>=0&&x<getWidth()&&y>=0&&y<getHeight()))return;
  if("HEATMAP".equals(panel.kind)){
   if(grid!=null)selected=grid.hit(x,y);
   return;
  }
  if("GRAPH".equals(panel.kind)){
   double best=Double.POSITIVE_INFINITY;
   for(int i=0;i<panel.points.size();i++){
    float[] xy=nodes.get(panel.points.get(i).label);
    if(xy==null)continue;
    double d=Math.pow(x-xy[0],2)+Math.pow(y-xy[1],2);
    if(d<best){best=d;selected=i;}
   }
   return;
  }
  boolean slots="STACK".equals(panel.kind)||"TRIPLE".equals(panel.kind);
  boolean lines="LINE3".equals(panel.kind)||"LINES".equals(panel.kind);
  int left=dp(56),right=getWidth()-dp(18);
  int top=slots||lines?dp(30+17*(legendRows()-1)):dp(24);
  if(x<left-dp(5)||x>right+dp(5)||y<top-dp(6)||y>getHeight()-dp(44)||right<=left)return;
  if(slots){
   if(x<left||x>=right)return;
   selected=(int)((x-left)*panel.points.size()/(right-left));
  }else if(lines||"RELIABILITY".equals(panel.kind)){
   int entry=marks.closest(x,y,dp(18));
   if(entry>=0){selected=entry/16;if(lines)selectedComponent=entry%16;}
  }else selected=ChartGeometryR82.nearest(x,panel.points.size(),left,right);
 }
 @Override public boolean performClick(){
  super.performClick();
  try{if(selected>=0&&selected<panel.points.size())details();}
  catch(RuntimeException failure){/* window closed before dialog could attach */}
  return true;
 }
 public void openSample(int index){
  if(index<0||index>=panel.points.size())return;
  selected=index;selectedComponent=-1;performClick();
 }
 /** Plain-text description used by both the selected-point dialog and accessibility. */
 public String sampleDescription(int index){
  if(index<0||index>=panel.points.size())throw new IndexOutOfBoundsException("sample");
  Point p=panel.points.get(index);StringBuilder b=new StringBuilder();
  if("HEATMAP".equals(panel.kind)){
   int row=index/columns(),col=index%columns();
   b.append("行 ").append(row+1).append("  列 ").append(col+1).append("\n");
   if(row<panel.matrixRows.size())b.append(panel.matrixRows.get(row)).append("\n");
   if(col<panel.matrixColumns.size())b.append(panel.matrixColumns.get(col)).append("\n");
   if(!finite(p.value))b.append("灰格缺测，无有效观测。\n");
  }
  if(index==selected&&selectedComponent>=0&&selectedComponent<panel.series.size())
   b.append("点选序列 ").append(selectedComponent+1).append(" ").append(panel.series.get(selectedComponent)).append("\n");
  b.append("来源：").append(panel.source).append("\n窗口：").append(panel.window).append("\n").append(panel.note).append("\n\n").append(p.label).append("\n值：").append(finite(p.value)?p.value:"未知").append(panel.source.endsWith("/RESEARCH_BUDGET") && panel.series.contains("本会话计算CPU毫秒")?"  待处理量 ":"；N：").append(p.n<0?"未记录":p.n).append("\n区间：").append(finite(p.lower)?p.lower:"未知").append(" — ").append(finite(p.upper)?p.upper:"未知").append("\n").append(p.details);
  if(finite(p.expected))b.append("\n").append("TRIPLE".equals(panel.kind)?"HOLDOUT ": "RELIABILITY".equals(panel.kind)?"平均预测 ":"第三序列 ").append(p.expected);
  if(finite(p.open))b.append("\n").append("CANDLE".equals(panel.kind)?"开盘 ":"TRIPLE".equals(panel.kind)?"REPLAY ":"第二序列 ").append(p.open);
  if("LINE3".equals(panel.kind))for(int i=0;i<Math.min(panel.series.size(),3);i++){
   double value=i==0?p.value:i==1?p.open:p.expected;
   b.append("\n").append(i+1).append(" ").append(panel.series.get(i)).append("  ").append(finite(value)?value:"无观测");
  }
  if(p.stack!=null)for(int i=0;i<Math.max(panel.series.size(),p.stack.length);i++){
   b.append("\n").append(i+1).append(" ").append(i<panel.series.size()?panel.series.get(i):"未命名分量");
   b.append("  ").append(i<p.stack.length&&finite(p.stack[i])?p.stack[i]:"无观测");
  }
  for(Edge e:panel.edges)if(e.from.equals(p.label)||e.to.equals(p.label))b.append("\n").append(e.from).append(" → ").append(e.to).append("\n").append(e.label);
  return b.toString();
 }
 private void details(){
  if(panel.points.isEmpty())return;
  selected=Math.max(0,Math.min(selected,panel.points.size()-1));
  String b=sampleDescription(selected);
  setContentDescription(panel.title+"，"+b);
  if(getWindowToken()==null)return;
  android.widget.TextView t=new android.widget.TextView(getContext());t.setPadding(dp(16),dp(12),dp(16),dp(12));t.setText(b);t.setTextIsSelectable(true);android.widget.ScrollView s=new android.widget.ScrollView(getContext());s.addView(t);new AlertDialog.Builder(getContext()).setTitle(panel.title).setView(s).setPositiveButton("关闭",null).setNeutralButton("其他样本",(d,w)->{String[] labels=new String[panel.points.size()];for(int i=0;i<labels.length;i++)labels[i]=panel.points.get(i).label;new AlertDialog.Builder(getContext()).setItems(labels,(dialog,index)->{selected=index;selectedComponent=-1;details();}).show();}).show();}
}
