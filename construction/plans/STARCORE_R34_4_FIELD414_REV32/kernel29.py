"""Pinned 414 Java kernel ablation; actual classes, diagnostic input builder and harness, never runs the app."""
from pathlib import Path
import hashlib, json, re, subprocess, sys, tempfile
from route_lab import load414, need
import numpy as np
SRC='app/src/main/java/com/ethk3/novaonepro/strategyv2'
PIN = {
  "AtomNetR27": "1ab6333ba5e51decafa6fb4ecf06ad48c975a449d3aac015cd123010d8205956",
  "AtomNetTrainerR27": "9ccce0d625e728d292a862abfddeeaed83a269b28bf2c805c91ea8db3416a0ed",
  "StatsR27": "059820c3e50e80fcf0b53fd6296ff272feaef84847405db0e3f99a9e205cb174",
  "NumberRankerAdapterR30": "8b8496861082ff777b168c0c7e20078dd976479b33c1d0cfcfcf6470a65d34c8",
  "AtomNetSessionR30": "772044e0c9f5c949d6d9efbdcc0c87c0582242f44e2cb9c7112634e1c158677b",
  "BrierSkillR27": "13e341151b05eb7105a48172c55b0612030cbdc5ac395c13c5f02c6e7e914abf",
  "PitGuardR30": "43ef3fddf42828ac8d86aa444cbe16538bf90d13f9ca3ef7df21abe8b9cd3cb2",
  "RankSelectionR24": "74def5b5562d34dab72e026ae6f2aa76c8df9f1c01bae8b6243bc073b9e60adf",
  "RankEvaluationR24": "f26659fd36774e2816186b21b2a96f623764276a4e127e48cee73f694bcab88d"
}
DRIVER=r'''
package com.ethk3.novaonepro.strategyv2;
import java.io.*;
import java.util.*;
class CooperativeContinuationR26 { static void poll(){} }
class AtomNetSessionR30 { static final String LEARNING_PROTOCOL="test"; }
class RankSelectionR24 { static final String PROTOCOL="test"; }
class PitGuardR30 {static final double PROB_SUM_TOLERANCE=1e-6;}
class BrierSkillR27 {static final int MIN_N=200;}
class SplitR27 {static final String TRAIN="TRAIN",SELECT="SELECT";}
class ResearchContractR30R1 {enum Role {TRAIN,SELECT,ONLINE_RESEARCH}}
public class Test29 {
 static final int W=60;
 static int n=24600;
 static double[][] x=new double[n][W];
 static int[] y=new int[n],cl=new int[n];
 static void check(boolean k){if(!k)throw new IllegalStateException();}
 static double ce(AtomNetR27 net,int a,int b) {
  double s=0;
  for(int j=a;j<b;j++)s-=Math.log(net.rawR24(x[j]).pClass[cl[j]]);
  return s/(b-a);
 }
 static void train(int b,long seed) throws Exception {
  int a=b*8200;
  AtomNetR27 net=new AtomNetR27(W,seed);net.startRankingR24();
  StatsR27.SplitMix rng=new StatsR27.SplitMix(seed+29);
  int[] order=new int[3400];
  for(int j=0;j<order.length;j++)order[j]=a+j;
  byte[] best=null;double score=1e99;int epoch=0,nsteps=0,changed=0;
  for(int e=1;e<=6;e++){
   for(int j=order.length-1;j>0;j--){int l=rng.nextInt(j+1);int k=order[l];order[l]=order[j];order[j]=k;}
   for(int j=0;j<order.length;j+=64){
    int m=Math.min(64,order.length-j);double[][] xx=new double[m][];int[] yy=new int[m],zz=new int[m];
    for(int k=0;k<m;k++){int i=order[j+k];xx[k]=x[i];yy[k]=y[i];zz[k]=cl[i];}
    AtomNetR27 q= j==0 && e==2 ? net.copy() : null;
    StatsR27.SplitMix saved=new StatsR27.SplitMix(rng.state);
    net.trainBatch(xx,yy,zz,.001,rng);
    if(q!=null){
     q.trainBatch(xx,yy,zz,.001,saved);
     check(Arrays.equals(q.encode(),net.encode()) && rng.state==saved.state);
    }
    nsteps++;if(!net.lastStep().parametersBefore.equals(net.lastStep().parametersAfter))changed++;
   }
   double loss=ce(net,a+3400,a+5000);
   if(loss<score){best=net.encode();score=loss;epoch=e;}
  }
  check(nsteps==changed);
  AtomNetR27 win=AtomNetR27.decode(best);
  System.out.println("E "+epoch+" "+score+" "+nsteps+" "+win.updatesR24());
  for(int i=a+6200;i<a+8200;i++){
   double[] p=NumberRankerAdapterR30.probabilities(win,x[i]);
   for(int j=0;j<10;j++)System.out.print(p[j]+(j==9?"\n":" "));
  }
 }
 static AtomNetTrainerR27.Sample sample(int i){
  return new AtomNetTrainerR27.Sample(x[i],y[i],cl[i],(i/10)+"@P"+(i%10));
 }
 static void replay(boolean old){
  AtomNetTrainerR27 t=new AtomNetTrainerR27(W,1977);t.onlineLr=1e-5;
  for(int i=0;i<2000;i++)t.remember(sample(i));
  Set<String> draws=new HashSet<>();
  for(var r:t.buffer)draws.add(r.issue.split("@")[0]);
  int reps=0,peer=0,unique=0,distinct=0,mixed=0;
  for(int i=2000;i<3000;i++){
   t.online(sample(i),old);
   Set<String> keys=new HashSet<>(),groups=new HashSet<>();
   for(var z:t.lastOnlineInputsR341().subList(1,64)){
    String key=z.issue.split("@")[0];keys.add(z.issue);groups.add(key);reps++;
    if(Integer.parseInt(key)==i/10)peer++;
   }
   distinct+=groups.size();unique+=keys.size();
   Set<String> live=new HashSet<>();
   for(var r:t.buffer)live.add(r.issue.split("@")[0]);
   if(live.size()==201)mixed++;
  }
  var snap=t.net.encode();
  AtomNetR27 s=AtomNetR27.decode(snap);
  s.trainBatch(new double[][]{x[3000]},new int[]{y[3000]},new int[]{cl[3000]},Math.scalb(1e-6,-70),null);
  boolean still=s.lastStep().parametersBefore.equals(s.lastStep().parametersAfter);
  check(s.updatesR24()==t.net.updatesR24()+1 && !Arrays.equals(snap,s.encode()));
  System.out.println("R "+draws.size()+" "+reps+" "+unique+" "+distinct+" "+peer+" "+mixed+" "+still);
 }
 public static void main(String[] args)throws Exception{
  var d=new DataInputStream(new BufferedInputStream(System.in));
  for(int i=0;i<n;i++){
   for(int j=0;j<W;j++)x[i][j]=d.readDouble();
   cl[i]=d.readInt();y[i]=d.readInt();
  }
  check(d.read()==-1);
  for(int b=0;b<3;b++)train(b,29001+b);
  if(args[0].equals("joint")){replay(false);replay(true);}
 }
}
'''
def build(past,y):
    # independently defined 50 diagnostic channels per position and 10 position indicators
    e=np.eye(10)
    counts=sum(e[past[:,j]] for j in range(24))
    top=np.argsort(-counts,axis=2,kind='stable')[:,:,:3]
    a=np.concatenate([counts/24,e[past[:,0]],e[past[:,1]],e[past[:,14]],
          e[np.roll(past[:,1],1,axis=1)],np.broadcast_to(e,counts.shape)],axis=2)
    d=np.empty(y.shape,dtype=[('x','>f8',60),('c','>i4'),('y','>i4')])
    d['x']=a;d['c']=y;d['y']=(top==y[:,:,None]).any(2)
    return d.tobytes()
