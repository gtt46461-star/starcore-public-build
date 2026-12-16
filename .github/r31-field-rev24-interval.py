"""Check the exact hashes of archived 294-window artifacts and their ZIP members.
The runner never executes, prints, or republishes the payload or its filenames.
"""
from pathlib import Path
from tempfile import TemporaryFile, TemporaryDirectory
import os,sys,zipfile,hashlib,json,collections,subprocess
os.umask(0o077)
anchors=[
  [
    15978065558,
    669230198,
    "dde4034c73f9ec14e8c90961830ea2c74012f9ccec04863fea43851b36b9c9b1"
  ],
  [
    15976101495,
    33862481,
    "f2c13d8e22b905d8ce7f0b818c42221bd22e2cb8fa5a80e08454bfd70917114b"
  ],
  [
    15975484043,
    38075493,
    "43ebf733239d687fb53ed5bf96fbc4b5fb8a39041891382fe67f5846fcd7b632"
  ],
  [
    15975115841,
    33862786,
    "8a3a31e55e2796e9c50526a4b7bd5a64b704912a0706f7317831d91318b98d8f"
  ],
  [
    15974522841,
    38073847,
    "509dc6b57654b734c4d2226d2d07416ebc25a126c6ecf647ad9433650779f40b"
  ],
  [
    15972626045,
    428528127,
    "7ed4a71bd06d13b213409b3ece061b17306af51b3b778b409ccdd93f2879049d"
  ],
  [
    15970163998,
    38075886,
    "408314a0341f76225829874a3cb8c610622a8da9d193ba69dbe9cfc235cc6b66"
  ],
  [
    15970014429,
    33862691,
    "cbb2d10c5b1c756e16a58c98927450584bdc2b1e7a64b2e1f4a3ee2750eb8506"
  ]
]
wanted='48c1b62a1be870b4618293343b2e8f60370219e9763bafae5c90e83bc2b39264'
out=Path('interval')
def consume(reader):
 h=hashlib.sha256();n=0
 b=reader.read(4096)
 hold=None
 if b.startswith((b'PK\x03\x04',b'PK\x05\x06')):hold=TemporaryFile(dir='/tmp')
 while b:
  h.update(b);n+=len(b)
  if hold:hold.write(b)
  b=reader.read(524288)
 return n,h.hexdigest(),hold
def check(x,p):
 id,size,expected=x
 c=collections.Counter();digest=hashlib.sha256()
 def persist(f):
  c['match']+=1
 def visit(f,d):
  assert d<=7
  if not zipfile.is_zipfile(f):c['nonZipPK']+=1;return
  c['archives']+=1
  with zipfile.ZipFile(f) as z:
   for zi in z.infolist():
    if zi.is_dir():continue
    if zi.flag_bits & 1:c['encrypted']+=1;continue
    if zi.file_size>640_000_000 or c['total']+zi.file_size>8_000_000_000:
     c['outsize']+=1;continue
    with z.open(zi) as r:n,h,sub=consume(r)
    assert n==zi.file_size
    digest.update(bytes.fromhex(h));c['members']+=1;c['total']+=n
    if h==wanted:
     assert sub
     persist(sub)
    if sub:
     with sub:visit(sub,d+1)
 assert p.is_file() and p.stat().st_size==size
 with p.open('rb')as f:
  assert hashlib.file_digest(f,'sha256').hexdigest()==expected
  if expected==wanted:persist(f)
  visit(f,0)
 assert c['archives']>=1
 obj=dict(id=id,outer=expected,bytes=size,expected=wanted,hits=c['match'],counts=dict(c),aggregate=digest.hexdigest())
 new=out/(str(id)+'.json')
 if new.exists():assert json.loads(new.read_bytes())==obj
 else:
  with new.open('x') as w:json.dump(obj,w,sort_keys=True);w.write('\n')
 print(id,dict(c),flush=True)

if __name__=='__main__':
 out.mkdir()
 for row in anchors:
  with TemporaryDirectory() as tmp:
   f=Path(tmp)/"archive.zip"
   with f.open("xb") as sink:
    done=subprocess.run(["gh","api","repos/gtt46461-star/starcore-public-build/actions/artifacts/%d/zip"%row[0]],
      stdout=sink,stderr=subprocess.DEVNULL,timeout=420)
   if done.returncode: raise RuntimeError("Artifact read unavailable %s"%row[0])
   try:check(row,f)
   except Exception as exc:raise RuntimeError("Incomplete digest read %s %s"%(row[0],type(exc).__name__)) from None
 rows=[json.loads((out/(str(r[0])+'.json')).read_text()) for r in anchors]
 report=dict(ids=rows,run=int(os.environ['GITHUB_RUN_ID']),control=os.environ['GITHUB_SHA'],expected=wanted)
 Path('interval.json').write_text(json.dumps(report,sort_keys=True)+'\n')
