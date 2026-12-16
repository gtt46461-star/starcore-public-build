"""Independently check controlled W07 records. Never creates R19 traces or release evidence."""
from pathlib import Path
import argparse, hashlib, json, math, re, statistics, struct

if __package__ and '.' in __package__:
    from ..capture24 import measurements
else:
    import sys
    sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
    from capture24 import measurements

WINDOWS = [8, 32, 128, 512, 2048, 5000]
ROLES = ['producer','consumer']
def require(cond, reason):
    if not cond:
        raise ValueError(reason)

def unique(items):
    result = {}
    for k,v in items:
        require(k not in result, 'duplicate '+k)
        result[k]=v
    return result

def decode(s):
    return json.loads(s, object_pairs_hook=unique)

def encode(o):
    return json.dumps(o,sort_keys=True,allow_nan=False,ensure_ascii=False,separators=(',',':')).encode()

def digest(b):
    return hashlib.sha256(b).hexdigest()

def records(p):
    return [decode(row) for row in p.read_bytes().splitlines()]

def typed(key):
    top, *fields=key.split('|')
    if top in ('self','cross') or top=='reverse' or top in ('root','nested') and '-' not in fields[0]:
        p=int(fields.pop(0))
        a,b=map(int,fields.pop(0).split('-'))
        return top,p,a,b,list(map(int,fields))
    a,b=map(int,fields.pop(0).split('-'))
    return top,1,a,b,list(map(int,fields))

def oracle(card,key):
    """Build outcomes from the registered bounds, never by looking at a returned AST."""
    kind,pos,a,b,params=typed(key)
    if card=='A20':
        h,=params
        require(1<=pos<=10 and h in WINDOWS[:4] and a<b, 'window registration')
        # Absent an existing endpoint, the outer minimum is retained unless
        # the research value lies strictly below it.
        if h not in (a,b):a,b=(h,b) if h<a else (a,h)
        return (b,a) if kind=='reverse' else (a,b)
    if kind=='self':return None
    if kind=='cross':
        h,=params
        if h in (a,b):return None
        # Substitute one matching donor. The first valid ordered replacement wins.
        return (h,b) if h<b else (a,h)
    side,direction=params
    source=WINDOWS.index((a,b)[side])
    for i in [source+direction,source-direction]:
        if 0<=i<len(WINDOWS):
            pair=[a,b]
            pair[side]=WINDOWS[i]
            if pair[0]<pair[1]:return tuple(pair)
    return None

def from_ast(string,key):
    pos=typed(key)[1]
    pattern=r'\(sub \(zscore \(freq (\d+) (\d+)\)\) \(zscore \(freq (\d+) (\d+)\)\)\)'
    if key.startswith('nested|'):
        pattern=r'\(mix 0\.7 '+pattern+r' \(zscore \(gap 1\)\)\)'
    match=re.fullmatch(pattern,string)
    require(match is not None,'noncanonical AST '+key)
    p,x,q,y=map(int,match.groups())
    require(p==pos==q and x!=y,'wrong position/collapsed '+key)
    return x,y

def direction(card,pair,before):
    if pair is None:
        require(card=='A21','missing endpoint')
        return dict(offspring='REJECT',details=dict(children=0))
    a,b=pair
    if card=='A20':
        return dict(direction=(1 if b>a else -1),details=dict(left=a,right=b))
    return dict(offspring='CHANGED',details=dict(left=a,right=b,sameWindow=int(a==b),unchanged=int(before==pair)))

