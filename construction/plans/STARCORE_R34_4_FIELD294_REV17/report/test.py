"""Exercise the actual register() single-SELECT expressions in SQLite. No Android or training."""
import argparse,json,re,sqlite3,subprocess,tempfile
from pathlib import Path

def check(ok,detail):
    if not ok: raise RuntimeError(str(detail))

def run(root):
    j=root/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
    ddl=(j/'RuntimeSchemaR26.java').read_text()
    db=sqlite3.connect(':memory:')
    for table in ('r26_candidate','r26_consumption'):
        db.execute(re.search('CREATE TABLE IF NOT EXISTS '+table+r'\([^"]+',ddl)[0])
    # Use the existing seed constructor and canonical birth writer. The compile
    # fixture allows only known test kinds, static pooling and candidate tables.
    genome=(j/'ModelGenomeSU2.java').read_text()
    body=genome[genome.index('public final class ModelGenomeSU2'):genome.index('    public String key()')]
    pkg='package com.ethk3.novaonepro.strategyv2;\nimport java.util.*;\n'
    classes=pkg+body.replace('private volatile PolicyIdentityR26.Policy cachedPolicy;','')+'''
        String key(){throw new AssertionError();}}
        class FamilyRegistryR26 {static final Set<String> EXECUTABLE=Set.of("F17","F01");}
        class TeacherPoolSU2 {static boolean isTeacher(String s){if(!s.equals("STATIC"))throw new AssertionError();return false;} static void stateOf(String s){throw new AssertionError();}}
    '''
    campaign=(j/'FoundryCampaignR26.java').read_text()
    seed=next(q for q in campaign.splitlines() if 'seeds.add(' in q and '"MATCHING"' in q).strip()[10:-2]
    code=pkg+'''
class ReportSnapshotR30 {
 static class Query {
  final Map<String,String> cells=new LinkedHashMap<>();
  boolean has(String table,String... cols){return table.equals("r26_candidate")||table.equals("r26_consumption");}
  void add(String key,String sql,boolean numeric){cells.put(key.substring(key.indexOf(':')+1),sql);}
 }
}
class ReportEvidenceProjectionR33 {static Object snapshot(Object m){return m;}}
public class Probe {
 public static void main(String[] args) {
    ModelGenomeSU2 seed=SEED;
    ReportSnapshotR30.Query q=new ReportSnapshotR30.Query();
    CapabilityRuntimeEvidenceR33.register(q);
    System.out.println(JsonR27.write(Map.of("cells",q.cells,"seed",seed.bindBirth("a".repeat(64),30).text())));
 }
}
'''.replace('SEED',seed)
    with tempfile.TemporaryDirectory() as tmp:
        d=Path(tmp)
        (d/'ModelGenomeSU2.java').write_text(classes)
        (d/'Probe.java').write_text(code)
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-d',d,*sorted(d.glob('*.java')),*[j/(n+'.java') for n in ('CapabilityRuntimeEvidenceR33','JsonR27','StatsR27')]],check=True)
        result=json.loads(subprocess.check_output(['java','-XX:-UseContainerSupport','-cp',tmp,'com.ethk3.novaonepro.strategyv2.Probe']))
    sql='SELECT '+','.join(result['cells'].values())
    def actual():
        row=dict(zip(result['cells'],db.execute(sql).fetchone()))
        return {k:v for k,v in row.items() if k.startswith(('F17:','UNATTRIBUTED:','F01:candidate'))}
    def add(campaign,policy,text,status='READY',progress=0):
        db.execute('INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,status,operation,cursor,dev_n,val_n,state_hash,checkpoint_hash) VALUES(?,?,?,?,?,?,?,?,?,?)',
          (campaign,policy,text,status,'REGISTERED_SEED',progress,progress,0,'s'*64 if progress else '','h'*64 if progress else ''))
    m=result['seed']
    f=m.replace('MATCHING','R26F17')
    other=m.replace('MATCHING','R26F01')
    member=m.split('|M=')[1]
    add('a','old',f,'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED')
    add('a','new',m,progress=1)
    initial=actual()
    add('a','both',f+';'+member)
    add('a','second',other+';'+member,progress=1)
    add('b','new',m)
    for i,text in enumerate([m.replace('MATCHING','MATCHING2'),m.replace('MATCHING','XMATCHING'),
                  m.replace('MATCHING','R26F170'),m.replace('MATCHING','matching'),
                  m.replace('MATCHING','HMM').replace('lr=0.02','x=MATCHING'),
                  m.replace('MATCHING','HMM').replace('lr=0.02','x=;MATCHING{lr=0.02'),
                  'literal;MATCHING{x=3}*1.0',m+';broken',m.replace('MATCHING','HMM').replace('lr=0.02','x=|M=MATCHING{lr=0.02')]):
        add('a','noise'+str(i),text)
    for policy in ('both','new','second','noise1','noise5'):
        db.execute("INSERT INTO r26_consumption VALUES(?,?,?,'EXPOSED_HISTORY')",('event',policy,'c'*64))
    final=actual()
    print(json.dumps(dict(initial=initial,final=final),sort_keys=True),flush=True)
    check((initial['F17:candidateRows'],initial['F17:readyCandidateRows'])==(2,1),'MATCHING seed was not counted once')
    want={'F17:candidateRows':5,'F17:readyCandidateRows':4,'F17:progressedCandidateRows':2,
          'F17:developmentScoredRows':2,'F17:checkpointReferenceRows':2,'F17:consumptionReceiptRows':3,
          'F17:blockedCandidateRows':1,'F17:firstBlockedStatus':'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED',
          'F01:candidateRows':1,'UNATTRIBUTED:candidateRows':9}
    check(final==want,(final,want))

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument('--source',type=Path,required=True)
    run(parser.parse_args().source)
