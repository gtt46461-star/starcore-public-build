package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;


import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;

public class PermutationWordR24Test {
    static int move(int[][] x,int t,int slot,int word){
        for(;word>0;word/=8){
            int letter=word%8,latest=t-(letter+1)/2;
            int from=latest-((letter&1)==0?1:0);
            int to=latest-1+((letter&1)==0?1:0);
            int digit=x[from][slot];
            slot=0;while(x[to][slot]!=digit)slot++;
        }
        return slot;
    }
    static ReplayDatasetR27 planted(int code,int mode,long seed) {
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(3000,seed,null);
        int[][] x=new int[d.size()][];
        Random rng=new Random(seed+7);
        for(int t=0;t<x.length;t++){
            int[] a=x[t]=d.draws[t].clone();
            if(t<5)continue;
            int p=move(x,t,0,code);
            if(mode==1){
                int n=0,s=0;
                do{
                    if(rng.nextInt(++n)==0)p=s;
                    s=move(x,t,s,code);
                }while(s!=0);
            }
            double z=rng.nextDouble();
            if(z<.06)continue;
            if(z<(mode==0?.32:.21))p=2;
            int wanted=x[t-1][p];
            int at=0;while(a[at]!=wanted)at++;
            a[at]=a[0];a[0]=wanted;
        }
        return d.withDraws(x);
    }
    @Test public void completeLanguageRejectsCancellationsDirectLagsAndDuplicateOrbits(){
        Set<Integer> path=new HashSet<>(),cycle=new HashSet<>();
        for(int i=1;i<(1<<15);i++){
            if(valid(PATH,1,i)){
                path.add(i);
                assertEquals(i,reverse(reverse(i)));
                assertTrue(length(i)>=2&&length(i)<=5);
            }
            if(valid(CYCLE,8,i)){
                assertTrue(i<reverse(i));
                assertFalse(valid(CYCLE,8,reverse(i)));
                cycle.add(i);
            }
        }
        // 6 * (5 + 25 + 125 + 625) reduced words. Two collapse to raw lags.
        assertEquals(4678,path.size());assertEquals(2340,cycle.size());
        for(int i:new int[]{0,-11,1,6,7,8,17,append(4,2),append(append(6,4),2),32768,Integer.MAX_VALUE}){
            assertFalse(valid(PATH,3,i));
            assertNotNull(rangeAndCausality(leaf(PATH,3,i)));
        }
        assertFalse(valid(CYCLE,11,9));
        assertFalse(valid(PATH,0,11));
        assertFalse(valid("perm_route",1,11));
        assertNotEquals(explain(PATH,1,11),explain(CYCLE,1,11));
        assertNotEquals(explain(PATH,1,11),explain(PATH,1,25));
    }

    @Test public void independentlyAppliedLettersCommuteWithRenamingAndCannotReadTheirTarget(){
        ReplayDatasetR27 a=ReplayDatasetR27.synthetic(330,6721L,null);
        int[][] x=new int[a.size()][];
        for(int i=0;i<x.length;i++){
            x[i]=a.draws[i].clone();
            for(int j=0;j<10;j++)x[i][j]=11-x[i][j];
        }
        ReplayDatasetR27 b=a.withDraws(x);
        for(String op:new String[]{PATH,CYCLE}){
            int words=0;
            for(int code=9;code<32768;code+=17)if(valid(op,1,code)){
                words++;
                double[] out=new double[a.size()*10],renamed=out.clone();
                fill(a,op,1,code,a.size(),out);
                fill(b,op,1,code,b.size(),renamed);
                for(int t=0;t<a.size();t++){
                    if(t<4){
                        for(int j=0;j<10;j++)assertTrue(Double.isNaN(out[10*t+j]));
                        continue;
                    }
                    int endpoint=move(a.draws,t,0,code);
                    int mask=1<<endpoint;
                    if(op.equals(CYCLE))for(int p=endpoint;p!=0;){
                        p=move(a.draws,t,p,code);
                        mask|=1<<p;
                    }
                    for(int j=0;j<10;j++){
                        int d=a.draws[t-1][j]-1;
                        double want=((mask>>j)&1)==0?0:1./Integer.bitCount(mask);
                        assertEquals(want,out[t*10+d],0);
                        assertEquals(want,renamed[t*10+9-d],0);
                    }
                }
            }
            assertTrue(words>100);
        }
    }

