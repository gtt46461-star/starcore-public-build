"""Extract the actual R27 AST editing and R01/R02 study consumers. No birth or qualification."""
from host import *
def build_test(src,tmp,patched):
    def read(name):return (src/V/(name+'.java')).read_text()
    gen,ast,mut,rc,cache=map(read,['StructureGeneratorRegistryR30','PolicyAstR27','MutationOpsR27','ResearchContextR30R1','FeatureCacheR27'])
    need(('moveWindowR22' in mut)==patched and ('applyWindowR22' in rc)==patched,'inconsistent edit')
    need('case "sub": for (int i = 0; i < len; i++) v[i] = k[0][i] - k[1][i];' in ast,'original scoring')
    need('W = {8, 32, 128, 512}' in gen and 'if(window>0)ast=researchWindow(ast,window);' in gen if not patched else 'ast=ctx.research.applyWindowR22(r,ast);' in gen,'generator link')
    for n in ['StatsR27','ResearchActionPolicyR33']:shutil.copy(src/V/(n+'.java'),tmp)
    code='package '+PKG+'.strategyv2;\nimport java.util.*;\nclass CooperativeContinuationR26{static void poll(){}}\n'
    code+='class PolicyAstR27 {\n'+ast[ast.index('    public enum Type'):ast.index('    /** R31-B07-C02:')]+part(ast,'static boolean pos(')+ast[ast.index('    public static List<Node> nodes('):ast.index('    public static Node withParam(')]+part(ast,'public static Node withInts(')+part(ast,'private static void rowWise(')+'''
    static double[] vector(int window){
     double[] z=new double[10],x=new double[10];
     for(int i=0;i<window;i++)x[(i/7+i%3)%10]++;
     rowWise(x,z,1,0);return z;
    }
}
class FeatureCacheR27 {
'''+next(x for x in cache.splitlines() if 'int[] WINDOWS =' in x)+'}\n'
    code+='class MutationOpsR27{'+part(mut,'static int windowed(')+(part(mut,'static PolicyAstR27.Node moveWindowR22(') if patched else '')+'}\n'
    code+='class StructureGeneratorRegistryR30 {'+part(gen,'static PolicyAstR27.Node z(')+part(gen,'static PolicyAstR27.Node researchWindow(')
    if patched:code+=part(gen,'static boolean orderedContrastR22(')
    code+='}\nclass ResearchContextR30R1 {\n'+next(l for l in rc.splitlines() if 'private final Map<String,Map<String,Object>> frames=' in l)
    code+=part(rc,'void use(String view)')+part(rc,'public int window(')
    if patched:code+=part(rc,'PolicyAstR27.Node applyWindowR22(')
    else:code+='PolicyAstR27.Node applyWindowR22(StatsR27.SplitMix r, PolicyAstR27.Node ast){int window=window(r,0);if(window>0)ast=StructureGeneratorRegistryR30.researchWindow(ast,window);return ast;}'
    code+='''
 static PolicyAstR27.Node contrast(int p,int a,int b){
  return PolicyAstR27.op("sub",StructureGeneratorRegistryR30.z(PolicyAstR27.leaf("freq",p,a)),StructureGeneratorRegistryR30.z(PolicyAstR27.leaf("freq",p,b)));
 }
 static void need(boolean b){if(!b)throw new AssertionError();}
 static int at(PolicyAstR27.Node n,int k){return n.kids[k].kids[0].ints[1];}
 public static void main(String[] args){
  int tries=0,zero=0,same=0,inverted=0,invalid=0,alias=0,accepted=0,refused=0;
  int[] w={8,32,128,512};
  for(int pos=1;pos<=10;pos++)for(int a:w)for(int b:w)if(a<b)for(int h:w){
   PolicyAstR27.Node old=contrast(pos,a,b), edit=StructureGeneratorRegistryR30.researchWindow(old,h);
   int x=at(edit,0),y=at(edit,1);
   need(at(old,0)==a&&at(old,1)==b&&edit.kids[0].kids[0].ints[0]==pos&&edit.kids[1].kids[0].ints[0]==pos);
   need(x==h||y==h);tries++;if(x==y)same++;if(x>y)inverted++;if(edit.equals(old))alias++;
   double[] s=PolicyAstR27.vector(x),t=PolicyAstR27.vector(y);boolean flat=true;
   for(int k=0;k<10;k++)if(Math.abs(s[k]-t[k])>1e-12)flat=false;
   if(flat)zero++;
  }
  int rngDiff=0,noEditRefs=0,edits=0,missingRefs=0,throttle=0;
  for(int kind=0;kind<2;kind++)for(int seed=0;seed<128;seed++){
   ResearchContextR30R1 r=new ResearchContextR30R1();String key=kind==0?"R01":"R02";
   r.frames.put(key,Map.of("cells",List.of(Map.of("window",512,"position",1,"target","ODD_BINARY","value",0.63,"supportCalendarIssues",512,"lower95",0.001))));
   r.runs.put(key,"run");r.used.add("other");
   PolicyAstR27.Node n=contrast(1,8,32), m=r.applyWindowR22(new StatsR27.SplitMix(seed),n);
   if(!m.equals(n)){edits++;if(!r.used.contains("run"))missingRefs++;}else throttle++;
   for(PolicyAstR27.Node inert:List.of(PolicyAstR27.leaf("trans1"),PolicyAstR27.leaf("freq",1,512))){
    r.used.clear();r.used.add("other");
    StatsR27.SplitMix actual=new StatsR27.SplitMix(seed),control=new StatsR27.SplitMix(seed);
    need(r.applyWindowR22(actual,inert).equals(inert));
    new ResearchContextR30R1().applyWindowR22(control,inert);
    if(actual.state!=control.state)rngDiff++;
    if(r.used.contains("run"))noEditRefs++;
    need(r.used.contains("other"));
   }
  }
  int[] all=FeatureCacheR27.WINDOWS;
  for(int a=0;a<all.length;a++)for(int b=a+1;b<all.length;b++)for(int side=0;side<2;side++)for(int dir:new int[]{-1,1}){
   PolicyAstR27.Node orig=contrast(1,all[a],all[b]);int idx=side==0?2:4,which=side==0?a:b;
   PolicyAstR27.Node result=METHOD;
   if(result==null){refused++;continue;}
   accepted++;if(result.equals(orig)||at(result,0)>=at(result,1))invalid++;
  }
  System.out.printf("{\\"inertRngDiff\\":%d,\\"cases\\":%d,\\"identical\\":%d,\\"reversed\\":%d,\\"zeroOnProbe\\":%d,\\"keptPair\\":%d,\\"edited\\":%d,\\"fallback\\":%d,\\"noEditRefs\\":%d,\\"lostRefs\\":%d,\\"mutationReturned\\":%d,\\"mutationNoOpOrInvalid\\":%d,\\"mutationRefusal\\":%d}%n",rngDiff,tries,same,inverted,zero,alias,edits,throttle,noEditRefs,missingRefs,accepted,invalid,refused);
 }
}
'''
    if not patched:need('int nw = Math.max(0, Math.min(FeatureCacheR27.WINDOWS.length - 1, w + (r.chance(0.5) ? 1 : -1)))' in mut,'old boundary')
    call='MutationOpsR27.moveWindowR22(orig,idx,1,which,dir)' if patched else 'PolicyAstR27.replace(orig,idx,PolicyAstR27.leaf("freq",1,all[Math.max(0,Math.min(all.length-1,which+dir))]))'
    (tmp/'Test.java').write_text(code.replace('=METHOD;', '='+call+';'))
    compile_java(tmp)
    return json.loads(sp.check_output(['java','-cp',str(tmp),PKG+'.strategyv2.ResearchContextR30R1']))
def check(src,patched):
    with tempfile.TemporaryDirectory() as d:return build_test(src,P(d),patched)
if __name__=='__main__':print(json.dumps(dict(before=check(P(sys.argv[1]),False),after=check(P(sys.argv[2]),True)),sort_keys=True,indent=2))
