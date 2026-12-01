"""Bind the reviewed source/method map to verified, same-run signed originals."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

candidate, plan, scope_file = map(Path,sys.argv[1:])
app=Path.cwd()
read=lambda path: json.loads(path.read_bytes())
digest=lambda data: hashlib.sha256(data).hexdigest()
git=lambda *args: subprocess.check_output(['git',*args],text=True).strip()
scope=read(scope_file)
source=git('rev-parse','HEAD')
assert source==scope['sourceCommit']==os.environ['SOURCE']
build=read(candidate/'CI_BUILD_RECEIPT.json')
sdk=Path(os.environ['ANDROID_HOME'])/'build-tools/36.0.0'
index=Path(os.environ['RUNNER_TEMP'])/'b01-review-verified-assets.json'
cmd=[sys.executable,'-B','tools/r342/release_delivery.py','--candidate',str(candidate),'--source',source,
     '--stage',os.environ['STAGE'],'--sdk-tools',str(sdk),'--index',str(index)]
subprocess.run(cmd,check=True)
release=read(index)
run=os.environ['GITHUB_RUN_ID']
assert release['sourceCommit']==source and release['repairBatch']=='B01' and str(release['buildRun'])==run
binding=read(app/'release/field211_execution_policy.json')
policy=read(plan/'EXECUTION_POLICY.json')
scope_files=scope['fileMap']
assert set(scope_files)==set(git('diff','--name-only',policy['acceptedBaseline']['sourceCommit'],source).splitlines())
assert all(row['blob']==git('rev-parse',source+':'+path) for path,row in scope_files.items())
report=read(plan/'BATCH_REVIEW_TEMPLATE.json')
case_refs={
 '003': (['field211-b01-native-window.log','acceptance-window.json','signed-report-readbacks.json'],['field211-b01-group-cancel.log']),
 '004': (['check-memo-retry.jsonl'],['check-memo-retry-rejections.json']),
 '005': (['check-resume-transitions.jsonl','field211-b01-budget-readback.json','field211-predecessor-upgrade.json','signed-report-resume-readback.json','field211-b01-five-exports.json'],['check-resume-transitions-rejections.json','upgrade-checksum-rejected.json','field211-cancel.json','field211-b01-low-space-before.json']),
 '006': (['field211-b01-scope.log'],['field211-b01-scope-history.log']),
 '007': (['signed-report-readbacks.json','field211-b01-closure.log'],['field211-b01-missing-raw.log']),
 '008': (['field211-b01-pressure.log','signed-report-readbacks.json'],['field211-b01-pressure.json','R341-B02-01-T02-native.log'])}
control_refs={
 'CTRL-01':['rev4-dispatch.json','guard-regressions.json'],
 'CTRL-02':['field211-case-catalog.json','guard-regressions.json'],
 'CTRL-03':['field211-cases.json','batch-receipt.json'],
 'CTRL-04':['rev4-dispatch.json','field211-predecessor-upgrade.json','upgrade-checksum-rejected.json'],
 'CTRL-05':['batch-receipt.json','field211-b01-pressure.json'],
 'CTRL-06':['dispatch-recovery.json','rev4-dispatch.json','guard-regressions.json'],
 'B01-CTRL-01':['signed-report-readbacks.json','current-semantics.log','host-controls.json'],
 'B01-CTRL-02':['lint-release-receipt.json','lint-results-release.xml','lint-injected.xml','host-controls.json']}
with zipfile.ZipFile(candidate/'engineering-originals.zip') as archive:
    raw=archive.read
    obj=lambda name: json.loads(raw(name))
    native=obj('field211-b01-native.json')
    dispatch=obj('rev4-dispatch.json')
    cases=obj('field211-cases.json')
    sealed=obj('batch-receipt.json')
    assert sealed['sourceCommit']==native['sourceCommit']==dispatch['sourceCommit']==build['sourceCommit']==source
    assert cases['apkSha256']==sealed['apkSha256']==native['apkSha256']==build['apkSha256']
    assert all(sealed[k]=='NOT_RUN' for k in ['natural','physical24h','physical72h'])
    assert obj('guard-regressions.json')['successful'] and obj('guard-regressions.json')['testsRun']>=50
    assert obj('lint-release-receipt.json')['exitCode']==0 and obj('host-controls.json')['lintRejectedExitCode']!=0
    assert obj('dispatch-recovery.json')['partialUpload']['publicRetryExitCode']==0
    assert all(row['completed'] for row in obj('b01-scenario-outcomes.json')['outcomes'].values())
    for code,(positive,negative) in case_refs.items():
        key='R344-'+code
        links=cases['cases'][key]
        assert all(digest(raw(name))==links[name] for name in positive+negative)
        selected={k:v for k,v in native['cases'].items() if 'field211-b01-'+k+'.log' in links}
        row=report['issues'][key]
        row.update(scope['issues'][key],engineering='PASS',disposition='FIXED_AND_VERIFIED',
                   positive=positive,negative=negative,originalHashes=links,executedNativeCommands=selected,
                   contentVerifier=dict(argv=cmd,exitCode=0),run=run,apkSha256=build['apkSha256'])
    for key,names in control_refs.items():
        report['controls'][key]=dict(status='PASS',originals={'engineering-originals.zip::'+n:digest(raw(n)) for n in names})
    report.update(templateOnly=False,sourceCommit=source,sourceTree=git('rev-parse',source+'^{tree}'),
                  policySha256=digest((plan/'EXECUTION_POLICY.json').read_bytes()),
                  previousAcceptanceSha256=binding['previousAcceptanceSha256'],fileMap=scope_files,
                  remainingEngineeringBlockers=[],formalRun=run,dispatchCommit=dispatch['dispatchCommit'],
                  userReportReview='PENDING_USER_REPORT',naturalQuality='NOT_PROVEN')
(candidate/'batch-review.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
