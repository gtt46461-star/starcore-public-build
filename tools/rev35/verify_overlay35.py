#!/usr/bin/env python3
"""Independent readback of a downloaded, owner-authorized private upgrade artifact."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
import subprocess
import tempfile
from zipfile import ZipFile

APP='com.starcore.research.r13'
CERT='d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
BASE='e60d20a39ad3fcd6173761779d892e885d47242a'
ORIGINAL='4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be'
PREVIOUS='5ea2e912d70c8996a36f6499b689e300f327c80f7d0ddb69874d2fd1ff448268'
# W01_294_FIXED. Hash the controller's ordered 5,000 (issue, time, draw digest)
# tuples independently of both upgrade receipts. See reference_population in the test.
HISTORY='d9a247840184738ce62a37b9548323eda16294df2f339bb2fcb619c008e07306'
PLAN='932a83f347b49353f8639c205fcf583885ea9213'
DATABASE='binance_k3_nova_one_pro_v57.db'
REPO=Path(__file__).resolve().parents[2]

def need(ok,reason):
    if not ok:
        raise ValueError(reason)

def unique(pairs):
    doc={}
    for name,value in pairs:
        need(name not in doc,'duplicate field '+name)
        doc[name]=value
    return doc

def parse(raw):
    return json.loads(raw,object_pairs_hook=unique,
                      parse_constant=lambda s:need(False,'non-finite value'))

def fields(doc,**expected):
    for k,v in expected.items():
        need(k in doc and type(doc[k]) is type(v) and doc[k]==v,'mismatched '+k)

def git(*args):
    return subprocess.check_output(['git','-C',REPO,*args])

def checked_manifest(source):
    need(re.fullmatch('[0-9a-f]{40}',source),'full source commit')
    git('merge-base','--is-ancestor',BASE,source)
    raw=git('show',source+':release/release_manifest.json')
    data=parse(raw)
    fields(data,applicationId=APP,databaseName=DATABASE)
    fields(data['schema'],userVersion=36)
    n=data['versionCode']
    need(type(n) is int and 577311414<n<=2100000000,'not an upgrade')
    need(re.fullmatch(r'R34\.2-B12-\d{4}-\d{2}-\d{2}-'+str(n),data['versionName']),'version name')
    return dict(sourceCommit=source,sourceTree=git('rev-parse',source+'^{tree}').decode().strip(),
                applicationId=APP,databaseName=DATABASE,expectedCertificateSha256=CERT,plan=PLAN,
                versionCode=n,versionName=data['versionName'],releaseManifestSha256=sha256(raw).hexdigest(),
                schema='STARCORE_ORIGINAL_SIGNER_OVERLAY_CHECK_1',buildType='overlay',debuggable=False,
                publishedWave=None,publishable=False,predecessorLock=None,independentFuture=False,
                formalSettlement=False,originalReport294=False)

def apk_check(path,bt,identity):
    sig=subprocess.check_output([bt/'apksigner','verify','--verbose','--print-certs',path],text=True)
    fingerprints=re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]+)$',sig,re.M)
    need(fingerprints==[CERT],'original certificate required')
    manifest=subprocess.check_output([bt/'aapt2','dump','badging',path],text=True)
    prefix=f"package: name='{APP}' versionCode='{identity['versionCode']}' versionName='{identity['versionName']}'"
    need(manifest.splitlines()[0].startswith(prefix) and 'application-debuggable' not in manifest,
         'release package or version changed')
    with ZipFile(path) as apk:
        names=apk.namelist()
        need(len(names)==len(set(names)) and apk.testzip() is None,'bad APK entries')
        for abi in ('arm64-v8a','armeabi-v7a','x86_64'):
            need('lib/'+abi+'/libstarcore_board_r35.so' in names,'missing board library '+abi)
        core=parse(apk.read('assets/diagnostics/build-identity-r334.json'))
    fields(core,source_dirty=False,source_commit=identity['sourceCommit'],source_tree=identity['sourceTree'])
    need(not {'inspectionOnly','repairWaveR344'}.intersection(core),'mixed roles')
    fields(core['overlayVerification'],**identity)
    fields(core['fieldRepair211'],repairBatch='B11',transportStage='B12',
           sourceCommit=identity['sourceCommit'],sourceTree=identity['sourceTree'])
    return sig,manifest

def verify_receipts(identity,h,verify,upgrade,run,controller):
    need(re.fullmatch('[0-9a-f]{40}',controller) and re.fullmatch('[0-9]+',str(run)),'workflow provenance')
    fields(verify,**identity,workflowRun=str(run),controller=controller,apkSha256=h,sourceCleanAfterBuild=True)
    need(re.fullmatch('[0-9a-f]{64}',verify['testApkSha256']) and verify['testApkSha256']!=h,'test APK')
    fields(upgrade,scope='OFFLINE_API_34_SYNTHETIC_DATABASE_REAL_APKS',source=identity['sourceCommit'],
           originalApk=ORIGINAL,probe='W01_294_FIXED',originalHistorySha256=HISTORY,
           versionCode=identity['versionCode'],runtimeVersionBeforeTest=identity['versionName'],
           apkSha256=h,originalVersion=577311294,uidPreserved=True,databaseIdPreserved=True,installedByteMatch=True,
           integrity='ok',unassistedFirstOpen=True,trades=0,online=False,independentFuture=False,
           formalSettlement=None,deviceVerified=False,publishedWave=None)
    fields(upgrade['tables']['draws'],originalRows=5000,missingRows=0)
    prior=upgrade['previousOverlay']
    for starts in (upgrade['launchMs'],prior['ordinaryLaunchMs']):
        need(type(starts) is list and len(starts)>=2 and
             all(type(n) is int and n>=0 for n in starts),'cold start measurements')
    fields(prior,previousVersion=577311414,previousSha256=PREVIOUS,nextVersion=identity['versionCode'],
           nextSha256=h,uidPreserved=True,databaseIdPreserved=True,rows=5000,trades=0,
           drawDigest=upgrade['originalHistorySha256'],adbInstallReplace=True,offlineEmulator=True)

def verify_archive(archive,bt,source,run,controller,out):
    identity=checked_manifest(source)
    name='STARCORE-{}-overlay-{}.apk'.format(identity['versionCode'],source[:12])
    files={name,'verification.json','upgrade.json'}
    with ZipFile(archive) as z:
        need(len(z.namelist())==4 and set(z.namelist())==files|{'SHA256SUMS'},'unexpected delivery content')
        need(all(i.file_size<160*1024*1024 for i in z.infolist()),'oversized member')
        sums=z.read('SHA256SUMS').decode('ascii').splitlines()
        data={key:z.read(key) for key in files}
    need(len(sums)==len(files) and set(sums)=={sha256(b).hexdigest()+'  '+n for n,b in data.items()},'checksum')
    h=sha256(data[name]).hexdigest()
    verify_receipts(identity,h,parse(data['verification.json']),parse(data['upgrade.json']),run,controller)
    with tempfile.TemporaryDirectory() as tmp:
        apk=Path(tmp)/name
        apk.write_bytes(data[name])
        sig,manifest=apk_check(apk,bt,identity)
    out.mkdir(exist_ok=False)
    for key,payload in data.items():
        (out/key).write_bytes(payload)
    (out/'apksigner.txt').write_text(sig)
    (out/'badging.txt').write_text(manifest)
    (out/'SHA256SUMS').write_text('\n'.join(sums)+'\n')
    need(sha256((out/name).read_bytes()).hexdigest()==h,'readback')
    print('ORIGINAL_OVERLAY_VERIFIED',source,name,h)

if __name__=='__main__':
    p=argparse.ArgumentParser()
    for key in ('archive','build-tools','source','run','controller','out'):
        p.add_argument('--'+key,type=Path if key in ('archive','build-tools','out') else str,required=True)
    a=p.parse_args()
    verify_archive(a.archive,a.build_tools,a.source,a.run,a.controller,a.out)
