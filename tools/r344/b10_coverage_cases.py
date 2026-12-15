"""Reopen B10 signed timeline and exported coverage evidence by its exact IDs."""
import base64
from collections import Counter, defaultdict
from copy import deepcopy
import csv
import hashlib
from importlib.util import module_from_spec, spec_from_file_location
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'r33'))
from verify_plan_binding import require, write_json


METHOD = 'R344B10CoverageNativeTest#persistedPredictionAttemptsReconcileByTargetAndExportBothMetricLayers'
NATIVE_LOG = 'b10-timeline-native.log'
NATIVE_RECEIPT = 'b10-timeline-native.json'
REPORT_RECEIPT = 'b10-report-coverage-originals.json'
HISTORY = 'b10-historical-owner-inventory.json'
POSITIVE = ('field211-b10-metric-layers-valid.json', 'm05-opportunity-reconciliation.jsonl')
NEGATIVE = ('field211-b10-metric-layers-reject.json', 'm05-opportunity-reconciliation-rejections.json')
REFS = {'R344-045': POSITIVE + NEGATIVE}
HEX = re.compile(r'[0-9a-f]{64}')


def sibling(name):
    spec = spec_from_file_location('r344_b10_' + name, Path(__file__).with_name(name + '.py'))
    module = module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def sha(raw):
    return hashlib.sha256(raw).hexdigest()


def canonical(value):
    return json.dumps(value, sort_keys=True, ensure_ascii=False, separators=(',', ':')).encode()


def indexed(rows, key, expected, context):
    result = {}
    for row in rows:
        identifier = row[key]
        require(identifier not in result, f'B10_{context}_DUPLICATE:{identifier}.{key}')
        result[identifier] = row
    require(set(result) == set(expected), f'B10_{context}_ID_SET:{sorted(set(expected)-result.keys())}:{sorted(result.keys()-set(expected))}')
    return result


def contracts(plan=None):
    root = Path(plan or os.environ['STARCORE_FIELD211_PLAN_ROOT']) / 'coverage'
    get = lambda name: json.loads((root / (name + '.json')).read_bytes())
    checks = {row['check_id']: row for row in get('CHECK_RESPONSIBILITY')}
    metrics = {row['metric_id']: row for row in get('METRIC_RESPONSIBILITY')}
    research = {row['id']: row for row in get('CHARTS_18_CONTRACTS')}
    matrices = {identifier: route for route in get('MATRIX_20_EXECUTION_CONTRACTS')['routes']
                for identifier in route['object_ids']}
    require(tuple(map(len, (checks, metrics, research, matrices))) == (96, 44, 18, 20), 'B10_SEALED_COVERAGE_COUNTS')
    return checks, metrics, research, matrices


def metric_layers(rows, layers, owner):
    by_id = indexed(rows, 'metricId', owner, 'METRIC')
    status, evaluation_status = Counter(), Counter()
    for identifier, row in by_id.items():
        nested = row.get('r31Evaluation')
        require(isinstance(nested, dict) and nested.get('id') == identifier and 'status' in nested,
                f'B10_METRIC_LAYER_MISSING:{identifier}.r31Evaluation.status')
        require(row.get('metricId') == row.get('id') and row.get('definitionVersion') == nested.get('version'),
                f'B10_METRIC_DEFINITION:{identifier}.definitionVersion')
        require('denominator' in row and 'sampleCount' in row and 'role' in row and 'status' in row,
                f'B10_METRIC_EVIDENCE_FIELDS:{identifier}')
        definition = row.get('r31Definition', {})
        original = owner[identifier]['original_definition']
        for field in ('id','kind','target','role','minimumSample','denominator','version'):
            require(definition.get(field) == original.get(field), f'B10_FROZEN_METRIC_DEFINITION:{identifier}.r31Definition.{field}')
        if row['status'] == 'PASS' or nested['status'] == 'PASS':
            if definition['kind'] == 'QUALITY':
                valid_role = 'SYNTHETIC' if identifier == 'Q08' else 'NATURAL_FUTURE'
                require(nested.get('role') == valid_role, f'B10_METRIC_ROLE:{identifier}.r31Evaluation.role')
            require(row.get('sourceReceiptKind') == 'VERIFIED_ORIGINAL_MEASUREMENT'
                    and nested.get('receiptHash') == row.get('sourceReceiptSha256')
                    and isinstance(row.get('sourceReceiptSha256'), str) and HEX.fullmatch(row['sourceReceiptSha256'])
                    and type(row.get('sampleCount')) is int and row['sampleCount'] >= definition['minimumSample']
                    and type(row['denominator']) in (int, float) and row['denominator'] > 0,
                    f'B10_UNSUPPORTED_PASS:{identifier}.status')
        shown = layers['perMetric'].get(identifier, {})
        for field, observed in (('measurementStatus',row['status']),('r31EvaluationStatus',nested['status']),
                                ('denominator',row['denominator'])):
            require(field in shown and shown[field] == observed, f'B10_METRIC_LAYER_MISMATCH:{identifier}.{field}')
        require(isinstance(row['status'], str) and bool(row['status']) and isinstance(nested['status'], str)
                and bool(nested['status']), f'B10_METRIC_STATUS:{identifier}')
        status[row['status']] += 1
        evaluation_status[nested['status']] += 1
    require(set(layers['perMetric']) == set(owner) and layers['expectedMetricIds'] == layers['observedMetricIds'] == 44
            and layers['errors'] == [], 'B10_REPORT_METRIC_LAYER_INDEX')
    require(dict(status) == layers['measurementStatusCounts'] and dict(evaluation_status) == layers['r31EvaluationStatusCounts'],
            'B10_REPORT_METRIC_LAYER_HISTOGRAM')
    return by_id


