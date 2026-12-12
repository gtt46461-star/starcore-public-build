"""Probe production memo and retry branches. Synthetic factories are not real phone workload."""
import argparse,collections,json,re,subprocess,tempfile,hashlib
from pathlib import Path
def need(ok,why):
    if not ok:raise ValueError(why)
def cut(s,a,b):
    i=s.index(a);return s[i:s.index(b,i)]
BASE='8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'
JAVA=Path('app/src/main/java/com/ethk3/novaonepro')
owners=['ReportCheckRegistryCP12','LiveResearchDiagnosisOrchestrator','ModelEffectivenessAnalyzerR35','ResearchDashboardR924','ResearchFunnelR967']
def analyze(root,old=False):
    allKeys=[]
    for k in owners:
        path=JAVA/(k+'.java')
        s=(subprocess.check_output(['git','-C',str(root),'show',BASE+':'+str(path)]).decode()
                 if old else (root/path).read_text())
        locs=list(re.finditer(r'\.memo\("([\w-]+)"(\+stage.name\(\))?,\s*([\w.\[\]]+\.class)?',s))
        need(len(locs)==s.count('.memo('),k)
        for m in locs:
            stages=re.findall(r'^        ([A-Z0-9_]+)\(\d+,',s,re.M) if m[2] else ['']
            if m[2]:need(len(stages)==14,'stages')
            for stage in stages:
                allKeys.append([m[1]+stage,m[3].split('.')[-2] if m[3] else 'untyped',k,s.count('\n',0,m.start())+1])
    return allKeys
def probe(root,sets):
    s=(root/JAVA/'ReportReadContextCP4.java').read_text()
    retry=(root/JAVA/'ReportCheckSliceR344.java').read_text()
    getretry=cut(retry,'    boolean retryAfterTimeout(','    ReportCheckSliceR344(')
    raw=cut(s,' private final Map<String,DependencyResult> memo','\n }')+'\n }\n'
    both=cut(s,' public interface Factory<T>',' static String dependencyFailure(')
    throws=next(x for x in s.splitlines() if 'class ReportReadFailureCP4 extends' in x)
    types={v[1] for vs in sets.values() for v in vs if v[1]!='untyped'}
    aliases={k:'T'+str(i) for i,k in enumerate(sorted(types))}
    calls=[]
    for label,keys in sets.items():
        calls+=['p=new Probe();']
        for name,t,*_ in sorted(keys,key=lambda x:x[0]=='runtime-truth'):
            expr='()->new Object()' if t=='untyped' else aliases[t]+'.class,()->new '+aliases[t]+'()'
            calls.append('try{p.memo("'+name+'",'+expr+');}catch(ReportReadFailureCP4 e){if(!e.code.equals("REPORT_MEMO_LIMIT"))throw e; p.rejects++;}')
        calls.append('System.out.println("'+label+' "+p.memo.size()+" "+p.rejects+" "+p.memo.keySet().stream().filter(x->x.startsWith("runtime-truth")).count());')
    java='''import java.util.*;import java.io.*;
class android {
 static class os { static class SystemClock { static long elapsedRealtime(){return 0;} }
 static class OperationCanceledException extends RuntimeException{} }
 static class database {static class sqlite {static class SQLiteDatabaseLockedException extends RuntimeException{}}}
}
class Probe {
 boolean closed; int rejects;
 static class V51ChecksumEngine {static String sha256(String x){return "";}}
 static class Flags {boolean isCanceled(){return false;} String json="";}
 Flags cancellation=new Flags(),source=new Flags();
 Flags querySignal(){return cancellation;}
 void checkpoint(){} void recordSourceFailureR341(String a,String b){}
 String snapshotId="",snapshotSha="";
 static class JSONException extends Exception{}
 void seal() throws JSONException {}
 Probe context=this;int currentAuditSection=-1, retries, lastAuditSection=-1; String retryId;
'''+raw+both+throws+'\n'+getretry+'\n'+'\n'.join(' static class '+k+'{}' for k in aliases.values())+'''
 public static void main(String[] argv) throws Exception{
 Probe p;
'''+'\n'.join(calls)+'''
 final Probe n=new Probe();
 for(int i=0;i<31;i++)n.memo("old"+i,()->new Object());
 n.memo("parent",()->{n.memo("child",()->new Object());return new Object();});
 System.out.println("nested "+n.memo.size());
 Probe r=new Probe();
 for(String id:new String[]{"RSEC-018","RSEC-030"}){
  String bits="";
  for(int i:new int[]{0,0,1,1}){r.currentAuditSection=i;bits+=r.retryAfterTimeout(id)?"1":"0";}
  System.out.println(id+" "+bits);
 }
 }
}'''
    with tempfile.TemporaryDirectory() as d:
        f=Path(d)/'Probe.java';f.write_text(java)
        subprocess.run(['javac','-proc:none','-encoding','UTF-8',str(f)],check=True)
        out=subprocess.check_output(['java','-cp',d,'Probe'],text=True)
    return {x.split(' ')[0]:x.split(' ')[1:] for x in out.splitlines()}
def main():
    p=argparse.ArgumentParser()
    for k in ['field','source','candidate']:p.add_argument('--'+k,type=Path,required=True)
    a=p.parse_args()
    sets=dict(original294=analyze(a.source,True),source296=analyze(a.source),rev17=analyze(a.candidate))
    sets['typeControl']=[([v[0],'StageArtifact']+v[2:] if v[0]=='diagnosis-stage-K3_FUNNEL' else v) for v in sets['rev17']]
    raw=probe(a.candidate,sets)
    baseline=probe(a.source,sets)
    need(baseline==raw,'memo behavior drift')
    out={}
    for k,rows in sets.items():
        names=collections.defaultdict(set)
        for key,t,*_ in rows:names[key].add(t)
        out[k]=dict(expandedCalls=len(rows),names=len(names),cacheKeys=sum(len(x) for x in names.values()),
            redundant=sorted(key for key,v in names.items() if len(v)>1),
            saved=int(raw[k][0]),refused=int(raw[k][1]),truthStored=int(raw[k][2]))
    need([o['cacheKeys'] for o in out.values()]==[38,23,23,22],'dependency drift')
    need(raw['nested']==['33'] and raw['RSEC-018']==['1010'] and raw['RSEC-030']==['1000'],'budget drift')
    sources=json.loads((a.field/'R30_REPORT.json').read_bytes())['sourceHealthR341']['sources']
    err={v['sourceId'][6:]:v['reason'] for v in sources if v['sourceId'].startswith('CHECK:') and v['errorRef']}
    registry=(a.candidate/JAVA/'ReportCheckRegistryCP12.java').read_text()
    ids=sorted(re.findall(r'case "(RSEC-\d+)":\{[^\n]*truth\(ctx\)',registry))
    need(ids==sorted(k for k,m in err.items() if 'REPORT_MEMO_LIMIT' in m) and len(ids)==9,'runtime truth group')
    timeout=sorted(k for k,m in err.items() if 'REPORT_CHECK_TIMEOUT' in m and 'budgetMs=20000' in m)
    need(timeout==['RSEC-018','RSEC-030'],'timeout')
    print(json.dumps(dict(cache=out,truthChecks=ids,timeouts=timeout,syntheticNestedStored=33,scope='synthetic full call set, truth last, extracted 296 and candidate cache bodies; 294 call sites only',retryByAttempt={'018':raw['RSEC-018'][0],'030':raw['RSEC-030'][0]}),sort_keys=True,indent=2))
if __name__=='__main__':main()
