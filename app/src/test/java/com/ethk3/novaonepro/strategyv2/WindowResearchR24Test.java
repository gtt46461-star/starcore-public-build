package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.lang.reflect.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** R22/R23 acceptance grid executed by the application evaluator, not an extracted DSL. */
public final class WindowResearchR24Test {
    static final int[] SIZES={8,32,128,512};
    static Node z(int p,int w){return op("zscore",leaf("freq",p,w));}
    static Node pair(int p,int lo,int hi){return op("sub",z(p,lo),z(p,hi));}
    static Node nest(Node n){return op("mix",.7,n,op("zscore",leaf("gap",1)));}
    static PolicySpecR27 spec(Node n){
        return new PolicySpecR27(n,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,
                new PolicySpecR27.Meta("I15","GENERATE",Collections.emptyList(),0,7,"grid"));
    }
    static int at(Node n,int side){return n.kids[side].kids[0].ints[1];}
    static int sign(Node n){return Integer.compare(at(n,1),at(n,0));}
    static boolean varies(double[] scores){
        for(int i=0;i<scores.length;i+=10)for(int j=1;j<10;j++)
            if(Double.isFinite(scores[i])&&Double.isFinite(scores[i+j])&&Math.abs(scores[i+j]-scores[i])>1e-12)return true;
        return false;
    }
    @Test public void allDirectionsRequireNonflatActualScoresAndIndependentKeys(){
        Set<String> start=new HashSet<>(),cross=new HashSet<>(),cells=new HashSet<>();
        Set<Node> checked=new HashSet<>();
        int accepted=0,total=0,rejected=0,self=0;
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(1050,731,new int[0]);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
            for(int p=1;p<=10;p++)for(int a:SIZES)for(int b:SIZES)if(a<b){
                Node root=pair(p,a,b);
                PolicySpecR27 x=spec(root);
                assertTrue(start.add(x.policyHash()));
                PolicySpecR27 sameParent=CrossoverOpsR27.input(x,x,new StatsR27.SplitMix(7),1);
                assertNull(sameParent);
                GenerationProbeR24.change("A21","self|"+p+"|"+a+"-"+b,root,sameParent==null?null:sameParent.ast);
                assertNull(CrossoverOpsR27.subtree(x,x,new StatsR27.SplitMix(7),1));self++;
                for(int h:SIZES){
                    for(String type:List.of("root","nested","reverse")){
                        boolean reverse=type.equals("reverse"),nested=type.equals("nested");
                        Node before=nested?nest(root):reverse?pair(p,b,a):root;
                        Node edited=StructureGeneratorRegistryR30.researchWindow(before,h);
                        Node editedPair=nested?edited.kids[0]:edited;
                        String id=type+"|"+p+"|"+a+"-"+b+"|"+h;
                        assertTrue(cells.add(id));
                        GenerationProbeR24.change("A20",id,before,edited);
                        assertEquals(id,reverse?-1:1,sign(editedPair));
                        assertTrue(at(editedPair,0)==h||at(editedPair,1)==h);
                        assertEquals(p,editedPair.kids[0].kids[0].ints[0]);
                        assertEquals(p,editedPair.kids[1].kids[0].ints[0]);
                        assertEquals(a,at(root,0));assertEquals(b,at(root,1));
                        if(h==a||h==b)assertEquals(before,edited);
                        assertTrue(PolicyContractR30.violations(spec(edited)).isEmpty());
                        if(checked.add(editedPair))assertTrue(id,varies(PolicyAstR27.eval(editedPair,cache,p)));
                        System.out.println("R24_WINDOW "+id+" "+at(editedPair,0)+" "+at(editedPair,1));
                    }
                    total++;
                    PolicySpecR27 donor=spec(leaf("freq",p,h));
                    PolicySpecR27 child=CrossoverOpsR27.input(x,donor,new StatsR27.SplitMix(7),1);
                    GenerationProbeR24.change("A21","cross|"+p+"|"+a+"-"+b+"|"+h,root,child==null?null:child.ast);
                    if(child==null){rejected++;continue;}
                    assertTrue(PolicyContractR30.violations(child).isEmpty());assertEquals(1,sign(child.ast));
                    assertNotEquals(x.policyHash(),child.policyHash());assertNotEquals(donor.policyHash(),child.policyHash());
                    accepted++;cross.add(child.policyHash());
                }
            }
        }
        assertEquals(720,cells.size());assertEquals(240,total);assertEquals(60,self);
        assertEquals(120,checked.size());assertEquals(60,start.size());assertEquals(120,accepted);assertEquals(120,rejected);
        assertEquals(50,cross.size());cross.removeAll(start);assertTrue(cross.isEmpty());
        System.out.println("R24_WINDOW_CROSS accepted=120 rejected=120 selfRejected=60 distinct=50 outside=0");
    }
    @Test public void endpointMovesRejectBothInvalidNeighborsAndNeverInvertASibling(){
        int[] windows=FeatureCacheR27.WINDOWS;
        for(int depth=0;depth<=2;depth++)for(int sign:new int[]{-1,1}){
            int total=0,changed=0;
            for(int a=0;a<windows.length;a++)for(int b=a+1;b<windows.length;b++)
            for(int side:new int[]{0,1})for(int dir:new int[]{-1,1}){
                int first=sign==1?a:b,second=sign==1?b:a;
                Node original=pair(1,windows[first],windows[second]);
                for(int i=0;i<depth;i++)original=nest(original);
                int k=side==0?first:second;
                Node output=MutationOpsR27.moveWindowR22(original,depth+(side==0?2:4),1,k,dir);
                total++;
                if(depth<=1&&sign==1)GenerationProbeR24.change("A21",(depth==0?"root":"nested")+"|"
                        +windows[a]+"-"+windows[b]+"|"+side+"|"+dir,original,output);
                boolean allowed=false;
                for(int delta:new int[]{-1,1})if(k+delta>=0&&k+delta<windows.length&&k+delta!=(side==0?second:first))allowed=true;
                assertEquals(allowed,output!=null);
                if(output!=null){
                    changed++;assertNotEquals(original,output);
                    for(int i=0;i<depth;i++){assertEquals(original.kids[1],output.kids[1]);output=output.kids[0];original=original.kids[0];}
                    assertEquals(sign,sign(output));assertEquals(at(original,1-side),at(output,1-side));
                    assertEquals(1,Math.abs(Arrays.binarySearch(windows,at(output,side))-k));
                }
            }
            assertEquals(60,total);assertEquals(56,changed);
        }
        Node n=pair(1,8,32);
        assertSame(n,StructureGeneratorRegistryR30.researchWindow(n,999));
        assertNull(MutationOpsR27.moveWindowR22(n,2,1,0,0));
        assertNull(MutationOpsR27.moveWindowR22(n,-1,1,0,1));
        assertNull(MutationOpsR27.moveWindowR22(n,99,1,0,1));
        assertFalse(CrossoverOpsR27.validCrossR23(spec(nest(n)),spec(z(1,8)),spec(nest(pair(1,512,32))),false));
        assertFalse(CrossoverOpsR27.validCrossR23(spec(nest(n)),spec(z(1,8)),spec(nest(pair(1,32,32))),false));
        assertTrue(CrossoverOpsR27.validCrossR23(spec(nest(n)),spec(z(1,128)),spec(nest(pair(1,8,128))),false));
    }
    private static ResearchContextR30R1 empty()throws Exception{
        Constructor<ResearchContextR30R1> c=ResearchContextR30R1.class.getDeclaredConstructor(String.class,long.class);
        c.setAccessible(true);
        return c.newInstance(StatsR27.sha256("unit test"),1);
    }
    private static Object field(ResearchContextR30R1 ctx,String key)throws Exception{
        Field f=ctx.getClass().getDeclaredField(key);f.setAccessible(true);return f.get(ctx);
    }
    @SuppressWarnings("unchecked")
    private static boolean useHint(String view,Map<String,Object> cell,int seed,Node ast,boolean expert)throws Exception{
        ResearchContextR30R1 ctx=empty();
        ((Map<String,Object>)field(ctx,"frames")).put(view,Map.of("cells",List.of(cell)));
        ((Map<String,String>)field(ctx,"runs")).put(view,"original");
        Set<String> used=(Set<String>)field(ctx,"used");used.add("prior");
        StatsR27.SplitMix r=new StatsR27.SplitMix(seed);
        long before=r.state;
        boolean changed=expert?ctx.applyWindowR24(r,512,1)!=512:!ctx.applyWindowR23(r,ast,1).equals(ast);
        assertEquals(before,r.state);assertTrue(used.contains("prior"));
        assertEquals(changed,used.contains("original"));return changed;
    }
    @Test public void absentWrongAndInertSuggestionsCannotClaimAdoptionOrMovePrimaryRng()throws Exception{
        Node n=pair(1,8,32);
        int inert=0,success1=0,success2=0,invalid=0;
        for(int seed=0;seed<128;seed++){
            StatsR27.SplitMix r=new StatsR27.SplitMix(seed);long state=r.state;
            assertEquals(n,empty().applyWindowR23(r,n,1));assertEquals(state,r.state);
            Map<String,Object> a=new HashMap<>(Map.of("window",512,"position",1,"target","ODD_BINARY","value",.61,
                    "supportCalendarIssues",512,"status","RESEARCH_HYPOTHESIS"));
            assertFalse(useHint("R01",a,seed,n,false)); // no SELECT denominator on the old projection
            a.put("eligibleSelectIssueCount",512);a.put("lookbackRows",512);
            a.put("baselineProbability",.5);a.put("test",WindowExposureR24.TEST);
            Map<String,Object> b=new HashMap<>(Map.of("window",512,"target","ODD_BINARY","status","DESCRIPTIVE_RESEARCH_ONLY",
                    "calendarIssues",256,"completeBlocks",4,"lossTarget","BINARY_BRIER","lower95",.01,"upper95",.04));
            for(Node x:List.of(leaf("trans1"),leaf("freq",1,512))){
                assertFalse(useHint("R01",a,seed,x,false));assertFalse(useHint("R02",b,seed,x,false));inert+=2;
            }
            assertFalse(useHint("R01",a,seed,n,true));assertFalse(useHint("R02",b,seed,n,true));
            if(useHint("R01",a,seed,n,false))success1++;
            if(useHint("R02",b,seed,n,false))success2++;
            a.put("position",7);assertFalse(useHint("R01",a,seed,n,false));
            for(String key:List.of("window","calendarIssues","completeBlocks","status","upper95","lossTarget","target")){
                Map<String,Object> c=new HashMap<>(b);
                c.put(key,key.equals("window")?(Object)512.5:key.equals("calendarIssues")||key.equals("completeBlocks")?(Object)1:
                        key.equals("upper95")?(Object)0.0:"invalid");
                assertFalse(useHint("R02",c,seed,n,false));invalid++;
            }
        }
        assertEquals(512,inert);assertEquals(896,invalid);assertEquals(96,success1);assertEquals(96,success2);
        System.out.println("R24_WINDOW_HINT inert="+inert+" invalid="+invalid+" R01="+success1+" R02="+success2);
    }
}