def object_state(rows, expected, kind):
    result = indexed(rows, 'objectId', expected, kind)
    for identifier, row in result.items():
        require(row['objectKind'] == kind and row['artifactReference'] and row['nextAction'], f'B10_{kind}_OWNER:{identifier}')
        evidence = row['lifecycleR31']
        require(evidence['id'] == identifier and all(stage in evidence for stage in
                ('defined','implemented','ran','produced','consumed','effective')), f'B10_{kind}_LAYERS:{identifier}')
        require(evidence['status'] != 'PASS' or (evidence['ran'] == 'COMMITTED' and evidence['produced'] == 'VALUES'
                and evidence['effective'] in ('YES','NOT_APPLICABLE')), f'B10_{kind}_UNSUPPORTED_PASS:{identifier}')
    return result


def link_readback(payload, by_id):
    """Pin the reopened source, separately observed semantic receipt and displayed layers."""
    v = sibling('report_review_r24')
    trace = payload.get('sourceReadbackR24', {})
    require(trace.get('source') == payload['sourceCommit'] and trace.get('apk') == payload['apkSha256']
            and trace.get('jobId') == payload['reportJob'] and trace.get('snapshotSha256') == payload['snapshotSha256']
            and trace.get('reportSha256') == payload['reportSha256']
            and trace.get('semanticSha256') == payload['semanticSha256'] and trace.get('layerDelivered') is True
            and trace.get('waveAccepted') is False and trace.get('scope') == 'DIAGNOSTIC_READBACK_ONLY',
            'B10_FOREIGN_SOURCE_READBACK')
    layer = trace['recalculated']
    kinds = v.registries()
    require(layer['format']=='R24_REOPENED_LAYERS_1' and layer['jobId']==trace['jobId']
            and layer['snapshotSha256']==trace['snapshotSha256'] and layer['canGrant'] is False
            and layer['independentFutureAccepted'] is False and layer['journey']['stage']=='SNAPSHOT_READ'
            and layer['execution']==v.check_view(payload['checks'],kinds), 'B10_SOURCE_SCOPE')
    for name, category in (('researchCharts','researchObjects'), ('matrices','matrices')):
        rows = {row['objectId']: [row['lifecycleR31'][key] for key in
                ('ran','produced','consumed','effective','status')] for row in payload[category]}
        require(set(rows)==set(kinds[name]) and sha(canonical(rows))==layer['objects'][name]['rowsSha256'],
                'B10_SOURCE_LIFECYCLE_'+name)
    require(set(layer['objects'])==set(v.KINDS)
            and all(layer['objects'][k]['registered']==len(kinds[k]) for k in v.KINDS),
            'B10_SOURCE_OBJECT_SCOPE')
    measured = layer['metrics']
    require(measured['registered']==len(by_id)==44 and not measured['unsupportedClaims']
            and measured['measurements']==payload['statusLayers']['measurementStatusCounts']
            and measured['evaluations']==payload['statusLayers']['r31EvaluationStatusCounts'],
            'B10_SOURCE_METRICS')
    comparable = {identifier: v.metric_record(row) for identifier,row in by_id.items()}
    require(measured['rowsSha256']==sha(canonical(comparable))
            and measured['syntheticQ08']==comparable['Q08']
            and measured['naturalRows']=={k:value for k,value in comparable.items() if k.startswith('Q') and k!='Q08'},
            'B10_SOURCE_QUALITY')


