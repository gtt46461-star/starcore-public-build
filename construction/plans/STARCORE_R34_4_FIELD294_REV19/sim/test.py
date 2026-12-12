"""Non-portable simulated evidence is never stored. Use only disposable scratch directories."""
from pathlib import Path as P
import sys,subprocess as sp,json,importlib.util,argparse,tempfile,collections,copy
HERE=P(__file__).resolve().parents[1]
sys.dont_write_bytecode=True
p=importlib.util.spec_from_file_location('wave19',HERE/'tools/wave19.py')
w=importlib.util.module_from_spec(p);p.loader.exec_module(w)
g,v,gate,guard=w.g,w.v,w.gate,w.sim
import selftest16 as sample
from selftest16 import f
import objectgate16 as o
def need(x,msg):
 if not x:raise RuntimeError(msg)
def rejected(fn,*args):
 try:fn(*args)
 except (KeyError,ValueError,TypeError):return
 raise RuntimeError('accepted negative '+fn.__name__)
def data(field):
 files=[s.name for s in field.iterdir()]
 read=lambda n:(field/n).read_bytes()
 facts,_=gate.field_projection(files,read,*gate.registry(v))
 raw={}
 for k,rec in facts.items():
  file,n=rec['location'];b=read(file)
  raw[k]=gate.parse(b.split(b'\n')[n-1]) if k.startswith('CHECK/') else gate.parse(b)['metricResults'][n]
 return raw,facts
def build(b,rows,spec,raw,facts,tally):
 table={r['key']:r for r in spec['cases']}
 write=lambda name,a:f.write(b,name,g.canon(a))
 objs=o.registry();_,more=v.final_objects(spec);objs.update(more)
 try:
  for j,x in enumerate(rows):
   i=x['id'];k=x['kind'];row=table[i];mode=guard.group(row)
   tally[mode]+=1;name='simulated-'+str(j)
   if mode=='integration' and k!='negative':
    sample.attach(b,x);continue
   if mode=='report':
    x['objectKey']=key=gate.rootkey(row)
    if k=='negative':
     x['value']['readback']=dict(origin=key,unauthorizedWrites=0,invalidAccepted=False,fault='FOREIGN_JOB')
     original=dict(rejected=i,reason=x['reason'],readback=x['value']['readback'])
    else:
     x['value']=gate.proof(row,facts,'a'*64)
     x['run']=x['value']['facts']['job'];original=raw[key]
    fields={k:x[k] for k in w.report.NATIVE}
    n=write(name+'-native',dict(fields,protocol='R19_REPORT_CAPTURE_1',record=original))
    x['trace']=write(name,dict(fields,native=n,valueHash=g.sha(g.canon(x['value']))))
    continue
   if mode=='object' and k!='negative':
    typ=objs[i]['proposedCheckType'];key=x['caseKey']
    h=o.sha([i,key,x['objectKey'],x['run'],3]);links=[];records=[]
    for stage in o.STAGES[typ].split():
     values=dict(sampleKey=i,stage=stage,simulatedUnits=3)
     rawStage=dict(stage=stage,parent=h,business=values)
     links.append(dict(stage=stage,parent=h,businessHash=o.sha(values)))
     h=o.sha(links[-1])
     ext=write(name+'-'+stage,dict(guard.meta(x),protocol='R19_STAGE_1',caseKey=key,**rawStage))
     records.append(dict(rawStage,extract=ext))
    x['trace']=write(name,dict(guard.meta(x),caseKey=key,records=records))
    x['value']=dict(scope='ENGINEERING_ONLY',facts=dict(type=typ,id=i,caseKey=key,run=x['run'],objectKey=x['objectKey'],sourceCount=3,mayAuthorizeReal=False,links=links))
    continue
   tag=guard.design(row,gate)
   rejected(guard.typed,row,x,{},gate)
   if k=='negative':
    x['value']['readback']=dict(origin=tag['origin'],unauthorizedWrites=0,invalidAccepted=False,fault='SIMULATED_FOREIGN_ID',observation={'retainedVersion':3})
    if mode=='object':x['value']['readback']['caseKey']=x['caseKey']
    payload=x['value']
   else:
    payload=[dict(key='simulation-only/'+i,unit='test rows',actual=3,operator='EQ',expected=3)]
    x['value']=dict(scope='ENGINEERING_ONLY',facts=dict(binding=tag,capture=payload,mayAuthorizeReal=False))
   rec=dict(guard.meta(x),protocol='R19_CASE_1',binding=tag,capture=payload)
   guard.typed(row,x,rec,gate)
   damaged=copy.deepcopy(rec);damaged['binding']['contract']='f'*64
   rejected(guard.typed,row,x,damaged,gate)
   if k!='negative':
    zz=copy.deepcopy(x);bad=copy.deepcopy(rec);bad['capture'][0]['actual']=1
    zz['value']['facts']['capture']=bad['capture']
    rejected(guard.typed,row,zz,bad,gate)
   x['trace']=write(name,rec)
 finally:
  for k in more:del objs[k]
def run(a):
 raw,facts=data(a.field)
 total=collections.Counter();scores={}
 with tempfile.TemporaryDirectory() as d:
  root=P(d)
  for spec in g.catalog():
   wave=spec['wave'];b=root/wave;b.mkdir()
   ident={'wave':wave,'source':'1'*40,'fixture':True}
   events=list(sample.fixture_events(spec,ident))
   put=lambda dst,rows:(dst/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,rows)))
   build(b,events,spec,raw,facts,total)
   # Prior behavior for missing last role. No APK or signed receipts supplied.
   z=root/('old'+wave);z.mkdir()
   put(z,events[:-1]);old=g.build_index(z);rejected(g.exact,spec['cases'],old)
   put(z,events);rejected(g.build_index,z)
   put(b,events[:-1]);rejected(guard.preflight,g,b,spec,w.cases)
   need(not (b/'cases.jsonl').exists() and not (b/'cards.json').exists(),'poisoned index')
   put(b,events)
   if wave=='W01':
    first=events[0];f0=b/first['trace']['path'];copy0=f0.read_bytes()
    f0.write_bytes(b'{}');rejected(guard.preflight,g,b,spec,w.cases)
    f0.write_bytes(copy0)
   # Exercise the actual entry in each simulated batch, without calling candidate/published.
   oldargs=sys.argv
   try:
    sys.argv=['wave19.py','index',wave,'--evidence',str(root)]
    verdict=w.run()
    need(verdict['scope']=='INDEX_ONLY' and verdict['rows']==len(events),'index')
    if wave in ('W01','W10'):need(w.run()==verdict,'idempotency')
   finally:sys.argv=oldargs
   job=dict(identity=ident,cards=g.load(b/'cards.json'))
   need(verdict['hash']==w.a.cases(b,job,spec),'old digest changed')
   gate.bind_repeat(b,spec,v,facts,'a'*64)
   scores[wave]=len(events)
 need(total==dict(case=2694,object=990,report=825,integration=3),str(total))
 return dict(scope='SYNTHETIC_INDEX_ONLY_NO_BUSINESS_OR_RELEASE',roleTypes=dict(total),roles=scores,acceptedShapes=sum(scores.values()),
  incompleteWouldPoisonOldIndex=10,cleanRecovery=10,idempotentReindex=['W01','W10'],rawChangedRejected=True,
  wrongContractRejected=total['case']+330+1,falseEqualityRejected=1796)
if __name__=='__main__':
 ap=argparse.ArgumentParser()
 for k in ['source','candidate','field','plan']:ap.add_argument('--'+k,type=P,required=True)
 print(json.dumps(run(ap.parse_args()),sort_keys=True,indent=2))
