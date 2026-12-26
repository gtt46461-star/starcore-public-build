#!/usr/bin/env python3
"""Rev29 工程回执交叉检查。只读应用 Git 与本地证据，不执行证据中的命令。"""
import argparse
from collections import Counter, defaultdict
import copy
import functools
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import subprocess
import sys
import tempfile

BASE = 'e60d20a39ad3fcd6173761779d892e885d47242a'
ROLES = {'positive':'PASS', 'negative':'REJECTED', 'consume':'CONSUMED',
         'readback':'MATCH', 'before':'REPRODUCED'}
BATCHES = tuple(f'F{i:02d}' for i in range(1,11))


def need(ok, why):
    if not ok:
        raise ValueError(why)


def unique(pairs):
    d = dict(pairs)
    need(len(d)==len(pairs), 'JSON重复字段')
    return d


def parse(raw):
    return json.loads(raw, object_pairs_hook=unique)


def text(x):
    return isinstance(x,str) and x.strip().upper() not in ('','TODO','TBD','NA','N/A','UNKNOWN','-')


def local(root, name):
    p = PurePosixPath(name)
    need(p.parts and not p.is_absolute() and '..' not in p.parts and str(p)==name, '非本地相对路径')
    f = root / name
    need(f.resolve() == f and f.is_file() and f.stat().st_size>0, '原件为空、缺失或存在链接 '+name)
    return f


def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def git(app, *args):
    p = subprocess.run(['git','--no-replace-objects','-C',str(app),*args],capture_output=True)
    need(p.returncode==0,'Git 核验失败 '+args[0])
    return p.stdout


class Source:
    def __init__(self, app, base):
        self.app, self.base = app, base
        self.head = git(app,'rev-parse','HEAD').decode().strip()
        self.commit(self.head)

    @functools.cache
    def commit(self, sha):
        need(isinstance(sha,str) and re.fullmatch('[a-f0-9]{40}',sha), '提交格式不符')
        need(git(self.app,'cat-file','-t',sha)==b'commit\n','不是提交')
        for x,y in [(self.base,sha),(sha,self.head)]:
            git(self.app,'merge-base','--is-ancestor',x,y)

    @functools.lru_cache(maxsize=24)
    def blob(self, commit, path):
        need(re.fullmatch(r'[A-Za-z0-9_./+@-]+',path) and
             not path.startswith(('-', '/')) and '..' not in path.split('/'), '源码路径不合规')
        entry = git(self.app,'ls-tree',commit,'--',path)
        need(entry.startswith((b'100644 blob ',b'100755 blob ')), '须为版本库普通文件 '+path)
        return git(self.app,'cat-file','blob',commit+':'+path)

    def check_item(self, row):
        c = row['commit']
        mode = row['mode']
        need(mode in ('FIX','KEEP'),'子项须标 FIX 或 KEEP')
        entry, consumer, test = row['entry'], row['consumer'], row['test']
        for anchor in (entry,consumer,test):
            path, symbol = anchor.rsplit('#',1)
            need(text(symbol) and symbol.encode() in self.blob(c,path), '找不到声明锚点 '+anchor)
            if anchor==test:
                need(path.endswith(('.java','.kt','.py','.sh','.cpp','.kts','.c')) and
                     ('test' in path.lower() or path.startswith(('verification/','tools/','scripts/','engineering/'))),
                     '测试入口无效')
            else:
                need(path.startswith(('app/src/main/','tools/','scripts/','gradle/','ci/','engineering/'))
                     or path in ('app/build.gradle','build.gradle'), '生产入口路径无效')
                need(path.endswith(('.java','.kt','.py','.gradle','.kts','.cpp','.c','.h','.xml','.sh')), '需定位生产代码')
        need(len({entry,consumer,test})==3,'调用、消费和测试入口重复')
        if mode=='KEEP':
            need(text(row.get('preserved')), '缺保留理由与同版实现说明')
            return
        prev = row['before']
        self.commit(prev)
        git(self.app,'merge-base','--is-ancestor',prev,c)
        touched = set(git(self.app,'diff','--no-ext-diff','--no-renames','--diff-filter=AM','--name-only','-z',
                          prev,c,'--').decode().split('\0'))-{''}
        anchors = {a.rsplit('#',1)[0] for a in (entry,consumer)}
        need(anchors & touched, '修前到修后未变更所列生产入口或消费者')
        need(isinstance(row['files'],list) and set(row['files'])<=touched and
             anchors & set(row['files']), '需列出实际新增或修改的生产文件')


