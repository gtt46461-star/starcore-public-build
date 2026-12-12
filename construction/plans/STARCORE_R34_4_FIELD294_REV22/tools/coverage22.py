"""Additional fields in the existing R19_CASE_1 card contract. No new authority."""
import re,json
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
def need(v,msg):
    if not v:raise ValueError('R22 '+msg)
def match(rows,entries):
    seen={}
    for obs in rows:
        k,role=obs['id'],obs['kind']
        if k not in entries or role=='negative':continue
        need(role in ('producer','consumer') and role not in seen.setdefault(k,{}),'role '+k)
        prefix='R22.'+k+'.'
        capture=obs['value']['facts']['capture']
        fields={p['key'][len(prefix):]:p for p in capture if p['key'].startswith(prefix)}
        spec=entries[k]
        n=spec['minimum']
        field=spec['measure']
        need(set(fields)=={field,'mismatches','evidence'},'fields '+k)
        need(len(fields)==sum(p['key'].startswith(prefix) for p in capture),'duplicate '+k)
        for name,op,unit,exp in [(field,'GE','cases',n),('mismatches','EQ','cases',0)]:
            p=fields[name]
            need(p['operator']==op and type(p['expected'])==int and p['expected']==exp and
                 p['unit']==unit and type(p['actual'])==int and (p['actual']>=n if op=='GE' else p['actual']==0),
                 'coverage '+k+' '+name)
        a=fields['evidence']
        actual=a['actual']
        need(a['operator']=='EQ' and a['unit']=='sha256-list' and isinstance(actual,list)
             and a['expected']==actual and all(type(d)==str and re.fullmatch('[0-9a-f]{64}',d) and len(set(d))>1 for d in actual)
             and len(actual)==fields[field]['actual'] and sorted(set(actual))==actual,'digest list '+k)
        seen[k][role]=actual
    need(set(seen)==set(entries),'missing cards')
    for k,r in seen.items():
        need(set(r)=={'producer','consumer'} and r['producer']==r['consumer'],'independent projections differ '+k)
    all_hashes=[h for r in seen.values() for h in r['producer']]
    need(len(set(all_hashes))==len(all_hashes),'reused card projection')
    return len(seen)
def enforce(g,base,spec):
    table=g.load(ROOT/'audit/work22.json')
    return match(g.lines(base/'observations.jsonl'),{c:table[c] for c in spec['cards']})
def selftest():
    import copy,hashlib
    entries=json.loads((ROOT/'audit/work22.json').read_bytes())
    n=0
    for k,s in entries.items():
        size=s['minimum']
        # Shape probes only. No trace or full observations are written.
        hs=sorted(hashlib.sha256((k+'|test|'+str(i)).encode()).hexdigest() for i in range(size))
        fields=[dict(key='R22.'+k+'.'+nm,unit=unit,actual=val,operator=op,expected=val) for nm,unit,val,op in
                 [(s['measure'],'cases',size,'GE'),('mismatches','cases',0,'EQ'),('evidence','sha256-list',hs,'EQ')]]
        pair=[dict(id=k,kind=a,value=dict(facts=dict(capture=copy.deepcopy(fields)))) for a in ['producer','consumer']]
        need(match(pair,{k:s})==1,'positive')
        for t in range(9):
            q=copy.deepcopy(pair);a=q[1]['value']['facts']['capture']
            if t==0:a[0]['actual']=True
            if t==1:a[0]['actual']-=1
            if t==2:a[0]['expected']=0
            if t==3:a[1]['actual']=1
            if t==4:a[2]['actual']=a[2]['expected']=sorted([hashlib.sha256(b'swap').hexdigest()]+hs[1:])
            if t==5:q.pop()
            if t==6:a.append(a[0])
            if t==7:a[2]['actual']=a[2]['expected']=[hs[0]]*size
            if t==8:a[2]['unit']='rows'
            try:match(q,{k:s})
            except ValueError:n+=1
            else:raise AssertionError((k,t))
    return dict(accepted=len(entries),rejected=n,scope='SHAPE_PROBES_ONLY')
if __name__=='__main__':print(json.dumps(selftest(),sort_keys=True))
