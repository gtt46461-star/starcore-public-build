"""R343 rolling-history policy, gradient and selected-epoch evaluation. JDK 21 + Python 3."""
import argparse,collections,json,re,subprocess,tempfile
from pathlib import Path
HERE=Path(__file__).resolve().parent
J=Path('app/src/main/java/com/ethk3/novaonepro')
PKG='com.ethk3.novaonepro'
PREFIX='package '+PKG+';\n'
IMPORTS=PREFIX+'import java.util.*;import java.io.*;import java.security.*;import java.nio.*;import java.nio.charset.StandardCharsets;import '+PKG+'.CandidateCompilerR952.*;\n'

def check(b,label):
    if not b: raise AssertionError(label)

def between(s,a,b):
    n=s.index(a)
    return s[n:s.index(b,n)]

def run(root,apply=False):
    def source(name):
        p=root/J/(name+'.java')
        return (p if p.is_file() else root/J/'r952'/(name+'.java')).read_text()
    def lines(name,a,b):
        return '\n'.join(source(name).splitlines()[a-1:b])+'\n'
    dev,roll=map(source,['DevelopmentProductionCP12','RollingLearnerR343'])
    with tempfile.TemporaryDirectory() as temp:
        work=Path(temp)
        if apply:
            p=work/J/'r952/RollingLearnerR343.java'
            p.parent.mkdir(parents=True)
            p.write_text(roll)
            subprocess.run(['git','apply','--whitespace=error',HERE/'train.patch'],cwd=work,check=True)
            roll=p.read_text()
        sel=between(roll,'long historyGeneration=DevelopmentProductionCP12.historyGeneration(db);','if(!history.get(history.size()-1)').split(';',1)[1]
        policy=between(dev,'static int historyReadLimitR72(', 'static List<AtomSpecCP4> readSpecs')
        wait=between(dev,'public static final class Wait extends RuntimeException {','\n    }')+'\n}'
        for token in ['verifyDevelopmentHistoryCP12(db,history,bound)','p.put("requiresOriginal",bound)','p.put("trainN",split.trainN)','p.put("trainFirst",history.get(split.trainFirst).issue)','p.put("validationLast",cutoff)','p.put("historyCount",history.size())','split=verified.split(ast.graphSpec.manifest.requiredHistory)','receipt.put("formalFutureCount",0)','receipt.put("realAuthority",false)','receipt.put("newStrategyCount",0)']:
            check(token in roll,token)
        def put(name,code):(work/(name+'.java')).write_text(code)
        put('V51ChecksumEngine',lines('V51ChecksumEngine',1,32)+'}')
        for name in ['V50Enums','TargetIssueResolver','DevelopmentInputCP9','StrictCanonicalJson','MemoryBudgetCP4']:
            put(name,source(name).replace('package '+PKG+'.r952;',PREFIX))
        put('Models',PREFIX+'class Models{'+between(source('Models'),'    public static final class Draw {','        public void normalizeDirty()')+'}} class AppConfig{static String LOTTERY_CODE,API_LINE_PRIMARY;static int NUMBER_COUNT=10;static boolean isValidNumber(int n){return n>=1&&n<=10;}} class DatabaseCoordinator{static String GAME_CODE;}')
        ast='''static class GraphSpec {ModelKind modelKind; GraphSpec manifest=this; int requiredHistory=20;} GraphSpec graphSpec=new GraphSpec();'''
        put('CandidateAstR952',IMPORTS+'class CandidateAstR952{'+ast+lines('CandidateAstR952',14,15)+lines('CandidateAstR952',59,71)+lines('CandidateAstR952',166,172)+'}')
        put('CandidateCompilerR952',IMPORTS+'class CandidateCompilerR952{'+''.join(lines('CandidateCompilerR952',a,b) for a,b in [(74,159),(167,176),(232,317),(495,501)]))
        trainer=source('DevelopmentTrainerCP9').replace('package '+PKG+'.r952;',PREFIX).replace(PKG+'.r952.CandidateCompilerR952',PKG+'.CandidateCompilerR952')
        put('DevelopmentTrainerCP9',re.sub('    public static Model finish\\(.*','',trainer))
        put('DevelopmentProductionCP12',IMPORTS+'class DevelopmentProductionCP12{'+wait+policy+'}')
        cal=source('CandidateCalibrationR932')
        check('ResearchLogisticCalibrationR932.fitCompared(fit.scores,fit.hits)' in cal,'calibration route')
        quality=between(cal,'public static final String QUALITY_POLICY_CP12=', 'public static void qualitySchemaCP12(')+between(cal,'private static Qualification evaluateQualityCP12(', '/** Preflight closes')
        put('ResearchLogisticCalibrationR932',source('ResearchLogisticCalibrationR932').replace('import org.json.*;',''))
        put('Probe',IMPORTS+(HERE/'probe.inc').read_text().replace('/*SELECT*/',sel).replace('/*QUALIFY*/',quality))
        subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-encoding','UTF-8','-nowarn','-d',temp,*sorted(work.glob('*.java'))],check=True)
        result=subprocess.check_output(['java','-Xmx256m','-cp',temp,PKG+'.Probe'],text=True)
        return {k:json.loads(v) for k,v in (line.split('=',1)for line in result.splitlines())}

