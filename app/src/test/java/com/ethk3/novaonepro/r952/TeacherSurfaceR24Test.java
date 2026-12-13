package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24Test.*;
import static com.ethk3.novaonepro.r952.TeacherSurfaceR24.*;

public final class TeacherSurfaceR24Test {
    private static final String proof=StatsR27.sha256("R24_TEST_ONLY");

    @Test public void strongIsNotAClockOrSourceProof(){
        for(long time:new long[]{995,1000,1001}) {
            TeacherNumberMatrixEngine.V57TeacherNumberEvidence number=TeacherNumberMatrixEngine.v57b08BuildEvidence(
                    TARGET,1,1,110,10,120,time,1000,1001,10000);
            TeacherMatrixEngine.V57TeacherEvidenceRow ordinary=TeacherMatrixEngine.v57b08EvidenceOnly(
                    "CONTROL",110,10,120,time,1000,1001,10000);
            assertEquals("STRONG",number.lifecycle);
            assertEquals(time<=1000?"STRONG":"PIT_REJECT",ordinary.status);
            assertEquals(time<=1000,number.pitValid());
            assertEquals(time<=1000,ordinary.pitValid());
            for(Source s:Source.values()){
                if(time>=1000)rejects(()->new Cell(s,TARGET,1,1,110,10,120,time,1000,proof),"CELL_TIME");
                else assertTrue(new Cell(s,TARGET,1,1,110,10,120,time,1000,proof).value>0);
            }
        }
        rejects(()->new Cell(Source.NUMBER,TARGET,1,1,121,-1,120,995,1000,proof),"CELL_COUNTS");
        rejects(()->new Cell(Source.GROUP,TARGET,1,1,10,109,120,995,1000,proof),"CELL_COUNTS");
        rejects(()->new Cell(Source.GROUP,TARGET,1,1,0,0,0,995,1000,proof),"CELL_COUNTS");
        rejects(()->new Cell(Source.NUMBER,TARGET,1,1,110,10,120,995,1000,""),"CELL_BINDING");
    }

    @Test public void completeSourcePlanesAndFrozenLabels() {
        List<Original> input=rows();
        TeacherSurfaceR24 first=new TeacherSurfaceR24(read(input,WIDTH));
        assertEquals(120,first.eligible);
        assertEquals(200,first.evidence.size());
        for(int p=0;p<10;p++)for(int n=0;n<10;n++){
            Cell a=first.cells[0][p][n],b=first.cells[1][p][n];
            assertNotEquals(a.inputHash,b.inputHash);
            assertNotEquals(a.operatorHash,b.operatorHash);
            assertEquals(12,a.support);
            assertEquals(24,a.counter);
            assertEquals(36,b.support);
            assertEquals(0,b.counter);
        }
        input.add(row(121,1,0));
        Collections.reverse(input);
        assertEquals(first.surfaceHash,new TeacherSurfaceR24(read(input,WIDTH)).surfaceHash);
        input.clear();
        for(int i=0;i<WIDTH;i++)input.add(row(i,i,100000L));
        input.set(120,row(120,120,0));
        rejects(()->new TeacherSurfaceR24(read(input,WIDTH)),"NO_PIT_LAGS");
    }
}
