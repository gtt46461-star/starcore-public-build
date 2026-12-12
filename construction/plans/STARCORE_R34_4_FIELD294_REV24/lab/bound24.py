"""Exercise the actual attach/bound functions. Ledger, ancestry and identity providers are test doubles."""
import sys,tempfile,json,subprocess,ast,copy
from pathlib import Path as P
ROOT=P(__file__).resolve().parents[1]
def require(ok,msg):
    if not ok:raise ValueError(msg)
def run(src):
    path='tools/r344/build_identity.py';e='release/field211_execution_policy.json'
    b='release/field211_plan_binding.json';r='release/vivo293_repair.json'
    read=lambda f:json.loads(f.read_bytes())
    base=read(src/b);post=read(src/r);policy=read(src/e)
    def build(f,exe):
        g=dict(Path=P,BINDING=b,EXECUTION_FILE=e,git=lambda *a:b'1',safe=lambda p,n:p/n,
               require=require,identity=lambda *a:base,read=read,execution_binding=lambda *a:exe)
        tree=ast.parse(f.read_text())
        tree.body=[x for x in tree.body if isinstance(x,ast.FunctionDef)and x.name in ('attach_execution','bound')]
        exec(compile(tree,'selected_r344','exec'),g)
        d=g['attach_execution'](src,dict(fieldRepair211=base))
        return d,lambda x,y:g['bound'](src,identity_record=x,build=y)
    d,check=build(src/path,post)
    try:check(d,d)
    except ValueError as ex:require(str(ex)=='FIELD_EXECUTION_RECEIPT_BINDING','unexpected fail')
    else:raise AssertionError('mismatch not reproduced')
    rejected=0
    with tempfile.TemporaryDirectory()as td:
        f=P(td)/path;f.parent.mkdir(parents=True);f.write_bytes((src/path).read_bytes())
        subprocess.run(['git','apply',ROOT/'patch/W01-bound.patch'],cwd=td,check=True)
        for exe,field in [(post,'postDeliveryRepair'),(policy,'fieldExecutionR344')]:
            d,check=build(f,exe)
            require(check(d,copy.deepcopy(d))==base,'valid')
            for a in ('omit','change','conflict'):
                bad=copy.deepcopy(d)
                if a=='omit':bad.pop(field)
                elif a=='change':bad[field]['schema']='forged'
                else:bad['fieldExecutionR344'if field=='postDeliveryRepair'else 'postDeliveryRepair']={'x':1}
                for pair in [(bad,d),(d,bad)]:
                    try:check(*pair)
                    except ValueError:rejected+=1
                    else:raise AssertionError(a)
    return dict(originalMismatch=True,afterPositive=2,rejected=rejected,scope='ISOLATED_BINDING_FUNCTIONS')
if __name__=='__main__':print(json.dumps(run(P(sys.argv[1])),indent=2))
