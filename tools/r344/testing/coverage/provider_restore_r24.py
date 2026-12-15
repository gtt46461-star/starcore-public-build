"""Read the exact granted report again via run-as on the offline AVD only.

The Android owner hashes provider streams. This separate reader only sees the
committed files, including the bound delivery index and each ordered part.
"""
from __future__ import annotations
import argparse
from contextlib import contextmanager
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zipfile

PACKAGE = 'com.starcore.research.r13.inspection'
NAME = 'STARCORE_FULL_REPORT.zip'
LIMIT = 20 * 1024 * 1024
HASH = re.compile('[0-9a-f]{64}')


def require(condition, label):
    if not condition:
        raise ValueError(label)


def unique(items):
    obj = dict(items)
    require(len(obj) == len(items), 'DUPLICATE_KEY')
    return obj


def index_document(read, name, limit):
    with read(name) as stream:
        raw = stream.read(limit + 1)
    require(0 < len(raw) <= limit, 'INDEX_LENGTH')
    obj = json.loads(raw, object_pairs_hook=unique)
    require(isinstance(obj, dict), 'INDEX_TYPE')
    return obj, hashlib.sha256(raw).hexdigest()


def natural(n):
    return type(n) is int and n >= 0


def reopen(read, directory, job, length, expected):
    require(HASH.fullmatch(job) and HASH.fullmatch(expected) and natural(length) and length > 0, 'IDENTITY')
    directory = Path(directory)
    report = directory / 'private.zip'
    partial = directory / 'reopening.partial'
    require(not report.exists() and not partial.exists(), 'KEEP_ORIGINAL')
    state, _ = index_document(read, 'job.json', 65536)
    seal, _ = index_document(read, 'published.json', 4096)
    index, index_sha = index_document(read, 'delivery/index.json', 65536)
    require(state['jobId'] == index['jobId'] == job and state['stage'] == 'READY_TO_SHARE'
            and state['mode'] == 'FULL_REPORT', 'UNRELATED_JOB')
    require(seal['jobId'] == job and seal['relativeDir'] == state['publishedDir']
            and seal['manifestSha256'] == state['manifestSha'] and seal['evidenceComplete'] is True
            and seal['deliveryIndexSha256'] == index_sha and HASH.fullmatch(state['manifestSha'])
            and state['manifestSha'] == index['manifestSha256'], 'INDEX_BINDING')
    require(all(type(state[k]) is bool and state[k] is index[k]
                for k in ('evidenceComplete','checksComplete','allChecksPassed')), 'JOB_STATE')
    files = index['files']
    require(isinstance(files, list) and 1 <= len(files) <= 128, 'VOLUME_COUNT')
    split = index['format'] == 'SCREPORT_ZIP_PARTS_R30_1'
    require(split or index['format'] == 'SCREPORT_SINGLE_ZIP_R992', 'WRONG_FORMAT')
    require(natural(index['totalVolumeBytes']) and index['totalVolumeBytes'] == length, 'TOTAL_BYTES')
    size = max(LIMIT, (length + 127)//128)
    count = (length + size - 1)//size
    require(split == (length > LIMIT) and count == len(files), 'SPLIT_PLAN')
    for key, wanted in [('expectedVolumes', count), ('exportedVolumes', count), ('omittedVolumes', 0)]:
        require(natural(index[key]) and index[key] == wanted, 'VOLUME_COUNTS')
    if split:
        require(index['partBytes'] == size and index['zipBytes'] == length and index['zipSha256'] == expected,
                'SPLIT_IDENTITY')
    total = 0
    digest = hashlib.sha256()
    traces = []
    with partial.open('xb') as out:
        for n, row in enumerate(files, 1):
            member = NAME + (f'.part{n:02}' if split else '')
            path = 'delivery/' + member
            target = min(size, length-total)
            require(row['name'] == member and row['path'] == path
                    and row['kind'] == ('ZIP_PART' if split else 'SINGLE_ZIP'), 'VOLUME_PATH')
            if split:
                require(natural(row['partNumber']) and row['partNumber'] == n
                        and natural(row['offset']) and row['offset'] == total, 'VOLUME_ORDER')
            require(natural(row['bytes']) and row['bytes'] == target and HASH.fullmatch(row['sha256']), 'VOLUME_HEADER')
            item = hashlib.sha256()
            received = 0
            with read(path) as stream:
                while received < target:
                    block = stream.read(min(65536, target-received))
                    require(block and len(block) <= target-received, 'SHORT_VOLUME')
                    out.write(block)
                    received += len(block)
                    digest.update(block)
                    item.update(block)
                require(not stream.read(1), 'LONG_VOLUME')
            require(item.hexdigest() == row['sha256'], 'VOLUME_DIGEST')
            total += received
            traces.append(dict(ordinal=n, name=member, bytes=received, sha256=item.hexdigest()))
    require(partial.stat().st_size == total == length and digest.hexdigest() == expected, 'AGGREGATE')
    with zipfile.ZipFile(partial) as z:
        require(len(z.namelist()) == len(set(z.namelist())) and
                {'R30_REPORT.json','source-input-r24.json','source-manifest.json','R31_SEMANTIC_RECEIPT.json'}
                <= set(z.namelist()) and z.testzip() is None, 'ZIP_REOPEN')
    # A failed run leaves its private partial for diagnosis. Never overwrite another run.
    report.hardlink_to(partial)
    partial.unlink()
    proof = dict(jobId=job, deliveryIndexSha256=index_sha, bytes=length, sha256=digest.hexdigest(),
                 volumes=traces, releaseAccepted=False, realDevice=False, independentFuture=False)
    with (directory/'transport.json').open('x',encoding='utf-8') as out:
        json.dump(proof, out, sort_keys=True)
    return proof


def device_reader(serial, job):
    require(re.fullmatch(r'emulator-\d+', serial) and HASH.fullmatch(job), 'OFFLINE_EMULATOR_ONLY')
    def query(*args):
        return subprocess.check_output(['adb','-s',serial,'shell',*args], timeout=45, text=True).strip()
    require(query('getprop','ro.boot.qemu') == '1' and query('settings','get','global','airplane_mode_on') == '1',
            'OFFLINE_EMULATOR_ONLY')

    @contextmanager
    def read(name):
        require(re.fullmatch(r'(job|published)\.json|delivery/(index\.json|STARCORE_FULL_REPORT\.zip(\.part[0-9]{2,3})?)',name),
                'UNEXPECTED_PATH')
        command = ['adb','-s',serial,'exec-out','run-as',PACKAGE,'cat',f'files/r981_reports/jobs/{job}/{name}']
        with subprocess.Popen(command, stdout=subprocess.PIPE) as proc:
            try:
                yield proc.stdout
            finally:
                proc.stdout.close()
                try:
                    proc.wait(timeout=45)
                except subprocess.TimeoutExpired:
                    proc.kill()
                    proc.wait()
                    raise
            require(proc.returncode == 0, 'ADB_REOPEN')
    return read


if __name__ == '__main__':
    args = argparse.ArgumentParser()
    args.add_argument('serial')
    args.add_argument('out', type=Path)
    args.add_argument('job')
    args.add_argument('length', type=int)
    args.add_argument('digest')
    a = args.parse_args()
    result = reopen(device_reader(a.serial,a.job),a.out,a.job,a.length,a.digest)
    print('R24_PROVIDER_MATCH',len(result['volumes']),result['bytes'],result['sha256'])
