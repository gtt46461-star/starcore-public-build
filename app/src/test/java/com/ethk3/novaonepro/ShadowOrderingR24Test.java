package com.ethk3.novaonepro;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ShadowOrderingR24.*;

public class ShadowOrderingR24Test {
    static Row row(String v,int day,int i,double score,long paid,int hit){
        String target="202611"+day+String.format(Locale.ROOT,"%04d",i);
        return new Row(target,v,"original-"+target,10000L*day+i,paid,score,hit);
    }
    static List<Row> sample(){
        var rows=new ArrayList<Row>();
        for(int i=1;i<=10;i++)rows.add(row("A",21,i,i/10d,211000+i,i%2));
        rows.add(row("A",21,11,.99,220001,1)); // settlement at first freeze is late
        rows.add(row("A",22,1,.9,222001,0));
        rows.add(row("A",22,2,.9,222002,1));
        rows.add(row("A",22,3,.82,222003,1));
        rows.add(row("A",22,4,.61,0,-1)); // not a loss
        return rows;
    }
    @Test public void cutoffUsesStrictlyEarlierPaidAndKeepsTies(){
        Study s=compare(sample(),null).get(1);
        assertEquals(11,s.warmup.n);assertEquals(Arrays.asList(4,3,2),s.all.wire());
        assertEquals(Arrays.asList(2,2,1),s.high.wire());assertEquals(Arrays.asList(3,3,2),s.broad.wire());
        Day d=s.days.get(1);
        assertEquals(10,d.priorPaid);assertEquals(1,d.priorLate);
        assertEquals(.9,d.top15,0);assertEquals(.8,d.top30,0);
        assertNull(s.details().get("brier"));assertNull(s.details().get("logLoss"));
        assertEquals(NO_PROBABILITY,s.details().get("probabilityMissing"));
        assertEquals(false,s.details().get("canGrant"));
    }
    @Test public void archiveDiagnosticAndNewVersionNeverShareEligibility(){
        var rows=sample();rows.add(row("B",23,1,1,231103,1));
        rows.add(row(UNKNOWN,23,2,1,231200,0));
        var studies=compare(rows,null);assertEquals(3,studies.size());
        assertTrue(studies.get(0).archive());assertEquals(6,studies.get(0).all.n);
        Study s=studies.get(2);assertEquals("B",s.version);
        assertEquals(1,s.warmup.n);assertNull(s.high.rate());assertNull(s.days.get(0).top30);
        assertNull(s.all.rate());assertFalse((Boolean)s.details().get("independentFuture"));
    }
    @Test public void shuffledRowsStableAndFutureOutcomesCannotChangeSelection(){
        var rows=sample();Study a=compare(rows,null).get(1);
        Collections.reverse(rows);assertEquals(a.digest,compare(rows,null).get(1).digest);
        rows.set(3,row("A",22,1,.9,222001,1));
        Study b=compare(rows,null).get(1);assertNotEquals(a.digest,b.digest);
        assertEquals(a.high.n,b.high.n);assertEquals(a.high.hits+1,b.high.hits);
        assertEquals(a.days.get(1).top15,b.days.get(1).top15);
        rows.add(rows.get(0));
        try{compare(rows,null);fail();}catch(IllegalArgumentException ok){assertEquals("R24_DUPLICATE_SHADOW",ok.getMessage());}
    }
}
