"""Additional structural checks, no device, semantic or release success inferred."""
import copy,math,tempfile,shutil
from pathlib import Path
def need(v,m):
 if not v:raise ValueError('CAPTURE19 '+m)
def meta(x):return {k:x[k] for k in ('identity','id','owner','kind','entry','objectKey','run')}
def group(row):
 t=row['key'].removeprefix('FINAL/')
 if t.startswith(('CHECK/','METRIC/')):return 'report'
 if t.startswith('OBJECT/'):return 'object'
 if t=='XR04':return 'integration'
 return 'case'
def design(row,gate):
 return {'origin':row.get('origin',row['key']),'producer':row.get('producer',row['owner']),
         'reviewer':row.get('reviewer',row['owner']),'contract':gate.sha(gate.canonical(row))}
def good(v):
 if type(v) in (int,float):return type(v)==int or math.isfinite(v)
 if type(v)==str:return bool(v.strip())
 if type(v)==bool:return True
 if type(v)==list:return bool(v) and all(good(x) for x in v)
 if type(v)==dict:return bool(v) and all(k.strip() and good(x) for k,x in v.items())
 return False
def measurable(d):
 return type(d)==dict and good(d) and any(k.lower() not in ('id','key','observed','n','count','ok','pass','state','success','status','outcome','verdict','fixture','name','stage') for k in d)
def typed(row,x,record,gate):
 """One normalized capture from the role itself. Identical run, independently collected."""
 i=x['id'];tag=design(row,gate)
 need(record.get('protocol')=='R19_CASE_1' and gate.same(record.get('binding'),tag) and
      all(gate.same(record.get(k),v) for k,v in meta(x).items()),'role / contract '+i)
 v=x['value']
 if x['kind']=='negative':
  b=v['readback']
  need(gate.same(record['capture'],v) and b.get('origin')==tag['origin'] and b.get('invalidAccepted') is False
       and type(b.get('unauthorizedWrites'))==int and b['unauthorizedWrites']==0 and type(b.get('fault'))==str and b['fault'].strip()
       and measurable(b.get('observation')),'negative '+i)
  return
 a=record['capture']
 need(v.get('scope')=='ENGINEERING_ONLY' and v['facts'].get('mayAuthorizeReal') is False and
      gate.same(v['facts'].get('binding'),tag) and gate.same(v['facts'].get('capture'),a),'case projection '+i)
 need(type(a)==list and a,'empty '+i)
 seen=set()
 for p in a:
  key=p['key'];unit=p['unit']
  need(type(key)==str and key.strip() and key not in seen and type(unit)==str and unit.strip(),'sample '+i)
  seen.add(key)
  # Do not let JSON true equal 1, or omit zero-valued measurements.
  obs,expected,op=p['actual'],p['expected'],p['operator']
  need(good(obs) and good(expected) and type(obs)==type(expected),'value '+i)
  if op=='EQ':passed=gate.same(obs,expected)
  elif op in ('LE','GE'):
   need(type(obs) in (int,float),'quantity '+i)
   passed=obs<=expected if op=='LE' else obs>=expected
  else:raise ValueError('unknown operator '+i)
  need(passed,'assertion failed '+i)
def enforce(base,job,spec,v,gate):
 g=v.g;by={x['key']:x for x in spec['cases']};counter=0
 for x in g.lines(base/'observations.jsonl'):
  row=by[x['id']];mode=group(row)
  if mode=='report' or (mode=='integration' and x['kind']!='negative'):continue
  record=gate.parse(g.legacy.read_ref(base,x['trace'],None,json_body=False).read_bytes())
  need(type(record)==dict,'trace must be JSON '+x['id'])
  if mode!='object' or x['kind']=='negative':typed(row,x,record,gate)
  else:
   for st in record['records']:
    raw=gate.parse(g.legacy.read_ref(base,st['extract'],None,json_body=False).read_bytes())
    need(type(raw)==dict and raw.get('protocol')=='R19_STAGE_1' and
         all(gate.same(raw.get(k),val) for k,val in meta(x).items()) and raw.get('caseKey')==x['caseKey'],'stage identity')
    need(raw['stage']==st['stage'] and raw['parent']==st['parent'] and measurable(raw['business']) and gate.same(raw['business'],st['business']),'unbacked stage '+x['id'])
  counter+=1
 return counter

def preflight(g,base,spec,check):
 """Validate in a disposable index before publishing immutable fragments, cards or cases."""
 read=g.legacy.read_ref
 with tempfile.TemporaryDirectory() as d:
  tmp=Path(d).resolve()
  shutil.copyfile(base/'observations.jsonl',tmp/'observations.jsonl')
  def ref(root,r,*a,**kw):
   if Path(root)==tmp and not (tmp/r['path']).is_file():return read(base,r,*a,**kw)
   return read(root,r,*a,**kw)
  try:
   g.legacy.read_ref=ref
   rows=g.build_index(tmp);g.exact(spec['cases'],rows)
   need(rows[0]['identity']['wave']==spec['wave'],'wave')
   h=check(tmp,dict(identity=rows[0]['identity'],cards=g.load(tmp/'cards.json')),spec)
   for p in tmp.rglob('*'):
    if p.is_file():
     dest=base/p.relative_to(tmp)
     if dest.exists():need(g.digest(p)==g.digest(dest),'index changed '+dest.name)
   return h
  finally:g.legacy.read_ref=read
