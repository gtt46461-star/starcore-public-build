"""Run production replay-window readers and training core in the earlier controlled host adapter."""
from common import *
def build(src,t):
    # First build the earlier adapters, then replace the mock dataset and split, recompile everything.
    host.build(src,t)
    shutil.copy(src/V/'JsonR27.java',t)
    v=src/V
    for n in ['ReplayDatasetR27','SplitR27']:
        shutil.copy(v/(n+'.java'),t)
    (t/'HostSupport.java').write_text('package '+host.PKG+'.strategyv2; class ExecutionBudgetR26{static void poll(){}}')
    s=(t/'AtomReplayR27.java').read_text()
    a=s.index('class ReplayDatasetR27 {');b=s.index('public class AtomReplayR27 {')
    orig=(src/J/'AtomReplayR27.java').read_text()
    model=(v/'ModelSurfaceProviderR30.java').read_text()
    need('public static final int HISTORY_ROWS=480;'in model,'history bound')
    s=s[:a]+'class ModelSurfaceProviderR30{static final int HISTORY_ROWS=480;'+part(model,'public static String historyHash(')+'}\n'+s[b:]
    s=s[:s.index(' public static Frame sample(')]+part(orig,'public static final class VisibleFrame')+part(orig,'public static VisibleFrame buildAsOf(')+'}\n'
    s=s.replace('import java.util.*;','import java.util.*;\nimport com.ethk3.novaonepro.strategyv2.ReplayDatasetR27;')
    (t/'AtomReplayR27.java').write_text(s)
    (t/'Study.java').unlink()
    shutil.copy(R/'lab/Clock.java',t)
    shutil.copy(R/'patch/AtomInputPlanR23.java',t)
    need('FREEZE_MARGIN_MS = 5000' in (v/'LiveShadowsR27.java').read_text(),'cutoff')
    runtime=(v/'AtomNetRuntimeR30.java').read_text()
    for name in ['AtomReplayR27.build(data,row,row+1)','AtomReplayR27.buildAsOf(recent,t,cutoff)','AtomReplayR27.buildAsOf(slot,slot.size()-1,System.currentTimeMillis())','label.open-LiveShadowsR27.FREEZE_MARGIN_MS']:need(name in runtime,name)
    host.compile_java(t)
def run(src,report):
    _,rows=field.audit(field.raw(report))
    with tempfile.TemporaryDirectory() as name:
        t=P(name);build(src,t)
        (t/'calendar').write_text(field.serialize(rows))
        out=sp.check_output(['java','-Xmx768m','-cp',t,host.PKG+'.strategyv2.Clock',t/'calendar']).decode()
    return json.loads(out)
if __name__=='__main__':
    with staged(P(sys.argv[1])) as a:print(json.dumps(run(a,P(sys.argv[2])),indent=2,sort_keys=True))
