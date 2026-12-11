"""Audit the actual bytecode of the pinned production Java sources on API 36, using JDK 21."""
import argparse
from collections import Counter, defaultdict, deque
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import subprocess
import sys
import tempfile
from xml.etree import ElementTree as ET
sys.dont_write_bytecode = True
import test_compiler_path as build

def summarize(repo, work, classes, output, raw_output=None):
    calls = work / 'calls.tsv'
    source = Path(__file__).resolve().with_name('MethodCallAudit.java')
    subprocess.run(['java', '--add-exports', 'java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED',
                    str(source), str(classes), str(calls)], check=True)
    prefix = 'app/src/main/java/'
    prod = set(subprocess.check_output(['git','-C',str(repo),'ls-tree','-r','--name-only',build.REV,'--',prefix]).decode().splitlines())
    prod = {p for p in prod if p.endswith('.java')} | {str(build.SEMANTICS)}
    known = {p.removeprefix(prefix) if p.startswith(prefix) else p.split('/r967/',1)[1]:p for p in prod}
    owners, counts, inbound, outbound = {}, defaultdict(Counter), defaultdict(set), defaultdict(set)
    raw = calls.read_bytes()
    for line in raw.decode().splitlines():
        r = line.split('\t')
        if r[0]=='S':
            path = r[1].rsplit('/',1)[0]+'/'+r[2]
            if path in known:
                owners[r[1]]=known[path]
                counts[known[path]]['classes']+=1
    for line in raw.decode().splitlines():
        r = line.split('\t')
        src = owners.get(r[1])
        if not src: continue
        if r[0]=='M': counts[src]['methods']+=1
        if r[0]=='C':
            counts[src]['call_sites']+=1
            tgt=owners.get(r[4])
            if tgt:
                counts[src]['product_sites']+=1
                if tgt!=src:
                    outbound[src].add(tgt)
                    inbound[tgt].add(src)
    manifest=subprocess.check_output(['git','-C',str(repo),'show',build.REV+':app/src/main/AndroidManifest.xml'])
    ns='{http://schemas.android.com/apk/res/android}'
    roots={}
    for elem in ET.fromstring(manifest).iter():
        if elem.tag not in {'application','service','provider','receiver','activity'}: continue
        name=elem.get(ns+'name','')
        if not name: continue
        key=('com.ethk3.novaonepro'+name if name.startswith('.') else name).replace('.','/')
        if key not in owners: raise ValueError('unresolved manifest component '+key)
        roots[owners[key]]=elem.tag
    seen=defaultdict(set)
    for root in sorted(roots):
        reached={root}
        q=deque([root])
        while q:
            p=q.popleft()
            for t in outbound[p]-reached:
                reached.add(t)
                q.append(t)
        for t in reached: seen[t].add(Path(root).stem)
    buf=io.StringIO()
    writer=csv.writer(buf,delimiter='\t',lineterminator='\n')
    writer.writerow(['source','compiled_classes','declared_methods','call_sites','product_call_sites','incoming_source_count','outgoing_source_count','manifest_component','manifest_roots_via_file_call_edges'])
    for p in sorted(prod):
        if counts[p]['classes']==0: raise ValueError('missing product class mapping '+p)
        writer.writerow([p,*[counts[p][k] for k in ('classes','methods','call_sites','product_sites')],len(inbound[p]),len(outbound[p]),roots.get(p,''),','.join(sorted(seen[p]))])
    output.mkdir(parents=True,exist_ok=True)
    # gzip mtime and header are fixed. The uncompressed digest is independent of zlib releases.
    data=buf.getvalue().encode()
    (output/'product_bytecode.tsv.gz').write_bytes(gzip.compress(data,mtime=0))
    if raw_output: raw_output.write_bytes(gzip.compress(raw,mtime=0))
    totals=sum(counts.values(),Counter())
    result=dict(totals,product_files=len(prod),manifest_components=len(roots),cross_file_edges=sum(map(len,outbound.values())),
        without_manifest_file_call_path=sum(not seen[p] for p in prod),source_commit=build.REV,java_spec='JDK 21',
        table_sha256=hashlib.sha256(data).hexdigest())
    (output/'product_bytecode_summary.json').write_text(json.dumps(result,indent=2,sort_keys=True)+'\n')
    print(json.dumps(result))

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    for k in ('source','output','android-jar','classes','raw-output'):p.add_argument('--'+k,type=Path,required=k in ('source','output'))
    a=p.parse_args()
    repo=a.source.resolve()
    with tempfile.TemporaryDirectory() as tmp:
        work=Path(tmp)
        if a.classes:
            classes=a.classes.resolve()
        else:
            if not a.android_jar or hashlib.sha256(a.android_jar.read_bytes()).hexdigest()!='d9eb9da824d9e247a352f570f01e1169e725b2954bca9e283a71786c59b59f9a':
                p.error('supply the audited API 36 android.jar')
            if subprocess.check_output(['git','-C',str(repo),'rev-parse','HEAD']).decode().strip()!=build.REV:
                p.error('expected a checkout of '+build.REV)
            if subprocess.run(['git','-C',str(repo),'diff','--quiet','HEAD','--','app']).returncode:
                p.error('app has tracked local changes')
            (work/'app').symlink_to(repo/'app',target_is_directory=True)
            files=sorted((work/build.APP).rglob('*.java'))
            classes=work/'classes'
            classes.mkdir()
            build.javac([*files,work/build.SEMANTICS,*build.generated_build_names(work,files)],str(a.android_jar.resolve()),classes,work)
        summarize(repo,work,classes,a.output,a.raw_output)
