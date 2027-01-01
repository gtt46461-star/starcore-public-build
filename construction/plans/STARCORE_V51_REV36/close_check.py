"""Validate local work records and the bytes they cite. Never issues build or quality approval."""
import csv,hashlib,json,re,argparse,sys,zipfile,stat
from pathlib import Path
from report_check import need,parse,digest,word,count,Invalid
D=Path(__file__).resolve().parent
OK={'VERIFIED','REUSED_VERIFIED'}
STATES=OK|{'OPEN','FAILED','EXTERNAL_PENDING','IMPLEMENTED'}
def order():
    with (D/'orders.tsv').open(encoding='utf8',newline='') as f:
        return {r['id']:r['accept'].split()[0]for r in csv.DictReader(f,delimiter='\t')}
def checksum(p):
    with p.open('rb') as h:return hashlib.file_digest(h,'sha256').hexdigest()
HEADER='ticket status appCommit test exitCode producer consumer artifactSha256 reason next'.split()
APP='com.starcore.research.r13'
def inherited():
    with (D/'inherit.tsv').open(encoding='utf8',newline='') as f:
        return list(csv.DictReader(f,delimiter='\t'))
def coverage(d,final):
    rows=d.get('inheritance')
    need(isinstance(rows,list) and len(rows)==567,'INHERITANCE_SIZE')
    expected={(r['group'],r['key']):r['owner'] for r in inherited()}
    for row in rows:
        k=(row['group'],row['key'])
        need(k in expected and expected.pop(k)==row['owner'],'INHERITANCE_ID')
        need(row['ref'] in d['_execution']['files'] and word(row['locator'])
             and word(row['consumer']) and word(row['test']),'INHERITANCE_REFERENCE')
        need(row['status'] in (OK if final else STATES),'INHERITANCE_STATUS')
        if row['status'] not in OK:
            need(word(row['reason']) and word(row['next']),'INHERITANCE_REASON')
    need(not expected,'INHERITANCE_MISSING')
def archive(z):
    entries=z.infolist()
    need(len(entries)==len(set(z.namelist())),'DUPLICATE_ZIP_MEMBER')
    for i in entries:
        need(i.orig_filename==i.filename and not i.flag_bits&1
             and not stat.S_ISLNK(i.external_attr>>16),'INVALID_ZIP_MEMBER')
def delivery(d,folder,commit,tree,priorApk):
    files=d['_execution']['files']
    def get(k):
        name=d[k]
        need(name in files,'UNBOUND_'+k)
        return folder/name
    apk=get('apkRef')
    h=files[d['apkRef']]
    need(apk.suffix.lower()=='.apk' and d['apkSha256']==h,'APK_SHA')
    if priorApk:
        need(h==priorApk,'DELIVERY_DRIFT')
        get('sourceRef')
        with zipfile.ZipFile(get('installRef')) as z:
            archive(z)
            items=[x for x in z.infolist() if x.filename.lower().endswith('.apk')]
            need(len(items)==1 and items[0].file_size==apk.stat().st_size,'INSTALL_CONTENT')
            for i in z.infolist():
                name=i.filename
                need(name and '/' not in name and chr(92) not in name and ':' not in name and
                     (i==items[0] or (i.file_size<=1048576 and
                     (name.lower().endswith(('.txt','.md','.sha256')) or name=='SHA256SUMS'))),'INSTALL_MEMBER')
                if i!=items[0]:z.read(i)
            with z.open(items[0]) as f:
                need(hashlib.file_digest(f,'sha256').hexdigest()==h,'INSTALL_APK_DRIFT')
        return h
    ci=parse(get('ciRef').read_bytes())
    need(ci['schema']=='STARCORE_R33_4_RELEASE_BUILD_1' and ci['sourceCommit']==commit
         and ci['sourceTree']==tree and ci['apkSha256']==h and ci['gradleRelease']=='PASS'
         and all(ci[k] is True for k in ('sourceClean','sourceCleanBeforeBuild','sourceUnchangedDuringBuild'))
         and all(count(ci[k]) and ci[k]==0 for k in ('exitCode','wrapperExitCode'))
         and ci['postDeliveryRepair']['versionCode']==577311293 and ci['repairWaveR344']['repairWave']=='W10'
         and word(ci['ciRun']) and get('logRef') and ci['gradleLogSha256']==files[d['logRef']],'CI_RECORD')
    m=parse(get('manifestRef').read_bytes())
    v=m['versionCode']
    need(m['applicationId']==APP and count(v) and count(d['previousMax'])
         and 577311422<=d['previousMax']<v<=999999999,'VERSION')
    with zipfile.ZipFile(apk) as z:
        archive(z)
        for member in ('AndroidManifest.xml','classes.dex'):
            need(z.getinfo(member).file_size>0,'APK_BODY')
        def asset(name):
            item=z.getinfo('assets/diagnostics/'+name+'.json')
            need(0<item.file_size<=16<<20,'APK_IDENTITY_SIZE')
            return parse(z.read(item))
        for k in ('build-identity-r31','build-identity-r334'):
            a=asset(k)
            need(a['source_commit']==commit and a['source_tree']==tree,'APK_SOURCE')
        a=asset('construction-rev35')
        need(a['format']=='REV35_BUILD_1' and a['app']==APP and a['role']=='W_CANDIDATE'
             and a['wave']=='W10' and a['sourceCommit']==commit and a['sourceTree']==tree
             and a['versionCode']==v and a['releaseSha256']==files[d['manifestRef']],'APK_IDENTITY')
    return h
