"""Verify the cumulative signed history and the final installed delivery."""
import argparse
import base64
from concurrent.futures import ThreadPoolExecutor
from copy import deepcopy
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import uuid
import zipfile

sys.path.insert(0,str(Path(__file__).resolve().parent))
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'r33'))
import b01_report_cases as reports
import b03_scheduler_cases as scheduler
import b09_qualification_cases as qualification
import b10_coverage_cases as coverage
from verify_plan_binding import read, require, sha, write_json


REPO = Path(__file__).resolve().parents[2]
PROJECT = 'gtt46461-star/starcore-public-build'
PREFIX = 'construction/execution/R344_REV4'
CERT = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
PACKAGE = 'com.starcore.research.r13'
BATCHES = tuple(f'B{i:02d}' for i in range(12))
HISTORY = 'b11-accepted-history.json'
ARTIFACTS = 'b11-apk-inspection.json'
NATIVE = 'b11-signed-native-cases.json'
REPORT = 'b11-saf-report-original.json'
POSITIVE = 'field211-b11-final-delivery-valid.json'
NEGATIVE = 'field211-b11-final-delivery-reject.json'
REFS = {'R344-046': (POSITIVE, NEGATIVE)}
CASES = {
    'installed-identity': 'R344B11DeliveryNativeTest#reopensInstalledIdentityAndCommittedRuntimeReceipt',
    'modern-mainline': qualification.METHODS['modern-mainline'],
    'coverage-timeline': coverage.METHOD,
}
RECOVERY_REQUESTS = {'B01':'hosted-recovery-request.json','B07':'review-recovery-request.json'}


def git(*args):
    return subprocess.check_output(['git', '-C', str(REPO), *args])


def sealed(data):
    return hashlib.sha256((json.dumps(data, ensure_ascii=False, sort_keys=True, indent=2)+'\n').encode()).hexdigest()


def rejected(action, reason):
    try:
        action()
    except ValueError as failure:
        require(str(failure) == reason, 'B11_WRONG_REFUSAL:' + str(failure))
        return {'expected': reason, 'observed': str(failure), 'exitCode': 1}
    raise ValueError('B11_EXPECTED_REFUSAL:' + reason)


def require_prior_chain(ledger):
    records = ledger['batches']
    require(set(records) == set(BATCHES), 'B11_BATCH_ROSTER')
    predecessor = None
    for name in BATCHES[:-1]:
        row = records[name]
        accept = row.get('acceptance')
        require(row['status']=='SIGNED_ENGINEERING_ACCEPTED' and accept and accept['batch']==name,
                'B11_MISSING_SIGNED_BATCH:' + name)
        require(accept.get('previousAcceptanceSha256') == predecessor, 'B11_ACCEPTANCE_LINK:' + name)
        predecessor = sealed(accept)
        require(row['acceptanceSha256'] == predecessor, 'B11_ACCEPTANCE_DIGEST:' + name)
    require(records['B11']['status']=='ACTIVE' and records['B11']['previousAcceptanceSha256']==predecessor,
            'B11_ACTIVE_PREDECESSOR')
    return {batch: records[batch] for batch in BATCHES[:-1]}


def artifact_path(batch, acceptance):
    source = acceptance['sourceCommit']
    version = acceptance['versionCode']
    filename = f'STARCORE-R342-{version}-{source[:12]}-release.apk'
    if batch != 'B00':
        require(acceptance['originalContentVerification']['assetSha256'][filename] == acceptance['apkSha256'],
                'B11_PRIOR_PUBLIC_ASSET:' + batch)
    tag = f'r34.2-B{int(batch[1:])+1:02d}-{source[:12]}'
    return filename, f'https://github.com/{PROJECT}/releases/download/{tag}/{filename}'


