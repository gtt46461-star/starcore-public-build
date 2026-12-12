"""Reopen 294 exports, compile selected production classes, execute SQLite probes. No Android writes."""
import argparse, hashlib, json, re, sqlite3, subprocess, tempfile
from collections import Counter
from pathlib import Path

def digest(b): return hashlib.sha256(b).hexdigest()
def need(ok,why):
    if not ok: raise ValueError(why)
def original(p,h):
    b=p.read_bytes()
    need(digest(b)==h,p.name)
    return json.loads(b)
def query(s,prefix):
    return re.search('"('+re.escape(prefix)+'[^"]*)"',s)[1]
def inspect294(field):
    r=original(field/'R30_REPORT.json','ce3b606c6fa7c5d42f419c1d2f1d84532d1c28ec65d2b7dbe96095ada3d9e47e')
    u=original(field/'UPGRADE_DIAGNOSIS.json','7c219fabc413647106b609aa0460a244a399aa8ba88e219981efcb8acbe6ff89')
    d=u['capabilityRepairR32']
    need(d==r['chapters'][11]['capabilityRepairR32'],'repair chapter')
    rows=d['rows'];cases=d['improvementCasesR335']['cases'];needs=d['capabilityNeedDiagnosticsR335']['needResults']
    linked=[o['objectKey'] for v in needs for o in v['relatedObjectObservations']]
    ids={x['needKey'] for x in cases}
    need(all(x['needKey']==x['group']+':'+x['objectId'] for x in cases) and len(ids)==len(rows)==len(cases),'identity')
    counters=[x['runtimeEvidenceR33'] for x in rows if x.get('runtimeEvidenceR33',{}).get('counterReceiptSha256')]
    reason=Counter(x['firstBlockedStatus'] for x in counters if x['firstBlockedStatus'])
    byhash=Counter(x['counterReceiptSha256'] for x in counters)
    totals=Counter()
    for x in counters: totals.update(x['counters'])
    experts=[x for x in rows if x.get('runtimeEvidenceR33',{}).get('firstBlockedStatus')=='BLOCKED_EXPERT_ABI_PRESERVED']
    families=[x for x in rows if x.get('runtimeEvidenceR33',{}).get('firstBlockedStatus')=='BLOCKED_WARM_NUMERICAL_ABI_PRESERVED']
    tables=r['snapshotWatermark']['tables']
    # Reference routing separates diagnostic observation and permitted work. A report never writes here.
    route=Counter()
    edges=set()
    for c in cases:
        partners=sorted(n['needKey'] for n in needs if any(c['needKey']==o['objectKey'] for o in n['relatedObjectObservations']))
        for k in partners:edges.add((c['occurrenceId'],k))
        if not partners:route['NEEDS_MAPPING_REVIEW']+=1
        elif c['rootCauseStatus']=='OBSERVED_SHARED_OWNER_REASON_NOT_OBJECT_ROOT_CAUSE':route['TRACE_OBJECT_SOURCE']+=1
        else:route['REPRODUCE_WITH_ORIGINAL']+=1
    need(sum(route.values())==len(cases) and len(edges)==len(linked),'route accounting')
    return dict(referenceRouting=route,counterGroups=len(counters),distinctCounterHashes=len(byhash),largestSharedCount=max(byhash.values()),
        candidateTable=tables['r26_candidate']['rows'],unattributed=r['objectIndex']['runtimeEvidenceR33']['unattributedCandidateRows'],
        totals=totals,reportedBlockers=reason,withRecoveryPrefix={k:sum(row['nextAction'].startswith('先按候选原state/checkpoint') for row in seq) for k,seq in [('candidates',families),('experts',experts)]},
        cohorts=tables['r26_cohort']['rows'],hypothesis={k:v['rows'] for k,v in tables.items() if k.startswith('r31_hypothesis_')},
        objects=len(ids),needs=len(needs),directNeedKeyOverlap=len(ids & {n['needKey'] for n in needs}),
        reviewedObjectEdges=len(linked),coveredCaseKeys=len(ids&set(linked)),otherObjects=len(ids-set(linked)),
        owners=Counter(x['owner'] for x in cases),attribution=Counter(x['rootCauseStatus'] for x in cases))

