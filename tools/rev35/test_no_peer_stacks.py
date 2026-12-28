"""Scan compiled application classes for ART peer-suspension calls.

The optional directory contains newly compiled replacement files. A local
Throwable is safe to render even if its original callback has already exited.
"""
import argparse
from pathlib import Path
import struct
import zipfile


def calls(data):
    if data[:4] != b'\xca\xfe\xba\xbe':
        raise ValueError('not a Java class')
    pos = 8

    def short():
        nonlocal pos
        result = struct.unpack_from('>H', data, pos)[0]
        pos += 2
        return result

    pool = [None] * short()
    i = 1
    while i < len(pool):
        tag = data[pos]
        pos += 1
        if tag == 1:
            n = short()
            pool[i] = data[pos:pos+n]
            pos += n
        elif tag in (7, 8, 16, 19, 20):
            pool[i] = short()
        elif tag in (5, 6):
            i += 1
            pos += 8
        elif tag in (10, 11, 12):
            pool[i] = (tag, short(), short())
        elif tag in (3, 4, 9, 17, 18):
            pos += 4
        elif tag == 15:
            pos += 3
        else:
            raise ValueError(f'unknown constant {tag}')
        i += 1
    for item in pool:
        if isinstance(item, tuple) and item[0] in (10, 11):
            _, owner, pair = item
            yield pool[pool[owner]], pool[pool[pair][1]]


def verify(jar, patch):
    with zipfile.ZipFile(jar) as compiled:
        prefix = 'com/ethk3/novaonepro/'
        names = {s for s in compiled.namelist() if s.startswith(prefix) and s.endswith('.class')}
        new = {p.relative_to(patch).as_posix(): p for p in (patch / prefix).rglob('*.class')} if patch else {}
        replaced = {s[:-6] for s in new if '$' not in s}
        old = {s for s in names if s[:-6].split('$')[0] not in replaced}
        owners = old | set(new)
        absent = {prefix + name + '.class' for name in (
            'LifecycleHealthR963', 'ReportJobJournalCP12', 'ReportExportServiceCP4', 'StallStacksR27',
            'CompleteReportFileR927', 'strategyv2/CooperativeContinuationR26')} - owners
        if absent:
            raise ValueError('missing application classes: ' + repr(absent))
        offenders = []
        for name in sorted(owners):
            data = new[name].read_bytes() if name in new else compiled.read(name)
            if b'getStackTrace' not in data and b'getAllStackTraces' not in data:
                continue
            for owner, method in calls(data):
                if owner == b'java/lang/Thread' and method in {b'getStackTrace', b'getAllStackTraces'}:
                    offenders.append((name[len(prefix):], method.decode('ascii')))
        print('application classes', len(owners), 'replacements', len(new), 'unsafe references', len(offenders))
        for pair in offenders:
            print(*pair)
        if offenders:
            raise AssertionError('ART can abort on a suspended peer')


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('jar', type=Path)
    parser.add_argument('--patch', type=Path)
    args = parser.parse_args()
    verify(args.jar, args.patch)