def read_previous_receipts(ledger_commit, prior, source):
    ancestry = {}
    owner_map = {}
    preceding_source = None
    for batch, state in prior.items():
        acceptance = state['acceptance']
        commit = acceptance['sourceCommit']
        tree = git('rev-parse', commit+'^{tree}').decode().strip()
        require(tree == acceptance['sourceTree'], 'B11_HISTORICAL_SOURCE_TREE:' + batch)
        git('merge-base', '--is-ancestor', commit, source)
        if preceding_source:
            git('merge-base', '--is-ancestor', preceding_source, commit)
            require(preceding_source != commit, 'B11_REPEATED_APP_SOURCE:' + batch)
        preceding_source = commit
        record = dict(sourceCommit=commit, sourceTree=tree, receiptSha256=state['acceptanceSha256'],
                      versionCode=acceptance['versionCode'], ciRun=acceptance['ciRun'], apkSha256=acceptance['apkSha256'])
        if batch == 'B00':
            record['inherited'] = True
            for card in acceptance['issueIds']:
                owner_map[card] = {'batch': batch, 'scope': 'INHERITED_BASELINE', 'sourceCommit': commit}
        else:
            path = f'{PREFIX}/{batch}/runs/{acceptance["ciRun"]}'
            review_raw = git('show', f'{ledger_commit}:{path}/batch-review.json')
            review = json.loads(review_raw)
            checked = json.loads(git('show', f'{ledger_commit}:{path}/check.json'))
            final = json.loads(git('show', f'{ledger_commit}:{path}/accept.json'))
            require(hashlib.sha256(review_raw).hexdigest() == acceptance['reviewSha256']
                    and review['sourceCommit']==commit and review['sourceTree']==tree
                    and str(review['formalRun'])==str(acceptance['ciRun'])
                    and final['acceptance']==acceptance
                    and checked['candidateSha256']==final['candidateSha256']==acceptance['prepublicationCandidateSha256'],
                    'B11_PRIOR_REVIEW_IDENTITY:' + batch)
            require(acceptance['originalContentVerification']['publicationReadback']['status']
                    == 'DOWNLOADED_AND_REOPENED_BY_EXISTING_PUBLICATION_OWNER', 'B11_PRIOR_PUBLIC_READBACK:' + batch)
            record.update(dispatchCommit=review['dispatchCommit'], reviewSha256=acceptance['reviewSha256'],
                          candidateSha256=checked['candidateSha256'], reviewPath=path + '/batch-review.json')
            if batch in RECOVERY_REQUESTS:
                request_raw = git('show',f'{ledger_commit}:{path}/{RECOVERY_REQUESTS[batch]}')
                request = json.loads(request_raw)
                require(request['sourceCommit']==commit and request['originalBuildRun']==acceptance['ciRun']
                        and request['buildDispatchCommit']==review['dispatchCommit'], 'B11_RECOVERED_BUILD_IDENTITY:' + batch)
                if batch == 'B01':
                    writer = json.loads(git('show',f'{ledger_commit}:{path}/hosted/accepted-writer.json'))
                    require(writer['acceptanceSha256']==state['acceptanceSha256'], 'B11_B01_RECOVERY_WRITER')
                    publication = str(writer['publicationRun'])
                else:
                    written_check = git('log','-1','--format=%s',ledger_commit,'--',path+'/check.json').decode().strip()
                    recovery_run = re.search(r'in build '+re.escape(acceptance['ciRun'])+r', publication ([0-9]+)$',written_check)
                    require(recovery_run and request['apkSha256']==acceptance['apkSha256'], 'B11_B07_RECOVERY_CHECK')
                    publication = recovery_run[1]
                record['recovery'] = dict(publicationRun=publication, requestSha256=hashlib.sha256(request_raw).hexdigest())
            for card, detail in review['issues'].items():
                owners = {}
                for method in detail['productionMethods']:
                    file = method.split('::',1)[0]
                    owners[method] = git('rev-parse',source+':'+file).decode().strip()
                require(card not in owner_map and detail['engineering']=='PASS' and owners,
                        'B11_DUPLICATE_OR_UNVERIFIED_OWNER:' + card)
                owner_map[card] = dict(batch=batch, sourceCommit=commit, owners=owners,
                                       positive=detail['positive'], negative=detail['negative'])
        ancestry[batch] = record
    required = {card for row in prior.values() for card in row['acceptance']['issueIds']}
    require(len(required)==45 and set(owner_map)==required, 'B11_FINAL_OWNER_SCOPE')
    parent = owner_map['R344-043']
    registry_owners = {method: blob for method,blob in parent['owners'].items() if 'EvidenceContractStoreR31.java::' in method}
    registry_positive = 'field211-b09-registry-valid.json'
    registry_negative = 'field211-b09-registry-errors.json'
    require(registry_owners and registry_positive in parent['positive'] and registry_negative in parent['negative'],
            'B11_REGISTRY_SUBPROBLEM_ORIGINALS')
    owner_map['R344-043-S01'] = dict(batch='B09', sourceCommit=parent['sourceCommit'],
                                    parent='R344-043', owners=registry_owners,
                                    positive=[registry_positive], negative=[registry_negative])
    return ancestry, owner_map


