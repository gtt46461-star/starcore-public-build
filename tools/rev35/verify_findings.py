#!/usr/bin/env python3
"""Replay the original C15 observations and the C16 dependency cut from two closed CP4 ZIPs."""
import argparse
import json
from pathlib import Path
import re
import struct
import zipfile

import compare_exports
import verify_export as audit
from verify_export import need

STAGES = ('DATA RUNTIME LEDGER NUMBER_SURFACE CROSS_POSITION K3_FUNNEL ACTION_SPACE '
          'RANKER CALIBRATION FREQUENCY FAILURE_TREE ABLATION CODE_OWNER IMPROVEMENT').split()
IDS = {f'B14-F{n:02d}0-{stage}': (stage, f'RSEC-{key:03d}')
       for n, (stage, key) in enumerate(zip(STAGES, (48, *range(52, 62), 67, 70, 72)), 1)}
WANTED = {k for _, k in IDS.values()} | {'RSEC-074', 'RSEC-075', 'RSEC-076'}
HASH = re.compile('[0-9a-f]{64}')
HEADER = re.compile(r'(\d+)\|(B14-F\d+-[A-Z0-9_]+)\|(\w+)\|(\w+)\|confidence=([^|]+)\|owner=(.*?)\|file=(.*)')
EDGE = re.compile(r'(\d+)\|(\S+) -> (\S+)\|(REQUIRES|EXPLAINS|BLOCKS|VALIDATES)\|(.*)\|hash=([a-f0-9]{64})')
# Ordered B14 stage numbers, independent of the producer's traversal or finding priority.
EXPECTED = {'REQUIRES': {(1, 2), (2, 3), (3, 9), (4, 5), (4, 7), (7, 8), (8, 9)},
            'BLOCKS': {(9, 10), (13, 14)}, 'VALIDATES': {(12, 14)},
            'EXPLAINS': {(5, 6), (11, 14), (2, 11), (9, 11)}}


def bits(value):
    return format(int.from_bytes(struct.pack('>d', value), 'big'), 'x')


def endpoint(wire):
    if wire in ('NaN', 'Infinity', '-Infinity'):
        return wire
    need(re.fullmatch(r'-?0x[01]\.[0-9a-f]+p-?\d+', wire), 'invalid interval')
    return bits(float.fromhex(wire))


def checksum(*fields):
    def escape(s):
        need(isinstance(s, str), 'unresolved observation')
        return s.replace('\\', '\\\\').replace('|', '\\|').replace('\r', '\\r').replace('\n', '\\n')
    return audit.sha('|'.join(map(escape, fields)).encode())


def proof(row):
    need(row['id'] and row['source'] and type(row['samples']) is int and row['samples'] >= 0
         and type(row['read']) is bool, 'receipt fields')
    digest = checksum(row['id'], row['grade'], row['source'], row['observation'],
                      row['counterEvidence'], str(row['samples']), endpoint(row['lower']),
                      endpoint(row['upper']), str(int(row['read'])))
    need(digest == row['sha256'], 'receipt digest ' + row['id'])
    return row['id']


def read(path):
    # Call only after compare_exports.compare has checked the envelope, identities, and index.
    with zipfile.ZipFile(path) as z:
        rows = {}
        for page in sorted(n for n in z.namelist() if n.startswith('catalog-')):
            for line in z.read(page).split(b'\n'):
                if not line or b'check_result' not in line:
                    continue
                row = audit.parse(line)
                key = row.get('id')
                if row['kind'] != 'check_result' or key not in WANTED:
                    continue
                need(key not in rows and row['execution_state'] == 'EXECUTED', 'missing result ' + key)
                text = row['evidence']
                refs = audit.body_refs(z, text, key)
                need(sum(int(m[2]) for m in audit.TEXT_TOKEN.finditer(text)) < 64 << 20, 'expanded chapter')
                def member(match):
                    return z.read('report-text-' + match[1] + '.txt').decode('utf-8')
                body = audit.TEXT_TOKEN.sub(member, text)
                rows[key] = dict(body=body, status=row['domain_outcome'], health=row['health'], members=refs)
        need(rows.keys() == WANTED, 'stage set')
        return rows


def prose(text):
    result = {}
    # Keep the human-readable original as the second independent serialization of a finding.
    for block in text.split('\n\n'):
        header, _, tail = block.partition('\n')
        m = HEADER.fullmatch(header)
        if not m:
            continue
        n, fid, severity, status, confidence, owner, location = m.groups()
        need(int(n) == len(result) + 1 and fid in IDS and fid not in result, 'finding header')
        fields = re.split(r'(?:^|\n)(?:结论|原因|影响|施工|验证|期望|回滚|FindingHash)=', tail)
        need(len(fields) == 9 and not fields[0] and HASH.fullmatch(fields[-1]), 'original finding')
        result[fid] = (severity, status, confidence, owner, location, *fields[1:])
    need(result.keys() == IDS.keys(), 'missing original')
    return result


