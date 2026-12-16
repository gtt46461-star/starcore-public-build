"""Read the host replay of two isolated Android test methods. No signed roles or field trace."""
import argparse
import re
import sys
from pathlib import Path

if __package__ and '.' in __package__:
    from ..capture24 import canon,load,measurements,sha
else:
    sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
    from capture24 import canon,load,measurements,sha

ROLES=('producer','consumer')
TOKENS={'A06':('R24_FAILURE_POLICY','R24_FAILURE_CALLER'),
        'A17':('R24_PAGE_RETURN','R24_PAGE_REOPEN')}

def need(condition,msg):
    if not condition:
        raise ValueError(msg)

def register(works,source,fixture):
    need(re.fullmatch('[a-f0-9]{40}',source),'source')
    recipe=sha(Path(__file__).read_bytes())
    raw=sha(fixture.read_bytes())
    cells={}
    for card,wave,n in [('A06','W02',40),('A17','W06',45)]:
        work=works[card]
        spec=work['revision23'][card]
        need(work['wave']==wave and len(spec['ids'])==n
             and set(spec['ids'])==set(spec['pinned']) and len(spec['pinned'])==n,'scope')
        cells[card]={k:dict(sourceVersion=source,fixtureSha256=raw,rules=recipe,
            contract=sha(canon(spec)),fault=k,seed=61 if card=='A17' else 'NO_RANDOM_INPUT',
            partition='NUMERICAL_CHECKPOINT' if card=='A17' else 'DEPENDENCY_CLASSIFICATION')
            for k in spec['ids']}
    return cells

def reference(card,key,work):
    decision=work['revision23'][card]['pinned'][key]
    if card=='A06':
        _,inner=key.split('|')
        return dict(classification=decision,details=dict(depth=1 if inner=='NONE' else 2,
                    emptyJavaReason=int(inner in ('BUG','INTEGRITY')),inner=inner))
    state='YIELDED' if decision in ('RESUME_PINNED_ONCE','ACK_ONLY') else 'WAIT_INPUT'
    return dict(resolution=decision,details=dict(task=state,newSteps=int(decision=='RESUME_PINNED_ONCE')))

def read_cells(card,lines,prefix):
    out={}
    for line in lines:
        if not line.startswith(prefix+' '):
            continue
        fields=line[len(prefix)+1:].split('|')
        if card=='A06':
            outer,inner,reason,depth=fields
            key=outer+'|'+inner
            need(depth in ('1','2') and (reason!='' or inner in ('BUG','INTEGRITY')),'empty reason')
            result=dict(classification=reason or 'HARD_FAILURE',
                        details=dict(depth=int(depth),emptyJavaReason=int(reason==''),inner=inner))
        else:
            declared,external,business,decision,step,status=fields
            key='|'.join((declared,external,business))
            need(step in ('0','1'),'step')
            result=dict(resolution=decision,details=dict(task=status,newSteps=int(step)))
        need(key not in out,'duplicate')
        out[key]=(result,sha(line.encode()))
    return out

def verify(works,plan,log):
    lines=log.decode().splitlines()
    marker='r952.TrainingPagesR24AndroidTest hostCases=2 hostFailed=0 skipped=0 assumptions=0'
    need(lines.count(marker)==1,'host execution')
    result=dict(scope='ENGINEERING_ONLY_HOST_SQLITE_ANDROID_METHODS',officialCapture=False,
                plan=sha(canon(plan)),log=sha(log),cards={})
    for card,pair in TOKENS.items():
        work=works[card]
        rows={}
        for role,prefix in zip(ROLES,pair):
            inputs=plan[card]
            data=read_cells(card,lines,prefix)
            need(inputs.keys()==data.keys(),'missing or extra cells')
            block=measurements(work,card,role,((key,inputs[key],data[key][0],reference(card,key,work))
                                               for key in data))
            count,bad,proof=block['capture']
            need(count['actual']==len(data) and bad['actual']==0 and proof['actual']==proof['expected'],
                 'execution and reference differ')
            rows[role]=dict(projection=block,lineDigests={k:d for k,(_,d) in data.items()})
        need(rows['producer']['projection']['capture']==rows['consumer']['projection']['capture'],
             'role mismatch')
        result['cards'][card]=rows
    return result

def negative(works,plan,log):
    faults=[]
    for card,pair in TOKENS.items():
        for token in pair:
            lines=log.decode().splitlines()
            i=next(i for i,x in enumerate(lines) if x.startswith(token+' '))
            changed=lines[i].rsplit('|',1)[0]+'|'+('1' if lines[i].endswith('|2') else '2'
                if card=='A06' else 'WRONG')
            for defect,bad in [('missing',[]),('duplicate',[lines[i],lines[i]]),('changed',[changed])]:
                try:
                    verify(works,plan,'\n'.join(lines[:i]+bad+lines[i+1:]).encode())
                except ValueError:
                    faults.append(token+'-'+defect)
                else:
                    raise ValueError('undetected '+defect)
    return faults

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for key in ('worklists','fixture','plan'):
        p.add_argument(key,type=Path)
    p.add_argument('--source',required=True)
    p.add_argument('--log',type=Path)
    p.add_argument('--out',type=Path)
    a=p.parse_args()
    works={k:load((a.worklists/(w+'.json')).read_bytes()) for k,w in [('A06','W02'),('A17','W06')]}
    plan=register(works,a.source,a.fixture)
    if a.log is None:
        need(a.out is None,'register only')
        with a.plan.open('xb') as f:
            f.write(canon(plan))
        print('R24_RECEIPTS_REGISTERED',sha(canon(plan)))
        return
    need(a.plan.read_bytes()==canon(plan),'changed registration')
    log=a.log.read_bytes()
    result=verify(works,plan,log)
    result['negative']=negative(works,plan,log)
    with a.out.open('xb') as f:
        f.write(canon(result))
    print('R24_RECEIPTS_HOST_ONLY',a.source,len(result['negative']),
          {k:len(v['consumer']['lineDigests']) for k,v in result['cards'].items()})

if __name__=='__main__':
    main()