def signed_apk(path, expected, tools):
    command = [str(tools/'apksigner'),'verify','--verbose','--print-certs',str(path)]
    signature = subprocess.check_output(command,text=True)
    certs = set(re.findall(r'^Signer #[0-9]+ certificate SHA-256 digest: ([a-f0-9]{64})$',signature,re.M))
    require(certs=={CERT}, 'B11_ORIGINAL_CERTIFICATE')
    badging = subprocess.check_output([tools/'aapt','dump','badging',path],text=True)
    fields = re.search(r"^package: name='([^']+)' versionCode='([0-9]+)'",badging,re.M)
    require(fields and fields[1]==PACKAGE and int(fields[2])==expected['versionCode'], 'B11_APK_VERSION_CODE')
    with zipfile.ZipFile(path) as apk:
        identity = json.loads(apk.read('assets/diagnostics/build-identity-r334.json'))
    require(identity['source_commit']==expected['sourceCommit'] and identity['source_tree']==expected['sourceTree']
            and identity['source_dirty'] is False, 'B11_EMBEDDED_SOURCE_IDENTITY')
    actual = sha(path)
    require(actual==expected['apkSha256'], 'B11_APK_SHA256')
    return {'bytes':path.stat().st_size,'apkSha256':actual,'versionCode':int(fields[2]),
            'certificateSha256':CERT,'sourceCommit':identity['source_commit'],'sourceTree':identity['source_tree']}


def checked_zip(body, filename, digest):
    with zipfile.ZipFile(io.BytesIO(body)) as archive:
        require(archive.namelist()==[filename],'B11_APK_ZIP_SET')
        require(hashlib.sha256(archive.read(filename)).hexdigest()==digest,'B11_APK_ZIP_MEMBER_BYTES')


def apk_zip(name, body):
    with io.BytesIO() as data:
        with zipfile.ZipFile(data,'w',compression=zipfile.ZIP_STORED) as archive:
            archive.writestr(name,body)
        return data.getvalue()


def download_history(prior, ancestry, directory, tools):
    def download(batch):
        filename,url = artifact_path(batch,prior[batch]['acceptance'])
        path = directory/filename
        argv = ['curl','--fail','--silent','--show-error','--location','--retry','3','--max-time','120','--output',str(path),url]
        subprocess.run(argv,check=True)
        identity = signed_apk(path, ancestry[batch], tools)
        row = dict(identity,url=url,downloadCommand=argv,downloadExitCode=0)
        if batch != 'B00':
            record = ancestry[batch]
            api = ['gh','api',f'repos/{PROJECT}/actions/runs/{record["ciRun"]}']
            workflow = json.loads(subprocess.check_output(api))
            require(workflow['head_sha']==record['dispatchCommit'] and workflow['head_branch']=='construction/r27-20261028',
                    'B11_DISPATCH_RUN:' + batch)
            row.update(runCommand=api,dispatchCommit=workflow['head_sha'],originalWorkflowStatus=workflow['conclusion'])
            if 'recovery' in record:
                jobs = json.loads(subprocess.check_output(api[:-1]+[api[-1]+'/jobs']))['jobs']
                require(any(j['name']=='r342-candidate-build' and j['conclusion']=='success' for j in jobs),
                        'B11_RECOVERY_ORIGINAL_BUILD:' + batch)
                publication = record['recovery']['publicationRun']
                published = json.loads(subprocess.check_output(['gh','api',f'repos/{PROJECT}/actions/runs/{publication}']))
                require(published['head_branch']=='construction/r27-20261028' and published['conclusion']=='success',
                        'B11_RECOVERY_PUBLICATION_RUN:' + batch)
                request_url = f'repos/{PROJECT}/contents/.github/r342-release-request.json?ref={published["head_sha"]}'
                request_asset = json.loads(subprocess.check_output(['gh','api',request_url]))
                request = json.loads(base64.b64decode(request_asset['content']))
                require(request['source']==record['sourceCommit'] and str(request['recoveryBuild'])==record['ciRun']
                        and request['repairBatch']==batch, 'B11_RECOVERY_ORIGINAL_REQUEST:' + batch)
                row.update(publicationRun=publication,publicationDispatchCommit=published['head_sha'],
                           workflowStatus=published['conclusion'])
            else:
                require(workflow['conclusion']=='success','B11_WORKFLOW_FAILED:' + batch)
                row.update(publicationRun=record['ciRun'],publicationDispatchCommit=workflow['head_sha'],
                           workflowStatus=workflow['conclusion'])
        return batch, row, path

    with ThreadPoolExecutor(max_workers=3) as pool:
        downloaded = list(pool.map(download, BATCHES[:-1]))
    return {batch:row for batch,row,path in downloaded}, {batch:path for batch,row,path in downloaded}


