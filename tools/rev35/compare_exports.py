#!/usr/bin/env python3
"""Independently reopen two CP4 publications. Keep observations and engineering scope separate."""
import argparse
import csv
import io
import json
from pathlib import Path
import zipfile
from hashlib import sha256

import verify_export as audit

CHECKS = '62c75781ffab0d926d53e5308da90c065c77d82396bca7c5cd9a2c4ed57f1c75'


def plan(path):
    content = path.read_bytes()
    audit.need(audit.sha(content) == CHECKS, 'unrecognized Rev34 checks')
    items = audit.unique((r['报告键'], r) for r in csv.DictReader(io.StringIO(content.decode('utf-8-sig'))))
    audit.need(len(items) == 96, 'missing checks')
    return items


def originals(z, specs):
    found = {}
    for name in sorted(n for n in z.namelist() if n.startswith('catalog-')):
        for i, wire in enumerate(z.read(name).split(b'\n'), 1):
            if not wire:
                continue
            row = audit.parse(wire)
            kind = row['kind']
            if kind not in ('check_result', 'check_contract'):
                continue
            key = row['id']
            pair = found.setdefault(key, {})
            audit.need(kind not in pair, 'duplicate ' + key)
            data = {'source': f'{name}#L{i}', 'sha256': audit.sha(wire)}
            if kind == 'check_contract':
                entry = specs[key]
                audit.need(row['source_path'] == entry['注册来源'] and row['source_method'] == entry['声明方法']
                           and row['section'] == entry['检查名'], 'Rev34 registry drift ' + key)
                data['evidenceMember'] = row['evidence_member']
            else:
                for k in ('execution_state', 'domain_outcome', 'health', 'reason'):
                    data[k] = row[k]
                body = row['evidence'].encode()
                data.update(evidenceSha256=audit.sha(body), evidenceBytes=len(body),
                            references=audit.body_refs(z, row['evidence'], key))
            pair[kind] = data
    audit.need(set(found) == set(specs) and all(len(p) == 2 for p in found.values()), 'incomplete pair')
    return found


def reopen(path, commit, apk, specs):
    index = path.with_name('index.json')
    result = audit.verify(path, commit, apk, index)
    with zipfile.ZipFile(path) as z:
        receipt = audit.parse(z.read('R31_SEMANTIC_RECEIPT.json'))
        audit.need('readableSha256R35' in receipt, 'missing exact addresses in old publication')
        manifest = audit.parse(z.read('source-manifest.json'))
        pairs = originals(z, specs)
        info = dict(job=receipt['jobId'], snapshot=result['snapshot'], zip=result['sha256'],
                    index=audit.digest_file(index), details=receipt['readableSha256R35'],
                    release=manifest['releaseSha256'], rule=manifest['generatedRuleSha256'],
                    build=result['build'], profile=manifest['reportProfile'], outcomes=result['catalog'])
    return info, pairs


def observations(result, path):
    """One independent observation per key, including changed bodies and domain failures."""
    with path.open('x', encoding='utf-8') as out:
        for k, pair in result['observations'].items():
            observation = dict(key=k, profile=result['first']['profile'], commit=result['first']['build']['commit'])
            for name in ['first', 'second']:
                d = result[name]
                observation[name] = dict(job=d['job'], zip=d['zip'], index=d['index'], snapshot=d['snapshot'],
                                         details=d['details'], **pair[name])
            raw = json.dumps(observation, ensure_ascii=False, separators=(',', ':'), sort_keys=True)
            digest = sha256(raw.encode()).hexdigest()
            print(k, digest, raw, file=out)


def compare(first, second, commit, apk, checks):
    specs = plan(checks)
    audit.need(not first.samefile(second), 'same input')
    a, left = reopen(first, commit, apk, specs)
    b, right = reopen(second, commit, apk, specs)
    audit.need(a['job'] != b['job'] and a['zip'] != b['zip'] and a['index'] != b['index'],
               'reused job')
    for key in ['release', 'rule', 'build', 'profile']:
        audit.need(a[key] == b[key], 'mixed ' + key)
    rows = {}
    for key, spec in specs.items():
        l, r = left[key], right[key]
        audit.need(l['check_contract']['sha256'] == r['check_contract']['sha256'], 'mixed contract ' + key)
        old, new = l['check_result'], r['check_result']
        rows[key] = dict(batch=spec['主查批'], wave=spec['原批'], card=spec['原卡'],
                         path=spec['注册来源'], method=spec['声明方法'], purpose=spec['复测要点'],
                         first=l, second=r, sameBody=old['evidenceSha256'] == new['evidenceSha256'],
                         sameOutcome=all(old[n] == new[n] for n in ['execution_state', 'domain_outcome', 'health']))
    return dict(scope='READBACK_ONLY', checksSha256=CHECKS, first=a, second=b, observations=rows,
                sameSnapshot=a['snapshot'] == b['snapshot'],
                dualExportKeys=[k for k, v in rows.items() if v['purpose'].startswith('双导出')],
                changedBodies=[k for k, v in rows.items() if not v['sameBody']],
                changedOutcomes=[k for k, v in rows.items() if not v['sameOutcome']])


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    for name in ('first', 'second', 'apk', 'checks'):
        cli.add_argument(name, type=Path)
    cli.add_argument('--commit', required=True)
    cli.add_argument('--observations', type=Path, help='write independently addressable pairs to a fresh file')
    args = cli.parse_args()
    out = args.observations
    del args.observations
    result = compare(**vars(args))
    if out:
        observations(result, out)
    print(json.dumps(result, ensure_ascii=False, indent=2))
