"""Offline, read-only content inventory. Run in a clean Git checkout using python3 -I."""
import csv,hashlib,subprocess,sys,io,pathlib,gzip,zipfile,xml.etree.ElementTree as ET,json,re,collections
P=pathlib.Path
def git(*args): return subprocess.check_output(['git',*args])
def sha(b):return hashlib.sha256(b).hexdigest()
def scan(name,b):
    suffix=P(name).suffix.lower()
    typ='OPAQUE'; verdict='BYTES';info=''; lines=cps=0
    if re.search(r'(?i)(sealed|keystore|\.jks$|\.pem$|\.p12$)',name):return 'PROTECTED','DIGEST_ONLY',0,0,''
    if not b:return 'EMPTY','EMPTY',0,0,''
    try:
        if suffix=='.gz' or b.startswith(b'\x1f\x8b'):
            typ='GZIP'
            with gzip.open(io.BytesIO(b),'rb') as z:
                n=0; h=hashlib.sha256()
                while True:
                    chunk=z.read(1048576)
                    if not chunk:break
                    n+=len(chunk);h.update(chunk)
                    if n>536870912:return typ,'LIMIT',0,0,''
                info='bytes=%s sha256=%s'%(n,h.hexdigest());verdict='CRC_OK'
        elif suffix in ('.zip','.apk','.jar','.aar') or b.startswith(b'PK\x03\x04'):
            typ='ZIP'
            with zipfile.ZipFile(io.BytesIO(b))as z:
                n=sum(x.file_size for x in z.infolist());info='members=%s bytes=%s'%(len(z.infolist()),n)
                verdict='LIMIT' if n>536870912 else 'CRC_OK' if z.testzip() is None else 'BAD_CRC'
        elif suffix=='.class':
            typ='CLASS';verdict='HEADER_OK' if b.startswith(b'\xca\xfe\xba\xbe') and len(b)>=10 else 'BAD_CLASS';info='major=%d'%int.from_bytes(b[6:8],'big')
        elif b'\0' not in b:
            try:s=b.decode('utf8')
            except UnicodeError:return 'BINARY_OR_OTHER_ENCODING','BYTES',0,0,''
            if s.encode()!=b:raise RuntimeError()
            typ='TEXT';lines=s.count('\n')+int(not s.endswith('\n'));cps=len(s);verdict='ROUNDTRIP'
            s=s.removeprefix('\ufeff')
            if suffix=='.json':
                typ='JSON';obj=json.loads(s);verdict='PARSED';info=type(obj).__name__
            elif suffix in ('.ndjson','.jsonl'):
                typ='JSONL';n=0
                for line in s.splitlines():
                    if line.strip():json.loads(line);n+=1
                info='records=%s'%n;verdict='PARSED' if n else 'BLANK'
            elif suffix=='.xml':
                typ='XML'
                if '<!ENTITY' in s:return typ,'DECLARATION',lines,cps,''
                root=ET.fromstring(b);verdict='PARSED'
                if root.tag in ('testsuite','testsuites'):
                    typ='TEST_XML';info='cases=%s failures=%s errors=%s skipped=%s'%tuple(sum(1 for _ in root.iter(tag))for tag in ('testcase','failure','error','skipped'))
            elif suffix in ('.csv','.tsv'):
                typ='TABLE';csv.field_size_limit(64*1024*1024)
                hist=collections.Counter(len(x) for x in csv.reader(io.StringIO(s,newline=''),delimiter=',' if suffix=='.csv' else '\t',strict=True)if x)
                verdict='RECTANGLE' if len(hist)==1 else 'CHECK_WIDTH';info='rows=%d widths=%d'%(sum(hist.values()),len(hist))
            elif suffix in ('.diff','.patch'):
                typ='PATCH';info='hunks=%s'%len(re.findall('^@@ ',s,re.M))
            elif suffix in ('.log','.txt','.out'):
                typ='LOG_TEXT';info='failure_markers=%s'%len(re.findall(r'(?im)^(?:FAILURE:|BUILD FAILED\b|FATAL EXCEPTION:|Exception in thread |Traceback \(most recent call last\):|[0-9]+ tests completed, [1-9]\d* failed)',s))
    except Exception as ex:
        verdict='CHECK_FORMAT';info=type(ex).__name__+' line='+str(getattr(ex,'lineno',getattr(ex,'position',(None,))[0]))
    return typ,verdict,lines,cps,info
def main(tree,out):
    if git('rev-parse','HEAD^{tree}').decode().strip()!=tree:raise ValueError('tree')
    entries=git('ls-tree','-rz','--full-tree','HEAD').rstrip(b'\0').split(b'\0')
    with open(out,'x',encoding='utf8',newline='')as f,subprocess.Popen(['git','cat-file','--batch'],stdin=subprocess.PIPE,stdout=subprocess.PIPE)as p:
        w=csv.writer(f,delimiter='\t',lineterminator='\n');w.writerow('path mode gitObject bytes sha256 format verdict lines codepoints detail'.split());cache={}
        for entry in entries:
            a,n=entry.split(b'\t',1);mode,kind,k=a.decode().split();name=n.decode()
            if kind!='blob':raise ValueError('non-blob')
            key=(k,P(name).suffix,name if 'sealed' in name else '')
            if key not in cache:
                p.stdin.write(k.encode()+b'\n');p.stdin.flush()
                h,t,z=p.stdout.readline().split();b=p.stdout.read(int(z))
                if (p.stdout.read(1)!=b'\n' or len(b)!=int(z) or h.decode()!=k or t!=b'blob' or hashlib.sha1(b'blob '+z+b'\0'+b).hexdigest()!=k):raise ValueError('object')
                cache[key]=(len(b),sha(b),*scan(name,b))
            w.writerow([name,mode,k,*cache[key]])
        p.stdin.close()
        if p.wait():raise ValueError('git')
    print('tree',tree,'paths',len(entries),'receipt',sha(P(out).read_bytes()))
if __name__=='__main__':main(*sys.argv[1:])