def table(doc, template):
    needed = {r['key']:r['batch'] for r in template['entries']}
    rows = {r['key']:r for r in doc['entries']}
    need(doc['baseline']==template['baseline'] and len(rows)==len(doc['entries']) and
         {k:r['batch'] for k,r in rows.items()}==needed, '方案、键、批次或唯一性不符')
    return rows


@functools.lru_cache(maxsize=1)
def probes():
    from verify import rows
    result=defaultdict(set)
    for case in rows('cases28.csv')+rows('cases29.csv')+rows('cases30.csv')+rows('cases31.csv')+rows('cases32.csv')+rows('cases33.csv')+rows('cases34.csv'):
        result['item/'+case['工单']].add(case['编号'])
    for case in rows('mechanisms.csv')+rows('blueprints.csv'):
        h=case['机制']
        result['item/07.2' if h in ('H19','H20','H32') else 'item/05.3'].add(h)
    return dict(result)


def index(doc, root, trace, output, template):
    rows = table(doc, template)
    need(output.parent.resolve()==root,'新索引须与工单同目录')
    f = local(root,trace)
    seal = digest(f)
    used = defaultdict(set)
    hashes = {}
    with f.open('rb') as stream:
        for n,line in enumerate(stream,1):
            t = parse(line)
            k,role = t['key'],t['role']
            probe=t.get('probe','')
            need(probe=='' or probe in probes().get(k,set()),'子用例主责不符 '+k)
            need(role in ROLES and (probe,role) not in used[k],'未知或重复角色 '+k)
            used[k].add((probe,role))
            row=rows[k]
            need(row['state']!='CHECKED','已核键不可覆盖 '+k)
            raw=local(root,t['raw'])
            need(raw!=f,'不能自引')
            if raw not in hashes:
                hashes[raw]=digest(raw)
            refs=(row.setdefault('probes',{}).setdefault(probe,[]) if probe else row['artifacts'])
            need(not any(x['role']==role for x in refs),'已有相同角色，另存重验版本 '+k)
            refs.append(dict(role=role,file=trace,line=n,sha256=seal,
                                         raw_sha256=hashes[raw]))
    need(used,'无回执')
    with output.open('x',encoding='utf8') as out:
        json.dump(doc,out,ensure_ascii=False,indent=2)
    return dict(indexed=len(used),scope='INDEX_ONLY_NO_STATE_CHANGE')


