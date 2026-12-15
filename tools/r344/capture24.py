"""Extend a real R19 trace with independently captured role-specific scenario records."""
import hashlib,json,sqlite3,sys
from pathlib import Path
if __package__:
    from .journey_capture24 import CHECK, isolated
else:
    from journey_capture24 import CHECK, isolated

def canon(x):
    return json.dumps(x,ensure_ascii=False,sort_keys=True,separators=(',',':'),allow_nan=False).encode()

def sha(x):
    return hashlib.sha256(x).hexdigest()

def unique(rows):
    result={}
    for key,value in rows:
        if key in result: raise ValueError('duplicate field: '+key)
        result[key]=value
    return result

def load(raw):
    return json.loads(raw,object_pairs_hook=unique)

def produce(stream):
    for line in stream:
        event=load(line)
        yield event['scenario'],event['business'],event['artifactSha256']

def readback(path,source,card):
    with sqlite3.connect(path.resolve().as_uri()+'?mode=ro',uri=True) as db:
        db.execute('PRAGMA query_only=ON')
        for scenario,result,artifact in db.execute('SELECT scenario,result_json,artifact_sha256 FROM readback WHERE source=? AND card=? ORDER BY scenario',(source,card)):
            yield scenario,load(result),artifact

def extend(work,trace,role,registration,raw,project,oracle,*,journeys=None):
    """project and oracle implement card-specific rules. No default output or pre-filled cases."""
    card=trace['binding']['origin']
    if role not in ('producer','consumer') or trace['protocol']!='R19_CASE_1' or 'cases23' in trace:
        raise ValueError('unbound role or existing cases')
    spec=work['revision23'][card]
    which=CHECK.get(work.get('wave'))
    target=which[1] if which and card==which[0] else None
    if target is not None:
        if trace.get('kind')!=role or spec['wave']!=work['wave']:
            raise ValueError('journey role')
        if journeys is None or sha(canon(journeys))!=registration[target].get('journeys24Sha256'):
            raise ValueError('unbound original journeys')
        measured,independent=isolated(journeys,trace['identity']['source'],role)
    elif journeys is not None:
        raise ValueError('unexpected journey attachment')
    if set(registration)!=set(spec['ids']):raise ValueError('registration')
    cases=[];seen=set();actual=[];expected=[]
    for key,data,digest in raw:
        reg=registration[key]
        if key in seen or digest!=reg['artifactSha256'] or sha(canon(data))!=reg[role+'Sha256']:
            raise ValueError('raw provenance')
        seen.add(key)
        observed=project(key,data)
        wanted=oracle(key,load(canon(reg['input'])))
        if key==target:
            for value in (observed,wanted):
                if 'journeys24' in value['details']:
                    raise ValueError('pre-filled journeys')
                if not any(type(x) in (int,float) for x in value['details'].values()):
                    raise ValueError('missing original measurement')
            observed=dict(observed,details=dict(observed['details'],journeys24=measured))
            wanted=dict(wanted,details=dict(wanted['details'],journeys24=independent))
        if spec['field'] not in observed or not any(type(v) in (int,float) for v in observed['details'].values()):
            raise ValueError('missing measurement')
        if key in spec['pinned'] and canon(spec['pinned'][key])!=canon(observed[spec['field']]):
            raise ValueError('pinned observation')
        for dest,value in ((actual,observed),(expected,wanted)):
            dest.append(sha(canon([card,key,sha(canon(reg['input'])),value])))
        cases.append(dict(scenario=key,input=reg['input'],observed=observed,expected=wanted))
    if seen!=set(spec['ids']):raise ValueError('incomplete role')
    prefix='R22.'+card+'.'
    fields=list(trace['capture'])
    if any(f['key'].startswith(prefix) for f in fields):raise ValueError('existing extension')
    for suffix,op,value,goal,unit in [
        (spec['measure'],'GE',len(actual),work['revision22'][card]['minimum'],'cases'),
        ('mismatches','EQ',sum(a!=b for a,b in zip(actual,expected)),0,'cases'),
        ('evidence','EQ',sorted(actual),sorted(expected),'sha256-list')]:
        fields.append(dict(key=prefix+suffix,operator=op,actual=value,expected=goal,unit=unit))
    return dict(trace,cases23=cases,capture=fields)
