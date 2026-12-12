#!/usr/bin/env python3
"""Run from an external directory. Only reads supplied source and extracted evidence, uses in-memory SQLite."""
import argparse
import collections
import hashlib
import json
from pathlib import Path
import re
import sqlite3

J = 'app/src/main/java/com/ethk3/novaonepro'
CODE = ['DrawDependencyInputCP12','DataRetentionGovernorR900','FrozenFeedbackProofR335','strategyv2/RuntimeSchemaR26',
        'ReportAttachmentClosureCP12','ReportExportServiceCP4','ReportNativeCP4','strategyv2/ChartCacheR27',
        'strategyv2/SchemaR27','strategyv2/ReportDataR27','strategyv2/ResearchRetentionStoreR30','strategyv2/LiveShadowsR27']
def verify(ok, message):
    if not ok: raise ValueError(message)
def sha(x):
    return hashlib.sha256(x if isinstance(x,bytes) else x.encode()).hexdigest()
def find(text,pat):
    m=re.search(pat,text)
    verify(m is not None,'missing source '+pat)
    return m[1]
def sql(text,initial):
    return find(text,r'"('+re.escape(initial)+r'[^"]*)"')
def field_data(field):
    manifest=json.loads((field/'source-manifest.json').read_bytes())
    d=json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())
    verify(manifest['sourceCommit'].startswith('8999f58fab1e') and manifest['snapshotSha256']==d['snapshotSha256'],'294 snapshot identity')
    counts={r['table']:r['rows'] for r in d['tables']}
    del d
    r=json.loads((field/'R30_REPORT.json').read_bytes())
    s=r['chapters'][11]['completeSnapshotEvidenceR31']['sources']
    census=(field/'STORAGE_CENSUS.txt').read_text().splitlines()
    db=json.loads(census[1])
    verify(db['dbstatObjectCoverageComplete'] and db['logicalPageBytes']==manifest['snapshotBytes'],'Census')
    measures=manifest['retentionMeasuresR344']['tables']
    t=['draws','draw_dependency_input_cp12','r26_feedback','r31_feedback_event','r31_feedback_receipt',
       'r31_frozen_feedback_effect','r27_chart_cache','r27_live_shadow','r27_live_frozen',
       'v57_deferred_evidence_job','v57_runtime_event_r926','v57_k3_action_space_1200']
    stats={k:{'rows':counts[k],'table_and_index_page_bytes':db['measuredBytesByOwnerTable'].get(k)} for k in t}
    for k in ['draw_dependency_input_cp12','r27_chart_cache']:
        stats[k]['review']={name:measures[k].get(name) for name in ['meter','insertEvents','deleteEvents','reviewByteBudget','reviewRowBudget']}
    verify([counts[k] for k in t[:5]]==[5000,8410,11091,272,88],'wrong input')
    lower=max(0,counts['r26_feedback']-counts['r31_feedback_event'])
    sample={k:dict(collections.Counter(x[tag] for x in s[k])) for k,tag in
            [('r31FeedbackEvents','kind'),('r31FeedbackReceipts','consumer_version'),('r31FrozenFeedbackEffects','consumer_version')]}
    sample['chartObjectIndex_rows']=len(s['chartObjectIndex'])
    pin=manifest['snapshotPinR344']
    raw=(field/'snapshot-pin-r344.json').read_bytes()
    env=json.loads(raw); body=json.loads(env['original'])
    verify(sha(raw)==pin['sha256'] and sha(env['original'])==env['sha256']==pin['originalSha256'] and
           pin['captureId']==body['captureId'] and body['sourceCommit']==manifest['sourceCommit'] and
           body['snapshotSha256']==manifest['snapshotSha256'] and body['snapshotBytes']==manifest['snapshotBytes'],'pin identity')
    before,started,ended,after=[body[x+'MonoMs'] for x in ['mainBefore','pinBefore','pinAfter','mainAfter']]
    verify(0<=before<=started<=ended<=after and body['producerPid']!=body['observerPid'],'pin chronology')
    facts={'data_scope':manifest['reportProfile'],'raw_snapshot_reopened':False,'pin_hash_and_identity_checked':True,
           'snapshot_bytes':manifest['snapshotBytes'],'main_observation_span_ms':after-before,'snapshot_pin_bracket_ms':ended-started,
           'all_table_counts':stats,'selected_evidence_not_complete':sample,
           'r26_rows_without_matching_typed_draw_event_lower_bound':lower,
           'reports_census_bytes':int(find(census[0],r'\|REPORTS=(\d+)'))}
    return facts, counts