def read_programs(path,add):
    issued=records(path/'issued.jsonl')
    graphs=records(path/'programs.jsonl')
    require(len(issued)==1140==len(graphs),'window count')
    for row in issued:
        card,key=row['card'],row['key']
        kind,pos,a,b,params=typed(key)
        require(from_ast(row['before'],key)==((b,a)if kind=='reverse' else(a,b)),'different input')
        before=from_ast(row['before'],key)
        pair=None
        if row['present']:
            pair=row['left'],row['right']
            require(row['same']==(before==pair),'producer edit invariant')
        add(card,key,0,direction(card,pair,before),direction(card,oracle(card,key),before),row)
    for row in graphs:
        key,card=row['scenario'],row['origin']
        kind,pos,a,b,params=typed(key)
        initial=from_ast(decode(row['prior'])['model']['ast'],key)
        require(initial==((b,a) if kind=='reverse' else (a,b)),'consumer prior')
        child=from_ast(decode(row['sealed'])['model']['ast'],key) if 'sealed' in row else None
        # Re-read the persisted program, without the producer's extracted coordinates.
        add(card,key,1,direction(card,child,initial),direction(card,oracle(card,key),initial),row)

def boundaries(log,add):
    by={}
    for raw in log.read_text().splitlines():
        fields=raw.split()
        if not fields or fields[0] not in ('R24_GENERATED_BOUNDARY','R24_COLD_BOUNDARY',
                                           'R24_COLD_SHAPE','R24_STRUCTURE'):continue
        prefix,n=fields[:2]
        body=fields[4:8] if prefix=='R24_STRUCTURE' else fields[2:6]
        require(len(body)==4 and all(re.fullmatch('[0-9a-f]{64}',z) for z in body),'hash domain')
        group=by.setdefault(prefix,{})
        require(int(n) not in group,'duplicate boundary')
        group[int(n)]=body
    for label,expected,prefixes in [('mechanism16',16,('R24_GENERATED_BOUNDARY','R24_COLD_BOUNDARY')),
                                    ('structure41',42,('R24_STRUCTURE','R24_COLD_SHAPE'))]:
        for role,prefix in enumerate(prefixes):
            table=by[prefix]
            require(sorted(table)==list(range(1,expected+1)),'boundary stream '+prefix)
            counts=[len({row[i] for row in table.values()}) for i in range(4)]
            count=16 if label=='mechanism16' else 1
            require(counts==[count,expected,expected,expected], 'aliases in '+prefix)
            value=dict(direction='COMPILED',details=dict(mechanisms=counts[0],programs=counts[1],
                       ast=counts[2],structures=counts[3]))
            target=dict(direction='COMPILED',details=dict(mechanisms=count,programs=expected,
                        ast=expected,structures=expected))
            add('A20',label,role,value,target,list(table.values()))
        require(by[prefixes[0]]==by[prefixes[1]],'database reopen changed stream')

