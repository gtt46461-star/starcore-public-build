#!/usr/bin/env python3
"""Reproduce W01 handoff mismatches from pinned 296 functions, with isolated metadata."""
import ast, hashlib, io, json, re, sys, urllib.parse, zipfile
from pathlib import Path, PurePosixPath
from types import SimpleNamespace
from tempfile import TemporaryDirectory

ROOT=Path(sys.argv[1]).resolve()
S='3d1743718be7905fd700856f6a336e26afe9f7c9'
TREE='05a4d3ca44dc43bd5afc96ac12706bb6e703efda'
PINS={
 'tools/r343/field_delivery_contract.py':'4e80d3651ac40e9476510358f6e0d1c5c24df68483be0683c443b53e5dfb79c1',
 'tools/r33/verify_plan_binding.py':'330e9765427660cc6d61659ba8b346ec364b6923738099bad53a57ed6b984bb7',
 'tools/r33/package_ci_candidate.py':'2487802271054d68840af9be3fdde6dc4fcefb1ec4d0506e8ef4ce1808567e7a',
 'tools/r341/publish_delivery_manifest.py':'afbd10d7ffde971c291d64a73b0aba5c4810d0e9e97fe053142e083a9cf4f44f',
 'tools/r344/build_identity.py':'724f6099d02f02bb53e145d5e6a0393c41a0fad407ee7c7f69dc9ec25c8997b7',
 'tools/r344/prepare_field_batch.py':'fc515463dab86fea022f9d807327912d3ff893f24fccc1a583c319ae8faf1043',
 'tools/r344/b11_delivery_cases.py':'08bfa6da1c1d6370034d2f82ac7d084a63d84742098557b53438447efb6fabc7',
 'tools/r342/release_delivery.py':'76149a623c18339e2c653130c23da14d2455239a9089013c031cb3b6235f8b71',
 'tools/r342/ci_candidate_tests.py':'afadcc4bd30ac13740b43c8021ab1a10e011a4ae51d48bdd3f4afa58172f669a',
 'release/field211_execution_policy.json':'5a86267e9756cfcec008368834dc47d2b68563eeab14347aa02e4fb6d88335ec',
 'release/field211_plan_binding.json':'28a16637be3c4248276a456ba70e140aac96cb21d7fdd33f9be2342016f4d6c3',
 'release/release_manifest.json':'1223f350a71768a63e7822896283e49625a706b808f5b9296439f2e9ef4c7264',
 'release/vivo293_repair.json':'54233907e7a5d4cd71d8e2562cb5198e65b6d692611fa2c1a74fa39eff480c42',
}
def check(test,msg):
    if not test:
        raise ValueError(msg)
def load(name,names,**env):
    selected=[]
    for n in ast.parse(text['tools/'+name+'.py']).body:
        if isinstance(n,ast.FunctionDef) and n.name in names:
            selected.append(n)
        if isinstance(n,ast.Assign) and len(n.targets)==1 and isinstance(n.targets[0],ast.Name) and n.targets[0].id in names:
            selected.append(n)
    env.update(json=json,re=re,Path=Path,PurePosixPath=PurePosixPath,hashlib=hashlib,zipfile=zipfile)
    exec(compile(ast.Module(body=selected,type_ignores=[]),name,'exec'),env)
    check(names<=env.keys(),name)
    return env

def attempt(f):
    try:
        f()
    except ValueError as error:
        return str(error)
    return 'ACCEPTED'

text={}
for name,digest in PINS.items():
    data=(ROOT/name).read_bytes()
    check(hashlib.sha256(data).hexdigest()==digest,name)
    text[name]=data.decode()
binding=load('r33/verify_plan_binding',{'read','safe','require'})
require=binding['require']
read=binding['read']
policy=read(ROOT/'release/field211_execution_policy.json')
repair=read(ROOT/'release/vivo293_repair.json')
pin=read(ROOT/'release/field211_plan_binding.json')
def git(repo,command,ref):
    check(command=='rev-parse' and repo==ROOT,command)
    return {'HEAD':S,'HEAD^{tree}':TREE}[ref].encode()
field=load('r344/build_identity',{'attach_execution','bound','BINDING','EXECUTION_FILE',
     'BATCHES','baseline','transport','BASE','APK','case_originals'},read=read,require=require,safe=binding['safe'],
     git=git,identity=lambda *a:pin)
resolve=SimpleNamespace(release_owner=lambda repo,series:SimpleNamespace(bound=field['bound']))
bound_field=load('r343/field_delivery_contract',{'bound_field'},binding=resolve)['bound_field']
def roundtrip(resolved):
    # External historical Git/ledger checks are outside this probe. Supply their two documented return shapes.
    field['execution_binding']=lambda repo,batch:resolved
    doc=field['attach_execution'](ROOT,{'fieldRepair211':pin})
    return dict(keys=sorted(doc),bound=attempt(lambda:bound_field(ROOT,identity=doc,build=doc)))
wg1={'successor':roundtrip(repair),'legacy_control':roundtrip(policy),
     'rejected_waves':[w for w in map("W{:02}".format,range(1,11)) if
                       attempt(lambda:field['transport'](w))=='FIELD211_UNKNOWN_REPAIR_BATCH'],
     'case_originals':attempt(lambda:field['case_originals']('W01'))}