    @Test public void gapsLateRowsFutureEditsAndAReusedBufferCannotLeak(){
        ReplayDatasetR27 d=CausalRowsR24Test.dataset(200,80,115,200);
        ReplayDatasetR27 altered=CausalRowsR24Test.dataset(200,80,115,144);
        for(String op:new String[]{PATH,CYCLE}){
            double[] out=new double[2000],other=out.clone();
            fill(d,op,1,11,200,out);
            fill(altered,op,1,11,200,other);
            assertArrayEquals(Arrays.copyOf(out,1450),Arrays.copyOf(other,1450),0);
            for(int row:new int[]{0,1,2,3,80,81,82,83,116,117,118,119})
                for(int k=0;k<10;k++)assertTrue(Double.isNaN(out[row*10+k]));
            for(int row:new int[]{4,79,84,115,120,121,144})
                assertTrue(Double.isFinite(out[row*10]));
            try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
                Node n=leaf(op,1,11);
                assertEquals(n.toString(),parse(n.toString()).toString());
                assertNull(rangeAndCausality(n));
                assertArrayEquals(out,eval(n,cache,1),0);
                assertArrayEquals(out,cache.leaf(op,1,1,11),0);
                try(ScopedScoresR31 shortRead=evalLabeledR24(n,cache,1,d.draws,145)){
                    for(int k=0;k<1450;k++)assertEquals(out[k],shortRead.at(k),0);
                    for(int k=1450;k<2000;k++)assertTrue(Double.isNaN(shortRead.at(k)));
                }
            }
            fill(d,op,1,11,17,out);
            for(int i=170;i<out.length;i++)assertTrue(Double.isNaN(out[i]));
            assertThrows(IllegalArgumentException.class,()->fill(d,op,1,17,20,out));
        }
    }
    @SuppressWarnings("unchecked")
    static Map<String,Object> map(Object value){return (Map<String,Object>)value;}

    @Test public void fitRecoversDifferentExecutableRelationsButMovingAnAnchorIsNotAnotherFamily(){
        Set<String> families=new HashSet<>(),structures=new HashSet<>();
        for(int mode:new int[]{0,1}){
            int code=mode==0?11:9;
            String law=mode==0?PATH:CYCLE;
            ReplayDatasetR27 d=planted(code,mode,1234);
            var r=SymbolicInductionR24Test.run(d);
            Map<String,Object> study=map(r.paper.get(WordInductionR24.KEY));
            Map<String,Object> trial=map(study.get(law));
            assertEquals(code,((Number)trial.get("word")).intValue());
            assertEquals(true,trial.get("acceptedInput"));
            assertEquals("SEND_TO_BIRTH_GATE",r.paper.get("result"));
            assertNotNull(r.proposal);
            assertTrue(r.proposal.ast.toString().contains(law));
            assertTrue(RepairCompatibilityR30R1.requiresNewParser(r.proposal));
            assertTrue(PolicyContractR30.violations(r.proposal).isEmpty());
            assertTrue(families.add(new FormulaMechanismR24(r.proposal).idea));
            assertTrue(structures.add(FormulaIdentityR341.structure(r.proposal)));
            WordInductionR24.verify(map(JsonR27.parse(JsonR27.write(r.paper))),r.proposal.ast);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);
                EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                InductionLedgerR24 ledger=new InductionLedgerR24();
                PolicySpecR27 born=ledger.reserve(ctx,0,12,6,SymbolicInductionR24Test.budget());
                assertNotNull(born);
                FormulaDescriptionR24 view=FormulaDescriptionR24.read(born.policyHash(),born.fullJson());
                assertEquals(born.ast.toString(),view.expression);
                assertTrue(view.recipe.contains(explain(law,1,code)));
                assertTrue(view.substantive);
                assertThrows(IllegalArgumentException.class,()->FormulaDescriptionR24.read("alias",born.fullJson()));
                var execution=FormulaExecutionR24.evaluate(ctx,born);
                var account=FormulaExecutionR24.measure(ctx,born,0,execution.trace);
                assertNotNull(account);
                assertTrue(account.used());
                assertEquals(born.policyHash(),account.policy);
                assertEquals(d.datasetHash,account.dataset);
                assertEquals(d.issues[ctx.split.trainTo-1],account.cut);
                assertEquals(d.issues[ctx.split.selectTo-1],account.last);
                assertTrue(account.hits<=account.acts&&account.acts<=account.scored);

                String json=JsonR27.write(ledger.snapshot());
                InductionLedgerR24 restored=InductionLedgerR24.restore(JsonR27.parse(json));
                assertTrue(restored.tracks(born));
                assertEquals(json,JsonR27.write(restored.snapshot()));
                // Recompute every target from the real-time scorer and the historical scorer.
                try(ScopedScoresR31 live=evalRealtimeScopedR31(born.ast,cache,1);
                    ScopedScoresR31 replay=evalLabeledR24(born.ast,cache,1,d.draws,ctx.split.selectTo)){
                    for(int i=10*ctx.split.selectFrom;i<10*ctx.split.selectTo;i++)
                        assertEquals(replay.at(i),live.at(i),0);
                }
            }
        }
        var a=SymbolicInductionR24.executable(leaf(PATH,1,9),1,0,1,"control");
        var b=SymbolicInductionR24.executable(leaf(PATH,4,11),1,0,1,"control");
        assertEquals(new FormulaMechanismR24(a).idea,new FormulaMechanismR24(b).idea);
        assertEquals(new FormulaMechanismR24(a).strategy,new FormulaMechanismR24(b).strategy);
        assertNotEquals(FormulaIdentityR341.programR24(a),FormulaIdentityR341.programR24(b));
    }

    @Test public void aFailingCheckCannotChooseAnotherProgramOrBorrowTheExternalVeto(){
        ReplayDatasetR27 d=planted(11,0,1234);
        int[] rows=new int[256];
        for(int i=0;i<256;i++)rows[i]=i+80;
        int end=rows[rows.length*2/3];
        int[][] changed=d.draws.clone();
        for(int i=end;i<changed.length;i++){
            changed[i]=changed[i].clone();
            int chosen=move(changed,i,0,11);
            int avoid=changed[i-1][chosen];
            if(changed[i][0]==avoid){changed[i][0]=changed[i][1];changed[i][1]=avoid;}
        }
        Map<String,Object> first=new LinkedHashMap<>(),later=new LinkedHashMap<>();
        WordInductionR24.discover(d,rows,256,1,1,first);
        WordInductionR24.discover(d.withDraws(changed),rows,256,1,1,later);
        Map<String,Object> good=map(map(first.get(WordInductionR24.KEY)).get(PATH));
        Map<String,Object> fail=map(map(later.get(WordInductionR24.KEY)).get(PATH));
        assertEquals(true,good.get("acceptedInput"));assertEquals(false,fail.get("acceptedInput"));
        for(String key:Arrays.asList("word","growCounts","frontiers","excessFitNats","tilt","attempts"))
            assertEquals(key,good.get(key),fail.get(key));
        for(int i=end;i<=rows[255];i++)changed[i]=d.draws[i];
        Map<String,Object> after=new LinkedHashMap<>();
        WordInductionR24.discover(d.withDraws(changed),rows,256,1,1,after);
        assertEquals(first,after);
    }

    @Test public void changingTheReceiptCannotAddProgramsOrEraseRejections(){
        var fitted=SymbolicInductionR24Test.run(planted(11,0,1234));
        String text=JsonR27.write(fitted.paper);
        for(int mode=0;mode<14;mode++){
            Map<String,Object> fit=map(JsonR27.parse(text)),g=map(fit.get(WordInductionR24.KEY)),p=map(g.get(PATH));
            switch(mode){
                case 0:p.put("acceptedInput",false);break;
                case 1:p.put("word",9);break;
                case 2:p.put("excessCheckNats",2000.);break;
                case 3:p.put("attempts",1);break;
                case 4:p.put("tilt",0.);break;
                case 5:g.put("anchor",5);break;
                case 6:g.put("checkFrom",g.get("growThrough"));break;
                case 7:((List<?>)p.get("checkCounts")).clear();break;
                case 8:((List<?>)p.get("frontiers")).clear();break;
                case 9:fit.remove(WordInductionR24.KEY);break;
                case 10:fit.remove(WordInductionR24.KEY);fit.remove("primaryLag");break;
                case 11:fit.remove("reservedCost");break;
                case 12:g.put("grammar","COMMUTATOR");break;
                case 13:g.put("omittedRootLag",3);break;
            }
            assertThrows(IllegalStateException.class,()->WordInductionR24.verify(fit,fitted.proposal.ast));
        }
        assertThrows(IllegalStateException.class,()->WordInductionR24.verify(fitted.paper,leaf(PATH,1,9)));
    }

    @Test public void removingAnUnproductiveRootKeepsThreeDistinctConstructions(){
        Set<List<Integer>> distinct=new HashSet<>();
        for(String op:new String[]{PATH,CYCLE})for(int omit=0;omit<=3;omit++)for(int offset:new int[]{0,3,7}){
            WordInductionR24.Grammar grammar=new WordInductionR24.Grammar(offset,omit);
            List<Integer> beam=Arrays.asList(1,2,3,4,5,6);
            Set<Integer> visited=new HashSet<>();
            for(int level=0;level<LIMIT;level++){
                List<Integer> candidates=grammar.next(op,beam);
                if(level==0){
                    assertFalse(candidates.isEmpty());
                    assertTrue(op+" "+omit+" "+offset,distinct.add(candidates));
                }
                if(candidates.isEmpty())break;
                for(int word:candidates){
                    assertTrue(valid(op,1,word));
                    assertTrue(visited.add(word));
                    int g=word&7,h=(word>>3)&7;
                    if(level==0){
                        assertNotEquals(omit,(g+1)/2);
                        if(op.equals(CYCLE))assertNotEquals(omit,((word>>(3*(length(word)-1)))+1)/2);
                    }
                    if(offset==0)assertEquals(2+level,length(word));
                    if(offset==3){
                        assertEquals(3+2*level,length(word));
                        assertEquals(inverse(g),word>>(3*(length(word)-1)));
                    }
                    if(offset==7){
                        assertEquals(4+level,length(word));
                        assertEquals(inverse(g),(word>>6)&7);
                        assertEquals(inverse(h),(word>>9)&7);
                    }
                }
                beam=candidates.subList(0,Math.min(WordInductionR24.WIDTH,candidates.size()));
            }
            assertTrue(visited.size()<=WordInductionR24.MAX_TRIALS/2);
        }
        assertThrows(IllegalArgumentException.class,()->new WordInductionR24.Grammar(2,0));
        assertThrows(IllegalArgumentException.class,()->new WordInductionR24.Grammar(7,4));
    }

    @Test public void commutatorsCollapseOnRotationsAndSeparateNoncommutingTranspositions(){
        int[][] draw=new int[4][10];
        int[] rotations={0,2,5,9};
        for(int t=0;t<4;t++)for(int j=0;j<10;j++)draw[t][j]=1+(j+rotations[t])%10;
        Frame frame=new Frame();
        frame.load(draw,4);
        List<Integer> tests=new WordInductionR24.Grammar(7,0).next(PATH,Arrays.asList(1,2,3,4,5,6));
        assertTrue(tests.contains(1+3*8+2*64+4*512));
        for(int w:tests)for(int j=0;j<10;j++){
            assertEquals(j,frame.walk(j,w));
            assertEquals(1<<j,frame.orbit(j,w));
        }
        draw[3]=draw[0].clone();
        draw[2]=new int[]{2,1,3,4,5,6,7,8,9,10};
        draw[1]=new int[]{3,1,2,4,5,6,7,8,9,10};
        frame.load(draw,4);
        int w=1+3*8+2*64+4*512;
        assertNotEquals(0,frame.walk(0,w));
        assertEquals(7,frame.orbit(0,w));
        for(int j=0;j<10;j++)assertEquals(move(draw,4,j,w),frame.walk(j,w));
    }

    @Test public void operatorShapePreservesWiringAndIgnoresLagRenaming(){
        assertEquals(shape(PATH,11),shape(PATH,25));
        assertEquals(shape(PATH,9),shape(PATH,27));
        assertNotEquals(shape(PATH,9),shape(PATH,11));
        assertNotEquals(shape(PATH,11),shape(PATH,12));
        assertEquals("ABab",shape(PATH,1+3*8+2*64+4*512));
        var a=SymbolicInductionR24.executable(leaf(PATH,1,11),1,0,1,"control");
        var b=SymbolicInductionR24.executable(leaf(PATH,1,25),1,0,1,"control");
        var c=SymbolicInductionR24.executable(leaf(PATH,1,9),1,0,1,"control");
        assertEquals(FormulaIdentityR341.structure(a),FormulaIdentityR341.structure(b));
        assertNotEquals(FormulaIdentityR341.structure(a),FormulaIdentityR341.structure(c));
        assertNotEquals(FormulaIdentityR341.programR24(a),FormulaIdentityR341.programR24(b));
        assertEquals(new FormulaMechanismR24(a).idea,new FormulaMechanismR24(c).idea);
    }
}
