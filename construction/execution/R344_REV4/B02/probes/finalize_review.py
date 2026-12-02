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
assert release['sourceCommit']==source and release['repairBatch']=='B02' and str(release['buildRun'])==run
binding=read(app/'release/field211_execution_policy.json')
policy=read(plan/'EXECUTION_POLICY.json')
scope_files=scope['fileMap']
assert set(scope_files)==set(git('diff','--name-only',read(Path(os.environ['R344_LEDGER']))['batches']['B01']['acceptance']['sourceCommit'],source).splitlines())
assert all(row['blob']==git('rev-parse',source+':'+path) for path,row in scope_files.items())
report=read(plan/'BATCH_REVIEW_TEMPLATE.json')
report.update(batch='B02',issues={k:{} for k in scope['issues']},controls={})
case_refs={
 '009':(['b02-custody.log','b02-full-raw-replacement.json','field211-b01-five-exports.json'],['b02-snapshot.log','b02-cancel-readback.json']),
 '010':(['b02-retention.log','b02-table-growth.json','b02-compaction-readback.json','b02-deferred-replay.json'],['b02-compaction-logcat.txt','b02-deferred.log']),
 '011':(['b02-overflow.log','b02-research-after-drain.json'],['b02-mutable-revision.json','b02-inherited-writer.json']),
 '012':(['recoverAfterProcessDeathAndDrainOriginal.log'],['persistBeforeProcessDeathAndRecordIndependentLoss.log']),
 '013':(['b02-startup-upgrade.json','b02-startup-attachment.json','b02-startup-member.bin','b02-startup-closed.frames'],['b02-startup.log','b02-startup-missing.log'])}
control_refs={
 'CTRL-01':['rev4-dispatch.json','guard-regressions.json'],
 'CTRL-02':['field211-case-catalog.json','guard-regressions.json'],
 'CTRL-03':['field211-cases.json','batch-receipt.json'],
 'CTRL-04':['rev4-dispatch.json','b02-field211-predecessor-upgrade.json','b02-upgrade-checksum-rejected.json'],
 'CTRL-05':['batch-receipt.json','field211-b01-pressure.json'],
 'CTRL-06':['dispatch-recovery.json','rev4-dispatch.json','guard-regressions.json']}
with zipfile.ZipFile(candidate/'engineering-originals.zip') as archive:
    raw=archive.read
    obj=lambda name: json.loads(raw(name))
    native=obj('b02-storage-suite.json')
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
        selected={k:v for k,v in native['cases'].items() if 'b02-'+k+'.log' in links}
        measured={}
        documents={
            '009':[('b02-full-raw-replacement',None,('distinctSnapshots','protectedOriginals','readySnapshot','profileRejection','leaseRejection'))],
            '010':[('b02-deferred-replay',None,('verifiedConsumerCursor','readableCombinations','retiredActionRows','afterPruneActionRows','corruptColdRejected','actionArchiveSha256','deferredArchiveSha256')),
                   ('b02-table-growth',None,('added','retained','retired','pinnedCopies','afterRollback','dbBytes'))],
            '011':[('b02-research-after-drain',None,('rows','researchDatasetSha256','depthBeforeResearch','verifiedOverflowEvents'))],
            '012':[('b02-writer-restart','before',('businessCount','lossCount','lossRanges','eventSha256')),
                   ('b02-writer-restart','after',('businessCount','lossCount','lossRanges','eventSha256'))],
            '013':[('b02-startup-upgrade','before',('installedVersion','open')),('b02-startup-upgrade','after',('installedVersion','allFrames','interrupted','open'))]
        }
        for name,side,fields in documents[code]:
            proof=obj(name+'.json')
            if side:proof=proof[side]
            label=name+('-'+side if side else '')
            selected[label]={k:proof[k] for k in ('argv','exitCode','rawSha256')}
            values=proof['value'] if code=='012' else proof['readback']
            measured[label]={k:values[k] for k in fields}
        if code=='009':
            cancellation=obj('b02-cancel-readback.json')
            assert cancellation['ack']['reason']=='REPORT_USER_CANCEL' and cancellation['terminal']['lastReason']=='REPORT_USER_CANCEL'
            measured['cancellation']={k:cancellation[k] for k in ('observed','ack','terminal','release','published')}
        if code=='010':measured['recoveredFiles']=obj('b02-compaction-readback.json')['recovered']['files']
        if code=='011':
            admission=obj('b02-inherited-writer.json')
            selected['inheritedWriter']={k:admission[k] for k in ('argv','exitCode','eventsSha256','traceSha256')}
            measured['corruptOriginalRejected']=obj('b02-mutable-revision.json')['readback']['corruptOriginalRejected']
        if code=='013':measured['attachments']=obj('b02-startup-attachment.json')['stats']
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
