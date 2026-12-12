"""Audit the construction package and reproduce the pinned failures. Does not certify Android repairs."""
from pathlib import Path
import argparse,csv,gzip,hashlib,io,json,re,subprocess,sys,tempfile,zipfile
from collections import Counter
sys.dont_write_bytecode=True
R=Path(__file__).resolve().parents[1]
V=R.with_name(R.name[:-2]+'11'); B=R.with_name(R.name[:-2]+'10')
def need(flag,why):
    if not flag:raise ValueError(why)
def get(name,d=R):return json.loads((d/'audit'/(name+'.json')).read_text())
def sha(b):return hashlib.sha256(b).hexdigest()
def call(script,*args):
    cmd=[sys.executable,'-B',str(script),*map(str,args)]
    return json.loads(subprocess.check_output(cmd,text=True))
def verify(pack=True,src=None,field=None,scan=False,jni=None):
    if not __debug__:raise SystemExit("Run without -O")
    if pack:
        sums={}
        for line in (R/'SHA256SUMS').read_text().splitlines():
            h,n=line.split('  ',1)
            need(n not in sums and not Path(n).is_absolute() and '..' not in Path(n).parts and sha((R/n).read_bytes())==h,n)
            sums[n]=h
        need(set(sums)|{'SHA256SUMS'}=={p.relative_to(R).as_posix() for p in R.rglob('*') if p.is_file() and '__pycache__' not in p.parts},'file set')
        for md in R.rglob('*.md'):
            for link in re.findall(r'\[[^\]\n]*\]\(([^)\s]+)\)',md.read_text()):
                if link.startswith(('https://','http://')):continue
                name,_,anchor=link.partition('#')
                dest=(md.parent/name if name else md).resolve()
                need(dest.is_file() and dest.is_relative_to(R.parent),f'{md.name} -> {link}')
                if anchor:need(f'id="{anchor}"' in dest.read_text(),link)
    args=[]
    if src:args+=['--source',src]
    if field:args+=['--report',field]
    earlier=call(V/'tools/verify.py',*args);need(earlier['verified'],'previous')
    items=get('findings12');waves=get('waves12');cards=get('repair_cards',B)
    need(len(items)==len({i['id'] for i in items})==32,'items')
    need([w['wave'] for w in waves]==[f'W{i:02}' for i in range(1,11)],'waves')
    order=[c for w in waves for c in w['cards']]
    need(order==[c['id'] for c in cards]==[f'A{i:02}' for i in range(1,32)],'cards')
    need(sorted(i['id'] for i in items)==sorted(x for w in waves for x in w['rev12']),'new findings')
    need(sorted(i['id'] for i in get('findings10',B))==sorted(x for w in waves for x in w['rev10']),'10')
    need(sorted(i['id'] for i in get('findings11',V))==sorted(x for w in waves for x in w['primary']),'11')
    for w in waves:
        need(w['rev12']==[i['id'] for i in items if i['owner'] in w['cards'] and i['wave']==w['wave']],'primary')
        need(w['interfaces12']==[i['id'] for i in items if i['wave']!=w['wave'] and set(w['cards'])&set(i['readback'])],'cross')
        body=(R/'batches'/(w['wave']+'.md')).read_text()
        for n in w['rev12']+w['interfaces12']:need('['+n+']' in body,n)
    allpaths=set()
    for i in items:
        need(i['owner'] in order and set(i['readback'])<=set(order) and i['anchors'] and i['section'] in (R/'BATCHES.md').read_text(),i['id'])
        allpaths.update(a['path'] for a in i['anchors'])
    cov=get('report_coverage',B)
    for c in cov['checks']:
        need(c['domainOwner'] in order and (c['execution']!='READ_ERROR' or c['readFailureOwner']=='A02'),c['id'])
    for c in cov['metrics']:need(c['primary'] in order,c['id'])
    for r in ['scope12','routes12','field12','qa12','storage','learning','runtime','decision','charts','native12']:get(r)
    need(get('native12')['jniExports']==get('native_compile',V)['jniExports'],'JNI')
    need(get('scope12')['java']['all']['files']==4259 and get('scope12')['java']['all']['parse_errors']==0,'parse')
    for name,count in [('lines12',27704),('witness12',1409),('flags12',3228)]:
        with gzip.open(R/'audit'/(name+'.tsv.gz'),'rt') as f:need(sum(1 for _ in f)==count+1,name)
    result=dict(scope='REPAIR_PLAN_NOT_ANDROID_ACCEPTANCE',waves=len(waves),cards=len(order),added=len(items),earlier=earlier,
        paths12=len(allpaths),ranges12=sum(len(i['anchors']) for i in items),checks=len(cov['checks']),metrics=len(cov['metrics']),probes=[],rescanned=False)
    if field:
        for script,name in [('read_field_report','field294'),('reopen_research_294','research_294')]:
            need(call(B/'tools'/(script+'.py'),field)==get(name,B),script)
        result['catalog']=call(B/'tools/reopen_diagnostic_routes.py',field)
    if src:
        def read(a):
            b=(src/a['path']).read_bytes()
            need(hashlib.sha1(f'blob {len(b)}\0'.encode()+b).hexdigest()==a['blob'],a['path'])
            return b.decode().splitlines()
        for c in cards:
            for a in c['anchors']:need(a['selector'] in read(a)[a['line']-1],a)
        for i in items:
            for a in i['anchors']:
                lines=read(a)
                need(0<a['first']<=a['last']<=len(lines) and sha(('\n'.join(lines[a['first']-1:a['last']])).encode())==a['range_sha256'],a)
        with tempfile.TemporaryDirectory() as tmp:
            d=Path(tmp);fa=['--report',field] if field else [];inner=[]
            if field:
                with zipfile.ZipFile(field) as z:
                    (d/'inner.zip').write_bytes(z.read(next(n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip'))))
                inner=['--report',d/'inner.zip']
            for script,out,params in [
              ('runtime','runtime',[src]),('decision','decision',[src,'--jvm']),('storage','storage',[src,*fa]),
              ('learning','learning',[src,*inner]),('charts','charts',['--source',src,*fa]),
              ('release','qa12',['--source',src,*fa]),('field12','field12',[src]+([field] if field else []))]:
                replay=call(R/'tools'/(script+'.py'),*params)
                expected=get(out)
                if not field:
                    if out=='storage':
                        for v in expected.values():v.pop('field294',None)
                    if out=='charts':expected={k:v for k,v in expected.items() if k not in {'field294','field_294','294'}}
                    if out=='qa12':expected.pop('QA12-1_294')
                    if out=='field12':expected.pop('phone')
                need(replay==expected,script+' changed keys '+str([k for k in set(replay)|set(expected) if replay.get(k)!=expected.get(k)]))
                result['probes'].append(script)
            if scan:
                for name in ('scope12','routes12'):subprocess.run([sys.executable,'-B',str(R/'tools'/(name+'.py')),str(src),tmp],stdout=subprocess.DEVNULL,check=True)
                for name in ['lines12.tsv.gz','flags12.tsv.gz','java12.tsv','sites12.tsv.gz','witness12.tsv.gz','scope12.json','routes12.json']:
                    readfile=lambda path:gzip.decompress(path.read_bytes()) if name.endswith('.gz') else path.read_bytes()
                    need(readfile(d/name)==readfile(R/'audit'/name),name)
                result['rescanned']=True
            if jni:
                subprocess.run([sys.executable,'-B',str(V/'tools/native_compile.py'),str(src),'--jni-include',str(jni),'--out',str(d/'native.json')],check=True)
                n=json.loads((d/'native.json').read_text())
                for k in ['units','files','jniExports']:need(n[k]==get('native12')[k],k)
                result['native_units']=n['units']
    result['verified']=True
    return result
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    for k in ['source','report','jni']:p.add_argument('--'+k,type=Path)
    p.add_argument('--scan',action='store_true')
    a=p.parse_args()
    if (a.scan or a.jni) and not a.source:p.error('--source required for --scan and --jni')
    print(json.dumps(verify(True,a.source,a.report,a.scan,a.jni),indent=2))
