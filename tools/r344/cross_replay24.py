"""Independent prequential check over the exact private development input files."""
import argparse
import hashlib
import json
import math
import subprocess
from pathlib import Path

from study_rules24 import sources
from restore_inputs24 import require

ROLES=('PRIMARY','DONOR','CHILD','NO_DONOR','NO_PRIMARY','NO_MATRIX','NO_UPDATE')


def digest(s):
    return hashlib.sha256(s.encode()).hexdigest()


def distance(a,b):
    require(len(a)==len(b)>0, 'same live width')
    norm=0.
    for x,y in zip(a,b):
        if x==y:
            continue
        if 'MISSING' in (x,y):
            norm+=1.
        else:
            norm+=(math.atan(float.fromhex(x))-math.atan(float.fromhex(y)))**2
    return norm


def check(row):
    result=json.loads(row['receipt'])
    require(digest(row['receipt'])==row['proof'],'cross digest')
    require(row['end']==row['n']-121 and not result['independent_future'] and
            not result['allows_qualification'] and not result['gain_confirmed'],'training only')
    frames=[json.loads(s) for s in row['frames']]
    require(len(frames)==16 and all(a['issue']<b['issue'] for a,b in zip(frames,frames[1:])),'opportunity order')
    which=int(result['replaced'][1:])
    for f in frames:
        require(f['CHILD'][which]==f['DONOR'][0] and f['CHILD'][1-which]==f['PRIMARY'][1-which],
                'donor and remaining input must both agree')
        f.update(NO_PRIMARY=f['DONOR'],NO_DONOR=[f['PRIMARY'][1-which]],NO_UPDATE=f['CHILD'])
    predictions={}
    for role in ROLES:
        trajectory=[]
        for k,f in enumerate(frames):
            weights=[1.]*10
            for prior in frames[:k] if role!='NO_UPDATE' else ():
                weights[prior['actual']-1]+=math.exp(-4.*distance(prior[role],f[role]))
            trajectory.append([w/sum(weights) for w in weights])
        predictions[role]=trajectory
        ce=-sum(math.log(p[f['actual']-1]) for f,p in zip(frames,trajectory))/16
        hits=sum(f['actual']-1 in sorted(range(10),key=lambda j:-p[j])[:3] for f,p in zip(frames,trajectory))
        require(abs(ce-float.fromhex(result[role]['ce']))<1e-12 and hits==result[role]['hits'],role+' replicated')
    for name,values in predictions.items():
        delta=sum(abs(x-y) for a,b in zip(values,predictions['CHILD']) for x,y in zip(a,b))
        require(abs(delta-float.fromhex(result[name]['distance_to_child']))<1e-11,'ablation '+name)
    return dict(source=row['input'],matrix=row['matrix'],history=result['history'],verdict=result['verdict'],
                matrix_changed=result['matrix_changed'],proof=row['proof'],arms=len(predictions),n=16,
                parent_path=result['PRIMARY']['path'],child_path=result['CHILD']['path'],
                without_primary=result['NO_PRIMARY']['distance_to_child'],without_donor=result['NO_DONOR']['distance_to_child'])


def run(a):
    original,_=sources(a)
    wire=''.join('\t'.join(r)+'\n' for r in original.values())
    answer=subprocess.run(['java','-Xmx1024m','-cp',a.cp,'com.ethk3.novaonepro.r952.CrossReplayR24',str(a.registry)],
                          input=wire,text=True,capture_output=True)
    if answer.returncode:
        raise ValueError(answer.stderr[-1200:])
    rows=[json.loads(s[11:]) for s in answer.stdout.splitlines() if s.startswith('R24_SPLICE ')]
    require(len(rows)==len(original)*2 and {(r['input'],r['matrix']) for r in rows}==
            {(source,matrix) for source in original for matrix in (True,False)},'both probes per original')
    records=[check(r) for r in rows]
    a.out.with_suffix('.private.jsonl').write_text(answer.stdout)
    result=dict(scope='DEVELOPMENT_ONLY_OVERLAPPING_ARCHIVED_INPUTS',originals=len(original),groups=records,
                future=0,certificates=0,settlements=0)
    a.out.write_text(json.dumps(result,indent=2,sort_keys=True)+'\n')
    print('CROSS_REPLAY_ARCHIVAL_ONLY',len(original),len(records),len(ROLES),[r['verdict'] for r in records])


if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ('archives','manifest','cases','registry','out'):
        p.add_argument('--'+k,type=Path,required=True)
    p.add_argument('--cp',required=True)
    run(p.parse_args())
