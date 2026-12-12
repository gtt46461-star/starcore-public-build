"""TP03 engineering experiment on a witnessed historical prefix.
Re-run from the application root with a classpath compiled from this tree.
Method-level CPU timings and logical row counts, without an Android DB.
"""
import argparse
import json
import os
from pathlib import Path
import statistics
import subprocess
import sys
import tempfile
from batch_r24 import digest, distribution, check

SOURCES = ['tools/r344/testing/'+s+'R24.java' for s in ('BatchReplay', 'ReplayWidths')]
GRAPHS = 1


def summarize(out):
    b = (out/'runs.jsonl').read_bytes()
    items = [json.loads(x) for x in b.splitlines()]
    check(len(items) == 60, 'incomplete protocol')
    for name in ('graph', 'source', 'wire', 'checkpoints', 'artifact', 'aggregate'):
        check(len({x[name] for x in items}) == 1 and len(items[0][name]) == 64, 'mismatch '+name)
    pairs = []
    for width in (1, 16, 64):
        pages = len(range(0, 420, width))
        for cache in ('cold', 'primed'):
            d = [x for x in items if x['width'] == width and x['cache'] == cache]
            check([(r['iteration'], r['order'], r['arm']) for r in d] ==
                  [(i, j, ('full', 'paged')[(i+j) % 2]) for i in range(1, 6) for j in (1, 2)], 'order')
            pair = dict(width=width, cache=cache, pages=pages)
            times = {}
            for name in ('full', 'paged'):
                rows = [r for r in d if r['arm'] == name]
                fast = name == 'paged'
                expected = (pages-1)*width if fast else sum(range(0, 420, width))
                for x in rows:
                    check(x['pages'] == pages and x['reviews'] == expected, 'prefix')
                    check(x['decodedFinal'] == 501 and x['finalReads'] == 420, 'final')
                    check(x['wallNs'] > x['firstNumericNs'] > x['featureNs'] > 0, 'clock')
                    check(x['decoded'] == ((501 if cache == 'cold' else 0) if fast else pages*501), 'decoder')
                    check((x['blockVerifications'] >= pages) == fast, 'verification')
                times[name] = [r['wallNs'] for r in rows]
                pair[name] = dict(wall=distribution(times[name]),
                        firstNumeric=distribution([r['firstNumericNs'] for r in rows]),
                        features=distribution([r['featureNs'] for r in rows]), prefixDuringPaging=expected,
                        decodedDuringPaging=rows[0]['decoded'], finalPrefix=420, finalDecoded=501,
                        recheckedBlocks=[r['blockVerifications'] for r in rows],
                        hostFeatureRowsPerSec=420e9/statistics.median(r['featureNs'] for r in rows))
            pair['pairedWins'] = sum(a > b for a, b in zip(times['full'], times['paged']))
            lhs, rhs = pair['full']['wall'], pair['paged']['wall']
            pair['hostWallTimeDecrease'] = (pair['pairedWins'] >= 4 and
                    lhs['p50Ms']-rhs['p50Ms'] > lhs['madMs']+rhs['madMs'])
            print(width, cache, round(lhs['p50Ms'], 2), round(rhs['p50Ms'], 2),
                  pair['pairedWins'], pair['hostWallTimeDecrease'])
            pairs.append(pair)
    summary = dict(scope='HOST_ARCHIVE_173_501_ROWS_ONE_GRAPH_ONLY',
            original294=False, device=False, independentFuture=False, formal=False,
            SQLiteWriterMs=None, distinctDevelopmentStructuresPerHour=None, foregroundOverruns=None,
            hostRamMaxKiB=int((out/'maxrss-kib').read_text()), sharedScanCostIncluded=False,
            input=items[0]['source'], graph=items[0]['graph'], distinctGraphs=GRAPHS, runSHA=digest(b),
            aggregate=items[0]['aggregate'], checkpoints=items[0]['checkpoints'],
            model=items[0]['artifact'], wire=items[0]['wire'], cells=pairs)
    (out/'summary.json').write_text(json.dumps(summary, indent=2, sort_keys=True)+'\n')


def run(a):
    out = a.out.resolve()
    out.mkdir(parents=True, exist_ok=False)
    cpu = a.cpu if a.cpu is not None else min(os.sched_getaffinity(0))
    check(all((a.cp, a.archive, a.manifest)), 'missing benchmark input')
    identity = dict(cpu=cpu, manifest=digest(a.manifest.read_bytes()),
                    harness={name: digest(Path(name).read_bytes()) for name in SOURCES})
    (out/'identity.json').write_text(json.dumps(identity, sort_keys=True)+'\n')
    with tempfile.TemporaryDirectory() as folder:
        subprocess.run(['javac', '-encoding', 'UTF-8', '-cp', a.cp, '-d', folder, *SOURCES], check=True)
        proc = ['taskset', '-c', str(cpu), 'java', '-Xms256m', '-Xmx640m', '-XX:ActiveProcessorCount=1',
                '-XX:+UseSerialGC', '-cp', folder+os.pathsep+a.cp,
                'com.ethk3.novaonepro.r952.ReplayWidthsR24', Path(folder)/'input']
        with subprocess.Popen([sys.executable, 'tools/r344/check_recorded24.py', a.archive, a.manifest],
                              stdout=subprocess.PIPE) as stream, (out/'runs.jsonl').open('wb') as log, \
                (out/'replay.err').open('wb') as err:
            child = subprocess.Popen(proc, stdin=stream.stdout, stdout=log, stderr=err)
            stream.stdout.close()
            pid, status, usage = os.wait4(child.pid, 0)
            child.returncode = os.waitstatus_to_exitcode(status)
            check(pid == child.pid and child.returncode == 0 and stream.wait() == 0, 'source or replay failed')
            (out/'maxrss-kib').write_text(str(usage.ru_maxrss)+'\n')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--cp')
    parser.add_argument('--archive', type=Path)
    parser.add_argument('--manifest', type=Path)
    parser.add_argument('--out', type=Path, required=True)
    parser.add_argument('--cpu', type=int)
    parser.add_argument('--analyze', action='store_true')
    args = parser.parse_args()
    if not args.analyze:
        run(args)
    summarize(args.out)
