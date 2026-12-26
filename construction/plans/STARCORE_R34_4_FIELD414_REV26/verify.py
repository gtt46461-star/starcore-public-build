"""Offline inventory, cross-links and arithmetic checks. No app acceptance."""
from collections import Counter
from pathlib import Path
import csv,hashlib,json,re
root=Path(__file__).resolve().parent
def must(x,s):
    if not x:raise SystemExit('FAILED '+s)
def check(x):return (root/x).read_text('utf8')
def rows(path,delimiter=','):
    with (root/path).open('r',encoding='utf-8',newline='') as f:return list(csv.DictReader(f,delimiter=delimiter))
def verify():
    names=set()
    for entry in check('SHA256SUMS').splitlines():
        h,n=entry.split('  ',1)
        must(n==Path(n).name and n not in names and not (root/n).is_symlink() and hashlib.sha256((root/n).read_bytes()).hexdigest()==h,n)
        names.add(n)
    must(names=={p.name for p in root.iterdir() if p.is_file() and p.name!='SHA256SUMS'},'inventory')
    for n in names:
        if n.endswith('.md'):
            for ref in re.findall(r'\]\(([^)]+)\)',check(n)):
                must(ref.startswith('https://') or ref.split('#')[0] in names,ref)
        if n.endswith('.py'):compile(check(n),n,'exec')
        if n.endswith('.json'):json.loads(check(n))
    data=rows('commits.tsv','\t')
    must(len(data)==351==len({r['commit'] for r in data}) and all(x['parent1']==y['commit'] for x,y in zip(data,data[1:])), 'parents')
    must(data[0]['commit']=='e60d20a39ad3fcd6173761779d892e885d47242a' and data[-1]['parent1']=='3d1743718be7905fd700856f6a336e26afe9f7c9','range')
    must(Counter(r['wave'] for r in data)=={'W%02d'%n:c for n,c in enumerate((2,1,1,3,4,53,42,46,61,138),1)},'waves')
    batches={'F%02d'%i for i in range(1,11)}
    cards=re.findall(r'^\|(\d\d\.\d)\|',check('batches.md'),re.M)
    must(len(cards)==len(set(cards))==27 and {'F'+v[:2] for v in cards}==batches,'batches')
    for file,count,key in [('checks',96,'报告键'),('metrics',44,'指标'),('objects',165,'对象'),('rules',16,'诊断')]:
        rs=rows(file+'.csv')
        must(len(rs)==len({(x.get('组'),x[key]) for x in rs})==count,file)
        must(all(x['主查批'] in batches and None not in x for x in rs),file+' route')
    q=json.loads(check('quality.json'));d=json.loads(check('lab.json'));r=json.loads(check('runtime.json'))
    must(Counter(a['414健康'] for a in rows('checks.csv'))==q['health96'],'health')
    must(Counter(a['414测量'] for a in rows('metrics.csv'))==q['measurement44'],'measurements')
    a=rows('objects.csv')
    must(Counter(x['组'] for x in a)==dict(capabilities=82,matrices=20,legacyCharts=29,researchCharts=18,logicalTables=16),'objects')
    must(sum(int(x['当前帧']) for x in a if x['组']=='researchCharts')==53 and all(x['精确消费']=='0' for x in a if x['组']=='researchCharts'),'charts')
    must(q['checked414']['N']==209 and q['checked414']['hits']==63 and d['later']==1165,'counts')
    must(sum(r['tasks_in_retained_draws'].values())==5000 and sorted(x['bound_suffix'] for x in r['pit'].values())==[12,13],'cohort')
    more=rows('tasks.csv');ns=rows('needs.csv');ss=rows('sections.csv')
    for seq,count,ks in ((more,47,['任务']),(ns,8,['需求键']),(ss,54,['来源','章节键'])):
        must(len(seq)==len(set(tuple(row[k] for k in ks) for row in seq))==count,'new scope')
        must(all(row['主责'] in cards and row.get('联验',row['主责']) in cards and None not in row for row in seq),'detail route')
    must(Counter((row['受阻标记'],row['未运行标记']) for row in more)=={('1','0'):31,('0','1'):12,('1','1'):4},'intersection')
    must(all(row['正测'] and row['反测'] and row['可授权正式']=='0' for row in ns),'no implied authority')
    rs=[row for row in ss if row['来源']=='R26_REPORT']
    must(len(rs)==45 and [sum(int(x[v] or 0) for x in rs) for v in ('子项数','INSUFFICIENT','OBSERVED','PARTIAL','NOT_DEPLOYED')]==[291,229,60,1,1],'signal counts')
    must(len(re.findall(r'^### G0[1-6]　',check('recursion_owners.md'),re.M))==6,'recursion')
    from worklist import inventory
    must(len(inventory())==463,'restart index')
    from preflight import design
    import math
    p=json.loads(check('preflight.json'));v=design()
    must(p['windows']['24']['visible']==2463 and p['windows']['3400']['endpoints']==0 and p['segments']==29,'runs')
    must(v['signal_min']==18 and v['null_max']==4 and math.isclose(v['ideal_pass_upper'],p['design']['ideal_pass_upper'],rel_tol=1e-10),'bound')
    rt=json.loads(check('runtime_delta.json'))
    must(rt['414_settled']==rt['414_projection']['LEARNING_PENDING']==rt['414_BRIDGE']['RETRY_attempts_0']==209
         and rt['414_ROLLING']['RETRY_attempts_0']==206 and len(rt['414_verified_rolling_receipts'])==3,'feedback')
    ev=json.loads(check('evolution.json'));prev=None
    def fingerprint(x):
        return hashlib.sha256(json.dumps(x,sort_keys=True,separators=(',',':')).encode()).hexdigest()
    must(ev['production_promotions']==0 and len(ev['rounds'])==3,'sandbox scope')
    for i,g in enumerate(ev['rounds']):
        must(g['epoch']==i+1 and (g['fit'],g['select'],g['review'],g['review_late_asof_next'])==(420,200,200,0),'round')
        must(g['written_budget']==fingerprint(g['proposed']) and g['proposed']['previous']==g['read_budget'],'budget digest')
        if prev:
            must(prev['written_budget']==g['read_budget'] and prev['proposed']['pool']==g['pool'] and prev['proposed']['weights']==g['weights'],'next use')
        for side in ('fixed','adaptive'):
            branch=g[side]
            must(sum(branch['draws'])==sum(branch['fates'].values())==120 and sum(branch['paired_by_op'])==branch['fates']['paired'],'slots')
        pair=g['paired_review']
        must(pair['gained']-pair['lost']==g['adaptive']['review']['hits']-g['fixed']['review']['hits'],'paired')
        must(g['changed_draws']==[0,16,37][i] and (pair['gained'],pair['lost'])==[(0,0),(47,42),(39,41)][i],'lab baseline')
        prev=g
    print(len(names)+1,'files including manifest, 351 commits, 27 items, 463 keys, 291 submetrics, 3 sandbox rounds. Plan only.')
if __name__=="__main__":verify()
