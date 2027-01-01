"""Rebuild exact app byte/character/line offsets. Read-only, no code execution."""
from pathlib import Path
from hashlib import sha256,sha1
from collections import defaultdict,Counter
import argparse,csv,xml.etree.ElementTree as xml,json,re,subprocess,sys,os
BOM=b'\xef\xbb\xbf'
def need(test,reason):
    if not test: raise ValueError(reason)
def blob(raw):
    return sha1(b'blob %d\0'%len(raw)+raw).hexdigest()
def sources(root,git):
    if git:
        table=subprocess.check_output(['git','-C',str(root),'ls-tree','-r','-z','--full-tree','HEAD','--','app/'])
        for row in table.split(b'\0'):
            if not row:continue
            meta,key=row.split(b'\t',1)
            mode,kind,sha=meta.decode().split()
            need(kind=='blob' and mode in {'100644','100755'},'special object requires separate review')
            yield key.decode('utf-8'),sha
    else:
        for f in sorted((root/'app').rglob('*')):
            need(not f.is_symlink(),'symlink requires review')
            if f.is_file(): yield f.relative_to(root).as_posix(),None
def run(root,src,out,git):
    root,src,out=map(lambda p:Path(p).resolve(),(root,src,out))
    need(root not in out.parents and out!=root,'use an external output folder')
    ms=defaultdict(list)
    with src.open(encoding='utf-8',newline='') as f:
        for m in csv.DictReader(f,delimiter='\t'):ms[m['path']].append(m)
    out.mkdir(parents=True,exist_ok=False)
    counts=Counter()
    with (out/'files.tsv').open('w',encoding='utf-8',newline='') as ff,(out/'methods.tsv').open('w',encoding='utf-8',newline='')as mf,(out/'ranges.tsv').open('w',encoding='utf-8',newline='')as lf:
        a,b,c=[csv.writer(f,delimiter='\t',lineterminator='\n')for f in (ff,mf,lf)]
        a.writerow('id path gitObject sha256 bytes encoding codepoints utf16 lines methods CRLF CR LF bom bidi'.split())
        b.writerow('id owner method arguments body startLine endLine startByte endByte startUtf16 endUtf16'.split())
        c.writerow('id line startByte endByte startCodePoint endCodePoint startUtf16 endUtf16'.split())
        for i,(path,ref) in enumerate(sources(root,git),1):
            p=root/path
            need(not p.is_symlink() and root in p.resolve().parents,path)
            raw=p.read_bytes()
            sha=blob(raw)
            need(ref is None or sha==ref,'worktree differs '+path)
            if path.endswith('.xml'):xml.fromstring(raw);counts['xml']+=1
            if path.endswith('.java'):counts['java']+=1
            counts['files']+=1;counts['bytes']+=len(raw)
            prefix=[i,path,sha,sha256(raw).hexdigest(),len(raw)]
            try:t=raw.decode('utf-8')
            except UnicodeError:
                need(not path.endswith(('.java','.xml','.c','.h','.inc','.gradle')),'unexpected encoding '+path)
                a.writerow(prefix+['BINARY','','','',0,'','','','',''])
                if raw:c.writerow([i,'',0,len(raw),'','','',''])
                counts['binary']+=1
                continue
            need(t.encode('utf-8')==raw,path)
            rows=ms.pop(path,[])
            positions={int(m[k]) for m in rows for k in ('startUtf16','endUtf16')}
            lin=off=u=cp=cr=lfn=pair=0
            h=sha256();offsets={}
            for item in re.finditer(r'[^\r\n]*(?:\r\n|\r|\n|\Z)',t):
                s=item.group()
                if not s:continue
                lin+=1;data=s.encode('utf-8')
                if s.endswith('\r\n'):pair+=1
                elif s.endswith('\n'):lfn+=1
                elif s.endswith('\r'):cr+=1
                units=len(s.encode('utf-16-le'))//2
                if positions:
                    # Javac positions are UTF-16 offsets in the original source.
                    if s.isascii():
                        # Preserve even the positions inside a one-line declaration.
                        for pos in range(u,u+units):
                            if pos in positions:offsets[pos]=off+pos-u
                    else:
                        x=u;y=off
                        for ch in s:
                            if x in positions:offsets[x]=y
                            x+=1+(ord(ch)>65535);y+=len(ch.encode('utf-8'))
                c.writerow([i,lin,off,off+len(data),cp,cp+len(s),u,u+units])
                h.update(data)
                off+=len(data);u+=units;cp+=len(s)
            offsets[u]=off
            need(off==len(raw) and cp==len(t) and h.hexdigest()==prefix[3],path)
            for m in rows:
                L,R=int(m['startUtf16']),int(m['endUtf16'])
                need(0<=L<R<=u and offsets[L]<offsets[R],path)
                b.writerow([i]+[m[k]for k in ('owner','method','arguments','body','startLine','endLine')]+[offsets[L],offsets[R],L,R])
            counts['lines']+=lin;counts['codepoints']+=cp;counts['methods']+=len(rows);counts['utf16']+=u
            bidi=len(re.findall('[\u202a-\u202e\u2066-\u2069]',t))
            counts['bidi']+=bidi
            a.writerow(prefix+['UTF8',cp,u,lin,len(rows),pair,cr,lfn,int(raw.startswith(BOM)),bidi])
    need(not ms and counts['java'] and counts['methods'],'unmatched declarations or empty source')
    summary={'scope':'APP_STATIC_ONLY','gitWorktreeChecked':git,'totals':dict(counts)}
    (out/'totals.json').write_text(json.dumps(summary,indent=2)+'\n')
    print(json.dumps(summary))
if __name__=='__main__':
    ap=argparse.ArgumentParser()
    ap.add_argument('root');ap.add_argument('symbols');ap.add_argument('out')
    ap.add_argument('--snapshot',action='store_true',help='file mirror, requires separate manifest comparison')
    arg=ap.parse_args()
    run(arg.root,arg.symbols,arg.out,not arg.snapshot)
