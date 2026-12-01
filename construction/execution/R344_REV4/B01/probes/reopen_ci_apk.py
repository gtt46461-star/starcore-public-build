"""Reopen a CI artifact downloaded from Actions and match its APK to the pinned clean application."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

parser = argparse.ArgumentParser()
for name in ('apk','receipt','policy','sdk','repo'):
    parser.add_argument(name,type=Path)
parser.add_argument('run')
parser.add_argument('source')
args=parser.parse_args()
load=lambda path: json.loads(path.read_bytes())
sha=lambda data: hashlib.sha256(data).hexdigest()
policy=load(args.policy)
receipt=load(args.receipt)
apk=args.apk
with zipfile.ZipFile(apk) as archive:
    assert archive.testzip() is None
    app=json.loads(archive.read('assets/diagnostics/build-identity-r342.json'))
    aggregate=json.loads(archive.read('assets/diagnostics/build-identity-r334.json'))
sig=subprocess.check_output([args.sdk/'apksigner','verify','--verbose','--print-certs',apk],text=True)
badging=subprocess.check_output([args.sdk/'aapt','dump','badging',apk],text=True)
package,version,name=re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",badging,re.M).groups()
certificates=re.findall(r'^Signer #\d+ certificate SHA-256 digest: ([0-9a-f]{64})$',sig,re.M)
binding=aggregate['fieldExecutionR344']
assert receipt['exitCode']==receipt['wrapperExitCode']==0 and receipt['gradleRelease']=='PASS'
assert receipt['sourceCleanBeforeBuild'] and receipt['sourceUnchangedDuringBuild'] and aggregate['source_dirty'] is False
assert str(receipt['ciRun'])==args.run and receipt['apkSha256']==sha(apk.read_bytes())
assert args.source==receipt['sourceCommit']==aggregate['source_commit']==app['sourceCommit']
tree=subprocess.check_output(['git','-C',args.repo,'rev-parse',args.source+'^{tree}'],text=True).strip()
assert tree==receipt['sourceTree']==aggregate['source_tree']==app['sourceTree']
assert binding==receipt['fieldExecutionR344'] and binding['repairBatch']=='B01'
assert binding['policyRevision']==4 and binding['policySha256']==sha(args.policy.read_bytes())
assert binding['previousAcceptanceSha256']==policy['acceptedBaselineReceiptSha256']
assert certificates==[policy['signerSha256']] and package==policy['applicationId']
assert int(version)==app['versionCode'] and name==app['versionName']
print(json.dumps(dict(scope='DOWNLOADED_CI_BUILD_ORIGINAL',publicRelease=False,run=args.run,sourceCommit=args.source,sourceTree=tree,
    apkSha256=receipt['apkSha256'],apkBytes=apk.stat().st_size,versionCode=int(version),versionName=name,
    certificateSha256=certificates[0],package=package,receiptSha256=sha(args.receipt.read_bytes()),
    embeddedExecutionBinding=binding),indent=2))
