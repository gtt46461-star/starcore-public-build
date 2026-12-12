 // Inserted inside the extracted ResearchContextR30R1 for this test only.
 static PolicyAstR27.Node contrast(int pos,int lo,int hi){
  return PolicyAstR27.op("sub",PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",pos,lo)),
                     PolicyAstR27.op("zscore",PolicyAstR27.leaf("freq",pos,hi)));
 }
 static PolicySpecR27 spec(PolicyAstR27.Node n){
  return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
         new PolicySpecR27.Meta("I15","GENERATE",Collections.emptyList(),0,7,"host"));
 }
 static int sign(PolicyAstR27.Node n){
  int a=n.kids[0].kids[0].ints[1],b=n.kids[1].kids[0].ints[1];return Integer.compare(b,a);
 }
 static boolean bad(PolicyAstR27.Node n){
  if(n.op.equals("sub")&&n.kids[0].equals(n.kids[1]))return true;
  for(PolicyAstR27.Node k:n.kids)if(bad(k))return true;return false;
 }
 static PolicyAstR27.Node nested(PolicyAstR27.Node n){
  return PolicyAstR27.op("mix",.7,n,PolicyAstR27.op("zscore",PolicyAstR27.leaf("gap",1)));
 }
 static void need(boolean b){if(!b)throw new AssertionError();}
 static boolean hint(String name,Map<String,Object> row,int seed){
  ResearchContextR30R1 obj=new ResearchContextR30R1();
  obj.frames.put(name,Map.of("cells",List.of(row)));obj.runs.put(name,"test");
  PolicyAstR27.Node ast=contrast(1,8,32);
  StatsR27.SplitMix r=new StatsR27.SplitMix(seed);
  PolicyAstR27.Node n=obj.APPLY(r,ast);
  boolean changed=!n.equals(ast);need(changed==obj.used.contains("test"));return changed;
 }
 public static void main(String[] args){
  Map<String,Object> out=new TreeMap<>();
  int badNested=0,direct=0,rev=0;
  int[] sizes={8,32,128,512};
  for(int p=1;p<=10;p++)for(int a:sizes)for(int b:sizes)if(a<b)for(int h:sizes){
   PolicyAstR27.Node x=contrast(p,a,b);
   PolicyAstR27.Node d=StructureGeneratorRegistryR30.researchWindow(x,h);
   PolicyAstR27.Node n=StructureGeneratorRegistryR30.researchWindow(nested(x),h);
   if(bad(n))badNested++;
   if(sign(d)==1)direct++;
   if(sign(StructureGeneratorRegistryR30.researchWindow(contrast(p,b,a),h))==-1)rev++;
   need(PolicyContractR30.violations(spec(n)).isEmpty());
  }
  out.put("nestedCollapsed",badNested);out.put("directValid",direct);out.put("reverseValid",rev);
  int badMut=0,edits=0,roots=0;
  int[] ws=FeatureCacheR27.WINDOWS;
  for(int i=0;i<ws.length;i++)for(int j=i+1;j<ws.length;j++)for(int k:new int[]{0,1})for(int dir:new int[]{-1,1}){
   PolicyAstR27.Node base=contrast(1,ws[i],ws[j]);
   int leaf=k==0?2:4;
   if(MutationOpsR27.moveWindowR22(base,leaf,1,k==0?i:j,dir)!=null)roots++;
   PolicyAstR27.Node r=MutationOpsR27.moveWindowR22(nested(base),leaf+1,1,k==0?i:j,dir);
   if(r!=null){edits++;if(bad(r)||sign(r.kids[0])!=1)badMut++;}
  }
  out.put("nestedMutations",edits);out.put("rootMutationReturned",roots);out.put("badMutation",badMut);
  Set<String> library=new HashSet<>(),different=new HashSet<>();
  for(int p=1;p<=10;p++)for(int a:sizes)for(int b:sizes)if(a<b)
   library.add(spec(contrast(p,a,b)).policyHash());
  need(library.size()==60);
  int self=0,collapsed=0,newborn=0,same=0,tried=0;
  for(int p=1;p<=10;p++)for(int a:sizes)for(int b:sizes)if(a<b){
   PolicySpecR27 x=spec(contrast(p,a,b));
   if(CrossoverOpsR27.input(x,x,new StatsR27.SplitMix(7),1)!=null)self++;
   for(int h:sizes){
    PolicySpecR27 y=spec(PolicyAstR27.leaf("freq",p,h));
    PolicySpecR27 z=CrossoverOpsR27.input(x,y,new StatsR27.SplitMix(7),1);tried++;
    if(z!=null){
     need(PolicyContractR30.violations(z).isEmpty());
     if(bad(z.ast))collapsed++;
     else if(z.policyHash().equals(x.policyHash())||z.policyHash().equals(y.policyHash()))same++;
     else {newborn++;different.add(z.policyHash());}
    }
   }
  }
  out.put("crossUnique",different.size());out.put("baselineSet",library.size());
  different.removeAll(library);out.put("crossOutsideSet",different.size());
  out.put("crossSelfAccepted",self);out.put("crossCollapsed",collapsed);out.put("crossNew",newborn);out.put("crossIdentical",same);out.put("crossTried",tried);
  int rng=0,foreign=0,invalid=0,r01=0,r02=0;
  for(int seed=0;seed<128;seed++){
   ResearchContextR30R1 obj=new ResearchContextR30R1();
   PolicyAstR27.Node ast=contrast(1,8,32);StatsR27.SplitMix r=new StatsR27.SplitMix(seed);long before=r.state;
   need(obj.APPLY(r,ast).equals(ast));if(r.state!=before)rng++;
   Map<String,Object> a=new HashMap<>(Map.of("window",512,"position",1,"target","ODD_BINARY","value",.61,
          "supportCalendarIssues",512,"status","RESEARCH_HYPOTHESIS"));
   if(hint("R01",a,seed))r01++;a.put("position",7);if(hint("R01",a,seed))foreign++;
   Map<String,Object> b=new HashMap<>(Map.of("window",512,"target","ODD_BINARY","status","DESCRIPTIVE_RESEARCH_ONLY",
       "calendarIssues",256,"completeBlocks",4,"lossTarget","BINARY_BRIER","lower95",.01,"upper95",.04));
   if(hint("R02",b,seed))r02++;
   for(String k:new String[]{"window","calendarIssues","completeBlocks","status","upper95","lossTarget","target"}){
    Map<String,Object> c=new HashMap<>(b);
    c.put(k,k.equals("window")?(Object)Double.valueOf(512.5):k.equals("calendarIssues")||k.equals("completeBlocks")?Integer.valueOf(1):k.equals("upper95")?(Object)Double.valueOf(-.1):"UNSUPPORTED");
    if(hint("R02",c,seed))invalid++;
   }
  }
  out.put("validR01",r01);out.put("validR02",r02);out.put("contextDrift",rng);out.put("foreignR01",foreign);out.put("invalidR02",invalid);
  System.out.println(JsonR27.write(out));
 }
}
class FailureProfileR30{
 static FailureProfileR30 missing(PolicySpecR27 a){return new FailureProfileR30();}
 List<Integer> prioritize(List<PolicyAstR27.Node> a,List<Integer> b){return b;}
 String reason(){return "controlled";}
 static boolean legal(PolicySpecR27 a){return PolicyContractR30.violations(a).isEmpty();}
}
class EvalContextR27{FailureProfileR30 failureProfile(PolicySpecR27 a){return new FailureProfileR30();}}
class CooperativeContinuationR26{static void poll(){}}
