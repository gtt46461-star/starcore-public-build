"""Extend a real R19 trace with independently captured role-specific scenario records."""
import hashlib,json,math,re,sqlite3
from contextlib import closing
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
    with closing(sqlite3.connect(path.resolve().as_uri()+'?mode=ro',uri=True)) as db:
        db.execute('PRAGMA query_only=ON')
        for scenario,result,artifact in db.execute('SELECT scenario,result_json,artifact_sha256 FROM readback WHERE source=? AND card=? ORDER BY scenario',(source,card)):
            yield scenario,load(result),artifact

def complete(value):
    if type(value) is str:
        return bool(value.strip())
    if type(value) in (int, bool):
        return True
    if type(value) is float:
        return math.isfinite(value)
    if type(value) is list:
        return bool(value) and all(complete(v) for v in value)
    return (type(value) is dict and bool(value) and
            all(type(k) is str and k.strip() and complete(v) for k,v in value.items()))

def check_details(card,pinned,decision,detail):
    if pinned and card=='A20':
        left,right=detail.get('left'),detail.get('right')
        if (not all(type(x) is int and x in (8,32,128,512,2048,5000) for x in (left,right))
                or type(decision) is not int or (right-left)*decision<=0):
            raise ValueError('inconsistent window direction')
    if card=='A21':
        if decision not in ('REJECT','CHANGED','NO_GAIN','GAIN','RETAIN'):
            raise ValueError('offspring outcome')
        if decision=='CHANGED' and not all(type(detail.get(k)) is int and detail[k]==0
                                          for k in ('sameWindow','unchanged')):
            raise ValueError('collapsed edit')
    if pinned and card=='A24':
        errors=detail.get('errors')
        if (type(detail.get('seeds')) is not int or detail['seeds']!=128
                or type(errors) is not list or len(errors)!=128
                or any(type(x) is not int or x!=0 for x in errors)):
            raise ValueError('incomplete seed controls')


def measurements(work, card, role, samples):
    """Project one role. This produces no R19 identity, trace or qualification.

    Each caller must supply its own raw measurements and the result of the
    registered reference calculation, including disagreements. A host fixture
    can use this same projection without acquiring a device identity.
    """
    spec=work['revision23'][card]
    prior=work['revision22'][card]
    keys=spec['ids']
    if (role not in ('producer','consumer') or spec['wave']!=work['wave']
            or prior['measure']!=spec['measure'] or not keys or len(keys)!=len(set(keys))):
        raise ValueError('role, contract or wave')
    todo=set(keys)
    cases=[];actual=[];expected=[]
    for key,inputs,observed,wanted in samples:
        if type(key) is not str or key not in todo:
            raise ValueError('duplicate or foreign scenario')
        todo.remove(key)
        if type(inputs) is not dict or not complete(inputs):
            raise ValueError('invalid registration')
        original=sha(canon(inputs))
        for dest,value in ((actual,observed),(expected,wanted)):
            if (type(value) is not dict or not complete(value) or spec['field'] not in value
                    or type(value[spec['field']]) is bool or type(value.get('details')) is not dict
                    or not any(type(v) in (int,float) for v in value['details'].values())):
                raise ValueError('missing measurement')
            dest.append(sha(canon([card,key,original,value])))
        if key in spec['pinned'] and canon(spec['pinned'][key])!=canon(observed[spec['field']]):
            raise ValueError('pinned observation')
        check_details(card,key in spec['pinned'],observed[spec['field']],observed['details'])
        # Snapshot mutable dictionaries before accepting another sample.
        cases.append(load(canon(dict(scenario=key,input=inputs,observed=observed,expected=wanted))))
    if todo or len(set(actual))!=len(keys) or len(set(expected))!=len(keys):
        raise ValueError('incomplete role')
    fields=[]
    for suffix,op,value,goal,unit in [
        (spec['measure'],'GE',len(actual),prior['minimum'],'cases'),
        ('mismatches','EQ',sum(a!=b for a,b in zip(actual,expected)),0,'cases'),
        ('evidence','EQ',sorted(actual),sorted(expected),'sha256-list')]:
        fields.append(dict(key='R22.'+card+'.'+suffix,operator=op,actual=value,expected=goal,unit=unit))
    return dict(cases23=cases,capture=fields)


def extend(work,trace,role,registration,raw,project,oracle,*,journeys=None):
    """project and oracle implement card-specific rules. No default output or pre-filled cases."""
    card=trace['binding']['origin']
    if (role not in ('producer','consumer') or trace.get('kind')!=role
            or trace['protocol']!='R19_CASE_1' or 'cases23' in trace):
        raise ValueError('unbound role or existing cases')
    spec=work['revision23'][card]
    which=CHECK.get(work.get('wave'))
    target=which[1] if which and card==which[0] else None
    if target is not None:
        if journeys is None or sha(canon(journeys))!=registration[target].get('journeys24Sha256'):
            raise ValueError('unbound original journeys')
        measured,independent=isolated(journeys,trace['identity']['source'],role)
    elif journeys is not None:
        raise ValueError('unexpected journey attachment')
    if set(registration)!=set(spec['ids']):raise ValueError('registration')
    if spec['wave']!=work['wave']:
        raise ValueError('wave binding')
    def samples():
        seen=set()
        for key,data,digest in raw:
            if key not in registration:
                raise ValueError('unknown scenario')
            reg=registration[key]
            if (key in seen or type(digest) is not str or not re.fullmatch('[0-9a-f]{64}',digest)
                    or digest!=reg['artifactSha256'] or sha(canon(data))!=reg[role+'Sha256']):
                raise ValueError('raw provenance')
            seen.add(key)
            # Neither function can change the other role's input through aliases.
            inputs=load(canon(reg['input']))
            wanted=load(canon(oracle(key,load(canon(inputs)))))
            observed=load(canon(project(key,load(canon(data)))))
            if key==target:
                for value in (observed,wanted):
                    if 'journeys24' in value['details']:
                        raise ValueError('pre-filled journeys')
                    if not any(type(x) in (int,float) for x in value['details'].values()):
                        raise ValueError('missing original measurement')
                observed=dict(observed,details=dict(observed['details'],journeys24=measured))
                wanted=dict(wanted,details=dict(wanted['details'],journeys24=independent))
            yield key,inputs,observed,wanted
    prefix='R22.'+card+'.'
    fields=list(trace['capture'])
    if any(f['key'].startswith(prefix) for f in fields):raise ValueError('existing extension')
    extra=measurements(work,card,role,samples())
    return dict(trace,cases23=extra['cases23'],capture=fields+extra['capture'])
