package com.ethk3.novaonepro;

import java.util.Arrays;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.V51Models.PositionAction;

/** Compare with the 414 two-copy diagnostic adapter and the unchanged strict rank API. */
public final class RankParity35Test {
    private static PositionAction copy(PositionAction a,int boundary){
        return new PositionAction(a.position,a.n1,a.n2,a.n3,boundary,a.rawActionP,a.rankScore,
                a.rankMargin,a.thirdMargin,a.entropy,a.stability,a.metaFeatures,a.fingerprint,a.rank,a.checksum);
    }

    static V51ActionRankerEngine.RankResult old(PositionAction[] source,double[][] meta){
        K3ActionSpaceEngine.validateOrThrow(source);
        PositionAction[] strict=new PositionAction[source.length];
        for(int i=0;i<source.length;i++)strict[i]=copy(source[i],0);
        var ranker=new V51ActionRankerEngine();
        var ranked=ranker.rankDetailed(strict,meta);
        PositionAction[] restored=new PositionAction[source.length];
        for(int i=0;i<source.length;i++)restored[i]=copy(ranked.ranked[i],source[i].n4);
        return new V51ActionRankerEngine.RankResult(restored,ranker.rankOne(restored),ranked.status,
                ranked.artifactProven,ranked.topMargin);
    }

    static double[][] meta(PositionAction[] source){
        double[][] rows=new double[source.length][];
        for(int i=0;i<rows.length;i++)rows[i]=source[i].metaFeatures.clone();
        return rows;
    }

    @Test public void allScoresTiesPayloadsAndExclusionsSurvive(){
        for(boolean equal:new boolean[]{true,false}){
            PositionAction[] a=SurfaceReplay35Test.runNumerical(equal).actions;
            double[][] meta=meta(a);
            if(equal)for(double[] row:meta)Arrays.fill(row,0d);
            String original=K3ActionSpaceEngine.actionSpaceHash(a);
            var expected=old(a,meta);
            var actual=V51RuntimeOrchestrator.rankK3DiagnosticActionsF06(a,meta);
            assertEquals(1200,actual.ranked.length);
            assertEquals(expected.status,actual.status);
            assertEquals(expected.artifactProven,actual.artifactProven);
            assertEquals(expected.checksum,actual.checksum);
            assertEquals(expected.rankOne.checksum,actual.rankOne.checksum);
            assertEquals(K3ActionSpaceEngine.actionSpaceHash(expected.ranked),
                    K3ActionSpaceEngine.actionSpaceHash(actual.ranked));
            for(int i=0;i<a.length;i++){
                var left=expected.ranked[i];
                var right=actual.ranked[i];
                assertArrayEquals(left.top3(),right.top3());
                assertEquals(a[i].n4,right.n4);
                assertEquals(left.position,right.position);
                assertEquals(left.rank,right.rank);
                assertEquals(Double.doubleToLongBits(left.rankScore),Double.doubleToLongBits(right.rankScore));
                assertEquals(Double.doubleToLongBits(left.rankMargin),Double.doubleToLongBits(right.rankMargin));
                assertEquals(left.checksum,right.checksum);
                assertArrayEquals(left.metaFeatures,right.metaFeatures,0d);
                assertNotSame(meta[i],right.metaFeatures);
                if(right.rank==1)assertSame(right,actual.rankOne);
                meta[i][0]=Double.NaN;
                assertTrue(Double.isFinite(right.metaFeatures[0]));
            }
            assertEquals(original,K3ActionSpaceEngine.actionSpaceHash(a));
            System.out.println("R35_FULL_RANK "+equal+" "+original+" "+actual.checksum+
                    " "+K3ActionSpaceEngine.actionSpaceHash(actual.ranked));
        }
    }
    @Test public void theStrictAndExcludedPathsRejectEachOthersInputs(){
        var a=SurfaceReplay35Test.runNumerical(false).actions;
        var m=meta(a);
        assertThrows(IllegalArgumentException.class,()->new V51ActionRankerEngine().rankDetailed(a,m));
        for(int boundary:new int[]{0,-1,11,a[83].n1,a[83].n3}){
            var invalid=a.clone();
            invalid[83]=copy(a[83],boundary);
            assertThrows(IllegalStateException.class,()->V51RuntimeOrchestrator.rankK3DiagnosticActionsF06(invalid,m));
        }
        var repeated=a.clone();
        repeated[18]=a[17];
        assertThrows(IllegalStateException.class,()->V51RuntimeOrchestrator.rankK3DiagnosticActionsF06(repeated,m));
        m[8][23]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->V51RuntimeOrchestrator.rankK3DiagnosticActionsF06(a,m));
    }
}
