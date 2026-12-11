"""Read DEX class_defs/SourceFile; map to pinned Git source and inventory signed APK members."""
import argparse
from collections import Counter, defaultdict
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import struct
import subprocess
import zipfile

HEAD='3d1743718be7905fd700856f6a336e26afe9f7c9'
APK_SHA='e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47'
PACKAGE='com/ethk3/novaonepro'
def sha(b):return hashlib.sha256(b).hexdigest()
def git_blob(b):return hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()

def dex_classes(raw):
    assert raw[:4]==b'dex\n' and raw[7]==0 and raw[12:32]==hashlib.sha1(raw[32:]).digest()
    assert struct.unpack_from('<I',raw,32)[0]==len(raw)
    string_n,string_off,type_n,type_off=struct.unpack_from('<4I',raw,56)
    class_n,class_off=struct.unpack_from('<2I',raw,96)
    u32=lambda pos:struct.unpack_from('<I',raw,pos)[0]
    def string(i):
        assert 0<=i<string_n
        pos=u32(string_off+i*4)
        while raw[pos]&128:pos+=1
        pos+=1
        return raw[pos:raw.index(0,pos)].decode('utf8','backslashreplace')
    for i in range(class_n):
        idx,flags,_,_,source,_,_,_=struct.unpack_from('<8I',raw,class_off+i*32)
        assert idx<type_n
        name=string(u32(type_off+idx*4)); assert name.startswith('L') and name.endswith(';')
        yield name[1:-1],None if source==0xffffffff else string(source),flags

def compiled_resources(raw,tree):
    """Decode string pools, simple values and configuration fields used by this pinned AAPT2 table."""
    u16=lambda pos:struct.unpack_from('<H',raw,pos)[0]
    u32=lambda pos:struct.unpack_from('<I',raw,pos)[0]
    def chunks(start,end):
        p=start
        while p<end:
            kind,header,size=struct.unpack_from('<HHI',raw,p)
            assert 8<=header<=size and p+size<=end
            yield p,kind,header,size
            p+=size
        assert p==end
    def pool(p):
        size=u32(p+8);utf8=u32(p+16)&256;off=p+u32(p+20)
        def length(k):
            v=raw[k] if utf8 else u16(k); wide=bool(v&(128 if utf8 else 32768))
            if utf8:return (((v&127)<<8)|raw[k+1],k+2) if wide else (v,k+1)
            return (((v&32767)<<16)|u16(k+2),k+4) if wide else (v,k+2)
        strings=[]
        for i in range(size):
            cursor=off+u32(p+u16(p+2)+4*i)
            n,cursor=length(cursor)
            if utf8:n,cursor=length(cursor)
            strings.append(raw[cursor:cursor+n*(1 if utf8 else 2)].decode('utf-8' if utf8 else 'utf-16le'))
        return strings
    res={}; key_names=set()
    children=list(chunks(u16(2),len(raw)))
    strings=pool(next(p for p,t,h,n in children if t==1))
    for p,t,h,n in children:
        if t!=512:continue
        type_names=pool(p+u32(p+268)); keys=pool(p+u32(p+276))
        for pos,kind,header,size in chunks(p+h,p+n):
            if kind!=513:continue
            type_name=type_names[raw[pos+8]-1];flags=raw[pos+9]
            assert flags==0, 'unexpected offset encoding for pinned table'
            entry_start=pos+u32(pos+16); cfg=pos+20
            sw=u16(cfg+30);density=u16(cfg+14);sdk=u16(cfg+24)
            for i in range(u32(pos+12)):
                no=u32(pos+header+4*i)
                if no==0xffffffff:continue
                e=entry_start+no
                assert not u16(e+2)&8,'unexpected compact encoding'
                k=keys[u32(e+4)]
                key_names.add(type_name+'/'+k)
                if u16(e+2)&1:continue
                v=e+u16(e)
                if raw[v+3]!=3:continue
                filename=strings[u32(v+4)]
                if not filename.startswith('res/'):continue
                variants=[type_name]
                if sw:variants.append('sw'+str(sw)+'dp')
                if density:
                    assert density==65534;variants.append('anydpi')
                if sdk:variants.append('v'+str(sdk))
                source='app/src/main/res/'+'-'.join(variants)+'/'+k+'.xml'
                assert source in tree,(filename,source)
                assert filename not in res,filename
                res[filename]={'path':source,'relation':'aapt_resource_id_and_configuration','gitBlob':tree[source],'resourceKey':type_name+'/'+k}
    return res,len(key_names)


def tsv(out,name,header,rows):
    buf=io.StringIO(newline='')
    w=csv.writer(buf,delimiter='\t',lineterminator='\n')
    w.writerow(header);w.writerows(rows)
    (out/name).write_bytes(gzip.compress(buf.getvalue().encode(),mtime=0))

