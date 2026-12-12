#!/usr/bin/env python3
"""Reproduce TR01..05 on a clean 296 tree. No device/database access. JDK 21."""
import argparse
import io
import zipfile
import json
import re
import sqlite3
import subprocess
import tempfile
from pathlib import Path
from hashlib import sha256

PIN='3d1743718be7905fd700856f6a336e26afe9f7c9'
PKG='com.ethk3.novaonepro'
PK=PKG+'.strategyv2'
P='package '+PK+';\n'
JAVA=r"""
class ExecutionBudgetR26 {static void poll(){}}
class Probe {
  static final int MIN_ROWS=24,HISTORY=480;
  static void require(boolean b){if(!b) throw new IllegalStateException();}
  static int suffix(ReplayDatasetR27 data,int target,long cutoff){
    if(target<0||target>=data.size()||cutoff<=0)throw new IllegalArgumentException();
    List<ReplayDatasetR27.Row> rows=new ArrayList<>(HISTORY+1);
    __VISIBLE__
    return rows.size();
  }
  __FREQ__
  __CLASS__
  static ReplayDatasetR27 make(int late,boolean gap) {
    List<ReplayDatasetR27.Row> r=new ArrayList<>();
    for (int i=1;i<=26;i++){
      if (gap&&i==25) continue;
      int first=i==1?4:i==26?3:1+(i-2)%4;
      int[] a=new int[10]; for(int k=0;k<10;k++) a[k]=(first-1+k)%10+1;
      long t=60000L*i;
      r.add(new ReplayDatasetR27.Row(String.format(Locale.ROOT,"20200101%04d",i),i,a,t,i==late?1550000L:t+1,"OBS","DRAW_FIRST_SEEN"));
    }
    return ReplayDatasetR27.of(r);
  }
  static void atom(){
    ReplayDatasetR27 late=make(25,false),gap=make(-1,true),ok=make(-1,false);
    int a=suffix(late,25,1540000),b=suffix(gap,24,1540000),c=suffix(ok,25,1540000);
    require(a==0&&b==0&&c==25);
    System.out.println("TR01="+Arrays.toString(new int[]{25,a,24,b,c}));
    ReplayDatasetR27 d=make(1,false);
    int before=suffix(d,25,1540000),after=suffix(d,25,1555000);
    int[] first=top3(d,25-before,25,1),later=top3(d,25-after,25,1);
    require(before==24&&after==25&&Arrays.equals(first,new int[]{1,2,3})&&Arrays.equals(later,new int[]{1,2,4}));
    System.out.println("TR04="+Arrays.toString(new int[]{before,after,Arrays.binarySearch(first,3)>=0?1:0,Arrays.binarySearch(later,3)>=0?1:0}));
    AtomNetR27 n=new AtomNetR27(17,27);
    for(double[] w:n.params()) Arrays.fill(w,0);
    n.bh[0]=Math.log(9.0);
    n.bc[7]=3;n.bc[8]=2;n.bc[9]=1;
    double[] x=AtomNetR27.positionedInput(new double[7],1);
    double[] p=NumberRankerAdapterR30.probabilities(n,x);
    int[] order=new int[10]; top3(p,order);
    require(order[0]==7&&order[1]==8&&order[2]==9);
    require(Math.abs(n.validationHitR341(x)-0.9)<1e-9);
    System.out.println("TR05_k3="+Arrays.toString(new int[]{order[0]+1,order[1]+1,order[2]+1}));
    System.out.println("TR05_loss="+Arrays.toString(new double[]{-Math.log(n.validationHitR341(x)),-Math.log(p[2])}));
    AtomNetR27 m=new AtomNetR27(17,27);
    StatsR27.SplitMix rng=new StatsR27.SplitMix(53);
    double[][] xx=new double[10][];int[] y=new int[10],cls=new int[10];
    for(int i=0;i<10;i++){xx[i]=AtomNetR27.positionedInput(new double[7],i+1);cls[i]=i;y[i]=i%2;}
    m.trainBatch(xx,y,cls,0.001,rng);require(m.lastStep().parameterChange>0);
    AtomNetR27 r=AtomNetR27.decode(m.encode());
    StatsR27.SplitMix rng2=new StatsR27.SplitMix(rng.state);
    m.trainBatch(xx,y,cls,0.001,rng);r.trainBatch(xx,y,cls,0.001,rng2);
    require(Arrays.equals(m.encode(),r.encode())&&rng.state==rng2.state&&m.lastStep().adamStep==2);
    System.out.println("TR05_restart=true");
  }
  public static void main(String[] args){atom();Kernel.run();}
}
"""
KERNEL=r"""
class CandidateAstR952 {
  enum Family {FREQUENCY,LINEAR,MLP}
  static boolean familyAccepts(Family f,ModelKind k){return true;}
}
class MemoryBudgetCP4 {
  static class Lease {void close(){}}
  Lease acquire(long n){return new Lease();}
}
class Kernel {
  __HOOK__
  static DevelopmentTrainerCP9.Dataset fixture(ModelKind k){
    boolean fixed=k==ModelKind.FIXED_GRAPH;
    int f=fixed?0:1,d=fixed?10:2;
    String h="0".repeat(64);
    int[] emptyI={}; double[] emptyD={};
    CandidateAstR952.Family fam=fixed?CandidateAstR952.Family.FREQUENCY:(k==ModelKind.SOFTMAX_LINEAR?CandidateAstR952.Family.LINEAR:CandidateAstR952.Family.MLP);
    Modern m=new Modern(k,fam,d,f,0,1200,27,"202001011321",h,h,h,h,new double[f],fixed?emptyD:new double[]{1},new double[Modern.expectedWeights(k,d,f,0)],emptyI,emptyD,emptyI,emptyI,emptyD,List.of());
    List<DevelopmentTrainerCP9.Row> rows=new ArrayList<>();
    for(int i=1;i<=1321;i++)if(i!=1201){
      boolean[] mask=new boolean[fixed?10:1]; Arrays.fill(mask,true);
      double[] x=new double[mask.length]; x[0]=i%10;
      rows.add(new DevelopmentTrainerCP9.Row(String.format(Locale.ROOT,"20200101%04d",i),h,x,mask,1+i%10));
    }
    return new DevelopmentTrainerCP9.Dataset(m,h,h,fixed?List.of():List.of("n1"),fixed?List.of():List.of("REJECT"),rows,1200);
  }
  static void run(){
    var budget=new MemoryBudgetCP4();
    for(ModelKind k:List.of(ModelKind.FIXED_GRAPH, ModelKind.SOFTMAX_LINEAR, ModelKind.MLP_D32_16_10)){
      var d=fixture(k);
      var s=DevelopmentTrainerCP9.start(d);DevelopmentTrainerCP9.step(d,s);
      var c=DevelopmentTrainerCP9.checkpoint(d,s);
      try(var n=prepareNumericsCP9(d,c,System.nanoTime()-1,budget,null,null)){
        Probe.require(Arrays.equals(c,n.checkpoint())&&!n.complete());
      }
      boolean restarted=false;
      while(!s.complete()){
        DevelopmentTrainerCP9.step(d,s);
        if(!restarted&&s.phase()==DevelopmentTrainerCP9.Phase.VALIDATE){
          byte[] q=DevelopmentTrainerCP9.checkpoint(d,s);
          int old=s.rowCursor();DevelopmentTrainerCP9.step(d,s);
          Probe.require(s.rowCursor()==old&&!Arrays.equals(q,DevelopmentTrainerCP9.checkpoint(d,s)));
          s=DevelopmentTrainerCP9.restore(d,q);restarted=true;
        }
      }
      Probe.require(restarted&&s.optimizerSteps()==(k==ModelKind.FIXED_GRAPH?0:38L*s.executedEpochs()));
      System.out.println("TR03_"+k+"="+Arrays.toString(new long[]{d.trainN,s.executedEpochs(),s.optimizerSteps()}));
    }
    System.out.println("TR02_identical_no_step_checkpoint=true");
    System.out.println("TR02_changed_validation_same_row=true");
  }
}
"""

