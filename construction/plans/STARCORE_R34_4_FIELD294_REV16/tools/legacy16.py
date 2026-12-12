"""Controlled tests on the production R929 class and one historical development segment."""
import argparse,json,subprocess,tempfile,hashlib,datetime
from pathlib import Path
def run(src,field):
    j=src/'app/src/main/java/com/ethk3/novaonepro'
    old=j/'DeepModelFamilyR929.java'
    tables={t['table']:t['rows'] for t in json.loads((field/'DIAGNOSTIC_SCOPE.json').read_bytes())['recentEvidence']}
    def ix(r):
        v=r['issue'];return datetime.date.fromisoformat(v[:8]).toordinal()*1440+int(v[8:])
    segments=[]
    for r in sorted(tables['draws'],key=ix):
        if sorted(int(r['n'+str(i)]) for i in range(1,11))!=list(range(1,11)) or int(r['dirty']):raise ValueError('draw')
        if not segments or ix(r)!=ix(segments[-1][-1])+1:segments.append([])
        segments[-1].append(r)
    group=max(segments,key=len)
    late=0;lines=[]
    for prev,r in zip(group,group[1:]):
        h=hashlib.sha256(('PREV_N1|'+prev['issue']+'|'+prev['n1']).encode()).hexdigest()
        late+=int(int(prev['first_seen_at'])>=int(r['open_time']))
        lines.append(' '.join([r['issue'],prev['n1'],r['n1'],h]))
    with tempfile.TemporaryDirectory() as d:
        subprocess.run(['javac','-encoding','UTF-8','-d',d,old,j/'PitFeatureDagR929.java',Path(__file__).with_name('LegacyProbe16.java')],check=True)
        s=subprocess.check_output(['java','-cp',d,'com.ethk3.novaonepro.LegacyProbe16'],input=('\n'.join(lines)+'\n').encode()).decode().splitlines()
        a,b,c,k,z=s[0].split()
        n,held,hits,changed,denied,updates=map(int,s[1].split())
    return dict(scope='EXPLORATORY_HISTORICAL_ORDER_ONLY_NOT_AS_OF_OR_FUTURE',oldClassSha256=hashlib.sha256(old.read_bytes()).hexdigest(),
        permutation=[a,b],syntheticSeeds=100,sameIdDifferentTargetSilentlySkipped=int(c),differentTargetSameStateAndEncoding=int(k),
        sameFutureUpdatesDifferentPredictions=int(z),segmentCount=len(segments),longest=len(group),
        trainingExamples=n,afterFirst400=held,topThree=hits,priorNotSeenBeforeTarget=late,encodedChanged=changed,
        rejectedCurrentIssue=denied,updates=updates)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ['source','field']:p.add_argument('--'+k,type=Path,required=True)
    a=p.parse_args();print(json.dumps(run(a.source,a.field),indent=2,sort_keys=True))
