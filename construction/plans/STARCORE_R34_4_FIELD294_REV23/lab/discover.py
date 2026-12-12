"""The actual Java frequency, z-score and K3 methods. Reuse the same dev data, no release."""
from common import *
from breeding import build
def run(src,report):
    def code(n):return (src/V/(n+'.java')).read_text()
    with tempfile.TemporaryDirectory() as temp:
        t=P(temp)
        build(src,t,True)
        a=code('PolicyAstR27')
        ops=[next(l for l in a.splitlines()if 'case "'+op+'": for (int i = 0; i < len; i++) v[i] =' in l)for op in ['min','max','mul','sub']]
        methods='\n'.join([part(code('FeatureCacheR27'),'double[] freq('),part(a,'private static void rowWise('),
                 part(code('SetIntersectionPolicyR30'),'static int mask(').replace('ReplayEvaluatorR27.top3','top3'),
                 part(code('ReplayEvaluatorR27'),'static void top3(')])
        s=(R/'lab/Discovery.java').read_text().replace('// SOURCE_METHODS',methods).replace('// SOURCE_SWITCH','\n'.join(ops))
        (t/'Discovery.java').write_text(s)
        shutil.copy(R/'patch/BranchR23.java',t)
        host.compile_java(t)
        _,rows=field.audit(field.raw(report));(t/'calendar').write_text(field.serialize(rows))
        cmd=['java','-Xmx512m','-cp',t,host.PKG+'.strategyv2.Discovery',t/'calendar']
        actual=json.loads(sp.check_output(cmd))
        changed=json.loads(sp.check_output(cmd+['flip']))
        def identity(o):
            return [(r['policyHash'],r['parents'],r['hits'][:2],r['distinct'],r['repeatBehavior']) for r in o['rounds']]
        need(identity(actual)==identity(changed) and actual['rounds']!=changed['rounds'],'observation label dependence')
        actual['observationLabelsRotatedWithoutReselection']=True
        return actual
if __name__=='__main__':
    with staged(P(sys.argv[1]))as base:
        apply(base,R/'patch/W07.patch')
        print(json.dumps(run(base,P(sys.argv[2])),indent=2,sort_keys=True))
