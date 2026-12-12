"""Read-only v296 snippets against synthetic SQLite rows and v294 export aggregates."""
import argparse, hashlib, json, re, sqlite3, subprocess, tempfile
from pathlib import Path

p=argparse.ArgumentParser()
p.add_argument('--source', required=True, type=Path)
p.add_argument('--field', required=True, type=Path)
a=p.parse_args()
base=a.source/'app/src/main/java/com/ethk3/novaonepro'
java={str(x.relative_to(base))[:-5]:x.read_text(encoding='utf-8-sig') for x in sorted(base.rglob('*.java'))}
def lines(name,start,end):
    return '\n'.join(java[name].splitlines()[start-1:end])
def sql(code):
    for pattern,src in [(r'DbHelper\.(TABLE_\w+)','DbHelper'),(r'ResearchTaskQueueR967\.(LANE)','ResearchTaskQueueR967'),(r'\b(POST_TABLE)\b','LegacyPredrawContextBridgeR915')]:
        code=re.sub(pattern,lambda m:re.search(r'\b'+m[1]+r'\s*=\s*("[^"]+")',java[src])[1],code)
    return ''.join(re.findall('"([^"]*)"',code))
db=sqlite3.connect(':memory:')
q=db.execute
def count(s,*args): return q(s,args).fetchone()[0]
report=json.loads((a.field/'DIAGNOSTIC_SCOPE.json').read_text(encoding='utf-8-sig'))
tabs={t['table']:t for t in report['tables']}
lanes=next(t['rows'] for t in report['recentEvidence'] if t['table']=='v57_research_lane_cursor_r967')
out={'scope':'v296 source fragments and synthetic tests, v294 aggregate export only; no Android execution'}
names='trades decisions r974_exact_real_receipt v51_selected_action v57_deferred_evidence_job v57_settlement_outbox_r906 v57_shadow_observation_r35 v57_oos_label_r35 v57_issue_closure_r906 v57_research_compact_label_r906'.split()
out['field']={n:dict(rows=tabs[n]['rows'],states={s['value']:s['rows'] for s in tabs[n]['states'] if s['column'] in ('status','settled')}) for n in names}
keys=['settleShadow(','.applyV51SettlementFromOwner(','.decideV51B12(','.insertAuthorizedTradeWithinCanonicalR915(','ResearchDirectorR952.pulse(','SettlementPostCommitSidecarR909.drain(','ResearchOrchestratorR906.pulse(','ResearchLearningContinuityR912.pulse(','.settleTianshuB03Shadow(','settleRealWithinTransactionR36(','db.insertWithOnConflict(DbHelper.TABLE_TRADES,','CP4_TRADE_INSERT_REQUIRES_CANONICAL_OWNER']
hits={k:[] for k in keys}
for n,c in java.items():
    for i,l in enumerate(c.splitlines(),1):
        compact=''.join(l.split())
        for k in keys:
            if k in compact: hits[k].append(f'{n}.java:{i}')
out['lexical_mentions_including_definitions']=hits
out['java_count']=len(java)
db.executescript("""
CREATE TABLE v57_settlement_task_r36(target_issue,status,priority,completed_at,settlement_hash);
CREATE TABLE v57_issue_closure_r906(target_issue,settlement_hash);
CREATE TABLE v57_legacy_postsettlement_context_r919(target_issue);
CREATE TABLE v51_selected_action(target_issue,settled,result,settlement_hash);
INSERT INTO v57_settlement_task_r36 VALUES('T','COMPLETED',5,5,'core');
INSERT INTO v51_selected_action VALUES('T',1,'MISS','old');
""")
side='SettlementPostCommitSidecarR909'
pending=sql(lines(side,196,203).replace('LegacyPredrawContextBridgeR915.missingPostRowPredicate(db)',lines('LegacyPredrawContextBridgeR915',255,256)))
def pending_count(): return len(q(pending,('COMPLETED','B','C','D','COMPLETED',8)).fetchall())
a1=pending_count()
q("INSERT INTO v57_issue_closure_r906 VALUES('T','core')")
a2=pending_count()
q("INSERT INTO v57_legacy_postsettlement_context_r919 VALUES('T')")
where=re.search(r'"(target_issue=\? AND settled=0)"',lines(side,73,95))[1]
changed=q("UPDATE v51_selected_action SET settled=1,result='HIT',settlement_hash='new' WHERE "+where,('T',)).rowcount
a3=pending_count()
q('DELETE FROM v51_selected_action')
a4=pending_count()
assert [a1,a2,a3,a4,changed]==[1,1,0,0,0] and 'cv.put("real_record_hash", "");' in java[side]
out['OW01']=dict(missingClosure=a1,missingPost=a2,staleSelectedPending=a3,absentSelectedPending=a4,staleSelectedUpdated=changed,realRecordHashLiteralEmpty=True)
ob='v57_settlement_outbox_r906'
jobs='v57_deferred_evidence_job'
q(re.search(r'"(CREATE TABLE IF NOT EXISTS '+ob+r' [^"]+)"',java['DbHelper'])[1])
q('CREATE TABLE '+jobs+'(target_issue TEXT,status TEXT,action_rows INTEGER)')
for i in range(17):
    k=f'{i:02d}'
    q(f"INSERT INTO {jobs} VALUES(?,'COMPLETED',1200)",(k,))
    q(f"INSERT INTO {ob}(event_id,event_type,target_issue,subject_id,payload_hash,status,priority,created_at,updated_at) VALUES(?,'DEFERRED_ACTION_EVIDENCE',?,'1200_ACTION_SPACE','old','PENDING',10,1,1)",(k,k))
