"""Diff original locations against the *exact* isolated candidate. Never infer business coverage from a diff."""
from pathlib import Path as P
import sys,json,hashlib,subprocess as sp,re,collections
D=P(__file__).resolve().parents[1];OLD=D.with_name("STARCORE_R34_4_FIELD294_REV18")
def need(x,s):
 if not x:raise ValueError(s)
def digest(b):return hashlib.sha256(b).hexdigest()
def compact(x):return json.dumps(x,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()
def blob(b):return hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()
def identity(wave,x):
 return digest(compact([wave,x['key'],x['path'],x['blob'],x.get('first',x.get('line')),x.get('last',x.get('line')),x.get('selector')]))
def mapline(lines,changes,n):
 shift=0
 for a,old,b,new in changes:
  if old==0:
   if a<n:shift+=new
   continue
  if a>n:break
  if a<=n<a+old:return (b,b+new-1) if new else (max(1,b),min(len(lines),b+1))
  shift+=new-old
 return (n+shift,n+shift)
def main(base,trial):
 mappings={};files={};weights=collections.Counter();total=0
 for i in range(1,11):
  wave='W%02d'%i
  rows=json.loads(sp.check_output([sys.executable,'-B',OLD/'tools/wave18.py','work',wave,'--source',trial]))['anchors']
  for x in rows:
   if x.get('state')!='REMAP_REQUIRED':continue
   total+=1;path=x['path']
   if path not in files:
    s=base/path;t=trial/path;before=s.read_bytes();after=t.read_bytes()
    need(blob(before)==x['blob'] and blob(after)==x['currentBlob'],'source drift '+path)
    diff=sp.run(['git','diff','--no-index','--no-ext-diff','--no-textconv','--diff-algorithm=myers','--no-indent-heuristic','--unified=0','--',s,t],stdout=sp.PIPE)
    need(diff.returncode==1,'different source required')
    edits=[tuple(int(v or 1) for v in k)for k in re.findall(r'^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@',diff.stdout.decode(),re.M)]
    need(edits,'no hunks')
    files[path]=before.decode().splitlines(),after.decode().splitlines(),edits
   old,new,edits=files[path]
   a,b=x.get('first',x.get('line')),x.get('last',x.get('line'))
   m=mapline(new,edits,a)[0];n=mapline(new,edits,b)[1]
   need(1<=a<=b<=len(old) and 1<=m<=n<=len(new),x['key'])
   pre=digest('\n'.join(old[a-1:b]).encode());post=digest('\n'.join(new[m-1:n]).encode())
   need(pre==x.get('range_sha256',x.get('line_sha256',pre)),'prior anchor digest '+x['key'])
   grade='REVIEW_EDIT' if pre!=post else ('SAME_SLICE' if a==m else 'MOVED_SLICE')
   weights[grade]+=1
   key=identity(wave,x)
   info=dict(wave=wave,key=x['key'],path=path,baseBlob=x['blob'],candidateBlob=x['currentBlob'],prior=[a,b],suggested=[m,n],oldHash=pre,proposedHash=post,review=grade)
   need(key not in mappings or mappings[key]==info,'ambiguous anchor')
   mappings[key]=info
 need(total==322 and len(files)==46,'anchor counts')
 return dict(scope='CANDIDATE_LOCATIONS_ONLY_NOT_SIGNOFF',counts=weights,files=len(files),references=total,index=mappings)
def attach(result):
 mapping=json.loads((D/'audit/anchors.json').read_text())['index']
 for x in result['anchors']:
  if x.get('state')!='REMAP_REQUIRED':continue
  row=mapping.get(identity(result['wave'],x))
  if row and row['candidateBlob']==x.get('currentBlob'):x['review19']=row
if __name__=='__main__':print(json.dumps(main(P(sys.argv[1]),P(sys.argv[2])),sort_keys=True,ensure_ascii=False,indent=1))
