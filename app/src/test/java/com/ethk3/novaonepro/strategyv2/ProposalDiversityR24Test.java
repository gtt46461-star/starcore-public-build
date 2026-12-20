package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ProposalDiversityR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.row;

public final class ProposalDiversityR24Test {
    private static Exposure fixture(int pos, int mask, int span, int ends){
        Exposure e=new Exposure(pos,span);
        for(int i=0;i<span;i++)if((ends&(i<span/2?1:2))!=0)e.add(i,mask);
        return e;
    }
    private static void fails(Runnable r){
        try{r.run();fail("accepted invalid exposure");}catch(IllegalStateException ok){}
    }
    @Test public void allPossibleIntersectionSizesAgainstEnumeration(){
        for(int k=0;k<=3;k++){
            int a=7,b=7<<(3-k);
            for(int location:new int[]{2,9}){
                double sum=0;int cnt=0;
                for(int i=0;i<10;i++)for(int j=0;j<10;j++)if((i==j)==(location==2)){
                    sum+=((a>>i&1)-.3)*((b>>j&1)-.3);cnt++;
                }
                assertEquals(location==2?10:90,cnt);
                var p=fixture(2,a,129,3);var q=fixture(location,b,129,3);
                int[] out=new int[10];
                double r=overlap(p,q,out),expected=sum/(cnt*.21);
                assertEquals(expected,cosine(out,0,location==2),1e-14);
                assertEquals(expected,cosine(out,5,location==2),1e-14);
                assertEquals(Math.pow(Math.max(0,expected),2),r,1e-14);
            }
        }
    }
    private static int randomTriple(Random rng){
        int mask=0;
        while(Integer.bitCount(mask)<3)mask|=1<<rng.nextInt(10);
        return mask;
    }
    @Test public void bitPackingMatchesIndependentScalarCountsAcrossWordsAndHalves(){
        Random r=new Random(99);
        for(int span:new int[]{2,3,63,126,127,128,129,130,131,257,1000,7431}){
            Exposure a=new Exposure(1,span),b=new Exposure(1,span);
            int[] q=new int[10],observed=new int[10];
            for(int t=0;t<span;t++){
                int i=t<span/2?0:5;
                int x=r.nextBoolean()?randomTriple(r):0;
                int y=r.nextInt(3)==0?x:r.nextBoolean()?randomTriple(r):0;
                if(x!=0){a.add(t,x);q[i]++;}
                if(y!=0){b.add(t,y);q[i+1]++;}
                if(x!=0&&y!=0){
                    q[i+2]++;q[i+3]+=Integer.bitCount(x&y);
                    if(x==y)q[i+4]++;
                }
            }
            double value=overlap(a,b,observed);
            assertArrayEquals(q,observed);
            assertEquals(value,overlap(b,a,observed),1e-14);
            assertTrue(value>=0&&value<=1);
        }
    }
    @Test public void disjointOrOneHalfOnlyIsNotPersistent(){
        var fixed=fixture(4,7,21,3);
        Exposure changed=new Exposure(4,21);
        for(int i=0;i<21;i++)changed.add(i,i<10?7:56);
        assertEquals(0,overlap(fixed,changed,new int[10]),0.);
        Exposure early=fixture(4,7,21,1),late=fixture(4,7,21,2);
        assertEquals(0,overlap(early,late,new int[10]),0.);
        fails(()->early.add(0,7));fails(()->late.add(21,7));
        fails(()->late.add(0,3));fails(()->early.add(10,1027));
        fails(()->overlap(early,fixture(5,7,20,3),new int[10]));
    }
    private static Map<String,Object> evidence(int n,int span){
        var meta=new LinkedHashMap<String,Object>();
        meta.put("abi",ABI);meta.put("scope",SCOPE);meta.put("state","MEASURED");
        meta.put("size",n);meta.put("rows",span);meta.put("formal",false);
        var ids=new ArrayList<String>();
        for(int i=0;i<n;i++)ids.add(StatsR27.sha256("formula"+i));
        meta.put("roster",ids);
        return meta;
    }
    @Test public void duplicateClassHasOneMassSparseKeepsOriginalFraction(){
        var clone=fixture(2,7,128,3);
        var other=fixture(2,56,128,3);
        var empty=fixture(2,7,128,0);
        var meta=evidence(5,128);
        try(var s=new ProposalDiversityR24(new Exposure[]{clone,clone,clone,other,empty},meta,null)){
            assertEquals(2.,(double)meta.get("mass"),1e-14);
            double[] w=(double[])meta.get("weights");
            assertArrayEquals(new double[]{1./3,1./3,1./3,1.,.5},w,1e-14);
            var rng=new StatsR27.SplitMix(194);
            for(int i=0;i<500;i++){
                draw(s,rng,5,0,-1);
                int x=draw(s,rng,5,1,-1);
                int y=draw(s,rng,5,2,x);
                assertNotEquals(x,y);if(x<3)assertTrue(y>=3);
            }
        }
        var parsed=row(JsonR27.parse(JsonR27.write(meta)));
        assertTrue(describe(parsed).contains("共同出手 128 次"));
        assertTrue(describe(parsed).contains("交叉配对 500 次"));
        for(String key:new String[]{"formal","mass","rows","maximum","counts","indices","locations","roster","abi","scope"}){
            var bad=new LinkedHashMap<>(parsed);bad.remove(key);fails(()->describe(bad));
        }
        parsed.put("counts",Arrays.asList(64,64,64,190,64,64,64,64,192,64));
        fails(()->describe(parsed));
    }
    @Test public void identicalParentsStillExploreWithoutSelfCrossOrExtraDraws(){
        Exposure e=fixture(6,7,50,3);
        var rng=new StatsR27.SplitMix(431);var ref=new StatsR27.SplitMix(431);
        try(var s=new ProposalDiversityR24(new Exposure[]{e,e,e},evidence(3,50),null)){
            for(int t=0;t<200;t++){
                int first=draw(s,rng,3,1,-1);
                assertEquals(ref.nextInt(3),first);
                int second=draw(s,rng,3,2,first);ref.nextInt(3);
                assertNotEquals(first,second);assertEquals(ref.state,rng.state);
            }
        }
        assertEquals(ref.nextInt(3),draw(null,rng,3,0,-1));
        assertEquals(ref.state,rng.state);
    }
    @Test public void sparseAndBudgetWaitStayVisibleWithoutInventingMeasurements(){
        var e=fixture(4,56,107,1);var meta=evidence(2,107);
        try(var s=new ProposalDiversityR24(new Exposure[]{e,e},meta,null)){
            assertEquals(0.,(double)meta.get("mass"),0.);
            assertArrayEquals(new double[]{1,1},(double[])meta.get("weights"),0.);
            assertTrue(describe(row(JsonR27.parse(JsonR27.write(meta)))).contains("无持续同向重合"));
            fails(()->draw(s,new StatsR27.SplitMix(0),2,2,-1));
        }
        meta.put("state","BUDGET_WAIT");
        fails(()->describe(meta));
        meta.remove("roster");meta.remove("weights");
        assertTrue(describe(meta).contains("无比较预算"));
    }
}
