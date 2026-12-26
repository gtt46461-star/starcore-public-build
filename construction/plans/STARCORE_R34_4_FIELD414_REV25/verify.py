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
    print(len(names),'files, 351 commits, 27 items, 96 checks, 44 metrics, 16 rules, 165 objects. Plan integrity only.')
if __name__=='__main__':verify()
