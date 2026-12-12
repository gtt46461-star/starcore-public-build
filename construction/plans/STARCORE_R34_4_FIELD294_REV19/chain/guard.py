"""Bind the entire persisted prefix before a new build. Never sign, rebuild, or publish a predecessor."""
import argparse
import os
from pathlib import Path
import re
import sys
import tempfile

LOCKS = {'candidate.lock.json', 'published.lock.json'}

def need(ok, why):
    if not ok:
        raise ValueError('PREFIX19 ' + why)

def regular(p):
    need(not p.is_symlink() and p.is_file() and p.stat().st_size > 0, 'missing or linked ' + p.name)
    return p

def durable_lock(path, data):
    """Write data before exposing a write-once filename. No overwrite on competing writers."""
    need(path.name in LOCKS and data, 'empty or foreign lock')
    if path.name == 'candidate.lock.json' and not path.exists():
        need(not os.path.lexists(path.parent/'published.lock.json'), 'candidate absent under published lock')
    if not os.path.lexists(path):
        fd, tmp = tempfile.mkstemp(dir=path.parent, prefix='.pending-' + path.name + '-')
        try:
            with os.fdopen(fd, 'wb') as out:
                out.write(data)
                out.flush()
                os.fsync(out.fileno())
            try:
                os.link(tmp, path)
            except FileExistsError:
                pass
        finally:
            os.unlink(tmp)
    need(regular(path).read_bytes() == data, 'immutable lock mismatch ' + path.name)
    if os.name == 'posix':
        fd = os.open(path.parent, os.O_RDONLY | getattr(os,'O_DIRECTORY',0))
        try:
            os.fsync(fd)
        finally:
            os.close(fd)

def prefix(g, root, bind):
    """Check the prefix's original seals, receipts, artifact bytes and index. Not APK authentication."""
    pin = {k:bind[k] for k in ('planCommit','planSha256','contractSha256')}
    parent = receipt_hash = None
    source = g.BASE
    version = 577311296
    apks = set()
    for spec in g.catalog():
        w = spec['wave']
        if w == bind['repairWave']:
            need(g.canon(bind)==g.canon(g.binding(pin,w,parent)), 'predecessor digest '+w)
            return
        b = g.folder(root,w)
        candidate = regular(b/'candidate.json')
        receipt = regular(b/'receipt.json')
        current = g.load(candidate)
        job = g.load(receipt)
        need('publishedReadback' not in current, 'publication in candidate '+w)
        g.phase_match(current,job)
        ident = job['identity']
        prev = job['previous']
        need(ident['wave']==w and prev['source']==source and ident['source']!=source and
             re.fullmatch('[0-9a-f]{40}',ident['source']) and ident['signer']==g.legacy.SIGNER and
             type(ident['version']) is int and ident['version']>version and ident['apk'] not in apks and
             job['apk']['sha256']==ident['apk'], 'release sequence '+w)
        if receipt_hash is not None:
            need(prev['receiptSha256']==receipt_hash, 'previous receipt '+w)
        # This reopens the local copies of the published APK, install ZIP and candidate bytes only.
        g.legacy.check_delivery(b,job)
        rows = g.lines(regular(b/'cases.jsonl'))
        g.exact(spec['cases'],rows)
        keys = [x['id'] for x in job['cards']]
        need(len(keys)==len(set(keys)) and set(keys)==set(spec['cards']), 'card inventory '+w)
        lock = regular(b/'candidate.lock.json')
        stamp = g.load(lock)
        need(re.fullmatch('[0-9a-f]{40}',stamp['sourceTree']), 'source tree '+w)
        check = dict(binding=g.binding(pin,w,parent),sourceTree=stamp['sourceTree'],identity=ident,
                     candidate=g.digest(candidate),changes=g.digest(regular(b/'changes.json')),
                     cases=g.sha(g.canon(sorted(rows,key=lambda x:(x['id'],x['kind'])))),
                     preservation=g.digest(regular(b/'preservation13.json')))
        need(g.canon(check)==lock.read_bytes(), 'candidate stamp '+w)
        published = regular(b/'published.lock.json')
        seal = dict(candidateLock=g.digest(lock),receipt=g.digest(receipt),wave=w,parentReceipt=parent)
        need(g.canon(seal)==published.read_bytes(), 'publication seal '+w)
        parent = g.sha(g.canon(seal))
        receipt_hash = seal['receipt']
        source = ident['source']
        version = ident['version']
        apks.add(ident['apk'])
    raise ValueError('unknown wave')

def read_only_replay(g, args, bind):
    """Do not let g.chain recreate a missing final lock when inspecting published predecessors."""
    old = g.frozen
    def readonly(path, data):
        need(regular(path).read_bytes()==data,'published predecessor changed')
    try:
        g.frozen = readonly
        before = g.previous(args.wave)
        a = argparse.Namespace(**{**vars(args),'wave':before,'mode':'published'})
        outcome = g.chain(a)
        results = outcome['results']
        need(len(results)==int(before[1:]) and results[-1]['wave']==before and
             results[-1]['publishedLock']==bind['parentReceipt'],'full replay mismatch')
    finally:
        g.frozen = old

def install(g):
    """Call once before the existing g.main(). Existing verification phases stay in force."""
    if getattr(g,'_prefix19',False):
        return
    original_main, original_freeze = g.main, g.frozen
    def freeze(path, data):
        if path.name in LOCKS:
            return durable_lock(path,data)
        return original_freeze(path,data)
    def main():
        result = original_main()
        if 'repairWave' not in result or 'transportStage' not in result:
            return result
        p=argparse.ArgumentParser(add_help=False)
        p.add_argument('mode'); p.add_argument('wave')
        for arg in ('evidence','source','plan-repo','build-tools','field-dir'):
            p.add_argument('--'+arg,type=Path)
        p.add_argument('--plan-commit')
        args=p.parse_args(sys.argv[1:])
        need(args.mode=='binding' and args.wave==result['repairWave'],'binding command')
        prefix(g,args.evidence,result)
        if args.wave!='W01' and args.source and args.build_tools:
            read_only_replay(g,args,result)
        return result
    g.frozen=freeze
    g.main=main
    g._prefix19=True
