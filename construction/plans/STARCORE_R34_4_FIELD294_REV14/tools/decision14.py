#!/usr/bin/env python3
"""R34.4 W09. Isolated SQL and metric fixtures, with optional pinned Java/field checks.
No application database, trading API, APK or network access. Python 3.11+.
"""
from pathlib import Path
import argparse
import hashlib
import json
import math
import re
import sqlite3
import subprocess
import tempfile

def require(ok, why):
    if not ok:
        raise ValueError(why)

def sha(data):
    return hashlib.sha256(data).hexdigest()

def source_checks(root, jvm):
    src = Path(root) / "app/src/main/java/com/ethk3/novaonepro"
    java = {}
    def read(name):
        if name not in java:
            path = src / (name + ".java")
            if not path.is_file():
                path = src / "strategyv2" / (name + ".java")
            java[name] = path.read_text(encoding="utf-8")
        return java[name]
    def literal(name, start):
        return start + read(name).split('"'+start,1)[1].split('"',1)[0]
    db = sqlite3.connect(":memory:")
    db.execute(literal("SchemaR27","CREATE TABLE IF NOT EXISTS r27_calibration("))
    write = literal("LiveShadowsR27","INSERT OR REPLACE INTO r27_calibration(")
    query = literal("MainlineFreezeProofR31","SELECT method,fit_source,fit_rows,validation_rows,a,b,ece,state,updated_at,reason,excluded_late,excluded_gap FROM")
    require('m.put("updatedAt",c.getLong(8))' in read("MainlineFreezeProofR31")
            and 'number(cal,"updatedAt")>issued' in read("MainlineFreezeProofR31")
            and "calibrationStillCommitted(db,cal)" in read("MainlineFreezeProofR31"),"calibration authority changed")
    args = ("a"*64,"PLATT","REPLAY",120,120,0,0,0.4,0.1,0.03,"{}","FITTED",
            "ROLLING_PLATT_PRIOR_ORDINAL_EMBARGO1_VALIDATED_FUTURE")
    versions = []
    for at in (1000,1200):
        db.execute(write, args+(at,))
        versions.append(db.execute(query,(args[0],)).fetchone())
    changed = [i for i, pair in enumerate(zip(*versions)) if pair[0] != pair[1]]
    require(changed == [8] and versions[0][8] <= 1100 < versions[1][8],"same-value refresh did not reproduce")
    db.execute(literal("StrategySchemaSU2","CREATE TABLE IF NOT EXISTS su2_model_genome("))
    lookup = literal("StrategyResearchActivitySU1","SELECT genome_key FROM su2_model_genome WHERE")
    require("LIMIT 32" in lookup and "RealAuthoritySU2.USER_SWITCH" in read("StrategyResearchActivitySU1")
            and "RealAuthoritySU2.USER_SWITCH" in read("MainlineFreezeProofR31"),"switch/lookup changed")
    no_su2 = db.execute(lookup).fetchall()
    for i in range(33):
        db.execute("INSERT INTO su2_model_genome(genome_key,canonical_text,formula,tier,origin_op,born_campaign,born_sequence,state,created_at) VALUES(?,?,?,?,?,?,?,'LEAGUE',1)",
                   ("%064x"%i,"SU2|"+"x"*20,"fixture","F15","fixture","fixture",1))
    examined = {x[0] for x in db.execute(lookup)}
    rest = {x[0] for x in db.execute("SELECT genome_key FROM su2_model_genome WHERE state='LEAGUE'")} - examined
    require(not no_su2 and len(examined)==32 and len(rest)==1,"UI lookup case")
    db.close()
    # The 33-row fixture tests only the SQL, not the reachable live league size or certificate validity.
    proj=read("MainlineBridgeSU2").split("ProjectionR30 projectionR30(SQLiteDatabase db,long seq,long now,String actualCandidate)",1)[1].split("static Intent r27Intent",1)[0]
    require("MainlineFreezeProofR31.PREFIX" in proj and "CertificateSU2.PREFIX" in proj
            and "CertificateSU1.PREFIX" not in proj and "FrozenCandidateAdapterR958.PREFIX" not in proj,"projection routing")
    for lane in ("CertificateSU1.PREFIX","MainlineFreezeProofR31.candidate","CertificateSU2.PREFIX","FrozenCandidateAdapterR958.PREFIX"):
        require(lane in read("CertifiedPredictionR974"),"missing proof route "+lane)
    require('v2.deployed=s.id.equals(deployed)' in read("LiveShadowsR27") and "FROM r27_chart_cache WHERE panel_id='mainline'" in read("LiveShadowsR27"),"deployed source")
    require('e.deployed ? "MEASURED_FROM_REAL" : "NOT_DEPLOYED"' in read("GateV2R29"),"Q02 signal changed")
    require('observed(' not in read("MetricEvaluatorR29").split('case "Q02":',1)[1].split('case "Q03":',1)[0],"Q02 calculator changed")
    require('store.insertAuthorizedTradeWithinCanonicalR915(' in read("V51Repository")
            and 'new DecisionGateEngine().decideV51B12(store, compiled)' in read("V51RuntimeOrchestrator")
            and "CertifiedPredictionR974.beforeInsert(this,db,result.contract)" in read("DbStore"),"writer chain")
    names = ["decideV51B12","insertAuthorizedTradeWithinCanonicalR915"]
    calls = {n:[] for n in names}
    # Direct dotted calls only. Reflection/native dispatch and other SQL are outside this check.
    for path in sorted(src.rglob("*.java")):
        s=path.read_text(encoding="utf-8")
        for n in names:
            if n not in s:
                continue
            for m in re.finditer(r"\.\s*"+n+r"\s*\(", s):
                calls[n].append(str(path.relative_to(src))+"#"+str(s.count("\n",0,m.start())+1))
    # Execute the actual two audit EXISTS fragments over a minimal SQL fixture.
    fragments = []
    for lnum in (44,275):
        snippet = read("ControlledRealContractAuditR922").splitlines()[lnum-1:lnum+13]
        sql = "".join(re.findall(r'"([^"]*)"', "\n".join(snippet).replace('"+V51Repository.GAME_CODE+"',"fixture")))
        fragments.append(sql.removesuffix(" FROM "))
    require(fragments[0]==fragments[1] and fragments[0].startswith("EXISTS("),"audit SQL changed")
    db=sqlite3.connect(":memory:")
    db.executescript("""
      CREATE TABLE trades(_id,target_issue,authorization_id,calibrated_p,final_p,authorization_probability);
      CREATE TABLE research_exact_probability_f05(game_code,target_issue,trade_id,candidate_id,model_hash,certificate_hash,calibration_hash,selection_hash,scope_policy_hash,selected_hit_p,proof_hash,action_hash,authorization_hash,captured_at,committed_at);
      CREATE TABLE r974_exact_real_receipt(target_issue,trade_id,candidate_id,model_hash,certificate_hash,proof_hash,action_hash,authorization_hash);
      CREATE TABLE research_certificate_r929(candidate_id,model_hash,calibration_hash,selection_hash,certificate_hash);
      CREATE TABLE research_candidate_cal_model_r932(model_hash,study_hash,candidate_key,validation_until,frozen_at);
      CREATE TABLE research_calibration_quality_cp12(study_hash,model_hash,state);
      CREATE TABLE research_certificate_gate_r932(certificate_hash,gate_id,source,source_hash,pass);
      INSERT INTO trades VALUES(1,100,'auth',0.4,0.4,0.4);
      INSERT INTO research_exact_probability_f05 VALUES('fixture',100,1,'p','m','cert','cal','sel','scope',0.4,'proof','action','auth',80,90);
      INSERT INTO r974_exact_real_receipt VALUES(100,1,'p','m','cert','proof','action','auth');
    """)
    def audit():
        return db.execute("SELECT "+fragments[0]+" FROM trades t").fetchone()[0]
    tests=[audit()]
    db.executescript("""
      INSERT INTO research_certificate_r929 VALUES('p','m','cal','sel','cert');
      INSERT INTO research_candidate_cal_model_r932 VALUES('cal','study','algorithm:p',99,70);
      INSERT INTO research_calibration_quality_cp12 VALUES('study','cal','CALIBRATION_QUALIFIED');
      INSERT INTO research_certificate_gate_r932 VALUES('cert','EXACT_SELECTION_SCOPE','F05_EXACT_MODEL_SELECTION_POLICY','scope',1);
    """)
    tests.append(audit())
    db.execute("UPDATE research_certificate_r929 SET certificate_hash='next'")
    tests.append(audit())
    require(tests==[0,1,0],"authority-specific audit SQL")
    db.close()
    result = {"DC01_296_changed_query_column_zero_based":changed, "DC01_issued_between_refreshes":1100,
              "DC02_SU2_rows_checked_without_SU2":len(no_su2),"DC02_synthetic_SQL_rows_out_of_33":len(examined),
              "DC03_SQL_absent_present_replaced":tests,"DC03_296_projection_paths":["R27","SU2"],"DC04_296_deployed_source":"r27_chart_cache/mainline/choice",
              "direct_dotted_references_only": calls}
    if jvm:
        result["JVM"]=java_checks(read)
    result["source_sha256"]={k:sha(v.encode()) for k,v in sorted(java.items())}
    return result

