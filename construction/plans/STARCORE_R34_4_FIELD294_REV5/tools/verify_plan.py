#!/usr/bin/env python3
"""Verify the repair plan. Optional inputs validate pinned application source and the submitted 294 report."""
import argparse
from collections import Counter
from functools import lru_cache
from hashlib import sha256
import io
import json
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import zipfile

sys.dont_write_bytecode = True
from read_field_report import read_report

ROOT = Path(__file__).resolve().parents[1]
APP = '3d1743718be7905fd700856f6a336e26afe9f7c9'
DEVICE = '8999f58fab1e75e1bdcaa2412e2e11f35e7c5d78'


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def data(name):
    return json.loads((ROOT / 'audit' / name).read_text())


def git(repo, *args):
    return subprocess.check_output(['git', '-C', str(repo), *args])


def check_sql(report_path, expected):
    with zipfile.ZipFile(report_path) as outer:
        inners = [n for n in outer.namelist() if n.rsplit('/', 1)[-1] == 'STARCORE_FULL_REPORT.zip']
        if inners:
            with zipfile.ZipFile(io.BytesIO(outer.read(inners[0]))) as inner:
                diagnostic = json.loads(inner.read('DIAGNOSTIC_SCOPE.json'))
        else:
            diagnostic = json.loads(outer.read('DIAGNOSTIC_SCOPE.json'))
    selected = {'v57_research_task_r967', 'r952_candidate', 'research_training_input_v2', 'research_training_recovery_r343'}
    local = sqlite3.connect(':memory:')
    local.row_factory = sqlite3.Row
    try:
        for item in diagnostic['recentEvidence']:
            name = item['table']
            if name not in selected:
                continue
            columns = item['columns']
            require(all(re.fullmatch(r'\w+', col) for col in columns), 'column identifier')
            quoted = ','.join('"' + col + '"' for col in columns)
            local.execute(f'CREATE TABLE "{name}" ({quoted})')
            marks = ','.join('?' for _ in columns)
            local.executemany(f'INSERT INTO "{name}" VALUES ({marks})', ([row.get(c) for c in columns] for row in item['rows']))
        actual = {row['failed_task']: (row['successor_task_id'], row['successor_state']) for row in local.execute((ROOT/'tools/locate_training.sql').read_text())}
        # The selected rows reproduce the submitted diagnostic projection.
        wanted = {row['failed']: (row['successor'], row['successorState']) for row in expected}
        require(actual == wanted, 'five training tasks / successors')
    finally:
        local.close()


