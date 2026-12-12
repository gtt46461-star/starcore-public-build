"""Read the exact 294 export privately. Persist only aggregate counts and fingerprints."""
import json,hashlib,collections,datetime,zipfile,io
from pathlib import Path
D=Path(__file__).resolve().parent
REPORT='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264'
def need(x,why):
    if not x: raise ValueError(why)
def sha(x):return hashlib.sha256(x).hexdigest()
def raw(path):
    data=path.read_bytes()
    need(sha(data)==REPORT,'294 outer archive')
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        files=[n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
        need(len(files)==1,'report identity')
        with zipfile.ZipFile(io.BytesIO(z.read(files[0]))) as r:
            return json.loads(r.read('DIAGNOSTIC_SCOPE.json'))
def index(rows,key):
    m={r[key]:r for r in rows}
    need(len(m)==len(rows) and None not in m,'duplicate key '+key);return m
def counts(rows,k):return dict(collections.Counter(str(v[k]) for v in rows))
def issue(k):
    v=int(k[8:]);need(len(k)==12 and 1<=v<=1440,'issue number')
    return (datetime.date.fromisoformat(k[:8])-datetime.date(2020,1,1)).days*1440+v
def timeline(draws):
    keys=sorted(index(draws,'issue'))
    bykey=index(draws,'issue'); rows=[]; prior=0; dropped=collections.Counter()
    offset=None; tail=0
    for key in keys:
        d=bykey[key]; order=issue(key); t=int(d['open_time']); f=int(d['first_seen_at'])
        nums=[int(d['n'+str(i)]) for i in range(1,11)]
        if offset is None:offset=t-60000*order
        need(t-60000*order==offset and f>=t and d['dirty']=='0' and sorted(nums)==list(range(1,11)),'calendar')
        tail=tail+1 if rows and order-rows[-1][1]==1 else 0
        allowed=False
        if tail<128:dropped['short']+=1
        elif max(x[3] for x in rows[-128:])>=t-5000:dropped['lateFeatures']+=1
        elif prior>=t-5000:dropped['lateLabel']+=1
        else:prior=f;allowed=True
        rows.append((key,order,t,f,int(allowed),*nums))
    return rows,dict(dropped),tail
def audit(j):
    rr=index(j['recentEvidence'],'table')
    sizes={x['table']:int(x['rows'])for x in j['tables']}
    def get(k):
        a=rr[k];need(a['complete'] and len(a['rows'])==sizes[k]==a['totalRows'],k+' incomplete')
        return a['rows']
    actions=get('research_action_v2'); byaction=index(actions,'action_id')
    creation=get('research_family_creation_cp12');protos=get('research_training_protocol_v2')
    bycandidate=index(protos,'candidate_id')
    tasks=[a for a in get('v57_research_task_r967') if a['kind']=='TRAIN_CANDIDATE']
    task=index(tasks,'task_id'); recovered=index(get('research_training_recovery_r343'),'failed_task_id')
    failures=index([a for a in tasks if a['status']=='FAILED_TERMINAL'],'candidate_id')
    prefix=index(get('research_training_feature_cursor_cp12'),'task_id')
    need(set(failures)==set(bycandidate) and set(byaction)==set(index(creation,'action_id')),'unmatched action')
    chain={}; seen=set()
    for row in creation:
        a=byaction[row['action_id']]; c=row['candidate_id']
        graph=json.loads(row['ast'].removeprefix('AST3:'))
        need(graph['family']==row['family'] and graph['modelKind']=='FIXED_GRAPH','graph')
        rec=chain[row['family']]=dict(creation=row['state'],action=a['state'],position=graph['position'],kind=graph['modelKind'])
        if c not in bycandidate:
            need(row['state']==a['state']=='PROPOSED' and a['child_id'] is None,'proposal');continue
        p=bycandidate[c]; x=failures[c]; tid=x['task_id'];seen.add(tid)
        need(x['authority_ref']==a['action_id'] and a['child_id']==c and p['ast_hash']==row['ast_hash'] and p['input_hash']==x['input_hash'] and p['protocol_hash']==x['stream_seq'],'protocol link')
        need(x['last_error']=='WriteRejectedR31:F01_WRITE_FAILED|operation=CP12_TRAIN_FEATURE_PAGE|category=DEPENDENCY|phase=ADMISSION|commitOutcome=ROLLED_BACK|cause=IllegalStateException:R31_WRITER_HOLD_FAULT_BACKLOG_PENDING_DURABLE_DRAIN','failure')
        rec['originalPrefix']=None
        if tid in prefix:
            v=prefix[tid];need(v['protocol_hash']==p['protocol_hash'] and v['input_hash']==x['input_hash'] and x['cursor']=='FEATURES|'+v['next_index']+'|'+v['prefix_hash'],'prefix')
            rec['originalPrefix']=int(v['next_index'])
        rec['continuation']=None
        if tid in recovered:
            e=recovered[tid]; y=task[e['successor_task_id']];seen.add(y['task_id'])
            need(all(x[k]==y[k] for k in ['candidate_id','input_hash','stream_seq','authority_ref']) and e['candidate_id']==c and e['protocol_hash']==p['protocol_hash'] and e['action_id']==a['action_id'] and e['input_hash']==p['input_hash'] and a['state']=='WAIT_FUTURE','recovery')
            rec['continuation']=dict(status=y['status'],attempts=int(y['attempt_count']),reason=y['last_error'])
    need(len(chain)==len(creation) and seen==set(task),'orphan')
    cursors=get('research_family_cursor_cp12'); cp=get('research_molecule_import_checkpoint_cp12')[0]
    waits=[x for x in cursors if x['last_reason']=='WAIT_MOLECULE_CATALOG_VERIFICATION']
    mats=index(get('research_matrix_spec_cp12'),'matrix_id'); heads=index(get('research_matrix_checkpoint_v2'),'matrix_id')
    need(all(k in mats and all(mats[k][f]==x[f] for f in ['matrix_type','partition_key','window_size'])for k,x in heads.items()),'matrix binding')
    mcounts={kind:[n,sum(x['matrix_type']==kind for x in heads.values())]for kind,n in counts(mats.values(),'matrix_type').items()}
    take='research_matrix_regime5_cp12 research_matrix_terminal_cp12 research_molecule_seed_v2 research_training_feature_row_cp11 research_development_receipt_v2 research_rolling_event_r343 research_rolling_version_r343 research_rolling_offer_r343 research_rolling_frozen_publication_r343 r30r1_analysis_run r30r1_research_measure r30r1_chart_cache r30r1_consume r30r1_proposal r33_research_applied r30_atomnet_sample r31_atomnet_publication r34_atomnet_optimizer_step r30_atomnet_forecast r27_lineage r27_policy r27_live_frozen r31_improvement_registration r31_improvement_claim research_consumer_choice_r932 research_certificate_r929 r27_certificate su1_certificate su2_certificate'.split()
    rows,dropped,tail=timeline(get('draws'))
    stats=dict(source=j['sourceCommit'],actionType=counts(actions,'action_type'),operator=counts(actions,'operator'),
       chain=chain,registeredModelKinds=counts(protos,'model_kind'),statuses=counts(tasks,'status'),matrixSpecAndCheckpoint=mcounts,
       cursorRowSum=sum(int(x['next_index']) for x in prefix.values()),cursorRows=len(prefix),atomCatalogRows=sizes['research_atom_spec_v2'],
       atomSpecsExported=rr['research_atom_spec_v2']['exportedRows'],molecule=dict(scanned=int(cp['scan_row']),materialized=int(cp['material_row']),state=cp['state'],olderWaits=sorted(x['family'] for x in waits if int(x['updated_at'])<int(cp['updated_at']))),
       inventory={k:sizes[k] for k in take},calendar=dict(total=len(rows),eligible=sum(x[4] for x in rows),excluded=dropped,tail=tail+1))
    return stats,rows
def serialize(rows):return ''.join(' '.join(map(str,row))+'\n' for row in rows)
if __name__=='__main__':
    import sys
    x,y=audit(raw(Path(sys.argv[1])))
    print(json.dumps(x,ensure_ascii=False,indent=2,sort_keys=True))