def validate_report_payload(payload, owners):
    check_contract, metric_contract, chart_contract, matrix_contract = owners
    require(set(payload['checks']) == set(check_contract), 'B10_CHECK_ID_SET')
    sibling('b01_report_cases').verify_check_rows(payload['checks'], payload['checkAssessment'])
    by_id = metric_layers(payload['metricRows'], payload['statusLayers'], metric_contract)
    m05 = by_id['M05']
    for field, value in payload['readableM05'].items():
        if field != 'evidenceRef':
            require(value == m05.get(field), f'B10_M05_JSON_MARKDOWN_MISMATCH:{field}')
    require(payload['readableM05']['evidenceRef'] == 'R30_REPORT.json#/metricResults[metricId=M05]',
            'B10_M05_READABLE_REFERENCE')
    object_state(payload['researchObjects'], chart_contract, 'RESEARCH_CHART')
    object_state(payload['matrices'], matrix_contract, 'MATRIX')
    require(payload['snapshotSha256'] and HEX.fullmatch(payload['snapshotSha256']), 'B10_SOURCE_SNAPSHOT_HASH')
    link_readback(payload, by_id)
    return by_id


def capture_report(archive, identity, report):
    """Read the candidate's provider ZIP before preserving its existing encrypted original."""
    verifier = sibling('report_review_r24')
    source_readback = verifier.read(archive,verifier.registries(),identity['sourceCommit'],identity['apkSha256'])
    receipt_raw = archive.read('R31_SEMANTIC_RECEIPT.json')
    report_raw = archive.read('R30_REPORT.json')
    markdown_raw = archive.read('R30_REPORT.md')
    receipt = json.loads(receipt_raw)
    document = json.loads(report_raw)
    markdown = [json.loads(match) for match in re.findall(r'^```json\n([^\n]+)\n```$', markdown_raw.decode(), re.MULTILINE)]
    require(len(markdown) == 12 and len(document['chapters']) == 12
            and receipt['reportSha256'] == sha(report_raw) and receipt['sourceCommit'] == identity['sourceCommit']
            and receipt['jobId'] == report['jobId'] and receipt['snapshotSha256'] == report['snapshotSha256'],
            'B10_REPORT_ORIGINAL_IDENTITY')
    require(document['metricStatusLayersR344'] == markdown[11]['metricStatusLayersR344']
            == document['chapters'][11]['metricStatusLayersR344'], 'B10_METRIC_LAYER_RENDERINGS')
    require(markdown[2]['m05OpportunityTimingR344'] == document['chapters'][2]['m05OpportunityTimingR344'],
            'B10_M05_READABLE_CHAPTER')
    metrics = []
    fields = ('metricId','id','status','definitionVersion','role','r31Definition','r31Evaluation','denominator',
              'numerator','sampleCount','value','sourceReceiptKind','sourceReceiptSha256','population','timeRange',
              'measurementSource','missingReason','evidenceRefs','repairCardIds')
    for original in document['metricResults']:
        visible = fields if original['metricId'] != 'M05' else fields + tuple(markdown[2]['m05OpportunityTimingR344'])
        metrics.append({key: original[key] for key in visible if key in original})
    index = document['objectIndex']
    def objects(category):
        keys = ('objectId','objectKind','sourceOwner','sourceScope','artifactReference','nextAction','inputAvailable',
                'produced','consumed','effective','lifecycleR31','retainedCount','runtimeReference','researchEvidenceR342')
        return [{key: row[key] for key in keys if key in row} for row in index[category]['objects']]
    observed = dict(identity, sourceReadbackR24=source_readback, reportJob=report['jobId'], archiveSha256=report['sha256'],
                    semanticSha256=sha(receipt_raw), reportSha256=sha(report_raw), markdownSha256=sha(markdown_raw),
                    snapshotSha256=receipt['snapshotSha256'], checks=receipt['checks'], checkAssessment=receipt['checkAssessmentR342'],
                    metricRows=metrics, statusLayers=document['metricStatusLayersR344'],
                    readableM05=markdown[2]['m05OpportunityTimingR344'],
                    researchObjects=objects('researchCharts'), matrices=objects('matrices'))
    validate_report_payload(observed, contracts())
    return observed


