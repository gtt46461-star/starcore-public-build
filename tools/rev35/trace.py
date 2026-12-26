#!/usr/bin/env python3
"""Re-open the two immutable inventories and join actual commit deltas. Static references never close a key."""
import argparse
import collections
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import sys

BASE = 'e60d20a39ad3fcd6173761779d892e885d47242a'
ROOT = Path(__file__).resolve().parents[2]
KINDS = {'REQ':1832, 'FILE':299, 'SUB':5, 'WKEY':1504, 'CASE':1562}


def need(ok, reason):
    if not ok:
        raise ValueError(reason)


def sha(body):
    return hashlib.sha256(body).hexdigest()


def git(*args):
    return subprocess.check_output(['git', '-C', str(ROOT), *args])


def decode_rows(raw):
    return list(csv.DictReader(io.StringIO(raw.decode('utf-8-sig'))))


def unique(rows, columns):
    index = {tuple(row[c] for c in columns): row for row in rows}
    need(len(index) == len(rows) and all(all(k) for k in index), 'duplicate or empty key')
    return index


def check_routes(raw):
    rows = decode_rows(raw)
    unique(rows, ['kind','key'])
    need(collections.Counter(r['kind'] for r in rows)==KINDS, 'historical population changed')
    files = unique([r for r in rows if r['kind']=='FILE'], ['source'])
    by_req = {r['key']:set(filter(None,r['bindings'].split(';'))) for r in rows if r['kind']=='REQ'}
    forward = {(req, key) for req, cards in by_req.items() for key in cards}
    reverse = {(req, r['key']) for r in files.values() for req in r['bindings'].split(';') if req}
    need(len(forward)==7084 and forward==reverse, 'orphan requirement link')
    return rows, {key[0]:r['key'] for key,r in files.items()}


def changes(before, after):
    tokens = iter(git('diff','--name-status','-M','-z',before,after,'--').decode().split('\0'))
    for op in tokens:
        if not op:
            continue
        path = next(tokens)
        old = None if op.startswith('A') else path
        new = next(tokens) if op.startswith(('R','C')) else (None if op.startswith('D') else path)
        yield dict(before=before, after=after, status=op, old=old, new=new)


def references(head, paths):
    # A typed reference is only a review lead. Keep its exact line and leave unobserved calls open.
    names = {Path(p).stem:p for p in paths if p and p.endswith('.java') and p.startswith('app/src/main/')}
    found = {p:dict(caller=[],test=[]) for p in names.values()}
    if not names:
        return found
    pattern = re.compile(rb'\b(?:' + b'|'.join(re.escape(k.encode()) for k in names) + rb')\b')
    for path in git('ls-tree','--name-only','-rz',head,'--','app/src','tools/rev35').decode().split('\0'):
        if not path.endswith('.java'):
            continue
        source = ROOT/path
        data = source.read_bytes()
        if not pattern.search(data):
            continue
        kind = 'caller' if path.startswith('app/src/main/') else 'test'
        seen = set()
        for line, body in enumerate(data.splitlines(),1):
            if body.lstrip().startswith((b'//',b'import ',b'*',b'/*')):
                continue
            for match in pattern.finditer(body):
                target = names[match.group().decode()]
                if path!=target and target not in seen:
                    found[target][kind].append(path+'#L'+str(line))
                    seen.add(target)
    return found


def original_rows(args):
    subprocess.run([sys.executable,'-B',str(args.rev34/'replay_ledger.py'),str(args.app414),
                    '--plan-root',str(args.wave),'--check',str(args.route)],check=True)
    subprocess.run([sys.executable,'-B',str(args.rev34/'worklist.py'),'--check',str(args.work)],check=True)
    history, cards = check_routes(args.route.read_bytes())
    work = json.loads(args.work.read_text())['entries']
    unique(work,['key'])
    need(len(work)==463,'work population')
    rows = {}
    for name, keys, count in [('checks',['报告键'],96),('metrics',['指标'],44),
                             ('objects',['组','对象'],165),('rules',['诊断'],16)]:
        source = unique(decode_rows((args.rev34/(name+'.csv')).read_bytes()),keys)
        need(len(source)==count,name)
        for key,data in source.items():
            rows['/'.join([name,*key])] = data
    for r in work:
        if r['key'] in rows:
            r['baseline414'] = rows.pop(r['key'])
            r['currentExecution'] = 'REQUIRES_SAME_BUILD_READBACK'
            r['currentEffect'] = 'UNVERIFIED'
    need(not rows,'unrouted key')
    return history,cards,work


def run(args):
    need(not git('status','--porcelain'), 'commit changes before indexing')
    subprocess.run(['git','-C',str(ROOT),'merge-base','--is-ancestor',BASE,'HEAD'],check=True)
    head = git('rev-parse','HEAD').decode().strip()
    parent = git('rev-parse',BASE+'^').decode().strip()
    history, cards, work = original_rows(args)
    actual = decode_rows(gzip.decompress(git('show',BASE+':construction/r997/CARD_LEDGER.csv.gz')))
    hashes = {row['path']:row['current_sha256'] for row in actual}
    prior = list(changes(parent,BASE))
    current = list(changes(BASE,head))
    need(len(prior)==29 and sum(row['new'] in cards for row in prior)==9, 'missing 413..414 deltas')
    refs = references(head,{r['new'] for r in prior+current})
    for rev,rows in [('413..414',prior),('414..HEAD',current)]:
        for r in rows:
            after,before = r['new'],r['old']
            r.update(kind='CHANGE',revision=rev,card=cards.get(after,cards.get(before)),
                     oldSha256=sha(git('show',r['before']+':'+before)) if before else None,
                     newSha256=sha(git('show',r['after']+':'+after)) if after else None,
                     originalCardSha256=hashes.get(after),runtimeCoverage='UNVERIFIED')
            if after in refs:
                r['staticReferences'] = refs[after]
                r['reviewGaps'] = [k for k,v in refs[after].items() if not v]
            if after and after.endswith('.java'):
                diff = git('diff','-U0',r['before'],r['after'],'--',after).decode()
                r['hunks'] = [line for line in diff.splitlines() if line.startswith('@@')]
    for row in history:
        if row['kind']=='FILE':
            path = row['source']
            row['originalCardSha256'] = hashes[path]
            row['currentBytesSha256'] = sha((ROOT/path).read_bytes()) if (ROOT/path).is_file() else None
            row['pathState'] = 'REVIEW_MOVE_OR_DELETE' if not row['currentBytesSha256'] else (
                'UNCHANGED' if row['currentBytesSha256']==hashes[path] else 'CHANGED')
    need(not git('status','--porcelain') and git('rev-parse','HEAD').decode().strip()==head,'source drift')
    args.out.mkdir(parents=True, exist_ok=False)
    result = dict(scope='STATIC_INDEX_ONLY',commit=head,tree=git('rev-parse',head+'^{tree}').decode().strip(),
                  routeSha256=sha(args.route.read_bytes()), workSha256=sha(args.work.read_bytes()),files={})
    for name,rows in [('history',history),('keys',work),('changes',prior+current)]:
        file = args.out/(name+'.jsonl')
        with file.open('x',encoding='utf-8') as out:
            for row in rows:
                print(json.dumps(row,ensure_ascii=False,sort_keys=True),file=out)
        result['files'][name]=dict(sha256=sha(file.read_bytes()),count=len(rows))
    (args.out/'receipt.json').write_text(json.dumps(result,indent=2)+'\n')
    print(json.dumps(result))


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    for field in ('rev34','app414','wave','work','route','out'):
        parser.add_argument('--'+field,required=True,type=Path)
    run(parser.parse_args())
