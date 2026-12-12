"""Run the real index entry in disposable directories. No production evidence leaves this test."""
import io,zipfile,collections
from common import *
import book
sys.path.insert(0,str(R/'tools'))
import selftest as st
load=st.w.module
def run(report):
    table=st.sc.build()
    t=load('r19fixtures',R.with_name(R.name[:-2]+'19')/'sim/test.py')
    m=load('r20fixtures',R.with_name(R.name[:-2]+'20')/'gate/test.py')
    counts={};negative=[]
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
            pick=None
            for j,x in enumerate(events):
                if x['kind']=='negative':continue
                k=x['id']
                if k.removeprefix('FINAL/').startswith('OBJECT/'):m.wrapped(t,b,x,j,None)
                if k not in spec['cards']:continue
                probe=st.probe(k,table[k])
                trace=t.g.load(b/x['trace']['path'])
                trace['capture'].extend(probe['capture']);trace['cases23']=probe['cases23']
                x['value']['facts']['capture']=trace['capture']
                x['trace']=t.f.write(b,'revision23-'+str(j),t.g.canon(trace))
                if pick is None:pick=(x,trace)
            cmd=[sys.executable,'-B',R/'tools/wave23.py','index',w,'--evidence',base]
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
            ok=execute()
            need(ok.returncode==0,ok.stderr[-500:])
            need((b/'cases.jsonl').is_file() and (b/'cards.json').is_file(),'index files')
            counts[w]=len(events)
    return dict(accepted=counts,missingCellRejected=negative,scope='DISPOSABLE_INTEGRATION_ONLY')
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),indent=2,sort_keys=True))
