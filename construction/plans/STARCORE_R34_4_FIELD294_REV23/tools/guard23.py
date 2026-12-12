"""Content-linked projections. This cannot prove the independent provenance of a controlled run."""
from pathlib import Path
import math
ROOT=Path(__file__).resolve().parents[1]
def require(v,msg):
    if not v:raise ValueError('R23 '+msg)
def nonempty(v):
    t=type(v)
    if t is str:return bool(v.strip())
    if t in (int,bool):return True
    if t is float:return math.isfinite(v)
    if t is list:return bool(v) and all(map(nonempty,v))
    return t is dict and bool(v) and all(type(k)is str and k.strip() and nonempty(x)for k,x in v.items())
def projections(g,k,s,cases):
    require(type(cases)is list and len(cases)==len(s['ids']),k+' case count')
    todo=set(s['ids']);out=[]
    for row in cases:
        require(type(row)is dict and set(row)=={'scenario','input','observed','expected'} and nonempty(row),k+' schema')
        i=row['scenario'];o=row['observed'];a=row['input']
        require(type(i)is str and i in todo,k+' missing or duplicate '+str(i))
        todo.remove(i)
        require(type(a)is dict and type(o)is dict and g.canon(o)==g.canon(row['expected']),k+' raw parity')
        require(s['field'] in o and type(o[s['field']])is not bool and type(o.get('details'))is dict and
                any(type(t) in (int,float) for t in o['details'].values()),k+' measurement')
        val=o[s['field']]
        if i in s['pinned']:
            require(g.canon(val)==g.canon(s['pinned'][i]),k+' reference '+i)
            if k=='A20':
                l=o['details'].get('left');r=o['details'].get('right')
                require(all(type(x)is int and x in (8,32,128,512,2048,5000)for x in (l,r))
                        and (r-l)*val>0,k+' zero/reversed '+i)
            if k=='A24':
                require(o['details'].get('seeds')==128 and type(o['details']['seeds'])is int,k+' seeds')
                require(type(o['details'].get('errors'))is list and len(o['details']['errors'])==128 and
                        all(type(z)is int and z==0 for z in o['details']['errors']),k+' seed failures')
        if k=='A21':
            require(val in ('REJECT','CHANGED','NO_GAIN','GAIN','RETAIN'),k+' child outcome')
            if val=='CHANGED':
                require(o['details'].get('sameWindow')==0 and type(o['details']['sameWindow'])is int and
                        o['details'].get('unchanged')==0 and type(o['details']['unchanged'])is int,k+' collapsed')
        out.append(g.sha(g.canon([k,i,g.sha(g.canon(a)),o])))
    require(not todo and len(set(out))==len(out),k+' incomplete')
    return sorted(out)
def check(g,k,s,record):
    prefix='R22.'+k+'.'
    fields=[p for p in record['capture'] if p['key'].startswith(prefix)]
    cap={p['key'][len(prefix):]:p for p in fields}
    require(len(fields)==3 and set(cap)=={s['measure'],'mismatches','evidence'},k+' capture')
    hashes=projections(g,k,s,record.get('cases23'))
    n=cap[s['measure']]['actual']
    require(type(n)is int and len(hashes)==n and cap['evidence']['actual']==hashes==cap['evidence']['expected'],k+' recomputed')
    return hashes
def enforce(g,base,spec):
    table=g.load(ROOT/'audit/scenarios.json')
    seen={k:{} for k in spec['cards']}
    for x in g.lines(base/'observations.jsonl'):
        k=x['id'];role=x['kind']
        if k not in seen or role=='negative':continue
        require(role in ('producer','consumer') and role not in seen[k],k+' role')
        rec=g.legacy.read_ref(base,x['trace'],x['identity'])
        seen[k][role]=check(g,k,table[k],rec)
    for k,pair in seen.items():
        require(set(pair)=={'producer','consumer'} and pair['producer']==pair['consumer'],k+' paired')
    return len(seen)
