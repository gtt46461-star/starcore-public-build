#!/usr/bin/env python3
"""Index the original GraphCaptureR24 ZIP for the Rev10 independent verifier.

No status, business event or predicate is generated here. For a release audit,
use the clean compiled run's ZIP, the source git SHA and the unmodified verifier
from the pinned construction plan. The archive contains isolated test data.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile

SCOPE = 'ENGINEERING'
CHARTS = ['R%02d' % n for n in range(1, 19)]


def check(condition, label):
    if not condition:
        raise ValueError(label)


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def unique(pairs):
    result = dict(pairs)
    check(len(result) == len(pairs), 'duplicate JSON field')
    return result


def parse(raw):
    return json.loads(raw.decode("utf-8"), object_pairs_hook=unique,
                      parse_constant=lambda x: check(False, x))


class Capture:
    def __init__(self, original, out, expected):
        check(re.fullmatch(r'[a-f0-9]{40}', expected), 'git SHA required')
        self.out = out
        self.refs = {}
        self.raw = {}
        self.used = set()
        self.commit = expected
        check(original.stat().st_size <= 64 << 20, 'archive size')
        with zipfile.ZipFile(original) as z:
            check(sum(i.file_size for i in z.infolist()) <= 96 << 20, 'expanded size')
            for item in z.infolist():
                name = item.filename
                check(re.fullmatch(r'R[01]\d/(?:(?:applied|rejected|records|empty)/)?'
                                   r'(?:product|produced|consumed|before|after|gate|readback)\.json', name)
                      and name not in self.raw, 'invalid capture member ' + name)
                self.raw[name] = z.read(item)
        out.mkdir(parents=True, exist_ok=False)
        source = self.write('capture.zip', original.read_bytes())
        self.capture = self.write('capture.json', dict(scope=SCOPE, sourceCommit=expected,
            runId=source['sha256'], sourceArtifact=source))

    def write(self, name, raw):
        if not isinstance(raw, bytes):
            raw = (json.dumps(raw, sort_keys=True, ensure_ascii=False,
                              separators=(',', ':'), allow_nan=False) + '\n').encode()
        path = self.out / name
        path.parent.mkdir(parents=True, exist_ok=True)
        with path.open('xb') as f:
            f.write(raw)
        return dict(path=name, sha256=digest(raw))

    def member(self, name, expected=None):
        if name not in self.refs:
            self.refs[name] = self.write(name, self.raw[name])
        if expected is not None:
            check(self.refs[name]['sha256'] == expected, 'digest mismatch ' + name)
        self.used.add(name)
        return self.refs[name]

    def event(self, view, folder, which):
        member = folder + '/' + which + '.json'
        payload = parse(self.raw[member])
        check(payload['scope'] == SCOPE and payload['sourceCommit'] == self.commit
              and payload['chart'] == view and payload['phase'] == which.upper(), member)
        original = {k: payload[k] for k in ('scope', 'sourceCommit', 'chart', 'entry', 'phase', 'eventKey')}
        original.update(captureSha256=self.capture['sha256'], fragment=self.member(member))
        payload['original'] = self.write('index/' + folder + '/event.json', original)
        return payload

    def chart(self, view):
        p = self.event(view, view, 'produced')
        p['product'] = self.member(view + '/product.json', p['productHash'])
        prod = self.write('index/' + view + '/producer.json', p)
        cases = []
        for member in sorted(self.raw):
            if not member.startswith(view + '/') or not member.endswith('/consumed.json'):
                continue
            folder = member.rsplit('/', 1)[0]
            c = self.event(view, folder, 'consumed')
            check(c['productHash'] == p['productHash'] and c['sourceDomain'] == p['domain'], folder)
            c['producerSha256'] = prod['sha256']
            for instant in ('before', 'after'):
                key = instant + 'RawSha256'
                if key in c:
                    path = folder + '/' + instant + '.json'
                    raw = parse(self.raw[path])
                    state = {k: raw[k] for k in ('objectId', 'kind', 'businessFields')}
                    state['rawState'] = self.member(path, c[key])
                    c[instant] = self.write('index/' + path, state)
            for link in ('gate', 'readback'):
                if link + 'Hash' in c:
                    c[link] = self.member(folder + '/' + link + '.json', c[link + 'Hash'])
            consumer = self.write('index/' + folder + '/consumer.json', c)
            cases.append(dict(name=c['name'], status=c['status'], producer=prod, consumer=consumer))
        return cases

    def emit(self):
        charts = {view: self.chart(view) for view in CHARTS}
        check(self.used == set(self.raw), 'unexpected unindexed originals')
        self.write('manifest.json', dict(format='STARCORE_RESEARCH_RECEIPTS_1', scope=SCOPE,
            sourceCommit=self.commit, capture=self.capture, charts=charts, quality='NOT_EVALUATED_BY_THIS_TOOL'))


if __name__ == '__main__':
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('original', type=Path)
    ap.add_argument('out', type=Path)
    ap.add_argument('commit')
    args = ap.parse_args()
    Capture(args.original, args.out, args.commit).emit()
