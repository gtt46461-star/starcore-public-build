package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.RelationCircuitR24.*;
import static com.ethk3.novaonepro.strategyv2.CircuitPolicyR24.*;

public final class CircuitPolicyR24Test {
    static long sample(){return push(1,3);}
    static int slot(int[] a,int v){
        for(int i=0;i<K;i++)if(a[i]==v)return i;
        throw new AssertionError();
    }
    static int[] shuffle(Random random){
        int[] v={0,1,2,3,4,5,6,7,8,9};
        for(int i=K;i>1;i--){
            int q=random.nextInt(i);int k=v[q];v[q]=v[i-1];v[i-1]=k;
        }
        return v;
    }
    // An independent signed two-hop mechanism. Four paths meet at a
    // candidate slot. No production matrix operations, learner, selection
    // routine, verification thresholds or numerical optimizer in the label.
    static ReplayDatasetR27 planted(int n,int turn,int seed,int change,int gap,int delay,int renaming){
        var clock=CausalRowsR24Test.dataset(n,gap,-1,n);
        var rng=new Random(seed);int[][] d=new int[n][K];
        var rows=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<n;t++){
            if(t<7||rng.nextInt(5)==0){
                d[t]=shuffle(rng);
                for(int i=0;i<K;i++)d[t][i]++;
            }else{
                int[] a=d[t-1];int used=0;
                for(int i:shuffle(rng)){
                    int[] v=new int[K];
                    for(int s=1;s<=2;s++){
                        int j=slot(a,d[t-1-s][i]);
                        v[slot(a,d[t-4][j])]+=s==1?1:-1;
                        v[slot(a,d[t-7][j])]+=s==1?-1:1;
                    }
                    int best=-1;
                    for(int j:shuffle(rng))if((used&(1<<j))==0&&(best<0||(t<turn?v[j]>v[best]:v[j]<v[best])))best=j;
                    d[t][i]=a[best];used|=1<<best;
                }
            }
            var value=d[t].clone();
            for(int i=0;i<K;i++)value[i]=(value[i]-1+renaming+(t>=change?3:0))%K+1;
            long open=clock.openTimeR31[t],known=open+50000;
            if(delay>0&&t%delay==0)known+=60000L*(1+t%4);
            rows.add(new ReplayDatasetR27.Row(clock.issues[t],clock.ordinals[t],value,open,known,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        return ReplayDatasetR27.of(rows);
    }
    static double[] run(ReplayDatasetR27 d,String op,long code,int end,Cut mode,Audit a){
        var result=new double[d.size()*K];fill(ast(op,code),d,2,d.draws,end,result,mode,a);return result;
    }
    static int[] assess(ReplayDatasetR27 d,double[] p,int from,int to){
        return RemapPolicyR24Test.evaluate(d,p,from,to);
    }
    @Test public void visibleCoordinatesAreExactAndDigitNamesCannotCreateAnAdvantage(){
        var d=planted(560,290,1600,560,303,13,0);
        var relabel=planted(560,290,1600,560,303,13,6);
        var hidden=planted(560,290,1600,238,303,13,0);
        var c=new Clock(d);
        for(int t=0;t<d.size();t++){
            boolean split=c.advance(t);
            assertEquals(t==303,split);
            int q=t-1;while(q>=0&&!c.time.visible(q))q--;
            assertEquals(q,c.anchor);
            if(t==303)assertEquals(-1,c.anchor);
        }
        for(String law:Arrays.asList(SWAP,CYCLE)){
            var a=new Audit();a.from=190;
            var p=run(d,law,sample(),560,Cut.FULL,a);
            var other=run(relabel,law,sample(),560,Cut.FULL,null);
            var prefix=run(hidden,law,sample(),239,Cut.FULL,null);
            assertArrayEquals(Arrays.copyOf(p,239*K),Arrays.copyOf(prefix,239*K),0.);
            assertTrue(a.late>0&&a.delayed>0&&a.dropped>0&&a.learned>0);
            assertTrue(a.missing>=2&&a.issued>200);
            assertEquals((a.used+a.cold)*(SWAP.equals(law)?45:240),a.comparisons);
            for(int t=0;t<d.size();t++)for(int k=0;k<K;k++)
                assertEquals(p[t*K+k],other[t*K+(k+6)%K],0.);
            var fixed=new Audit();run(d,law,sample(),560,Cut.IMMEDIATE,fixed);
            assertEquals(0,fixed.delayed);assertTrue(fixed.available<a.available);
            var frozen=new Audit();run(d,law,sample(),560,Cut.FROZEN,frozen);
            assertEquals(0,frozen.issued+frozen.learned);
        }
    }
    @Test public void realConditionalFitsArePaidOnHeldOutSyntheticAssignments(){
        int n=1090,turn=615;
        var d=planted(n,turn,7371,n,-1,-1,0);
        for(String op:Arrays.asList(SWAP,CYCLE)){
            var a=new Audit();var p=run(d,op,sample(),n,Cut.UNGUARDED,a);
            var first=assess(d,p,140,turn);var last=assess(d,p,turn+115,n);
            var q=run(d,op,sample(),n,Cut.LIFETIME,null);
            var fixed=assess(d,q,turn+115,n);
            var simple=run(d,op,sample(),n,Cut.NO_MATRIX,null);
            var ref=assess(d,simple,140,turn);
            System.out.println("PROBE_CIRCUIT SYNTHETIC "+op+" "+Arrays.toString(first)+" omit="+Arrays.toString(ref)
                    +" tail="+Arrays.toString(last)+" lifetime="+Arrays.toString(fixed)
                    +" trials="+a.starts+" adopted="+a.adopted+" switched="+a.gained+"/"+a.lost);
            assertTrue(first[0]>400&&first[2]>first[0]/2&&first[2]>ref[1]);
            assertTrue(a.starts>0&&a.alt>0&&a.paired>0);
            assertTrue(last[0]>310&&last[2]>last[0]/2);
            // A takeover is an outcome, not the success condition.
            // Keep the weak challenger as a negative control. This is
            // a seeded engineering test, not a performance threshold.
            var onset=assess(d,p,turn,turn+115);var reference=assess(d,q,turn,turn+115);
            if(CYCLE.equals(op)){
                assertTrue(a.reversed>0&&a.adopted>0);
                assertTrue(onset[2]>reference[1]&&last[2]>fixed[1]);
                var fresh=run(d,op,sample(),n,Cut.UNGUARDED_COLD,null);
                assertTrue(last[2]>assess(d,fresh,turn+115,n)[1]);
            }else{
                assertTrue(a.reversed>0&&a.pruned>0&&a.lost>=a.gained);
                assertEquals(0,a.adopted);
                assertArrayEquals(q,p,0.);
            }
        }
    }
    @Test public void arbitraryLagChangesRemainVariantsAndInvalidGraphsCannotCompile(){
        long full=sample();long other=push(5,6);
        assertEquals(form(full,true),form(other,true));
        assertNotEquals(form(full,false),form(other,false));
        for(int j=1;j<4;j++){
            long q=push(1,(j<<8)|3);
            assertNotEquals(form(full,true),form(q,true));
            assertEquals(q,word(ast(SWAP,q)));
            full=push(full,(j<<8)|3);
        }
        assertFalse(valid(1));assertFalse(valid(push(1,65)));
        assertFalse(valid(push(1,STRIDE)));assertFalse(valid(push(0,1)|(8L<<60)));
        assertThrows(IllegalArgumentException.class,()->ast(SWAP,1));
    }
    @Test public void aDifferentMatrixDirectionIsRequiredForAResidualFeature(){
        var frame=new RelationFrameR24();
        frame.root=frame.work[0];frame.trunk=frame.work[1];
        var rng=new Random(1375);
        for(int i=0;i<CELLS;i++){frame.trunk[i]=rng.nextGaussian();frame.atom[i]=rng.nextGaussian();}
        assertTrue(project(frame.trunk)&&project(frame.atom));
        for(int i=0;i<CELLS;i++)frame.root[i]=frame.trunk[i]-2*frame.atom[i];
        assertTrue(project(frame.root));frame.isolate();assertFalse(frame.extra);
        assertTrue(join(frame.trunk,frame.atom,frame.tmp,frame.root,BRACKET));
        frame.isolate();assertTrue(frame.extra);
        assertEquals(0.,RelationFrameR24.dot(frame.detail,frame.trunk),1.e-12);
        assertEquals(0.,RelationFrameR24.dot(frame.detail,frame.atom),1.e-12);
    }
}
