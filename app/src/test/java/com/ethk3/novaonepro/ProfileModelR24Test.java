package com.ethk3.novaonepro;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ProfileModelR24Test {
    static Models.ComboCandidate input(String t){
        Models.ComboCandidate c=new Models.ComboCandidate();
        c.position=1;c.n1=1;c.n2=2;c.n3=3;c.k3Mask=Models.buildK3Mask(1,2,3);
        c.targetIssue=t;c.stateMode=AppConfig.MODE_UNKNOWN;
        c.rawP=c.finalP=.33;c.probabilityMode="R958_FROZEN_RAW_DEV";
        return c;
    }
    static Models.Draw actual(String issue,boolean hit){
        Models.Draw d=new Models.Draw();d.issue=issue;d.openTime=1830000000000L;
        for(int i=0;i<10;i++)d.numbers[i]=1+(i+(hit?0:5))%10;
        return d;
    }
    @Test public void typedHitMissAndExactRestart(){
        String t="202512010001",u=TargetIssueResolver.next(t).targetIssue;
        Models.Draw a=actual(t,true),b=actual(u,false);
        ProfileModelR24.Delta x=ProfileModelR24.learn(input(t),a,a.openTime+35,null);
        assertEquals(1,x.total);assertEquals(1,x.hit);
        assertEquals(x.profile,ProfileModelR24.learn(input(t),a,a.openTime+35,null).profile);
        Models.DeepProfile first=ProfileModelR24.decode(x.bytes,x.profile);
        ProfileModelR24.Delta y=ProfileModelR24.learn(input(u),b,b.openTime+100,first);
        assertEquals(0,y.hit);assertEquals(2,y.total);assertNotEquals(x.profile,y.profile);
        Models.DeepProfile second=ProfileModelR24.decode(y.bytes,y.profile);
        assertEquals(1,second.totalHit);assertEquals(2,second.totalSample);assertEquals(b.openTime+100,second.lastMissAt);
        assertEquals(1,first.totalSample);
        assertThrows(IllegalArgumentException.class,()->ProfileModelR24.learn(input(t),b,b.openTime+100,first));
        assertThrows(IllegalArgumentException.class,()->ProfileModelR24.learn(input(t),null,b.openTime+100,first));
        byte[] broken=x.bytes.clone();broken[17]^=2;
        assertThrows(IllegalArgumentException.class,()->ProfileModelR24.decode(broken,x.profile));
    }
}
