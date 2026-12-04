"""Populate the B10 review from content verified on the exact signed build."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as ET
import zipfile

candidate, plan, scope_path = map(Path, sys.argv[1:])
app = Path.cwd()
scope = json.loads(scope_path.read_bytes())
ledger = json.loads(Path(os.environ['R344_LEDGER']).read_bytes())
source, run = os.environ['SOURCE'], os.environ['GITHUB_RUN_ID']
sha = lambda raw: hashlib.sha256(raw).hexdigest()
def git(*args):
    return subprocess.check_output(['git', *args], text=True).strip()

assert source == scope['sourceCommit'] == git('rev-parse','HEAD') and scope['mode'] == 'RELEASE'
prior = ledger['batches']['B09']
assert prior['status'] == 'SIGNED_ENGINEERING_ACCEPTED' and ledger['batches']['B10']['status'] == 'ACTIVE'
assert set(scope['fileMap']) == set(git('diff','--name-only',prior['acceptance']['sourceCommit'],source).splitlines())
assert all(row['blob'] == git('rev-parse',source+':'+name) for name,row in scope['fileMap'].items())

index = Path(os.environ['RUNNER_TEMP']) / 'b10-verified-delivery.json'
command = [sys.executable,'-B','tools/r342/release_delivery.py','--candidate',str(candidate),
           '--source',source,'--stage',os.environ['STAGE'],'--index',str(index),'--sdk-tools',
           str(Path(os.environ['ANDROID_HOME'])/'build-tools/36.0.0')]
subprocess.run(command, check=True)
delivery = json.loads(index.read_bytes())
build = json.loads((candidate/'CI_BUILD_RECEIPT.json').read_bytes())
binding = json.loads((app/'release/field211_execution_policy.json').read_bytes())
assert delivery['sourceCommit'] == build['sourceCommit'] == source and delivery['repairBatch'] == 'B10'
assert str(delivery['buildRun']) == str(build['ciRun']) == run
assert ledger['batches']['B10']['previousAcceptanceSha256'] == binding['previousAcceptanceSha256'] == prior['acceptanceSha256']

sys.path[:0] = [str(app/'tools/r344'),str(app/'tools/r33'),str(app/'tools/r342')]
from b10_coverage_cases import POSITIVE, NEGATIVE, verify
control_refs = {
    'CTRL-01':['rev4-dispatch.json','guard-regressions.json'],
    'CTRL-02':['field211-case-catalog.json','b10-historical-owner-inventory.json','host-controls.json'],
    'CTRL-03':['field211-cases.json','batch-receipt.json','b10-timeline-native.json',
               'b10-R344B10CoverageContractTest.xml','b10-b09-mainline-readback.json'],
    'CTRL-04':['rev4-dispatch.json','b02-field211-predecessor-upgrade.json','b02-upgrade-checksum-rejected.json'],
    'CTRL-05':['batch-receipt.json','field211-b10-metric-layers-valid.json','b01-scenario-outcomes.json'],
    'CTRL-06':['dispatch-recovery.json','rev4-dispatch.json','guard-regressions.json'],
}
report = json.loads((plan/'BATCH_REVIEW_TEMPLATE.json').read_bytes())
with zipfile.ZipFile(candidate/'engineering-originals.zip') as archive:
    def obj(name):
        return json.loads(archive.read(name))
    verify(build['fieldRepair211'],archive.read,build['apkSha256'],run)
    check,native,dispatch,sealed,guard = map(obj,('field211-cases.json','b10-timeline-native.json',
        'rev4-dispatch.json','batch-receipt.json','guard-regressions.json'))
    card = 'R344-045'
    assert set(check['cases']) == set(scope['issues']) == {card}
    assert native['identity']['apkSha256'] == build['apkSha256'] == sealed['apkSha256'] == check['apkSha256']
    assert native['exitCode'] == 0 and native['identity']['sourceCommit'] == dispatch['sourceCommit'] == source
    assert native['identity']['run'] == dispatch['run'] == run
    assert guard['successful'] and guard['testsRun'] >= 50
    assert obj('lint-release-receipt.json')['exitCode'] == 0 and obj('host-controls.json')['lintRejectedExitCode'] != 0
    assert obj('dispatch-recovery.json')['partialUpload']['publicRetryExitCode'] == 0
    assert all(row['completed'] for row in obj('b01-scenario-outcomes.json')['outcomes'].values())
    assert all(sealed[key] == 'NOT_RUN' for key in ('natural','physical24h','physical72h'))
    for suite in ('R344B10CoverageContractTest','RepairIssueTimelineR30Test','R30IssueTimelineTest'):
        xml = ET.fromstring(archive.read('b10-'+suite+'.xml'))
        assert int(xml.get('tests',0)) > 0 and all(xml.get(key) == '0' for key in ('errors','failures','skipped'))
    links = check['cases'][card]
    assert all(links[name] == sha(archive.read(name)) for name in POSITIVE + NEGATIVE)
    measures = obj(POSITIVE[0])
    readbacks = {name:(list(map(json.loads,archive.read(name).splitlines())) if name.endswith('.jsonl') else obj(name))
                 for name in POSITIVE + NEGATIVE if name != POSITIVE[0]}
    reviewed = {card:dict(scope['issues'][card],engineering='PASS',disposition='FIXED_AND_VERIFIED',
                         positive=POSITIVE,negative=NEGATIVE,originalHashes=links,run=run,apkSha256=build['apkSha256'],
                         executedNativeCommands={'opportunities':native,'predecessor-mainline':obj('b10-b09-mainline-readback.json')},
                         reopenedMeasurements={'statusLayers':measures['statusLayers'],'historicalCoverage':measures['historicalCoverage'],
                                               'checkCount':len(measures['checks']),'researchObjectCount':len(measures['objectCoverage']['researchObjects']),
                                               'matrixCount':len(measures['objectCoverage']['matrices'])},
                         contractReadbacks=readbacks,contentVerifier={'argv':command,'exitCode':0})}
    controls = {key:{'status':'PASS','originals':{'engineering-originals.zip::'+name:sha(archive.read(name)) for name in files}}
                for key,files in control_refs.items()}
    report.update(templateOnly=False,batch='B10',sourceCommit=source,sourceTree=git('rev-parse','HEAD^{tree}'),
                  policySha256=sha((plan/'EXECUTION_POLICY.json').read_bytes()),issues=reviewed,controls=controls,
                  previousAcceptanceSha256=binding['previousAcceptanceSha256'],fileMap=scope['fileMap'],
                  remainingEngineeringBlockers=[],formalRun=run,dispatchCommit=dispatch['dispatchCommit'],
                  userReportReview='PENDING_USER_REPORT',naturalQuality='NOT_PROVEN')
(candidate/'batch-review.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