def java_checks(read):
    # Pin the Java text before compiling and running exact source excerpts.
    for name,h in {
        "DecisionChainR30":"b769851a2c5de1f2ffd5498cb86262ff792963995c3f70aea374a34953533c7f",
        "DecisionExplanationR30":"901da2beccd72e480e68eb6b1d35cf6e7490a840dc10e53dd06b63890c375bd7",
        "GateV2R29":"c8a7a9f46d03f59f692eccc4e15b22bc2cb4fdbc0a2cb774b026100520110f18",
        "CertificateGateR27":"67f17219474f6be6d30bed5a6c49541783c889f39c7c39fb486ca0705866597a"}.items():
        require(sha(read(name).encode())==h,"untrusted JVM input "+name)
    def lines(name,a,b):
        return "\n".join(read(name).splitlines()[a-1:b])+"\n"
    harness="""package com.ethk3.novaonepro.strategyv2;
import java.util.*;
class Check14 {
    record Proof(String candidate,String certificate,String modelHash) {}
    record Evidence(boolean deployed) {}
    static String explain(String lane,String actual,boolean enabled) {
        Proof proof=new Proof(lane,"cert","model");
        Map<String,Object> sources=Map.of("candidate",actual,"certificate","cert","modelHash","model");
        DecisionChainR30.Facts facts=new DecisionChainR30.Facts();
        facts.dataHealthy=facts.freezeComplete=facts.modelAvailable=facts.certificateActive=true;
        facts.selectorConfirmed=facts.onePerIssue=facts.stakeFixed=facts.actRuleFired=true;
        facts.userRealEnabled=enabled;
"""+lines("DecisionExplanationR30",22,24)+"""
        return String.valueOf(DecisionChainR30.explain(facts).firstBlocker);
    }
"""+lines("CertificateGateR27",88,98)+"""
    public static void main(String[] args) {
        Map<String,Object> fr=new LinkedHashMap<>();
        Evidence e=new Evidence(true);
"""+lines("GateV2R29",129,129)+"""
        System.out.println(fr.get("Q02"));
        System.out.println(explain("SU1-F-x","SU2-F-x",true));
        System.out.println(explain("R958-F-x","SU2-F-x",true));
        System.out.println(explain("SU1-F-x","SU1-F-x",false));
        System.out.println(explain("SU1-F-x","SU1-F-x",true));
        for(int n:new int[]{108,216,250,720}) System.out.println(streakGatePassProbabilityR31(n,0.34,6));
    }
}
"""
    with tempfile.TemporaryDirectory() as work:
        (Path(work)/"Check14.java").write_text(harness,encoding="utf-8")
        (Path(work)/"DecisionChainR30.java").write_text(read("DecisionChainR30"),encoding="utf-8")
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-proc:none","-encoding","UTF-8","-d",".","DecisionChainR30.java","Check14.java"],cwd=work,check=True)
        out=subprocess.check_output(["java","-cp",".","com.ethk3.novaonepro.strategyv2.Check14"],cwd=work,text=True).splitlines()
    require(out[:5]==["MEASURED_FROM_REAL","modelAvailable:FAIL","modelAvailable:FAIL","userRealEnabled:FAIL","null"],"projection checks")
    require(len(out)==9 and all(math.isclose(float(x),v,rel_tol=1e-12) for x,v in zip(out[5:],sensitivity().values())),"streak DP")
    return {"gate_v2_deployed_true_no_REAL_input":out[0],"first_blocker_SU1_R958_OFF_match":out[1:5],"streak_checked":True}