def rejected_report_inputs(payload, owners):
    def edit(which, altered):
        by_id = {row['metricId']: row for row in altered['metricRows']}
        if which == 'swapped-status-layers':
            row = next(row for row in altered['metricRows'] if row['status'] != row['r31Evaluation']['status'])
            row['status'], row['r31Evaluation']['status'] = row['r31Evaluation']['status'], row['status']
            return 'B10_METRIC_LAYER_MISMATCH:' + row['metricId'] + '.measurementStatus'
        if which == 'missing-layer':
            by_id['M05'].pop('r31Evaluation')
            return 'B10_METRIC_LAYER_MISSING:M05.r31Evaluation.status'
        if which == 'duplicate-id':
            first, second = altered['metricRows'][:2]
            altered['metricRows'][0] = second
            require(first['metricId'] != second['metricId'], 'B10_NEGATIVE_FIXTURE_IDS')
            return 'B10_METRIC_DUPLICATE:' + second['metricId'] + '.metricId'
        if which == 'missing-denominator-as-zero':
            row = next(row for row in altered['metricRows'] if row['denominator'] is None)
            row['denominator'] = 0
            return 'B10_METRIC_LAYER_MISMATCH:' + row['metricId'] + '.denominator'
        if which == 'engineering-promoted-to-natural':
            by_id['Q01']['r31Evaluation'].update(status='PASS',role='ENGINEERING_RUNTIME')
            return 'B10_METRIC_ROLE:Q01.r31Evaluation.role'
        by_id['M01']['status'] = 'PASS'
        return 'B10_UNSUPPORTED_PASS:M01.status'

    results = []
    for case in ('swapped-status-layers','missing-layer','duplicate-id','missing-denominator-as-zero',
                 'engineering-promoted-to-natural','no-evidence-pass'):
        variant = deepcopy(payload)
        expected = edit(case, variant)
        try:
            validate_report_payload(variant, owners)
        except ValueError as failure:
            require(str(failure) == expected, f'B10_WRONG_LAYER_REFUSAL:{case}:{failure}')
            results.append({'input':case,'expected':expected,'observed':str(failure),'inputSha256':sha(canonical(variant))})
        else:
            raise ValueError('B10_NEGATIVE_ACCEPTED:' + case)
    return results


def native_case(raw, case, identity):
    sibling('b01_report_cases').verify_native_log(raw)
    return sibling('b03_scheduler_cases').case_readback(raw,case,identity)


def run_device(serial, build, output, *, case):
    report = sibling('b01_report_cases')
    scheduler = sibling('b03_scheduler_cases')
    scheduler.disposable(serial)
    require(build['fieldRepair211']['repairBatch'] == 'B10', 'B10_WRONG_APK_CONTRACT')
    identity = {key:build[key] for key in ('sourceCommit','sourceTree','apkSha256')}
    identity.update(batch='B10',run=str(build['ciRun']))
    prior = sibling('b09_qualification_cases')
    cases = {
        'opportunities': (METHOD, NATIVE_LOG, NATIVE_RECEIPT),
        'modern-mainline': (prior.METHODS['modern-mainline'], 'b10-b09-mainline-native.log', 'b10-b09-mainline-readback.json'),
    }
    method, filename, receipt = cases[case]
    execution = uuid.uuid4().hex
    sandbox = 'R344-b10-' + execution

    def execute(name, selector, logfile, receipt_file):
        expected = dict(identity, case=name, executionId=execution, caseId='B10-'+name)
        command = report.instrument_command(serial, selector, sandbox)
        command[-1:-1] = ['-e','field173Context',base64.urlsafe_b64encode(canonical(expected)).decode()]
        with (output / logfile).open('wb') as original:
            process = subprocess.run(command, stdout=original, stderr=subprocess.STDOUT, timeout=3300)
        raw = (output / logfile).read_bytes()
        write_json(output / receipt_file, dict(identity=expected, argv=command, exitCode=process.returncode, logSha256=sha(raw)))
        return process, raw, expected

    process, raw, expected = execute(case, method, filename, receipt)
    if case == 'opportunities':
        process.check_returncode()
        reconcile_timing(native_case(raw, case, expected)['readback'])
        return
    try:
        process.check_returncode()
        prior.native_readback(raw, case, expected)
    except (ValueError, subprocess.CalledProcessError):
        if b'WAIT_MATRIX_CHECKPOINT/' in raw:
            try:
                diagnostic, evidence, bound = execute(
                    'modern-matrix-readback', 'R344B10CoverageNativeTest#reopenOriginalMatrixWait',
                    'b10-b09-matrix-wait-native.log', 'b10-b09-matrix-wait-native.json')
                diagnostic.check_returncode()
                readback = native_case(evidence, 'modern-matrix-readback', bound)
                write_json(output / 'b10-b09-matrix-wait-readback.json', readback)
            except (ValueError, OSError, subprocess.SubprocessError) as error:
                print('B10_MATRIX_WAIT_READBACK_FAILED:' + str(error), file=sys.stderr)
        raise


