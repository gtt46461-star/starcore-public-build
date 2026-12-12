"""Run from the application root against the verified legacy21 archives.
Only aggregated costs and digests leave the temporary directory.
The two arms share one JVM and one logical CPU. No SQLite writer is used.
"""
import argparse
import hashlib
import json
import math
import os
from pathlib import Path
import statistics
import subprocess
import sys
import tempfile

TRAINER = 'app/src/main/java/com/ethk3/novaonepro/r952/DevelopmentTrainerCP9.java'
REFERENCE = 'b027aae6b9913ad2548b7f23429808d320829e91'
REFERENCE_SHA = 'bddd0919c0772b43be2b8c5d5f310d3ec9b46d4d6f991f83f28fbf9fa5b94975'
EXERCISE = 'tools/r344/testing/BatchReplayR24.java'
N = (1, 10, 100)
CACHES = ('cold', 'primed')
ENTRIES = ('original', 'paged_resume')


def check(ok, reason):
    if not ok:
        raise ValueError(reason)


def digest(b):
    return hashlib.sha256(b).hexdigest()


def distribution(ns):
    ordered = sorted(ns)
    mid = statistics.median(ordered)
    return dict(p50Ms=mid / 1e6, p95Ms=ordered[math.ceil(.95 * len(ns)) - 1] / 1e6,
                madMs=statistics.median(abs(x - mid) for x in ns) / 1e6)


def summarize(folder):
    raw = (folder / 'runs.jsonl').read_bytes()
    lines = [json.loads(row) for row in raw.splitlines()]
    check(len(lines) == 60, 'expected 60 alternating runs')
    check(len({x['input'] for x in lines}) == 1, 'changed input')
    marker = [s for s in (folder / 'benchmark.err').read_text().splitlines()
              if s.startswith('MATCHED_CHECKPOINTS_AND_PREDICTIONS ')]
    check(len(marker) == 1, 'missing independently loaded reference')
    _, checkpoints, models = marker[0].split()
    pairs = []
    for n in N:
        by_n = [x for x in lines if x['n'] == n]
        check(len({(x['aggregate'], x['optimizerSteps']) for x in by_n}) == 1, 'output drift')
        for cache in CACHES:
            data = [x for x in by_n if x['cache'] == cache]
            expected = [(i, j, ENTRIES[int((i+j-1) % 2 == 0)]) for i in range(1, 6) for j in (1, 2)]
            check([(x['repeat'], x['order'], x['entry']) for x in data] == expected, 'order')
            item = dict(size=n, cache=cache, aggregate=data[0]['aggregate'], steps=data[0]['optimizerSteps'])
            for name in ENTRIES:
                rows = [x for x in data if x['entry'] == name]
                expected_miss = n if name == 'original' else int(cache == 'cold')
                for r in rows:
                    check(r['scalarEvaluations'] == 4200 * expected_miss
                          and r['scalarHits'] == 4200 * (n - expected_miss)
                          and r['fileHits'] == n - expected_miss, 'unexpected cache behavior')
                    check(r['wallNs'] >= sum(r['candidateNs']) > 0 and len(r['candidateNs']) == n, 'clock')
                    check((r['restores'] > 0) == (name == 'paged_resume'), 'restore')
                costs = [x['wallNs'] for x in rows]
                item[name] = dict(wall=distribution(costs), features=distribution([x['featureNs'] for x in rows]),
                                  fit=distribution([x['fitNs'] for x in rows]),
                                  perCandidate=distribution([v for x in rows for v in x['candidateNs']]),
                                  candidatesPerSec=n * 1e9 / statistics.median(costs),
                                  recomputedRows=420 * expected_miss, restoredCheckpoints=rows[0]['restores'])
            old, new = [item[k]['wall'] for k in ENTRIES]
            wins = sum(x['wallNs'] > y['wallNs'] for x, y in zip(
                (r for r in data if r['entry'] == ENTRIES[0]), (r for r in data if r['entry'] == ENTRIES[1])))
            delta = old['p50Ms'] - new['p50Ms']
            noise = old['madMs'] + new['madMs']
            item['pagedWins'] = wins
            item['deltaMedianMs'] = delta
            item['combinedMADms'] = noise
            item['hostResult'] = ('FASTER' if wins >= 4 and delta > noise else
                                  'SLOWER' if wins <= 1 and -delta > noise else 'INCONCLUSIVE')
            pairs.append(item)
    result = dict(scope='HOST_CP4_CP9_NUMERICAL_ONLY_173_PREFIX_501', reference=REFERENCE,
                  referenceSHA=REFERENCE_SHA, checkpoints=checkpoints, predictionVerification=models,
                  runSHA=digest(raw), inputHash=lines[0]['input'], writerWaitMs=None, deviceMeasured=False,
                  independentFuture=False, formalSettlements=None, variantsAreStrategies=False,
                  javaMaxRssKiB=int((folder / 'maxrss-kib').read_text()),
                  rule='At least four paired wins and median decrease above summed within-arm MAD.',
                  split=dict(warmup=80, fit=300, embargo=1, validation=120), cells=pairs)
    (folder / 'summary.json').write_text(json.dumps(result, indent=2, sort_keys=True)+'\n')
    for x in pairs:
        print(x['size'], x['cache'], round(x['original']['wall']['p50Ms'], 2),
              round(x['paged_resume']['wall']['p50Ms'], 2), x['pagedWins'], x['hostResult'])


