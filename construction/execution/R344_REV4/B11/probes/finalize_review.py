"""Bind the final card and common controls to the candidate used by formal release."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

candidate, plan, review_scope = map(Path,sys.argv[1:])
scope = json.loads(review_scope.read_bytes())
ledger = json.loads(Path(os.environ['R344_LEDGER']).read_bytes())
source, run = os.environ['SOURCE'], os.environ['GITHUB_RUN_ID']
app = Path.cwd()
digest = lambda raw: hashlib.sha256(raw).hexdigest()


def git(*args):
    return subprocess.check_output(['git',*args],text=True).strip()


previous = ledger['batches']['B10']
assert previous['status']=='SIGNED_ENGINEERING_ACCEPTED' and ledger['batches']['B11']['status']=='ACTIVE'
assert source==git('rev-parse','HEAD')==scope['sourceCommit'] and scope['mode']=='RELEASE'
assert set(scope['fileMap'])==set(git('diff','--name-only',previous['acceptance']['sourceCommit'],source).splitlines())
assert all(item['blob']==git('rev-parse',source+':'+file) for file,item in scope['fileMap'].items())
build = json.loads((candidate/'CI_BUILD_RECEIPT.json').read_bytes())
binding = json.loads((app/'release/field211_execution_policy.json').read_bytes())
assert source==build['sourceCommit'] and str(build['ciRun'])==run
assert binding['previousAcceptanceSha256']==ledger['batches']['B11']['previousAcceptanceSha256']==previous['acceptanceSha256']
index = Path(os.environ['RUNNER_TEMP'])/'b11-publication-verified.json'
argv = [sys.executable,'-B','tools/r342/release_delivery.py','--candidate',str(candidate),'--source',source,
        '--stage',os.environ['STAGE'],'--index',str(index),'--sdk-tools',str(Path(os.environ['ANDROID_HOME'])/'build-tools/36.0.0')]
subprocess.run(argv,check=True)

sys.path[:0] = [str(app/'tools/r344'),str(app/'tools/r33'),str(app/'tools/r342')]
from b11_delivery_cases import POSITIVE, NEGATIVE, verify

refs = {
    'CTRL-01':['rev4-dispatch.json','guard-regressions.json','b11-accepted-history.json'],
    'CTRL-02':['field211-case-catalog.json','b11-accepted-history.json','host-controls.json'],
    'CTRL-03':['field211-cases.json','batch-receipt.json','b11-delivery-junit.xml','b11-signed-native-cases.json','b11-startup-first.json'],
    'CTRL-04':['b02-field211-predecessor-upgrade.json','b02-upgrade-checksum-rejected.json',
               'b02-upgrade-cleared-database-rejected.json','b02-startup-upgrade.json'],
    'CTRL-05':['batch-receipt.json','b11-saf-report-original.json','signed-report-readbacks.json','b01-scenario-outcomes.json','b11-report-resume.json','b11-early-signed-report-resume-readback.json'],
    'CTRL-06':['dispatch-recovery.json','rev4-dispatch.json','guard-regressions.json','b11-apk-inspection.json'],
}
review = json.loads((plan/'BATCH_REVIEW_TEMPLATE.json').read_bytes())
with zipfile.ZipFile(candidate/'engineering-originals.zip') as archive:
    def obj(name):
        return json.loads(archive.read(name))
    verify(build['fieldRepair211'],archive.read,build['apkSha256'],run)
    case, sealed, dispatch = map(obj,('field211-cases.json','batch-receipt.json','rev4-dispatch.json'))
    delivered = json.loads(index.read_bytes())
    assert delivered['sourceCommit']==dispatch['sourceCommit']==source and delivered['repairBatch']=='B11'
    assert str(delivered['buildRun'])==dispatch['run']==run and case['apkSha256']==sealed['apkSha256']==build['apkSha256']
    assert all(sealed[key]=='NOT_RUN' for key in ('physical24h','physical72h','natural'))
    assert obj('guard-regressions.json')['successful'] and obj('guard-regressions.json')['testsRun']>=50
    assert obj('lint-release-receipt.json')['exitCode']==0 and obj('host-controls.json')['lintRejectedExitCode']!=0
    assert obj('dispatch-recovery.json')['partialUpload']['publicRetryExitCode']==0
    assert all(row['completed'] for row in obj('b01-scenario-outcomes.json')['outcomes'].values())
    resume, startup = map(obj, ('b11-report-resume.json', 'b11-startup-first.json'))
    for regression in (resume, startup):
        assert (regression['field'], regression['apkSha256'], regression['run']) == (
            build['fieldRepair211'], build['apkSha256'], run)
        assert regression['originals']
        for name, expected in regression['originals'].items():
            with archive.open(name) as original:
                assert hashlib.file_digest(original, 'sha256').hexdigest() == expected
    result = obj('b11-early-signed-report-resume-readback.json')
    assert resume['exitCode'] == 0 and result['status'] == 'PASS'
    assert (result['sourceCommit'], result['apkSha256'], str(result['run'])) == (source, build['apkSha256'], run)
    assert all(result['before'][key] == result['reopened'][key] for key in ('jobId', 'snapshotSha256', 'snapshotBytes'))
    assert result['attemptAfter'] > result['before']['attemptAtStop']
    assert result['encryptedSha256'] == resume['originals']['b11-early-signed-report-resume-raw.zip.cms']
    assert startup['installedApkSha256'] == build['apkSha256'] and len(startup['cases']) == 3
    assert {row['selector'].split('#')[1] for row in startup['cases']} == {
        'activeRuntimeOwnsModernContinuityAndCommitsItsLane',
        'canonicalCommitReopensCaptureOnTheSameDraw', 'eachPredrawSettlesOnceAndFeedsTheNextCycle',
    }
    assert all(row['status'] == 'PASS' and row['junitTests'] == 1 and row['exitCode'] == 0
               and (row['sourceCommit'], row['apkSha256'], row['buildRun']) == (source, build['apkSha256'], run)
               for row in startup['cases'])
    junit = ET.fromstring(archive.read('b11-delivery-junit.xml'))
    assert int(junit.get('tests',0))>=2 and all(junit.get(k)=='0' for k in ('errors','failures','skipped'))
    card='R344-046'
    assert set(case['cases'])==set(scope['issues'])=={card}
    links=case['cases'][card]
    assert all(links[name]==digest(archive.read(name)) for name in (POSITIVE,NEGATIVE))
    positive,negative=map(obj,(POSITIVE,NEGATIVE))
    rows={card:dict(scope['issues'][card],engineering='PASS',disposition='FIXED_AND_VERIFIED',
                    positive=[POSITIVE],negative=[NEGATIVE],originalHashes=links,run=run,apkSha256=build['apkSha256'],
                    executedNativeCommands=obj('b11-signed-native-cases.json'),
                    inheritedStartupRegressions=startup['cases'],
                    inheritedReportResume={key:result[key] for key in ('before', 'attemptAfter')},
                    reopenedMeasurements=positive,contractReadbacks={NEGATIVE:negative},
                    contentVerifier={'argv':argv,'exitCode':0})}
    controls={key:{'status':'PASS','originals':{
        'engineering-originals.zip::'+name:digest(archive.read(name)) for name in names}} for key,names in refs.items()}
    review.update(templateOnly=False,batch='B11',sourceCommit=source,sourceTree=git('rev-parse','HEAD^{tree}'),
                  policySha256=digest((plan/'EXECUTION_POLICY.json').read_bytes()),issues=rows,controls=controls,
                  previousAcceptanceSha256=binding['previousAcceptanceSha256'],fileMap=scope['fileMap'],
                  remainingEngineeringBlockers=[],formalRun=run,dispatchCommit=dispatch['dispatchCommit'],
                  userReportReview='PENDING_USER_REPORT',naturalQuality='NOT_PROVEN')
(candidate/'batch-review.json').write_text(json.dumps(review,ensure_ascii=False,indent=2)+'\n')
