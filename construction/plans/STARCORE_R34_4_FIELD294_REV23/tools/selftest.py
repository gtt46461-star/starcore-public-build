"""In-memory shape probes only. Synthetic inputs cannot produce APK or release credentials."""
import copy,sys,json
from pathlib import Path
sys.dont_write_bytecode=True
import scenarios as sc,guard23 as guard,wave23 as w
def probe(k,s):
    cases=[]
    for i in s['ids']:
        z=s['pinned'].get(i,'REJECT' if k=='A21' else 'DISPOSABLE_CHECK')
        details={'probeIndex':len(cases)}
        if k=='A20' and i in s['pinned']:
            a,b=map(int,i.split('|')[2].split('-'));details.update(left=a if z>0 else b,right=b if z>0 else a)
        if k=='A24' and i in s['pinned']:details.update(seeds=128,errors=[0]*128)
        obs={s['field']:z,'details':details}
        cases.append(dict(scenario=i,input={'temporary':len(cases)},observed=obs,expected=copy.deepcopy(obs)))
    hs=guard.projections(w.g,k,s,cases)
    m=sc.get(sc.OLD,'work22')[k]['minimum']
    fields=[dict(key='R22.'+k+'.'+nm,unit=u,actual=a,operator=op,expected=e)for nm,u,a,op,e in
           [(s['measure'],'cases',len(hs),'GE',m),('mismatches','cases',0,'EQ',0),('evidence','sha256-list',hs,'EQ',hs)]]
    return dict(cases23=cases,capture=fields)
def run():
    cards=sc.build()
    if w.g.canon(cards)!=w.g.canon(sc.get(sc.P,'scenarios')):raise ValueError('inventory')
    n=prior=0
    for k,s in cards.items():
        rec=probe(k,s)
        if len(guard.check(w.g,k,s,rec))!=len(s['ids']):raise ValueError(k)
        # Replace the entire pair with sorted, mutually identical yet unbound hashes.
        fake=copy.deepcopy(rec)
        fake['capture'][2]['actual']=fake['capture'][2]['expected']=sorted(w.g.sha(('other/'+k+'/'+i).encode())for i in s['ids'])
        pair=[dict(id=k,kind=role,value=dict(facts=dict(capture=copy.deepcopy(fake['capture'])))) for role in ['producer','consumer']]
        prior+=w.prev.proof.match(pair,{k:sc.get(sc.OLD,'work22')[k]})
        for t in range(10+bool(s['pinned'])):
            bad=copy.deepcopy(rec);a=bad['cases23'];r=a[0];cap=bad['capture']
            if t==0:bad=fake
            if t==1:a.pop()
            if t==2:a[1]=r
            if t==3:r['scenario']='unknown'
            if t==4:r['observed']['details']['probeIndex']=True
            if t==5:r['input']={}
            if t==6:r['input']['temporary']=12345
            if t==7:r['observed']=r['expected']={'status':'ok'}
            if t==8:cap[0]['actual']=False
            if t==9:r['expected']['details']['probeIndex']=2
            if t==10:
                cell=next(x for x in a if x['scenario']in s['pinned'])
                cell['observed'][s['field']]=cell['expected'][s['field']]='WRONG'
            try:
                if t==10:guard.projections(w.g,k,s,a)
                else:guard.check(w.g,k,s,bad)
            except ValueError:n+=1
            else:raise AssertionError((k,t))
    return dict(accepted=len(cards),oldUnboundAccepted=prior,rejected=n,total=sum(len(x['ids'])for x in cards.values()),
                pinned=sum(len(x['pinned'])for x in cards.values()),scope='SCHEMA_FIXTURES_ONLY')
if __name__=='__main__':print(json.dumps(run()))
