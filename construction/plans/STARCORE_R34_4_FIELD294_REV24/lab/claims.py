"""Recompile original decision methods against the proposed pure retry policy."""
from pathlib import Path as P
import json,sys,subprocess as sp,shutil,tempfile
ROOT=P(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT.with_name(ROOT.name[:-2]+'22')/'lab'))
from host import part,J,compile_java
def run(src):
    with tempfile.TemporaryDirectory()as td:
        t=P(td)
        def read(f):return(src/J/(f+'.java')).read_text()
        d=read('DatabaseCoordinator');p=read('R36AnalysisLeasePolicyR365');s=read('AnalysisRequestStoreR36')
        header='package com.ethk3.novaonepro;\n'
        constants=''.join(l for l in s.splitlines()if 'public static final String 'in l and any(' '+k+' ='in l for k in 'REQUESTED RUNNING RETRY_WAIT EXPIRED CANONICAL_COMMITTED FAILED_TERMINAL'.split()))
        refusal=part(d,'public static final class WriteRejectedR31').replace('implements com.ethk3.novaonepro.strategyv2.FailureDispositionR31.ClassifiedFailure','').replace('@Override','')
        code=header+'class DatabaseCoordinator{static String safe(String s){return s==null?"":s.trim();}'+part(d,'public enum CommitOutcome')+refusal+part(d,'public static final class TransactionResult')+'}\nclass AnalysisRequestStoreR36{'+constants+'}\nclass R36AnalysisLeasePolicyR365{'+part(p,'public enum Decision')+part(p,'public static Decision decide(')+part(p,'private static String safe(')+'}'
        (t/'Support.java').write_text(code)
        for f in ['patch/ClaimRecoveryR24.java','lab/Claims.java']:shutil.copy(ROOT/f,t)
        compile_java(t)
        out=dict(line.split() for line in sp.check_output(['java','-cp',t,'com.ethk3.novaonepro.Claims']).decode().splitlines())
        want={'clean':'RETRY_ORIGINAL_ONCE','stale':'STOP_STALE','frozen':'READ_EXISTING','drawn':'STOP_DRAWN'}
        for name,items in [('WAIT_OWNER','live wait'),('REJECT_FAILURE','wrongPhase integrity'),('END_BUDGET','clock spent closing retry'),('HOLD_RECONCILE','foreign diagnostic committed unknown missing')]:
            want.update(dict.fromkeys(items.split(),name))
        if out!=want:raise ValueError(out)
        return out
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),sort_keys=True,indent=2))
