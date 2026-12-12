"""R908 archived code and import evidence, F23 teacher and R23 replay. No Android writes."""
from pathlib import Path as P
from collections import Counter,defaultdict
import argparse,csv,hashlib,io,json,math,re,sqlite3,subprocess,tempfile
J=P("app/src/main/java/com/ethk3/novaonepro")
A=P("app/src/main/assets/research/r967_history/R908_125_algorithms.tsv")
R23=P("construction/plans/STARCORE_R26_MERGED_20261026/sources/plan_b/baseline_R23")
IM='HistoricalGenomeImportR967'
TE='LegacyTeacherOwnerR26'
EXE=['AlgorithmGenomeR908','AlgorithmGenomeVmR908','V51ChecksumEngine','V50Enums','ResearchSemanticsR967','TargetIssueResolver']
def need(x,reason):
 if not x:raise ValueError(reason)
def sha(b):return hashlib.sha256(b).hexdigest()
def text(d,h):
 raw=(d/('report-text-'+h+'.txt')).read_bytes()
 need(sha(raw)==h,'field digest')
 return raw.decode()
def cut(s,first,last):return s[s.index(first):s.index(last,s.index(first))]
def jrun(a,src,sourceHash,limit):
 # Compile original validator, identity primitive, VM, and original teacher selection body.
 choose=cut(src[TE],'String[] lines=text.split','Map<String,String> b=new TreeMap<>')
 valid=cut(src[IM],'static final class Verdict','static final class Seed')
 identity=cut(src[IM],'static String recordId(', '\n')
 probe=r'''package com.ethk3.novaonepro;
import java.util.*;import java.nio.file.*;import java.io.*;
class Models{static class Draw{String issue;long openTime;boolean isValid(){throw new UnsupportedOperationException();}}}
class AppConfig{static final String LOTTERY_CODE="Binance1-PK10";}
class DatabaseCoordinator{static final String GAME_CODE="Binance1-PK10";}
public class Probe {
@VALID@
@IDENTITY@
 public static void main(String[] args)throws Exception{
  String text=Files.readString(Path.of(args[0]));
  AlgorithmGenomeR908 genome;String stateText,trained;
  @CHOOSE@
  System.out.println("teacher "+genome.genomeId);
  for(int i=1;i<lines.length;i++){
   String[] r=lines[i].split("\t",-1);
   Verdict v=validate(lines[i],args[2]);
   if(v.accepted()){
    if(AlgorithmGenomeVmR908.initialState(v.seed).updates!=0||v.seed.generation!=Integer.parseInt(r[5])+1||
       !v.seed.parentIds.equals(r[0]))throw new Error("bad seed");
   }
   System.out.println(i+" "+recordId(args[1],i)+" "+v.reason+" "+(v.accepted()?v.seed.genomeId:"-")+" "+
      (v.accepted()?V51ChecksumEngine.sha256(v.seed.canonical()):"-"));
  }
  String[] x=lines[1].split("\t",-1);
  for(int k:new int[]{0,3,5,6,18,20,24}){
   String[] copy=x.clone();copy[k]=k==0||k==3||k==6?"x":"999999";
   if(validate(String.join("\t",copy),args[2]).accepted())throw new Error("changed cell "+k);
  }
  if(validate(lines[1],"202001010001").accepted())throw new Error("history from future");
 }
}
'''.replace('@VALID@',valid).replace('@IDENTITY@',identity).replace('@CHOOSE@',choose)
 with tempfile.TemporaryDirectory() as tmp:
  t=P(tmp)
  for n in EXE:(t/(n+'.java')).write_text(src[n])
  (t/'Probe.java').write_text(probe)
  subprocess.run(['java','-XX:ActiveProcessorCount=2','-Xmx256m','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',t,*sorted(t.glob('*.java'))],cwd=t,check=True)
  r=subprocess.check_output(['java','-XX:ActiveProcessorCount=2','-Xmx128m','-cp',t,'com.ethk3.novaonepro.Probe',(a.source/A).resolve(),sourceHash,limit],cwd=t).decode().splitlines()
 need(len(r)==126,'JVM rows')
 return r[0].split()[1],[line.split() for line in r[1:]]