def collect_host_history(ledger_path, output, build, apk, sdk):
    ledger = read(ledger_path)
    prior = require_prior_chain(ledger)
    dispatch = read(output/'rev4-dispatch.json')
    ancestry, owners = read_previous_receipts(dispatch['ledgerCommit'],prior,build['sourceCommit'])
    expected = dict(build['fieldRepair211'],apkSha256=build['apkSha256'])
    identity = signed_apk(apk,expected,sdk)
    with tempfile.TemporaryDirectory(prefix='b11-reopened-release-history-') as scratch:
        directory = Path(scratch)
        published, files = download_history(prior,ancestry,directory,sdk)
        different_apk = directory/'wrong-signer.apk'
        key = directory/'disposable-wrong-signer.p12'
        fixture_password = 'b11-disposable-fixture'
        subprocess.run(['keytool','-genkeypair','-keystore',str(key),'-storetype','PKCS12','-alias','fixture',
                        '-storepass',fixture_password,'-keyalg','RSA','-keysize','2048','-validity','2',
                        '-dname','CN=Disposable B11 Certificate Probe'],check=True)
        subprocess.run([sdk/'apksigner','sign','--ks',key,'--ks-key-alias','fixture',
                        '--ks-pass','pass:'+fixture_password,'--out',different_apk,apk],check=True)
        incomplete = deepcopy(ledger)
        del incomplete['batches']['B05']['acceptance']
        collapsed = deepcopy(ledger)
        collapsed['batches']['B09']['acceptance']['previousAcceptanceSha256'] = prior['B00']['acceptanceSha256']
        body = apk.read_bytes()
        changed = body[:100]+bytes([body[100]^1])+body[101:]
        checked_zip(apk_zip(apk.name,body),apk.name,identity['apkSha256'])
        refusals = {
            'missing-batch':rejected(lambda: require_prior_chain(incomplete),'B11_MISSING_SIGNED_BATCH:B05'),
            'skipped-batches':rejected(lambda: require_prior_chain(collapsed),'B11_ACCEPTANCE_LINK:B09'),
            'wrong-version':rejected(lambda: signed_apk(apk,dict(expected,versionCode=expected['versionCode']+1),sdk),'B11_APK_VERSION_CODE'),
            'wrong-source':rejected(lambda: signed_apk(apk,dict(expected,sourceCommit='0'*40),sdk),'B11_EMBEDDED_SOURCE_IDENTITY'),
            'wrong-certificate':rejected(lambda: signed_apk(different_apk,expected,sdk),'B11_ORIGINAL_CERTIFICATE'),
            'old-apk-as-current':rejected(lambda: signed_apk(files['B10'],expected,sdk),'B11_APK_VERSION_CODE'),
            'changed-zip-member':rejected(lambda: checked_zip(apk_zip(apk.name,changed),apk.name,identity['apkSha256']),'B11_APK_ZIP_MEMBER_BYTES'),
        }
    write_json(output/HISTORY,dict(sourceCommit=build['sourceCommit'],ledgerCommit=dispatch['ledgerCommit'],
               priorSeal=sealed(prior),ancestry=ancestry,owners=owners,published=published,
               cumulativeDiff=git('diff','--name-only',prior['B00']['acceptance']['sourceCommit'],build['sourceCommit']).decode().splitlines()))
    write_json(output/ARTIFACTS,dict(identity=identity,apkOnlyZipMember=apk.name,negative=refusals))