check(wg1['successor']['bound']=='FIELD_EXECUTION_RECEIPT_BINDING' and wg1['legacy_control']['bound']=='ACCEPTED'
      and len(wg1['rejected_waves'])==10 and wg1['case_originals']=='FIELD211_CURRENT_BATCH_CASE_RUNNER_REQUIRED','WG1')

prior=load('r344/b11_delivery_cases',{'BATCHES','require_prior_chain','sealed'},require=require)
ledger={'batches':{}}
previous=None
for batch in prior['BATCHES']:
    event={'batch':batch,'previousAcceptanceSha256':previous}
    digest=prior['sealed'](event)
    ledger['batches'][batch]=dict(status='SIGNED_ENGINEERING_ACCEPTED',acceptance=event,
                                      previousAcceptanceSha256=previous,acceptanceSha256=digest)
    previous=digest
sealed=attempt(lambda:prior['require_prior_chain'](ledger))
ledger['batches']['B11']={'status':'ACTIVE','previousAcceptanceSha256':ledger['batches']['B10']['acceptanceSha256']}
active=attempt(lambda:prior['require_prior_chain'](ledger))
package=load('r33/package_ci_candidate',{'CERT','BASE_APK','PACKAGE','validate_pair'},require=require)
manifest=read(ROOT/'release/release_manifest.json')
def meta(version,sha,name='prior'):
    return dict(versionCode=version,sha256=sha,versionName=name,package=package['PACKAGE'],
                certificateSha256=package['CERT'],signatureVerified=True)
old=meta(577311033,package['BASE_APK'])
candidate=meta(manifest['versionCode'],'e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47',manifest['versionName'])
baseline=field['baseline']()
m211=meta(baseline['versionCode'],baseline['sha256'])
m294=meta(577311294,'4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be')
def test(old,installed,expected):
    try:
        return package['validate_pair'](manifest,old,candidate,current_installed=installed,expected_installed=expected)
    except ValueError as exc:
        return str(exc)
wg2=dict(chain_B11_accepted=sealed,chain_B11_active=active,legacy_211=test(old,m211,baseline),
         actual_294_vs_211=test(old,m294,baseline),wrong_033_slot=test(m294,m294,m294),
         separate_033_and_294=test(old,m294,m294))
check(sealed=='B11_ACTIVE_PREDECESSOR' and active=='ACCEPTED'
      and wg2['actual_294_vs_211']=='EXACT_BOUND_BASELINE_REQUIRED'
      and wg2['wrong_033_slot']=='EXACT_033_BASELINE_REQUIRED'
      and wg2['legacy_211']==wg2['separate_033_and_294']=='APKS_COMPATIBLE_COVER_INSTALL_NOT_MEASURED','WG2')

blob=b'local test fixture'
fake_url=SimpleNamespace(parse=urllib.parse,request=SimpleNamespace(urlopen=lambda *a,**k:io.BytesIO(blob)))
reader=load('r341/publish_delivery_manifest',{'collect','PREFIX'},urllib=fake_url)
index=dict(series='R34.2',batch='B12',sourceCommit=S,planCommit=pin['planCommit'],planSha256=pin['planSha256'],
           buildRun='1',repairWave='W01',parentReceipt='a'*64,sourceTree=TREE,artifacts=[],
           fieldRepair211=dict(pin,sourceCommit=S),repairBatch='B11',transportStage='B12',
           fieldEngineeringEvidence={'scope':'SIGNED_ENGINEERING_ORIGINALS_ONLY'})
one=dict(filename='readme.txt',url='https://github.com'+reader['PREFIX']+'r34.2-B12-'+S[:12]+'/readme.txt',
         bytes=len(blob),sha256=hashlib.sha256(blob).hexdigest())
def collect(idx):
    with TemporaryDirectory() as tmp:
        return reader['collect'](idx,Path(tmp)/'result','R34.2')
empty=collect(index)
single=collect(dict(index,artifacts=[one]))
wg3=dict(empty_status=empty['status'],text_only_status=single['status'],
         omitted=sorted(set(index)-set(single)),wrong_bytes=attempt(lambda:collect(dict(index,artifacts=[dict(one,sha256='0'*64)]))),
         wave_as_stage=attempt(lambda:collect(dict(index,batch='W01'))))
check(wg3['empty_status']==wg3['text_only_status']=='DOWNLOAD_BYTES_VERIFIED' and
      wg3['wrong_bytes']=='DELIVERY_DOWNLOAD_BYTE_MISMATCH:readme.txt'
      and wg3['wave_as_stage']=='R342_PUBLICATION_IDENTITY_REQUIRED'
      and wg3['omitted']==['parentReceipt','repairWave','sourceTree'],'WG3')
print(json.dumps(dict(source=S,scope='ISOLATED_FUNCTIONS_METADATA_ONLY_NO_BUILD_SIGN_OR_PUBLISH',
                      WG1=wg1,WG2=wg2,WG3=wg3),indent=2,sort_keys=True))
