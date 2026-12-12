"""Recheck each physical source line, AST slice and SQL expression, without reusing a stored file count."""
import csv, gzip, hashlib, io, json, re, struct, subprocess, sys, tempfile
from collections import Counter, defaultdict
from pathlib import Path
import xml.etree.ElementTree as ET
here=Path(__file__).resolve().parent
prior=here.parents[1]/"STARCORE_R34_4_FIELD294_REV11"
sys.path.insert(0,str(prior/"tools"))
from scan_source import REV, save_tsv
def tab(name):
    with gzip.open(prior/'audit'/(name+'.tsv.gz'),'rt',encoding='utf8') as f:
        yield from csv.DictReader(f,delimiter='\t')
def sha(data):return hashlib.sha256(data).hexdigest()
def check(ok,why):
    if not ok:raise ValueError(why)
def run(src,out):
    out.mkdir(parents=True,exist_ok=True)
    files={r['path']:r for r in tab('all_paths')}
    git=subprocess.check_output(['git','-C',str(src),'ls-tree','-rz',REV])
    tree={b.split(b'\t',1)[1].decode():b.split(b'\t',1)[0].decode().split()[-1] for b in git.split(b'\0') if b}
    check(tree=={p:r['git_blob'] for p,r in files.items()},'base tree')
    sql=defaultdict(list)
    for v in tab('sql_call_sites'):sql[v['path']].append(v)
    suspicious=re.compile('[\u061c\u200e\u200f\u202a-\u202e\u2066-\u2069\u200b\u2060\ufffd\ufeff\x00-\x08\x0b\x0c\x0e-\x1f\x7f]')
    counts=Counter()
    summary=[['path','rows','longest_line_cp','empty_or_blank','flags','sql_ranges','framed_lines_sha256']]
    signs=[['path','line','column_in_codepoints','value']]
    for p,f in files.items():
        raw=(src/p).read_bytes()
        check(sha(raw)==f['sha256'] and hashlib.sha1(f'blob {len(raw)}\0'.encode()+raw).hexdigest()==tree[p],p)
        counts.update(files=1,bytes=len(raw))
        if f['encoding'] not in ('utf8','empty'):
            summary.append([p,'','','','','',f['encoding']]);continue
        txt=raw.decode('utf8');d=hashlib.sha256();maximum=blank=issues=0
        check(len(txt)==int(f['unicode_codepoints']),p)
        lines=txt.replace('\r\n','\n').replace('\r','\n').split('\n')
        if lines[-1]=='':lines.pop()
        check(len(lines)==int(f['physical_lines']),p)
        for i,line in enumerate(lines,1):
            span=line.encode('utf8')
            d.update(struct.pack('>II',i,len(span)));d.update(span)
            maximum=max(maximum,len(line));blank+=int(not line.strip())
            for hit in suspicious.finditer(line):
                signs.append([p,i,hit.start()+1,'U+%04X'%ord(hit.group())]);issues+=1
        for s in sql.get(p,()):
            check(sha(raw[int(s['byte_start']):int(s['byte_end_exclusive'])])==s['expression_sha256'],p+' SQL')
        if p.startswith('app/') and p.endswith('.xml'):
            ET.fromstring(raw);counts['xml']+=1
        summary.append([p,len(lines),maximum,blank,issues,len(sql.get(p,())),d.hexdigest()])
        counts.update(lines=len(lines),codepoints=len(txt),text=1,flags=issues,sql=len(sql.get(p,())))
        if p.startswith('app/'): counts.update(app_flags=issues,app_lines=len(lines),app_codepoints=len(txt))
    save_tsv(out/'lines12.tsv.gz',summary); save_tsv(out/'flags12.tsv.gz',signs)
    java=[n for n in files if n.endswith('.java')]
    with tempfile.TemporaryDirectory() as t:
        names=Path(t)/'java-paths'
        names.write_text('\n'.join(java)+'\n')
        subprocess.run(['java','-Xmx1200m',str(here/'JavaScan12.java'),str(src),str(out),str(names)],check=True)
    with open(out/'java12.tsv') as f:
        inv={x.pop('path'):Counter({k:int(v) for k,v in x.items() if k!='path'}) for x in csv.DictReader(f,delimiter='\t')}
    check(set(java)==set(inv),'java inventory')
    stats=defaultdict(Counter)
    for n,row in inv.items():
        for group in ['all', 'app' if n.startswith('app/') else 'external', 'product' if n.startswith(('app/build/','app/src/main/')) else 'other']:
            stats[group].update(row); stats[group]['files']+=1
    assets=src/'app/src/main/assets'
    golden=(assets/'r27/golden_512.bin').read_bytes()
    check(sha(golden) in (src/'app/src/main/java/com/ethk3/novaonepro/strategyv2/SemanticAbiR27.java').read_text(),'golden hash')
    magic,n=struct.unpack('>4sI',golden[:8]);check(magic==b'R27G' and len(golden)==8+18*n,'golden length')
    good=list(range(1,11))
    check(all(sorted(row[1:])==good for row in struct.iter_unpack('>q10B',golden[8:])),'golden numbers')
    with gzip.open(assets/'history_seed.csv.gz','rt',encoding='utf8') as f:seed=list(csv.DictReader(f))
    a=[x['period'] for x in seed]
    result=dict(source=REV,scan=counts,java=stats,assets=dict(golden_rows=n,golden_sha256=sha(golden),seed_rows=len(seed),unique_periods=len(set(a)),seed_first=a[0],seed_last=a[-1],
        invalid_number_rows=sum(sorted(map(int,x['open_number'].split(',')))!=good for x in seed),
        irregular_wall_intervals=sum(int(y['open_time_utc_ms'])-int(x['open_time_utc_ms'])!=60000 for x,y in zip(seed,seed[1:])),
        early_fetch_rows=sum(int(x['fetch_time'])<int(x['open_time_utc_ms']) for x in seed)))
    (out/'scope12.json').write_text(json.dumps(result,indent=2,sort_keys=True)+'\n')
    return result
if __name__=='__main__':print(json.dumps(run(Path(sys.argv[1]),Path(sys.argv[2]))))
