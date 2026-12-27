package com.ethk3.novaonepro;

import static com.ethk3.novaonepro.TrialPipeline35Test.*;
import static com.ethk3.novaonepro.ShadowPipeline35Test.*;
import static com.ethk3.novaonepro.HistoryContract35Test.*;
import static org.junit.Assert.*;
import org.junit.Test;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;

public final class TrialReuse35Test {
    static TrialPipelineR35 pipeline(Fixture f){
        return new TrialPipelineR35(f.clock::get,f.clock::get,()->0L);
    }
    static void step(Fixture f,String key,int n){
        long at=n*60000L;draw(f,key,n,true);f.run(at+250);f.run(at+251);f.run(at+4000);f.run(at+6000);
        var proof=f.run(at+7000);assertNotNull(proof.toString(),f.connection.trials().versionFor(key));
    }
    @Test public void sameSerialOwnerMayShareOnlyImmutablePreLabelFeatures()throws Exception{
        try(var f=new Fixture(48)){
            first(f);step(f,TARGET,1);
            var c=f.connection;var sample=c.recorded(GAME,TARGET);
            var owner=pipeline(f);
            var p=owner.replayLive(c,sample);var q=owner.replayLive(c,sample);
            assertSame("identical frozen PIT is being materialized for every consumer",p.input,q.input);
            for(Arm arm:Arm.values()){
                assertNotSame(p.get(arm),q.get(arm));
                assertNotSame(p.get(arm).original,q.get(arm).original);
                assertArrayEquals(p.get(arm).proof(),q.get(arm).proof());
            }
            var independent=TrialPipelineR35.replay(c,sample);
            assertNotSame(q.input,independent.input);assertArrayEquals(q.encode(),independent.encode());
        }
    }
    @Test public void anotherLedgerOrEpochCannotSupplyCachedScores()throws Exception{
        try(var left=new Fixture(48);var right=new Fixture(48)){
            first(left);first(right);step(left,TARGET,1);step(right,TARGET,1);
            var a=left.connection;var b=right.connection;
            var x=a.recorded(GAME,TARGET);var y=b.recorded(GAME,TARGET);
            var owner=pipeline(left);var original=owner.replayLive(a,x);
            assertNotEquals(x.frameId,y.frameId);
            assertThrows(IllegalStateException.class,()->owner.replayLive(b,x));
            var independent=owner.replayLive(b,y);
            assertNotSame(original.input,independent.input);
            assertSame(original.input,owner.replayLive(a,x).input);
            owner.start(a,"another-epoch");
            var recovered=owner.replayLive(a,x);
            assertNotSame(original.input,recovered.input);assertArrayEquals(original.encode(),recovered.encode());
        }
    }
    @Test public void evictedVersionsAndProjectedPosteriorReproduceFromColdStorage()throws Exception{
        try(var f=new Fixture(48)){
            first(f);String k=TARGET;
            var owner=pipeline(f);var c=f.connection;
            FrozenRouteLedger.Input firstBlock=null;
            for(int i=1;i<=4;i++){
                step(f,k,i);var x=c.recorded(GAME,k);var warm=owner.replayLive(c,x);
                if(i==1)firstBlock=warm.input;
                if(i>=3)assertNotNull(c.trials().projection(k));
                var cold=TrialPipelineR35.replay(c,x);
                assertArrayEquals(cold.encode(),warm.encode());
                assertSame(warm.input,owner.replayLive(c,x).input);
                k=next(k);
            }
            var x=c.recorded(GAME,TARGET);
            assertNotSame(firstBlock,owner.replayLive(c,x).input);
            var before=owner.replayLive(c,x);
            f.stop();
            try(var reboot=f.open()){
                var after=pipeline(f).replayLive(reboot,reboot.recorded(GAME,TARGET));
                assertNotSame(before.input,after.input);
                assertArrayEquals(before.encode(),after.encode());
            }
        }
    }
}