def sensitivity():
    result={}
    for n in (108,216,250,720):
        q=[1.0]+[0.0]*6
        for _ in range(n):
            q=[sum(q)*.34]+[v*.66 for v in q[:-1]]
        result[str(n)]=sum(q)
    return result

def cases():
    # Finite fixtures, never a production authorization function.
    def publish(old,expected,new_key,new_time):
        if old!=expected:
            return "RETRY",old
        if old and old[0]==new_key:
            return "UNCHANGED",old
        return "NEW",(new_key,new_time)
    base=("bound-input-A",1000)
    require(publish(base,base,base[0],1200)==("UNCHANGED",base),"duplicate calibration")
    require(publish(base,base,"other",1200)==("NEW",("other",1200)),"new provenance")
    require(publish(("new",1050),base,"other",1200)[0]=="RETRY","lost update")
    # Each valid original is independently checked before counting. Stub identity strings stand for verified bundles.
    def measure(calendar,bet,trades,receipts,labels):
        if calendar is None: return "NOT_DEPLOYED"
        days=set(calendar)
        if not days or len(days)!=len(calendar) or max(days)-min(days)+1!=len(days):return "UNKNOWN"
        def distinct(rows):
            return len(rows)==len(dict(rows)) and set(dict(rows))<=days
        if not all(distinct(r) for r in (bet,trades,receipts,labels)):return "CONFLICT"
        if not (dict(bet)==dict(trades)==dict(receipts)):return "CONFLICT"
        settled=dict(labels)
        if any(t not in dict(bet) or settled[t] not in ("HIT","MISS") for t in settled):return "CONFLICT"
        return [len(days),len(bet),len(settled),list(settled.values()).count("HIT"),len(bet)-len(settled)]
    d=list(range(100,110)); b=[(100,"x"),(104,"y"),(109,"z")]; s=[(100,"HIT"),(104,"MISS")]
    tests=[measure(d,b,b,b,s),measure(d,[],[],[],[]),measure(None,[],[],[],[]),
           measure(d[1:4]+d[5:],[],[],[],[]),measure(d,b,b[:-1],b,s),
           measure(d,b,b,b+[b[0]],s),measure(d,b,b,[(100,"wrong")]+b[1:],s),measure(d,b,b,b,s+[s[0]])]
    require(tests==[[10,3,2,1,1],[10,0,0,0,0],"NOT_DEPLOYED","UNKNOWN"]+["CONFLICT"]*4,"calendar tests")
    return {"DC01_cas_examples":3,"DC04_order":"due,real,settled,hit,pending","DC04_examples":tests,
            "iid_p_0.34_streak_le_6_only":sensitivity()}

