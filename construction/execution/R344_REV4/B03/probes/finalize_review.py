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
assert release['sourceCommit']==source and release['repairBatch']=='B03' and str(release['buildRun'])==run
binding=read(app/'release/field211_execution_policy.json')
policy=read(plan/'EXECUTION_POLICY.json')
scope_files=scope['fileMap']
assert set(scope_files)==set(git('diff','--name-only',read(Path(os.environ['R344_LEDGER']))['batches']['B02']['acceptance']['sourceCommit'],source).splitlines())
assert all(row['blob']==git('rev-parse',source+':'+path) for path,row in scope_files.items())
report=read(plan/'BATCH_REVIEW_TEMPLATE.json')
report.update(batch='B03',issues={k:{} for k in scope['issues']},controls={})
case_refs={
 '014':(['b03-unit-kills.jsonl','b03-cold-ready.jsonl','b03-upgrade-startup.json','b03-legacy-size.json','b02-field211-predecessor-upgrade.json'],['b03-startup.log','b02-upgrade-checksum-rejected.json']),
 '015':(['b03-retry.log','b03-native.json'],['b03-retry.log','b03-fair.log']),
 '016':(['b03-fair.log','b03-funnel.log'],['b03-fair.log','b03-scheduler-junit.xml']),
 '017':(['b03-funnel.log','b03-consumer.log','b03-native.json'],['b03-placeholder.log','b03-consumer.log','b03-scheduler-junit.xml'])}
control_refs={
 'CTRL-01':['rev4-dispatch.json','guard-regressions.json'],
 'CTRL-02':['field211-case-catalog.json','guard-regressions.json'],
 'CTRL-03':['field211-cases.json','batch-receipt.json','b03-jdbc-readback.json'],
 'CTRL-04':['rev4-dispatch.json','b02-field211-predecessor-upgrade.json','b02-upgrade-checksum-rejected.json'],
 'CTRL-05':['batch-receipt.json','field211-b01-pressure.json'],
 'CTRL-06':['dispatch-recovery.json','rev4-dispatch.json','guard-regressions.json']}
with zipfile.ZipFile(candidate/'engineering-originals.zip') as archive:
    raw=archive.read
    obj=lambda name: json.loads(raw(name))
    native=obj('b03-native.json')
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
    jdbc=obj('b03-jdbc-readback.json')
    assert jdbc['sourceCommit']==source and [c['exitCode'] for c in jdbc['cases']]==[0,0,73,0,0,0]
    for code,(positive,negative) in case_refs.items():
        key='R344-'+code
        links=cases['cases'][key]
        assert all(digest(raw(name))==links[name] for name in positive+negative)
        selected={k:{f:v[f] for f in ('argv','exitCode','sha256')} for k,v in native['cases'].items() if 'b03-'+k+'.log' in links}
        measured={k:v['readback'] for k,v in native['cases'].items() if k in selected}
        if code=='014':
            measured['cover']=obj('b03-upgrade-startup.json')
            seeded=obj('b03-legacy-size.json')
            selected['seed']={f:seeded[f] for f in ('argv','exitCode','sha256')}
            for filename in ('b03-unit-kills.jsonl','b03-cold-ready.jsonl'):
                samples=[json.loads(line) for line in raw(filename).splitlines()]
                selected[filename]=[dict(argv=v['argv'],exitCode=v['exitCode'],stopCommand=v['stopCommand'],stopExitCode=v['stopExitCode'],sha256=v['sha256']) for v in samples]
            measured['coldSamples']=[v['receipt'] for v in samples]
        row=report['issues'][key]
        row.update(scope['issues'][key],engineering='PASS',disposition='FIXED_AND_VERIFIED',
                   positive=positive,negative=negative,originalHashes=links,executedNativeCommands=selected,reopenedMeasurements=measured,
                   contentVerifier=dict(argv=cmd,exitCode=0),run=run,apkSha256=build['apkSha256'])
    for key,names in control_refs.items():
        report['controls'][key]=dict(status='PASS',originals={'engineering-originals.zip::'+n:digest(raw(n)) for n in names})
    report.update(templateOnly=False,sourceCommit=source,sourceTree=git('rev-parse',source+'^{tree}'),
                  policySha256=digest((plan/'EXECUTION_POLICY.json').read_bytes()),
                  previousAcceptanceSha256=binding['previousAcceptanceSha256'],fileMap=scope_files,
                  remainingEngineeringBlockers=[],formalRun=run,dispatchCommit=dispatch['dispatchCommit'],
                  userReportReview='PENDING_USER_REPORT',naturalQuality='NOT_PROVEN')
(candidate/'batch-review.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