def run(args):
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=False)
    check(all((args.cp, args.archive, args.manifest)), 'inputs')
    cpu = args.cpu if args.cpu is not None else min(os.sched_getaffinity(0))
    old = (args.reference_file.read_bytes() if args.reference_file else
           subprocess.check_output(['git', 'show', REFERENCE+':'+TRAINER]))
    check(digest(old) == REFERENCE_SHA, 'wrong baseline')
    identity = dict(cpu=cpu, source=digest(Path(TRAINER).read_bytes()), exercise=digest(Path(EXERCISE).read_bytes()),
                    reference=digest(old), manifest=digest(args.manifest.read_bytes()))
    (out / 'identity.json').write_text(json.dumps(identity, sort_keys=True)+'\n')
    with tempfile.TemporaryDirectory() as scratch:
        root = Path(scratch)
        base = root / 'baseline'
        base.mkdir()
        source = root/'DevelopmentTrainerCP9.java'
        source.write_bytes(old)
        for dest, java in [(base, source), (root, EXERCISE)]:
            subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', args.cp, '-d', dest, java], check=True)
        cmd = ['taskset', '-c', str(cpu), 'java', '-Xms256m', '-Xmx640m', '-XX:ActiveProcessorCount=1',
               '-XX:+UseSerialGC', '-cp', str(root)+os.pathsep+args.cp,
               'com.ethk3.novaonepro.r952.BatchReplayR24', root, base]
        with subprocess.Popen([sys.executable, 'tools/r344/check_recorded24.py', args.archive, args.manifest],
                              stdout=subprocess.PIPE) as stream, (out/'runs.jsonl').open('wb') as log, (out/'benchmark.err').open('wb') as err:
            child = subprocess.Popen(cmd, stdin=stream.stdout, stdout=log, stderr=err)
            stream.stdout.close()
            pid, status, usage = os.wait4(child.pid, 0)
            child.returncode = os.waitstatus_to_exitcode(status)
            check(pid == child.pid and child.returncode == 0 and stream.wait() == 0, 'reader or benchmark failed')
            (out / 'maxrss-kib').write_text(str(usage.ru_maxrss)+'\n')


if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('--cp', help='current compiled application classpath and Android SDK jar')
    p.add_argument('--out', type=Path, required=True)
    p.add_argument('--archive', type=Path)
    p.add_argument('--manifest', type=Path)
    p.add_argument('--reference-file', type=Path)
    p.add_argument('--cpu', type=int)
    p.add_argument('--analyze', action='store_true')
    args = p.parse_args()
    if not args.analyze:
        run(args)
    summarize(args.out)
