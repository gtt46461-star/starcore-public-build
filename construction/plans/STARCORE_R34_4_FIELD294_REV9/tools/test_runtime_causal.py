#!/usr/bin/env python3
"""Reopen the original instrument result and replay its actual host provider and seed projection."""
import argparse
import base64
import hashlib
import http.client
import importlib.util
import json
import os
import socket
import sqlite3
import ssl
import subprocess
import sys
import tempfile
import time
from datetime import datetime, timezone
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile


BASE = '3d1743718be7905fd700856f6a336e26afe9f7c9'
ARCHIVE = 'cc8663ff160e8ec8cf76a8a846d775f1f6e4d0241d309151c6cd5790e04a64ad'
METHOD = 'normalServiceFreezesAndSettlesWhileActivityIsStopped'
JAVA = 'app/src/main/java/com/ethk3/novaonepro/'


def require(value, label):
    if not value:
        raise ValueError(label)


def source(repo, name):
    raw = subprocess.check_output(['git', '-C', str(repo), 'show', BASE + ':' + name])
    require(raw == (repo / name).read_bytes(), name + ' differs from 296')
    return raw.decode()


def read_evidence(path):
    require(hashlib.sha256(path.read_bytes()).hexdigest() == ARCHIVE, 'device artifact SHA-256')
    with ZipFile(path) as archive:
        require(archive.testzip() is None, 'device artifact CRC')
        log = archive.read(METHOD + '.log').decode()
        continuity = json.loads(archive.read('continuity.json'))
    lines = log.splitlines()
    stage = next(json.loads(line.split('r344BackgroundStages=', 1)[1]) for line in lines
                 if 'r344BackgroundStages=' in line)
    require(stage['taskState'] == 'NO_PREDRAW_CANONICAL_TERMINAL' and stage['drawRows'] == '1'
            and stage['frozenRows'] == '0' and 'expected COMPLETED, got ' + stage['taskState'] in log
            and 'r344ActivityVisibility=' not in log, 'first-loop assertion')
    expected = {'202612060424': 37, '202612060425': 59, '202612060426': 20}
    require(continuity['responseIssues'] == expected and continuity['tlsRequests'] == sum(expected.values())
            and continuity['tlsErrors'] == 0, 'original provider record')
    # A complete run may skip polls, but the fixture can emit only offsets 0, 1, 2 and 4.
    observed = {int(issue[-4:]) for issue in expected}
    bases = {n for n in range(min(observed) - 4, min(observed) + 1)
             if observed.issubset({n, n + 1, n + 2, n + 4})}
    require(bases == {424}, 'unique fixture base from actual response issues')
    return expected


def exercise_provider(repo, tmp):
    path = 'tools/r344/b04_realtime_cases.py'
    source(repo, path)
    spec = importlib.util.spec_from_file_location('r344_ci_fixture', repo / path)
    module = importlib.util.module_from_spec(spec)
    # Avoid pycache files in the application checkout.
    with patch.object(sys, 'dont_write_bytecode', True):
        spec.loader.exec_module(module)
    # Choose one wall clock within the known 0424 minute. The original millisecond was not logged.
    opened = int(datetime(2026, 12, 6, 7, 3, 24, tzinfo=timezone.utc).timestamp() * 1000)
    ordinal = (opened - 1577836800000) // 60000 + 1
    real_run = subprocess.run

    def adb_reverse(args, **kwargs):
        require(args[:5] == ['adb', '-s', 'loopback', 'reverse', 'tcp:0'], 'reverse mapping')
        return args[-1].removeprefix('tcp:')

    def route_remove(args, **kwargs):
        if args[:1] == ['adb']:
            require(args[:5] == ['adb', '-s', 'loopback', 'reverse', '--remove'], 'reverse cleanup')
            return subprocess.CompletedProcess(args, 0)
        return real_run(args, **kwargs)

    wall = [opened]
    with patch.object(subprocess, 'check_output', adb_reverse), patch.object(subprocess, 'run', route_remove), \
            patch.object(time, 'time_ns', lambda: wall[0] * 1000000), \
            module.continuity_provider('loopback', tmp / 'continuity.json') as args:
        port = int(args[args.index('r344ProxyPort') + 1])
        token = args[args.index('r344ProviderToken') + 1]
        certificate = base64.b64decode(args[args.index('r344FixtureCertificate') + 1])
        tls = ssl.create_default_context(cadata=ssl.DER_cert_to_PEM_cert(certificate))
        with socket.create_connection(('127.0.0.1', port), timeout=5) as control:
            control.sendall(f'R344 {token} {ordinal} {opened}\n'.encode())
            require(control.makefile('rb').readline() == b'OK\n', 'control handshake')
        checkpoint = (0, 59999, 60000, 119999, 120000, 179999, 180000, 239999, 240000)
        rows = []
        for dt in checkpoint:
            wall[0] = opened + dt
            conn = http.client.HTTPSConnection('127.0.0.1', port, context=tls, timeout=6)
            try:
                conn.set_tunnel('api.duoqu.online', 443)
                conn.request('GET', '/fixture-audit')
                response = conn.getresponse()
                require(response.status == 200, 'TLS/HTTP')
                rows.append(json.loads(response.read())['data'][0])
            finally:
                conn.close()
    expected_slots = [0, 0, 1, 1, 2, 2, 2, 2, 4]
    for row, slot in zip(rows, expected_slots):
        require(row['betNo'] == '20261206' + f'{424 + slot:04}' and row['openTime'] == opened + 60000 * slot,
                'exact fixture issue and wall clock')
        require(row['openNumber'] == ','.join(str((ordinal + slot + i) % 10 + 1) for i in range(10)),
                'exact fixture permutation')
    require(json.loads((tmp / 'continuity.json').read_text())['tlsErrors'] == 0, 'local fixture TLS')
    return opened, ordinal, rows[0], [r['betNo'] for r in rows]


