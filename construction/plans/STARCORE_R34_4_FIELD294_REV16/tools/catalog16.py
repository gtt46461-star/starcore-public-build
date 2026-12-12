"""Add cases to the immutable W01-W10 order. No new batch or optional final gate."""
from pathlib import Path
import sys,json
R=Path(__file__).resolve().parents[1]
def rev(n):return R.with_name('STARCORE_R34_4_FIELD294_REV'+str(n)) if n!=16 else R
sys.path.insert(0,str(rev(15)/'tools'))
import catalog15
ensure=catalog15.ensure
def data(k,n=16):return json.loads((rev(n)/'audit'/(k+'.json')).read_bytes())
def catalog():
    batches=catalog15.catalog()
    by={c:b for b in batches for c in b['cards']}
    for x in data('findings16'):
        a=x['owner']; key=x['id']; target=by[a]
        ensure(x['wave']==target['wave'],key)
        meta=dict(reference=R.name+'/'+x['section'],revision=16)
        target['cases'].append(dict(key=key,kind='special',owner=a,requirement=x['tests'],**meta))
        for peer in x['readback']:
            b=max(peer,a)
            ensure(b!=a or peer!=a,key)
            by[b]['cases'].append(dict(key='JOIN/'+key+'/'+peer,kind='join',owner=b,producer=a,reviewer=peer,origin=key,
              requirement='同一运行联合复验 '+key+' 与 '+peer+' 的原件、上游键和下游结果。错期、错版或缺原件不得计入。',**meta))
        if a<'A30':
            batches[-1]['cases'].append(dict(key='FINAL/'+key,kind='revision_regression',origin=key,
                  owner='A30',requirement=x['tests'],**meta))
    keys=[x['key'] for s in batches for x in s['cases']]
    ensure(len(keys)==len(set(keys)),'duplicate case IDs')
    return batches
if __name__=='__main__':print(json.dumps(catalog(),indent=2,ensure_ascii=False))