def field_checks(root):
    def get(name,h):
        raw=(Path(root)/name).read_bytes()
        require(sha(raw)==h,"294 original changed "+name)
        return json.loads(raw)
    report=get("R30_REPORT.json","ce3b606c6fa7c5d42f419c1d2f1d84532d1c28ec65d2b7dbe96095ada3d9e47e")
    cohort=get("runtime-opportunity-cohort.json","4ec08dccd6ca599ab2a93bb64223a2617cde47895578dd355c0b320dfc3b3d4c")
    t=report["snapshotWatermark"]["tables"]
    rows={k:t[k]["rows"] for k in ("r27_calibration","r29_qual_receipt","r27_live_frozen","r27_certificate","su2_certificate","su2_mainline_choice","r30_decision_explain","r30_decision_mismatch","trades")}
    m={v["id"]:v for v in report["metricResults"]}
    require(m["Q02"]["status"]=="NOT_DEPLOYED" and m["Q02"]["value"] is None and rows["trades"]==0,"Q02")
    require(rows["r30_decision_explain"]==4471 and not m["M28"]["observations"]["decisions"],"inline decisions")
    return {"rows":rows,"inline_M28_decisions":len(m["M28"]["observations"]["decisions"]),
            "Q02":m["Q02"]["status"],"Q02_value":m["Q02"]["value"],
            "diagnostic_only":{k:cohort[k] for k in ("drawnEligibleTargets","drawnWithPredrawCanonical")}}

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--source",type=Path)
    p.add_argument("--field",type=Path)
    p.add_argument("--jvm",action="store_true")
    a=p.parse_args()
    if a.jvm and not a.source:p.error("--jvm needs --source")
    out={"kind":"PLAN_FIXTURE_NOT_ANDROID_OR_NATURAL_QUALIFICATION","fixtures":cases()}
    if a.source:out["source_296"]=source_checks(a.source,a.jvm)
    if a.field:out["field_294"]=field_checks(a.field)
    print(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2))

if __name__=="__main__":
    main()
