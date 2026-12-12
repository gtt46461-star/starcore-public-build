#!/usr/bin/env python3
"""W03 source-binding contract. Synthetic fixtures only. No Android or network."""
from pathlib import Path
import hashlib, json, re, sqlite3, subprocess, sys, tempfile
p=Path(sys.argv[1])/'app/src/main/java/com/ethk3/novaonepro'
def sha(s):return hashlib.sha256(s if isinstance(s,bytes) else s.encode()).hexdigest()
for line in """
56493e7154d6e735673ef5eef85620d1c4c0f5418f236982469dbf2f5a38ef1a  ApiClient.java
db409c51da5184736da64b4652bf502bcea16bcf00c8269f81a86fb22386efee  FetchLedgerR925.java
50f1d403a81ed5d4dac45662638c8d04de10e9843f69a2d151f9c14e956485b8  Batch2ContractCoreR926.java
4bad79c10c497bfe21449a00968b8a760538ecae12bae035fe685d7ffb718f3f  Batch2GateEvidenceR926.java
ee345094de26402518a91786e2e4704788cdae6c68d6c1cce945871d353923f4  RuntimeEventLedgerR926.java
9c1f26a4542f68290a776f09e3d05592ba4a470edaabf47aa55f0d9df6ed80ab  SchemaRevisionR925.java
7eab28db8d9f9b2cb7ecd8c8e4c33e05da76ad619e769e1894b0c2af6123284d  V51ChecksumEngine.java
""".strip().splitlines():
    h,f=line.split()
    if sha((p/f).read_bytes())!=h: raise ValueError('wrong 296 input: '+f)
def span(name,start,end):
    return '\n'.join((p/(name+'.java')).read_text(encoding='utf8').splitlines()[start-1:end])+'\n'
def literals(name,start,end):return ''.join(re.findall(r'"([^"]*)"',span(name,start,end)))
F='v57_fetch_ledger_r925'
E='v57_runtime_event_r926'
B='202612060424'
game='Binance1-PK10'
opened=1796510400000
cut=opened+3500
draw=sha('R815_DRAW_V2|'+B+'|1|2|3|4|5|6|7|8|9|10')
other=sha('R815_DRAW_V2|'+B+'|2|1|3|4|5|6|7|8|9|10')
def fixture():
    db=sqlite3.connect(':memory:')
    db.row_factory=sqlite3.Row
    for src,a,b,table in [('SchemaRevisionR925',27,34,F),('RuntimeEventLedgerR926',249,255,E)]:
        db.execute(literals(src,a,b).replace('IF NOT EXISTS ','IF NOT EXISTS '+table,1))
    for line in (43,44,45):
        db.execute('ALTER TABLE '+F+' ADD '+literals('SchemaRevisionR925',line,line))
    db.execute('CREATE TABLE draws(issue TEXT PRIMARY KEY,open_time INTEGER,dirty INTEGER)')
    db.execute('INSERT INTO draws values(?,?,0)',(B,opened))
    return db

def received(db,rid,offset,role='LIVE',binding=None,dirty=False):
    t=opened+offset
    payload=sha('response-'+rid)
    db.execute('INSERT INTO '+F+'(request_id,method,endpoint,request_at,received_at,first_available_at,draw_at,clock_epoch,label_version,status,provider,payload_hash,latest_issue,source_line,http_code,request_role) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
               (rid,'GET','/data',t-40,t,t,opened,sha('epoch'),'R926_SOURCE_EVENT_V2','HTTP_PAYLOAD_ACCEPTED','P',payload,B,'P',200,role))
    if binding:
        fingerprint=sha('REQUEST_DRAW_R82|'+B+'|'+binding+'|P|'+str(opened)+'|'+str(t)+'|'+sha('test-draw'))
        body=json.dumps(dict(version='HTTP_CANONICAL_BINDING_R82_1',request_id=rid,issue=B,draw_at=opened,draw_hash=binding,
                http_payload_sha256=payload,source='P',draw_fingerprint=fingerprint,draw_observed_at=t,draw_raw_sha256=sha('test-draw'),draw_rowid=1),separators=(',',':'))
        key='CANONICAL_REQUEST_LINK_R82|'+rid+'|'+fingerprint
        digest=sha('changed' if dirty else body)
        event_id=sha('|'.join([game,B,fingerprint,rid,'FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED','20',digest,key]))
        db.execute('INSERT INTO '+E+'(event_id,dedup_key,game_code,target_issue,epoch_id,attempt_id,event_type,stage,state_rank,payload_text,payload_hash,source,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)',
            (event_id,key,game,B,fingerprint,rid,'FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED',20,body,digest,'DbStore.saveDraw/HistoryBatch',t+10))

