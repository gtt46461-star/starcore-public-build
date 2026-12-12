"""Compile the two proposed replacements over the unmodified REV17 candidate, in an isolated directory."""
from pathlib import Path as P
import subprocess,sys,os,json
def verify(a,tmp):
    root=a.candidate.resolve();jar=a.android.resolve(strict=True)
    if a.classes:classes=a.classes.resolve(strict=True)
    else:
        # Keep the exact REV17 compiler command, resource and type facades.
        # Work on an already prepared candidate. Skip code generation to avoid touching its checkout.
        old=a.plan.resolve().with_name('STARCORE_R34_4_FIELD294_REV17')/'tools/compile17.py'
        src=old.read_text()
        src=src[:src.index("    run(sys.executable,")]+src[src.index("    base=root/'app/src/main'"):]
        src=src.replace('with tempfile.TemporaryDirectory() as d:','with tempfile.TemporaryDirectory() as unused:').replace('dest=P(d)','dest=P(__file__).resolve().parent')
        driver=tmp/'compile_host.py';driver.write_text(src)
        result=json.loads(subprocess.check_output([sys.executable,'-B',driver,'--source',root,'--android',jar]))
        if result['production']!=1411 or result['generated']!=2:raise ValueError('unexpected sources')
        classes=tmp/'out'
    path=tmp/'app/src/main/java/com/ethk3/novaonepro'
    fixture=root/'verification/canonical/tests/audit_cp12/runtime_research/tests/MutationOperatorsCP12Test.java'
    tests=tmp/'tests';tests.mkdir();fixed=tmp/'fixed';fixed.mkdir()
    cp=os.pathsep.join(map(str,[tests,classes,jar]))
    def compile(out,*sources):
        subprocess.run(['javac','-proc:none','-encoding','UTF-8','-cp',cp,'-d',out,*sources],check=True)
    compile(tests,fixture,P(__file__).with_name('Proof19.java'))
    compile(fixed,path/'ResearchFeedbackCP12.java',path/'r952/MutationGraphCP12.java')
    def run(mode,classpath):
        return subprocess.check_output(['java','-Xmx256m','-cp',classpath,'com.ethk3.novaonepro.r952.Proof19',root/'app/src/main/assets/cp4_atom_registry.jsonl',mode],text=True).strip().split()
    before=run('base',cp);after=run('fixed',str(fixed)+os.pathsep+cp)
    if before[0]!=after[0] or before[1:]!=['50','150','50','0'] or after[1:]!=['50','150','150','1']:raise ValueError('expected crossover change missing')
    return dict(baseline=list(map(int,before[1:])),patched=list(map(int,after[1:])),order='parentHistory,donorHistory,childHistory,childMatrixRefs',plainChildUnchanged=True,removedPrimaryBindingRejected=True,scope='HOST_ORIGINAL_COMPILER_REAL_ATOM_SPECS_CONTROLLED_PARENTS')
