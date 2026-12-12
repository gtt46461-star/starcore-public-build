"""Read-only field and source checks with two extracted Java methods. Requires Python 3.9+ and JDK 17+."""
import argparse, json, re, subprocess, tempfile, math, hashlib
from pathlib import Path
from collections import Counter

def check(x,key):
    if not x: raise ValueError(key)

def probe(j):
    def span(s, a, b="\n    }"):
        i=s.index(a)
        return s[i:s.index(b,i)+len(b)]
    h=j['ResearchFailureHypothesisEngineR811']
    g=j['ResearchCapabilityExperimentR31']
    c='class Probe {\n'
    c+=span(h,'public static final String[] LAYERS','};')
    c+=span(h,'public static int classifySnapshotCP4','\n    }\n\npublic static int indexSnapshotCP4').split('public static int indexSnapshotCP4')[0]
    c+=span(h,'public static int indexSnapshotCP4')
    c+=span(h,'public static double valueSnapshotCP4')
    c=c.replace('com.ethk3.novaonepro.ReportReadContextCP4 report','Object report')
    c+='static class StatsR27 {'+span(j['StatsR27'],'public static final class SplitMix')+'}'
    c+='static class ReplayDatasetR27 {'+span(j['ReplayDatasetR27'],'public static int[] randomPermutation')+'}'
    c+=span(g,'public enum Arm','}')+span(g,'public static int[][] generateStream')
    c+="""
    public static void main(String[] a){
        for(int rank:new int[]{11,8,4,8}){
            double[] m=rank==11?new double[0]:new double[]{0,.4};
            System.out.print(LAYERS[classifySnapshotCP4(null,rank,-1,m)]+" ");
        }
        System.out.print(LAYERS[classifySnapshotCP4(null,8,-1,new double[0])]+" ");
        int same=0;
        for(long s=710000;s<710020;s++){
            if(java.util.Arrays.deepEquals(generateStream(Arm.NULL_UNIFORM,s,9000,3,.30),
               generateStream(Arm.SIGNAL_DISABLED,s,9000,3,.30)))same++;
        }
        System.out.print(same);
    }}
    """
    with tempfile.TemporaryDirectory() as d:
        p=Path(d)/'Probe.java'
        p.write_text(c,encoding='utf8')
        r=subprocess.run(['java',str(p)],cwd=d,timeout=90,capture_output=True)
        check(r.returncode==0 and r.stdout.split()==b'THIRD NUMBER THIRD NUMBER THIRD 20'.split(),'java')
        return {'missing_rank_and_meta':'THIRD','rank8_with_and_without_positive_margin':['NUMBER','THIRD'],'equal_null_pairs':20,'rows_each':9000}

def streak(n,p):
    s=[1.0]+[0.0]*6
    for _ in range(n):
        s=[sum(s)*p]+[v*(1-p) for v in s[:-1]]
    return sum(s)

def upper(k,p):
    return sum(math.comb(20,j)*p**j*(1-p)**(20-j) for j in range(k,21))