def run(files,mode,feed):
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        bodies=[]
        for key,v in files.items():
            if key not in ('StatsR27','AtomNetR27','AtomNetTrainerR27','NumberRankerAdapterR30'):continue
            if mode=='class_grad' and key=='AtomNetR27':
                marker='double dz = o.pHit - y[b];'
                need(v.count(marker)==1,'pin')
                v=v.replace(marker,'double dz = 0.0;')
            body=re.sub(r'(?m)^(?:package|import) [^;]+;', '', v).replace('public final class ','final class ')
            bodies.append(body)
        pre='import java.nio.*; import java.nio.charset.*; import java.security.*;'
        # Single source launcher requires the main class first.
        first=DRIVER.index('public class Test29')
        stubs=DRIVER[DRIVER.index('class Cooperative'):first]
        driver=DRIVER[:DRIVER.index('class Cooperative')]+pre+'\n'+DRIVER[first:]+'\n'+stubs+'\n'.join(bodies)
        (root/'Test29.java').write_text(driver)
        lines=subprocess.run(['java','-Xmx320m','-Dfile.encoding=UTF-8',str(root/'Test29.java'),mode],
                            check=True,input=feed,stdout=subprocess.PIPE,timeout=160).stdout.decode().splitlines()
    probs=[];meta=[];replay=[]
    for l in lines:
        k,*fields=l.split()
        if k=='E':
            e,ce,steps,active=fields
            meta.append(dict(best_epoch=int(e),dev_ce=round(float(ce),8),executed_steps=int(steps),restored_step=int(active)))
        elif k=='R':
            z=dict(zip(('initial_draws','replay_rows','sum_distinct_position_keys','sum_distinct_draws','same_period_prior_position','split_period_buffers'),map(int,fields[:-1])))
            z.update(parameter_unchanged_at_tiny_lr=fields[-1]=='true');replay.append(z)
        else:probs.append(list(map(float,[k,*fields])))
    p=np.asarray(probs).reshape(600,10,10)
    need(len(meta)==3 and np.isfinite(p).all() and np.allclose(p.sum(-1),1),'output')
    return p,meta,replay