def schema(c,t):
    for x in ['CREATE TABLE IF NOT EXISTS r26_feedback(', 'CREATE TABLE IF NOT EXISTS r31_feedback_event(',
              'CREATE TABLE IF NOT EXISTS r31_feedback_receipt(','CREATE INDEX IF NOT EXISTS r31_feedback_event_order ',
              'CREATE INDEX IF NOT EXISTS r31_feedback_receipt_event ','CREATE INDEX IF NOT EXISTS r31_feedback_source ',
              'CREATE INDEX IF NOT EXISTS r26_feedback_order ']:
        c.execute(sql(t,x))
def alias(src):
    t=src['DrawDependencyInputCP12']
    verify('referenceSql(db, "e.issue")' in t and '" e WHERE NOT (" + reference.sql' in t,'outer alias')
    q=find(t,r'clauses.add\(("EXISTS\(SELECT 1 FROM r31_feedback_event e WHERE e.issue=[^;]+)\);')
    consumer=find(src['FrozenFeedbackProofR335'],r'RESIDUAL_CONSUMER = "([^"]+)"')
    def clause(k):
        text=q.replace('"+issue','" + "'+k+'"').replace('FrozenFeedbackProofR335.RESIDUAL_CONSUMER','"'+consumer+'"')
        return ''.join(re.findall(r'"([^"]*)"',text))
    c=sqlite3.connect(':memory:')
    try:
        schema(c,src['strategyv2/RuntimeSchemaR26'])
        c.execute('CREATE TABLE draw_dependency_input_cp12(issue TEXT PRIMARY KEY)')
        a,b='202612120011','202612120012'
        c.executemany('INSERT INTO draw_dependency_input_cp12 VALUES(?)',[(a,),(b,)])
        c.execute("INSERT INTO r31_feedback_event VALUES('z','FROZEN_RESULT',?,11,'h','c','','p','d','x',1)",[a])
        def release(k):
            return [r[0] for r in c.execute('SELECT '+k+'.issue FROM draw_dependency_input_cp12 '+k+' WHERE NOT ('+clause(k+'.issue')+') ORDER BY '+k+'.issue LIMIT 8')]
        def receipt(version):
            c.execute("INSERT INTO r31_feedback_receipt VALUES(?,'z','h','','','','residual',2)",[version])
        out={'original_clause':clause('e.issue'),'one_pending':release('e'),'correlated':release('dep')}
        out['same_issue_only']=[x for x in (a,b) if c.execute('SELECT 1 WHERE '+clause('?'),[x]).fetchone()]
        receipt('R31_FROZEN_RESIDUAL_V1')
        out['old_receipt_only']=release('dep')
        receipt(consumer)
        out['current_receipt']=release('dep')
        verify(out['one_pending']==[] and out['correlated']==[b] and out['old_receipt_only']==[b] and
               out['current_receipt']==[a,b] and out['same_issue_only']==[a],'correlation regression')
        return out
    finally: c.close()