def verify_mainline(current, get, apk, run):
    identity = dict(batch='B10', sourceCommit=current['sourceCommit'], sourceTree=current['sourceTree'],
                    apkSha256=apk, run=str(run))
    receipt = json.loads(get('b10-b09-mainline-readback.json'))
    raw = get('b10-b09-mainline-native.log')
    installed = json.loads(get('b10-b09-mainline-installation.json'))
    prior = sibling('b09_qualification_cases')
    command = receipt['argv']
    require(installed['before'] == installed['after'] and installed['before']['apkSha256'] == apk
            and installed['before']['versionCode'] == current['versionCode']
            and installed['sourceCommit'] == current['sourceCommit'] and installed['run'] == str(run),
            'B10_B09_CUMULATIVE_INSTALLED_ORIGINAL')
    require(receipt['exitCode'] == 0 and receipt['logSha256'] == sha(raw)
            and all(receipt['identity'][key] == value for key,value in identity.items())
            and receipt['identity']['caseId'] == 'B10-modern-mainline'
            and prior.METHODS['modern-mainline'] in command[command.index('class')+1],
            'B10_B09_CUMULATIVE_DEVICE_ORIGINAL')
    return receipt, prior.native_readback(raw, 'modern-mainline', receipt['identity'])


def reconcile_timing(observed):
    """Recompute the controlled SQLite fixture from its original per-event receipts."""
    attempts = observed['persistedAttempts']
    bounded = observed['boundedCapture']
    require(bounded['coverage'] == 'BOUNDED_CAPTURE_INCOMPLETE_OR_UNKNOWN'
            and bounded['sourceRows'] == len(attempts) and bounded['omittedRows'] > 0
            and bounded['capturedRows'] + bounded['omittedRows'] == len(attempts), 'B10_BOUNDED_TIMELINE_SOURCE_COVERAGE')
    expected = {row['event_id']:row for row in attempts}
    repeats = observed['duplicateReadbacks']
    require(len(attempts) == len(expected) == 11 and len(repeats) == 3 and all(i in expected for i in repeats),
            'B10_TIMELINE_ATTEMPT_IDENTITIES')
    grouped = defaultdict(list)
    for row in attempts:
        require(row['sourceTable'] == 'r27_chart_cache' and row['cacheKey'] == row['event_id']
                and row['event_role'] == 'LIVE' and row['event_kind'] == 'PREDICTION', 'B10_TIMELINE_PERSISTED_ROLE_OR_IDENTITY')
        grouped[row['issue']].append(row)
    results = []
    for issue, rows in sorted(grouped.items()):
        deadlines = sorted({r['wall_next_deadline'] for r in rows if 'wall_next_deadline' in r and r['wall_next_deadline'] is not None})
        valid = [r for r in rows if len(deadlines) == 1 and r.get('wall_next_deadline') == deadlines[0]]
        snapshot = observed['asOf']
        durable = sorted((r['wall_next_frozen'],r['event_id']) for r in valid
                         if r['durableObservationState'] == 'SUCCESS_OBSERVED_AFTER_COMMIT_UPPER_BOUND'
                         and type(r.get('wall_next_frozen')) is int and r['wall_next_frozen'] <= snapshot)
        after = sum(type(r.get('wall_next_frozen')) is int and r['wall_next_frozen'] > snapshot for r in valid)
        chosen = None
        if len(deadlines) != 1:
            state = 'CONFLICTING_DECLARED_DEADLINES'
        elif deadlines[0] > snapshot:
            state = 'NOT_YET_DUE'
        elif durable and deadlines[0] - durable[0][0] >= 5000:
            state, chosen = 'ON_TIME',durable[0]
        elif after:
            state = 'DURABLE_OBSERVATION_AFTER_SNAPSHOT'
        elif len(durable) < len(valid):
            state = 'UNKNOWN_DURABLE_OBSERVATION'
        else:
            state, chosen = 'LATE_OR_BELOW_MARGIN',durable[0]
        results.append({'targetIssue':issue,'attempts':len(rows),'declaredDeadlines':deadlines,'status':state,
                        'evidenceEventId':chosen[1] if chosen else None,'durableFrozenAt':chosen[0] if chosen else None})
    states = Counter(row['status'] for row in results)
    require(states == Counter(('ON_TIME','LATE_OR_BELOW_MARGIN','UNKNOWN_DURABLE_OBSERVATION','NOT_YET_DUE',
                               'CONFLICTING_DECLARED_DEADLINES','DURABLE_OBSERVATION_AFTER_SNAPSHOT')),
            'B10_TIMELINE_EXPECTED_DISTINCT_TARGET_STATES')
    for name, duplicate_count in (('persisted',0),('repeatedRead',len(repeats))):
        metric = observed['metrics'][name]
        require(metric['status'] == 'DATA_CONFLICT' and metric['predictionAttempts'] == 11
                and metric['independentTargetIssues'] == 6 and metric['duplicateEventInstancesExcluded'] == duplicate_count
                and metric['observedClosedDeadlineDenominator'] == 4 and metric['verifiedFullCalendarDenominator'] is None
                and metric['numerator'] == 1 and metric['value'] is None and metric['coverageLowerBound'] == .25
                and metric['coverageUpperBound'] == .75, 'B10_TIMELINE_DENOMINATORS:' + name)
        actual = metric['observations']['M05']['opportunities']
        require([{key:r[key] for key in expected} for r,expected in zip(actual,results)] == results
                and len(actual) == len(results), 'B10_TIMELINE_TAMPER_OR_RECONCILIATION:' + name)
    return results