# Proposed source-link subcheck on an explicitly pinned original request (not a decision gate).
# Android additionally checks commit-return evidence, envelope version and actual current draw.
def source_link(db,expected):
    rows=db.execute('''SELECT f.*,e.payload_text,e.payload_hash AS event_digest,e.epoch_id,e.event_id,e.dedup_key,e.created_at AS event_at
                  FROM v57_fetch_ledger_r925 f JOIN v57_runtime_event_r926 e
                  ON e.attempt_id=f.request_id AND e.target_issue=f.latest_issue
                  WHERE f.request_id=? AND e.game_code=? AND e.target_issue=?
                    AND e.event_type='FETCH_CANONICAL_BINDING_R82' AND e.stage='DRAW_COMMIT_LINKED'
                    AND f.status IN ('HTTP_PAYLOAD_ACCEPTED','BUSINESS_ACCEPTED','ACCEPTED_DUPLICATE')
                    AND f.http_code BETWEEN 200 AND 299 AND f.received_at BETWEEN 1 AND ?
                    AND f.first_available_at BETWEEN 1 AND f.received_at AND e.created_at BETWEEN 1 AND ?''',
                  (expected,game,B,cut,cut)).fetchall()
    if len(rows)!=1:return 'MISSING_OR_AMBIGUOUS'
    r=rows[0]
    if sha(r['payload_text'])!=r['event_digest']:return 'EVENT_DIGEST_CONFLICT'
    key='CANONICAL_REQUEST_LINK_R82|'+expected+'|'+r['epoch_id']
    event_id=sha('|'.join([game,B,r['epoch_id'],expected,'FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED','20',r['event_digest'],key]))
    if (r['dedup_key'],r['event_id'])!=(key,event_id):return 'EVENT_ID_CONFLICT'
    data=json.loads(r['payload_text'])
    fingerprint=sha('REQUEST_DRAW_R82|'+B+'|'+draw+'|'+r['provider']+'|'+str(opened)+'|'+str(data['draw_observed_at'])+'|'+data['draw_raw_sha256'])
    if fingerprint!=r['epoch_id'] or r['source_line']!=r['provider']: return 'IDENTITY_CONFLICT'
    fields=dict(version='HTTP_CANONICAL_BINDING_R82_1',request_id=expected,issue=B,draw_at=opened,draw_hash=draw,
                source=r['provider'],http_payload_sha256=r['payload_hash'],draw_fingerprint=r['epoch_id'])
    if any(data.get(k)!=v for k,v in fields.items()):return 'IDENTITY_CONFLICT'
    if r['request_role'] not in ('LIVE','BACKFILL'):return 'UNKNOWN_ROLE'
    return 'MATCH_'+r['request_role']+'_'+expected

# Actual production SQL -> SQLite. Java sourceEvidence receives the returned cursor fields.
def query(name,a,b,table):
    s=span(name,a,b)
    return ''.join(token[1:-1] if token[0]=='"' else table for token in re.findall(r'"[^"]*"|SchemaRevisionR925.TABLE_FETCH_LEDGER|DbHelper.TABLE_DRAWS',s))
oldsql=query('Batch2GateEvidenceR926',268,274,F)
clocksql=query('Batch2GateEvidenceR926',321,322,'draws')
cases={
 'linked_only':[('A',1000,'LIVE',draw,False)],
 'later_unlinked':[('A',1000,'LIVE',draw,False),('B',2000,'BACKFILL',None,False)],
 'wrong_draw':[('A',1000,'LIVE',other,False)],
 'broken_digest':[('A',1000,'LIVE',draw,True)],
 'backfill_first':[('A',1000,'BACKFILL',draw,False),('B',2000,'LIVE',draw,False)],
 'unknown_role':[('A',1000,'UNKNOWN',draw,False)],
 'post_cutoff':[('A',4000,'LIVE',draw,False)],
}
result={'GR2':{}}
args=[]
for name,items in cases.items():
    db=fixture()
    for item in items:received(db,*item)
    row=db.execute(oldsql,(B,cut,cut)).fetchone()
    wall=db.execute(clocksql,(B,)).fetchone()[0]
    args.append('|'.join(map(str,[name,wall,cut]+(list(row) if row else []))))
    result['GR2'][name]={'original_selected':row[0] if row else None,'proposed_link_check':source_link(db,'A')}
    db.close()

