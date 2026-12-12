package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.*;
import java.util.*;
import java.nio.file.*;
/** Host research only. Every period commits ten inputs before any are consumed. */
public final class Study {
 static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int[] three(double[] p){
  int[] out=new int[3]; boolean[] used=new boolean[10];
  for(int i=0;i<3;i++){int best=-1;for(int k=0;k<10;k++)if(!used[k]&&(best<0||p[k]>p[best]))best=k;
   used[best]=true;out[i]=best+1;}
  Arrays.sort(out);return out;
 }
 static int hit(int[] a,int y){return Arrays.binarySearch(a,y+1)>=0?1:0;}
 static AtomNetSessionR30 restart(AtomNetSessionR30 s){
  byte[] b=s.encode(); AtomNetSessionR30 r=AtomNetSessionR30.decode(b,StatsR27.sha256(b));
  require(Arrays.equals(b,r.encode()),"checkpoint roundtrip"); return r;
 }
 static final class Record {
  int n,hits,miss,worst,vsFixed,vsBase,onlyWin,onlyLoss;
  double log,bs;int[] parts=new int[4];StringBuilder path=new StringBuilder();
  void add(int[] x,int y,int[] fixed,int[] base,double[] probs){
   int v=hit(x,y); hits+=v;miss=v==1?0:miss+1;worst=Math.max(worst,miss);
   if(!Arrays.equals(x,fixed))vsFixed++;if(!Arrays.equals(x,base))vsBase++;
   if(v>hit(fixed,y))onlyWin++;if(v<hit(fixed,y))onlyLoss++;
   parts[Math.min(3,n/215)]+=v;n++;path.append(Arrays.toString(x));
   if(probs!=null){
    log-=Math.log(Math.max(1e-15,probs[y]));
    for(int c=0;c<10;c++){double e=probs[c]-(c==y?1:0);bs+=e*e;}
   }
  }
  String json(boolean scores){
   return "{\"actions\":"+n+",\"hits\":"+hits+",\"longestMiss\":"+worst+",\"byPart\":"+Arrays.toString(parts)+
    ",\"changesVsFixed\":"+vsFixed+",\"changesVsF120\":"+vsBase+",\"onlyWinVsFixed\":"+onlyWin+",\"onlyLossVsFixed\":"+onlyLoss+
    ",\"trace\":\""+StatsR27.sha256(path.toString())+"\""+(scores?",\"classCE\":"+Math.round(log/n*1e8)/1e8+",\"classBrierSum\":"+Math.round(bs/n*1e8)/1e8:"")+"}";
  }
 }
 static int[] ablated(AtomNetR27 m,double[] x,int from,int to){
  x=x.clone();Arrays.fill(x,from,to,.5);return three(NumberRankerAdapterR30.probabilities(m,x));
 }
 public static void main(String[] argv)throws Exception{
  List<String> lines=Files.readAllLines(Paths.get(argv[0]));
  int len=lines.size();int[][] draws=new int[len][10];String[] issue=new String[len];long[] order=new long[len],open=new long[len],seen=new long[len];
  List<Integer> keep=new ArrayList<>();int[] eligible=AtomReplayR27.eligible();
  require(eligible.length==165,"eligible");GenesisSchemaRegistryR915.assertContract();
  for(int i=0;i<len;i++){
   String[] r=lines.get(i).split(" ");issue[i]=r[0];order[i]=Long.parseLong(r[1]);open[i]=Long.parseLong(r[2]);seen[i]=Long.parseLong(r[3]);
   if(r[4].equals("1"))keep.add(i);
   for(int p=0;p<10;p++)draws[i][p]=Integer.parseInt(r[5+p]);
  }
  final int train=900,select=300,cut=train+select;
  require(keep.size()==2057,"calendar");
  int[] support=new int[165]; double[] lo=new double[165],hi=new double[165];Arrays.fill(lo,2);
  int[] support1=new int[165];double[] lo1=lo.clone(),hi1=hi.clone();
  List<AtomNetTrainerR27.Sample> samples=new ArrayList<>();List<int[]> bases=new ArrayList<>();
  int changedTargetTests=0;
  for(int i:keep){
   require(order[i]-order[i-128]==128,"gap");
   for(int k=i-128;k<i;k++)require(seen[k]<open[i]-5000,"late feature");
   AtomReplayR27.Frame f=AtomReplayR27.sample(issue,order,draws,i);
   if(samples.size()%1310==0){
    int[] y=draws[i];draws[i]=y.clone();for(int k=0;k<10;k++)draws[i][k]=y[(k+1)%10];
    AtomReplayR27.Frame alt=AtomReplayR27.sample(issue,order,draws,i);draws[i]=y;
    require(Arrays.deepEquals(f.values,alt.values)&&Arrays.deepEquals(f.present,alt.present)&&Arrays.deepEquals(f.k3,alt.k3)
      && !Arrays.equals(f.actual,alt.actual),"target leak");changedTargetTests++;
   }
   bases.add(f.k3[0]);
   for(int p=0;p<10;p++){
    require(f.values[p].length==240&&f.actual[p]==draws[i][p],"frame");
    for(int k=180;k<200;k++)require(!f.present[p][k]&&f.values[p][k]==0,"post-draw atom");
    if(samples.size()<train*10)for(int k=0;k<165;k++){
     int j=eligible[k];if(!f.present[p][j])continue;
     double z=f.values[p][j];support[k]++;lo[k]=Math.min(lo[k],z);hi[k]=Math.max(hi[k],z);
     if(p==0){support1[k]++;lo1[k]=Math.min(lo1[k],z);hi1[k]=Math.max(hi1[k],z);}
    }
    double[] x=AtomNetR27.positionedInput(AtomReplayR27.features(f.values[p],f.present[p],true),p+1);
    samples.add(new AtomNetTrainerR27.Sample(x,f.hit[p],f.actual[p]-1,AtomNetSessionR30.eventKey(issue[i],p+1)));
   }
  }
  int flat=0,missing=0,flat1=0,missing1=0;
  StringBuilder flatIds=new StringBuilder(),missingIds=new StringBuilder();
  for(int i=0;i<eligible.length;i++){
   if(support[i]==0){missing++;missingIds.append(eligible[i]).append(' ');}
   else if(hi[i]-lo[i]<=1e-12){flat++;flatIds.append(eligible[i]).append(' ');}
   if(support1[i]==0)missing1++;else if(hi1[i]-lo1[i]<=1e-12)flat1++;
  }
  int end=keep.get(cut-1);int dim=samples.get(0).x.length;
  AtomNetSessionR30 s=new AtomNetSessionR30(StatsR27.sha256(String.join("\n",lines.subList(0,end+1))),issue[end],order[end],dim,10*train,10*select,0);
  s.cachePeriod=AtomReplayR27.MIN_ROWS+cut;s.materializedSamples=cut*10;s.bindReplayRolesR341();
  AtomNetSessionR30.Samples data=(k)->{require(k>=0&&k<cut*10,"training crossed cutoff");return samples.get(k);};
  int passes=0,changed=0,stepCount=0;long available=0;
  for(int j=0;j<cut;j++)available=Math.max(available,seen[keep.get(j)]);
  while(!s.ready()){
   int prev=s.step;s.work(data);
   if(s.step>prev){
    AtomNetR27.OptimizerStep step=s.trainer.net.lastStep();stepCount++;
    if(step.gradientNorm>0&&step.parameterChange>0&&!step.parametersAfter.equals(step.parametersBefore))changed++;
   }
   if(s.units==1||s.units%521==0){s=restart(s);passes++;}
   require(s.units<12000,"infinite training");
  }
  require(changed==stepCount&&changed==s.step&&s.consumableR31(),"numerical steps");
  s=restart(s);passes++;AtomNetR27 fixed=s.trainer.net.copy();
  Record a=new Record(),b=new Record(),c=new Record();
  int constant=0,group=0,raw=0,view=0,rollback=0;long online=0;double refLoss=0,rawLoss=0;
  // Attack the local cursor in isolation. The production wrapper also verifies the source clock.
  int refused=0;
  int ix=keep.get(cut); String target=issue[ix];
  for(int m=0;m<4;m++){
   AtomNetSessionR30 probe=restart(s);
   if(m!=0)probe.online(samples.get(cut*10),target,order[ix],1);
   byte[] before=probe.encode();
   try{
    if(m==0)probe.online(samples.get(cut*10),target,order[end],1);
    if(m==1)probe.online(samples.get(cut*10+1),target,order[ix]+1,2);
    if(m==2)probe.online(samples.get(cut*10),target,order[ix],1);
    if(m==3)probe.online(samples.get(cut*10+1),target,order[ix],2,StatsR27.sha256("changed"));
   }catch(IllegalStateException e){
    require(Arrays.equals(before,probe.encode()),"failed attempt moved state");refused++;
   }
  }
  int trainedEpochs=s.epoch;String init=StatsR27.sha256(fixed.encode());
  for(int j=cut;j<keep.size();j++){
   int i=keep.get(j);require(s.consumableR31()&&available<open[i]-5000,"unavailable weights");
   AtomNetTrainerR27.Sample q=samples.get(j*10);AtomNetR27 net=s.trainer.net;
   double[] p=NumberRankerAdapterR30.probabilities(net,q.x),pf=NumberRankerAdapterR30.probabilities(fixed,q.x);
   int[] x=three(p),y=three(pf),z=bases.get(j);int label=q.cls;require(q.y==hit(z,label),"target");
   if(net.referenceHitReadoutR341())constant++;
   double e=net.predict(q.x)-q.y;refLoss+=e*e;e=net.validationHitR341(q.x)-q.y;rawLoss+=e*e;
   if(!Arrays.equals(x,ablated(net,q.x,0,7)))group++;
   if(!Arrays.equals(x,ablated(net,q.x,7,172)))raw++;
   PitGuardR30.Freeze f=new PitGuardR30.Freeze();f.targetOrdinal=order[i];f.trainedThroughOrdinal=s.trainedThroughOrdinal();
   f.featureThroughOrdinal=order[i]-1;f.position=1;f.k3=x;f.probabilities=p;f.deadlineAt=open[i];f.replay=true;
   f.modelAvailableAt=available;f.featureAvailableAt=0;for(int k=i-128;k<i;k++)f.featureAvailableAt=Math.max(f.featureAvailableAt,seen[k]);
   f.frozenAt=f.preparedAt=f.deadlineAt-5000;
   require(PitGuardR30.check(f).isEmpty(),"PIT");view++;
   f.frozenAt++;require(!PitGuardR30.check(f).isEmpty(),"margin");
   a.add(x,label,y,z,p);b.add(y,label,y,z,pf);c.add(z,label,y,z,null);
   // All predictions evaluated before any label from this issue can reach a gradient.
   for(int h=0;h<10;h++){
    AtomNetTrainerR27.Sample sample=samples.get(j*10+h);
    if(h==4&&(j-cut)%157==0){
     AtomNetSessionR30 copy=restart(s);
     copy.online(sample,issue[i],order[i],h+1);s.online(sample,issue[i],order[i],h+1);
     require(Arrays.equals(copy.trainer.net.encode(),s.trainer.net.encode())&&copy.trainer.rng.state==s.trainer.rng.state,"resume");s=copy;passes++;
    }else s.online(sample,issue[i],order[i],h+1);
    if(h<9)require(!s.consumableR31(),"partial");
    AtomNetR27.OptimizerStep step=s.trainer.net.lastStep();
    require(step!=null&&step.batchSize==64&&step.parameterChange>0&&step.gradientNorm>0,"silent online");online++;
   }
   available=Math.max(available,seen[i]);double oldLR=s.trainer.onlineLr;
   while(!s.ready()){s.work(data);require(s.units<20000,"evaluation loop");}
   if(s.trainer.onlineLr<oldLR)rollback++;
  }
  require(online==s.trainer.onlineSteps,"count");
  System.out.println("{\"cursorRejectedOf4\":"+refused+",\"scope\":\"HOST_REPLAY_ONLY\",\"dim\":"+dim+",\"positionsTrained\":10,\"positionMeasured\":1,\"inputSamples\":"+samples.size()+
    ",\"targetFlips\":"+changedTargetTests+",\"missingAtoms\":"+missing+",\"constantAtoms\":"+flat+",\"position1Constant\":"+flat1+",\"position1Missing\":"+missing1+
    ",\"flatIndices\":\""+flatIds.toString().trim()+"\",\"missingIndices\":\""+missingIds.toString().trim()+"\",\"epochs\":"+trainedEpochs+
    ",\"steps\":"+stepCount+",\"nonzeroSteps\":"+changed+",\"onlineSteps\":"+online+",\"restarts\":"+passes+",\"rollbacks\":"+rollback+
    ",\"initialModel\":\""+init+"\",\"finalModel\":\""+StatsR27.sha256(s.trainer.net.encode())+"\",\"pit\":"+view+
    ",\"referenceReadout\":"+constant+",\"frequencyTargetBrier\":"+Math.round(refLoss/view*1e8)/1e8+",\"frequencyTargetRawBrier\":"+Math.round(rawLoss/view*1e8)/1e8+
    ",\"maskGroupChanges\":"+group+",\"maskRawChanges\":"+raw+",\"adaptive\":"+a.json(true)+",\"fixed\":"+b.json(true)+",\"frequency\":"+c.json(false)+"}");
 }
}