def bridge(src,counts):
    t=src['strategyv2/RuntimeSchemaR26']
    old=sql(t,'SELECT f.event_id,f.issue_ordinal,f.source_hash,f.payload,f.ready_at FROM r26_feedback f WHERE NOT EXISTS(')
    newindex="CREATE INDEX r15_feedback_kind_legacy ON r31_feedback_event(kind,legacy_event_id)"
    prefix=old.split(' WHERE NOT EXISTS(')[0]
    suffix=old.split(' WHERE NOT EXISTS(')[1].split(' ORDER BY CASE')[0]
    bounded=prefix+' WHERE f.event_id>? ORDER BY f.event_id LIMIT ?'
    probe='SELECT NOT EXISTS('+suffix+' FROM r26_feedback f WHERE f.event_id=?'
    c=sqlite3.connect(':memory:')
    try:
        schema(c,t)
        n=counts['r26_feedback'];m=counts['r31_feedback_event']
        key=lambda i:f'{i:064x}'
        c.executemany("INSERT INTO r26_feedback VALUES(?,?,'h','data',1)",((key(i),i) for i in range(1,n+1)))
        c.executemany("INSERT INTO r31_feedback_event VALUES(?,'DRAW_LABEL_REVEALED',?,?,'h','',''||?,'p','h','x',1)",
                      ((key(i),str(i),i,key(i)) for i in range(1,m+1)))
        def plan(q,args):
            return [r[-1] for r in c.execute('EXPLAIN QUERY PLAN '+q,args)]
        cur=key(m)
        original=plan(old,(cur,8)); progress=[0]
        def count(): progress[0]+=1; return 0
        c.set_progress_handler(count,1000)
        expected=list(c.execute(old,(cur,8)))
        c.set_progress_handler(None,0)
        verify([x[0] for x in expected]==[key(i) for i in range(m+1,m+9)],'old result')
        c.execute(newindex)
        def walk(after):
            # inspect a finite page BEFORE filtering. Advance through existing events and wrap separately.
            rows=list(c.execute(bounded,(after,8)))
            return [x for x in rows if c.execute(probe,(x[0],)).fetchone()[0]],rows[-1][0] if rows else ''
        same,last=walk(cur); first,mark=walk(''); done,end=walk(key(n))
        verify(same==expected and last==key(m+8) and not first and mark==key(8) and not done and end=='','bounded scan')
        return {'synthetic_r26_rows':n,'synthetic_typed_draw_events':m,
                'original_plan':original,'original_sqlite_steps_floor_1000':progress[0]*1000,
                'new_page_plan':plan(bounded,(cur,8)),'new_probe_plan':plan(probe,(key(1),)),
                'same_first_8_on_fixture':True,'all_delivered_page_advanced':True,'end_of_pass_wrap_recorded':True}
    finally:c.close()

def snapshot(src):
    exp=src['ReportExportServiceCP4'].split('boolean snapshotValid=validSnapshot',1)[1];closure=src['ReportAttachmentClosureCP12']
    verify('if(!snapshotValid)' in exp and exp.index('active.copyPinnedSnapshot(')<exp.index('journal.transition(job,ReportJobJournalCP12.Stage.SNAPSHOT_DURABLE')<exp.index('ReportAttachmentClosureCP12.capture('),'snapshot order')
    verify('final long[] interval = {-1,-1}' in src['ReportNativeCP4'] and 'before == null || after == null) return null' in closure and 'UNKNOWN_INDEPENDENT_OWNER_OR_PIN' in closure,'anchor')
    report=sql(closure,'SELECT archive_id,archive_hash,relative_path FROM research_evidence_archive_v2 WHERE archive_id>?')
    expiry=sql(src['DataRetentionGovernorR900'],'SELECT a.archive_id,a.archive_hash FROM research_evidence_archive_v2 a WHERE (a.state=')
    c=sqlite3.connect(':memory:')
    try:
        c.executescript("""CREATE TABLE research_evidence_archive_v2(archive_id TEXT PRIMARY KEY, archive_hash TEXT,relative_path TEXT,state TEXT,expires_at INTEGER);
        CREATE TABLE research_evidence_locator_v2(archive_id TEXT);
        CREATE TABLE research_task_input_binding_v2(archive_id TEXT);
        CREATE TABLE app_state(state_key TEXT,state_value TEXT);
        CREATE TABLE open_report_input(archive_id TEXT,archive_hash TEXT);
        INSERT INTO research_evidence_archive_v2 VALUES('a','first','path1','PRUNED',90),('b','second','path2','PRUNED',95);""")
        a=c.execute(report,('',)).fetchone()
        original=c.execute(expiry,(100,)).fetchone()
        c.execute('INSERT INTO open_report_input VALUES(?,?)',a[:2])
        guarded=expiry.replace(' WHERE (a.state=', ' WHERE NOT EXISTS(SELECT 1 FROM open_report_input x WHERE x.archive_id=a.archive_id AND x.archive_hash=a.archive_hash) AND ((a.state=',1).replace(' ORDER BY CASE',') ORDER BY CASE',1)
        protected=c.execute(guarded,(100,)).fetchone()
        c.execute('DELETE FROM open_report_input')
        closed=c.execute(guarded,(100,)).fetchone()
        verify(a[:2]==original==closed and protected[0]=='b','archive pin test')
        return {'model':'two eligible PRUNED objects, no other refs, lease released before attachment closure',
                'raw_snapshot_requires':a[0],'expiry_selects_after_stop':original[0],
                'with_one_durable_reference':protected[0],'after_verified_release':closed[0],
                'new_process_without_pin_before_or_after':'UNKNOWN_INDEPENDENT_OWNER_OR_PIN'}
    finally:c.close()

