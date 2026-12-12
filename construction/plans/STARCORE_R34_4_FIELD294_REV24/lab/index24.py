"""Run the real index entry in disposable directories. No production evidence leaves this test."""
import io,zipfile,collections
from negative24 import U,rows
sys=__import__('sys')
sys.path.insert(0,str(U.with_name(U.name[:-2]+'23')/'lab'))
from common import *
import book
sys.path.insert(0,str(R/'tools'))
import selftest as st
load=st.w.module
def run(report):
    table=st.sc.build()
    t=load('r19fixtures',R.with_name(R.name[:-2]+'19')/'sim/test.py')
    m=load('r20fixtures',R.with_name(R.name[:-2]+'20')/'gate/test.py')
    counts={};negative=[];damaged=[]
    with tempfile.TemporaryDirectory() as td:
        base=P(td);fielddir=base/'field';fielddir.mkdir()
        with zipfile.ZipFile(io.BytesIO(book.full_archive(report)))as z:
            for n in z.namelist():
                if P(n).name==n:(fielddir/n).write_bytes(z.read(n))
        raw,facts=t.data(fielddir)
        for spec in t.g.catalog():
            w=spec['wave'];b=base/w;b.mkdir()
            ident=dict(wave=w,source='1'*40,fixture=True)
            events=list(t.sample.fixture_events(spec,ident))
            t.build(b,events,spec,raw,facts,collections.Counter())
            pick=None;journeys=[]
            for j,x in enumerate(events):
                if x['kind']=='negative':continue
                k=x['id']
                if k.removeprefix('FINAL/').startswith('OBJECT/'):m.wrapped(t,b,x,j,None)
                if k not in spec['cards']:continue
                probe=st.probe(k,table[k])
                if k in ('A28','A30'):
                    sid='integratedOnce'if k=='A28'else 'W09'
                    case=next(q for q in probe['cases23'] if q['scenario']==sid)
                    for part in ['observed','expected']:case[part]['details']['journeys24']=rows(ident['source'])
                    hashes=st.guard.projections(t.g,k,table[k],probe['cases23'])
                    probe['capture'][2].update(actual=hashes,expected=hashes)
                trace=t.g.load(b/x['trace']['path'])
                trace['capture'].extend(probe['capture']);trace['cases23']=probe['cases23']
                x['value']['facts']['capture']=trace['capture']
                x['trace']=t.f.write(b,'revision23-'+str(j),t.g.canon(trace))
                if k in ('A28','A30'):journeys.append((x,trace,sid,k,j))
                if pick is None:pick=(x,trace)
            cmd=[sys.executable,'-B',U/'tools/wave24.py','index',w,'--evidence',base]
            def execute():
                (b/'observations.jsonl').write_bytes(b'\n'.join(map(t.g.canon,events)))
                return sp.run(cmd,capture_output=True,text=True)
            x,trace=pick;orig=x['trace'];value=trace['cases23'].pop()
            x['trace']=t.f.write(b,'wrong23',t.g.canon(trace))
            fail=execute()
            need(fail.returncode!=0 and 'R23' in fail.stderr and 'case count' in fail.stderr,fail.stderr[-500:]or 'unexpected pass')
            need(not (b/'cases.jsonl').exists() and not(b/'cards.json').exists(),'published on error')
            negative.append(w)
            trace['cases23'].append(value);x['trace']=orig
            if journeys:
                import copy
                restore=[]
                for event,original,sid,k,j in journeys:
                    restore.append((event,event['trace'],event['value']['facts']['capture']))
                    broken=copy.deepcopy(original)
                    case=next(q for q in broken['cases23'] if q['scenario']==sid)
                    for part in ('observed','expected'):
                        case[part]['details']['journeys24'][0]['tradeRows']=2
                    hashes=st.guard.projections(t.g,k,table[k],broken['cases23'])
                    next(p for p in broken['capture'] if p['key']=='R22.'+k+'.evidence').update(actual=hashes,expected=hashes)
                    event['value']['facts']['capture']=broken['capture']
                    event['trace']=t.f.write(b,'broken24-'+str(j),t.g.canon(broken))
                fail=execute()
                need(fail.returncode!=0 and 'R24 tradeRows' in fail.stderr,fail.stderr[-500:] or 'duplicate accepted')
                need(not(b/'cases.jsonl').exists() and not(b/'cards.json').exists(),'index leaked')
                damaged.append(w)
                for event,ref,cp in restore:
                    event['trace']=ref;event['value']['facts']['capture']=cp
            ok=execute()
            need(ok.returncode==0,ok.stderr[-500:])
            need((b/'cases.jsonl').is_file() and (b/'cards.json').is_file(),'index files')
            counts[w]=len(events)
    return dict(duplicateTradeRejected=damaged,accepted=counts,missingCellRejected=negative,scope='DISPOSABLE_INTEGRATION_ONLY')
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),indent=2,sort_keys=True))
