#!/usr/bin/env python3
"""Reopen a STARCORE diagnostic ZIP, verify its member digests, and summarize primary facts."""
import argparse
from collections import Counter
from contextlib import ExitStack
from hashlib import sha256
import io
import json
from pathlib import Path
import re
import zipfile


def load_json(archive, name):
    return json.loads(archive.read(name))


def checked(value, message):
    if not value:
        raise ValueError(message)


def distribution(rows):
    return dict(sorted(Counter(rows).items()))


def row_history_hash(rows):
    encoded = ''.join(row['issue'] + ':' + ''.join(str(int(row['n' + str(n)])) + ',' for n in range(1, 11)) + ';' for row in rows)
    return sha256(encoded.encode('utf-8')).hexdigest()


def history_replays(draws, cohort):
    # Only reconstruct same-day suffixes with an observed within-day gap. Midnight needs the game calendar.
    clean = {row['issue']: row for row in draws if str(row['dirty']) == '0'}
    result = []
    for item in cohort['rows']:
        request = item.get('analysisRequestR342')
        if not request or not request.get('base_issue'):
            continue
        base = request['base_issue']
        if not re.fullmatch(r'\d{12}', base):
            continue
        day, number = base[:8], int(base[8:])
        reverse = []
        while number >= 1 and len(reverse) < 240:
            row = clean.get(day + f'{number:04d}')
            if not row or sorted(int(row['n' + str(n)]) for n in range(1, 11)) != list(range(1, 11)):
                break
            reverse.append(row)
            number -= 1
        if not reverse or (number == 0 and len(reverse) < 240):
            continue
        frozen = list(reversed(reverse))
        computed = row_history_hash(frozen)
        recorded = request.get('history_hash')
        result.append(dict(target=item['target'], base=base, first=frozen[0]['issue'], length=len(frozen),
                           computed=computed, recorded=recorded, matches=bool(recorded and recorded == computed),
                           status=request.get('status')))
    return sorted(result, key=lambda item: item['target'])


