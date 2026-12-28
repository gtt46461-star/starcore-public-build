#!/usr/bin/env python3
"""Reconstruct M31 from the original evidence in two independent, sealed CP4 reports."""
import argparse
from collections import Counter
from pathlib import Path
import json
import re
import subprocess
import zipfile

import compare_exports
import verify_export as audit
from verify_export import need

SOURCE = 'app/src/main/java/com/ethk3/novaonepro/'
REGISTRY = SOURCE + 'strategyv2/DiagnosisRulesR30.java'
NAMES = ('WRITER_HARD TASK_STALLED RECEIPT_STATE QUAL_CONFLICT UNSAFE_DECISION PIT_REJECTIONS '
         'CONFIRM_EVIDENCE MODEL_STATE MODEL_CONSUMER CALIBRATION NATIVE_MATRIX SU2_MATRIX '
         'ABI_CONTINUITY ABLATION NATURAL_SAMPLE SNAPSHOT_CAPTURE').split()
COLUMN = ('id metric field source card file method mode problem repair collect verification').split()


def source(commit, name):
    need(re.fullmatch('[0-9a-f]{40}', commit) and re.fullmatch(SOURCE + r'[\w/]+\.java', name), 'invalid original')
    return subprocess.check_output(['git', 'show', commit + ':' + name], cwd=audit.JAVA).decode()


def cards(text):
    rows = {}
    for cases, codes in re.findall(r'((?:case\s+"[A-Z0-9_]+":\s*)+)cards="([A-Z0-9 -]+)"', text):
        for name in re.findall(r'"([A-Z0-9_]+)"', cases):
            need(name not in rows, 'reused action ' + name)
            rows[name] = codes.split()
    need(set(rows) == set(NAMES), 'repair card coverage')
    return rows


def definitions(commit):
    text = source(commit, REGISTRY)
    old, current = text.split('static List<String> unifiedRepairCardsR31(')
    prior, latest = cards(old), cards(current.split('static Long count(')[0])
    parts = old.split('return Collections.unmodifiableList(Arrays.asList(', 1)[1].split('static List<String> currentRepairCards(')[0]
    rows = []
    for fragment in re.split(r'(?m)^\s+r\("', parts)[1:]:
        raw = '"' + fragment
        items = [json.loads(token) if token.startswith('"') else token.split('.')[1]
                 for token in re.findall(r'"(?:[^"\\]|\\.)*"|Mode\.[A-Z_]+', raw)]
        need(len(items) == len(COLUMN), 'rule arity')
        d = dict(zip(COLUMN, items))
        d['file'] = SOURCE + d['file'] + '.java'
        java = source(commit, d['file'])
        need(re.search(r'\b' + re.escape(d['method']) + r'\s*\(', java), 'method ' + d['id'])
        d.update(legacy=prior[d['id']], current=latest[d['id']], ownerHash=audit.sha(java.encode()))
        rows.append(d)
    need([d['id'] for d in rows] == NAMES, 'M31 registry')
    return audit.sha(text.encode()), rows


def count(x):
    if isinstance(x, bool) or not isinstance(x, (int, float)) or not 0 <= x < 2**63 or int(x) != x:
        return None
    return int(x)


def expected(rule, capture):
    facts = capture['facts']
    name, mode = rule['field'], rule['mode']
    value = facts.get(name)
    if name == 'taskStalled':
        live = capture['sources'].get('taskLiveness')
        summary = live.get('summary') if isinstance(live, dict) else None
        value = summary.get('m12') if isinstance(summary, dict) else None
    elif name == 'captureErrors':
        errors = capture['sourceErrors']
        read = count(capture['snapshotWatermark'].get('factsReadAt'))
        value = len(errors) if errors or read is not None else None
    value = count(value)
    if name == 'writerHardViolations' and value == 0 and not count(facts.get('writerWindows')):
        value = None
    if value is None:
        return None, 'UNKNOWN'
    if mode == 'RECORDED_COUNT':
        return value, 'RECORDED_UNVALIDATED' if value else 'INSUFFICIENT'
    if value == 0:
        return 0, 'CLEAR_IN_CAPTURED_SCOPE'
    return value, 'REVIEW_GUARD_REJECTIONS' if mode == 'REJECTED_INPUT_COUNT' else 'DETECTED'


def exact(a, b, label):
    need(json.dumps(a, sort_keys=True, allow_nan=False) == json.dumps(b, sort_keys=True, allow_nan=False), label)