pulse='ResearchOrchestratorR906'
stmt=sql(lines(pulse,59,59).split('db.execSQL(')[1].split(',new Object')[0].replace('Math.max(1,Math.min(64,max))','"8"'))
assert 'closeCompletedDeferredOutbox(store,8)' in java[pulse].replace(' ','')
updates=[q(stmt,(1,1,1)).rowcount for _ in range(3)]
remain=count(f"SELECT count(*) FROM {ob} WHERE status='PENDING'")
conflict=q(f"INSERT OR IGNORE INTO {ob}(event_id,event_type,target_issue,subject_id,payload_hash,status,priority,created_at,updated_at) VALUES('changed','DEFERRED_ACTION_EVIDENCE','00','1200_ACTION_SPACE','new','PENDING',10,2,2)").rowcount
q(f"UPDATE {ob} SET status='PENDING'")
control=f"""UPDATE {ob} SET status='DONE' WHERE status='PENDING' AND event_id IN
(SELECT o.event_id FROM {ob} o JOIN {jobs} j ON j.target_issue=o.target_issue
 WHERE o.status='PENDING' AND o.event_type='DEFERRED_ACTION_EVIDENCE' AND j.status='COMPLETED'
 AND j.action_rows=1200 ORDER BY o.target_issue,o.event_id LIMIT 8)"""
fixed=[q(control).rowcount for _ in range(3)]
assert updates==[8,0,0] and remain==9 and fixed==[8,8,1] and conflict==0
out['OW02']=dict(original=updates,pendingAfter3=remain,filterFirstControl=fixed,changedPayloadInserted=conflict)
db.executescript("""CREATE TABLE trades(_id,position,n1,n2,n3,authorization_id,action,stat_scope,target_issue,settled,hit,pnl,result);
CREATE TABLE v57_shadow_observation_r35(settled,hit_label,fixture_role);
""")
for i in range(10):
    if i<3:
        q("INSERT INTO trades VALUES(?,1,2,3,4,'auth','BET','REAL_TRADE',?,?,?,?,?)",(i+1,i,int(i!=2),int(i==0),0,['WIN','MISS','PENDING'][i]))
    q("INSERT INTO v57_shadow_observation_r35 VALUES(?,?,?)",(int(i!=2),int(i==0),'BET' if i<3 else 'SHADOW'))
bet,hit,_=q(sql(lines('DbStore',11102,11106)),('BET','REAL_TRADE','WIN','MISS')).fetchone()
shadow=q(sql(lines('DbStore',11127,11131))).fetchone()
assert (bet,hit,shadow)==(2,1,(10,9,1))
out['OW03']=dict(fixtureBets=3,pending=1,betCount=bet,hitCount=hit,shadowOnly=7,shadowQuery=shadow)
one=sql(lines('DbStore',5366,5369))
two=sql(lines('V51Repository',595,596))
cases={}
for act,scope in [('BET','REAL_TRADE'),('BET','SHADOW'),('HOLD','REAL_TRADE'),('HOLD','SHADOW'),('TRADE','REAL')]:
    q('UPDATE trades SET action=?,stat_scope=? WHERE target_issue=0',(act,scope))
    cases[act+'/'+scope]=[q(one,(0,)).fetchall()==[(1,1,2,3,4,'auth')],q(two,(0,)).fetchall()==[(1,2,3,4,'auth')],act=='BET' and scope=='REAL_TRADE']
