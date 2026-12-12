package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.nio.file.*;
import com.ethk3.novaonepro.AtomReplayR27;

/** Development comparison on the same locked report. It writes no predictions or approvals. */
public class Clock {
 static void check(boolean v){if(!v)throw new AssertionError();}
 static class Row {
  int index; int[] base=new int[10]; long known;
  AtomNetTrainerR27.Sample[] samples=new AtomNetTrainerR27.Sample[10];
  Row(int i,ReplayDatasetR27 d,AtomReplayR27.VisibleFrame in) {
   index=i;known=in.lastKnownAt;
   for(int j=0;j<10;j++){
    AtomReplayR27.Frame f=in.frame;
    double[] x=AtomNetR27.positionedInput(AtomReplayR27.features(f.values[j],f.present[j],true),j+1);
    samples[j]=new AtomNetTrainerR27.Sample(x,f.hit[j],f.actual[j]-1,AtomNetSessionR30.eventKey(d.issues[i],j+1));
    for(int digit:f.k3[j])base[j]|=1<<(digit-1);
    check(Integer.bitCount(base[j])==3 && x.length==182 && (f.hit[j]>0)==((base[j]&(1<<(f.actual[j]-1)))!=0));
   }
  }
 }
 static int mask(double[] v){
  int m=0;
  for(int i=0;i<3;i++){int max=-1;
   for(int k=0;k<10;k++)if((m&(1<<k))==0&&(max<0||v[k]>v[max]))max=k;
   m|=1<<max;
  }
  return m;
 }
 static class Count {
  int n,h,fix,base,win,loss,different,since,maxRun;double bs,prob;
  int[] piece=new int[4],size=new int[4];
  void add(double[] p,double[] f,int b,int digit,int fold){
   int m=mask(p),z=1<<digit;
   double a=0;
   for(int j=0;j<10;j++)if((m&(1<<j))!=0)a+=p[j];
   int v=(m&z)>0?1:0,w=(b&z)>0?1:0;
   h+=v;fix+=(mask(f)&z)>0?1:0;base+=w;win+=v*(1-w);loss+=w*(1-v);
   if(m!=b)different++;
   since=v==1?0:since+1;maxRun=Math.max(maxRun,since);n++;
   piece[fold]+=v;size[fold]++;bs+=(a-v)*(a-v);prob+=a;
  }
  Map<String,Object> out(){
   check(win-loss==h-base);
   Map<String,Object> o=new TreeMap<>();
   o.put("n",n);o.put("updated",h);o.put("frozen",fix);o.put("frequency",base);
   o.put("updatedOnly",win);o.put("frequencyOnly",loss);o.put("different",different);
   o.put("updatedBrier",Math.round(bs/n*1e8)/1e8);o.put("meanProbability",Math.round(prob/n*1e8)/1e8);
   o.put("hitsByQuarter",piece);o.put("byQuarterN",size);o.put("longestMiss",maxRun);return o;
  }
 }
 static Map<String,Object> run(ReplayDatasetR27 d,List<Row> rows)throws Exception{
  int n=rows.size(),cut=1200,end=rows.get(cut-1).index;
  AtomNetSessionR30 s=new AtomNetSessionR30(StatsR27.sha256("HOST_REUSED|"+end),d.issues[end],d.ordinals[end],182,9000,3000,0);
  s.cachePeriod=24+cut;s.materializedSamples=cut*10;s.bindReplayRolesR341();
  AtomNetSessionR30.Samples data=k->{check(k>=0&&k<12000);return rows.get(k/10).samples[k%10];};
  while(!s.ready()){s.work(data);check(s.units<25000);}
  AtomNetR27 immutable=s.trainer.net.copy();
  Count[] counts=new Count[11];for(int p=0;p<counts.length;p++)counts[p]=new Count();
  long last=0;for(int r=0;r<cut;r++)last=Math.max(last,d.knownAtR31[rows.get(r).index]);
  int restarts=0;
  for(int j=cut;j<n;j++){
   Row row=rows.get(j);int i=row.index;long ordinal=d.ordinals[i];
   check(row.known<=d.openTimeR31[i]-5000 && last<d.openTimeR31[i]-5000);
   check(s.consumableR31() && s.trainedThroughOrdinal()<ordinal);
   for(int p=0;p<10;p++){
    AtomNetTrainerR27.Sample z=row.samples[p];
    double[] v=NumberRankerAdapterR30.probabilities(s.trainer.net,z.x);
    double[] f=NumberRankerAdapterR30.probabilities(immutable,z.x);
    int fold=(j-cut)*4/(n-cut);
    counts[p].add(v,f,row.base[p],z.cls,fold);
    if(p==Math.floorMod(ordinal,10))counts[10].add(v,f,row.base[p],z.cls,fold);
   }
   for(int p=0;p<10;p++){
    s.online(row.samples[p],d.issues[i],ordinal,p+1);
    if(p==5&&j%137==0){
     byte[] x=s.encode();s=AtomNetSessionR30.decode(x,StatsR27.sha256(x));
     check(!s.consumableR31() && Arrays.equals(x,s.encode()));restarts++;
    }
   }
   last=d.knownAtR31[i];while(!s.ready()){s.work(data);check(s.units<25000);}
  }
  Map<String,Object> a=new TreeMap<>();a.put("trainSteps",s.step);a.put("onlineSteps",s.trainer.onlineSteps);a.put("restarts",restarts);
  for(int p=0;p<11;p++)a.put(p==10?"fixedRotation":"position"+(p+1),counts[p].out());
  return a;
 }
 public static void main(String[] args)throws Exception {
  List<ReplayDatasetR27.Row> raw=new ArrayList<>();List<Boolean> old=new ArrayList<>();
  for(String line:Files.readAllLines(Paths.get(args[0]))){
   String[] a=line.split(" ");int[] x=new int[10];for(int p=0;p<10;p++)x[p]=Integer.parseInt(a[5+p]);
   raw.add(new ReplayDatasetR27.Row(a[0],Long.parseLong(a[1]),x,Long.parseLong(a[2]),Long.parseLong(a[3]),ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
   old.add(a[4].equals("1"));
  }
  ReplayDatasetR27 d=ReplayDatasetR27.of(raw);
  check(d.size()==5000&&d.rejectedRows==0);
  SplitR27 split=SplitR27.of(d,null);
  Map<String,Object> out=new TreeMap<>();out.put("scope","REUSED_REPORT_HOST_ONLY");out.put("gaps",d.gaps());
  out.put("grid",Arrays.asList(split.trainSize(),split.selectSize(),split.holdoutSize(),d.size()-split.holdoutTo,split.holdoutAvailable));
  long asOf=Arrays.stream(d.knownAtR31).max().getAsLong();
  AtomInputPlanR23 plan=AtomInputPlanR23.prepare(d,asOf);
  check(plan.planHash.equals(AtomInputPlanR23.prepare(d,asOf).planHash));
  int refused=0;
  for(int bad=0;bad<3;bad++){
   try{plan.read(d,bad==0?-1:bad==1?plan.rows():0,bad==2?"bad":plan.planHash);throw new AssertionError();}
   catch(IllegalArgumentException expected){refused++;}
  }
  int priorRow=-1;
  for(int ix=0;ix<plan.rows();ix++){
   int k=plan.sourceRow(ix);
   check(k>priorRow&&k<split.selectTo&&(ix<plan.trainRows)==(k<split.trainTo));priorRow=k;
   if(ix%43==0||ix==plan.trainRows||ix==plan.rows()-1)check(plan.read(d,ix,plan.planHash).frame.actual[0]==d.draws[k][0]);
  }
  check(plan.rows()+plan.shortOrLate+plan.lateTrainLabels+plan.lateSelectLabels==split.selectTo-24);
  out.put("plan",Map.of("train",plan.trainRows,"select",plan.selectRows,"skipped",plan.shortOrLate,
    "lateTrain",plan.lateTrainLabels,"lateSelect",plan.lateSelectLabels,"rejected",refused,"planHash",plan.planHash));
  int[] caps={24,32,50,64,100,120,128,150,200,256,480,512};int[] available=new int[caps.length];
  int noInput=0,changed=0,unchanged=0,changedK=0,leak=0,pretrainDiff=0,pretrainAbsent=0,lateLabels=0,prevTargetBlocked=0;
  int lastPrefix=0,integrity=0,eq=0,late=0,dense=0,border=0;long prior=0;
  List<Row> shared=new ArrayList<>(),all=new ArrayList<>();
  for(int i=0;i<d.size();i++){
   long at=d.openTimeR31[i]-5000L;
   int valid=0;for(int j=i-1;j>=0&&d.ordinals[i]-d.ordinals[j]==i-j&&d.recordedDrawKnownByR341(j,at);j--)valid++;
   lastPrefix=valid;
   for(int k=0;k<caps.length;k++)if(valid>=caps[k])available[k]++;
   AtomReplayR27.VisibleFrame f=AtomReplayR27.buildAsOf(d,i,at);
   check((f==null)==(valid<24));
   boolean materialize=i>=24&&i<split.selectTo;
   if(f==null){
    noInput++;if(materialize)pretrainAbsent++;
    if(i>=24&&d.ordinals[i]-d.ordinals[i-24]==24)prevTargetBlocked++;
    continue;
   }
   int start=Math.max(0,i-480);
   if(Math.min(480,valid)<i-start){
    AtomReplayR27.Frame u=AtomReplayR27.build(d,i,i+1);
    boolean diff=!Arrays.deepEquals(u.values,f.frame.values)||!Arrays.deepEquals(u.present,f.frame.present);
    if(diff){changed++;if(materialize)pretrainDiff++;}else unchanged++;
    if(!Arrays.deepEquals(u.k3,f.frame.k3))changedK++;
   }
   if(i%131==0){
    int[] y=d.draws[i];d.draws[i]=y.clone();for(int p=0;p<10;p++)d.draws[i][p]=y[(p+1)%10];
    AtomReplayR27.VisibleFrame g=AtomReplayR27.buildAsOf(d,i,at);d.draws[i]=y;
    if(!g.historyHash.equals(f.historyHash)||!Arrays.deepEquals(g.frame.values,f.frame.values)
       ||!Arrays.deepEquals(g.frame.k3,f.frame.k3)||Arrays.equals(g.frame.actual,f.frame.actual))leak++;
    integrity++;
   }
   if(f.lastKnownAt==at)border++;
   if(materialize){
    check(plan.sourceRow(dense)==i && plan.depth(dense)==Math.min(480,valid));
    AtomReplayR27.VisibleFrame exact=plan.read(d,dense++,plan.planHash);
    check(exact.historyHash.equals(f.historyHash)&&Arrays.deepEquals(exact.frame.values,f.frame.values)
        &&Arrays.deepEquals(exact.frame.present,f.frame.present)&&Arrays.deepEquals(exact.frame.k3,f.frame.k3)
        &&Arrays.equals(exact.frame.actual,f.frame.actual));
   }
   Row row=new Row(i,d,f);
   if(old.get(i))shared.add(row); // Independent rev22 calendar keeps its own previous-label cutoff.
   if(prior>=at){lateLabels++;if(prior==at)eq++;else late++;continue;}
   all.add(row);prior=d.knownAtR31[i];
  }
  System.err.println("controls visible="+available[0]+" shared="+shared.size()+" late="+lateLabels+" flips="+integrity+" changed="+leak);
  check(leak==0 && shared.size()==2057 && integrity>5);
  check(dense==plan.rows());
  out.put("denseReadback",dense);out.put("priorEqual",eq);out.put("priorLater",late);out.put("visibleAtBoundary",border);
  out.put("historyThresholds",caps);out.put("visibleCounts",available);out.put("belowMinimum",noInput);out.put("lateInside24",prevTargetBlocked);
  out.put("shorterChangedFeatures",changed);out.put("shorterSameFeatures",unchanged);out.put("shorterChangedFrequencyAcrossTen",changedK);
  out.put("gridMaterializedRows",split.selectTo-24);out.put("gridNoAsOf",pretrainAbsent);out.put("gridFeatureDifference",pretrainDiff);
  out.put("lastTargetPrefix",lastPrefix);out.put("latePreviousTrainingLabel",lateLabels);out.put("flips",integrity);out.put("flipViolations",leak);
  out.put("sameCalendar",run(d,shared));out.put("availableCalendar",run(d,all));System.out.println(JsonR27.write(out));
 }
}
