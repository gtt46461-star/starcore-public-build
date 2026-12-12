"""Rebuild CP8 identities from independent numeric run, feature and fit readbacks.
Offline verification only. Does not issue or transfer any live qualification.
"""
import argparse
import hashlib
import json
import re
import struct
from pathlib import Path


def require(ok, message):
    if not ok:
        raise ValueError(message)


def digest(purpose, *, texts=None, **hashes):
    def word(s):
        encoded = s.encode('utf-8')
        return struct.pack('>I', len(encoded)) + encoded
    texts = texts or {}
    require(not texts.keys() & hashes.keys(), "duplicate typed field")
    require(all(re.fullmatch('[a-f0-9]{64}', x) for x in hashes.values()), "invalid SHA-256")
    data = bytearray(word("R967_TYPED_IDENTITY_V1") + word(purpose))
    data.extend(struct.pack('>I', len(texts) + len(hashes)))
    for k in sorted(texts.keys() | hashes.keys()):
        data.extend(word(k))
        data.extend(b'\x01' + word(texts[k]) if k in texts else b'\x02' + word(hashes[k]))
    return hashlib.sha256(data).hexdigest()


def verify(row):
    texts = dict(learner=row['learner'], first=row['first'], artifact=row['artifact'])
    hashes = dict(ast=row['ast'], rule=row['rule'], initial=row['model'])
    epoch = digest("R952_NUMERIC_RUN_ORIGIN_V1", texts=texts, **hashes)
    run = digest("R967_NUMERIC_RUN_V2", texts=dict(texts, split=row['split']), **hashes, epoch=epoch)
    selection = hashlib.sha256(b"FIXED_AST_POSITION_FULL1200_SCORE_DESC_ORDINAL_ASC_V1").hexdigest()
    evaluation = digest("FROZEN_EVAL_V1", program=row['ast'], numeric_state=row['model'],
                        features=row['features'], dependencies=row['rule'],
                        selector=selection, integrity_epoch=epoch)
    require(row['rule'] == row['evaluationRule'] == row['buildRule'], 'rule differs from compiled input')
    require(row['epoch'] == row['evaluationEpoch'] == epoch, 'run origin changed')
    require(row['run'] == run, 'wrong split or run binding')
    require(row['structure'] == evaluation, 'wrong frozen identity')
    require(row['frozen'] == 'R958-F-V3-' + evaluation[:24], 'wrong frozen id')


def check(rows):
    require(len(rows) == 2, 'compare two observations')
    for r in rows:
        verify(r)
    for k in ('learner', 'first', 'ast', 'artifact', 'updates', 'split', 'model', 'features', 'receipt'):
        require(rows[0][k] == rows[1][k], 'unpaired ' + k)
    for k in ('rule', 'epoch', 'run', 'structure', 'frozen'):
        require(rows[0][k] != rows[1][k], 'reused evaluation context ' + k)
    for k in ('model', 'features', 'split', 'rule', 'buildRule', 'epoch', 'structure', 'frozen'):
        trial = dict(rows[0])
        trial[k] = ('1' if trial[k][0] == '0' else '0') + trial[k][1:]
        try:
            verify(trial)
        except ValueError:
            continue
        raise ValueError('accepted mutation in ' + k)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('evidence', type=Path)
    check(json.loads(parser.parse_args().evidence.read_bytes())['runs'])
    print('PASS_TWO_FROZEN_IDENTITIES_AND_EIGHT_MUTATIONS')