assert cases['BET/SHADOW']==cases['HOLD/REAL_TRADE']==[True,True,False]
out['OW04']=dict(columns=['DbStoreRowMatch','V51RowMatch','strictBothControl'],noReceiptTables=cases)
lane='ResearchLearningContinuityR912'
assert len(lanes)==22 and 'R27_LEGACY_SWITCH' not in lines(lane,223,245)
q('CREATE TABLE v57_research_lane_cursor_r967(desired_issue TEXT,served_issue TEXT,active_task_id TEXT)')
db.executemany('INSERT INTO v57_research_lane_cursor_r967 VALUES(?,?,?)',[(x['desired_issue'],x['served_issue'],x['active_task_id']) for x in lanes])
query=sql(next(l for l in lines(lane,223,245).splitlines() if 'desired_issue<?' in l))
need=bool(q(query,(max(x['desired_issue'] for x in lanes),)).fetchall())
r=(a.field/'R26_REPORT.json').read_text(encoding='utf-8-sig')
assert 'R27-046' in r and 'r27_legacy_research_enabled' in r
out['OW05']=dict(lanes=len(lanes),continuationPredicateAtMaxDesired=need,lastOutcomes={str(x['lane']):x['last_outcome'] for x in lanes if str(x['lane']) in ('2','3')})
snip='\n'.join(['import java.lang.reflect.Field; import java.util.Locale;','class AppConfig {',lines('AppConfig',1776,1778),lines('AppConfig',1794,1805),lines('AppConfig',2288,2297),lines('AppConfig',2385,2399),lines('AppConfig',3047,3056),'}','class Models {',lines('Models',10697,10821),'}}','class Probe {',lines('UiFormatter',1421,1447),lines('UiFormatter',1458,1493),lines('UiFormatter',2447,2497),lines('MainActivity',5571,5614),lines('ResearchEvolutionHeartbeatR947',186,200),lines(lane,268,268),'static class RealSettlementR36 {static boolean ignored(){return false;}} static boolean gate(String a,String b){String action=AppConfig.normalizeDecision(a), scope=AppConfig.normalizeStatScope(b);',lines('SettlementEngine',370,372),'return true;}', '''
static class LightSnapshot {}
String stateOf(LightSnapshot l,String s){return "";}
String buildV20StateKey(LightSnapshot l){return "";}
String buildDynamicCausalStateKey(LightSnapshot l){return "";}
String getFieldText(Object o,String s){try{return ""+o.getClass().getField(s).get(o);}catch(Exception e){return "";}}
static String money(double d){return ""+d;}
static String probability(double d){return ""+d;}
static class Result {static String fail(String s){return s;}}
String flag;
String getState(String k,String fallback){return flag;}
String test(String s){flag=s;Probe store=this;
''',lines(lane,271,271),'''
return "PASSED_BRANCH";}
public static void main(String[] args){
    Probe p=new Probe(); Models.RuntimeStats s=new Models.RuntimeStats();
    s.betCount=Integer.parseInt(args[0]);s.hitCount=Integer.parseInt(args[1]);s.frequency=s.freq100=.3;s.recalc();
    System.out.println(statsLine1(s));System.out.println(statsLine2(s));System.out.println(s.frequency);
    String key=p.buildStatsRenderKey(s,null);s.freq100=.2;
    System.out.println(key.equals(p.buildStatsRenderKey(s,null)));
    System.out.println(terminalReview("POSTCOMMIT_MIRRORED=0"));
    System.out.println(p.test("0"));System.out.println(p.test("1"));
    for(int i=2;i<args.length;i++) {String[] v=args[i].split("/");System.out.println(gate(v[0],v[1]));}
}
}'''])
with tempfile.TemporaryDirectory() as tmp:
    Path(tmp,'Probe.java').write_text(snip,encoding='utf8')
    subprocess.run(['javac','-encoding','UTF-8','Probe.java'],cwd=tmp,check=True)
    result=subprocess.check_output(['java','-Dfile.encoding=UTF-8','Probe',str(bet),str(hit),*cases],cwd=tmp,encoding='utf8').splitlines()
assert result[2:7]==['1.0','true','true','R27_LEGACY_RESEARCH_RETIRED_BY_SWITCH','PASSED_BRANCH']
out['OW04']['columns'].append('settlementActionScopeGate')
for x,yn in zip(cases.values(),result[7:],strict=True): x.append(yn=='true')
assert cases['TRADE/REAL']==[False,False,False,True] and cases['BET/SHADOW']==[True,True,False,False]
out['OW01']['reviewedZero']=result[4]=='true'
out['OW03'].update(line1=result[0],line2RawFormatting=result[1],frequencyAfterRecalc=float(result[2]),sameKeyOnFreq100Change=result[3]=='true')
out['OW05'].update(off=result[5],on=result[6])
out['snippetSHA256']=hashlib.sha256('\n'.join([pending,where,stmt,one,two,query,snip]).encode()).hexdigest()
print(json.dumps(out,ensure_ascii=False,sort_keys=True,indent=2))