def inspect(r30, rules):
    chapter = r30['chapters'][11]
    capture = chapter['completeSnapshotEvidenceR31']
    summary = r30['diagnosis']
    exact(summary, chapter['diagnosis'], 'chapter diagnosis')
    stamp = r30['snapshotWatermark']
    for section in (capture, summary, chapter):
        exact(section['snapshotWatermark'], stamp, 'cross-snapshot data')
    exact(chapter['sourceErrors'], capture['sourceErrors'], 'source errors')
    need(summary['version'] == 'R30_DIAGNOSIS_1' and len(rules) == len(summary['findings']) == 16, 'diagnostic version')
    states = Counter()
    proofs = []
    for rule, finding in zip(rules, summary['findings']):
        key = rule['id']
        value, status = expected(rule, capture)
        states[status] += 1
        need(finding['id'] == key and finding['metric'] == rule['metric'], 'mismatched rule ' + key)
        need(finding['status'] == status, key + ' expected ' + status + ' observed ' + str(finding['status']))
        evidence = dict(field=rule['field'], source=rule['source'], snapshotWatermark=stamp, value=value)
        if key == 'SNAPSHOT_CAPTURE':
            evidence['sourceErrors'] = capture['sourceErrors']
        exact(finding['evidence'], evidence, 'source ' + key)
        instruction = rule['collect'] if status in ('INSUFFICIENT', 'UNKNOWN') else rule['repair']
        action = dict(file=rule['file'], method=rule['method'], code=rule['file'] + ':' + rule['method'],
                      card=rule['legacy'][0], repairCards=rule['legacy'], legacyCard=rule['card'],
                      plan='R30_REPAIR_FINAL_20261101', currentPlan='STARCORE_R31_UNIFIED_FINAL_20261112',
                      currentRepairCards=rule['current'], instruction=instruction, verification=rule['verification'])
        exact(finding['action'], action, 'wrong owner or action ' + key)
        strength = 'NONE' if value is None else 'DIRECT_SNAPSHOT_COUNT_NOT_CAUSAL_OR_QUALITY_PROOF'
        need(finding['strength'] == strength and finding['collectionAction'] == rule['collect'], 'evidence strength ' + key)
        need(finding['scope'] == 'DETACHED_CAPTURE_ONLY; NO_AUTOMATIC_MUTATION; NOT_PHYSICAL_OR_NATURAL_ACCEPTANCE',
             'rule authority ' + key)
        conclusion = {'UNKNOWN': 'UNKNOWN：缺少可判定的同快照证据',
                      'CLEAR_IN_CAPTURED_SCOPE': '本次采集范围未记录该问题；不外推为自然质量或真机通过',
                      'RECORDED_UNVALIDATED': '已有来源记录，尚不能据行数判定有效；' + rule['problem']}
        need(finding['conclusion'] == conclusion.get(status, rule['problem']), 'diagnostic conclusion ' + key)
        condition = (' == 0 / > 0; existence is not validation' if rule['mode'] == 'RECORDED_COUNT'
                     else ' > 0; missing is UNKNOWN')
        refutation = ('同一范围原始来源恢复一致且对应回归通过' if rule['mode'] == 'VIOLATION_COUNT'
                      else '对应原始配对数据和独立验证回执，不能仅凭行数')
        need(finding['condition'] == rule['field'] + condition and finding['refutedBy'] == refutation,
             'rule condition ' + key)
        proofs.append(dict(rule=key, metric=rule['metric'], code=action['code'], ownerSha256=rule['ownerHash'],
                           value=value, status=status, field=rule['field']))
    need((summary['unknown'], summary['insufficient'], summary['detectedOrReview']) ==
         (states['UNKNOWN'], states['INSUFFICIENT'], states['DETECTED'] + states['REVIEW_GUARD_REJECTIONS']), 'totals')
    need(summary['actionableRules'] == summary['expectedRules'] == len(rules)
         and summary['actionCoverage'] == chapter['diagnosticActionCoverage'] == 1.0, 'action coverage')
    metrics = [m for m in r30['metricResults'] if m['id'] == 'M31']
    need(len(metrics) == 1, 'unique M31')
    m = metrics[0]
    need(m['numerator'] == m['denominator'] == 16 and m['value'] == 1.0
         and m['status'] == 'RECORDED_UNVALIDATED', 'coverage is not acceptance')
    return dict(states=dict(states), findings=proofs, coverage=m['status'])


def compare(one, two, apk, checks, commit):
    joined = compare_exports.compare(one, two, commit, apk, checks)
    digest, rules = definitions(commit)
    results = []
    for path, name in ((one, 'first'), (two, 'second')):
        view = joined[name]
        need(audit.digest_file(path) == view['zip'], 'bundle changed after verification')
        with zipfile.ZipFile(path) as z:
            r30 = audit.parse(z.read('R30_REPORT.json'))
        diagnosis = inspect(r30, rules)
        need(audit.digest_file(path) == view['zip'], 'bundle changed during read')
        results.append(dict(job=view['job'], snapshot=view['snapshot'], zip=view['zip'],
                            failures=view['outcomes']['failures'], **diagnosis))
    return dict(role='INSPECTION_READBACK_ONLY', commit=commit, registrySha256=digest,
                originalAndRetest=results, changedOutcomes=joined['changedOutcomes'])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ('one', 'two', 'apk', 'checks'):
        parser.add_argument(arg, type=Path)
    parser.add_argument('--commit', required=True)
    print(json.dumps(compare(**vars(parser.parse_args())), ensure_ascii=False, sort_keys=True))
