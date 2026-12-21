package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ProposalDiversityR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.row;

public final class ProposalVolumeR24Test {
    // Four policies are mixtures in the same incidence space. Two use
    // independent assignment coordinates, one repeats with a new target.
    static int[][] sets={{7,7,7,7},{7,56,7,56},{56,7,56,7},{56,56,56,56},{7,7,7,7}};
    static Exposure[] inputs(){
        var all=new Exposure[sets.length];
        for(int i=0;i<all.length;i++){
            all[i]=new Exposure(i<4?2:3,4);
            for(int t=0;t<4;t++)all[i].add(t,sets[i][t]);
        }
        return all;
    }
    static Map<String,Object> report(){
        var m=new LinkedHashMap<String,Object>();
        m.put("state","MEASURED");m.put("abi",ABI);m.put("scope",SCOPE);
        m.put("size",sets.length);m.put("rows",4);m.put("formal",false);
        var roster=new ArrayList<String>();
        for(int i=0;i<sets.length;i++)roster.add(StatsR27.sha256("parent/"+i));
        m.put("roster",roster);
        return m;
    }
    static double inner(int i,int j){
        if((i==4)!=(j==4))return 0.;
        double v=0.;
        for(int t=0;t<4;t++)if(sets[i][t]==sets[j][t])v+=.25;
        return v;
    }
    // Fresh dense solve on the selected columns. No incremental update.
    static double solve(int[] ids,int n,int query){
        double[][] a=new double[n][n+1];
        for(int i=0;i<n;i++){
            for(int j=0;j<n;j++)a[i][j]=(i==j?1.:0.)+inner(ids[i],ids[j]);
            a[i][n]=inner(ids[i],query);
        }
        for(int k=0;k<n;k++){
            double v=a[k][k];assertTrue(v>0.);
            for(int j=k;j<=n;j++)a[k][j]/=v;
            for(int i=0;i<n;i++)if(i!=k){
                double z=a[i][k];for(int j=k;j<=n;j++)a[i][j]-=z*a[k][j];
            }
        }
        double y=1.;
        for(int i=0;i<n;i++)y-=inner(ids[i],query)*a[i][n];
        return y;
    }
    @Test public void eachParentIsConditionedOnTheWholePrefix(){
        var meta=report();
        try(var d=new ProposalDiversityR24(inputs(),meta,null)){
            int[] order={1,2,1,2,3,1,2,1,1,0,4,0,2,2};
            for(int k=0;k<=order.length;k++){
                for(int i=0;i<sets.length;i++)assertEquals(solve(order,k,i),d.volume.remaining(i),1.e-12);
                if(k==2){
                    assertEquals(1.,d.volume.remaining(4),1.e-12);
                    assertEquals(.75,d.volume.remaining(0),1.e-12);
                }
                if(k<order.length)d.volume.include(order[k]);
            }
        }
    }
    @SuppressWarnings("unchecked")
    @Test public void substitutionsPreserveRngAndCannotBeAddedToReadback(){
        var meta=report();
        var seed=new StatsR27.SplitMix(739);var copy=new StatsR27.SplitMix(739);
        try(var d=new ProposalDiversityR24(inputs(),meta,null)){
            for(int k=0;k<90;k++){
                draw(d,seed,sets.length,0,-1);copy.nextLong();
                int a=draw(d,seed,sets.length,1,-1);copy.nextLong();
                int b=draw(d,seed,sets.length,2,a);copy.nextLong();
                assertNotEquals(a,b);assertEquals(copy.state,seed.state);
            }
            assertTrue(d.volume.summary[1]>0&&d.volume.summary[2]>0);
        }
        var p=row(JsonR27.parse(JsonR27.write(meta)));
        assertTrue(describe(p).contains("同次抽取改变"));
        var data=(List<Object>)p.get(ProposalVolumeR24.KEY);
        var seq=(List<Object>)data.get(1);
        var q=(List<Object>)seq.get(2);q.set(1,q.get(4));
        assertThrows(IllegalStateException.class,()->describe(p));
        var cold=row(JsonR27.parse(JsonR27.write(meta)));
        cold.put("abi",LEGACY);
        assertThrows(IllegalStateException.class,()->describe(cold));
        cold.remove(ProposalVolumeR24.KEY);
        assertFalse(describe(cold).contains("同次抽取改变"));
    }
}
