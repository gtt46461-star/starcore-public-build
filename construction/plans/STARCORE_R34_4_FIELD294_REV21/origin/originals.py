"""Read only fixed Git blobs. No checkout, extraction to shared storage, or external scripts."""
import argparse,hashlib,json,io,subprocess as sp,zipfile
from pathlib import Path as P
D=P(__file__).resolve().parent
BASE='850cca8100e404f0871d794d5a035bab82856e7e'
def check(t,k):
 if not t:raise ValueError(k)
def h(b):return hashlib.sha256(b).hexdigest()
def assemble(repo,out):
 records=[]
 def get(path):
  raw=sp.check_output(['git','-C',repo,'show',BASE+':'+path])
  oid=hashlib.sha1(('blob %d\0'%len(raw)).encode()+raw).hexdigest()
  records.append(dict(path=path,git=oid,sha256=h(raw),bytes=len(raw)))
  return raw
 def store(code,data):
  with zipfile.ZipFile(io.BytesIO(data)) as z:
   check(z.testzip() is None and len(set(z.namelist()))==len(z.namelist()),'outer archive')
   paths=[x for x in z.namelist() if x.endswith('/STARCORE_FULL_REPORT.zip')]
   check(len(paths)==1,'report selection')
   raw=z.read(paths[0])
   with zipfile.ZipFile(io.BytesIO(raw)) as a:
    check(a.testzip() is None and len(set(a.namelist()))==len(a.namelist()),'original crc')
    body=a.read('R30_REPORT.json')
    receipt=json.loads(a.read('R31_SEMANTIC_RECEIPT.json'))
    check(receipt['reportSha256']==h(body),'receipt')
    reports[code]=dict(outer=h(data),report=h(body),inner=h(raw),members=len(a.namelist()),commit=json.loads(body)['snapshotWatermark']['sourceCommit'])
  (out/(code+'.zip')).write_bytes(data)
 reports={}
 doc=json.loads((D/'inventory.json').read_bytes())
 for code,path in doc['plain'].items():store(code,get(path))
 for code,path in doc['split'].items():
  index=json.loads(get(path))
  pieces=[]
  for i,x in enumerate(index['parts'],1):
   check(x.get('part',i)==i,'order')
   b=get(str(P(path).parent/x['path']))
   check(h(b)==x['sha256'] and len(b)==x.get('bytes',x.get('size_bytes')),'part digest')
   pieces.append(b)
  raw=b''.join(pieces)
  check(h(raw)==index.get('sha256',index.get('original_sha256')),'package')
  if code=='211':
   with zipfile.ZipFile(io.BytesIO(raw)) as z:
    check(z.testzip() is None,'package crc')
    candidates=[p for p in z.namelist() if p.endswith('/ORIGINAL_DIAGNOSTIC_211.zip')]
    check(len(candidates)==1,'211 selector')
    raw=z.read(candidates[0])
  store(code,raw)
 check(set(reports)=={'870c','89d1','fabe','9325','173','0a0f','211'},'list')
 return dict(commit=BASE,sources=records,archives=reports)
if __name__=='__main__':
 p=argparse.ArgumentParser();p.add_argument('--repo',required=True,type=P);p.add_argument('--out',type=P,required=True)
 a=p.parse_args()
 a.out.mkdir(mode=0o700,parents=False,exist_ok=False)
 print(json.dumps(assemble(a.repo.resolve(),a.out),sort_keys=True,indent=2))