host=r'''package com.ethk3.novaonepro;
class SQLiteDatabase {String[] row;long opened;}
class Cursor {
 String[] row;Cursor(String...r){row=r;} boolean moveToFirst(){return row.length>0;}
 String getString(int i){return row[i];} long getLong(int i){return Long.parseLong(row[i]);}
 int getInt(int i){return Integer.parseInt(row[i]);} void close(){}
}
class BudgetedQueryR927{
 static Cursor query(SQLiteDatabase db,String sql,String[] args){
   if(sql.contains("FROM draws"))return args[0].equals("202612060424")?new Cursor(""+db.opened):new Cursor();
   return new Cursor(db.row);
 }
}
class SchemaRevisionR925{static String TABLE_FETCH_LEDGER="v57_fetch_ledger_r925";}
class DbHelper{static String TABLE_DRAWS="draws";}
class ReleaseManifestR926{static String GAME_CODE="Binance1-PK10";}
class AnalysisSingleFlightR36{static class Request{String baseIssue="202612060424",targetIssue="202612060425";long requestAt;}}
class ProviderFreshnessGateR3611{static long normalizeEpochMs(long v){return v;}}
class TargetIssueResolver{static boolean isValid(String t){return t.matches("[0-9]{12}");}}
class Host {
''' + span('Batch2GateEvidenceR926',259,329)+span('Batch2GateEvidenceR926',495,503)+span('Batch2GateEvidenceR926',548,550)+r'''
 static String statusCheck(String old){
   var b=new Object(){String source="P";};
   Cursor c=new Cursor("","P",old,"200","1");
   try{
''' +span('FetchLedgerR925',560,563)+r'''
     return "BOUND";
   }catch(IllegalStateException e){return e.getMessage();}
 }
 public static void main(String[] args){
   String status=Batch2ContractCoreR926.classifyFetch(true,200,false,"AWAITING_NEXT_ISSUE");
   System.out.println("status "+status);System.out.println("old "+statusCheck(status));
   System.out.println("accepted_control "+statusCheck("HTTP_PAYLOAD_ACCEPTED"));
   for(String packed:args){
     String[] fields=packed.split("\\|",-1);
     SQLiteDatabase db=new SQLiteDatabase();db.row=java.util.Arrays.copyOfRange(fields,3,fields.length);
     db.opened=Long.parseLong(fields[1]);var req=new AnalysisSingleFlightR36.Request();
     req.requestAt=Long.parseLong(fields[2]);System.out.println(fields[0]+" "+sourceEvidence(db,req).mode);
   }
 }
}
'''
with tempfile.TemporaryDirectory() as tmp:
    d=Path(tmp)
    for f in ['Batch2ContractCoreR926.java','V51ChecksumEngine.java']:(d/f).write_bytes((p/f).read_bytes())
    (d/'Host.java').write_text(host,encoding='utf8')
    subprocess.run(['java','--module','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d','.',*(f.name for f in sorted(d.glob('*.java')))],cwd=d,check=True)
    outputs=dict(s.split() for s in subprocess.check_output(['java','-cp','.','com.ethk3.novaonepro.Host',*args],cwd=d,text=True).splitlines())
for name in cases:result['GR2'][name]['original_mode']=outputs.pop(name)

# Reference routing once the request receipt and historical validation have been verified.
# Only the specifically revalidated, due predecessor may use the history-only purpose.
def route(attempts):
    live=[];history=[];blocked=[]
    for rid,source,code,checks in attempts:
        if not checks or code not in ('FRESH','AWAITING_NEXT_ISSUE'):blocked.append(rid)
        elif code=='FRESH': live.append((rid,source))
        else:history.append((rid,source))
    return dict(live=live,history=history,blocked=blocked)
prior=('A','P','AWAITING_NEXT_ISSUE',True)
outputs['prior_then_backup']=route([prior,('B','Q','FRESH',True)])
outputs['both_prior']=route([prior,('B','Q','AWAITING_NEXT_ISSUE',True)])
outputs['negative']=route([('A','P','AWAITING_NEXT_ISSUE',False),('B','Q','CLOCK_SKEW_QUARANTINED',True)])
result['GR1']=outputs
expected=['MATCH_LIVE_A','MATCH_LIVE_A','IDENTITY_CONFLICT','EVENT_DIGEST_CONFLICT','MATCH_BACKFILL_A','UNKNOWN_ROLE','MISSING_OR_AMBIGUOUS']
if [v['proposed_link_check'] for v in result['GR2'].values()]!=expected: raise ValueError(result)
if [v['original_selected'] for v in result['GR2'].values()]!=['A','B','A','A','B','A',None]:raise ValueError(result)
if [v['original_mode'] for v in result['GR2'].values()]!=['PREDRAW_SOURCE_EVENT_BOUND']*6+['SOURCE_EVENT_MISSING_BEFORE_PIT']:raise ValueError(result)
if (outputs['status'],outputs['old'],outputs['accepted_control'])!=('PAYLOAD_REJECTED_BUSINESS','HTTP_REQUEST_NOT_ACCEPTED_SOURCE_RECEIPT','BOUND'):raise ValueError(result)
if outputs['prior_then_backup']!=dict(live=[('B','Q')],history=[('A','P')],blocked=[]) or outputs['both_prior']['live'] or outputs['negative']['blocked']!=['A','B']:raise ValueError(result)
print(json.dumps(result,sort_keys=True,indent=2))