def check(ok):
    if not ok:
        raise RuntimeError('TR14 input or replay mismatch')

def probe(src):
    hashes={}
    def read(path,start=1,end=None):
        name=path+'.java'
        f=src/name
        code=f.read_bytes()
        hashes[name]=sha256(code).hexdigest()
        return '\n'.join(code.decode().splitlines()[start-1:end])+'\n'
    def st(name,*args):return read('strategyv2/'+name,*args)
    def cp(name,*args):return read('r952/'+name,*args)
    def cc(a,b):return cp('CandidateCompilerR952',a,b)
    with tempfile.TemporaryDirectory() as base:
        d=Path(base)
        def put(name,s):(d/(name+'.java')).write_text(s,encoding='utf-8')
        for name in ['StatsR27','ReplayDatasetR27','AtomNetR27','BrierSkillR27','NumberRankerAdapterR30','PitGuardR30']:
            put(name,st(name))
        # Calendar glue is deliberately limited to the test's single 1..1321 day.
        put('TargetIssueResolver','package '+PKG+''';
public class TargetIssueResolver {
 public static boolean isValid(String s){return s.matches("[0-9]{12}");}
 public String targetIssue;
 public static TargetIssueResolver next(String s){var r=new TargetIssueResolver();r.targetIssue=String.valueOf(Long.parseLong(s)+1);return r;}
}''')
        put('V51ChecksumEngine',read('V51ChecksumEngine',1,32)+'}')
        imports='import java.util.*;import java.io.*;import java.security.*;import java.nio.charset.StandardCharsets;\n'
        put('CandidateCompilerR952',P+imports+'class CandidateCompilerR952 {\n'+cc(74,160)+cc(167,176)+cc(232,317)+cc(495,501))
        put('DevelopmentTrainerCP9',P+(cp('DevelopmentTrainerCP9',2,200)+cp('DevelopmentTrainerCP9',202)).replace('com.ethk3.novaonepro.r952.CandidateCompilerR952',PK+'.CandidateCompilerR952'))
        hook=lambda a,b:cp('ResearchTrainingHookRegistryR952',a,b)
        code=JAVA.replace('__VISIBLE__',read('AtomReplayR27',48,54)).replace('__FREQ__',read('AtomReplayR27',97,103)).replace('__CLASS__',st('ReplayEvaluatorR27',252,259))
        code+=KERNEL.replace('__HOOK__',hook(33,56)+hook(58,74)+hook(77,82))
        put('Probe',P+imports+'import '+PK+'.CandidateCompilerR952.*;\n'+code)
        command=['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-nowarn','-d',base]+[str(f) for f in d.glob('*.java')]
        subprocess.run(command,check=True)
        result=subprocess.check_output(['java','-cp',base,PK+'.Probe'],text=True)
    out={k:json.loads(v) for k,v in [line.split('=',1) for line in result.strip().splitlines()]}
    db=sqlite3.connect(':memory:')
    db.execute('create table r952_artifact(artifact_hash,candidate_id,parent_hash,target_issue,delivery_hash,payload_hash,created_at,model_payload,numeric_updates,training_kind,development_receipt_hash,development_sample_n,validation_sample_n,validation_pass,validation_hash)')
    src_insert=cp('ResearchDirectorR952',474,474)
    check('batch.modelPayload,batch.trainN,batch.receiptHash,batch.trainN' in src_insert)
    sql=src_insert.split('"')[1]
    db.execute(sql,('A','C','T','D','H',1,'payload',1200,'R',1200,'V'))
    k=read('ResearchFunnelR967',45,45).split('"')
    v=db.execute('select '+k[5]+' from '+k[3]+' where '+k[7]).fetchone()[0]
    check(v==1)
    out['TR03_legacy_numeric_update_executions_for_one_fixed']=v
    # Exact query text for a window whose registration has already been verified.
    raw=st('OnlineResearchWindowR30R1',49,58)
    raw=raw.replace('"+ordinal+"','substr(d.issue,9,4)*1')
    raw=raw.replace('"+DbHelper.TABLE_R36_SETTLEMENT_TASK+"','v57_settlement_task_r36')
    raw=raw.replace('"+(partialIssue.isEmpty()?">?":"=?")','>?"').replace('"+ResearchInputPinR30R1.validRunSql("r")+"','1')
    q=''.join(re.findall(r'"([^"]*)"',raw))
    db.executescript("""
CREATE TABLE draws(issue TEXT,open_time,first_seen_at,draw_hash_v2,dirty);
CREATE TABLE r30r1_analysis_run(run_id,from_ordinal,through_ordinal,recorded_at,dataset_hash,policy_hash,role,status);
CREATE TABLE v57_settlement_task_r36(target_issue,draw_issue,draw_hash,settlement_hash,completed_at,status);
CREATE TABLE r34_atomnet_unavailable_label(dataset_hash,issue);
INSERT INTO r30r1_analysis_run VALUES('r',1,1440,1,'d','p','ONLINE_RESEARCH','s');
""")
    def add(i):
        x='20200101%04d'%i
        db.execute('INSERT INTO draws VALUES(?,?,?,?,0)',(x,i*60000,i*60000+1,'d'*64))
        db.execute('INSERT INTO v57_settlement_task_r36 VALUES(?,?,?,?,?,?)',(x,x,'d'*64,'e'*64,i*60000+2,'COMPLETED'))
    def pick(i):
        row=db.execute(q,('20200101%04d'%i,'d','p','s')).fetchone()
        return int(row[0][-4:]) if row else None
    for i in range(101,127):add(i)
    first=pick(99)
    for i in range(101,125):db.execute("insert into r34_atomnet_unavailable_label values('d',?)",('20200101%04d'%i,))
    ready=pick(99)
    add(100)
    out['TR04_gap']=[first,ready,pick(ready),pick(99)]
    check(out['TR04_gap']==[101,125,126,100])
    for name in ['strategyv2/AtomNetRuntimeR30','strategyv2/AtomNetSessionR30','strategyv2/AtomNetStoreR30','strategyv2/RuntimeCoordinatorR26','strategyv2/ModelSurfaceProviderR30','r952/DevelopmentInputCP9','r952/DevelopmentProductionCP12','r952/ResearchPageRepositoryR952','ResearchVisualRepositoryR82']:
        read(name)
    out['source_sha256']=hashes
    return out