def dependencies(body, findings):
    parents = {k: set() for k in IDS}
    seen = set()
    for line in body.partition('\nconclusion=')[0].splitlines():
        m = EDGE.fullmatch(line)
        need(m, 'edge syntax')
        n, a, b, kind, cause, digest = m.groups()
        need(int(n) == len(seen) + 1 and a in IDS and b in IDS, 'foreign edge')
        edge = (list(IDS).index(a) + 1, list(IDS).index(b) + 1)
        need(edge in EXPECTED[kind] and edge not in seen
             and checksum(a, b, kind, cause) == digest, 'edge digest or role')
        seen.add(edge)
        status = findings[a]['status']
        if kind in ('BLOCKS', 'REQUIRES') and (status in ('FAIL', 'READ_ERROR')
                                               or (kind == 'BLOCKS' and status == 'NOT_PROVEN')):
            parents[b].add(a)
    need(seen == set.union(*EXPECTED.values()), 'edge coverage')
    # Traverse from each failed child independently and collapse shared ancestors.
    roots = {}
    for fid, row in findings.items():
        first = set()
        queue = [] if row['status'] in ('PASS', 'OBSERVED') else [fid]
        while queue:
            node = queue.pop()
            if not parents[node]:
                first.add(node)
            queue.extend(parents[node])
        need(row['first'] == [k for k in IDS if k in first], 'wrong first ' + fid)
        for key in first:
            roots.setdefault(key, []).append(fid)
    return roots


def inspect(rows, specs):
    book = rows['RSEC-074']['body']
    original = prose(book)

    def records(kind):
        return [audit.parse(line[len(kind)+1:]) for line in book.split('\n') if line.startswith(kind + ' ')]

    findings = audit.unique((r['finding'], r) for r in records('R35_FINDING'))
    first = audit.unique((r['finding'], r) for r in records('R35_FIRST'))
    scopes = records('R35_SCOPE')
    need(list(findings) == list(original), 'incomplete proof order')
    need(len(scopes) == 1 and scopes[0]['gaps'] == [] and HASH.fullmatch(scopes[0]['diagnosisHash']),
         'unresolved scope')
    scope = scopes[0]
    seen, summaries = set(), {}
    for fid, row in findings.items():
        stage, key = IDS[fid]
        src = specs[key]
        route = ' '.join((key, src['主查批'], src['原批'], src['原卡']))
        need(row['route'] == route and row['stage'] == stage and HASH.fullmatch(row['stageHash'])
             and row['collectedAt'] == scope['createdAt'], 'stage address ' + fid)
        detail = rows[key]['body']
        if stage == 'CALIBRATION':
            detail, extra, _ = detail.partition('\nCP12_CALIBRATION_INPUT_STATES\n')
            need(extra, 'missing calibration readback')
        else:
            need(row['status'] == rows[key]['status'], 'changed outcome ' + key)
        need(audit.sha(detail.encode()) == row['detailSha256'], 'stage detail ' + fid)
        severity, status, confidence, owner, file, summary, cause, impact, action, validation, expected, rollback, old = original[fid]
        need(row['owner'] == owner and row['location'] == file and row['status'] == status, 'owner or status')
        ids = [proof(e) for e in row['proof']]
        need(ids and len(set(ids)) == len(ids) and not seen.intersection(ids), 'receipt reused or absent')
        seen.update(ids)
        digest = checksum(fid, stage, severity, status, stage, summary, cause, impact, owner, file, action,
                          validation, expected, rollback, bits(float(confidence)), *ids)
        need(digest == row['findingHash'] == old, 'original digest ' + fid)
        summaries[fid] = dict(route=route, status=status, owner=owner, source=src['注册来源'],
                              method=src['声明方法'], location=file, findingHash=digest,
                              stageHash=row['stageHash'], detailSha256=row['detailSha256'],
                              receipts={e['id']: e['sha256'] for e in row['proof']}, first=row['first'])
    roots = dependencies(rows['RSEC-075']['body'], findings)
    need(roots.keys() == first.keys(), 'first set')
    for fid, review in roots.items():
        entry = first[fid]
        need(review == entry['review'] and entry['route'] == findings[fid]['route']
             and entry['validation'] == original[fid][-4] and entry['rollback'] == original[fid][-2],
             'first review ' + fid)
    c17 = rows['RSEC-076']
    lines = set(c17['body'].splitlines())
    need(c17['status'] == c17['health'] == 'FAIL' and {
        'Package=com.starcore.research.r13.inspection', 'BUILD_TYPE=inspection', 'MODEL_PROVEN=false',
        'RELEASE_BOUNDARY=false', 'RELEASE_PACKAGE_MATCH=false', 'REAL_AUTO_UNLOCK=FALSE',
        'DiagnosisMutation=FORBIDDEN'}.issubset(lines), 'inspection release boundary')
    return dict(scope=scope, originals=summaries, receipts=len(seen), first=roots,
                redline=c17['status'], findingStatus=rows['RSEC-074']['status'])


def compare(one, two, apk, checks, commit):
    joined = compare_exports.compare(one, two, commit, apk, checks)
    specs = compare_exports.plan(checks)
    results = []
    for path, key in [(one, 'first'), (two, 'second')]:
        view = joined[key]
        chapter = inspect(read(path), specs)
        results.append(dict(job=view['job'], snapshot=view['snapshot'], zip=view['zip'],
                            index=view['index'], domainFailures=view['outcomes']['failures'], **chapter))
    return dict(role='INSPECTION_READBACK_ONLY', commit=commit, originalAndRetest=results,
                changedOutcomes=joined['changedOutcomes'])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ('one', 'two', 'apk', 'checks'):
        parser.add_argument(arg, type=Path)
    parser.add_argument('--commit', required=True)
    print(json.dumps(compare(**vars(parser.parse_args())), ensure_ascii=False, sort_keys=True))
