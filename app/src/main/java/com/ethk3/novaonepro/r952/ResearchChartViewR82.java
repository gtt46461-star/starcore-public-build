package com.ethk3.novaonepro.r952;
import android.content.Context;import android.graphics.Canvas;import android.graphics.Color;import android.graphics.Paint;import android.view.*;import android.app.AlertDialog;import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
/** Native local drawing from immutable bounded DTOs; no DB/network/model work in draw or touch. */
// Built only in code around one immutable Panel; never inflated from XML.
@android.annotation.SuppressLint("ViewConstructor")
public final class ResearchChartViewR82 extends View {
 private final Panel panel;private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);private final float density;private final Map<String,float[]> nodes=new LinkedHashMap<>();private int selected;
 private int drawnDataElements;
 /** Data marks submitted by the last completed draw on this view's immutable panel. */
 public int drawnDataElements(){return drawnDataElements;}
 private long drawCount;private RuntimeException lastDrawingFailure;
 private final int blue=Color.rgb(63,181,255),green=Color.rgb(84,218,172),muted=Color.rgb(164,182,204);
 public ResearchChartViewR82(Context context,Panel panel){super(context);this.panel=panel;density=getResources().getDisplayMetrics().density;setContentDescription(panel.title+"。"+panel.note+"。点击图形选择真实样本或打开样本列表。");setFocusable(true);setClickable(true);}
 private int dp(float n){return Math.round(n*density);}private boolean finite(double v){return ChartGeometryR82.finite(v);}private String brief(String s,int n){if(s.length()<=n)return s;if(n>0&&Character.isHighSurrogate(s.charAt(n-1)))n--;return s.substring(0,n)+"…";}
 @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),resolveSize(dp(panel.kind.equals("GRAPH")?340:panel.kind.equals("HEATMAP")&&!panel.matrixRows.isEmpty()?Math.max(270,100+panel.matrixRows.size()*26):270+17*(legendRows()-1)),h));}
 private void text(Canvas c,String s,float x,float y,int color,float size){pen.setColor(color);pen.setTextSize(dp(size));pen.setStyle(Paint.Style.FILL);c.drawText(s,x,y,pen);}
 // The bounded range buffer is sized by the immutable panel and redraws are on demand, not animated.
 @android.annotation.SuppressLint("DrawAllocation")
 // R27.2: a drawing failure in one panel is shown in that panel; it never propagates to the UI thread.
 @Override protected void onDraw(Canvas c){drawCount++;drawnDataElements=0;lastDrawingFailure=null;try{draw0(c);}catch(RuntimeException failure){lastDrawingFailure=failure;drawnDataElements=0;pen.setPathEffect(null);c.drawColor(Color.rgb(19,34,53));text(c,"本图绘制失败："+failure.getClass().getSimpleName(),dp(16),dp(52),muted,13);}}
 @android.annotation.SuppressLint("DrawAllocation")
 private void draw0(Canvas c){c.drawColor(Color.rgb(19,34,53));if(!panel.canDraw()){text(c,"暂无真实可绘样本",dp(16),dp(52),muted,15);text(c,brief(panel.status,40),dp(16),dp(84),muted,12);return;}if(panel.kind.equals("GRAPH")){graph(c);return;}if(panel.kind.equals("HEATMAP")){heat(c);return;}if(panel.kind.equals("TRIPLE")||panel.kind.equals("LINE3")||panel.kind.equals("STACK")||panel.kind.equals("LINES")){multi(c);return;}
  float left=dp(56),right=getWidth()-dp(18),top=dp(24),bottom=getHeight()-dp(50);double[] vals=new double[panel.points.size()*4];int k=0;for(Point p:panel.points){vals[k++]=p.value;vals[k++]=p.lower;vals[k++]=p.upper;vals[k++]=p.open;}double[] range=ChartGeometryR82.range(vals,panel.refs);boolean reliability=panel.kind.equals("RELIABILITY");if(reliability)range=new double[]{0,1};double lo=range[0],hi=range[1];
  for(int i=0;i<=4;i++){double v=lo+(hi-lo)*i/4;float y=ChartGeometryR82.y(v,lo,hi,top,bottom);pen.setColor(Color.rgb(43,62,84));pen.setStrokeWidth(dp(1));c.drawLine(left,y,right,y,pen);text(c,String.format(Locale.ROOT,"%.3g",v),dp(3),y+dp(4),muted,11);}if(reliability){pen.setColor(muted);c.drawLine(left,bottom,right,top,pen);}refs(c,lo,hi,left,right,top,bottom);
  boolean bars=panel.kind.equals("BAR")||panel.kind.equals("EVENTS");float px=0,py=0;boolean previous=false;int n=panel.points.size();for(int i=0;i<n;i++){Point p=panel.points.get(i);float x=ChartGeometryR82.x(i,n,left,right);if(reliability){double expected=Panel.reliabilityPrediction(p);if(!finite(expected)){previous=false;continue;}x=left+(float)expected*(right-left);}if(!finite(p.value)){previous=false;continue;}float y=ChartGeometryR82.y(p.value,lo,hi,top,bottom);pen.setStrokeWidth(dp(2));pen.setColor(blue);
   if(panel.kind.equals("CANDLE")){if(!finite(p.open)||!finite(p.lower)||!finite(p.upper)){previous=false;continue;}pen.setColor(p.value>=p.open?green:Color.rgb(255,133,133));float open=ChartGeometryR82.y(p.open,lo,hi,top,bottom),width=Math.max(dp(2),Math.min(dp(9),(right-left)/n*.65f));c.drawLine(x,ChartGeometryR82.y(p.lower,lo,hi,top,bottom),x,ChartGeometryR82.y(p.upper,lo,hi,top,bottom),pen);c.drawRect(x-width/2,Math.min(y,open)-dp(.5f),x+width/2,Math.max(y,open)+dp(.5f),pen);}
   else {if(finite(p.lower)&&finite(p.upper)){pen.setColor(green);float a=ChartGeometryR82.y(p.lower,lo,hi,top,bottom),b=ChartGeometryR82.y(p.upper,lo,hi,top,bottom);c.drawLine(x,a,x,b,pen);c.drawLine(x-dp(3),a,x+dp(3),a,pen);c.drawLine(x-dp(3),b,x+dp(3),b,pen);pen.setColor(blue);}if(bars){float z=ChartGeometryR82.y(Math.max(lo,Math.min(hi,0)),lo,hi,top,bottom);c.drawLine(x,z,x,y,pen);}else if(previous)c.drawLine(px,py,x,y,pen);if(reliability && Boolean.FALSE.equals(p.supported)){
     pen.setStyle(Paint.Style.STROKE);c.drawCircle(x,y,dp(4),pen);pen.setStyle(Paint.Style.FILL);
    }else c.drawCircle(x,y,dp(2.7f),pen);}drawnDataElements++;previous=true;px=x;py=y;}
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
     drawnDataElements++;}
    if(finite(p.lower)&&finite(p.upper)){pen.setColor(Color.WHITE);pen.setStrokeWidth(dp(1.5f));float xm=x0+2.5f*w;c.drawLine(xm,ChartGeometryR82.y(p.lower,lo,hi,top,bottom),xm,ChartGeometryR82.y(p.upper,lo,hi,top,bottom),pen);}}
   legend(c,new String[]{"REPLAY","HOLDOUT","FUTURE"},new int[]{PALETTE[2],PALETTE[1],PALETTE[0]});}
  else if(panel.kind.equals("STACK")){for(int i=0;i<n;i++){Point p=panel.points.get(i);if(p.stack==null)continue;double base=0;float x0=left+i*slot+slot*.15f,x1=x0+slot*.7f;for(int k=0;k<p.stack.length;k++){double v=p.stack[k];if(!finite(v)||v<0)continue;pen.setColor(PALETTE[k%PALETTE.length]);
    if(v==0){float y=ChartGeometryR82.y(base,lo,hi,top,bottom);pen.setStrokeWidth(dp(2));c.drawLine(x0,y,x1,y,pen);drawnDataElements++;continue;}
    c.drawRect(x0,ChartGeometryR82.y(base+v,lo,hi,top,bottom),x1,ChartGeometryR82.y(base,lo,hi,top,bottom),pen);drawnDataElements++;base+=v;}}legend(c,panel.series.toArray(new String[0]),PALETTE);}
  else{int k=panel.kind.equals("LINE3")?3:0;for(Point p:panel.points)if(p.stack!=null)k=Math.max(k,p.stack.length);for(int s=0;s<k;s++){boolean prev=false;float px=0,py=0;pen.setColor(PALETTE[s%PALETTE.length]);pen.setStrokeWidth(dp(2));for(int i=0;i<n;i++){Point p=panel.points.get(i);double v=panel.kind.equals("LINE3")?(s==0?p.value:s==1?p.open:p.expected):(p.stack!=null&&s<p.stack.length?p.stack[s]:Double.NaN);if(!finite(v)){prev=false;continue;}float x=ChartGeometryR82.x(i,n,left,right),y=ChartGeometryR82.y(v,lo,hi,top,bottom);if(prev)c.drawLine(px,py,x,y,pen);c.drawCircle(x,y,dp(2),pen);drawnDataElements++;prev=true;px=x;py=y;}}
   String[] names=panel.series.isEmpty()?new String[0]:panel.series.toArray(new String[0]);legend(c,names,PALETTE);}
  text(c,brief(panel.points.get(0).label,20),left,bottom+dp(20),muted,10);String tail=brief(panel.points.get(n-1).label,20);pen.setTextSize(dp(10));text(c,tail,Math.max(left,right-pen.measureText(tail)),bottom+dp(35),muted,10);}
 private int legendRows(){
  return Math.max(1,panel.kind.equals("TRIPLE") ? 3 : panel.series.size());
 }
 private void legend(Canvas c,String[] names,int[] colors){
  for(int i=0;i<names.length;i++){
   float y=dp(16+i*17);
   pen.setColor(colors[i%colors.length]);
   c.drawRect(dp(12),y-dp(9),dp(22),y+dp(1),pen);
   String label=(i+1)+" "+names[i];
   pen.setTextSize(dp(11));
   int room=Math.max(1,getWidth()-dp(42));
   if(pen.measureText(label)>room)label=brief(label,Math.max(1,pen.breakText(label,true,Math.max(1,room-dp(12)),null)));
   text(c,label,dp(28),y,muted,11);
  }
 }

 private void heat(Canvas c){if(!panel.matrixRows.isEmpty()&&!panel.matrixColumns.isEmpty()){float left=dp(110),top=dp(44),size=Math.min((getWidth()-left-dp(18))/panel.matrixColumns.size(),dp(26));double[] values=new double[panel.points.size()];for(int i=0;i<values.length;i++)values[i]=panel.points.get(i).value;double[] range=ChartGeometryR82.range(values);for(int row=0;row<panel.matrixRows.size();row++){text(c,brief(panel.matrixRows.get(row),17),dp(3),top+(row+.7f)*size,muted,9);for(int col=0;col<panel.matrixColumns.size();col++){double v=values[row*panel.matrixColumns.size()+col];float level=finite(v)?(float)((v-range[0])/(range[1]-range[0])):0;pen.setColor(finite(v)?Color.rgb((int)(32+30*level),(int)(70+130*level),(int)(105+125*level)):Color.rgb(47,52,62));c.drawRect(left+col*size,top+row*size,left+(col+1)*size-dp(1),top+(row+1)*size-dp(1),pen);if(finite(v))drawnDataElements++;}}for(int col=0;col<panel.matrixColumns.size();col++)text(c,brief(panel.matrixColumns.get(col),8),left+col*size,top-dp(8),muted,9);text(c,"灰格=未知；点格查看原对象、支持期和区间",dp(8),getHeight()-dp(14),muted,11);return;}float size=Math.min((getWidth()-dp(32))/10f,dp(26));double[] values=new double[panel.points.size()];for(int i=0;i<values.length;i++)values[i]=panel.points.get(i).value;double[] r=ChartGeometryR82.range(values);for(int i=0;i<values.length;i++){double v=values[i];float x=dp(16)+(i%10)*size,y=dp(20)+(i/10)*size,level=finite(v)?(float)((v-r[0])/(r[1]-r[0])):0;pen.setColor(finite(v)?Color.rgb((int)(32+30*level),(int)(70+130*level),(int)(105+125*level)):Color.rgb(47,52,62));c.drawRect(x,y,x+size-dp(1),y+size-dp(1),pen);if(finite(v))drawnDataElements++;}text(c,"灰格=未知；色阶按当前面板范围",dp(16),getHeight()-dp(14),muted,11);}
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
   drawnDataElements++;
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
   drawnDataElements++;
  }
 }
 private void graph(Canvas c){List<String> names=new ArrayList<>();for(Point p:panel.points)names.add(p.label);nodes.clear();if(originalPathsR24()){originalPathsR24(c,names);return;}nodes.putAll(panel.source.startsWith("r30r1_research_measure/")?ChartGeometryR82.researchGraph(names,getWidth(),getHeight()):ChartGeometryR82.graph(names,getWidth(),getHeight()));pen.setStrokeWidth(dp(1));for(Edge e:panel.edges){float[] f=nodes.get(e.from),t=nodes.get(e.to);if(f==null||t==null)continue;boolean solid=!panel.title.contains("谱系")||e.label.startsWith("VERIFIED");pen.setPathEffect(solid?null:new android.graphics.DashPathEffect(new float[]{dp(4),dp(4)},0));pen.setColor(solid?Color.rgb(84,218,172):Color.rgb(73,113,155));c.drawLine(f[0],f[1],t[0],t[1],pen);drawnDataElements++;pen.setPathEffect(null);double a=Math.atan2(t[1]-f[1],t[0]-f[0]);float x=t[0]-(float)Math.cos(a)*dp(7),y=t[1]-(float)Math.sin(a)*dp(7);for(double da:new double[]{-.45,.45})c.drawLine(x,y,x-(float)Math.cos(a+da)*dp(7),y-(float)Math.sin(a+da)*dp(7),pen);}for(Map.Entry<String,float[]> e:nodes.entrySet()){float[] p=e.getValue();pen.setColor(green);c.drawCircle(p[0],p[1],dp(5),pen);drawnDataElements++;text(c,brief(e.getKey(),10),Math.max(dp(4),Math.min(getWidth()-dp(92),p[0]+dp(7))),p[1],muted,10);}}
 @Override public boolean onTouchEvent(MotionEvent e){if(e.getAction()!=MotionEvent.ACTION_UP)return true;try{select(e);}catch(RuntimeException failure){return true;}return performClick();}
 private void select(MotionEvent e){if(panel.points.isEmpty())return;if(panel.kind.equals("GRAPH")){double best=Double.POSITIVE_INFINITY;for(int i=0;i<panel.points.size();i++){float[] xy=nodes.get(panel.points.get(i).label);if(xy==null)continue;double d=Math.pow(e.getX()-xy[0],2)+Math.pow(e.getY()-xy[1],2);if(d<best){best=d;selected=i;}}}else if(panel.kind.equals("HEATMAP")&&!panel.matrixRows.isEmpty()){float left=dp(110),top=dp(44),size=Math.min((getWidth()-left-dp(18))/panel.matrixColumns.size(),dp(26));int col=Math.max(0,Math.min(panel.matrixColumns.size()-1,(int)((e.getX()-left)/size))),row=Math.max(0,Math.min(panel.matrixRows.size()-1,(int)((e.getY()-top)/size)));selected=row*panel.matrixColumns.size()+col;}else if(panel.kind.equals("HEATMAP")){float size=Math.min((getWidth()-dp(32))/10f,dp(26));int col=Math.max(0,Math.min(9,(int)((e.getX()-dp(16))/size))),row=Math.max(0,(int)((e.getY()-dp(20))/size));selected=Math.min(panel.points.size()-1,row*10+col);}else if(panel.kind.equals("RELIABILITY")){double best=Double.POSITIVE_INFINITY;for(int i=0;i<panel.points.size();i++){double x=Panel.reliabilityPrediction(panel.points.get(i)),d=Math.abs(e.getX()-(dp(56)+x*(getWidth()-dp(74))));if(finite(x)&&d<best){best=d;selected=i;}}}else if(panel.kind.equals("STACK")||panel.kind.equals("TRIPLE")){
   int n=panel.points.size();int i=(int)((e.getX()-dp(56))*n/Math.max(1,getWidth()-dp(74)));selected=Math.max(0,Math.min(n-1,i));
  }else selected=ChartGeometryR82.nearest(e.getX(),panel.points.size(),dp(56),getWidth()-dp(18));}
 @Override public boolean performClick(){super.performClick();try{if(getWindowToken()!=null)details();}catch(RuntimeException failure){/* BadToken/stale window: no dialog */}return true;}
 private void details(){if(panel.points.isEmpty())return;selected=Math.max(0,Math.min(selected,panel.points.size()-1));Point p=panel.points.get(selected);StringBuilder b=new StringBuilder("来源：").append(panel.source).append("\n窗口：").append(panel.window).append("\n").append(panel.note).append("\n\n").append(p.label).append("\n值：").append(finite(p.value)?p.value:"未知").append(panel.source.endsWith("/RESEARCH_BUDGET") && panel.series.contains("本会话计算CPU毫秒")?"  待处理量 ":"；N：").append(p.n<0?"未记录":p.n).append("\n区间：").append(finite(p.lower)?p.lower:"未知").append(" — ").append(finite(p.upper)?p.upper:"未知").append("\n").append(p.details);
  if(finite(p.expected))b.append("\n").append("TRIPLE".equals(panel.kind)?"HOLDOUT ": "RELIABILITY".equals(panel.kind)?"平均预测 ":"第三序列 ").append(p.expected);
  if(finite(p.open))b.append("\n").append("CANDLE".equals(panel.kind)?"开盘 ":"TRIPLE".equals(panel.kind)?"REPLAY ":"第二序列 ").append(p.open);
  if(p.stack!=null)for(int i=0;i<Math.max(panel.series.size(),p.stack.length);i++){
   b.append("\n").append(i+1).append(" ").append(i<panel.series.size()?panel.series.get(i):"未命名分量");
   b.append("  ").append(i<p.stack.length&&finite(p.stack[i])?p.stack[i]:"无观测");
  }
  for(Edge e:panel.edges)if(e.from.equals(p.label)||e.to.equals(p.label))b.append("\n").append(e.from).append(" → ").append(e.to).append("\n").append(e.label);android.widget.TextView t=new android.widget.TextView(getContext());t.setPadding(dp(16),dp(12),dp(16),dp(12));t.setText(b);t.setTextIsSelectable(true);android.widget.ScrollView s=new android.widget.ScrollView(getContext());s.addView(t);new AlertDialog.Builder(getContext()).setTitle(panel.title).setView(s).setPositiveButton("关闭",null).setNeutralButton("其他样本",(d,w)->{String[] labels=new String[panel.points.size()];for(int i=0;i<labels.length;i++)labels[i]=panel.points.get(i).label;new AlertDialog.Builder(getContext()).setItems(labels,(dialog,index)->{selected=index;details();}).show();}).show();}
}
