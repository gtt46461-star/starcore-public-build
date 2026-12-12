"""296 source witness tests. Read only. Usage: python3 -B decision.py /path/to/296"""
from pathlib import Path
import json, re, sqlite3, struct, sys
from statistics import mean, stdev

def run(root):
    base = Path(root) / "app/src/main/java/com/ethk3/novaonepro"
    def java(name):
        path = base / (name + ".java")
        if not path.exists():
            path = base / "strategyv2" / (name + ".java")
        return path.read_text(encoding="utf-8")
    def quotes(source):
        return "".join(re.findall(r'"([^"]*)"', source))
    def sql(source, opening):
        return opening + source.split('"'+opening,1)[1].split('"',1)[0]
    def check(cond, name):
        if not cond:
            raise ValueError("Unexpected 296 control or result: " + name)
    s, q, f = map(java, ["SchemaR27","QualificationInboxR29","FrozenConfirmationStoreR30"])
    r, live, m = map(java, ["RuntimeR27","LiveShadowsR27","MainlineFreezeProofR31"])
    co = java("SettlementCoordinatorR815")
    db = sqlite3.connect(":memory:")
    ex = db.execute
    result = {}
    for src, name in [(s,"r27_live_frozen"),(s,"r27_live_shadow"),(s,"r27_eprocess"),
                     (s,"r27_chart_cache"),(q,"r29_qual_cursor"),(q,"r29_pending_draw"),
                     (f,"r30_frozen_confirm")]:
        ex(sql(src, "CREATE TABLE IF NOT EXISTS "+name+"("))
    ex(sql(s, "CREATE TRIGGER IF NOT EXISTS r27_live_frozen_immutable "))
    # D12-1. Same result for eight independent selections when enqueue is rejected.
    query = co.split("private static DrainInput nextRunnableReadyPredrawR903",1)[1].split("rawQuery(",1)[1].split("new String[]",1)[0]
    for src, name in [("DbHelper","TABLE_R36_SETTLEMENT_TASK"),("DbHelper","TABLE_R35_SHADOW_OBSERVATION"),("DrawDependencyInputCP12","SOURCE")]:
        table = re.search(r'\b'+name+r'\s*=\s*"([^"]+)"',java(src))[1]
        query=query.replace(src+'.'+name, '"'+table+'"')
    query=quotes(query)
    ex("CREATE TABLE v57_settlement_task_r36(target_issue,draw_hash,lease_generation,priority,status,next_attempt_at,lease_until,created_at)")
    ex("CREATE TABLE v57_shadow_observation_r35(target_issue,pre_draw_frozen,settled)")
    ex("CREATE TABLE draw_dependency_source_cp12(issue,dirty,n1)")
    for i in (1,2):
        ex("INSERT INTO v57_settlement_task_r36 VALUES(?,?,0,1,'PENDING',0,0,?)",(i,"a"*64,i))
        ex("INSERT INTO v57_shadow_observation_r35 VALUES(?,1,0)",(i,))
        ex("INSERT INTO draw_dependency_source_cp12 VALUES(?,0,1)",(i,))
    check("if (!enqueueDraw(store, draw, Reason.HISTORICAL_BACKFILL)) return true;" in co, "enqueue fallback")
    attempts = [ex(query,(99,99)).fetchone()[0] for _ in range(8)]
    ex("UPDATE v57_settlement_task_r36 SET next_attempt_at=1099 WHERE target_issue=1 AND lease_generation=0")
    next_target = ex(query,(99,99)).fetchone()[0]
    check(attempts == [1]*8 and next_target == 2, "head starvation")
    result["D12-1"]={"if_enqueue_rejected":attempts,"with_backoff":next_target}
    # D12-2. Only task selection is executed. Packet labels stand for the two preconditions.
    query = sql(f, "SELECT packet_json FROM r30_frozen_confirm WHERE state='DONE' AND verified=1")
    for i, label in enumerate(("needs_model","symbolic_ready"),1):
        ex("INSERT INTO r30_frozen_confirm(task_key,policy_hash,dataset_hash,block_id,generation,packet_json,state,verified,created_at) VALUES(?,?,'d',1,2,?,'DONE',1,?)",(label,label,label,i))
    check("if(task.champion.spec().ast.modelPositions!=0&&(publication==null||publication.model==null))return;" in r, "model wait")
    attempts=[ex(query).fetchone()[0] for _ in range(3)]
    ex("UPDATE r30_frozen_confirm SET registration_state='WAIT_MODEL' WHERE task_key='needs_model'")
    ready=ex(query).fetchone()[0]
    check(attempts==["needs_model"]*3 and ready=="symbolic_ready","registration head")
    result["D12-2"]={"if_model_unavailable":attempts,"with_wait_state":ready}
    # D12-3 and D12-4. Live query and qualification projections on minimal draw fixtures.
    ex("CREATE TABLE draws(issue,dirty,open_time,first_seen_at,"+",".join("n"+str(i) for i in range(1,11))+")")
    ex("INSERT INTO draws VALUES(3,0,52000,62000,1,2,3,4,5,6,7,8,9,10)")
    ex("INSERT INTO draw_dependency_source_cp12 VALUES(3,0,1)")
    def row(who, ordinal, state="FROZEN", hit=-1, acted=1):
        ex("INSERT INTO r27_live_frozen VALUES(?,?,?,1,?,?,?,?,?,?,?,60000,?,0)",
           (who,ordinal,str(ordinal),struct.pack("<10d", *([.1]*10)),*( [1,2,3] if state=="FROZEN" else [0,0,0]),acted,state,54000 if state=="FROZEN" else 61000,hit))
    row("test",3)
    # Match TEXT affinity in the product table.
    ex("UPDATE draws SET issue='3'")
    ex("UPDATE draw_dependency_source_cp12 SET issue='3' WHERE issue=3")
    cols=quotes(live.split("static final String SETTLEMENT_COLUMNS_R31=",1)[1].split(";",1)[0])
    query=quotes(live.split("static final String SETTLEABLE=",1)[1].split(";",1)[0].replace("SETTLEMENT_COLUMNS_R31",'"'+cols+'"'))
    qual=quotes(q.split("static final String ROWS =",1)[1].split(";",1)[0])+"8"
    before=len(ex(query,("3",)).fetchall())
    ex("DELETE FROM draws WHERE issue='3'")
    retained=ex("SELECT n1 FROM draw_dependency_source_cp12 WHERE issue='3'").fetchone()[0]
    after=len(ex(query,("3",)).fetchall())
    actual=ex(qual,("test","2")).fetchone()[8]
    check("r27_live_frozen" not in java("DrawDependencyInputCP12") and (before,retained,after,actual)==(1,1,0,None),"retention")
    result["D12-3"]={"hot_settleable":before,"retained_n1":retained,"after_eviction_settleable":after,"qualification_actual":actual}
    ex("INSERT INTO draws VALUES('3',0,52000,62000,1,2,3,4,5,6,7,8,9,10)")
    matched = ex(query,("3",)).fetchone()
    update=sql(live,"UPDATE r27_live_frozen SET hit=?,settled_at=? WHERE policy_hash=?")
    ex(update,(1,63000,matched[0],matched[1],matched[10],*matched[2:9]))
    x=ex(qual,("test","2")).fetchone()
    check("frozen>0&&deadline-frozen>=LiveShadowsR27.FREEZE_MARGIN_MS" in q and "FREEZE_MARGIN_MS = 5000;" in live, "timing guard")
    ok=x[9]>0 and x[10]-x[9]>=5000
    check(ok and x[7]==1 and x[8]==1 and x[9]>=52000,"early open")
    result["D12-4"]={"opened":52000,"seen":62000,"frozen":x[9],"deadline":x[10],"old_timely":ok,"stored_hit":x[7],"actual":x[8]}
    # D12-5. Paired query and an independent recomputation of the utility/lower bound.
    paired=sql(live,"SELECT x.act,x.hit,x.status,y.act,y.hit,y.status FROM r27_live_frozen")
    check("m.n < 2 ? Double.NaN : m.lcb(StatsR27.Z95_ONE_SIDED)" in live and "BASE = 0.30;" in java("StatsR27"),"paired")
    for t in (11,12):
        row("candidate",t,hit=1)
        row("control",t,"DEADLINE_MISSED",0,0)
    def u(a,h,status):
        return h-.30 if status=="FROZEN" and a==1 else 0.
    pairs=ex(paired,("control","candidate")).fetchall()
    diffs=[u(*p[:3])-u(*p[3:]) for p in pairs]
    valid=sum(p[2]==p[5]=="FROZEN" for p in pairs)
    lcb=mean(diffs)-1.6448536269514722*stdev(diffs)/len(diffs)**.5
    check(len(diffs)==2 and valid==0 and lcb==.7,"pair sample")
    result["D12-5"]={"pairs":len(pairs),"valid_both_frozen":valid,"recomputed_old_lcb":lcb}
    # D12-6. An irreversible deadline miss has no absent opportunity to restore.
    ex("INSERT INTO r27_live_shadow VALUES('test','{}',1,X'00',1,'ACTIVE','',1,1,0,'','')")
    ex("INSERT INTO r27_eprocess VALUES('test',1,.01,0,0,2,1,1,0,0,3,'ACCUMULATING',.15,10)")
    ex("INSERT INTO r29_qual_cursor VALUES('test',4,'FROZEN_LATE',2,0,10)")
    row("test",4,"DEADLINE_MISSED",0,0)
    row("test",5,hit=1)
    gap=sql(java("QualificationGapRepairR30R1"),"SELECT c.experiment_id,c.blocked_ordinal,e.last_ordinal")
    occupancy=sql(f,"SELECT count(*) FROM r27_live_shadow WHERE status IN ('ACTIVE','ACTIVE_REPAIR1')")
    states=[ex(qual,("test","3")).fetchone()[2] for _ in range(3)]
    picked=len(ex(gap).fetchall())
    occupied=ex(occupancy).fetchone()[0]
    ex("UPDATE r29_qual_cursor SET blocked_reason='MISSING_OPPORTUNITY'")
    comparison=len(ex(gap).fetchall())
    check(states==["DEADLINE_MISSED"]*3 and (picked,occupied,comparison)==(0,1,1),"late slot")
    result["D12-6"]={"while_cursor_stationary":states,"late_repair_candidates":picked,"slots_used":occupied,"missing_selector_control":comparison}
    # D12-7. Check the exact call order and recalculate the two scalar projections.
    part=r.split("final class LiveTask",1)[1].split("static boolean registrationSourceReady",1)[0]
    order=re.findall(r"LiveShadowsR27\.(\w+)\(",part)
    check(order==["certify","freeze","freeze","settle","qualify"],"order")
    for fragment,body in [('latestOrdinal - registered + 1',java("GateV2R29")),("futureSummary(v2.opportunities,st.acts,st.hits)",live),
                          ('futureSummary(number(observed,"n"),evidence.acts,evidence.hits)',m),
                          ('!JsonR27.write(future).equals(JsonR27.write(g.get("registeredFutureR34")))',m),
                          ('if(!existing.moveToFirst())todo.add(shadow);',live),('if(typedWasAbsent[0])MainlineFreezeProofR31.publishWithinFreeze',live)]:
        check(fragment in body,fragment)
    first,through,latest,acts,hits=1000,1299,1300,250,155
    def summary(n):
        return dict(opportunities=n,acts=acts,hits=hits,coverage=acts/n)
    issue=summary(latest-first+1)
    read=summary(through-first+1)
    existing=sql(live,"SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?")
    row("selected",latest+1)
    skipped=bool(ex(existing,("selected",str(latest+1))).fetchone())
    check(issue!=read and skipped,"proof mismatch")
    result["D12-7"]={"order":order,"issuance_projection":issue,"proof_projection":read,"retry_skips_original":skipped}
    if "--jvm" in sys.argv[2:]:
        result["JVM"]=jvm(java,x,pairs)
    db.close()
    return result
