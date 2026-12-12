"""Three unrelated identifiers. Verify per-target identities before counting any feedback."""
from common import *
import collections,zipfile,io,re,csv
def h(x):return field.sha(x.encode())
def full_archive(report):
    b=report.read_bytes()
    need(field.sha(b)==field.REPORT,'report digest')
    with zipfile.ZipFile(io.BytesIO(b)) as z:
        n,=[x for x in z.namelist() if x.endswith('/STARCORE_FULL_REPORT.zip')]
        return z.read(n)
def run(src,report):
    with zipfile.ZipFile(io.BytesIO(full_archive(report))) as z:
        m=json.loads(z.read('STRATEGY_MATRICES.json'));j=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
    ev=field.index(j['recentEvidence'],'table')
    sizes={x['table']:int(x['rows']) for x in j['tables']}
    def rows(t):
        a=ev[t];need(a['complete'] and len(a['rows'])==sizes[t]==a['totalRows'],t)
        return a['rows']
    inventory=m['matrixInventoryR34'];reg=field.index(inventory['rows'],'id')
    expected={x['key'].split('/')[-1]for x in csv.DictReader((R.with_name(R.name[:-2]+'16')/'audit/objects16.tsv').open(),delimiter='\t')if x['key'].startswith('OBJECT/matrices/')}
    need(expected==set(reg) and len(expected)==20,'registry')
    registry={k:{f:r.get(f) for f in ['namespace','dependency','sourceTable','producerClass','producerMethod','typedConsumers','algorithmConsumer','inputAvailable','runtimeSnapshotStatus','notProducedReason','produced','consumed','qualityStatus']} for k,r in reg.items()}
    spec=field.index(rows('research_matrix_spec_cp12'),'matrix_id')
    cp=field.index(rows('research_matrix_checkpoint_v2'),'matrix_id')
    exp=rows('research_matrix_terminal_cp12')
    raw=(src/J/'r952/MatrixProjectionCP12.java').read_text()
    kinds=[x.strip() for x in raw.split('public enum Type {')[1].split('}')[0].split(',')]
    router=(src/J/'r952/MatrixSourceRouterCP12.java').read_text()
    route={'FailureMatrix':'enqueueFailureCP12','FreezeMatrix':'enqueueFreezeCP12'}
    for line in router.splitlines():
        if 'case ' in line and 'input=prepare' in line:
            for t in re.findall('case ([a-zA-Z]+Matrix):',line):route[t]=line.split('input=')[1].split('(')[0]
    need(len(kinds)==20 and set(route)==set(kinds) and all(x+'(' in router for x in route.values()),'cp12 route')
    for key,row in spec.items():
        need(row['matrix_type']in route and h('MATRIX_CP4|'+'|'.join(row[f]for f in ['matrix_type','partition_key','window_size','spec_manifest_hash']))==key,'spec hash')
    for key,a in cp.items():
        b=spec[key]
        need(a['feature_manifest_hash']==b['spec_manifest_hash'] and all(a[f]==b[f]for f in ('matrix_type','window_size','partition_key','schema_hash')),'checkpoint identity')
    cat={}
    for k in kinds:
        keys={key for key,r in spec.items()if r['matrix_type']==k}
        cat[k]=dict(sourceMethod=route[k],specs=len(keys),checkpoints=len(keys&set(cp)),terminalEvents=sum(x['matrix_id']in keys for x in exp),
                    affectedTerminalSpecs=len(keys&{x['matrix_id']for x in exp}))
    need(sum(x['terminalEvents']for x in cat.values())==len(exp),'orphan terminal')
    snaps=field.index(rows('r952_matrix_snapshot'),'target_issue');feedback=field.index(rows('r952_matrix_feedback'),'target_issue')
    st=field.index(rows('v57_settlement_task_r36'),'target_issue');draw=field.index(rows('draws'),'issue')
    need(set(feedback)<=set(snaps),'feedback orphan')
    coverage=collections.Counter()
    for issue,s in snaps.items():
        need(s['state']=='PREDRAW_FROZEN'and h('MATRIX1|'+'|'.join([issue,s['feature_hash'],s['payload_hash']]))==s['snapshot_hash'],'snapshot identity')
        z=st[issue];need(z['status']=='COMPLETED','no settlement')
        a=feedback.get(issue);coverage['snapshotAndSettlement']+=1
        if not a:
            coverage['missingFeedback']+=1
            if issue not in draw:coverage['missingWithoutHotDraw']+=1
            else:coverage['missingWithHotDrawLeadMs']+=int(draw[issue]['open_time'])-int(s['created_at'])
            continue
        need(a['snapshot_hash']==s['snapshot_hash']and a['frozen_at']==s['created_at'] and z['settlement_hash']==a['settlement_hash'] and z['completed_at']==a['completed_at'],'join')
        need(field.issue(a['effective_from_issue'])==field.issue(issue)+1 and sorted(map(int,a['actual_numbers'].split(',')))==list(range(1,11)),'valid label')
        need(h('R958_MATRIX_LABEL|'+'|'.join([issue,a['actual_numbers'],a['settlement_hash']]))==a['label_hash'],'label hash')
        need(h('R958_MATRIX_FEEDBACK_V2|'+'|'.join([a['snapshot_hash'],a['label_hash'],a['effective_from_issue']]))==a['feedback_hash'],'feedback hash')
        coverage['joinedFeedbackHash']+=1
        if issue not in draw:
            coverage['feedbackWithoutHotDraw']+=1;continue
        d=draw[issue]
        need(','.join(d['n'+str(i)]for i in range(1,11))==a['actual_numbers'] and int(a['frozen_at'])<int(d['open_time'])<=int(a['completed_at']),'hot draw')
        coverage['feedbackWithHotDrawAndTime']+=1
    return dict(registry=registry,cp12=cat,cp12TerminalReasons=field.counts(exp,'reason'),cp12InputCountOnly=sizes['research_matrix_input_cp12'],
                r952=dict(coverage),nativeSnapshotStates=field.counts(m['r930TypedSnapshotsR34'],'state'))
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1]),P(sys.argv[2])),sort_keys=True,indent=2,ensure_ascii=False))