def metrics(p,y):
    k=np.arange(len(y))
    ids=np.argsort(-p,axis=-1,kind='stable')[:,:,:3]
    mass=np.take_along_axis(p,ids,-1).sum(-1)
    place=mass.argmax(-1)
    top=ids[k,place]
    h=(top==y[k,place,None]).any(-1);m=mass[k,place]
    ce=-np.log(np.take_along_axis(p,y[:,:,None],axis=2)).mean()
    return dict(hit=int(h.sum()),n=len(h),hits_by_window=h.reshape(3,-1).sum(1).tolist(),
        selected_mass=round(float(m.mean()),8),selected_brier_gain=round(float(((.3-h)**2-(m-h)**2).mean()),8),
        all_position_ce=round(float(ce),8),mean_column_l1=round(float(abs(p.sum(1)-1).sum(-1).mean()),8),
        all_position_hit=round(float((ids==y[:,:,None]).any(-1).mean()),8)),place,np.sort(top),h
def main(app,report):
    src=Path(app)/SRC
    files={}
    for name,h in PIN.items():
        data=(src/(name+'.java')).read_bytes()
        need(hashlib.sha256(data).hexdigest()==h,'wrong source '+name)
        files[name]=data.decode('utf8')
    need('10L*AtomNetTrainerR27.CHECK_EVERY' in files['AtomNetSessionR30'] and
         't.onlineLr*.5' in files['RankSelectionR24'] and 'MIN_N = 200' in files['BrierSkillR27'] and
         'PROB_SUM_TOLERANCE = 1e-6' in files['PitGuardR30'],'signature')
    past,y,_=load414(report)
    feed=build(past,y)
    targets=y.reshape(3,820,10)[:,620:].reshape(-1,10)
    out={'scope':'DEV_ONLY_PINNED_JAVA_DIAGNOSTIC_CHANNELS','sealed_source_files':len(files),
         'batches_identical_after_restore':True,'input_width':60,'windows':3,'epochs':6}
    acts=[]
    for mode in ('joint','class_grad'):
        p,meta,rep=run(files,mode,feed)
        scores,i,s,h=metrics(p,targets);acts.append((i,s,h))
        out[mode]=dict(meta=meta,review=scores)
        if rep:out['replay']=dict(zip(('uniform','old48'),rep))
    (i,s,h),(j,t,g)=acts
    out['paired']=dict(position_changed=int((i!=j).sum()),action_changed=int(((i!=j)|(s!=t).any(-1)).sum()),
                       joint_only=int((h&~g).sum()),class_grad_only=int((g&~h).sum()))
    print(json.dumps(out,indent=2))
if __name__=='__main__':main(*sys.argv[1:])