def history(a,src):
 blob=(a.source/A).read_bytes();hh=sha(blob)
 meta=json.loads((a.source/A.parent/'original_manifest.json').read_text())[0]
 need(hh=='3697570b8db5ad0b14285685e7c2c12712dd02433d7efa6019e123838100ef80'==meta['sha256'] and hh in src[IM] and blob==(a.candidate/A).read_bytes(),'source archive')
 lines=blob.decode().splitlines()
 rows=list(csv.DictReader(io.StringIO(blob.decode()),delimiter='\t'))
 inv=text(a.field,'b3778da398672cc974265441bf4e0d5b783033be983f6d7d66ab888a5c432a31')
 order=[dict(x.split('=',1) for x in l.split('|')) for l in inv.splitlines() if l.startswith('row=')]
 state=text(a.field,'05b69361b34c260080148b18f977e3daebc795bbc032e57c39a0d1879698e4e2')
 children=re.findall(r'完整算法定义=(R908_GENOME\|id=(R908-ALG-\w+)\|[^\n]+)',state)
 timings=re.findall(r'训练截止/最早使用/未来证据截止=(\d+)/(\d+)/',state)
 need(len(children)==len(timings)==6 and len(set(k for x,k in children))==6 and re.findall(r'未来样本/命中=(.*?)｜',state)==['0/0']*6,'new genomes')
 need(len(order)==len(rows)==len(set(r['genome_id'] for r in rows))==125 and 'worker_status=NOT_YET_RUN' in inv and hh in inv,'inventory')
 need('r970_historical_import_status' in src[IM] and src[IM].count('r970_historical_import_status')==2,'status')
 for t in (a.source,a.candidate):
  paths=[p.name for p in (t/J).rglob('*.java') if b'r970_historical_import_status' in p.read_bytes()]
  need(paths==[IM+'.java'],'legacy status use')
 teacher,parsed=jrun(a,src,hh,timings[0][0])
 accepted=[];created=[];retired=[];held=[]
 for r,entry,(i,record,reason,child,canonical) in zip(rows,order,parsed):
  need(i==entry['row'] and entry['record']==record and sha(lines[int(i)].encode())==entry['row_sha'],'binding')
  need((entry['original'],entry['program_sha'],entry['state_sha'],entry['old_status'],entry['old_reason'])==(r['genome_id'],sha(r['genome_spec'].encode()),sha(r['state_blob'].encode()),r['status'],r['lifecycle_reason']),'metadata')
  need(reason==entry['reason'] and (child!='-')==(entry['verdict']=='ACCEPT_RESEARCH_SEED'),'import')
  n,h=int(r['future_n']),int(r['future_hit'])
  need(0<=h<=n and (not n or abs(h/n-float(r['future_hit_rate']))<1e-6) and int(r['may_authorize_real'])==0,'old counts')
  if child!='-':accepted.append(int(i))
  else:
   need(reason=='ORIGINAL_RETIREMENT_PRESERVED','retired')
   retired.append(int(i))
  if entry['use_state']:
   need(entry['use_state']=='CREATED_N0' and entry['new_seed']=='algorithm:'+child and (canonical,child) in [(sha(z.encode()),k) for z,k in children],'seed binding')
   created.append(int(i))
  else:need(entry['new_seed']==entry['creation_attempt']=='','no consumer')
  if n:held.append((int(i),h,n))
 need(len(accepted)==63 and len(retired)==62 and created==[1],'funnel')
 dev=max(float(r['dev_hit_rate']) for r in rows);tied=[r for r in rows if float(r['dev_hit_rate'])==dev]
 need(teacher==rows[0]['genome_id']==min(r['genome_id'] for r in tied),'teacher')
 need(all(int(x['dev_n'])==72 and int(x['dev_hit'])==29 for x in tied),'teacher support')
 high=[(i,h,n) for i,h,n in sorted(held,key=lambda q:-q[1]/q[2]) if 100*h>=35*n]
 need(len(high)==15 and len(held)==114 and not set(created).intersection(i for i,h,n in high),'high')
 queue=re.search(r'db\.rawQuery\("(SELECT a.record_id,a.source_hash,a.row_hash,a.raw_tsv.*?LIMIT 8)",new String',src[IM]).group(1)
 queue=queue.replace('"+ARCHIVE+"','archive').replace('"+USE+"','usage')
 need('ORDER BY created_issue DESC,attempt_id DESC LIMIT 3' in src[IM] and 'group.isEmpty()&&lane.equals("algorithm")' in src["DirectedResearchCreationR932"],'admission')
 db=sqlite3.connect(':memory:')
 db.execute('create table archive(record_id integer,source_hash,row_hash,raw_tsv,seed_spec,seed_hash,imported_issue,verdict,row_number integer)')
 db.execute('create table usage(record_id integer primary key)')
 db.executemany('insert into archive values(?,?,null,null,null,null,null,?,?)',[(int(r['row']),hh,r['verdict'],int(r['row'])) for r in order])
 def head():return [r[0]for r in db.execute(queue,(hh,'ACCEPT_RESEARCH_SEED'))]
 sequence=[]
 while head():
  k=head()[0];sequence.append(k);db.execute('insert into usage values(?)',(k,))
 db.close()
 need(sequence==accepted,'query sequence')
 old=[]
 for i,h,n in high:
  x=rows[i-1]
  old.append(dict(archiveRow=i,tag=x['genome_id'][9:17],generation=int(x['generation']),devHits=int(x['dev_hit']),reportedN=n,reportedHits=h,reportedRate=round(h/n,7),maxLoss=int(x['future_max_miss']),oldStatus=x['status'],acceptedRank=accepted.index(i)+1 if i in accepted else None,created=i in created))
 later=snapshot(a,rows,accepted,old)
 return dict(laterSnapshot=later,archive=hh,fieldReconciled=len(order),validatorNegatives=8,withReportedN=len(held),maxReportedN=max(n for i,h,n in held),accepted=len(accepted),retired=len(retired),createdRows=created,acceptedUnused=len(accepted)-len(created),currentGenomeCount=len(children),currentPositiveFutureCount=0,teacher=dict(archiveRow=1,dev=[29,72],tied=len(tied),reportedN=[int(x['future_n'])for x in tied]),atLeast35=old,atLeast40=sum(h*100>=40*n for i,h,n in high),acceptedAtLeast35=sum(i in accepted for i,h,n in high),sqlReplayOrderVerified=True)