def audit(doc, template, root, app, batch=None, base=BASE, final=False):
    rows=table(doc,template)
    src=Source(app,base)
    used=set()
    pending=defaultdict(list)
    applicable=[r for r in rows.values() if not batch or r['batch']==batch]
    modes=Counter()
    allstates=Counter(r['state'] for r in applicable)

    @functools.cache
    def seal(p):
        return digest(p)

    @functools.lru_cache(maxsize=8)
    def traces(f):
        return f.read_bytes().splitlines()

    @functools.lru_cache(maxsize=12)
    def offsets(f):
        result = []
        with f.open('rb') as data:
            while True:
                pos = data.tell()
                if not data.readline():
                    break
                result.append(pos)
        return result

    def read_proofs(row, roles, probe=""):
        key=row['key']
        result={}
        refs=row['probes'][probe] if probe else row['artifacts']
        for ref in refs:
            role=ref['role']
            need(role in roles and role not in result,'角色错配或重复 '+key)
            path=local(root,ref['file'])
            n=ref['line']
            need(seal(path)==ref['sha256'] and type(n)==int and n>0,'回执摘要或行号 '+key)
            t=parse(traces(path)[n-1])
            need(t.get('probe','')==probe,'子用例标签不匹配 '+key+' '+probe)
            result[role]=t
            target=row['before'] if role=='before' else row['commit']
            need((t['key'],t['role'],t['commit'],t['result'])==(key,role,target,ROLES[role]),
                 '键、角色、实测提交或结论错配 '+key)
            need(all(text(t[i]) for i in ('run','case','object','actor','command','actual','expected')),
                 '缺实测字段 '+key)
            need((t['expected']==t['actual'])==(role!='before'), '断言和值不符 '+key)
            f=local(root,t['raw'])
            need(f!=path and seal(f)==ref['raw_sha256'],'回执自引或原件摘要不符 '+key)
            pos=t['line']
            need(type(pos)==int and pos>0,'原件行号')
            with f.open('rb') as data:
                data.seek(offsets(f)[pos-1])
                raw=data.readline().strip()
            identity=hashlib.sha256(raw).digest()
            need(t['object'].encode() in raw and t['actual'].encode() in raw and identity not in used,
                 '原件行缺对象或实测值，或重复引用同一行 '+key)
            if probe:
                need(probe.encode() in raw.split(), '原件缺独立用例标记 '+probe)
            used.add(identity)
        need(set(result)==roles,'角色不全 '+key)
        if 'positive' not in result:
            return
        p,q,c,r=(result[i] for i in ('positive','negative','consume','readback'))
        need(p['case']!=q['case'] and p['actual']!=q['actual'],'正反例未区分 '+key)
        need(all((t['object'],t['run'])==(p['object'],p['run']) for t in (r,c)),
             '生产与消费对象或运行不一致 '+key)
        need(p['actual']==r['actual'] and len({p['actor'],r['actor'],c['actor']})==3,
             '独立读回不一致或角色同源 '+key)
        need(all(result['readback']['raw']!=t['raw'] and seal(local(root,r['raw']))!=seal(local(root,t['raw']))
                 for t in (p,c)), '读回应有独立原件 '+key)
        if 'before' in result:
            old=result['before']
            need((old['case'],old['expected'])==(p['case'],p['expected']) and old['run']!=p['run'],
                 '修前失败与修后正例不可比 '+key)
        if key.startswith('item/'):
            need((p['actor'],c['actor'])==(row['entry'],row['consumer']),'实测入口与代码不一致 '+key)

    for row in applicable:
        key=row['key']
        status=row['state']
        need(status in ('OPEN','ACTIVE','WAIT','FAILED','CHECKED'),'状态无效 '+key)
        if status!='CHECKED':
            need(status=='OPEN' or text(row['cause']) and text(row['next']), '缺断点或下一步 '+key)
            pending[row['batch']].append([key,status])
            continue
        try:
            need(text(row['cause']), '缺原因')
            src.commit(row['commit'])
            if final:
                need(row['commit']==src.head,'联合验收须重测当前HEAD')
            roles={'readback'}
            if key.startswith(('item/','recursion/')):
                roles|={'positive','negative','consume'}
            if key.startswith('item/'):
                src.check_item(row)
                modes[row['mode']]+=1
                if row['mode']=='FIX':
                    roles.add('before')
            else:
                target=rows[row['parent']]
                need(target['key'].startswith('item/') and target['batch']==row['batch'],
                     '父工单不属于本批')
                if target['state']=='CHECKED':
                    need(target['commit']==row['commit'],'子项和关联键实测提交不同')
            read_proofs(row,roles)
            expected=probes().get(key,set())
            need(isinstance(row.get('probes',{}),dict) and set(row.get('probes',{}))==expected,'子用例缺失或多余 '+key)
            for probe in sorted(expected):
                read_proofs(row,{'positive','negative','consume','readback'},probe)
        except (ValueError,KeyError,IndexError,TypeError,OSError) as error:
            raise ValueError(key+' '+str(error)) from error
    retest_only=not batch and not modes['FIX']
    dirty=bool(git(app,'status','--porcelain'))
    ready=not pending and not retest_only and not (final and dirty)
    first={b:next((x for x in seq if x[1]!='WAIT'),seq[0]) for b,seq in pending.items()}
    return dict(scope='ENGINEERING_EVIDENCE_CROSSCHECK_ONLY',selection=batch or 'ALL',
                state='CROSSCHECK_OK' if ready else 'INCOMPLETE',keys=len(applicable),
                modes=dict(modes),counts=dict(allstates),firstPending=first,
                probeCases=sum(len(probes().get(r['key'],())) for r in applicable if r['state']=='CHECKED'),
                onlyRetest=retest_only,dirty=dirty,head=src.head,requireHead=final,
                device='NOT_ASSESSED',statistics='NOT_ASSESSED',release='NOT_ASSESSED',real='NOT_ASSESSED')


