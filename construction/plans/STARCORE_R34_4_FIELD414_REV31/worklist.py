#!/usr/bin/env python3
"""Generate a private restart index from the plan. Never authorizes release."""
import argparse,csv,hashlib,json,re,tempfile
from pathlib import Path
from collections import Counter
from verify import rows,check
def require(ok,s):
    if not ok:raise ValueError(s)
def inventory():
    cards=re.findall(r'^\|(\d\d\.\d)\|',check('batches.md'),re.M)
    pairs=[('F'+x[:2],'item/'+x) for x in cards]
    for path,keys in [('checks',['报告键']),('metrics',['指标']),('objects',['组','对象']),('rules',['诊断']),
                      ('tasks',['任务']),('needs',['需求键']),('sections',['来源','章节键'])]:
        for r in rows(path+'.csv'):
            b=r.get('主查批') or 'F'+r['主责'][:2]
            pairs.append((b,'/'.join([path]+[r[k] for k in keys])))
    for i,b in enumerate(['07','07','07','08','07','05'],1):pairs.append(('F'+b,'recursion/G%02d'%i))
    require(len(pairs)==len(set(k for b,k in pairs))==463,'inventory')
    return dict((k,b) for b,k in sorted(pairs))
def template():
    return {'baseline':hashlib.sha256(check('SHA256SUMS').encode()).hexdigest(),
            'entries':[dict(key=k,batch=b,state='OPEN',cause='',next='',commit='',artifacts=[])
                       for k,b in inventory().items()]}
def audit(doc,root):
    original=template();required=inventory();found=set();first={};counts=Counter()
    require(doc['baseline']==original['baseline'],'plan changed, remap by key')
    for r in doc['entries']:
        k=r['key'];state=r['state'];b=r['batch']
        require(k not in found and required.get(k)==b and k in required,'unknown, duplicate or misrouted '+k)
        found.add(k)
        require(state in ('OPEN','ACTIVE','WAIT','FAILED','CHECKED'),'state '+k)
        counts[state]+=1
        if state!='CHECKED':
            if state!='OPEN':require(r['next'].strip() and r['cause'].strip(),'missing reason or next action '+k)
            old=first.get(b)
            if not old or old['state']=='WAIT' and state!='WAIT':first[b]=dict(key=k,state=state,next=r['next'])
        else:
            require(re.fullmatch('[0-9a-f]{40}',r['commit']) and r['cause'].strip(),'missing commit or finding '+k)
            roles={a['role'] for a in r['artifacts']}
            need={'positive','negative','readback'} if k.startswith(('item/','recursion/')) else {'readback'}
            require(roles>=need,'missing evidence role '+k)
        for a in r['artifacts']:
            p=Path(a['file'])
            require(not p.is_absolute() and '..' not in p.parts,'nonlocal path')
            path=(root/p).resolve()
            require(path.is_relative_to(root.resolve()) and path.is_file(),'absent proof '+k)
            with path.open('rb') as f:
                require(path.stat().st_size>0 and hashlib.file_digest(f,'sha256').hexdigest()==a['sha256'],'digest '+k)
    require(found==set(required),'dropped keys')
    return dict(scope='INDEX_AND_BYTES_ONLY',counts=dict(counts),firstByBatch=first)
def selftest():
    with tempfile.TemporaryDirectory() as s:
        root=Path(s);d=template()
        require(audit(d,root)['counts']=={'OPEN':463},'total')
        x=d['entries'][0];p=root/'fixture';p.write_bytes(b'dev fixture')
        def reject(doc):
            try:audit(doc,root)
            except ValueError:return
            raise ValueError('unexpected pass')
        reject(dict(d,entries=d['entries'][1:]))
        reject(dict(d,entries=d['entries']+[x]))
        x.update(state='CHECKED',cause='test',commit='1'*40)
        reject(d)
        x['artifacts']=[dict(role=role,file=p.name,sha256=hashlib.sha256(p.read_bytes()).hexdigest()) for role in ('positive','negative','readback')]
        require(audit(d,root)['counts'].get('CHECKED')==1,'fixture')
        p.write_bytes(b'changed');reject(d)
        print('INDEX_SELFTEST_OK')
if __name__=='__main__':
    ap=argparse.ArgumentParser(description=__doc__)
    mode=ap.add_mutually_exclusive_group(required=True)
    mode.add_argument('--new',type=Path);mode.add_argument('--check',type=Path);mode.add_argument('--selftest',action='store_true')
    ap.add_argument('--strict',action='store_true')
    args=ap.parse_args()
    if args.selftest:selftest()
    elif args.new:
        with args.new.open('x',encoding='utf8') as f:json.dump(template(),f,indent=2,ensure_ascii=False)
    else:
        result=audit(json.loads(args.check.read_text('utf8')),args.check.parent)
        print(json.dumps(result,indent=2,ensure_ascii=False))
        if args.strict and result['firstByBatch']:raise SystemExit(2)
