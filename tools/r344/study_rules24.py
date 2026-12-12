"""Historical, within-calendar interventions. No evaluation or publication authority."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
from restore_inputs24 import read_report, project, require


def sources(a):
    cases=json.loads(a.cases.read_bytes())
    manifest=json.loads(a.manifest.read_bytes())
    originals={}
    for archive in ('173','0a0f','211'):
        group={}
        for row in project(read_report(a.archives,manifest,archive),cases,archive):
            key=row['input']
            current=(key,row['declaration'],row['payload'],row['target'])
            if key in group:
                require(group[key][2]==current[2] and group[key][3]==current[3],'changed input or target')
            else:
                group[key]=current
        require(len(group)==4 and (not originals or originals==group),'source drift')
        originals=group
    return originals,manifest


def run(a):
    original,manifest=sources(a)
    wire=''.join('\t'.join(row)+'\n' for row in original.values())
    answer=subprocess.run(['java','-Xmx1400m','-cp',a.cp,'com.ethk3.novaonepro.r952.StudyRulesR24',str(a.registry)],
                          input=wire.encode(),stdout=subprocess.PIPE,check=True)
    results=[json.loads(v[7:]) for v in answer.stdout.splitlines() if v.startswith(b'STUDY: ')]
    require(len(results)==4*3*22,'unexpected number of trained graphs')
    source_keys=set()
    for row in results:
        require(row['input'] in original,'unverified source')
        if row['state']=='REFUSED':
            require(row['reason']=='TRAIN_ALL_FEATURES_MISSING' and row['gradients']==row['train']==row['valid']==0
                    and 'actions' not in row and 0<=row['index']<1320,'wrong refusal')
        else:
            require(row['state']=='FITTED' and row['train']==1200 and row['valid']==120 and row['restoreMatches'],
                    'unverified intervention')
        source_keys.add((row['input'],row['pair']))
    groups=[]
    for source,pair in sorted(source_keys):
        rows=[r for r in results if (r['input'],r['pair'])==(source,pair)]
        ids={r['design'] for r in rows}
        require(len(rows)==len(ids)==22 and {'LEFT','RIGHT'}<=ids and
                len({r['calendar'] for r in rows})==len({r['initial'] for r in rows})==1,'unpaired comparison')
        left,right=(next(r for r in rows if r['design']==k) for k in ('LEFT','RIGHT'))
        parent={r['actions'] for r in (left,right)}
        children=[r for r in rows if r['design'] not in ('LEFT','RIGHT')]
        require(len({r['structure'] for r in children})==20,'aliased blueprint')
        fitted=[r for r in children if r['state']=='FITTED']
        require(len(fitted)>=3,'too few successful interventions')
        behavioral={r['actions'] for r in fitted if r['distinct']>1}
        groups.append(dict(input=source,pair=pair,calendar=left['calendar'],
                           distinctNonconstant=len(behavioral),newAgainstParents=len(behavioral-parent),
                           refused=20-len(fitted),fitted=len(fitted),constant=sum(r['distinct']==1 for r in fitted)))
        print(source[:10],pair,'nonconstant',len(behavioral),'outside_parent_set',len(behavioral-parent),flush=True)
    require(len(groups)==12,'missing source')
    output=dict(scope='RETROSPECTIVE_SCDEV1_AS_OF_ARCHIVED_REGISTRATION_ONLY',
                roles='DEVELOPMENT_TRAIN_AND_SELECTION_SAME_CUTOFF',independentFuture=None,officialSettlement=None,
                independentLearnersInService=None,phone294Verified=False,qualificationAuthority=False,
                comparableOnlyWithinPairAndInput=True,overlappingCalendars=True,
                archives={k:manifest['archives'][k]['outer'] for k in ('173','0a0f','211')},
                registry=hashlib.sha256(a.registry.read_bytes()).hexdigest(),groups=groups,outputs=results)
    a.out.write_text(json.dumps(output,indent=2,sort_keys=True)+'\n')


if __name__=='__main__':
    p=argparse.ArgumentParser()
    for key in ('archives','manifest','cases','registry','out'):
        p.add_argument('--'+key,type=Path,required=True)
    p.add_argument('--cp',required=True)
    run(p.parse_args())
