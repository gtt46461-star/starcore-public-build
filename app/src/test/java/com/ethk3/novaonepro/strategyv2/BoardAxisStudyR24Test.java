package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardAxisStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;

public final class BoardAxisStudyR24Test {
    static BoardGrowthR24 driver(EvalContextR27 c){
        return new BoardGrowthR24(c,new CreationBudgetR31(71,1L<<40,1L<<32),0,new LinkedHashMap<>());
    }
    @Test public void anArbitraryLinearMixtureIsNeverNew(){
        var projector=new Projection();
        double[] x=new double[400],z=new double[400],m=new double[100];
        for(int i=0;i<x.length;i++)x[i]=.1+.01*StrictMath.cos(i*(i+1.));
        for(int i=0;i<x.length;i++)for(int h=0;h<4;h++)
            z[i]+=(i/100+h+1)*(x[100*h+i%100]-.1);
        projector.fit(x,z);
        assertEquals(4,projector.base);assertEquals(projector.base,projector.n);
        assertEquals(0.,projector.resolve(1,2,m,128).strength,0.);
        for(int j=0;j<100;j++){m[j]=StrictMath.sin(j);z[100+j]+=m[j];}
        projector.fit(x,z);
        Fit f=projector.resolve(1,2,m,128);
        assertEquals(1,f.dim);assertTrue(f.evaluate(m)>0.);
        for(int k=0;k<4;k++){
            double sum=0.;for(int i=0;i<100;i++)sum+=(x[100*k+i]-.1)*f.vector[i];
            assertEquals(0.,sum,1e-12);
        }
        for(int i=0;i<100;i++)m[i]=-m[i];
        assertTrue(f.evaluate(m)<0.);
        Arrays.fill(m,0.);
        assertEquals(0.,projector.resolve(1,2,m,128).strength,0.);
    }
    @Test public void inverseIsAReversedWordAndImmediateCancellationIsRejected(){
        int a=extend(0,2),b=extend(extend(0,-3),5);
        int forward=compose(a,b,false),reverse=compose(a,b,true);
        assertEquals(extend(extend(a,-3),5),forward);
        assertEquals(extend(extend(a,-5),3),reverse);
        assertEquals(-1,compose(b,b,true));assertEquals(-1,compose(forward,forward,false));
        var d=ReplayDatasetR27.synthetic(140,7711,null);
        int[] p=new int[10],q=p.clone(),r=q.clone(),tmp=r.clone();
        map(d,120,a,p,tmp);map(d,120,b,q,tmp);map(d,120,reverse,r,tmp);
        for(int i=0;i<10;i++)assertEquals(p[i],q[r[i]]);
        Winner tie=new Winner();
        Fit first=new Fit(3,0,1),second=new Fit(5,0,1);
        first.strength=second.strength=.03;tie.add(first);tie.add(second);assertNull(tie.unique());
    }
    // This function only constructs a test label. The assignment is
    // chosen AFTER the proposal is sealed, to try to confirm or break it.
    static int[] permutation(Fit q,boolean reverse){
        int size=1<<K;
        int[] prior=new int[size],ans=new int[K];
        double[] best=new double[size];Arrays.fill(best,Double.NEGATIVE_INFINITY);best[0]=0.;
        for(int mask=0;mask<size-1;mask++){
            int cell=Integer.bitCount(mask)*K;
            for(int j=0;j<K;j++)if((mask&(1<<j))==0){
                int next=mask|(1<<j);
                double v=best[mask]+(reverse?-1.:1.)*q.vector[cell+j];
                if(v>best[next]){best[next]=v;prior[next]=j;}
            }
        }
        int mask=size-1;
        for(int i=K-1;i>=0;i--){int j=prior[mask];ans[i]=j;mask^=1<<j;}
        return ans;
    }
    static int[][] change(ReplayDatasetR27 d,Fit f,int from,int to,boolean reverse){
        int[] p=permutation(f,reverse);
        int[][] out=d.draws.clone();
        int[] a=new int[K],b=new int[K],tmp=new int[K],inv=new int[K];
        for(int t=from;t<to;t++){
            map(d,t,f.x,a,tmp);map(d,t,f.y,b,tmp);inverse(b,inv);
            out[t]=new int[K];
            for(int i=0;i<K;i++)out[t][i]=d.draws[t-1][inv[p[a[i]]]];
            assertTrue(ReplayDatasetR27.legal(out[t]));
        }
        for(int t=to;t<d.size();t++)out[t]=null;
        return out;
    }
    @Test public void thirdBlockCanOnlyVetoAndOutsideLabelsAreNeverRead(){
        int stop=900,depth=10;
        var d=ReplayDatasetR27.synthetic(1900,9125,null);
        var split=SplitR27.of(d,null);
        var shapes=new HashSet<String>();int confirmed=0,multi=0;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null)){
            var g=driver(c);
            for(int h=14;h<=20;h++){
                String op=BoardGeometryR24.law("I"+h);
                var original=learn(g,op,0,stop,depth,1,2);
                assertEquals(depth,original.depth);
                assertArrayEquals(new int[]{290,290,290},original.dates);
                assertTrue(original.explored<=limit(depth));
                if(original.row==0)continue;
                shapes.add(original.row+"/"+original.column);
                if(symbols(original.row)+symbols(original.column)>2)multi++;
                if(original.selected<=original.base+EPS)continue;
                var blocks=OrderedMovementR24.partition(g,0,stop,depth);
                Fit proposed=new Workspace(g,op,blocks,depth).fit(original.row,original.column);
                try(var positive=new EvalContextR27(f,split,change(d,proposed,600,stop,false));
                    var negative=new EvalContextR27(f,split,change(d,proposed,600,stop,true))){
                    var pos=learn(driver(positive),op,0,stop,depth,1,2);
                    var neg=learn(driver(negative),op,0,stop,depth,1,2);
                    for(Plan got:Arrays.asList(pos,neg)){
                        assertEquals(original.row,got.row);assertEquals(original.column,got.column);
                        assertEquals(original.selected,got.selected,0.);
                        assertEquals(original.base,got.base,0.);
                        assertEquals(original.explored,got.explored);
                    }
                    assertEquals(REJECT,neg.state);
                    if(pos.ready())confirmed++;
                }
            }
            assertThrows(IllegalArgumentException.class,()->learn(g,BoardGeometryR24.MODE,0,split.trainTo+1,8,1,2));
            assertEquals(SHORT,learn(g,BoardGeometryR24.REGRET,0,50,5,1,2).state);
        }
        System.out.println("CONTROLLED_AXIS_ONLY paths="+shapes.size()+" composed="+multi+" confirmedByConstructedLabel="+confirmed);
        assertTrue(shapes.size()>=2);assertTrue(multi>=1);assertTrue(confirmed>=1);
    }
    @Test public void conditionalSelectionBeatsIndependentMarginalPairing(){
        var d=ReplayDatasetR27.synthetic(1150,7001,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var g=driver(c);
            var w=new Workspace(g,BoardGeometryR24.REGRET,OrderedMovementR24.partition(g,0,480,4),4);
            // Controlled scores exercise only pair selection. The strongest
            // two individual arms erase each other. The conditional partner
            // contributes more than either arm alone.
            for(int i=1;i<=6;i++){
                int a=extend(0,OrderedMovementR24.signed(i));
                w.fit(a,0).strength=a==1?.09:.01;
                w.fit(0,a).strength=a==2?.08:.02;
                if((a&31)!=1)w.fit(1,a).strength=.04;
                if((a&31)!=2)w.fit(a,2).strength=.04;
            }
            w.fit(1,3).strength=.14;w.fit(3,2).strength=.11;
            var singleRow=w.fit(1,0);var singleCol=w.fit(0,2);
            assertSame(w.fit(1,3),conditional(w,singleRow,singleCol,4));
            w.fit(1,3).strength=.10;
            assertSame(w.fit(3,2),conditional(w,singleRow,singleCol,4));
            w.fit(1,3).strength=.12;
            assertNull(conditional(w,singleRow,singleCol,4));
        }
    }
    @Test public void delayedRevealsAndFutureRowsCannotVoteWithAnEarlierTimestamp(){
        var d0=ReplayDatasetR27.synthetic(1800,3396,null);
        var records=new ArrayList<ReplayDatasetR27.Row>();
        for(int t=0;t<d0.size();t++){
            String issue=String.format(Locale.ROOT,"202001%02d%04d",1+t/1440,t%1440+1);
            long open=1577836800000L+t*60000L;
            long delay=t<720&&t%53==9?90000000L:500L;
            records.add(new ReplayDatasetR27.Row(issue,t+1L,d0.draws[t],open,open+delay,
                    ReplayDatasetR27.READER_ABI_R31,"DRAW_FIRST_SEEN"));
        }
        var d=ReplayDatasetR27.of(records);
        var split=SplitR27.of(d,null);var masked=d.draws.clone();
        for(int t=0;t<d.size();t++)if(t>=720||t%53==9)masked[t]=null;
        String law=BoardGeometryR24.ODDS;
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,split,null);
            var sealed=new EvalContextR27(f,split,masked)){
            var g=driver(c);
            var a=learn(g,law,0,720,7,1,2);
            var b=learn(driver(sealed),law,0,720,7,1,2);
            assertTrue(a.explored>0);
            assertEquals(JsonR27.write(BoardAxisReceiptR24.encode(a,law)),
                    JsonR27.write(BoardAxisReceiptR24.encode(b,law)));
        }
    }
    @Test public void actualPaidGenerationsReachSealedResearchAndRejectTampering(){
        var d=ReplayDatasetR27.synthetic(1640,7411,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var g=driver(c);var random=new StatsR27.SplitMix(33);
            var children=new ArrayList<PolicySpecR27>();
            for(int h=14;h<=20;h++){
                String law=BoardGeometryR24.law("I"+h);
                var child=g.create(random,null,null,law);assertNotNull(law,child);
                assertEquals(0,child.position);children.add(child);
                var trial=g.issued.get(child.ast);
                assertNotNull(trial.get(KEY));
                assertTrue(((Number)trial.get("axisStudyUnits")).longValue()>0);
                assertEquals(law,BoardPreferenceR24.base(child.ast));
            }
            g.bind(children);
            var note=new LinkedHashMap<String,Object>();
            BoardAxisReceiptR24.publish(note,JsonR27.parse(JsonR27.write(g.trials)));
            var out=new StringBuilder();
            BoardAxisReceiptR24.append(out,note);
            assertTrue(out.toString().contains("家族独立选路"));
            for(int h=14;h<=20;h++)assertTrue(out.toString().contains(BoardGeometryR24.title(BoardGeometryR24.law("I"+h))));
            var trial=g.trials.get(0);
            var encoded=new ArrayList<Object>((List<?>)trial.get(KEY));
            trial.put(KEY,encoded);
            Object prior=encoded.set(2,APPLIED);
            encoded.set(16,"fake");
            assertThrows(IllegalStateException.class,()->BoardAxisReceiptR24.publish(new HashMap<>(),g.trials));
            encoded.set(2,prior);encoded.set(16,"");
            trial.put("axisStudyUnits",0L);
            assertThrows(IllegalStateException.class,()->BoardAxisReceiptR24.publish(new HashMap<>(),g.trials));
            var limited=new BoardGrowthR24(c,new CreationBudgetR31(1,50000L,50000L),0,new HashMap<>());
            assertEquals(BUDGET,discover(limited,BoardGeometryR24.MODE,0,600,11,3,4,new HashMap<>()).state);
            assertEquals(0L,limited.budget.spentThisGeneration());
        }
    }
}