def selftest(template):
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp).resolve()
        app=root/'appgit'
        app.mkdir()
        git(app,'init','-q')
        java='app/src/main/java/Demo.java'
        test='app/src/test/java/DemoTest.java'
        for f in (java,test):
            (app/f).parent.mkdir(parents=True,exist_ok=True)
        (app/test).write_text('class DemoTest { void check(){} }')
        def save(n):
            (app/java).write_text('class Demo { int put(){return %d;} int use(){return put();} }'%n)
            git(app,'add','.')
            git(app,'-c','user.name=Fixture','-c','user.email=fixture@example.invalid',
                '-c','commit.gpgsign=false','-c','core.hooksPath=/dev/null','commit','-qm','fixture')
            return git(app,'rev-parse','HEAD').decode().strip()
        before,after=save(0),save(1)
        doc=copy.deepcopy(template)
        rows=table(doc,template)
        samples=[]
        pos='item/01.1'
        for k,row in rows.items():
            row.update(commit=after,cause='isolated selftest',parent='item/'+row['batch'][1:]+'.1')
            roles=['readback']
            if k.startswith(('item/','recursion/')):
                roles+=['positive','negative','consume']
            if k.startswith('item/'):
                row.update(mode='KEEP',entry=java+'#put',consumer=java+'#use',test=test+'#check',
                           preserved='regression test on owned commit')
            if k==pos:
                row.update(mode='FIX',before=before,files=[java])
                roles.append('before')
            for role in roles:
                val={'before':'0','consume':'used','negative':'refused'}.get(role,'1')
                name='reader.log' if role=='readback' else 'owner.log'
                actor={'positive':java+'#put','consume':java+'#use'}.get(role,role)
                with (root/name).open('a',encoding='utf-8') as f:
                    f.write(k+' '+role+' '+val+'\n')
                samples.append(dict(key=k,role=role,commit=before if role=='before' else after,
                                    run='old' if role=='before' else 'new',case='bad' if role=='negative' else 'normal',
                                    object=k,actor=actor,result=ROLES[role],command='fixture',
                                    expected='1' if role=='before' else val,actual=val,raw=name))
        for t in list(samples):
            if t['role']=='before':
                continue
            for probe in sorted(probes().get(t['key'],())):
                with (root/t['raw']).open('a',encoding='utf-8') as f:
                    print(t['key'],probe,t['role'],t['actual'],file=f)
                samples.append(dict(t,probe=probe))
        lines=Counter()
        with (root/'test.jsonl').open('w',encoding='utf8') as f:
            for t in samples:
                lines[t['raw']]+=1
                t['line']=lines[t['raw']]
                print(json.dumps(t),file=f)
        output=root/'indexed.json'
        index(doc,root,'test.jsonl',output,template)
        doc=parse(output.read_bytes())
        rows=table(doc,template)
        for row in rows.values():
            row['state']='CHECKED'
        def run(batch=None):
            return audit(doc,template,root,app,batch,base=before,final=True)
        need(run()['state']=='CROSSCHECK_OK','正例失败')
        other=rows['item/02.1']
        other['state']='OPEN'
        need(run('F01')['state']=='CROSSCHECK_OK' and run()['state']=='INCOMPLETE','分批隔离失败')
        other['state']='CHECKED'
        def reject(obj,key,value):
            original=obj[key]
            obj[key]=value
            try:
                run('F01')
            except (ValueError,KeyError,IndexError):
                return
            finally:
                obj[key]=original
            raise ValueError('反例未拒绝 '+key)
        row=rows[pos]
        reject(row,'probes',{})
        reject(row,'probes',{'C02':row['probes']['C01']})
        reject(row['probes']['C01'][0],'line',row['artifacts'][0]['line'])
        reject(row['probes']['C01'][0],'raw_sha256','0'*64)
        reject(row,'commit','1'*40)
        reject(row,'before',after)
        reject(row,'files',['README.md'])
        reject(row,'entry',java+'#missingMethod')
        reject(row,'artifacts',row['artifacts'][:-1])
        reject(row['artifacts'][0],'line',row['artifacts'][1]['line'])
        reject(row['artifacts'][0],'raw_sha256','0'*64)
        repeated=[dict(row['artifacts'][0],role=role) for role in ROLES]
        reject(row,'artifacts',repeated)
        # A newly sealed wrapper around one copied record is still invalid.
        copy_rows=copy.deepcopy(samples)
        selected=next(t for t in copy_rows if t['key']==pos and t['role']=='readback')
        selected.update(raw='owner.log',line=next(t['line'] for t in samples
                                                   if t['key']==pos and t['role']=='positive'))
        copy_path=root/'copied.jsonl'
        copy_path.write_text(''.join(json.dumps(t)+'\n' for t in copy_rows))
        refs=[dict(a,file=copy_path.name,sha256=digest(copy_path),
                   raw_sha256=digest(root/copy_rows[a['line']-1]['raw'])) for a in row['artifacts']]
        reject(row,'artifacts',refs)
        return {'scope':'ISOLATED_FIXTURE_ONLY','full':len(rows),'negative':13,'probeCases':run()['probeCases'],'batchIsolation':True}