def verify(source_repo, report_path):
    manifest = ROOT/'SHA256SUMS'
    lines = [line.split('  ', 1) for line in manifest.read_text().splitlines()]
    listed = {n for _, n in lines}
    actual = {p.relative_to(ROOT).as_posix() for p in ROOT.rglob('*') if p.is_file() and p != manifest and '__pycache__' not in p.parts}
    require(len(listed) == len(lines) and listed == actual, 'manifest file set')
    for digest, name in lines:
        require(sha256((ROOT/name).read_bytes()).hexdigest() == digest, 'file digest: '+name)
    cards = data('repair_cards.json')
    ledger = data('batch_evidence.json')
    cov = data('report_coverage.json')
    objects = data('object_actions.json')
    baseline = data('field294.json')
    old = {j['id'] for batch in ledger for j in batch['cards']}
    ids = {c['id'] for c in cards}
    require(ids == {f'A{i:02}' for i in range(1,32)} and len(ids) == len(cards), '31 unique cards')
    require(old == {f'R344-{i:03}' for i in range(1,47)} | {'R344-043-S01'}, '46+1 original cards')
    require(old == {x for c in cards for x in c['old']}, 'legacy card has no owner')
    require([b['batch'] for b in ledger] == [f'B{i:02}' for i in range(12)], 'published batch sequence')
    require([b['version'] % 1000 for b in ledger] == [220,230,238,245,251,255,262,268,274,287,292,293], 'version order')
    refs = [x for b in ledger for c in b['cards'] if c['id'] != 'R344-043-S01' for x in c['originals']]
    require(len(refs)==284 and len({x['sha256'] for x in refs})==233, 'published original references')
    require(len(cov['checks']) == len({r['id'] for r in cov['checks']}) == 96 and {r['id'] for r in cov['metrics']} == {f'M{i:02}' for i in range(1,37)} | {f'Q{i:02}' for i in range(1,9)} and len(cov['metrics'])==44,'96/44 coverage')
    for row in cov['checks']:
        require(row['cards'] and set(row['cards'])<=ids,'check without repair')
    for row in cov['metrics']+cov['diagnosisRules']+cov['capabilityNeeds']+objects:
        require(row['primary'] in ids,'unowned row')
    require(len(cov['diagnosisRules'])==16 and len(cov['capabilityNeeds'])==8,'diagnosis rule / need coverage')
    require(len({(o['group'],o['id']) for o in objects})==165 and Counter(o['group'] for o in objects)=={'capabilities':82,'matrices':20,'researchCharts':18,'legacyCharts':29,'logicalTables':16},'object coverage')
    require(all(o['nextAction'] and o['sourceFilePresentAt296'] for o in objects),'missing object source/action')
    require(Counter(c['wave'] for c in cards)=={f'W{i:02}':v for i,v in enumerate([3,3,4,3,3,3,3,3,4,2],1)},'batch sizes')
    require(all(c['anchors'] and c['modifications'] and c['acceptance'] for c in cards),'empty card')
    for page in ROOT.rglob('*.md'):
        for link in re.findall(r'\[[^\]\n]*\]\(([^)\n]+)\)',page.read_text()):
            if '://' in link or link.startswith('#'):
                continue
            path,_,fragment=link.partition('#')
            target=page.parent/path
            require(target.is_file(),'missing local link '+str(page.name)+' '+link)
            if fragment and re.fullmatch(r'a\d{2}',fragment):
                require(f'id="{fragment}"' in target.read_text(),'missing card link '+link)
    summary={'files':len(actual),'batches':len(ledger),'originalCardRefs':len(refs),'originalsDistinctByHash':233,'newWaves':10,'newCards':len(ids),'legacyCardsAndSubissue':len(old),'checks':len(cov['checks']),'metrics':len(cov['metrics']),'objects':len(objects),'rules':16,'needs':8}
    if source_repo:
        @lru_cache(None)
        def check_source(path):
            content=git(source_repo,'show',f'{APP}:{path}')
            blob=git(source_repo,'rev-parse',f'{APP}:{path}').decode().strip()
            return blob,content.decode().splitlines()
        for c in cards:
            for a in c['anchors']:
                obj,src=check_source(a['path'])
                require(obj==a['blob'] and a['selector'] in src[a['line']-1],c['id']+' source selector')
        require(git(source_repo,'merge-base',DEVICE,APP).decode().strip()==DEVICE,'294 is not ancestor')
        for b in ledger:
            require(git(source_repo,'rev-parse',b['commit']+'^{tree}').decode().strip()==b['tree'],'published source tree')
        summary['sourceAnchorsChecked']=sum(len(c['anchors']) for c in cards)
    if report_path:
        require(read_report(report_path)==baseline,'submitted report differs from audited 294')
        require(sum(x['matches'] for x in baseline['historyReplays'])==2,'two matching history digests')
        check_sql(report_path,data('train_cases.json'))
        summary['reportBodiesHashChecked']=baseline['memberDigestsChecked']
        summary['trainingTasksSQLReopened']=5
    return summary


if __name__ == '__main__':
    cli=argparse.ArgumentParser(description=__doc__)
    cli.add_argument('--source',type=Path,help='Existing application Git clone containing audited commits')
    cli.add_argument('--report',type=Path,help='Original submitted 294 diagnostic ZIP')
    args=cli.parse_args()
    print(json.dumps(verify(args.source,args.report),ensure_ascii=False,indent=2))
