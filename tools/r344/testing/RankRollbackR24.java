package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import com.ethk3.novaonepro.TargetIssueResolver;
import static org.junit.Assert.*;

/** Long-form engineering stress. Not run as a small unit test. Uses real Adam
 * and the unmodified 720 x 10 decision clock, exposed synthetic observations. */
public final class RankRollbackR24 {
    private RankRollbackR24(){}
    static String key(long o){return TargetIssueResolver.fromSequenceOrdinalSU1(o);}
    private static String ring(AtomNetTrainerR27 t){
        StringBuilder h=new StringBuilder();
        for(AtomNetTrainerR27.Sample q:t.buffer)
            h.append(q.issue).append(q.y).append(q.cls).append(StatsR27.sha256(AtomNetStoreR30.features(q.x)));
        return StatsR27.sha256(h.toString());
    }
    public static void main(String[] args)throws Exception{
        RankR24Test.Data data=new RankR24Test.Data(78);
        AtomNetSessionR30 s=data.ready();
        long start=s.trainedThroughOrdinal(),seed=s.trainer.rng.state,initial=s.trainer.net.updatesR24();
        double lr=s.trainer.onlineLr;
        byte[] original=s.trainer.net.encode();
        String[] last=new String[2000];
        long now=System.nanoTime();
        for(int step=1;step<=720;step++){
            String issue=key(start+step);
            String input=StatsR27.sha256("CONTROLLED_REPLAY_STRESS|"+issue);
            for(int p=1;p<=10;p++){
                // Repeated exposed vectors; no claim of an unseen draw.
                s.online(data.online(issue,p),issue,start+step,p,input);
                last[((step-1)*10+p-1)%last.length]=AtomNetSessionR30.eventKey(issue,p);
                if(step==200&&p==10||step==361&&p==9||step==720&&p==9){
                    String before=ring(s.trainer);
                    s=RankR24Test.restart(s);
                    assertEquals(before,ring(s.trainer));
                }
            }
            if(step<720)assertTrue(s.consumableR31());
            if(step%120==0)System.out.println("REPLAY_PROGRESS positions="+step*10+" buffer="+s.trainer.buffer.size());
        }
        assertEquals(7200L,s.trainer.onlineSteps);
        assertEquals(initial+7200L,s.trainer.net.updatesR24());
        assertEquals("EVAL_ONLINE_DEVELOPMENT_VALIDATION",s.phase);
        assertFalse(s.consumableR31());
        for(int i=0;i<last.length;i++)assertEquals(last[(i+7200)%last.length],s.trainer.buffer.get(i).issue);
        String ring=ring(s.trainer);
        s=RankR24Test.restart(s);
        // Fault injection at evaluation only. Preserve the unperturbed checkpoint.
        s.trainer.net.bc[0]+=40;
        while(!s.ready()){
            s.work(data.rows::get);
            s=RankR24Test.restart(s);
        }
        assertEquals(1L,s.ranking.rollbacks);
        assertTrue(s.ranking.last.contains("ROLLBACK_CLASS_CE"));
        assertArrayEquals(original,s.trainer.net.encode());
        assertEquals(seed,s.trainer.rng.state);
        assertEquals(lr/2,s.trainer.onlineLr,0);
        assertEquals(initial,s.trainer.net.updatesR24());
        assertEquals(7200L,s.trainer.onlineSteps);
        assertEquals(start+720,s.trainedThroughOrdinal());
        assertEquals(0,s.trainer.sinceCheck);
        assertEquals(ring,ring(s.trainer));
        assertEquals(0,s.ranking.acceptedSteps);
        byte[] post=s.encode();
        try{s.online(data.online(key(start+720),1),key(start+720),start+720,1);fail("double train");}
        catch(IllegalStateException ok){assertArrayEquals(post,s.encode());}
        AtomNetSessionR30 t=RankR24Test.restart(s);
        for(int p=1;p<=10;p++){
            String issue=key(start+721);
            s.online(data.online(issue,p),issue,start+721,p);
            t.online(data.online(issue,p),issue,start+721,p);
            AtomInputR24Test.same(s,t);
            t=RankR24Test.restart(t);
        }
        System.out.println("R24_FULL_ROLLBACK control=EXPOSED_SYNTHETIC_ONLY events="+t.trainer.onlineSteps+
                " consumed="+t.completeIssue+" restoredAdam="+initial+" continuingAdam="+t.trainer.net.updatesR24()+
                " digest="+ring+" nextHash="+StatsR27.sha256(t.encode())+" ms="+(System.nanoTime()-now)/1_000_000);
    }
}
