"""Cross-check the original selector and AST. Profile prioritisation is a deterministic test double."""
from common import *
def build(base,t,after):
    def raw(n):return (base/V/(n+'.java')).read_text()
    for name in ['StatsR27','JsonR27','PolicySpecR27','PolicyContractR30','ResearchActionPolicyR33','CrossoverOpsR27']:
        shutil.copy(base/V/(name+'.java'),t)
    ast=raw('PolicyAstR27')
    (t/'PolicyAstR27.java').write_text(ast[:ast.index('    // ------------------------------------------------------------------ evaluation')]+ast[ast.index('    public static List<Node> nodes('):])
    mut=raw('MutationOpsR27');reg=raw('StructureGeneratorRegistryR30');ctx=raw('ResearchContextR30R1')
    need('applyWindowR23(r,ast,tp)' in reg if after else 'applyWindowR22(r,ast)' in reg,'caller drift')
    code='package '+host.PKG+'.strategyv2;\nimport java.util.*;\n'
    code+='class SetIntersectionPolicyR30{'+part(raw('SetIntersectionPolicyR30'),'public static boolean exact(')+'}\n'
    code+='class FeatureCacheR27{'+''.join(x for x in raw('FeatureCacheR27').splitlines() if 'int[] WINDOWS =' in x or 'int[] HALF_LIVES =' in x)+'}\n'
    code+='class MutationOpsR27{'+part(mut,'static int windowed(')+part(mut,'static PolicyAstR27.Node moveWindowR22(')+part(mut,'interface Pred ')+part(mut,'static List<Integer> indices(')+'}\n'
    code+='class StructureGeneratorRegistryR30{'+reg[reg.index('    // '):reg.index('    public abstract static class Generator')]+'}\n'
    code+='class StructureStudyR30R1{'+''.join(l for l in raw('StructureStudyR30R1').splitlines()if 'WINDOWS=' in l or 'TARGETS=' in l)+'}\n'
    start=' PolicyAstR27.Node applyWindowR'+('23' if after else '22')+'('
    code+='class ResearchContextR30R1{\n'+next(l for l in ctx.splitlines() if 'private final Map<String,Map<String,Object>> frames=' in l)+'\n'
    code+=part(ctx,'void use(String view)')+ctx[ctx.index(start):ctx.index(' /** Exact K3 source-window')]
    code+=(R/'lab/Cross.java').read_text().replace('APPLY(r,ast)','applyWindowR23(r,ast,1)' if after else 'applyWindowR22(r,ast)')
    (t/'Harness.java').write_text(code)
    host.compile_java(t)
    return json.loads(sp.check_output(['java','-cp',t,host.PKG+'.strategyv2.ResearchContextR30R1']))
def run(base):
    with tempfile.TemporaryDirectory()as td,tempfile.TemporaryDirectory()as td2:
        before=build(base,P(td),False)
        apply(base,R/'patch/W07.patch')
        after=build(base,P(td2),True)
    for k in ['nestedCollapsed','badMutation','crossCollapsed','crossSelfAccepted','contextDrift','invalidR02','foreignR01']:
        need(before[k]>0 and after[k]==0,k)
    for k in ['validR01','validR02','crossNew','reverseValid','directValid']:
        need(after[k]>0,k)
    need(after['directValid']==240 and after['reverseValid']==240 and after['rootMutationReturned']==56,'prior windows')
    return dict(before=before,after=after,scope='METHODS_AND_ORIGINAL_AST_CONTRACT_ONLY')
if __name__=='__main__':
    with staged(P(sys.argv[1])) as a:print(json.dumps(run(a),indent=2,sort_keys=True))