def historical_inventory(repo, plan, source):
    """Reopen every inherited row and resolve its current source path where the contract identifies one."""
    repo = Path(repo)
    tracked = subprocess.check_output(['git','-C',str(repo),'ls-tree','-rz',source])
    blobs = {}
    basenames = defaultdict(list)
    for raw in tracked.rstrip(b'\0').split(b'\0'):
        ref, path = raw.decode().split('\t',1)
        _, object_type, digest = ref.split()
        if object_type == 'blob':
            blobs[path] = digest
            basenames[Path(path).name].append(path)
    results = {}
    audit_path = 'app/src/main/assets/r925_software_audit.txt'
    audit_text = (repo / audit_path).read_text()
    trace_path = 'construction/r30-repair/LEGACY_1832_CROSSWALK.json'
    original_trace = (repo / trace_path).read_text()
    owner_text = {}
    for name, identifier, path_field, count in (('REQUIREMENTS_CURRENT_INVENTORY','requirement_id','target_file',1832),
                                                ('CARDS_CURRENT_INVENTORY','card_id','path',299)):
        path = Path(plan) / 'inheritance' / (name + '.csv')
        with path.open(encoding='utf-8-sig',newline='') as originals:
            contract_rows = list(csv.DictReader(originals))
        require(len(contract_rows) == len({row[identifier] for row in contract_rows}) == count, 'B10_HISTORICAL_ID_SET:' + name)
        rows = []
        for row in contract_rows:
            original_path = row[path_field]
            symbol = row.get('target_method')
            source_paths = original_path.split(';')
            choices = basenames[Path(original_path).name] if original_path.endswith(('.java','.py','.md','.json')) else []
            current_path, disposition = None,'RETAINED_ORIGINAL_REQUIRES_OWNER_REVIEW'
            current_paths = []
            preserved_reference = None
            if original_path in blobs:
                current_path, disposition = original_path,'EXACT_CURRENT_FILE'
                current_paths = [current_path]
            elif len(source_paths) > 1 and all(path in blobs for path in source_paths):
                current_paths, disposition = source_paths,'EXACT_COMPOSITE_CURRENT_FILES'
            elif len(choices) == 1:
                current_path, disposition = choices[0],'UNIQUE_CURRENT_BASENAME_REVIEW'
                current_paths = [current_path]
            elif original_path in ('NOT_PRODUCT_CODE','N/A',''):
                disposition = 'RETAINED_NON_PRODUCT_OR_PLAN_ENTRY'
            elif row.get('disposition') == 'DELETE' and original_path.startswith('app/src/main/res/'):
                legacy_path = original_path.removeprefix('app/src/main/res/')
                require('"path": '+json.dumps(legacy_path) in audit_text, 'B10_RESOURCE_AUDIT_ORIGINAL_MISSING:' + legacy_path)
                symbol_ref = Path(legacy_path).stem
                resource_type = Path(legacy_path).parent.name
                pattern = r'(@'+re.escape(resource_type)+r'/|R\.'+re.escape(resource_type)+r'\.)'+re.escape(symbol_ref)+r'\b'
                scan = subprocess.run(['git','-C',str(repo),'grep','-nE',pattern,source,'--','app/src/main/java','app/src/main/res'],
                                      stdout=subprocess.PIPE,stderr=subprocess.PIPE)
                require(scan.returncode == 1, 'B10_ARCHIVED_RESOURCE_CURRENT_REFERENCE:' + legacy_path)
                disposition = 'HISTORICAL_DELETE_CARD_NO_CURRENT_STATIC_REFERENCE'
                preserved_reference = {'path':audit_path,'gitBlob':blobs[audit_path],'historicalResource':legacy_path}
            elif row[identifier] == 'USR-41-006':
                require(original_path in original_trace and row[identifier] in original_trace,
                        'B10_HISTORICAL_TRACE_TARGET_MISSING')
                disposition = 'HISTORICAL_COVERAGE_TRACE_FINAL_ACCEPTANCE_IN_B11'
                preserved_reference = {'path':trace_path,'gitBlob':blobs[trace_path],'historicalEvidencePath':original_path}
            method_tokens = [item for item in (symbol or '').split(';') if re.fullmatch(r'[\w$]+',item) and item != 'N/A']
            method_matches = {}
            for token in method_tokens:
                method_matches[token] = []
                for current in current_paths:
                    if current not in owner_text:
                        owner_text[current] = (repo / current).read_text(errors='replace')
                    if re.search(r'(?<![\w$])'+re.escape(token)+r'\s*\(',owner_text[current]):
                        method_matches[token].append(current)
            rows.append(dict(id=row[identifier], oldPath=original_path, oldSymbol=symbol, currentPath=current_path,
                             currentBlob=blobs.get(current_path), resolution=disposition,
                             currentFiles={path:blobs[path] for path in current_paths}, methodMatches=method_matches,
                             preservedReference=preserved_reference,
                             originalState=row['current_status'], originalDisposition=row['this_plan_disposition'],
                             originalRowSha256=sha(canonical(row))))
        results[name] = dict(inputSha256=sha(path.read_bytes()), rows=rows,
                             resolutions=dict(Counter(row['resolution'] for row in rows)))
    return {'sourceCommit':source,'scope':'INHERITED_SOURCE_COVERAGE_AND_RETAINED_STATES','inventories':results}


