"""Recompute the two data paths from 294. No device data is copied into the output."""
from pathlib import Path
from hashlib import sha256
import argparse, json, collections, sqlite3, re, sys

def h(*a):return sha256('|'.join(map(str,a)).encode()).hexdigest()
def must(ok,msg):
    if not ok:raise ValueError(msg)

def audit(field,src):
    data = json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())
    rows={x['table']:x['rows'] for x in data['recentEvidence']}
    def index(tab,key='target_issue',where=lambda x:True):
        found=[x for x in rows[tab] if where(x)]
        ans={x[key]:x for x in found}
        must(len(ans)==len(found),tab+' expected unique key on this sample')
        return ans
    pred=index('r952_candidate_predraw')
    ms=index('r952_matrix_snapshot')
    mf=index('r952_matrix_feedback')
    out=index('r952_research_outbox')
    art=index('r952_artifact','delivery_hash')
    post=index('v57_research_task_r967','authority_ref',lambda x:x['kind']=='POST_TRAIN')
    roll=index('research_rolling_event_r343')
    st=index('v57_settlement_task_r36')
    counts=collections.Counter()
    for i,p in pred.items():
        m=ms[i]
        must(p['evidence_role']=='TRAIN_STREAM_V2' and p['snapshot_hash']==m['payload_hash'] and m['snapshot_hash']==h('MATRIX1',i,m['feature_hash'],m['payload_hash']),'snapshot')
        must(p['input_hash']==h('R958_INPUT',p['frozen_features'],p['snapshot_hash']),'features')
        if p['settled']!='1':
            counts['proofRejected' if p['proof_error'] else 'unresolved']+=1
            continue
        f,o,t=mf[i],out[i],st[i]
        sh=p['settlement_hash']; nums=list(map(int,f['actual_numbers'].split(',')))
        must(t['status']=='COMPLETED' and sh==f['settlement_hash']==o['settlement_hash']==t['settlement_hash'] and t['completed_at']==f['completed_at'],'settlement')
        must(sorted(nums)==list(range(1,11)) and m['snapshot_hash']==f['snapshot_hash'] and f['frozen_at']==m['created_at'],'truth')
        eff=f['effective_from_issue']
        must(eff>i and f['label_hash']==h('R958_MATRIX_LABEL',i,f['actual_numbers'],sh) and f['feedback_hash']==h('R958_MATRIX_FEEDBACK_V2',m['snapshot_hash'],f['label_hash'],eff),'matrix')
        a=int(p['actual_number']);mask=int(p['prediction_mask']);pos=int(p['position']);c=p['candidate_id']
        must(1<=pos<=10 and a==nums[pos-1] and 0<mask<1024 and mask.bit_count()==3 and int(p['hit'])==((mask>>(a-1))&1),'K3')
        lab=h('R958_LABEL',i,c,mask,pos,a,sh,p['snapshot_hash'])
        must(o['label_hash']==p['label_hash']==lab and o['model_input_hash']==p['input_hash'] and c==o['candidate_id'],'label')
        dh=h('TRAIN',i,c,sh,lab)
        must(dh==o['delivery_hash'],'delivery')
        counts['matchingLabels']+=1
        counts['sameHashAcrossDifferentLabelDomains']+=int(f['label_hash']==lab)
        counts['trainingHits']+=int(p['hit'])
        if o['state']=='COMPLETED':
            q,z=post[dh],art[dh]
            must(q['status']=='COMPLETED' and q['candidate_id']==c==z['candidate_id'] and q['target_issue']==i==z['target_issue'],'post identity')
            must(q['input_hash']==h('R967_POST_ONLINE',dh,lab,sh,p['input_hash']),'post input')
            counts['completedArtifactPost']+=1
            counts['resultHashReopened']+=int(q['result_hash']==h('R971_POST_RESULT_V2',h('label='+lab,'settlement='+sh,'hit='+p['hit']),'EVOLUTION_COALESCED_BY_DIRECTOR'))
        else:must(o['state']=='DEPENDENCY_RETIRED' and dh not in art and dh not in post,'retired');counts['retired']+=1
    ordered=sorted(art.values(),key=lambda x:int(x['numeric_updates']))
    must([int(x['numeric_updates']) for x in ordered]==list(range(1,45)) and all(a['artifact_hash']==b['parent_hash'] for a,b in zip(ordered,ordered[1:])),'parent order')
    for i,z in roll.items():
        must(st[i]['status']=='COMPLETED' and all(st[i][k]==z[k] for k in ['settlement_hash','draw_hash']),'rolling')
    result=dict(sample='294_RETAINED_ROWS_NOT_DEVICE_RUN',predraw=len(pred),matrixSnapshot=len(ms),outbox=len(out),
        **counts,consecutiveParentEdges=len(ordered)-1,rollingSettlementMatch=len(roll),sameTargetOutboxRolling=len(set(out)&set(roll)),
        rollingVersions=len(rows['research_rolling_version_r343']),lastDeliveryTarget=max(out),firstRollingTarget=min(roll))
    # Execute the original SELECT and exercise a derived hit corruption without altering the sealed file.
    code=(src/'app/src/main/java/com/ethk3/novaonepro/r952/PostSettlementResearchLoopR952.java').read_text()
    sql=re.search(r'rawQuery\("(SELECT o.label_hash,[^"]+)"',code)[1]
    db=sqlite3.connect(':memory:')
    i=min(out);p=pred[i];o=out[i]
    for tab,row in [('r952_research_outbox',o),('r952_candidate_predraw',p)]:
        db.execute('create table '+tab+'('+','.join(k+' '+('INTEGER' if k in ('settled','hit') else 'TEXT') for k in row)+')')
        db.execute('insert into '+tab+' values('+','.join('?'*len(row))+')',list(row.values()))
    def projected():
        lab,sh,inp,hit,role,model=db.execute(sql,(o['delivery_hash'],i,p['candidate_id'])).fetchone()
        # Only hit changes. The external run-input check receives identical arguments.
        must(role==p['evidence_role'] and model==p['model_hash'] and hit in (0,1),'role')
        must(h('R967_POST_ONLINE',o['delivery_hash'],lab,sh,inp)==post[o['delivery_hash']]['input_hash'],'task hash')
        return hit
    before=projected();db.execute('UPDATE r952_candidate_predraw SET hit=1-hit');after=projected()
    expected=(int(p['prediction_mask'])>>(int(p['actual_number'])-1))&1
    must(before==expected and after!=expected,'negative hit')
    result['negativeControl']={'originalQueryReturnsFlippedHit':True,'recomputedHitRejects':True,'scope':'SQLite projection + same stored inputs, no Android mutation'}
    return result
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    for k in ('source','field'):ap.add_argument('--'+k,type=Path,required=True)
    args=ap.parse_args()
    print(json.dumps(audit(args.field,args.source),indent=2,sort_keys=True))
