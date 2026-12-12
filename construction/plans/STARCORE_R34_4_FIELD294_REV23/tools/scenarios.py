"""Deterministic minimum scenario identities. Only pinned outcomes are machine-fixed."""
from pathlib import Path
import json,csv,itertools
P=Path(__file__).resolve().parents[1]
OLD=P.with_name(P.name[:-2]+'22')
def get(root,s):return json.loads((root/'audit'/(s+'.json')).read_bytes())
def build():
    inventory=P.with_name(P.name[:-2]+'16')/'audit/objects16.tsv'
    with inventory.open(encoding='utf8') as f: rows=[r['key'] for r in csv.DictReader(f,delimiter='\t')]
    def objects(*names):return [r for r in rows if r.split('/')[1] in names]
    def combine(*xs):return ['|'.join(map(str,c)) for c in itertools.product(*xs)]
    work=get(OLD,'work22')
    out={}
    def add(n,field,keys,pinned=None):
        k='A%02d'%n
        ids=sorted(keys.split() if type(keys)==str else keys)
        if len(ids)<work[k]['minimum'] or len(ids)!=len(set(ids)):raise ValueError(k)
        if not set(pinned or {})<=set(ids):raise ValueError(k)
        out[k]=dict(wave=work[k]['wave'],measure=work[k]['measure'],field=field,ids=ids,pinned=pinned or {})
    add(1,'buildIdentity','export-1 export-2')
    add(2,'reopenedManifest','first concurrentCleanup restart diskFull readFailure interruption')
    add(3,'capabilityEvidence',objects('capabilities'))
    add(4,'recoveryReceipt','temporary rename register')
    add(5,'datasetWatermark','4999 5000 5001')
    add(6,'classification',rules:=outcomes(),rules)
    add(7,'visibleHistory','duplicate unordered midnight late')
    add(8,'serviceTrace','foreground background screenOff restart')
    add(9,'deadlineResult','elapsed5000 elapsed5001 remaining5000 remaining4999')
    add(10,'snapshotIdentity','screen history report')
    add(11,'effectiveSettlement','duplicate interrupted lostAck corrected missingFreeze')
    add(12,'optimizerRevision','apply duplicate retract')
    add(13,'leaseResolution','preempt full takeover')
    add(14,'legacyDisposition','valid unused retired')
    add(15,'featureIdentity','train select observe earlyLabel gap staleCache')
    add(16,'initialState','cold compatible incompatible')
    cells=get(OLD,'receipts')['referenceOnly']
    add(17,'resolution',cells,cells)
    add(18,'checkpointDigest','rewind reordered repeatedPosition changedInput continuous resumed')
    add(19,'modelReadback','frequency frozen updated noFeedback')
    windows=(8,32,128,512)
    pairs=['%d-%d'%p for p in itertools.combinations(windows,2)]
    choices=combine(range(1,11),pairs,windows)
    signs={form+'|'+x:(-1 if form=='reverse' else 1) for form in ['root','nested','reverse'] for x in choices}
    add(20,'direction',list(signs)+['mechanism16','structure41'],signs)
    mut=combine(['root','nested'],['%d-%d'%p for p in itertools.combinations(windows+(2048,5000),2)],[0,1],[-1,1])
    same=combine(['self'],range(1,11),pairs)
    add(21,'offspring',mut+['cross|'+x for x in choices]+same+['dropLeft','dropRight','both','noLearning'],dict.fromkeys(same,'REJECT'))
    add(22,'generationDecision','round1 round2 round3')
    book=get(P,'book')
    add(23,'matrixReadback',objects('matrices')+['CP12/'+k for k in book['cp12']]+['supportMismatch','axis','gap','timeout','missingReceipt','feedbackHot','feedbackEvicted'])
    flags=['R01.position','emptyRng']+['R02.'+x for x in 'window calendarIssues completeBlocks status upper95 lossTarget target'.split()]
    add(24,'researchEffect',objects('researchCharts')+flags,dict.fromkeys(flags,0))
    add(25,'renderedData',objects('legacyCharts','logicalTables'))
    add(26,'armOutcome','control challenger missing late mixedVersion reusedSelection')
    add(27,'qualityDecision',combine(['Q%02d'%x for x in range(1,9)],['positive','negative']))
    result=get(OLD,'gate')['results']
    add(28,'gateReason',list(result)+['integratedOnce','reentry','revoke','rollback','settle'],result)
    add(29,'populationDigest','structure behavior trained used independent certified frozen settled')
    add(30,'retestDigest',['W%02d'%x for x in range(1,11)])
    add(31,'packageDigest','candidate isolatedReadback')
    if set(work)!=set(out):raise ValueError('cards')
    return out
def outcomes():
    a='ROLLED_BACK UNKNOWN COMMITTED NOT_SUBMITTED COMMITTED_DIAGNOSTIC_FAILED'.split()
    m={}
    for x,y in itertools.product(a,['NONE']+a+['INTEGRITY','BUG']):
        s={x,y}
        pos=s & {'COMMITTED','COMMITTED_DIAGNOSTIC_FAILED'}
        neg=s & {'ROLLED_BACK','NOT_SUBMITTED'}
        m[x+'|'+y]='HARD_FAILURE' if y in ('INTEGRITY','BUG') else 'INFRA_COMMIT_RESOLUTION_REQUIRED' if 'UNKNOWN' in s or (pos and neg) else 'INFRA_COMMITTED_ACK_RECOVERY' if pos else 'INFRA_DEPENDENCY'
    return m
if __name__=='__main__':print(json.dumps(build(),indent=2,sort_keys=True,ensure_ascii=False))
