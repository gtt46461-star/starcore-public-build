"""Run from any directory with python3 -B gate_decision.py /path/to/296. Optional --jvm compares pressure predicates in JDK 21."""
from pathlib import Path
import hashlib, json, re, sqlite3, subprocess, sys, tempfile

def check(ok,name):
    if not ok:
        raise ValueError(name)

def run(root, jvm=False):
    src=Path(root)/'app/src/main/java/com/ethk3/novaonepro'
    def java(file):
        path=src/(file+'.java')
        return (path if path.exists() else src/'strategyv2'/(file+'.java')).read_text(encoding='utf-8')
    def lit(text,prefix):
        return prefix+text.split('"'+prefix,1)[1].split('"',1)[0]
    def cat(body):
        return ''.join(re.findall(r'"([^"\n]*)"',body))
    queue=java('ResearchWriteQueueR27')
    pressure=java('RealtimePressureGateR811')
    choice=java('UnifiedResearchChoiceR932')
    table=lit(choice,'research_consumer_choice_r932')
    auto=java('AutoFetchService')
    sf=java('AnalysisSingleFlightR36')
    runtime=java('RuntimeR27')
    live=java('LiveShadowsR27')
    check('ResearchWriteQueueR27::p0Writing' in queue and 'RealtimePressureGateR811.hasActiveCriticalWork()' in queue,'gate wiring')
    guard=queue.split('while((critical.getAsBoolean()',1)[1].split(' {',1)[0]
    check(''.join(guard.split())=='&&!(savedHistory&&!SettlementExecutionGateR819.isActive()&&DatabaseCoordinator.researchDataDueR335())&&!(turn!=null&&turn.due()))||(!freezeWrite&&freezeWindow(System.currentTimeMillis())))','writer guard changed')
    check('ANALYSIS_DEPTH.get() > 0 || SETTLEMENT_DEPTH.get() > 0' in pressure,'pressure predicate')
    check(sf.index('owner = Lease.acquire(request);')<sf.index('RealtimePressureGateR811.beginAnalysis();')<sf.index('RealtimePressureGateR811.endAnalysis();'),'single flight lifecycle')
    check('submit = AnalysisSingleFlightR36.shared().submit(effectiveRequest);' in auto and 'releaseAndTakeNext(lease)' in auto,'service')
    check('UnifiedResearchChoiceR932.freeze(store,targetIssue)' in java('V51RuntimeOrchestrator'),'consumer')
    check('submit(w,op,b,false);' in runtime and '"LIVE_CERTIFY",b' in live and '"LIVE_FREEZE" : "OBSERVE_FREEZE",b,true' in live,'producer')
    check('publishFreezeStatus(store,target,currentChoiceReasonCP12(store,target));return true;' in choice,'sticky choice')
    ddl=cat(java('ResearchPlatformStoreR929').split('db.execSQL("CREATE TABLE IF NOT EXISTS " + UnifiedResearchChoiceR932.TABLE',1)[1].split(');',1)[0])
    ddl='CREATE TABLE IF NOT EXISTS '+table+ddl
    write=cat(choice.split('db.execSQL("INSERT INTO "+TABLE+',1)[1].split('new Object[]',1)[0])
    write='INSERT INTO '+table+write
    lookup='SELECT bundle_hash FROM '+table+' WHERE target_issue=?'
    check('"SELECT bundle_hash FROM "+TABLE+" WHERE target_issue=?"' in choice,'lookup')
    # For R27 LIVE_FREEZE the saved-history and replay-turn terms are both false.
    # The following booleans can be cross-checked on the original Java while predicate.
    blocked=[True,True,False]  # admitted analysis, settlement in progress, neither
    if jvm:
        check(hashlib.sha256(queue.encode()).hexdigest()=='2e63b663362fd331cb9b5c56a57bd71cb81d014ca693d32c8a06d79600ee66f2','queue input')
        check(hashlib.sha256(pressure.encode()).hexdigest()=='b306cabb79519524b55addef239b37dcbedd289c6cab2ba81040cf488e872104','pressure input')
        def take(body,a,b):
            return '\n'.join(body.splitlines()[a-1:b])+'\n'
        expr='(critical.getAsBoolean()'+guard[:-1]
        harness='import java.util.concurrent.atomic.*;\n'+take(pressure,7,28).replace('public final class','final class')+take(pressure,39,41)+take(pressure,67,73)+''' }
class SettlementExecutionGateR819 { static boolean isActive(){return false;} }
class DatabaseCoordinator { static boolean researchDataDueR335(){return false;} }
public class Check {
    static class Turn {boolean due(){return false;}}
    static boolean freezeWindow(long now){return false;}
'''+take(queue,144,144)+'''
    static boolean blocked(){
        java.util.function.BooleanSupplier critical=Check::p0Writing;
        boolean savedHistory=false,freezeWrite=true; Turn turn=null;
        return '''+expr+''';
    }
    public static void main(String[] args) {
        RealtimePressureGateR811.beginAnalysis();
        boolean a=blocked();
        RealtimePressureGateR811.endAnalysis();
        RealtimePressureGateR811.beginSettlement();
        boolean b=blocked();
        RealtimePressureGateR811.endSettlement();
        System.out.println("["+a+","+b+","+blocked()+"]");
    }
}'''
        with tempfile.TemporaryDirectory() as d:
            (Path(d)/'Check.java').write_text(harness)
            subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-d','.','Check.java'],cwd=d,check=True)
            got=json.loads(subprocess.check_output(['java','-cp','.','Check'],cwd=d))
            check(got==blocked,'host pressure matrix')
    def simulate(preflight,ready,cut,settlement=False,stale=False,revoked=False):
        # Unitless fixture ticks. The brief preflight never changes the application deadline.
        db=sqlite3.connect(':memory:')
        db.execute(ddl)
        target='202612060327'
        requested='B'
        def save_once(candidate):
            row=db.execute(lookup,(target,)).fetchone()
            if row:
                check(row==(requested,),'bundle drift')
                return
            db.execute(write,(target,requested,'INVENTED_ALGORITHM' if candidate else '',candidate,'C' if candidate else '','R',cut))
        proof=preflight and ready<cut and not blocked[1 if settlement else 2] and not stale and not revoked
        if not preflight:
            proof=not blocked[0] and ready<cut
        save_once('R27_FIXTURE' if proof else '')
        # Replay after the proof is available. It may not replace the original.
        save_once('R27_FIXTURE')
        row=db.execute('SELECT candidate_id FROM '+table).fetchall()
        db.close()
        return [len(row),row[0][0] or 'NO_OVERLAY']
    a={'analysis_settlement_idle_blocked':blocked,
       '296_analysis_first':simulate(False,1,2),
       'preflight_ready':simulate(True,1,2),
       'at_cut':simulate(True,2,2),
       'late':simulate(True,3,2),
       'settlement_busy':simulate(True,1,2,settlement=True),
       'stale_request':simulate(True,1,2,stale=True),
       'revoked':simulate(True,1,2,revoked=True)}
    for name,v in list(a.items())[1:]:
        check(v==[1,'R27_FIXTURE' if name=='preflight_ready' else 'NO_OVERLAY'],name)
    conf=java('FrozenConfirmationStoreR30')
    sch=java('SchemaR27')
    q=java('QualificationInboxR29')
    store=java('StoreR27')
    check('if (c.moveToFirst()) return;' in store and 'if(registered>0)return 0;' in conf,'registration replay')
    read=lit(store,'SELECT 1 FROM r27_live_shadow WHERE policy_hash=?')
    update=lit(conf,"UPDATE r30_frozen_confirm SET registered_at=?,registration_state='REGISTERED'")
    live_query=lit(live,'SELECT policy_hash,spec_json,temperature,status,semantic_abi FROM r27_live_shadow WHERE status IN ')+lit(live,"('ACTIVE','ACTIVE_REPAIR1','CONTROL_I00'")+' ORDER BY global_index'
    # Proposed SQL is the final state predicate for this symbolic fixture.
    # Packet checks, model binding for neural candidates, release rules and writer fences remain mandatory.
    predicate=""" AND registration_state='PENDING' AND verified=1 AND state='DONE'
    AND EXISTS(SELECT 1 FROM r27_live_shadow s
      JOIN r27_eprocess e ON e.policy_hash=s.policy_hash AND e.global_index=s.global_index
      JOIN r29_qual_calendar c ON c.experiment_id=s.policy_hash
      WHERE s.policy_hash=? AND s.status IN ('ACTIVE','ACTIVE_REPAIR1')
      AND s.reason='INDEPENDENT_CONFIRMATION:'||r30_frozen_confirm.task_key
      AND s.global_index>0 AND s.semantic_abi=? AND s.temperature=? AND s.spec_json=?
      AND c.origin='REGISTERED_BEFORE_FUTURE' AND c.first_ordinal>=?
      AND e.n=0 AND e.last_ordinal=-1 AND e.state='ACCUMULATING')"""
    def register(guarded,status,calendar=True,abi='ok',owner='task'):
        db=sqlite3.connect(':memory:')
        for src0,name in [(conf,'r30_frozen_confirm'),(sch,'r27_live_shadow'),(sch,'r27_eprocess'),(q,'r29_qual_calendar')]:
            db.execute(lit(src0,'CREATE TABLE IF NOT EXISTS '+name+'('))
        db.execute("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,state,verified,created_at) VALUES('task','p','d',1,2,'{}','DONE',1,10)")
        db.execute("INSERT INTO r27_live_shadow VALUES('p','{}',1,X'00',1,?,?,11,11,-1,'p',?)",(status,'INDEPENDENT_CONFIRMATION:'+owner,abi))
        db.execute("INSERT INTO r27_eprocess VALUES('p',1,.01,0,0,0,0,0,0,0,-1,'ACCUMULATING',.15,11)")
        if calendar:
            db.execute("INSERT INTO r29_qual_calendar VALUES('p',100,11,'REGISTERED_BEFORE_FUTURE')")
        check(bool(db.execute(read,('p',)).fetchone()),'existing experiment')
        params=(12,'p','task')+(('p','ok',1,'{}',100) if guarded else ())
        counts=[db.execute(update+(predicate if guarded else ''),params).rowcount for _ in range(2)]
        state=db.execute("SELECT registration_state FROM r30_frozen_confirm").fetchone()[0]
        n=len(db.execute(live_query).fetchall())
        db.close()
        return dict(changed=counts,registration=state,live_roster=n)
    b={'296_retired':register(False,'RETIRED_TO_ARCHIVE',owner='prior'),
       'refuse_retired':register(True,'RETIRED_TO_ARCHIVE',owner='prior'),
       'same_task_new':register(True,'ACTIVE'),
       'missing_calendar':register(True,'ACTIVE',False),
       'changed_abi':register(True,'ACTIVE',abi='new'),
       'different_task':register(True,'ACTIVE',owner='prior')}
    for name,v in b.items():
        ok=name in ('296_retired','same_task_new')
        check(v['changed']==[int(ok),0] and v['registration']==('REGISTERED' if ok else 'PENDING'),name)
    check(b['296_retired']['live_roster']==0 and b['same_task_new']['live_roster']==1,'registration witness')
    return {'W09_A28':a,'W09_A26':b}
if __name__=='__main__':
    print(json.dumps(run(sys.argv[1],"--jvm" in sys.argv[2:]),indent=2,sort_keys=True))
