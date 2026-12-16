"""Check every packaged DEX, including transitive javac constants in other classes."""
import json
from pathlib import Path
import re
import sys
import zipfile

LABEL = re.compile(rb'R34\.2-B12-20\d{2}-\d{2}-\d{2}-\d{9}(?!\d)')
DEX = re.compile(r'classes(?:[2-9]|[1-9]\d+)?\.dex')


def verify(path, manifest):
    expected = manifest['versionName'].encode('ascii')
    if not LABEL.fullmatch(expected) or expected.rsplit(b'-', 1)[1] != str(manifest['versionCode']).encode():
        raise ValueError('R24_INVALID_RELEASE_LABEL')
    names = set()
    found = set()
    with zipfile.ZipFile(path) as apk:
        for item in apk.infolist():
            if not item.filename.endswith('.dex'):
                continue
            if not DEX.fullmatch(item.filename) or item.filename in names:
                raise ValueError('R24_AMBIGUOUS_DEX ' + item.filename)
            names.add(item.filename)
            data = apk.read(item)
            if not data.startswith(b'dex\n'):
                raise ValueError('R24_DEX_HEADER ' + item.filename)
            values = set(LABEL.findall(data))
            if values - {expected}:
                raise ValueError('R24_STALE_DEX_LABEL ' + item.filename + ' ' + str(sorted(values)))
            found.update(values)
    if not found or 'classes.dex' not in names:
        raise ValueError('R24_DEX_LABEL_MISSING')
    return dict(verified=manifest['versionName'], files=len(names))


if __name__ == '__main__':
    print(json.dumps(verify(Path(sys.argv[1]), json.loads(Path(sys.argv[2]).read_bytes()))))
