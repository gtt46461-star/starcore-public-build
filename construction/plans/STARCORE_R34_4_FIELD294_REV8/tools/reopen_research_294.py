#!/usr/bin/env python3
"""Reopen field-ledger divisions and replay the fixed R04 source-set formula in a retrospective audit window."""
import argparse
from collections import Counter
from contextlib import ExitStack
from hashlib import sha256
import io
import json
from pathlib import Path
import zipfile

RAW={'R30_REPORT.json','DIAGNOSTIC_SCOPE.json','R31_SEMANTIC_RECEIPT.json'}
def read(path):
    with ExitStack() as stack:
        book=stack.enter_context(zipfile.ZipFile(path))
        inner=[n for n in book.namelist() if n.rsplit('/',1)[-1]=='STARCORE_FULL_REPORT.zip']
        if inner:
            if len(inner)!=1: raise ValueError('multiple diagnostic volumes')
            book=stack.enter_context(zipfile.ZipFile(io.BytesIO(book.read(inner[0]))))
        manifest={r['name']:r for r in map(json.loads,book.read('ARCHIVE_MANIFEST.jsonl').splitlines()) if r.get('kind')=='member'}
        out={}
        for name in sorted(RAW):
            body=book.read(name)
            if sha256(body).hexdigest()!=manifest[name]['raw_sha256']: raise ValueError(name+' hash')
            out[name]=json.loads(body)
        return out

def dist(values):
    return dict(sorted(Counter(values).items()))

def top3(count):
    return set(sorted(range(1,11),key=lambda x:(-count.get(x,0),x))[:3])

def fixed_r04(draws):
    # Same-day continuous windows only. Strict conservative availability based on recorded first_seen_at.
    days={}
    for r in draws:
        if r['dirty']!='0':continue
        numbers=[int(r['n'+str(i)]) for i in range(1,11)]
        if sorted(numbers)!=list(range(1,11)):continue
        issue=r['issue']
        days.setdefault(issue[:8],{})[int(issue[8:])]=(numbers,int(r['open_time']),int(r.get('first_seen_at') or 0))
    continuous=0
    visible=0
    results=[dict(position=i+1,opportunities=0,fullIntersection=0,intersectionHits=0,singleSetHits=0) for i in range(10)]
    hist=Counter()
    for day,rows in sorted(days.items()):
        for t,(observed,open_ms,_) in sorted(rows.items()):
            if any(i not in rows for i in range(t-128,t)):continue
            past=[rows[i] for i in range(t-128,t)]
            continuous+=1
            if open_ms<=0 or any(seen<=0 or seen>open_ms-5000 for _,_,seen in past):continue
            visible+=1
            all_ct=[Counter(a[0][k] for a in past) for k in range(10)]
            for k,entry in enumerate(results):
                a=top3(Counter(v[0][k] for v in past[-32:]))
                b=top3(all_ct[(k-1)%10]+all_ct[(k+1)%10])
                intersection=a&b
                hist[len(intersection)]+=1
                entry['opportunities']+=1
                entry['singleSetHits']+=int(observed[k] in a)
                if len(intersection)==3:
                    entry['fullIntersection']+=1
                    entry['intersectionHits']+=int(observed[k] in intersection)
    return dict(scope='RETROSPECTIVE_INPUT_FEASIBILITY_ONLY',dateBoundary='same-day continuous 128; first_seen_at <= target historical open_time minus 5000ms',
                retainedRows=len(draws),continuousSameDayTargets=continuous,visibleTargets=visible,
                positions=results,intersectionSizeCounts={str(n):hist[n] for n in range(4)})

def audit(path):
    docs=read(path);report=docs['R30_REPORT.json'];diag=docs['DIAGNOSTIC_SCOPE.json']
    rows={x['table']:x['rows'] for x in diag['recentEvidence']}
    tables={x['table']:x['rows'] for x in diag['tables']}
    charts={}
    for r in report['objectIndex']['researchCharts']['objects']:
        ref=r.get('runtimeReference') or {}
        charts[r['id']]={'title':r['title'],'viewFrameRef':bool(ref.get('frame_id')),'frameHash':ref.get('payload_hash'),
            'currentProduced':r['currentSourceProducedFrames'],'bornConsumption':r['actualSourceConsumptionReceipts'],
            'otherConsumption':r['actualSourceNonBornActionReceipts'],'actionApplicable':r['lifecycleR31']['consumed']!='NOT_APPLICABLE',
            'inputAvailable':r['inputAvailable'],'effective':r['effective']}
    frozen=rows['r952_candidate_predraw']; draws={r['issue']:r for r in rows['draws']}; settled=[r for r in frozen if r['settled']=='1']
    counts=Counter()
    for r in settled:
        original='|'.join(['R958_LABEL']+[str(r[k]) for k in ('target_issue','candidate_id','prediction_mask','position','actual_number','settlement_hash','snapshot_hash')])
        counts['labelHashMatches']+=int(sha256(original.encode()).hexdigest()==r['label_hash'])
        bit=int(r['prediction_mask']) & (1<<(int(r['actual_number'])-1))
        counts['hitBitMatches']+=int(int(bool(bit))==int(r['hit']))
        d=draws.get(r['target_issue'])
        if d:
            counts['joinedSettledDraw']+=1
            counts['joinedNumberMatches']+=int(int(d['n'+r['position']])==int(r['actual_number']))
            counts['joinedPredrawTimestamp']+=int(0<int(r['captured_at'])<int(d['open_time']))
    names='r30r1_analysis_run r30r1_chart_cache r30r1_research_measure r30r1_consume r30r1_proposal r27_policy r27_lineage r27_expert_proposal r30_frozen_confirm r33_research_applied'.split()
    return {'source':diag['sourceCommit'],'charts':charts,'wholeTableCounts':{n:tables[n] for n in names},
            'candidateRows':{'rows':len(frozen),'settled':len(settled),'distinctCandidates':len({r['candidate_id'] for r in frozen}),
            'roles':dist(r['evidence_role'] for r in frozen),'hits':sum(int(r['hit']) for r in settled),'proofErrors':dist(r['proof_error'] for r in frozen),**counts},
            'r04':fixed_r04(rows['draws'])}

if __name__=='__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('report',type=Path)
    result=audit(cli.parse_args().report)
    print(json.dumps(result,ensure_ascii=False,indent=2))
