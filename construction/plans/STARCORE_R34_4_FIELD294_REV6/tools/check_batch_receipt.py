#!/usr/bin/env python3
"""Validate W-batch evidence bytes, card membership and producer/consumer joins."""
import argparse
from hashlib import sha256
import json
from pathlib import Path
import re
import sys

PLAN = Path(__file__).resolve().parents[1]
BASELINE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
SIGNER = 'd8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7'
COMMON = ('producer', 'consumer', 'negative')
PROTECT = ('before_export', 'after_export', 'user_saved_zip', 'repeat_export', 'upgrade_readback')


def must(condition, message):
    if not condition:
        raise ValueError(message)


def nonempty(value):
    return isinstance(value, str) and bool(value.strip())


def no_duplicates(pairs):
    result = {}
    for name, value in pairs:
        must(name not in result, 'duplicate JSON key '+name)
        result[name] = value
    return result


def read_json(path):
    return json.loads(path.read_bytes(), object_pairs_hook=no_duplicates)


def digest(path):
    h = sha256()
    with path.open('rb') as reader:
        for chunk in iter(lambda: reader.read(1 << 20), b''):
            h.update(chunk)
    return h.hexdigest()


def read_ref(base, ref, identity, *, json_body=True):
    relative = Path(ref['path'])
    must(not relative.is_absolute() and '..' not in relative.parts, 'external reference')
    path = (base / relative).resolve()
    must(base in path.parents and path.is_file(), 'missing or external evidence '+str(path))
    must(path.stat().st_size > 0 and digest(path) == ref['sha256'], 'empty or changed artifact '+str(path))
    if not json_body:
        return path
    body = read_json(path)
    must(body['identity'] == identity, 'observation refers to a different release')
    return body


def local_check(receipt):
    base = receipt.resolve().parent
    job = read_json(receipt)
    identity = job['identity']
    wave = identity['wave']
    must(re.fullmatch('W(0[1-9]|10)', wave), 'wave')
    for key, size in [('source', 40), ('apk', 64)]:
        must(re.fullmatch('[0-9a-f]{'+str(size)+'}', identity[key]), key)
    must(identity['signer'] == SIGNER, 'original release signer identity required')
    must(type(identity['version']) is int and identity['version'] > 577311296, 'version')
    read_ref(base, job['apk'], identity, json_body=False)
    must(job['apk']['sha256'] == identity['apk'], 'actual APK')
    cards = read_json(PLAN/'audit/repair_cards.json')
    needed = {c['id'] for c in cards if c['wave'] == wave}
    ids = [row['id'] for row in job['cards']]
    must(needed and len(ids) == len(set(ids)) and set(ids) == needed, 'incomplete or duplicate batch cards')

    for row in job['cards']:
        seen = {}
        for kind in COMMON:
            event = read_ref(base, row[kind], identity)
            must(event['id'] == row['id'] and event['kind'] == kind and nonempty(event['entry']),
                 'wrong card, event kind or runtime entry')
            read_ref(base, event['raw'], identity, json_body=False)
            must(nonempty(event['objectKey']) and nonempty(event['run']), 'empty recorded evidence')
            seen[kind] = event
        a, b, n = (seen[k] for k in COMMON)
        must(a['outcome'] == 'ACCEPTED' and b['outcome'] == 'READ_BACK', 'positive acceptance or readback failed')
        must(a['run'] == b['run'] and a['objectKey'] == b['objectKey'] and a['valueHash'] == b['valueHash']
             and re.fullmatch('[0-9a-f]{64}', a['valueHash']), 'producer/consumer join')
        must(a['entry'].strip() != b['entry'].strip() and a['raw']['sha256'] != b['raw']['sha256'],
             'independent consumer observation')
        must(n['outcome'] == 'REJECTED' and nonempty(n['reason'])
             and n['raw']['sha256'] not in (a['raw']['sha256'], b['raw']['sha256']), 'negative case missing')
    for kind in PROTECT:
        section = read_ref(base, job['preservation'][kind], identity)
        must(section['kind'] == kind and section.get('result') == 'PASS', 'preservation '+kind)
        read_ref(base, section['raw'], identity, json_body=False)
    must(job['fieldStatus'] in ('AWAITING_NEW_REPORT','SEPARATE_FIELD_EVIDENCE'), 'field status')
    predecessor = job['previous']
    if wave == 'W01':
        must(predecessor['source'] == BASELINE, 'W01 baseline')
    else:
        must(re.fullmatch('[0-9a-f]{40}', predecessor['source'])
             and re.fullmatch('[0-9a-f]{64}', predecessor['receiptSha256']), 'predecessor identity')
    must(identity['source'] != predecessor['source'], 'unchanged source commit')
    return job


def check(receipt, previous=None):
    job = local_check(receipt)
    identity, predecessor = job['identity'], job['previous']
    wave = identity['wave']
    if wave == 'W01':
        must(previous is None, 'unexpected W01 predecessor receipt')
    else:
        must(previous and digest(previous) == predecessor['receiptSha256'], 'previous receipt bytes required')
        prior = local_check(previous)['identity']
        must(prior['wave'] == f"W{int(wave[1:])-1:02d}" and prior['source'] == predecessor['source']
             and prior['version'] < identity['version'] and prior['apk'] != identity['apk'],
             'wrong predecessor')
    return {'wave':wave, 'cards':len(job['cards']), 'result':'RECEIPT_INTEGRITY_AND_JOINS_OK',
            'fieldStatus':job['fieldStatus']}


if __name__ == '__main__':
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument('receipt', type=Path)
    cli.add_argument('--previous', type=Path)
    args = cli.parse_args()
    try:
        print(json.dumps(check(args.receipt, args.previous), ensure_ascii=False))
    except (ValueError, KeyError, TypeError, OSError) as failure:
        sys.exit('REJECTED '+str(failure))