def read_report(path):
    with ExitStack() as stack:
        outer = stack.enter_context(zipfile.ZipFile(path))
        checked(len(outer.namelist()) == len(set(outer.namelist())), 'duplicate outer member')
        indexes = [entry for entry in outer.namelist() if entry.endswith('/index.json') or entry == 'index.json']
        archive = outer
        wrapper = None
        if indexes:
            checked(len(indexes) == 1, 'ambiguous index')
            wrapper = load_json(outer, indexes[0])
            files = [f for f in wrapper['files'] if f['name'] == 'STARCORE_FULL_REPORT.zip']
            checked(len(files) == 1, 'single diagnostic volume required')
            inner = [n for n in outer.namelist() if n.rsplit('/', 1)[-1] == files[0]['name']]
            checked(len(inner) == 1, 'ambiguous diagnostic volume')
            data = outer.read(inner[0])
            checked(len(data) == files[0]['bytes'] and sha256(data).hexdigest() == files[0]['sha256'], 'inner size or digest')
            archive = stack.enter_context(zipfile.ZipFile(io.BytesIO(data)))
        names = archive.namelist()
        checked(len(names) == len(set(names)), 'duplicate diagnostic member')
        manifest_bytes = archive.read('ARCHIVE_MANIFEST.jsonl')
        if wrapper:
            checked(sha256(manifest_bytes).hexdigest() == wrapper['manifestSha256'], 'archive manifest digest')
        manifest = [json.loads(line) for line in manifest_bytes.splitlines()]
        members = [item for item in manifest if item.get('kind') == 'member']
        checked(len(members) == len(names) - 1 and {item['name'] for item in members} == set(names) - {'ARCHIVE_MANIFEST.jsonl'}, 'archive member set')
        for item in members:
            with archive.open(item['name']) as stream:
                h, length = sha256(), 0
                for block in iter(lambda: stream.read(1 << 20), b''):
                    h.update(block)
                    length += len(block)
            checked(h.hexdigest() == item['raw_sha256'] and length == item['raw_bytes'], 'member failed: ' + item['name'])
        source = load_json(archive, 'source-manifest.json')
        sem = load_json(archive, 'R31_SEMANTIC_RECEIPT.json')
        report = load_json(archive, 'R30_REPORT.json')
        diag = load_json(archive, 'DIAGNOSTIC_SCOPE.json')
        cohort = load_json(archive, 'runtime-opportunity-cohort.json')
        installed = source['verifiedInstallationR341']
        checked(installed['sourceCommit'] == source['sourceCommit'] == sem['sourceCommit'] == diag['sourceCommit'], 'source identity')
        checked(source['snapshotSha256'] == sem['snapshotSha256'] == diag['snapshotSha256'], 'snapshot identity')
        if wrapper:
            checked(wrapper['jobId'] == sem['jobId'], 'report job identity')
        recent = {item['table']: item['rows'] for item in diag['recentEvidence']}
        tables = {item['table']: item['rows'] for item in diag['tables']}
        metrics = {item['id']: item for item in report['metricResults']}
        checked(len(metrics) == len(report['metricResults']), 'duplicate metric')
        facts = report['chapters'][-1]['completeSnapshotEvidenceR31']['facts']
        checks = sem['checks']
        cadence = load_json(archive, 'runtime-observation-fetchCadenceR31.txt')
        census = archive.read('STORAGE_CENSUS.txt').decode().splitlines()[0]
        storage = {k: int(v) for k, v in re.findall(r'(?:^|\|)([.\w]+)=(\d+)(?=\||$)', census)}
        diagnostic = load_json(archive, 'UPGRADE_DIAGNOSIS.json')['capabilityRepairR32']
        matrix = load_json(archive, 'STRATEGY_MATRICES.json')['matrixInventoryR34']
        checkpoint = source['r26CheckpointAuditR32']
        run = load_json(archive, 'runtime-observation.json')
        failure_sources = report['sourceHealthR341']['sources']
        settle_metric = metrics['M04']
        def table_counts(keys):
            return {name: tables.get(name) for name in keys.split()}
        return {
            'job': sem['jobId'], 'version': installed['installedVersionCode'], 'source': installed['sourceCommit'],
            'apk': installed['apkSha256'], 'signer': installed['certificateSha256'], 'snapshot': source['snapshotSha256'],
            'archiveMembers': len(names), 'memberDigestsChecked': len(members), 'rawDbIncluded': diag['rawDatabaseIncluded'],
            'checks': distribution(a['execution_state'] for a in checks.values()),
            'readErrors': {a['sourceId'].removeprefix('CHECK:'): a.get('reason') for a in failure_sources if a['sourceId'].startswith('CHECK:') and a['state'] == 'SOURCE_UNAVAILABLE'},
            'outcomes': distribution(a['domain_outcome'] for a in checks.values()),
            'metricCount': len(metrics), 'engineering': report['evidenceAssessmentR33']['engineering']['stateCounts'],
            'natural': report['evidenceAssessmentR33']['naturalQuality']['status'], 'overall': report['overallAcceptance'],
            'cadence': {k: cadence[k] for k in ('targetSlots','wakes','missed_tick','missedByReason','durableRoundCountsR344')},
            'cohort': {k: cohort[k] for k in ('firstRetainedTarget','lastRetainedTarget','requestedTargets','drawnEligibleTargets','drawnWithPredrawCanonical','drawnWithoutPredrawCanonical','futureOrUnobservedLastTarget')},
            'historyReplays': history_replays(recent['draws'], cohort),
            'M04': {k: settle_metric.get(k) for k in ('status','value','sampleCount','unit')},
            'M05': report['chapters'][2]['m05OpportunityTimingR344'],
            'M23': {k: metrics['M23'].get(k) for k in ('status','numerator','denominator')},
            'M23Unavailable': [a['id'] for a in metrics['M23']['observations']['capabilities'] if not a['executable']],
            'storageBytes': {key: storage.get(key) for key in ('total','DATABASE','REPORTS','detail.REPORT_OR_RETENTION_SNAPSHOT','allocatedBlocksBytes')},
            'liveDbBytes': run['liveDatabaseFileBytes'], 'hotDraws': tables['draws'],
            'checkpoints': {k: checkpoint[k] for k in ('observedObjects','verifiedObjects','missingObjects','corruptObjects','byteVerificationNotRun','unknownChildSets')},
            'trainTasks': distribution(a['status'] for a in recent['v57_research_task_r967'] if a['kind']=='TRAIN_CANDIDATE'),
            'tables': table_counts('research_family_cursor_cp12 research_family_creation_cp12 r952_candidate r952_artifact research_development_receipt_v2 research_rolling_event_r343 research_rolling_version_r343 r967_frozen_evaluation_v2 r958_frozen_predraw research_candidate_cal_study_r932 research_candidate_cal_model_r932 research_certificate_r929 research_mainline_contribution_r929 r974_exact_real_receipt research_action_result_binding_cp12 r975_evolution_review r952_matrix_snapshot r952_matrix_feedback'),
            'researchChartCounts': {f'R{i:02}': [facts.get(f'researchProduced:R{i:02}'), facts.get(f'researchConsumed:R{i:02}')] for i in range(1,19)},
            'matrix': {k: matrix[k] for k in ('registeredObjects','verifiedBindings','objectsWithRetainedSnapshots')},
            'logicalTables': {a['id']: [a['totalRows'],a['currentSourceRows']] for a in report['researchTables']},
            'objectGroups': distribution(a['group'] for a in diagnostic['rows']),
            'quality': {k: facts[k] for k in ('independentFutureIssues','futureActs','futureHits','activeCertificates','qualifiedExperiments','realRows')},
        }


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('report', type=Path)
    cli.add_argument('--baseline', type=Path, help='Compare to an earlier summary and print changed fields. No engineering or natural pass is inferred.')
    args = cli.parse_args()
    summary = read_report(args.report)
    if args.baseline:
        previous = json.loads(args.baseline.read_text())
        summary = {'previousVersion': previous['version'], 'currentVersion': summary['version'],
                   'changes': {k: {'before': previous.get(k), 'after': v} for k, v in summary.items() if previous.get(k) != v}}
    print(json.dumps(summary, ensure_ascii=False, indent=2, allow_nan=False))