def verify_historical_inventory(value, source, plan):
    require(value['sourceCommit'] == source and value['scope'] == 'INHERITED_SOURCE_COVERAGE_AND_RETAINED_STATES',
            'B10_HISTORICAL_SOURCE')
    for collection, id_field, path_field in (('REQUIREMENTS_CURRENT_INVENTORY','requirement_id','target_file'),
                                               ('CARDS_CURRENT_INVENTORY','card_id','path')):
        path = Path(plan) / 'inheritance' / (collection + '.csv')
        projected = value['inventories'][collection]
        require(projected['inputSha256'] == sha(path.read_bytes()), 'B10_HISTORICAL_ORIGINAL:' + collection)
        with path.open(encoding='utf-8-sig',newline='') as stream:
            originals = list(csv.DictReader(stream))
        require(len(originals) == len(projected['rows']), 'B10_HISTORICAL_ROW_COVERAGE:' + collection)
        for actual, original in zip(projected['rows'],originals):
            require(actual['id'] == original[id_field] and actual['oldPath'] == original[path_field]
                    and actual['originalRowSha256'] == sha(canonical(original))
                    and actual['originalState'] == original['current_status']
                    and actual['originalDisposition'] == original['this_plan_disposition']
                    and (actual['currentPath'] is None and actual['currentBlob'] is None
                         or re.fullmatch(r'[0-9a-f]{40}',actual['currentBlob']) is not None),
                    'B10_HISTORICAL_ORIGINAL_ROW:' + actual['id'])
        require(projected['resolutions'] == dict(Counter(row['resolution'] for row in projected['rows'])),
                'B10_HISTORICAL_RESOLUTION_COUNTS:' + collection)
        require(not projected['resolutions'].get('RETAINED_ORIGINAL_REQUIRES_OWNER_REVIEW'),
                'B10_HISTORICAL_OWNER_PATH_UNRESOLVED:' + collection)
    return value