def run(a):
    load=lambda f:json.loads((a.field/(f+'.json')).read_bytes())
    d=load('DIAGNOSTIC_SCOPE')
    r=load('R30_REPORT')
    u=load('UPGRADE_DIAGNOSIS')
    z=u['capabilityRepairR32']
    ch=r['chapters'][11]
    check(z==ch['capabilityRepairR32'] and len(z['rows'])==165 and all(x['effective'] is None for x in z['rows']),'capabilities')
    check(len(u['findings'])==1 and u['findings'][0]['code']=='S4' and u['findings'][0]['currentAssessment']=='STALE_UNRECHECKED','legacy')
    op=z['operatingSummary']
    check(op['independentFuture']['futureHitRate'] is None and op['independentFuture']['evolutionAttempts']==50 and op['independentFuture']['futureActs']==0,'future')
    check('R33_WAIT_WRITER_HOLD_FAULT_BACKLOG' in op['tasks']['foundry-su2']['blocked_reason'],'writer')
    diag={x['id']:x for x in r['diagnosis']['findings']}
    check([k for k,x in diag.items() if x['status']=='DETECTED']==['WRITER_HARD'] and diag['WRITER_HARD']['evidence']['value']==52396,'diagnosis')
    t={x['table']:x for x in d['tables']}
    for tab,n,s in [('r26_candidate',50,'BLOCKED_WARM_NUMERICAL_ABI_PRESERVED'),('r26_expert_experiment',12,'BLOCKED_EXPERT_ABI_PRESERVED')]:
        check(t[tab]['rows']==n and dict(column='status',rows=n,value=s) in t[tab]['states'],'owners')
    check(all(t[k]['rows']==0 for k in 'r27_live_shadow r27_live_frozen r27_eprocess r27_certificate r29_qual_receipt r31_mainline_freeze trades r34_cold_rebirth r34_cold_rebirth_retry'.split()),'ledger')
    check(t['r31_mainline_choice']['rows']==1028 and t['v57_oos_label_r35']['rows']==4208,'choices')
    f=[x for x in z['rows'] if x['group']=='capabilities']
    check([x['id'] for x in f if not x['callable']]==['F23'],'teacher')
    e=[x['runtimeEvidenceR33']['counters'] for x in f if re.fullmatch('E[0-9]{2}',x['id'])]
    check(sum(x['proposalRows'] for x in e)==24 and sum(x['proposalWithChildRows'] for x in e)==0,'experts')
    c={}
    for path in sorted(a.field.glob('catalog-*.jsonl')):
        for line in path.read_bytes().splitlines():
            x=json.loads(line)
            if x['kind']=='check_result':
                i=int(x['id'].split('-')[1])
                check(i not in c,'duplicate')
                c[i]=x.get('evidence','')
    check(len(c)==96 and 'PREDICTION_STALE_5645_ISSUES' in c[61] and 'rootCause=RUNTIME_CHAIN' in c[78],'runtime')
    check('sourceRows=64/100' in c[66] and 'sourceRows=0/1200' in c[66] and 'FROZEN_CALIBRATION_ORIGINAL_MISSING' in c[66],'surface')
    layers=dict(re.findall(r'^\d+\.(\w+)\|(\w+)\|confidence=',c[66],re.M))
    check(Counter(layers.values())=={'BLOCKED':3,'UNAVAILABLE':6},'layers')
    check(all(c[k].count('|UNAVAILABLE|dHit=N/A')==24 for k in [67,68]),'ablation')
    check(Counter(re.findall(r'^\d+\.\w+\|(\w+)',c[69],re.M))=={'INFO':3,'WATCH':4,'UNAVAILABLE':4},'audit')
    check(re.findall(r'^P(\d+)\|',c[72],re.M)==list('123457') and c[72].count('ProductionMutation=0|Binding=BLOCKED_BINDING_INCOMPLETE')==c[72].count('DatasetHash=UNAVAILABLE_DATASET_HASH')==6,'proposal')
    s=next(x for x in d['recentEvidence'] if x['table']=='v57_shadow_observation_r35')
    rows=s['rows']
    check(s['complete'] and len(rows)==len(set(x['target_issue'] for x in rows))==4090 and len(set(x['runtime_version'] for x in rows))==19,'shadow')
    check(all(x['lane']==x['decision_action']=='SHADOW' and x['model_proven']=='0' and x['selected_hit_p']=='-1.0' and x['reject_code']=='MODEL_NOT_PROVEN' for x in rows),'role')
    check(Counter((x['settled'],x['hit_label']) for x in rows)=={('0','-1'):10,('1','1'):1280,('1','0'):2800} and '4090/4080/10/1280/2800' in c[78],'settled')
    oos={k:int(re.search('^'+k+'=(\\d+)',c[78],re.M)[1]) for k in 'StrictOosN StrictOosHit Recent120N Recent120Hit'.split()}
    check(list(oos.values())==[4208,1324,120,41],'strict')
    counts={k:int(v) for k,v in re.findall(r'^(\w+)\|count=(\d+)\|.*?sample=4208\|counterEvidenceCount=1324',c[78],re.M)}
    check(len(counts)==9 and counts['THIRD']==2724 and counts['NUMBER']==160 and sum(counts.values())==2884,'distribution')
    q=[x for x in r['metricResults'] if x['id'].startswith('Q')]
    check([x['status'] for x in q]==['INSUFFICIENT','NOT_DEPLOYED']+['INSUFFICIENT']*4+['RECORDED_UNVALIDATED','UNKNOWN_STALE_SYNTHETIC_SOURCE'] and all(x.get('realPermission') is not True for x in q),'quality')
    factory=ch['fullFactorySyntheticExperiment']['payload']
    check(factory['sourceCommit']!=d['sourceCommit'] and factory['plannedTrials']==120 and factory['completedTrials']==0 and factory['protocol']['signalStrength']==.30 and factory['riskContractR31']['state']=='OBSERVE_ONLY','experiment')
    loc=Path('app/src/main/java/com/ethk3/novaonepro')
    names='ResearchFailureHypothesisEngineR811 K3FailureDiagnosisEngine LiveDiagnosticReportEngine V51Repository'.split()
    names2='FactoryCapabilityExperimentR31 ResearchCapabilityExperimentR31 EvidenceContractStoreR31 StatsR27 ReplayDatasetR27 ReplayScoreR27 ReplayEvaluatorR27 CertificateGateR27 AssetQualityVerdictR341 ColdRebirthR34 FoundryCampaignR26'.split()
    def read(base):
        return {k:(base/loc/('strategyv2' if k in names2 else '')/(k+'.java')).read_text(encoding='utf8') for k in names+names2}
    j=read(a.source)
    v=read(a.candidate)
    check(sorted(k for k in j if j[k]!=v[k])==['AssetQualityVerdictR341','CertificateGateR27'],'delta')
    patch=(a.plan/'quality/quality.patch').read_text(encoding='utf8')
    for x in (j,v):
        for k,tokens in {
            'ResearchFailureHypothesisEngineR811':["COALESCE(n.number_rank,11),COALESCE(a.meta_blob,'')","counter[i]++","thirdMargin <= 0.0d","return new double[0]"],
            'K3FailureDiagnosisEngine':['EXACT_DYNAMIC_SURFACE_INCOMPLETE','FROZEN_CALIBRATION_ORIGINAL_MISSING'],
            'LiveDiagnosticReportEngine':['WHERE strict_oos=1 AND hit_label=1','if (count == 0) out.append("NONE_YET_STRICT_OOS_GATE_NOT_MET'],
            'FactoryCapabilityExperimentR31':['710000L+trial%REPLICATES','WARM+FUTURE,3,.30','cfg.seed=seed()','observeFixedFuture(sequential,actual,full.ordinals,WARM,evaluatedTo)','evidence.maxLosingStreak=score.maxLosingStreak','CertificateGateR27.evaluate(evidence)','verdict.active?"DETECTED":"NOT_DETECTED"'],
            'ResearchCapabilityExperimentR31':['arm == Arm.NULL_UNIFORM || arm == Arm.SIGNAL_DISABLED ? 0 : strength'],
            'EvidenceContractStoreR31':['"NULL_UNIFORM","NULL_TIME_SHUFFLED","SIGNAL_DISABLED"','clopperPearsonLower(detected,signalN,.05)'],
            'CertificateGateR27':['MIN_ACTS = 250, MAX_LOSS_STREAK = 6','e.acts >= MIN_ACTS','e.maxLosingStreak <= MAX_LOSS_STREAK'],
            'ReplayScoreR27':['if (tr.act[t])','streak++; maxStreak','StatsR27.ece(p, y, n, 10)'],
            'ReplayEvaluatorR27':['boolean h = y == a || y == b || y == c'],
            'ColdRebirthR34':['R33_WAIT_WRITER_HOLD_FAULT_BACKLOG'],
            'FoundryCampaignR26':['R33_WAIT_WRITER_HOLD_FAULT_BACKLOG']}.items():
            check(all(t in x[k] for t in tokens),k)
    check('AssetQualityVerdictR341.java' in patch and 'CertificateGateR27.java' in patch,'patch')
    p=streak(250,.51)
    n=min(k for k in range(21) if upper(k,.70)<=.05)
    check(n==18 and .41902131<p<.41902132,'bound')
    return {'scope':'FIELD294_COUNTS_AND_SOURCE_PROBES_ONLY','natural_quality_proven':False,'real_permission':False,
            'source_files_checked':len(j),'quality':{x['id']:x['status'] for x in q},'legacy_oos':oos,'assigned_miss_labels':counts,
            'legacy_shadow':{'settled':4080,'hits':1280,'versions':19},'k3_evidence':layers,'proposal_children':0,
            'probe_shared_source':probe(j),'theoretical_only':{'streak_pass_250':{str(x):round(streak(250,x),12) for x in (.30,.34,.37,.40,.51)},
            'min_detections_of_20':n,'iid_signal_tail_upper':round(upper(n,p),12)}}

if __name__=='__main__':
    cli=argparse.ArgumentParser()
    for k in ['source','candidate','field','plan']:cli.add_argument('--'+k,type=Path,required=True)
    try:print(json.dumps(run(cli.parse_args()),sort_keys=True,separators=(',',':')))
    except Exception as e:
        print(json.dumps({'verification':'FAILED','category':type(e).__name__}))
        raise SystemExit(1)