def field_report(f):
    x={r['table']:r for r in json.loads((f/'DIAGNOSTIC_SCOPE.json').read_text())['recentEvidence']}
    tables=['research_training_protocol_v2','research_development_receipt_v2']+['research_rolling_'+s+'_r343' for s in ['event','version','offer','frozen_publication']]
    counts={k:int(x[k]['totalRows']) for k in tables}
    rows=x[tables[0]]['rows']
    check(counts[tables[0]]==len(rows),'truncated protocol evidence')
    specs=collections.Counter((r['model_kind'],int(r['train_n']),int(r['validation_n'])) for r in rows)
    return dict(registered=[dict(kind=k,train=n,holdout=m,count=v)for (k,n,m),v in sorted(specs.items())],rows=counts)

def main():
    p=argparse.ArgumentParser()
    for name in ['source','candidate','field','plan']:p.add_argument('--'+name,type=Path,required=True)
    a=p.parse_args()
    check(a.plan.is_dir(),'missing prior plan')
    field=field_report(a.field)
    original=run(a.source)
    prior=run(a.candidate)
    new=run(a.candidate,True)
    check(original==prior,'raw 296 vs baseline rolling slice or numerical change')
    check(prior['trainN']==[300,300,300,300,300,300,300,300,300,300],'baseline mismatch')
    check(new['trainN']==[1200,1200,1200,1200,300,300,300,659,300,579],'selection mismatch')
    check(new['developmentN']==prior['developmentN']==1200,'development policy drift')
    check(new['stepsEpoch1']==38 and prior['stepsEpoch1']==10,'optimizer batch size/last batch')
    check(new['gradients']==prior['gradients']==854,'differential coverage')
    print(json.dumps(dict(field294=field,priorAnd296=prior,candidate=new,
        trainNColumns=['SOFTMAX_LINEAR','OVR_LOGISTIC','MLP_D32_16_10','HISTOGRAM_TREE','FIXED_GRAPH','BOUND_MLP','EXPERT_HEDGE','suffix800','suffix441','history4300'],
        constantScoreColumns=['selectedCalibration','state','ece','binaryBrier','binaryBrierAt0.3'],
        modelColumns=['selectedEpoch1Based','executedEpochs','totalSteps','selectedHits','bestHitsAcrossExecutedEpochs','ce','brierDiv10','meanTop3Probability','top3ObservedFraction'],
        verification='host-only synthetic PIT feature, fixed seed, no device/performance or formal evidence',passed=True),sort_keys=True))

if __name__=='__main__':main()