def native_values(case, raw, identity):
    if case == 'modern-mainline':
        return qualification.native_readback(raw, case, identity)
    reports.verify_native_log(raw)
    data = scheduler.case_readback(raw, case, identity)
    require(data['dataScope']['role']=='ENGINEERING_SYNTHETIC', 'B11_NATIVE_SCOPE:' + case)
    values = data['readback']
    if case == 'coverage-timeline':
        coverage.reconcile_timing(values)
    else:
        require(values['sourceCommit']==identity['sourceCommit'] and values['certificate']==CERT
                and values['runtimeStatus']=='BUILD_IDENTITY_OK_R915_CONTROLLED_CANDIDATE', 'B11_NATIVE_INSTALLED_SOURCE')
    return values


def run_device(serial, build, output, case, installed):
    scheduler.disposable(serial)
    require(build['fieldRepair211']['repairBatch']=='B11', 'B11_NATIVE_BATCH')
    execution = uuid.uuid4().hex
    identity = {key: build[key] for key in ('sourceCommit','sourceTree','apkSha256')}
    identity.update(batch='B11', run=str(build['ciRun']), case=case, caseId='B11-'+case, executionId=execution)
    command = reports.instrument_command(serial,CASES[case],'R344-b11-'+execution)
    command[-1:-1] = ['-e','field173Context',base64.urlsafe_b64encode(json.dumps(identity).encode()).decode()]
    leaf = f'b11-native-{case}.log'
    with (output/leaf).open('wb') as original:
        process = subprocess.run(command,stdout=original,stderr=subprocess.STDOUT,timeout=3300)
    raw = (output/leaf).read_bytes()
    process.check_returncode()
    values = native_values(case,raw,identity)
    if case=='installed-identity':
        require(values['installedVersion']==installed['versionCode'], 'B11_NATIVE_INSTALLED_VERSION')
    receipts = read(output/NATIVE) if (output/NATIVE).exists() else {}
    require(case not in receipts, 'B11_DUPLICATE_NATIVE_RUN:' + case)
    receipts[case]=dict(identity=identity, argv=command, exitCode=process.returncode, leaf=leaf,
                        logSha256=hashlib.sha256(raw).hexdigest(), installed=installed)
    write_json(output/NATIVE,receipts)


def diagnose_source(needs, source):
    rows = needs['needResults']
    require(needs['sourceCommit']==needs['inspectedSourceCommit']==source and needs['mayAuthorizeReal'] is False
            and needs['needCount']==len(rows)==len({row['needKey'] for row in rows}) and rows,
            'B11_CAPABILITY_DIAGNOSIS_IDENTITY')
    fields = ('classification','requiredInputs','producerPurpose','consumerPurpose','requiredOwnerInspections',
              'nextAction','positiveVerification','negativeVerification')
    require(all(row['inspectionMatchesReport'] is True and row['mayAuthorizeReal'] is False
                and all(row.get(field) for field in fields) for row in rows),
            'B11_CAPABILITY_DIAGNOSIS_READBACK')


def capture_report(archive, record, build):
    identity = {key:build[key] for key in ('sourceCommit','sourceTree','apkSha256')}
    identity.update(batch='B11',run=str(build['ciRun']))
    result = coverage.capture_report(archive,identity,record)
    json_raw = archive.read('UPGRADE_DIAGNOSIS.json')
    readable = archive.read('UPGRADE_DIAGNOSIS.md')
    diagnosis = json.loads(json_raw)['capabilityRepairR32']
    needs = diagnosis['capabilityNeedDiagnosticsR335']
    require(readable.strip(), 'B11_CAPABILITY_DIAGNOSIS_MISSING')
    diagnose_source(needs,build['sourceCommit'])
    result['diagnosis'] = dict(jsonSha256=hashlib.sha256(json_raw).hexdigest(),
                               markdownSha256=hashlib.sha256(readable).hexdigest(), needDiagnostics=needs)
    return result