def main():
    p=argparse.ArgumentParser()
    p.add_argument('--app',type=Path,required=True);p.add_argument('--signed-zip',type=Path,required=True);p.add_argument('--out',type=Path,required=True)
    a=p.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    data=subprocess.check_output(['git','-C',str(a.app),'ls-tree','-rz',HEAD])
    tree={};byblob=defaultdict(list)
    for row in data.split(b'\0'):
        if not row:continue
        meta,path=row.split(b'\t',1)
        tree[path.decode()]=meta.split()[2].decode()
        byblob[meta.split()[2].decode()].append(path.decode())
    sources={};bysource={}
    for path in sorted(tree):
        if not path.endswith('.java') or not (path.startswith('app/src/main/java/') or path.startswith('app/build/generated/source/')):continue
        canonical=path.split('/java/',1)[-1] if path.startswith('app/src/main/java/') else path[path.index(PACKAGE+'/'):]
        sources[path]=[];bysource[canonical]=path
    assert len(sources)==len(bysource)
    with zipfile.ZipFile(a.signed_zip) as z: apk=z.read('STARCORE-577311296-3d1743718be7-release.apk')
    assert sha(apk)==APK_SHA
    classes={};entries=[];other=Counter();origins=Counter();matrix=Counter()
    with zipfile.ZipFile(io.BytesIO(apk)) as z:
        assert z.testzip() is None
        compiled,reskeys=compiled_resources(z.read('resources.arsc'),tree)
        assert set(compiled)=={p for p in z.namelist() if p.startswith('res/')}
        for name in z.namelist():
            b=z.read(name); mapped=None
            if name.startswith(('res/','assets/')):
                raw_owner='app/src/main/'+name
                if raw_owner in tree:
                    mapped={'path':raw_owner,'relation':'same_git_bytes' if tree[raw_owner]==git_blob(b) else 'compiled_or_transformed','gitBlob':tree[raw_owner]}
            if name in compiled:mapped=compiled[name]
            rec=dict(path=name,bytes=len(b),sha256=sha(b));entries.append(rec)
            if mapped:rec.update(source=mapped)
            elif name.startswith('assets/'):
                rec.update(identicalRepositoryInputs=sorted(byblob.get(git_blob(b),[])))
            if name.endswith('.so'):
                assert b[:4]==b'\x7fELF' and b[5]==1
                rec.update(abi=name.split('/')[1],elfBits={1:32,2:64}[b[4]],eMachine=struct.unpack_from('<H',b,18)[0])
            if not re.fullmatch(r'classes(?:\d+)?\.dex',name):continue
            for cls,src,flags in dex_classes(b):
                assert cls not in classes
                pack,stem=cls.rsplit('/',1) if '/' in cls else ('',cls)
                canon=pack+'/'+src if src else None
                source_path=bysource.get(canon)
                if source_path: origin='declared_SourceFile'
                else:
                    family=pack+'/'+stem.split('$',1)[0].removesuffix('-IA')+'.java'
                    source_path=bysource.get(family)
                    if source_path:origin='class_descriptor_family_only'
                    elif cls.startswith(PACKAGE+'/'):
                        if stem in ('BuildConfig','BuildSourceIdentityCP12'):origin='gradle_generated_source'
                        elif stem=='R' or stem.startswith('R$'):origin='aapt_generated_R'
                        else:origin='app_unmatched'
                    else:origin='other_package'
                if source_path:sources[source_path].append(cls)
                origins[origin]+=1
                if src is None:other['sourceFileAbsent']+=1
                if '$' in stem:other['nestedOrSyntheticDescriptor']+=1
                if flags&0x1000:other['syntheticAccessFlag']+=1
                matrix[(name,origin)]+=1
                classes[cls]=(name,cls,src or '',f'0x{flags:x}',origin,source_path or '')
    by_members=Counter(e['path'].split('/')[0] if '/' in e['path'] else e['path'] for e in entries)
    tsv(a.out,'star_dex_classes.tsv.gz',['dex','descriptor_class','SourceFile','access_flags','source_attribution','source_path'],[classes[k] for k in sorted(classes)])
    src_rows=[]
    for s in sorted(sources):
        desc=sources[s]; stated=sum(classes[c][4]=='declared_SourceFile' for c in desc)
        src_rows.append([s,tree[s],len(desc),stated,len(desc)-stated])
    tsv(a.out,'star_dex_sources.tsv.gz',['source_path','git_blob','definitions','sourcefile_matches','descriptor_only'],src_rows)
    (a.out/'star_dex_members.json').write_text(json.dumps(entries,ensure_ascii=False,indent=2)+'\n')
    report={'appCommit':HEAD,'apkSha256':APK_SHA,'classes':len(classes),'classesByDex':dict(Counter(row[0] for row in classes.values())),'sourceAttributionByClass':dict(origins),'flags':dict(other),'productionTrackedSources':len(sources),'productionSourcesInDex':sum(bool(x) for x in sources.values()),'sourcesWithDirectSourceFile':sum(row[3]>0 for row in src_rows),'unmatchedSources':[row[0] for row in src_rows if row[2]==0], 'unmatchedAppDescriptors':[row[1:3] for row in classes.values() if row[4]=='app_unmatched'],'generatedAppDescriptors':[row[1:3] for row in classes.values() if row[4] in {'gradle_generated_source','aapt_generated_R'}],'otherPackageGroups':dict(Counter(row[1].split('/')[0] for row in classes.values() if row[4]=='other_package')),'resourceTableUniqueTypeNames':reskeys, 'nativeLibraries':[e for e in entries if 'abi' in e], 'apkMembers':dict(by_members),'resourcesCompared':dict(Counter(e['source']['relation'] for e in entries if 'source' in e)), 'additionalAssetsMatchedByExactBytes':sum(bool(e.get('identicalRepositoryInputs')) for e in entries),'assetsWithBuildSpecificOrNoTrackedIdenticalBlob':sum('identicalRepositoryInputs' in e and not e['identicalRepositoryInputs'] for e in entries),'nonDexMembers':sum(not re.fullmatch(r'classes(?:\d+)?\.dex',e['path']) for e in entries)}
    (a.out/'star_dex_result.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
    for key in ('unmatchedAppDescriptors','otherPackageGroups'):
        full=report.pop(key)
        print(key,len(full),str(full)[:900])
    print(json.dumps(report,ensure_ascii=False,indent=2))
if __name__=='__main__':main()