def snapshot(a,rows,accepted,old):
 file=P('docs/5.4.2/10_ORIGINAL_SNAPSHOT/STARCORE_R926_CLOSURE_PLAN_20260907/05_基线证据/用户原始5.4.0检测报告.txt')
 raw=(a.source/file).read_bytes()
 need(sha(raw)=='26f44893b8ed207a6a7fcdaf487b61db00fd1147d144c0e5f064a3555a3e4bc8' and raw==(a.candidate/file).read_bytes(),'5.4 original')
 content=cut(raw.decode(),'[TABLE v57_algorithm_genome_r908]','[END_TABLE rows=153 status=OK]')
 data=list(csv.DictReader(content.splitlines()[1:],delimiter='\t',quoting=csv.QUOTE_NONE));ix={x['genome_id']:x for x in data}
 need(len(ix)==len(data)==153 and all(len(x)==43 and x['may_authorize_real']=='0' for x in data),'later snapshot')
 conflicts=[]
 for i,r in enumerate(rows,1):
  y=ix[r['genome_id']]
  need(all(r[k]==y[k] for k in 'genome_id genome_spec structural_hash behavior_hash generation parent_ids dev_n dev_hit created_at'.split()),'old identity')
  need(int(r['future_n'])<=int(y['future_n']),'counts reversed')
  if i in accepted and y['status']=='PRUNED_EVIDENCE_R912':
   need(int(y['updated_at'])>int(r['updated_at']),'later status')
   conflicts.append(i)
 need(len(conflicts)==12,'retirement differences')
 for z in old:
  r=rows[z['archiveRow']-1];y=ix[r['genome_id']]
  n,h=int(y['future_n']),int(y['future_hit'])
  need(y['status']=='PRUNED_EVIDENCE_R912' and 0<=h-z['reportedHits']<=n-z['reportedN'],'high retired')
  z['laterSummary']=dict(n=n,hits=h,status=y['status'],maxLoss=int(y['future_max_miss']),counterDelta=[h-z['reportedHits'],n-z['reportedN']])
 hi=[x for x in data if int(x['future_n'])>0 and int(x['future_hit'])*100>=35*int(x['future_n'])]
 large=[x for x in data if int(x['future_n'])>=250 and int(x['future_hit'])*100>=34*int(x['future_n'])]
 need(len(hi)==20 and len(large)==4 and all(int(x['future_max_miss'])>6 for x in large),'later sample gate')
 return dict(snapshotDigest=sha(raw),total=len(data),samePrograms=len(rows),retiredOldHigh=len(old),conflicts=conflicts,high35=len(hi),large34=[[int(x[k])for k in ('future_hit','future_n','future_max_miss')]for x in large])
