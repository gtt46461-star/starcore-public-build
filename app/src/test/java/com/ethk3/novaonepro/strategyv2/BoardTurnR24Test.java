package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24Test.lane;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.HIT;
import static com.ethk3.novaonepro.strategyv2.BoardTurnR24.*;

public class BoardTurnR24Test {
    static int mark(int position,int mask,boolean win){return (position<<11)|mask|(win?HIT:0);}
    @Test public void abstentionIsNotUnavailabilityAndSameSiteNumbersMayChange(){
        var h=new Half();
        int a=mark(1,7,true),b=mark(2,7,false),c=mark(1,14,false);
        h.add(a,a);h.add(c,a);h.add(a,b);h.add(0,a);h.add(a,0);
        h.add(-1,b);h.add(c,-1);h.add(-1,0);h.add(0,0);
        h.verify(false,5,3,1);h.verify(true,5,3,3);
        var r=Half.read(JsonR27.parse(JsonR27.write(h.freeze())),7);
        assertEquals(1,r.crossed());assertEquals(1,r.newNumbers());
        assertEquals(2,r.learned());assertEquals(2,r.stopped());
        assertEquals(2,r.countAt(0));assertEquals(1,r.changedAt(0));
        assertEquals(1,r.savedAt(0));assertEquals(1,r.lostAt(1));
        assertEquals(1,r.single(ONLY_NEW,true));assertEquals(0,r.single(MISSING_FIXED,true));
        assertEquals(1,r.single(ONLY_FIXED,true));assertEquals(1,r.single(MISSING_NEW,false));
        assertThrows(IllegalStateException.class,()->Half.read(h.freeze(),6));
        assertThrows(IllegalStateException.class,()->new Half().add(a,a^HIT));
        assertThrows(IllegalStateException.class,()->new Half().add(a,mark(11,7,false)));
        assertThrows(IllegalStateException.class,()->new Half().add(a,mark(2,3,false)));
        assertThrows(IllegalStateException.class,()->Half.read(List.of(
                List.of(List.of(1,2,0,0,0,0)),Collections.nCopies(8,0),1,2),2));
        assertThrows(IllegalStateException.class,()->Half.read(List.of(
                List.of(List.of(0,1,1,1,1,0)),Collections.nCopies(8,0),1,1),1));
    }
    static Map<String,Object> study(){
        var original=lane(1,25,25,true);var child=lane(2,40,40,true);
        child.fixed=lane(3,80,80,true).lane;
        var trial=new LinkedHashMap<String,Object>();
        var list=List.of(original,child);
        assertTrue(child.lane.superiorTo(original.lane));
        assertSame(original,BoardRaceR24.select(list,original,Set.of(),trial));
        child.fixed=lane(4,80,25,true).lane;
        assertSame(child,BoardRaceR24.select(list,original,Set.of(),new LinkedHashMap<>()));
        trial.put("policy","x");trial.put("state","PROPOSED");trial.put("scope","H_TRAIN");
        trial.put("formal",false);trial.put("independent",false);trial.put("positions",1023);
        var m=new LinkedHashMap<String,Object>();
        BoardRaceR24.publish(m,JsonR27.parse(JsonR27.write(List.of(trial))));
        return m;
    }
    @Test public void vetoOnlyForRepeatedTransferHarmAndBindExactDenominators(){
        var m=study();
        var r=decode(m,1,"x");
        assertEquals(1,r.declined());assertEquals(200,r.whole().common());
        assertEquals(10,r.half(1).countAt(99));assertEquals(0,r.whole().crossed());
        var b=new StringBuilder();append(b,m,1,"x");
        assertTrue(b.toString().contains("两路共同信号 200"));
        var fake=new Report(1,"x");fake.paths=1;
        m.put(KEY,fake.encode());
        assertThrows(IllegalStateException.class,()->decode(m,1,"x"));
        m.remove(KEY);
        assertNull(decode(m,1,"x"));
    }
}
