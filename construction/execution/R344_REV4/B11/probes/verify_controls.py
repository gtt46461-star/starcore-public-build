"""Collect inherited controls and final owner evidence on the signed source."""
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET
import yaml

app=Path.cwd()
probes=Path(__file__).resolve().parent
plan=Path(os.environ['R344_PLAN'])
output=Path(os.environ['RUNNER_TEMP'])/'engineering'
commands=[]

def run(command, log, cwd=app, *, expect_success=True):
    with (output/log).open('wb') as stream:
        result=subprocess.run(command,cwd=cwd,stdout=stream,stderr=subprocess.STDOUT)
    commands.append(dict(argv=list(map(str,command)),exitCode=result.returncode,original=log))
    if (result.returncode==0)!=expect_success:
        raise RuntimeError(f'{log} returned {result.returncode}')
    return result.returncode

py=[sys.executable,'-B']
dispatch=Path(os.environ.get('R344_DISPATCH_ROOT', app.parent/'dispatch'))
workflow=yaml.safe_load((dispatch/'.github/workflows/build-apk.yml').read_bytes())
device_scripts={step['name']:step['with']['script'] for step in workflow['jobs']['r342-candidate-build']['steps']
                if step.get('uses','').startswith('reactivecircus/android-emulator-runner@')}
assert len(device_scripts['Resume a real report with its original snapshot on the signed APK'].splitlines())==1
assert len(device_scripts['Verify R26 startup and the two predraw regressions on the original-signed APK'].splitlines())==1
for index,name in enumerate((
    'Resume a real report with its original snapshot on the signed APK',
    'Verify R26 startup and the two predraw regressions on the original-signed APK',
    'Verify cover upgrade, Android cases, and report exports on the same APK',
), 1):
    for line_number,line in enumerate(device_scripts[name].splitlines(),1):
        if line.strip():
            run(['/usr/bin/sh','-n','-c',line], f'b11-emulator-script-{index}-{line_number}.log')
run(['/usr/bin/sh','-n','-c','if [ "${R344_BATCH:-}" = B11 ]; then'],
    'b11-emulator-script-split-rejected.log', expect_success=False)
run(py+[probes/'verify_f15_query.py',app],'b08-f15-checkpoint-sql.log')
run(py+[probes/'cancel_campaign_entry.py',app,output.parent/'build/CI_BUILD_RECEIPT.json'],'b02-cancel-campaign-entry.log')
run(py+[plan/'validation/test_batch_guard.py','--result-json',output/'guard-regressions.json'],'guard-regressions.log')
run(py+[probes/'current_semantics.py',app,plan],'current-semantics.log')
run(py+[probes/'dispatch_recovery.py',dispatch],'dispatch-recovery.json')
gradle=['bash','gradlew','--no-daemon','--max-workers=4','-Pr312Development=true']
run(gradle+[':app:testDebugUnitTest','--tests','*Field173WriterFaultSnapshotScopeTest'],'writer-projection.log')
junit='TEST-com.ethk3.novaonepro.Field173WriterFaultSnapshotScopeTest.xml'
shutil.copyfile(app/'app/build/test-results/testDebugUnitTest'/junit,output/junit)
run(gradle+[':app:testDebugUnitTest','--tests','*R344B02StorageContractTest'],'b02-storage-junit.log')
storage='TEST-com.ethk3.novaonepro.R344B02StorageContractTest.xml'
shutil.copyfile(app/'app/build/test-results/testDebugUnitTest'/storage,output/storage)
run(gradle+[':app:testDebugUnitTest','--tests','*R344B03SchedulerContractTest','--tests','*R31PreparedWriteContractTest'],'b03-scheduler-junit.log')
scheduler='TEST-com.ethk3.novaonepro.R344B03SchedulerContractTest.xml'
shutil.copyfile(app/'app/build/test-results/testDebugUnitTest'/scheduler,output/'b03-scheduler-junit.xml')
run(py+[probes/'scheduler_jdbc.py','--repo',app,'--output',output/'b03-jdbc-readback.json'],'b03-current-jdbc.log')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B04RealtimeContractTest'],'b04-realtime-junit.log')
realtime='TEST-com.ethk3.novaonepro.R344B04RealtimeContractTest.xml'
junit_path=app/'app/build/test-results/testDebugUnitTest'/realtime
suite=ET.parse(junit_path).getroot()
assert int(suite.get('tests',0))>=2 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(junit_path,output/'b04-realtime-junit.xml')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B05CheckpointContractTest'],'b05-checkpoint-junit.log')
checkpoint=app/'app/build/test-results/testDebugUnitTest/TEST-com.ethk3.novaonepro.R344B05CheckpointContractTest.xml'
suite=ET.parse(checkpoint).getroot()
assert int(suite.get('tests',0))>=3 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(checkpoint,output/'b05-checkpoint-junit.xml')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B06TrainingContractTest'],'b06-training-junit.log')
training=app/'app/build/test-results/testDebugUnitTest/TEST-com.ethk3.novaonepro.r952.R344B06TrainingContractTest.xml'
suite=ET.parse(training).getroot()
assert int(suite.get('tests',0))>=2 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(training,output/'b06-training-junit.xml')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B07EvolutionContractTest'],'b07-evolution-junit.log')
evolution=app/'app/build/test-results/testDebugUnitTest/TEST-com.ethk3.novaonepro.strategyv2.R344B07EvolutionContractTest.xml'
suite=ET.parse(evolution).getroot()
assert int(suite.get('tests',0))>=3 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(evolution,output/'b07-evolution-junit.xml')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B08MatrixContractTest'],'b08-matrix-junit.log')
matrix=app/'app/build/test-results/testDebugUnitTest/TEST-com.ethk3.novaonepro.R344B08MatrixContractTest.xml'
suite=ET.parse(matrix).getroot()
assert int(suite.get('tests',0))>=2 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(matrix,output/'b08-matrix-junit.xml')
run(gradle+[':app:testDebugUnitTest','--tests','*R31FullFactoryProductionTest',
            '--tests','*R27QualityTest','--tests','*QualificationCalendarBoundaryR34Test',
            '--tests','*R344B09QualificationContractTest','--tests','*R344B10CoverageContractTest',
            '--tests','*RepairIssueTimelineR30Test','--tests','*R30IssueTimelineTest'],'b10-coverage-junit.log')