def audit(folder,commit,tree,plan):
    folder=Path(folder).resolve()
    need(all(re.fullmatch('[0-9a-f]{40}',k) for k in (commit,tree,plan)),'BAD_PIN')
    with (folder/'orders.csv').open(encoding='utf8',newline='')as f:
        reader=csv.DictReader(f,strict=True)
        need(reader.fieldnames==HEADER,'CSV_HEADER')
        records=list(reader)
        need(all(None not in r and None not in r.values() for r in records),'CSV_WIDTH')
    spec=order()
    need(list(spec)==[r['ticket']for r in records],'MISSING_OR_REORDERED')
    remaining={};validated=0;previous={};apkHash=None
    for r in records:
        t,s=r['ticket'],r['status']
        need(s in STATES,t+' STATE')
        if s not in OK:
            if s in {'FAILED','EXTERNAL_PENDING'}:need(word(r['reason']) and word(r['next']),t+' REASON')
            remaining[t]=s
            continue
        need(not remaining,t+' DEPENDENCY_PENDING')
        need(r['appCommit']==commit and r['exitCode']=='0' and all(word(r[k]) for k in ('producer','consumer','test')),t+' HEADER')
        p=folder/spec[t]
        need(p.is_file() and not p.is_symlink() and checksum(p)==r['artifactSha256'],t+' RECEIPT_HASH')
        d=parse(p.read_bytes())
        need(isinstance(d,dict) and isinstance(d.get('_execution'),dict),t+' SCHEMA')
        e=d['_execution']
        for k,v in dict(ticket=t,planCommit=plan,appCommit=commit,appTree=tree,producer=r['producer'],consumer=r['consumer'],command=r['test']).items():
            need(e.get(k)==v,t+' '+k)
        need(count(e['tests']) and e['tests']>0 and count(e['exitCode']) and e['exitCode']==0 and count(e['skipped']) and e['skipped']==0,t+' TEST_COUNTS')
        need(all(word(e[k]) for k in ('counterexample','readback','rollback','sourceLocation')),t+' MISSING_DETAIL')
        artifacts=e['files']
        need(isinstance(artifacts,dict) and artifacts,t+' NO_FILES')
        for name,h in artifacts.items():
            file=folder/name
            need(digest(h) and file.resolve()==file and folder in file.parents
                 and Path(name).as_posix()==name and not Path(name).is_absolute()
                 and name not in spec.values() and name!='orders.csv'
                 and file.is_file() and file!=p and file.stat().st_size>0 and checksum(file)==h,t+' EVIDENCE')
        need(len(d)>1,t+' NO_BUSINESS_FIELDS')
        if t=='S07.1':
            import chart_grid
            chart_grid.check(d,folder)
        if t in ('S00.2','S07.3'):coverage(d,t=='S07.3')
        if t in ('S07.3','S08.1','S08.2'):
            need(d.get('priorReceipts')==previous,t+' PRIOR_RECEIPTS')
        if t in ('S08.1','S08.2'):
            apkHash=delivery(d,folder,commit,tree,apkHash)
        previous[t]=r['artifactSha256']
        validated+=1
    return dict(receipts=validated,outstanding=remaining,engineeringRecordsThroughS07=validated>=26,
                deliveryRecordsThroughS08=validated==28,apkSha256=apkHash,signatureVerified=False,authorizationVerified=False)
def main():
    ap=argparse.ArgumentParser()
    for k in ('folder','commit','tree','plan'):ap.add_argument(k)
    x=ap.parse_args()
    try:
        data=audit(x.folder,x.commit,x.tree,x.plan)
        import close_links
        close_links.additional(x.folder,data,x.commit,x.tree)
        print('RECORDS_ONLY',json.dumps(data))
        return 4 if data['outstanding'] else 0
    except (OSError,KeyError,TypeError,ValueError,csv.Error,zipfile.BadZipFile,RuntimeError,EOFError)as e:
        print('INVALID',str(e) if isinstance(e,Invalid) else type(e).__name__,file=sys.stderr)
        return 1
if __name__=='__main__':sys.exit(main())