JAVA=r'''
package com.ethk3.novaonepro.strategyv2;
import java.util.*;
final class Probe {
 @SuppressWarnings("unchecked")
 public static void main(String[] args){
   Map<String,Object> out=new LinkedHashMap<>();
   List<Map<String,Object>> rows=new ArrayList<>();
   for(int i=0;i<165;i++) rows.add(Map.of("id","R"+i,"group","capabilities"));
   out.put("caseRows",ReportRepairCaseIndexR335.capture(rows,"0".repeat(40),1L).get("count"));
   rows.add(Map.of("id","R165","group","capabilities"));
   try { ReportRepairCaseIndexR335.capture(rows,"0".repeat(40),1L);throw new AssertionError(); }
   catch(IllegalArgumentException e){out.put("extraCase",e.getMessage());}
   out.put("coreNeeds",CapabilityNeedRegistryR335.needs().size());
   List<Object> needs=new ArrayList<>();
   Map<String,Object> endpoint=Map.of("class",StatsR27.class.getName(),"method","sha256","parameters",List.of("java.lang.String"));
   for (int j=0;j<65;j++)needs.add(Map.of("needKey","N"+j,"requiredOwners",List.of(endpoint)));
   Map<String,Object> index=Map.of("sourceCommit","0".repeat(40),"sourceSnapshot",1L);
   Map<String,Object> f23=Map.of("id","F23","availabilityScope","CURRENT_REPORT_PROCESS_CODE_BINDINGS","callable",false,"executionBlockedReason","F23_ORIGINAL_TEACHER_NOT_BOUND");
   Map<String,Object> reportOnly=new LinkedHashMap<>(index);reportOnly.put("capabilities",Map.of("objects",List.of(f23)));
   Map<String,Object> need=Map.of("needKey","fixture","requiredOwners",List.of(endpoint),"relatedObjects",List.of("capabilities:F23"));
   Map<String,Object> assessed=CapabilityNeedDiagnosticsR335.assess(reportOnly,List.of(need),Probe.class.getClassLoader(),"0".repeat(40));
   out.put("reportBindingOnly",((List<Map<String,Object>>)assessed.get("needResults")).get(0).get("classification"));
   out.put("needRows",CapabilityNeedDiagnosticsR335.assess(index,needs.subList(0,64),Probe.class.getClassLoader(),"0".repeat(40)).get("needCount"));
   try {CapabilityNeedDiagnosticsR335.assess(index,needs,Probe.class.getClassLoader(),"0".repeat(40));throw new AssertionError();}
   catch(IllegalArgumentException e){out.put("extraNeed",e.getMessage());}
   out.put("membershipSQL",familyWhere("","F17"));
   out.put("f17",genome("R26F17"));out.put("matching",genome("MATCHING"));
   for(int run=0;run<3;run++){
     int size=QualificationWindowR26.LENGTH;
     EvidenceBlockR26[] quarters=new EvidenceBlockR26[4];EvidenceBlockR26 fit=new EvidenceBlockR26(),validation=new EvidenceBlockR26();
     for(int i=0;i<4;i++){
       EvidenceBlockR26 b=new EvidenceBlockR26(); quarters[i]=b;
       for(int j=0;j<size/4;j++){
         boolean good=run==0?j%5<2:run==1?(i==3?j%5<1:j%5<3):j%10<3;
         b.add(run==1&&i==0&&j==0?0:3,good,0.4,3,j%5<3);
       }
       (i==3?validation:fit).merge(b);
     }
     SelectiveEvidenceSU2.Verdict v=EvidenceBlockR26.evaluate(quarters,1,.01,true);
     double ece=validation.ece(EvidenceBlockR26.fit(fit));
     @RESULT@
     String parent="a".repeat(64),digest="b".repeat(64),reason=resultReason;
     long end=size+1,acts=v.acts;double rate=v.rate;
     @HYPOTHESIS@
     Map<String,Object> fact=new LinkedHashMap<>();
     fact.put("source",v.reason);fact.put("missing",v.missing);fact.put("recorded",resultReason);
     fact.put("hypothesis",hypothesis.status);fact.put("hypothesisReason",hypothesis.unsupportedReason);
     fact.put("mechanism",hypothesis.mechanism.name());fact.put("action",hypothesis.action);
     fact.put("hits",v.hits);fact.put("acts",v.acts);fact.put("ece",Math.round(ece*1000000)/1000000d);
     if(run!=1){
       List<StructuralProposalR26.Proposal> children=routeR31(null,hypothesis,Map.of());
       fact.put("editedChildren",children.size());
       ResearchHypothesisR31.Hypothesis h=hypothesis;
       @ADAPTER@
       fact.put("adapterState",actualStatus);
     }
     out.put("window"+run,fact);
   }
   System.out.println(JsonR27.write(out));
 }
 @ROUTE@
 @FAMILY@
 static String genome(String name){
   ModelGenomeSU2 seed=@SEED@;
   return seed.bindBirth("a".repeat(64),30).text();
 }
}
'''
def compile_probe(j):
    def java(name):return (j/(name+'.java')).read_text()
    genome=java('ModelGenomeSU2')
    source='package com.ethk3.novaonepro.strategyv2;\nimport java.util.*;\n'+genome[genome.index('public final class ModelGenomeSU2'):genome.index('    public String key()')].replace('    private volatile PolicyIdentityR26.Policy cachedPolicy;','')+'String key(){throw new AssertionError();}}\n'
    # Compile-time scaffolding for inputs restricted to matching, F17, STATIC.
    source+='class FamilyRegistryR26 {static final Set<String> EXECUTABLE=Set.of("F17");} class TeacherPoolSU2 {static boolean isTeacher(String s){if(!s.equals("STATIC"))throw new AssertionError();return false;} static void stateOf(String s){throw new AssertionError();}}\n'
    # Stubs must never be reached on the two routes under test.
    source+='class StructuralProposalR26 {static class Proposal{Proposal(ModelGenomeSU2 g,String p,String o,String c){throw new AssertionError();}} static boolean control(ModelGenomeSU2 g){throw new AssertionError();}} class ModelEvolutionSU2 {static Map<String,String> centralParams(String key){throw new AssertionError();}}'
    fail=java("FailureDirectedResearchR26")
    route=fail[fail.index(' static List<StructuralProposalR26.Proposal> routeR31'):fail.index(' /** Revealed failed-look ACT outcomes')]
    adapter=re.search('String actualStatus=[^;]+;',java('HypothesisStoreR31'))[0]
    cap=java('CapabilityRuntimeEvidenceR33');fam=cap[cap.index('private static String familyWhere'):cap.index('private static void count(')]
    seed=next(x for x in java('FoundryCampaignR26').splitlines() if 'seeds.add(' in x and '"MATCHING"' in x).strip()[10:-2].replace('"MATCHING"','name')
    result=next(x for x in java('CertificateSU2').splitlines() if 'final String resultReason=' in x)
    hyp=next(x for x in java('FailureDirectedResearchR26').splitlines() if 'ResearchHypothesisR31.Hypothesis hypothesis=ResearchHypothesisR31.fromFailure' in x)
    main=JAVA.replace('@ROUTE@',route).replace('@ADAPTER@',adapter).replace('@RESULT@',result).replace('@HYPOTHESIS@',hyp).replace('@FAMILY@',fam).replace('@SEED@',seed)
    classes='CapabilityNeedRegistryR335 CapabilityNeedDiagnosticsR335 ReportRepairCaseIndexR335 QualificationWindowR26 JsonR27 StatsR27 SelectiveEvidenceSU2 SelectiveCalibrationSU2 EvidenceBlockR26 ResearchHypothesisR31'.split()
    with tempfile.TemporaryDirectory() as tmp:
        temp=Path(tmp);(temp/'Probe.java').write_text(main);(temp/'ModelGenomeSU2.java').write_text(source)
        (temp/'BuildConfig.java').write_text('package com.ethk3.novaonepro; public final class BuildConfig{ public static String SOURCE_COMMIT_R26; }')
        subprocess.run(['javac','-encoding','UTF-8','-d',temp,*sorted(temp.glob('*.java')),*[j/(n+'.java') for n in classes]],check=True)
        return json.loads(subprocess.check_output(['java','-cp',temp,'com.ethk3.novaonepro.strategyv2.Probe']))