def main():
    import worklist
    ap=argparse.ArgumentParser(description=__doc__)
    mode=ap.add_mutually_exclusive_group(required=True)
    mode.add_argument('--selftest',action='store_true')
    mode.add_argument('--check',type=Path)
    ap.add_argument('--app',type=Path)
    ap.add_argument('--batch',choices=BATCHES)
    ap.add_argument('--final',action='store_true')
    ap.add_argument('--index',help='追加索引的私有 JSONL 相对文件名')
    ap.add_argument('--output',type=Path)
    args=ap.parse_args()
    template=worklist.template()
    if args.selftest:
        result=selftest(template)
    else:
        root=args.check.resolve().parent
        doc=parse(args.check.read_bytes())
        if args.index:
            need(args.output and not args.final and not args.batch,'索引模式须给 --output，不能兼作验收')
            result=index(doc,root,args.index,args.output,template)
        else:
            need(args.app and not args.output,'须给 --app')
            result=audit(doc,template,root,args.app,args.batch,final=args.final)
    print(json.dumps(result,indent=2,ensure_ascii=False))
    return 2 if result.get('state')=='INCOMPLETE' else 0


if __name__=='__main__':
    try:
        sys.exit(main())
    except (ValueError,KeyError,TypeError,IndexError,OSError) as err:
        sys.exit('INVALID_EVIDENCE '+str(err))