def check_seed_query(repo, opened, ordinal, first):
    target = '202612060425'
    db_source = source(repo, JAVA + 'DbStore.java')
    get_rows = db_source.split(' getDrawsBeforeIssue(', 1)[1].split('return ordered;', 1)[0]
    predicate, order = 'dirty=0 AND issue<?', 'issue DESC, open_time DESC, _id DESC'
    require('"' + predicate + '"' in get_rows and '"' + order + '"' in get_rows, '296 history query')
    with sqlite3.connect(':memory:') as db:
        db.execute('CREATE TABLE draws(_id INTEGER PRIMARY KEY,issue TEXT,open_time INTEGER,dirty INTEGER,numbers TEXT)')
        for off in range(-239, 1):
            issue = '20261206' + f'{424 + off:04}'
            numbers = ','.join(str((ordinal + off + i) % 10 + 1) for i in range(10))
            db.execute('INSERT INTO draws(issue,open_time,dirty,numbers) VALUES(?,?,0,?)',
                       (issue, opened + off * 60000, numbers))
        rows = db.execute('SELECT issue,open_time,numbers FROM draws WHERE ' + predicate
                          + ' ORDER BY ' + order + ' LIMIT 240', (target,)).fetchall()[::-1]
    require(len(rows) == 240 and rows[0][0] == '202612060185'
            and rows[-1] == (first['betNo'], first['openTime'], first['openNumber']), 'exact seed/replay')
    require(all(int(b[0])-int(a[0]) == 1 and b[1]-a[1] == 60000 for a,b in zip(rows,rows[1:])),
            'continuous pre-target seed')
    return len(rows)