def project_formal_originals(current, get, apk, run):
    plan = Path(os.environ['STARCORE_FIELD211_PLAN_ROOT'])
    owners = contracts(plan)
    identity = {'batch':'B10','sourceCommit':current['sourceCommit'],'sourceTree':current['sourceTree'],
                'apkSha256':apk,'run':str(run)}
    raw_report = get(REPORT_RECEIPT)
    report = json.loads(raw_report)
    require(all(report[key] == value for key,value in identity.items()), 'B10_REPORT_CANDIDATE_IDENTITY')
    by_id = validate_report_payload(report, owners)
    source_ledger = json.loads(get('signed-report-readbacks.json'))
    matched = [row for row in source_ledger['reports'] if row['jobId'] == report['reportJob']]
    require(len(matched) == 1 and matched[0]['sha256'] == report['archiveSha256'] == matched[0]['providerReadbackSha256']
            and matched[0]['snapshotSha256'] == report['snapshotSha256'] and matched[0]['profile'] == 'FULL_RAW'
            and matched[0]['b01Semantics']['receiptSha256'] == report['semanticSha256'], 'B10_PROVIDER_ORIGINAL_SCOPE')
    receipt = json.loads(get(NATIVE_RECEIPT)); raw_timeline = get(NATIVE_LOG)
    require(receipt['exitCode'] == 0 and receipt['logSha256'] == sha(raw_timeline)
            and all(receipt['identity'][key] == value for key,value in identity.items())
            and './gradlew' not in receipt['argv'] and METHOD in receipt['argv'][receipt['argv'].index('class') + 1],
            'B10_SIGNED_TIMELINE_COMMAND')
    observed = native_case(raw_timeline,'opportunities',receipt['identity'])
    require(observed['dataScope']['role'] == 'ENGINEERING_SYNTHETIC', 'B10_TIMELINE_DATA_ROLE')
    timeline = reconcile_timing(observed['readback'])
    historical_raw = get(HISTORY)
    historical = verify_historical_inventory(json.loads(historical_raw),identity['sourceCommit'],plan)
    prior, prior_readback = verify_mainline(current, get, apk, run)
    context = dict(identity, reportJob=report['reportJob'], reportSha256=report['reportSha256'],
                   reportObservationSha256=sha(raw_report), timelineLogSha256=sha(raw_timeline))
    check_owner, metric_owner, chart_owner, matrix_owner = owners
    check_observations = {identifier: {'ownerFile': contract['original']['source_file'],
                           'ownerMethod':contract['original']['source_method'], 'upstreamRepairCards':contract['producer_issues'],
                           'source':'R31_SEMANTIC_RECEIPT.json#/checks/'+identifier,
                           'metricIds':contract['metrics'], 'executionState':report['checks'][identifier]['execution_state'],
                           'domainOutcome':report['checks'][identifier]['domain_outcome'],
                           'completion':report['checks'][identifier]['completes_contract']}
                          for identifier,contract in sorted(check_owner.items())}
    metric_evidence = {identifier:dict(measurementStatus=row['status'],r31EvaluationStatus=row['r31Evaluation']['status'],
                       definitionVersion=row['definitionVersion'],role=row['role'], r31Role=row['r31Evaluation'].get('role'),
                       numerator=row['numerator'],denominator=row['denominator'],sampleCount=row['sampleCount'],
                       snapshotSha256=report['snapshotSha256'], measurementOwner=row['measurementSource'],
                       collectionSource=row['r31Definition']['collectionSource'],
                       valueRef='R30_REPORT.json#/metricResults[metricId='+identifier+']',
                       upstreamRepairCards=metric_owner[identifier]['issues'],sourceReceiptSha256=row['sourceReceiptSha256'])
                       for identifier,row in sorted(by_id.items())}
    objects = {}
    for category, owner in (('researchObjects',chart_owner),('matrices',matrix_owner)):
        objects[category] = {row['objectId']:dict(source=row['artifactReference'],
                            owner=owner[row['objectId']]['producer'],consumer=owner[row['objectId']]['consumer'],
                            observed=row['lifecycleR31'],currentEvidence=row.get('researchEvidenceR342'),
                            retainedCount=row.get('retainedCount'),
                            reportReference='R30_REPORT.json#/objectIndex/'+('researchCharts' if category=='researchObjects' else 'matrices')
                            +'/objects[objectId='+row['objectId']+']')
                            for row in report[category]}
    positive = dict(context, sourceReadbackR24=report['sourceReadbackR24'], checks=check_observations, metrics=metric_evidence, objectCoverage=objects,
                    statusLayers=report['statusLayers'], historySha256=sha(historical_raw),
                    boundedTimelineCapture=observed['readback']['boundedCapture'],
                    historicalCoverage={name: len(data['rows']) for name,data in historical['inventories'].items()},
                    mainline={'logSha256':prior['logSha256'],'choiceCount':prior_readback['modernChoiceCount'],
                              'settlement':prior_readback['modernSettlement']}, scope='SIGNED_ENGINEERING_REPORT_OBSERVATIONS')
    negative = dict(context,readbacks=rejected_report_inputs(report,owners))
    jsonl = b''.join(canonical(dict(context,**row))+b'\n' for row in timeline)
    fail_states = {'LATE_OR_BELOW_MARGIN','UNKNOWN_DURABLE_OBSERVATION','NOT_YET_DUE',
                   'CONFLICTING_DECLARED_DEADLINES','DURABLE_OBSERVATION_AFTER_SNAPSHOT'}
    refused = dict(context, observations=[dict(row, observed=row['status'], expected=row['status'],
                  rowSha256=sha(canonical(dict(context,**row))+b'\n')) for row in timeline if row['status'] in fail_states])
    return dict(zip(POSITIVE+NEGATIVE,(positive,jsonl,negative,refused)))


def verify(current, get, apk, run):
    expected = project_formal_originals(current,get,apk,run)
    for name, value in expected.items():
        raw = get(name)
        require(raw == value if isinstance(value,bytes) else json.loads(raw) == value, 'B10_FORMAL_ORIGINAL_READBACK:' + name)


if __name__ == '__main__':
    repo, plan, output = map(Path,sys.argv[1:])
    source = subprocess.check_output(['git','-C',str(repo),'rev-parse','HEAD'],text=True).strip()
    data = historical_inventory(repo,plan,source)
    verify_historical_inventory(data,source,plan)
    write_json(output,data)
