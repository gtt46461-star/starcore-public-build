import csv
import hashlib
import io
import json
import math
from pathlib import Path
import struct

root = Path(__file__).resolve().parent
dossier = json.loads(Path('/workspace/shared/STARCORE-B06-三项历史策略计算图.json').read_bytes())
host = Path('/workspace/r344-state/construction/execution/R344_REV4/B06/host')
source = '05e09c2bf3319f0bd67704c9abd671f905086714'
out = Path('/workspace/shared/STARCORE-B06-历史策略逐期验证.csv')
rows = []
models = {}
issue_sets = []
def utf_ascii(stream):
    size, = struct.unpack('>H',stream.read(2))
    data = stream.read(size)
    assert len(data)==size
    return data.decode('ascii')

for asset in dossier['strategies']:
    id = asset['inputSha256']
    line, = [x for x in (root/(id+'.log')).read_text().splitlines() if x.startswith('DEVELOPMENT_VALIDATION|')]
    m = dict(x.split('=',1) for x in line.split('|')[1:])
    tape = (root/(id+'.tape')).read_bytes()
    original = dict(x.split('=',1) for x in (host/('v261-'+id+'.log')).read_text().strip().split('|')[1:])
    assert m['source']==original['source']==source and m['input']==id and m['protocol']==asset['protocolHash']
    assert hashlib.sha256(tape).hexdigest()==m['tape']==original['validationTape']==asset['hostRun']['validationTape']
    stream=io.BytesIO(tape)
    data=[]
    for _ in range(int(m['rows'])):
        issue=utf_ascii(stream)
        features=utf_ascii(stream)
        probabilities=struct.unpack('>10d',stream.read(80))
        actual=stream.read(1)[0]
        assert len(features)==64 and 0<=actual<10 and all(0<=q<=1 for q in probabilities)
        assert abs(math.fsum(probabilities)-1)<1e-6
        top=sorted(range(10),key=lambda i:(-probabilities[i],i))[:3]
        ce=-math.log(max(1e-15,probabilities[actual]))
        brier=math.fsum((q-(i==actual))**2 for i,q in enumerate(probabilities))/10
        data.append((issue,int(actual in top),ce,brier))
        rows.append([asset['family'],issue,features,*probabilities,*[i+1 for i in top],actual+1,int(actual in top),ce,brier])
    assert stream.read()==b'' and len(data)==120
    issues=[d[0] for d in data]
    assert issues==sorted(set(issues)) and (issues[0],issues[-1])==(asset['protocol']['validationFirst'],asset['protocol']['validationLast'])
    hits=sum(d[1] for d in data)
    ce=math.fsum(d[2] for d in data)/len(data)
    brier=math.fsum(d[3] for d in data)/len(data)
    assert hits==int(m['hits']) and abs(ce-float(m['ce']))<1e-12 and abs(brier-float(m['brier']))<1e-12
    blocks=[dict(first=data[j][0],last=data[j+29][0],n=30,hits=sum(x[1] for x in data[j:j+30])) for j in range(0,len(data),30)]
    models[asset['family']]=dict(tape=m['tape'],input=id,protocol=m['protocol'],validationRows=len(data),hits=hits,top3Rate=hits/len(data),crossEntropy=ce,brier=brier,blocks=blocks)
    issue_sets.append(set(issues))
with out.open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f);w.writerow(['模型','期号','特征输入哈希',*[f'号码{i}预测概率' for i in range(1,11)],'第一名','第二名','第三名','实际号码','前三命中','交叉熵','Brier十维均值']);w.writerows(rows)
report=dict(source=source,scope='ARCHIVED_DEVELOPMENT_VALIDATION',quality='NATURAL_FUTURE_NOT_ASSESSED',naturalFutureCount=None,units='Each strategy has a separate 120-issue chronological development window',distinctHistoricalIssues=len(set.union(*issue_sets)),overlapAcrossAll=len(set.intersection(*issue_sets)),csvSha256=hashlib.sha256(out.read_bytes()).hexdigest(),models=models)
(root/'verified.json').write_text(json.dumps(report,indent=2)+'\n')
for name,x in models.items():print(name,x['hits'],x['validationRows'],round(x['crossEntropy'],5),round(x['brier'],6),[b['hits'] for b in x['blocks']])
print('distinct issues', report['distinctHistoricalIssues'],'shared',report['overlapAcrossAll'])