JAVA_PROBE = r'''package com.ethk3.novaonepro;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;

public class Probe296 {
    static V51Models.PermutationFeatureSnapshot features(V51Models.DrawFrame[] frames, String target, long createdAt) {
        String base = frames[frames.length - 1].issue;
        var context = new V51Models.PredictionContext(base, target, base,
                V51PermutationFeatureEngine.historyHash(frames), V51BuildManifest.COHORT_ID,
                ModelBundleRuntimeR932.current().hash, createdAt, frames.length);
        return new V51PermutationFeatureEngine().build(context, frames);
    }
    public static void main(String[] args) {
        long opened = Instant.parse("2026-12-06T07:03:24Z").toEpochMilli();
        long base = TargetIssueResolver.firstUnseenOrdinalSU1(opened) - 1;
        String target = TargetIssueResolver.fromSequenceOrdinalSU1(base + 1);
        for (int n : new int[]{13,23,24,240}) {
            var rows = new ArrayList<Models.Draw>();
            for (int off = 1 - n; off <= 0; off++) {
                var row = new Models.Draw();
                row.issue = TargetIssueResolver.fromSequenceOrdinalSU1(base + off);
                row.openTime = opened + off * 60000L;
                row.fetchTime = row.openTime;
                row.sourceLine = AppConfig.API_LINE_PRIMARY;
                for (int i = 0; i < 10; i++) row.numbers[i] = (int)((base+off+i)%10)+1;
                rows.add(row);
            }
            var head = rows.get(rows.size() - 1);
            long deadline = TargetIssueResolver.predrawDeadlineWallR20261008(head);
            var request = new AnalysisSingleFlightR36.Request(head.issue, target, 1, opened+6000,
                    deadline, "HOST_296_INPUT", "1".repeat(64), "");
            var input = V51RuntimeInputR36.freeze(rows, request);
            var frames = input.frozenFramesR36();
            var features = features(frames, target, request.requestAt);
            var previous = features(Arrays.copyOf(frames,frames.length-1), head.issue, request.requestAt);
            var windows = RollingWindowCache.shared().getOrBuild(frames);
            var graph = FullInformationFeatureGraphEngine.shared().build(features.context,frames,
                    features.globalFeatures,features.numberFeatures,windows);
            var state = new V51StateTrajectoryEngine().buildAudited(features, previous);
            var w = new WindowFeatureEngine().buildB05Evidence(frames,state.states);
            var t = new TrendStateMachine().buildB05Evidence(frames,state.states);
            var b = new BreakRecoveryEngine().buildB05Evidence(frames,state.states);
            var c = new CycleRhythmEngine().buildB05Evidence(frames);
            var d = new DistributionDriftEngine().buildB05Evidence(frames);
            boolean pre = windows.validate().ok && graph.valid() && graph.featureHash.equals(graph.replayHash()) && state.valid;
            boolean pass = w.valid && t.valid && b.valid && c.valid && d.valid;
            System.out.printf("%d %s %s %s %s %s %s %s%n", n,pre,w.valid,t.valid,b.valid,c.valid,d.valid,c.detail);
            if (!(pre && w.valid && t.valid && b.valid && d.valid && c.valid==(n>=24)
                    && pass==(n>=24) && deadline-opened==60000 && frames.length==n
                    && "202612060425".equals(target))) throw new AssertionError("B05 contract " + n);
        }
    }
}
'''

CLOCK_ADAPTER = r'''package android.os;
public class SystemClock {
    public static long elapsedRealtime() { return System.nanoTime()/1000000L; }
}
'''


def run_java(tmp, classpath):
    probe = tmp / 'Probe296.java'
    clock = tmp / 'SystemClock.java'
    probe.write_text(JAVA_PROBE)
    clock.write_text(CLOCK_ADAPTER)
    subprocess.run(['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main', '-cp', classpath,
                    '-d', str(tmp), str(clock), str(probe)], check=True)
    out = subprocess.check_output(['java', '-cp', str(tmp) + os.pathsep + classpath,
                                   'com.ethk3.novaonepro.Probe296'], text=True)
    return out.strip().splitlines()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repo', type=Path)
    parser.add_argument('device_evidence', type=Path)
    parser.add_argument('--java-classpath', help='296 compiled app classes and Android SDK platform jar')
    args = parser.parse_args()
    counts = read_evidence(args.device_evidence)
    test_path = 'app/src/androidTest/java/com/ethk3/novaonepro/R344B04RealtimeNativeTest.java'
    method = source(args.repo, test_path).split(' void ' + METHOD + '()', 1)[1].split('@Test', 1)[0]
    require(method.index('checks.equal(240,store.saveDraws(history)') < method.index('for(String issue:')
            < method.index('if(issue.equals(issue2))') < method.index('checks.equal("COMPLETED",taskStatus')
            < method.index('visibilityReceipt.putString("r344ActivityVisibility"'), '296 ordered loop')
    with tempfile.TemporaryDirectory() as tmp:
        opened, ordinal, first, slots = exercise_provider(args.repo, Path(tmp))
        java = run_java(Path(tmp), args.java_classpath) if args.java_classpath else None
    n = check_seed_query(args.repo, opened, ordinal, first)
    print(json.dumps({'source': BASE, 'originalResponseCounts': counts, 'firstFailedTarget': '202612060425',
                      'enteredSecondTargetDelay': False, 'replayedHostProvider': slots,
                      'replayedSqlSuffix': n, 'seedEndsWithDuplicateBase': first['betNo'],
                      'hostJavaB05Rows': java, 'scope': 'ORIGINAL_CI_EVIDENCE_AND_HOST_COMPONENT_REPLAY'}, ensure_ascii=False))


if __name__ == '__main__':
    main()