def reproduce(j,host):
    def java(n):return (j/(n+'.java')).read_text()
    db=sqlite3.connect(':memory:');ddl=java('RuntimeSchemaR26')
    for table in ['r26_candidate','r26_qualification_result','r26_cohort','r26_failure_research_cursor','r26_live_model']:
        db.execute(query(ddl,'CREATE TABLE IF NOT EXISTS '+table+'('))
    f=host.pop('f17');m=host.pop('matching');where=host.pop('membershipSQL')
    def add(id,canonical,status):
        db.execute('INSERT INTO r26_candidate(campaign_id,policy_hash,canonical_text,status,operation) VALUES(?,?,?,?,?)',('sample',id,canonical,status,'REGISTERED_SEED'))
    add('a',m,'READY'); add('b',f,'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED')
    n=db.execute("SELECT count(*),sum(status='READY') FROM r26_candidate WHERE "+where).fetchone()
    eligible='('+where+" OR instr(canonical_text,'|M=MATCHING{')>0 OR instr(canonical_text,';MATCHING{')>0)"
    fixed=db.execute("SELECT count(*),sum(status='READY') FROM r26_candidate WHERE "+eligible).fetchone()
    minsql='SELECT min(status) FROM r26_candidate WHERE '+where+" AND status LIKE 'BLOCKED%'"
    cap=java('CapabilityRuntimeEvidenceR33')
    need('SELECT min(status) FROM r26_candidate WHERE ' in cap and 'status LIKE \'BLOCKED%\'' in cap,'min status')
    first=db.execute(minsql).fetchone()[0]
    add('c',f,'BLOCKED_HISTORY_GAP')
    second=db.execute(minsql).fetchone()[0]
    out=dict(before=n,withMatching=fixed,firstLexical=first,afterAdditionalReason=second)
    cert=java('CertificateSU2')
    sql=query(java('FailureDirectedResearchR26'),'SELECT l.policy_hash,l.canonical_text,q.evidence_digest')
    write=query(cert,'INSERT OR REPLACE INTO r26_qualification_result VALUES')
    protocol=re.search('PROTOCOL="([^"]+)"',java('QualificationWindowR26'))[1]
    db.execute('INSERT INTO r26_live_model(policy_hash,canonical_text,state,state_hash,checkpoint_hash,parent_hash,through_ordinal,genesis_ordinal,born_ordinal,updated_at) VALUES(?,?,?,?,?,?,?,?,?,?)',('p',f,b'1','s','c','o',1,1,1,1))
    db.execute('INSERT INTO r26_cohort(genome_key,from_sequence,to_sequence,incumbent,protocol) VALUES(?,?,?,?,?)',('p',1,69121,'x',protocol))
    take=lambda:[x[3] for x in db.execute(sql,(protocol,'70000'))]
    # Query isolation only; IDs and metric fields here are synthetic, not full verified records.
    def store(index,reason):
        db.execute(write,('p',index*720+1,index*720+69121,index+1,'a'*64,69120,20736,.30,.28,1.,.30,None,51840,17280,.01,reason,index))
    store(0,'OBSERVED_HIT_RATE_LT_035')
    out['eligibleByRead']=take()
    db.execute(query(java('ShadowAdmissionR26'),"UPDATE r26_live_model SET status='RETIRED_PREREGISTERED_CHALLENGER'"),('p',))
    out['afterRetirement']=take()
    db.execute("UPDATE r26_live_model SET status='ACTIVE'")
    store(1,'PASS');out['afterReplacement']=take();out['leftRows']=db.execute('SELECT count(*) FROM r26_qualification_result').fetchone()[0]
    # Reference only. A report observation never enters executable work directly.
    db.execute('CREATE TABLE routing(k TEXT PRIMARY KEY, h TEXT NOT NULL, state TEXT NOT NULL)')
    def route(occ,trace,snapshot,owner,version,kind,payload):
        if not trace or snapshot!='same' or owner!='verified':return 'WAIT_FOR_SOURCE'
        if kind not in ('DEVELOPMENT','REVEALED_FAILED_LOOK'):return 'NOT_RESEARCH'
        # occ is a reference to a report occurrence, not part of the unique work key.
        key=digest(json.dumps([owner,trace,version,kind],separators=(',',':')).encode())
        old=db.execute('SELECT h FROM routing WHERE k=?',(key,)).fetchone()
        if old:return 'REUSED' if old[0]==digest(payload) else 'CONFLICT'
        db.execute("INSERT INTO routing VALUES(?,?,'AWAITING_ADAPTER')",(key,digest(payload)))
        return 'AWAITING_ADAPTER'
    args=['occ','source','same','verified','v1','DEVELOPMENT',b'proposal']
    observations=[]
    for index,v in [(1,''),(2,'older'),(3,'shared'),(5,'SEALED_FUTURE'),(5,'DEVELOPMENT'),(0,'laterOccurrence'),(6,b'changed')]:
        a=args.copy();a[index]=v
        observations.append(route(*a))
    out['referenceRouting']={'verdicts':observations,'retained':db.execute('SELECT count(*) FROM routing').fetchone()[0]}
    db.close()
    return out

def work(a):
    j=a.source/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
    test=compile_probe(j)
    return dict(scope='AGGREGATED_294_AND_ISOLATED_296_METHODS_ONLY',field=inspect294(a.field),sql=reproduce(j,test),jvm=test)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    for name in ['source','field']:parser.add_argument('--'+name,type=Path,required=True)
    print(json.dumps(work(parser.parse_args()),sort_keys=True,ensure_ascii=False,indent=2))