# Independent scalar readback. The Android/JVM side emits network byte order, ten
# probabilities, the original held action and the label for every SELECT issue.
PACKET=struct.Struct('>qii?10d')
def read_stream(path,meta):
    raw=path.read_bytes()
    require(len(raw)==PACKET.size*(meta['until']-meta['rowFrom']), 'short stream')
    result=[]
    for index,actual,k,active,*p in PACKET.iter_unpack(raw):
        require(1<=actual<=10 and all(0<=x<=1 for x in p) and abs(sum(p)-1)<1e-8,'probability domain')
        require((k>=0)==active,'action signature')
        if active:
            digits=[k//100,k//10%10,k%10]
            require(0<=digits[0]<digits[1]<digits[2]<=9,'K3 domain')
            require(min(p[i] for i in digits)>=max(p[j] for j in range(10) if j not in digits)-1e-12,'top3')
        if result: require(index==result[-1][0]+1, 'row gap')
        result.append((index,actual,k,p))
    return result

def brier(p,y):
    return .5*sum((x-(k+1==y))**2 for k,x in enumerate(p))

def block_study(ref,trial,full,baseline,verify_signatures=True):
    differences=[]
    witnesses=hashlib.sha256()
    changes=decisions=0
    require(len(full)==len(baseline)==659,ref+' length')
    for (i,y,a,p),(j,z,b,q) in zip(full,baseline):
        require((i,y)==(j,z),ref+' calendar mismatch')
        differences.append(brier(q,y)-brier(p,y))
        changes+=any(abs(x-k)>1e-12 for x,k in zip(p,q))
        decisions+=a!=b
        if verify_signatures:
            witnesses.update(struct.pack('>qiii',i,y,a,b))
            for x,k in zip(p,q):witnesses.update(struct.pack('>dd',x,k))
    # Input contract is 659 eligible issues, ten completed 64-issue blocks,
    # two-sided Student 95% at 9 df (plan rounds t to 2.262).
    blocks=[sum(differences[i:i+64])/64 for i in range(0,len(differences)-63,64)]
    require(len(blocks)==10, 'wrong denominator')
    mean=sum(blocks)/len(blocks)
    lower=mean-2.262*statistics.stdev(blocks)/math.sqrt(len(blocks))
    require(abs(mean-trial['meanGain'])<1e-12 and abs(lower-trial['lower95'])<1e-12,ref+' loss interval')
    require(trial['paired']==len(differences) and trial['missing']==0 and trial['completeBlocks']==10 and
        trial['tail']==19 and trial['numericChanges']==changes,ref+' disagreement')
    if verify_signatures:
        require(decisions==trial['decisionChanges'] and digest(witnesses.digest())==trial['trajectory'],ref+' trajectory')
    return dict(paired=len(differences),positive=lower>0,lower=lower,mean=mean,
                decisions=decisions if verify_signatures else None,numeric=changes)

def classify(scores):
    if not scores['uniform']['positive']:return 'NO_GAIN_OVER_UNIFORM'
    if any(not scores[k]['positive'] for k in ('parentA','parentB')):return 'NO_GAIN_OVER_EACH_PARENT'
    if not scores['equalProbability']['positive']:return 'NO_GAIN_OVER_FIXED_ENSEMBLE'
    return 'REVIEW_AT_BIRTH_GATE'

def paired_studies(path,add):
    meta=unique((x['ref'],x) for x in records(path/'streams.jsonl'))
    require(len(meta)==36,'stream count')
    generations=unique(('round'+str(r['generation']),r['receipt']) for r in records(path/'rounds.jsonl'))
    reopened=unique((r['key'],r) for r in records(path/'reopened.jsonl'))
    require(len({x['incumbent'] for x in reopened.values()})==1,'incumbent replaced')
    full_trial,=records(path/'paired.jsonl')
    prev=None
    oldState=None
    priorDirection=None
    already=set()
    studies={}
    for phase in ('both','round1','round2','round3'):
        isround=phase!='both'
        if isround:
            r=reopened[phase]
            record=r['payload']['record']
            require(generations[phase]==r['payload'],'checkpoint record')
            trial=record['comparison']
            require(record['previousTrial']==prev and record['previousState']==oldState,'previous trial')
            direction=record['operation'],record['direction']
            require(direction!=priorDirection and record['child'] not in already,'same failure repeated')
            require(record['child']==trial['child'] and record['child']!=r['incumbent'] and
                    r['incumbent'] in record['parents'] and not record['qualification'],'invented advancement')
            already.add(record['child'])
            priorDirection=direction
            prev=r['payload']['sha256']
            oldState=record['state']
        else:trial=full_trial
        require(trial['role']=='H_SELECT' and not trial['qualification'],'protected role')
        inputs={}
        for name in ['child','parentA','parentB','dropA','dropB','noLearning','noUpdateA','noUpdateB','uniform']:
            ref=phase+'-'+name
            bound=meta[ref]
            require(trial['dataset']==bound['data'] and bound['rowFrom']==trial['from'] and
                 bound['until']==trial['through']+1 and bound['program']==
                (trial['child'] if name=='child' else trial['arms'][name]['policy']),'stream binding '+ref)
            inputs[name]=read_stream(path/(ref+'.bin'),bound)
        fixed=[]
        for (i,y,a,p),(j,z,b,q) in zip(inputs['parentA'],inputs['parentB']):
            require((i,y)==(j,z),'unaligned parents')
            fixed.append((i,y,-1,[(x+k)/2 for x,k in zip(p,q)]))
        inputs['equalProbability']=fixed
        arms=trial['arms']
        scores={name:block_study(phase+'/'+name,arms[name],inputs['child'],stream,name!='equalProbability')
                for name,stream in inputs.items() if name!='child'}
        for name in ('dropA','dropB','noLearning','noUpdateA','noUpdateB'):
            require(scores[name]['numeric'] and scores[name]['decisions'], 'inactive arm '+phase+'/'+name)
        studies[phase]=scores
        expected=classify(scores)
        require(expected==trial['state'],'inconsistent trial termination')
        if isround:
            index=int(phase[-1])
            wanted=dict(generationDecision=expected,details=dict(generation=index,paired=len(fixed),promoted=0))
            owner=generations[phase]['record']
            actual=dict(generationDecision=owner['state'],details=dict(generation=owner['generation'],
                paired=owner['comparison']['arms']['uniform']['paired'],promoted=int(owner['qualification'])))
            observed=dict(generationDecision=classify(scores),details=dict(generation=record['generation'],
                paired=scores['uniform']['paired'],promoted=int(r['incumbent']==record['child'])))
            add('A22',phase,0,actual,wanted,generations[phase])
            add('A22',phase,1,observed,wanted,r)
        else:
            for key,arm in [('both','equalProbability'),('dropLeft','dropA'),('dropRight','dropB'),('noLearning','noLearning')]:
                # "GAIN" on an ablation row is evidence for the full graph relative to
                # that particular arm. It gives no future, selection or service rights.
                def measure(positive,n,changed):
                    return dict(offspring='GAIN' if positive else 'NO_GAIN',
                       details=dict(paired=n,numericChanges=changed,qualification=0))
                actual=measure(arms[arm]['lower95']>0,arms[arm]['paired'],arms[arm]['numericChanges'])
                observed=measure(scores[arm]['positive'],scores[arm]['paired'],scores[arm]['numeric'])
                reference=measure(scores[arm]['lower']>0,len(fixed),sum(
                    any(abs(a-b)>1e-12 for a,b in zip(x[3],y[3])) for x,y in zip(inputs['child'],inputs[arm])))
                add('A21',key,0,actual,reference,trial)
                add('A21',key,1,observed,reference,dict(arm=arm,program=meta[phase+'-child'],score=scores[arm]))
    return studies

def registry(work,commit):
    rules=digest(Path(__file__).read_bytes())
    answer={}
    fixtures={}
    for card,part in work['revision23'].items():
        current={}
        for key in part['ids']:
            if key in ('structure41','mechanism16'):
                source='RuleBoundaryR24AndroidTest.java'
                recipe=dict(fixture='RULE_PREFIX_11',partition='COMPILE',fault='REOPEN_AT_40',seed=11)
            elif key in ('both','noLearning','dropLeft','dropRight') or key.startswith('round'):
                source='BranchScheduleR24Test.java' if key.startswith('round') else 'BranchTrialR24Test.java'
                recipe=dict(fixture='TWO_SOURCES_3000',partition='H_SELECT',fault=key,seed=182214,
                            signalSeed=54,completeBlockSize=64,cutoffRows=659)
            else:
                source='WindowResearchR24Test.java'
                recipe=dict(fixture='WINDOW_ENDPOINTS',fault=key,partition='TRAIN_PROBE',
                            seed=7,windows=WINDOWS)
            root=Path(__file__).resolve().parents[3]/'app/src'
            if source not in fixtures:
                matches=list(root.glob('**/'+source))
                require(len(matches)==1,'fixture not unique '+source)
                fixtures[source]=digest(matches[0].read_bytes())
            recipe.update(fixtureSha256=fixtures[source],rules=rules,
                          sourceVersion=commit,controlled=True,scenario=key)
            current[key]=recipe
        answer[card]=current
    return answer

def run(work,plan,path,boundary,out):
    provided=decode(plan.read_bytes())
    sha=provided['A20']['structure41']['sourceVersion']
    require(provided==registry(work,sha),'registration changed')
    values={c:{r:{} for r in ROLES} for c in provided}
    def add(card,key,role,value,target,raw):
        inputs=provided[card][key]
        data=values[card][ROLES[role]]
        require(key not in data,'duplicate scenario')
        rules=work['revision23'][card]
        if key in rules['pinned']:
            require(encode(rules['pinned'][key])==encode(value[rules['field']]),'pinned '+key)
        require(encode(value)==encode(target),'mismatch '+card+' '+key)
        data[key]=dict(observed=value,expected=target,raw=digest(encode(raw)),
                       input=inputs,evidence=digest(encode([card,key,digest(encode(inputs)),value])))
    read_programs(path,add)
    boundaries(boundary,add)
    groups=paired_studies(path,add)
    totals={}
    projections={role:{} for role in ROLES}
    for card,roles in values.items():
        ids=work['revision23'][card]['ids']
        a,b=roles.values()
        require(len(ids)==len(set(ids)) and set(ids)==set(a)==set(b),'incomplete '+card)
        first=sorted(v['evidence'] for v in a.values())
        second=sorted(v['evidence'] for v in b.values())
        require(first==second and len(set(first))==len(ids),'unmatched evidence')
        for role,bykey in roles.items():
            projected=measurements(work,card,role,(
                (key,bykey[key]['input'],bykey[key]['observed'],bykey[key]['expected'])
                for key in ids))
            volume,misses,receipts=projected['capture']
            require(volume['actual']==len(ids) and misses['actual']==0
                    and receipts['actual']==receipts['expected']==first,'capture disagrees '+card)
            projections[role][card]=projected
        totals[card]=dict(perRole=len(ids),measurementSet=digest(encode(first)))
    require(sum(t['perRole'] for t in totals.values())==1149,'wrong W07 scope')
    summary=dict(source=sha,registration=digest(plan.read_bytes()),groups=groups,totals=totals,
        scope='ENGINEERING_ONLY_HOST_PLANTED_CONTROLS_AND_SQLITE',issued=False,
        futureSamples=None,formalSettlements=None,officialCapture=False,
        boundaryLog=digest(boundary.read_bytes()),
        raw={p.name:digest(p.read_bytes()) for p in sorted(path.iterdir()) if p.is_file()})
    out.mkdir(parents=True,exist_ok=True)
    for role in ROLES:
        (out/(role+'.jsonl')).write_bytes(b''.join(encode(dict(card=card,scenario=key,**r))+b'\n'
              for card,roles in values.items() for key,r in sorted(roles[role].items())))
        # A separate host-only file implements the same field contract as
        # capture24.extend, without fabricating a binding or a device trace.
        raw=encode(dict(scope=summary['scope'],role=role,source=sha,registration=summary['registration'],
                        cards=projections[role],officialCapture=False))
        summary.setdefault('engineeringProjections',{})[role]=digest(raw)
        (out/('engineering-'+role+'.json')).write_bytes(raw)
    (out/'summary.json').write_text(json.dumps(summary,indent=1,sort_keys=True)+'\n')
    print('W07_INDEPENDENT_RECOUNT',totals,'host_fixture=true formal=false')

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('work',type=Path)
    p.add_argument('plan',type=Path)
    p.add_argument('--register')
    p.add_argument('--inputs',type=Path)
    p.add_argument('--boundary',type=Path)
    p.add_argument('--output',type=Path)
    a=p.parse_args()
    work=decode(a.work.read_bytes())
    require(work['wave']=='W07','wave')
    if a.register:
        require(re.fullmatch('[0-9a-f]{40}',a.register),'pinned source')
        raw=encode(registry(work,a.register))
        with a.plan.open('xb') as writer:writer.write(raw)
        print('W07_REGISTERED',digest(raw))
    else:
        require(a.inputs and a.boundary and a.output,'files required')
        run(work,a.plan,a.inputs,a.boundary,a.output)

if __name__=='__main__':
    main()
