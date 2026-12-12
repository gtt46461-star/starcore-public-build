"""Reopen each verified historical archive independently. Never join it to a future ledger."""
import argparse, hashlib, io, json, pathlib, zipfile, sys

def digest(blob):
    return hashlib.sha256(blob).hexdigest()

def stream(folder, manifest, lineage=False):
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
        if lineage:
            sources={t['table']:t for t in scope['recentEvidence']}
            def rows(key):
                table=sources[key]
                if not table['complete'] or len(table['rows'])!=int(table['totalRows']):
                    raise ValueError('incomplete history')
                return table['rows']
            def index(name,fields):
                group=rows(name)
                result={tuple(x[field] for field in fields):x for x in group}
                if len(result)!=len(group):raise ValueError('not unique')
                return result
            outbox=index('r952_research_outbox',['delivery_hash'])
            artifacts=index('r952_artifact',['delivery_hash'])
            predictions=index('r952_candidate_predraw',['target_issue','candidate_id'])
            cursors=rows('r952_learning_cursor')
            runs=rows('r967_numeric_training_run') if 'r967_numeric_training_run' in sources else []
            print(code,len(outbox),len(artifacts),len(predictions),len(cursors))
            for key,o in sorted(outbox.items(),key=lambda pair:(pair[1]['candidate_id'],pair[1]['target_issue'])):
                p=predictions[o['target_issue'],o['candidate_id']]
                if p['settled']!='1' or p['label_hash']!=o['label_hash'] or p['settlement_hash']!=o['settlement_hash']:
                    raise ValueError('unlinked forecast')
                origins=[v for v in runs if v['learner_id']==o['candidate_id'] and v['first_issue']<=o['target_issue']]
                origin=max(origins,key=lambda row:row['first_issue']) if origins else {}
                print(json.dumps([o,artifacts.get(key,{}),p,origin],separators=(',',':')))
            for row in cursors: print(json.dumps(row))
            continue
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
    parser.add_argument('--lineage',action='store_true')
    args=parser.parse_args()
    if sys.stdout.isatty():
        raise SystemExit('pipe directly into the isolated Java verifier')
    stream(args.folder, json.loads(args.manifest.read_bytes()), args.lineage)
