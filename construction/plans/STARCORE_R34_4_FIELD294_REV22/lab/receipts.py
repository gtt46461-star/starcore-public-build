"""Original 296 classification and ready SQL. The resolution oracle is an acceptance model only."""
from host import *
import sqlite3
def probe(src):
    with tempfile.TemporaryDirectory() as d:
        tmp=P(d)
        def txt(n):return (src/J/(n+'.java')).read_text()
        iface=part(txt('strategyv2/FailureDispositionR31'),'public interface ClassifiedFailure')
        (tmp/'FailureDispositionR31.java').write_text('package '+PKG+'.strategyv2; public class FailureDispositionR31{'+iface+'}')
        shutil.copy(src/J/'r952/TrainingInfrastructurePolicyR343.java',tmp)
        q=txt('ResearchTaskQueueR967')
        recover=txt('r952/TrainingRecoveryR343')
        table=next(s for s in recover.splitlines()if 'public static final String TABLE=' in s)
        (tmp/'TrainingRecoveryR343.java').write_text('package '+PKG+'.r952; public class TrainingRecoveryR343{'+table+'}')
        text='package '+PKG+'; import '+PKG+'.r952.TrainingInfrastructurePolicyR343; class Probe{'
        text+=next(x for x in q.splitlines()if 'public static final String TABLE=' in x)+part(q,'static String readyPredicate()')
        text+=r'''
 static class Fault extends RuntimeException implements com.ethk3.novaonepro.strategyv2.FailureDispositionR31.ClassifiedFailure{
  final String c,o;Fault(String c,String o,Fault nested){super(nested);this.c=c;this.o=o;}
  public String operation(){return "CP12_TRAIN_FEATURE_PAGE";}public String phase(){return "ADMISSION";}
  public String commitOutcomeName(){return o;}public String failureCategory(){return c;}
 }
 public static void main(String[] args){
  System.out.println(readyPredicate());
  for(String outer:new String[]{"ROLLED_BACK","UNKNOWN","COMMITTED","NOT_SUBMITTED","COMMITTED_DIAGNOSTIC_FAILED"}){
   for(String inner:new String[]{"NONE","ROLLED_BACK","UNKNOWN","COMMITTED","NOT_SUBMITTED","COMMITTED_DIAGNOSTIC_FAILED","INTEGRITY","BUG"}){
    Fault sub=inner.equals("NONE")?null:new Fault(inner.equals("BUG")||inner.equals("INTEGRITY")?inner:"RESOURCE_QUEUE",inner,null);
    System.out.println(outer+" "+inner+" "+TrainingInfrastructurePolicyR343.reason(new Fault("DEPENDENCY",outer,sub)));
   }
  }
 }
}'''
        (tmp/'Probe.java').write_text(text)
        compile_java(tmp)
        sql,*out=sp.check_output(['java','-cp',d,PKG+'.Probe']).decode().splitlines()
        return sql,dict((x+'|'+y,z) for x,y,z in (line.split(' ')for line in out))
def ready(sql):
    # Minimal projection of scheduling columns. The predicate and its named indexes come from 296.
    with sqlite3.connect(':memory:') as db:
        db.executescript("""
        CREATE TABLE v57_research_task_r967(task_id PRIMARY KEY,kind,candidate_id,target_issue,stream_seq,input_hash,status,available_at,lease_owner,last_error);
        CREATE INDEX idx_r975_task_unresolved ON v57_research_task_r967(kind,candidate_id,target_issue) WHERE status NOT IN ('COMPLETED','EXPIRED','FAILED_TERMINAL');
        CREATE INDEX idx_r975_task_terminal_block ON v57_research_task_r967(kind,candidate_id,target_issue) WHERE status IN ('EXPIRED','FAILED_TERMINAL');
        CREATE TABLE research_training_recovery_r343(failed_task_id,successor_task_id,candidate_id,protocol_hash,input_hash);
        INSERT INTO v57_research_task_r967 VALUES('new','TRAIN_CANDIDATE','c','002','p','h','WAIT_INPUT',1000,'','INFRA_COMMIT_RESOLUTION_REQUIRED');
        """)
        def r(t=1000):
            return db.execute("SELECT count(*) FROM v57_research_task_r967 t WHERE t.task_id='new' AND "+sql,('TRAIN_CANDIDATE',t,'owner')).fetchone()[0]
        a=dict(beforeDeadline=r(999),unknownDue=r())
        db.execute("UPDATE v57_research_task_r967 SET last_error='INFRA_COMMITTED_ACK_RECOVERY'")
        a['ackDue']=r()
        db.execute("INSERT INTO v57_research_task_r967 VALUES('old','TRAIN_CANDIDATE','c','001','p','h','FAILED_TERMINAL',1000,'','')")
        a['failedNoLink']=r()
        db.execute("INSERT INTO research_training_recovery_r343 VALUES('old','new','c','p','wrong')")
        a['failedWrongInput']=r()
        db.execute("UPDATE research_training_recovery_r343 SET input_hash='h'")
        a['failedMatchedLink']=r()
        need(list(a.values())==[0,1,1,0,0,1],'readiness changed')
        return a
def resolution(outcome,coordinator,receipt):
    # Coordinator and immutable receipt must refer to the same (job,generation,input,page,hash).
    if receipt=='OTHER':return 'QUARANTINE'
    if coordinator=='UNKNOWN':return 'HOLD'
    if coordinator=='COMMITTED':
        return 'ACK_ONLY' if receipt=='MATCH' else 'HOLD'
    if coordinator=='ROLLED_BACK':
        if outcome in ('COMMITTED','COMMITTED_DIAGNOSTIC_FAILED') or receipt=='MATCH':return 'QUARANTINE'
        return 'RESUME_PINNED_ONCE'
    raise ValueError('unexpected coordinator state')
def run(src,edited):
    sql,x=probe(src);sql2,y=probe(edited)
    need(sql==sql2 and len(x)==len(y)==40,'identity')
    for pair,r in y.items():
        a,b=pair.split('|')
        outcomes={a,b}
        positive=bool(outcomes & {'COMMITTED','COMMITTED_DIAGNOSTIC_FAILED'})
        negative=bool(outcomes & {'ROLLED_BACK','NOT_SUBMITTED'})
        want='' if b in ('INTEGRITY','BUG') else 'INFRA_COMMIT_RESOLUTION_REQUIRED' if 'UNKNOWN' in outcomes or positive and negative else 'INFRA_COMMITTED_ACK_RECOVERY' if positive else 'INFRA_DEPENDENCY'
        need(r==want,'wrong classification '+pair)
    cases={a+'|'+b+'|'+c:resolution(a,b,c) for a in ['UNKNOWN','COMMITTED','COMMITTED_DIAGNOSTIC_FAILED','ROLLED_BACK','NOT_SUBMITTED'] for b in ['UNKNOWN','COMMITTED','ROLLED_BACK']for c in ['MISSING','MATCH','OTHER']}
    need(sum(x=='RESUME_PINNED_ONCE' for x in cases.values())==3 and sum(x=='ACK_ONLY' for x in cases.values())==5,'oracle')
    return dict(scope='CLASSIFIER_AND_SQL_ONLY',tested=len(x),changed={k:[v,y[k]] for k,v in x.items() if v!=y[k]},ready=ready(sql),referenceOnly=cases)
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1]),P(sys.argv[2])),sort_keys=True,indent=2))
