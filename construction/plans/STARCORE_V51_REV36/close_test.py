"""Synthetic records only. The ZIP fixture is neither signed nor installable."""
from close_check import *
import tempfile,copy

def main():
    if not __debug__:raise RuntimeError('enable assertions')
    c,t,a='1'*40,'2'*40,'3'*40
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        rows=[];docs={};previous={};spec=order()
        def save(header=HEADER):
            with (root/'orders.csv').open('w',newline='')as f:
                w=csv.writer(f);w.writerow(header);w.writerows(rows)
        def test():save();return audit(root,c,t,a)
        def reject(code,header=HEADER):
            save(header)
            try:audit(root,c,t,a)
            except Invalid as er:
                if str(er)!=code:raise
                return
            raise AssertionError(code+' was accepted')
        def write(k):
            path=root/spec[k]
            path.write_text(json.dumps(docs[k]))
            rows[list(spec).index(k)][7]=checksum(path)
        def mutate(k,code,fn):
            old=copy.deepcopy(docs[k]);fn(docs[k]);write(k)
            reject(code);docs[k]=old;write(k)
        def package(item):
            with zipfile.ZipFile(install,'w')as z:z.writestr(apk.name,item)
        v=577311423
        m=root/'manifest.json';m.write_text(json.dumps(dict(applicationId=APP,versionCode=v)))
        apk=root/'fixture.apk'
        with zipfile.ZipFile(apk,'w')as z:
            for name in ('AndroidManifest.xml','classes.dex'):z.writestr(name,'NOT INSTALLABLE')
            for name in ('build-identity-r31','build-identity-r334'):
                z.writestr('assets/diagnostics/'+name+'.json',json.dumps(dict(source_commit=c,source_tree=t)))
            z.writestr('assets/diagnostics/construction-rev35.json',json.dumps(dict(
                format='REV35_BUILD_1',app=APP,role='W_CANDIDATE',wave='W10',
                sourceCommit=c,sourceTree=t,versionCode=v,releaseSha256=checksum(m))))
        install=root/'fixture.zip';package(apk.read_bytes())
        source=root/'source.fixture';source.write_text('fixture source')
        for k,f in spec.items():
            log=root/(k+'.fixture')
            log.write_text('fixture '+k)
            e=dict(ticket=k,planCommit=a,appCommit=c,appTree=t,producer='p',consumer='c',command='test',tests=1,
                   skipped=0,exitCode=0,counterexample='bad',readback='fixture',rollback='fixture',
                   sourceLocation='fixture',files={log.name:checksum(log)})
            d=docs[k]=dict(_execution=e,fixture=k)
            if k=='S07.1':
                from chart_grid_test import fixture
                fixture(d,root)
            if k in ('S00.2','S07.3'):
                d['inheritance']=[dict(row,ref=log.name,locator=row['key'],consumer='c',test='test',
                    status='OPEN' if k=='S00.2' else 'VERIFIED',reason='fixture',next='fixture') for row in inherited()]
            if k in ('S07.3','S08.1','S08.2'):d['priorReceipts']=dict(previous)
            if k in ('S08.1','S08.2'):
                refs=dict(apkRef=apk)
                d['apkSha256']=checksum(apk)
                if k=='S08.1':
                    ci=root/'CI_BUILD_RECEIPT.json'
                    ci.write_text(json.dumps(dict(schema='STARCORE_R33_4_RELEASE_BUILD_1',
                        sourceCommit=c,sourceTree=t,apkSha256=checksum(apk),gradleRelease='PASS',
                        sourceClean=True,sourceCleanBeforeBuild=True,sourceUnchangedDuringBuild=True,
                        exitCode=0,wrapperExitCode=0,postDeliveryRepair={'versionCode':577311293},
                        repairWaveR344={'repairWave':'W10'},ciRun='1',gradleLogSha256=checksum(log))))
                    refs.update(ciRef=ci,logRef=log,manifestRef=m);d['previousMax']=577311422
                else:refs.update(installRef=install,sourceRef=source)
                for name,path in refs.items():
                    d[name]=path.name;e['files'][path.name]=checksum(path)
            rows.append([k,'VERIFIED',c,'test',0,'p','c','','',''])
            write(k);previous[k]=rows[-1][7]
        result=test()
        assert result['receipts']==28 and result['apkSha256']==checksum(apk) and not result['signatureVerified']
        reject('CSV_HEADER',HEADER+['ticket'])
        rows[0][1]='OPEN';reject('S00.2 DEPENDENCY_PENDING');rows[0][1]='VERIFIED'
        rows[-1][1]='EXTERNAL_PENDING';reject('S08.2 REASON')
        rows[-1][-2:]=['missing','resume']
        assert test()['receipts']==27
        rows[-2][1]='OPEN'
        assert test()['receipts']==26 and test()['engineeringRecordsThroughS07']
        rows[-1][1]=rows[-2][1]='VERIFIED'
        mutate('S00.1','S00.1 NO_BUSINESS_FIELDS',lambda x:x.pop('fixture'))
        mutate('S00.2','INHERITANCE_SIZE',lambda x:x['inheritance'].pop())
        mutate('S07.3','INHERITANCE_ID',lambda x:x['inheritance'].__setitem__(1,x['inheritance'][0]))
        mutate('S07.3','INHERITANCE_STATUS',lambda x:x['inheritance'][0].update(status='OPEN'))
        mutate('S07.3','INHERITANCE_REFERENCE',lambda x:x['inheritance'][0].update(ref='bogus'))
        mutate('S07.3','S07.3 PRIOR_RECEIPTS',lambda x:x['priorReceipts'].pop('S03.1'))
        mutate('S08.1','VERSION',lambda x:x.update(previousMax=v))
        mutate('S08.1','APK_SHA',lambda x:x.update(apkSha256='0'*64))
        mutate('S08.2','S08.2 TEST_COUNTS',lambda x:x['_execution'].update(tests=0))
        package(b'Z'*apk.stat().st_size)
        mutate('S08.2','INSTALL_APK_DRIFT',lambda x:x['_execution']['files'].update({install.name:checksum(install)}))
        package(apk.read_bytes())
        e=docs['S08.2']['_execution'];e['files'][install.name]=checksum(install);write('S08.2')
        assert test()['receipts']==28
        log.write_text('changed');reject('S08.2 EVIDENCE')
        print('WORK RECORD FIXTURES OK: 567 items, 26/27/28 records, 14 rejection cases. No signature or runtime verified.')
if __name__=='__main__':main()