def jvm(java, x, pairs):
    """Compile only pinned pure classes/methods from 296. Host fixtures replace Android cursor and config."""
    import hashlib, tempfile, subprocess
    hashes = {
        "QualificationInboxR29":"b6f4c0cf0434d7a59f9a86d19c8a092a76dea4c17412019bbd7cb09ecf22db66",
        "LiveShadowsR27":"175fb2fde8200e959d18c9b86214d13f3a1ce073ba5d1482ad144187e02a4c5c",
        "StatsR27":"a7b4645a2247af79c2db75389f7c1c044bf31d20cb0b100fe4b2fa09bdfd9daa",
        "SequentialQualificationR27":"88c93df87efeb3b127fdd9b37bb1a838bc66f6bd5e1b8f6ed2f072921b04ee35",
        "CertificateGateR27":"67f17219474f6be6d30bed5a6c49541783c889f39c7c39fb486ca0705866597a",
        "JsonR27":"35fce88a64f2f5bc1a88f863d0d3cf632179943873b3500b9a54e3fd1101159a",
        "AppConfig":"76600928570ce1dfb2425304202af3ae7b6d6045f4519c3b0ef0df76472b31e9",
    }
    code={name:java(name) for name in hashes}
    for name,src in code.items():
        if hashlib.sha256(src.encode()).hexdigest()!=hashes[name]:
            raise ValueError("Not the reviewed 296 source: "+name)
    def take(name,start,end):
        return '\n'.join(code[name].splitlines()[start-1:end])+'\n'
    with tempfile.TemporaryDirectory() as td:
        out=Path(td)
        for name in ("StatsR27","SequentialQualificationR27","CertificateGateR27","JsonR27"):
            (out/(name+".java")).write_text(code[name])
        (out/"AppConfig.java").write_text('package com.ethk3.novaonepro; public class AppConfig {\n'+take("AppConfig",295,295)+take("AppConfig",300,300)+'}\n')
        fixture='''package com.ethk3.novaonepro.strategyv2;
import java.util.*;
class QualificationInboxR29 {
'''+take("QualificationInboxR29",90,92)+take("QualificationInboxR29",106,181)+'''}
class LiveShadowsR27 {
'''+take("LiveShadowsR27",35,35)+take("LiveShadowsR27",399,409)+'''}
class SQLiteDatabase {
    static Object[][] data;
    Cursor rawQuery(String q,String[] args){return new Cursor();}
}
class Cursor implements AutoCloseable {
    int index=-1;
    boolean moveToNext(){return ++index<SQLiteDatabase.data.length;}
    int getInt(int i){return (Integer)SQLiteDatabase.data[index][i];}
    String getString(int i){return (String)SQLiteDatabase.data[index][i];}
    public void close(){}
}
public class Probe {
    public static void main(String[] args) {
        Map<String,Object> out=new TreeMap<>();
        SQLiteDatabase.data=new Object[][]{ROWS};
        out.put("paired",LiveShadowsR27.paired(new SQLiteDatabase(),"candidate","control"));
        var st=new SequentialQualificationR27.State("test",1,.15);
        long frozen=FROZEN_VALUE,deadline=DEADLINE_VALUE;
        var early=new QualificationInboxR29.Row(ROW_VALUES,frozen>0&&deadline-frozen>=LiveShadowsR27.FREEZE_MARGIN_MS);
        out.put("early_consumed",QualificationInboxR29.plan(st,List.of(early),3,8,3).consumed.size());
        var late=new QualificationInboxR29.Row(4,"4","DEADLINE_MISSED",0,0,0,0,0,1,false);
        var valid=new QualificationInboxR29.Row(5,"5","FROZEN",1,1,2,3,1,1,true);
        List<String> blocks=new ArrayList<>();
        for(int i=0;i<3;i++)blocks.add(QualificationInboxR29.plan(st,List.of(late,valid),5,8,3).block);
        out.put("late_blocks",blocks);
        out.put("last_ordinal",st.lastOrdinal);
        var issued=CertificateGateR27.futureSummary(301,250,155);
        var checked=CertificateGateR27.futureSummary(300,250,155);
        out.put("registeredFuture_equal",JsonR27.write(issued).equals(JsonR27.write(checked)));
        out.put("both_pass_coverage",Boolean.TRUE.equals(issued.get("coveragePass"))&&Boolean.TRUE.equals(checked.get("coveragePass")));
        System.out.println(JsonR27.write(out));
    }
}
'''
        def vals(seq):
            return ','.join(json.dumps(i) for i in seq)
        fixture=fixture.replace("ROWS",','.join('{'+vals(row)+'}' for row in pairs))
        fixture=fixture.replace("ROW_VALUES",vals(x[:9])).replace("FROZEN_VALUE",str(x[9])).replace("DEADLINE_VALUE",str(x[10]))
        (out/'Probe.java').write_text(fixture)
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-proc:none','-d','.',*sorted(p.name for p in out.glob('*.java'))],cwd=td,check=True)
        ret=json.loads(subprocess.check_output(['java','-cp','.','com.ethk3.novaonepro.strategyv2.Probe'],cwd=td))
        if ret!={"paired":.7,"early_consumed":1,"late_blocks":["FROZEN_LATE"]*3,"last_ordinal":3,"registeredFuture_equal":False,"both_pass_coverage":True}:
            raise ValueError(ret)
        return ret

if __name__=="__main__":
    print(json.dumps(run(sys.argv[1]),ensure_ascii=False,indent=2))