def r23(a):
 p=R23/'predraw_settlement.jsonl'
 b=(a.source/p).read_bytes()
 need(sha(b)=='a9835b0b04c9453ddb1d243bfdf3580fd3e006b2ec13ca04e536a9fad44cc12f' and b==(a.candidate/p).read_bytes(),'R23 log')
 records=[json.loads(x) for x in b.splitlines()]
 names=['causal_tcn','lstm','temporal_attention','relation_graph','equal_marginal_mixture'];mix=names[-1]
 need(len(records)==11215,'R23 size')
 by=defaultdict(list);previous='';quantiles=0
 for i in range(2243):
  g=records[5*i:5*i+5];t=i+2500;issue=g[0]['issue']
  need(issue>previous and [x['policy']for x in g]==names and all(x['issue']==issue for x in g),'calendar')
  previous=issue
  observed={}
  need(sha(''.join(x['artifact_hash'] for x in g[:4]).encode())==g[-1]['artifact_hash'],'mixture identity')
  for x in g:
   pos=x['position'];nums=x['numbers'];u=x['draw_number'];k=x['policy']
   need(1<=pos<=10 and len(nums)==len(set(nums))==3 and min(nums)>=1 and max(nums)<=10 and 1<=u<=10 and x['settled_hit']==int(u in nums),'settlement')
   need(x['sequence']==t and x['input_through']==t-1 and x['train_through']<t and x['evidence_scope']=='HISTORY_REPLAY' and x['external_execution'] is False,'PIT labels')
   need(x['protocol_hash']=='0d0798686eba6d3679c442e84794dad336f6e46e793bacb9ab18651ce66cf55a','protocol')
   need(0<=x['raw_probability']<=1 and x['research_act']==(x['raw_probability']>=x['threshold']),'selection')
   if i>=500:
    z=sorted(r['raw_probability'] for r in by[k][-500:]);q=z[424]+.15*(z[425]-z[424])
    need(abs(q-x['threshold'])<1e-9,'past quantile')
    quantiles+=1
   need(observed.setdefault(pos,u)==u and len(set(observed.values()))==len(observed),'position consistency')
   by[k].append(x)
 def counts(rs):
  actions=[x['settled_hit'] for x in rs if x['research_act']]
  streak=longest=0
  for h in actions:streak=0 if h else streak+1;longest=max(longest,streak)
  return [sum(actions),len(actions),longest]
 methods={}
 for k,rs in by.items():
  cuts=[len(rs)*i//4 for i in range(5)]
  joint=[(x['settled_hit'],y['settled_hit']) for x,y in zip(by[mix],rs) if x['research_act'] and y['research_act']]
  conditional=[y['settled_hit'] for x,y in zip(by[mix],rs) if x['research_act']]
  methods[k]=dict(hitActStreak=counts(rs),allHits=sum(x['settled_hit']for x in rs),blocks=[counts(rs[l:h])for l,h in zip(cuts,cuts[1:])],snapshots=len(set(x['artifact_hash']for x in rs)),onMixtureActHits=sum(conditional),bothAct=[len(joint),sum(a for a,b in joint),sum(b for a,b in joint)])
 need(methods[mix]['hitActStreak']==[159,478,15] and quantiles==8715,'R23 results')
 return dict(replayDigest=sha(b),uniqueIssues=len(by[mix]),recordCount=len(records),past500Recomputed=quantiles,methods=methods)
def main():
 p=argparse.ArgumentParser()
 for k in ('source','candidate','field','plan'):p.add_argument('--'+k,type=P,required=True)
 a=p.parse_args();need((a.plan/'audit/signal.json').is_file(),'prior plan')
 src={}
 for n in EXE+[IM,TE,'DirectedResearchCreationR932']:
  file=J/(n+'.java')
  need((a.source/file).read_bytes()==(a.candidate/file).read_bytes(),'source drift '+n)
  src[n]=(a.source/file).read_text()
 return dict(scope='ARCHIVED_RESEARCH_ONLY_NOT_REAL_OR_INDEPENDENT_FUTURE',sameJavaFiles=len(src),r908=history(a,src),r23=r23(a))
if __name__=='__main__':print(json.dumps(main(),sort_keys=True,indent=2,allow_nan=False))
