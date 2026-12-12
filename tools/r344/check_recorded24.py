"""Reopen each verified historical archive independently. Never join it to a future ledger."""
import argparse, hashlib, io, json, pathlib, zipfile, sys

def digest(blob):
    return hashlib.sha256(blob).hexdigest()

def stream(folder, manifest):
    for code, meta in sorted(manifest['archives'].items()):
        path=folder/(code+'.zip')
        raw=path.read_bytes()
        if digest(raw)!=meta['outer']:
            raise ValueError('outer hash')
        with zipfile.ZipFile(io.BytesIO(raw)) as outer:
            item,=[n for n in outer.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
            raw=outer.read(item)
        if digest(raw)!=meta['inner']:
            raise ValueError('inner hash')
        with zipfile.ZipFile(io.BytesIO(raw)) as z:
            report=z.read('R30_REPORT.json')
            if digest(report)!=meta['report']:
                raise ValueError('report identity')
            scope=json.loads(z.read('DIAGNOSTIC_SCOPE.json'))
        table,=[t for t in scope['recentEvidence'] if t['table']=='draws']
        if not table['complete'] or len(table['rows'])!=5000 or int(table['totalRows'])!=5000:
            raise ValueError('partial draws')
        print(code)
        for row in sorted(table['rows'],key=lambda x:x['issue']):
            draw=[int(row['n'+str(i)]) for i in range(1,11)]
            if row['dirty']!='0' or sorted(draw)!=list(range(1,11)) or int(row['first_seen_at'])<int(row['open_time']):
                raise ValueError('draw integrity')
            print(row['issue'],row['open_time'],row['first_seen_at'],*draw)
if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('folder',type=pathlib.Path)
    parser.add_argument('manifest',type=pathlib.Path)
    args=parser.parse_args()
    if sys.stdout.isatty():
        raise SystemExit('pipe directly into the isolated Java verifier')
    stream(args.folder, json.loads(args.manifest.read_bytes()))