def reopen(folder):
    name='DIAGNOSTIC_SCOPE.json'
    if folder.is_dir():
        body=(folder/name).read_bytes()
    else:
        report=folder.read_bytes()
        if sha256(report).hexdigest()=='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264':
            with zipfile.ZipFile(io.BytesIO(report)) as z:
                report=z.read(next(n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')))
        check(sha256(report).hexdigest()=='79f7c3f7ee83bfcecc6f042b9a5db02928db4e9692ea405fe2538c933bf67190')
        with zipfile.ZipFile(io.BytesIO(report)) as z:body=z.read(name)
    check(sha256(body).hexdigest()=='250872d5fbb72784376f01fda98c79b61f2ea349efe9a969d41b40de885c5ffa')
    d=json.loads(body)
    check(d['sourceCommit']=='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78')
    rows={t['table']:t['rows'] for t in d['recentEvidence']}
    tasks={r['task_id']:r for r in rows['v57_research_task_r967'] if r['kind']=='TRAIN_CANDIDATE'}
    successors={r['failed_task_id']:r['successor_task_id'] for r in rows['research_training_recovery_r343']}
    prefix={r['task_id']:int(r['next_index']) for r in rows['research_training_feature_cursor_cp12']}
    protocols={r['protocol_hash']:r for r in rows['research_training_protocol_v2']}
    data={}
    for key,t in tasks.items():
        if t['status']!='FAILED_TERMINAL':continue
        p=protocols[t['stream_seq']]
        check(t['input_hash']==p['input_hash'] and t['candidate_id']==p['candidate_id'])
        check('R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN' in t['last_error'])
        data[key[:8]]=[p['model_kind'],int(p['train_n']),int(p['validation_n']),prefix.get(key),tasks[successors[key]]['status'] if key in successors else None]
    counts={t['table']:t['rows'] for t in d['tables']}
    check(len(data)==5 and sum(prefix.values())==counts['research_training_feature_row_cp11']==1100)
    return dict(tasks=data,sha256=sha256(body).hexdigest(),counts={k:counts[k] for k in ('research_development_receipt_v2','research_rolling_event_r343','research_rolling_version_r343','research_rolling_frozen_publication_r343','r33_atomnet_progress_head','r34_atomnet_optimizer_step','r31_atomnet_publication','r30_model_call','r30_model_surface','research_result_v2')})

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('source',type=Path)
    p.add_argument('--field','--report',type=Path,help='294 outer ZIP, inner ZIP or directory containing DIAGNOSTIC_SCOPE.json')
    opt=p.parse_args()
    check(subprocess.check_output(['git','-C',str(opt.source),'rev-parse','HEAD'],text=True).strip()==PIN)
    check(not subprocess.check_output(['git','-C',str(opt.source),'status','--porcelain','--','app/src/main/java']))
    results={'baseline':PIN,'host':probe(opt.source/'app/src/main/java/com/ethk3/novaonepro')}
    if opt.field:results['phone']=reopen(opt.field)
    print(json.dumps(results,ensure_ascii=False,indent=2,sort_keys=True))