def rank(src):
    build=src['strategyv2/ChartCacheR27']; ddl=src['strategyv2/SchemaR27']
    select=sql(build,'SELECT f.position,f.probabilities,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10 FROM r27_live_frozen')
    lookup=sql(src['strategyv2/ReportDataR27'],"SELECT key,payload_json,updated_at FROM r27_chart_cache WHERE panel_id='report' AND key='ranking'")
    verify("JsonR27.write(ranking(db)), now); } catch (RuntimeException e) { }" in build,'ranking failure')
    c=sqlite3.connect(':memory:')
    try:
        c.execute(sql(ddl,'CREATE TABLE IF NOT EXISTS r27_live_frozen('))
        c.execute(sql(ddl,'CREATE TABLE IF NOT EXISTS r27_chart_cache('))
        c.executescript("""CREATE TABLE draws(issue TEXT PRIMARY KEY,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10);
        CREATE TABLE facts(policy_hash TEXT,target_ordinal INTEGER,actual INTEGER,settled_at INTEGER,PRIMARY KEY(policy_hash,target_ordinal));
        INSERT INTO r27_chart_cache VALUES('report','ranking','old',1);""")
        for i in [1,2]:
            c.execute("INSERT INTO r27_live_frozen VALUES('p',?,?,1,X'00',1,2,3,1,'FROZEN',5,6,?,?)",(i,str(i),1 if i==1 else -1,9 if i==1 else 0))
            c.execute("INSERT INTO draws VALUES(?,0,1,2,3,4,5,6,7,8,9,10)",(str(i),))
        c.execute("INSERT INTO facts VALUES('p',1,1,9)")
        q="SELECT f.target_ordinal FROM r27_live_frozen f JOIN facts l USING(policy_hash,target_ordinal) WHERE f.status='FROZEN' AND f.hit IN (0,1) AND f.settled_at=l.settled_at AND l.settled_at>0 AND f.policy_hash='p'"
        def state():
            return [len(list(c.execute(select,('p',)))),len(list(c.execute(q)))]
        before=state()
        c.execute("DELETE FROM draws WHERE issue='1'"); after=state()
        c.execute('DELETE FROM draws'); archive=state()
        c.execute('DROP TABLE draws')
        try: c.execute(select,('p',)); raise ValueError('expected a failed chart query')
        except sqlite3.OperationalError: pass
        stale=c.execute(lookup).fetchone()
        verify((before,after,archive,stale)==([2,1],[1,1],[0,1],('ranking','old',1)),'rank fixture')
        return {'scope':'selection SQL only, no probability decoding. Counts [old, model with settled facts].',
                'before':before,'only_unsettled_in_hot_table':after,'after_both_evicted':archive,'cache_if_write_skipped':stale[1]}
    finally:c.close()

def main():
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--source',type=Path,required=True);ap.add_argument('--field',type=Path,required=True)
    args=ap.parse_args()
    paths={k:args.source/J/(k+'.java') for k in CODE}
    src={k:f.read_text(encoding='utf-8') for k,f in paths.items()}
    evidence, counts=field_data(args.field)
    output={'scope':'294 extracted evidence, 296 source, isolated SQLite fixtures','source_sha256':{k:sha(f.read_bytes()) for k,f in paths.items()},
            'field':evidence,'RS01':alias(src),'RS02':bridge(src,counts),'RS03':snapshot(src),'RS04':rank(src)}
    print(json.dumps(output,ensure_ascii=False,sort_keys=True,indent=2))
if __name__=='__main__':main()