def report_identity(row, source, apk):
    require(row['sourceCommit']==source and row['installedApkSha256']==apk,'B11_REPORT_FROM_OTHER_VERSION')


def project_formal_originals(current, get, apk, run):
    obj = lambda name: json.loads(get(name))
    ledger = read(Path(os.environ['R344_LEDGER']))
    prior = require_prior_chain(ledger)
    dispatch = obj('rev4-dispatch.json')
    history = obj(HISTORY)
    package = obj(ARTIFACTS)
    require(history['sourceCommit']==current['sourceCommit']
            and history['ledgerCommit']==dispatch['ledgerCommit'] and history['priorSeal']==sealed(prior),
            'B11_SEALED_HISTORY_MISMATCH')
    require(set(history['ancestry'])==set(prior)==set(history['published']), 'B11_HISTORY_DOWNLOAD_ROSTER')
    for name, old in prior.items():
        identity = old['acceptance']
        published = history['published'][name]
        ancestral = history['ancestry'][name]
        for key in ('sourceCommit','sourceTree','apkSha256','versionCode'):
            require(published[key]==ancestral[key]==identity[key], 'B11_HISTORICAL_DOWNLOAD_MISMATCH:' + name)
        require(published['certificateSha256']==CERT and published['bytes']>0
                and published['downloadExitCode']==0 and ancestral['receiptSha256']==old['acceptanceSha256'],
                'B11_HISTORICAL_DOWNLOAD_PROOF:' + name)
        if name!='B00':
            require(published['dispatchCommit']==ancestral['dispatchCommit']
                    and published['workflowStatus']=='success' and ancestral['reviewSha256']==identity['reviewSha256']
                    and published['publicationRun']==ancestral.get('recovery',{}).get('publicationRun',identity['ciRun']),
                    'B11_HISTORICAL_DISPATCH_PROOF:' + name)
    expected_cards = {card for row in prior.values() for card in row['acceptance']['issueIds']}
    require(set(history['owners'])==expected_cards|{'R344-043-S01'}, 'B11_PUBLISHED_OWNER_SCOPE')
    require(package['identity']['sourceCommit']==current['sourceCommit']
            and package['identity']['sourceTree']==current['sourceTree']
            and package['identity']['versionCode']==current['versionCode'] and package['identity']['apkSha256']==apk
            and package['identity']['certificateSha256']==CERT, 'B11_SIGNED_PACKAGE_ORIGINAL')
    native = obj(NATIVE)
    require(set(native)==set(CASES), 'B11_NATIVE_ROSTER')
    mainline_install = obj('b11-mainline-installation.json')
    require(mainline_install['before']==mainline_install['after']==native['modern-mainline']['installed'],
            'B11_MAINLINE_INSTALLED_ORIGINAL')
    observed = {}
    for case, proof in native.items():
        expected = dict(batch='B11',run=str(run),sourceTree=current['sourceTree'],
                        sourceCommit=current['sourceCommit'],apkSha256=apk,case=case,caseId='B11-'+case)
        identity = proof['identity']
        original = get(proof['leaf'])
        require(all(identity[k]==v for k,v in expected.items()) and proof['exitCode']==0
                and hashlib.sha256(original).hexdigest()==proof['logSha256']
                and CASES[case] in proof['argv'][proof['argv'].index('class')+1]
                and proof['installed']['apkSha256']==apk and proof['installed']['versionCode']==current['versionCode'],
                'B11_EXACT_NATIVE_ORIGINAL:' + case)
        observed[case] = native_values(case, original, identity)

    full = obj(REPORT)
    require(full['sourceCommit']==current['sourceCommit'] and full['sourceTree']==current['sourceTree']
            and full['run']==str(run) and full['batch']=='B11' and full['apkSha256']==apk, 'B11_REPORT_CANDIDATE_ORIGINAL')
    coverage.validate_report_payload(full,coverage.contracts())
    all_reports = obj('signed-report-readbacks.json')['reports']
    target = [row for row in all_reports if row['jobId']==full['reportJob']]
    require(len(target)==1 and target[0]['profile']=='FULL_RAW'
            and target[0]['sha256']==target[0]['providerReadbackSha256']==full['archiveSha256']
            and target[0]['b01Semantics']['receiptSha256']==full['semanticSha256'], 'B11_REPORT_SAF_ORIGINAL')
    report_identity(target[0],current['sourceCommit'],apk)
    prior_report = next(row for row in all_reports if row['sourceCommit']!=current['sourceCommit'])
    require(all(full['diagnosis'].get(k) for k in ('jsonSha256','markdownSha256','needDiagnostics')),
            'B11_CAPABILITY_DIAGNOSIS_ORIGINAL')
    diagnose_source(full['diagnosis']['needDiagnostics'],current['sourceCommit'])

    upgrades = {}
    for label, name, before in (
            ('220','field211-predecessor-upgrade.json', prior['B00']['acceptance']),
            ('B10','b02-field211-predecessor-upgrade.json', prior['B10']['acceptance'])):
        upgrade = obj(name)
        require(upgrade['beforeInstall']['versionCode']==before['versionCode'] and upgrade['sourceBefore']==before['sourceCommit']
                and upgrade['beforeApk']==before['apkSha256'] and upgrade['afterApk']==apk
                and upgrade['afterInstall']['versionCode']==current['versionCode']
                and upgrade['afterInstall']['uid']==upgrade['beforeInstall']['uid']
                and len(upgrade['tables'])==7 and all(entry['originalRows']>0 for entry in upgrade['tables'].values()),
                'B11_PRESERVED_PREDECESSOR_ORIGINAL:' + label)
        upgrades[label]=upgrade
    negative = package['negative']
    require(set(negative)=={'missing-batch','skipped-batches','wrong-version','wrong-source','wrong-certificate',
                            'old-apk-as-current','changed-zip-member'}
            and all(row['exitCode']==1 and row['expected']==row['observed'] for row in negative.values()),
            'B11_APK_NEGATIVE_ROSTER')
    clear = obj('b02-upgrade-cleared-database-rejected.json')
    require(clear['reason']=='FIELD211_UPGRADE_ORIGINAL_LOST:draws' and clear['originalSha256']!=clear['changedSha256'],
            'B11_CLEARED_DATABASE_REFUSAL')
    digest = lambda name: hashlib.sha256(get(name)).hexdigest()
    context = dict(sourceCommit=current['sourceCommit'],sourceTree=current['sourceTree'],apkSha256=apk,run=str(run))
    positive = dict(context, priorHistorySha256=digest(HISTORY), originalAaptSignature=package['identity'],
                    historySources={name:row['reviewSha256'] for name,row in history['ancestry'].items() if name!='B00'},
                    finalOwnerCount=len(history['owners'])+1, fullReport=dict(job=full['reportJob'],sha=full['archiveSha256'],
                    diagnostic=full['diagnosis'],checks=len(full['checks']),metrics=len(full['metricRows'])),
                    upgradeOriginals=upgrades, nativeReadback=observed, scope='SIGNED_ENGINEERING_ORIGINALS_ONLY',
                    physicalDevice='NOT_RUN',naturalQuality='NOT_PROVEN')
    refused = dict(context, packaging=negative, clearedDatabase=clear,
                   otherReport=rejected(lambda: report_identity(prior_report,current['sourceCommit'],apk),
                                         'B11_REPORT_FROM_OTHER_VERSION'))
    return {POSITIVE:positive,NEGATIVE:refused}


def verify(current, get, apk, run):
    for name, original in project_formal_originals(current,get,apk,run).items():
        require(json.loads(get(name))==original,'B11_CARD_ORIGINAL_READBACK:' + name)


if __name__ == '__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for option in ('ledger','output','build','apk','sdk-tools'):
        parser.add_argument('--'+option,required=True,type=Path)
    args=parser.parse_args()
    collect_host_history(args.ledger,args.output,read(args.build),args.apk,args.sdk_tools)