for cls in ('R31FullFactoryProductionTest','R27QualityTest','QualificationCalendarBoundaryR34Test',
            'R344B09QualificationContractTest','R344B10CoverageContractTest','RepairIssueTimelineR30Test',
            'R30IssueTimelineTest'):
    result=next((app/'app/build/test-results/testDebugUnitTest').glob('TEST-*.'+cls+'.xml'))
    suite=ET.parse(result).getroot()
    assert int(suite.get('tests',0))>0 and all(int(suite.get(key,-1))==0 for key in ('errors','failures','skipped'))
    shutil.copyfile(result,output/('b10-'+cls+'.xml'))
source=subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip()
assert source==os.environ['SOURCE']
assert not any(x.get('severity') in {'Error','Fatal'} for x in ET.parse(output/'lint-results-release.xml').iter('issue'))
with tempfile.TemporaryDirectory() as temp:
    checkout=Path(temp)/'app'
    subprocess.run(['git','worktree','add','-q','--detach',checkout,source],check=True)
    try:
        path=checkout/'app/src/debug/res/layout/r344_lint_rejection_probe.xml'
        assert not path.exists()
        path.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(probes/path.name,path)
        rc=run(gradle+[':app:lintDebug'],'lint-injected.log',checkout,expect_success=False)
        shutil.copyfile(checkout/'app/build/reports/lint-results-debug.xml',output/'lint-injected.xml')
        errors=[row.get('id') for row in ET.parse(output/'lint-injected.xml').iter('issue')
                if row.get('severity') in {'Error','Fatal'} and any(loc.get('file','').endswith(path.name) for loc in row.findall('location'))]
        assert {'HardcodedText','UnusedResources'}.issubset(errors), errors
    finally:
        subprocess.run(['git','worktree','remove','--force',checkout],check=True)
record=dict(sourceCommit=source,commands=commands,lintInjectedErrors=errors,lintRejectedExitCode=rc,
            fixtureSha256=hashlib.sha256((probes/path.name).read_bytes()).hexdigest())
(output/'host-controls.json').write_text(json.dumps(record,indent=2)+'\n')
run(py+[app/'tools/r344/b10_coverage_cases.py',app,Path(os.environ['STARCORE_FIELD211_PLAN_ROOT']),
        output/'b10-historical-owner-inventory.json'],'b10-historical-coverage.log')
run(gradle+[':app:testDebugUnitTest','--tests','*R344B11DeliveryContractTest'],'b11-delivery-junit.log')
final_junit=app/'app/build/test-results/testDebugUnitTest/TEST-com.ethk3.novaonepro.R344B11DeliveryContractTest.xml'
result=ET.parse(final_junit).getroot()
assert int(result.get('tests',0))>=2 and all(int(result.get(key,-1))==0 for key in ('errors','failures','skipped'))
shutil.copyfile(final_junit,output/'b11-delivery-junit.xml')
history=json.loads((output/'b11-accepted-history.json').read_bytes())
inspection=json.loads((output/'b11-apk-inspection.json').read_bytes())
assert history['sourceCommit']==inspection['identity']['sourceCommit']==source
assert len(history['published'])==len(history['ancestry'])==11 and len(history['owners'])==46
found=0
for card,owner in history['owners'].items():
    for locator,blob in owner.get('owners',{}).items():
        file,separator,method=locator.partition('::')
        current=subprocess.check_output(['git','rev-parse',source+':'+file],text=True).strip()
        assert current==blob,(card,locator)
        if separator:
            assert re.search(r'\b'+re.escape(method)+r'\s*\(', (app/file).read_text()),(card,locator)
            found+=1
record['finalOwnerMethodAnchors']=found
record['commands']=commands
(output/'host-controls.json').write_text(json.dumps(record,indent=2)+'\n')
