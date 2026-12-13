package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class MatrixCheckpointR24Test {
    @Test public void malformedDocumentsCannotSubstituteOrCrashIndependentSnapshots(){
        String valid="{\"k\":[1,{\"sub\":null},3]}";
        for(int i=0;i<valid.length();i++){
            String partial=valid.substring(0,i);
            assertThrows(IllegalArgumentException.class,()->JsonR27.parse(partial));
        }
        assertTrue(JsonR27.parse(valid) instanceof Map);
        assertThrows(IllegalArgumentException.class,()->JsonR27.parse("{\"k\":null,\"k\":1}"));
        assertThrows(IllegalArgumentException.class,()->JsonR27.parse("{17:4}"));
        char[] nesting=new char[140];Arrays.fill(nesting,'[');
        assertThrows(IllegalArgumentException.class,()->JsonR27.parse(new String(nesting)));
    }
    static final long THROUGH=3092178L;
    static int[][] training(int rows){
        int[][] result=new int[rows][10];
        Random r=new Random(54011);
        for(int[] row:result)for(int i=0;i<10;i++){
            int at=r.nextInt(i+1);
            row[i]=row[at];row[at]=i+1;
        }
        return result;
    }
    static CommitteeSU2 committee(ModelReplaySU2.Library lib){
        ModelGenomeSU2 model=new ModelGenomeSU2(Collections.singletonList(ModelEvolutionSU2.defaultAtomNet()),
                "STATIC",false,"MASS",.15,.2,true);
        return new CommitteeSU2(Collections.singletonList(lib.bind(model)),.15);
    }
    @Test public void reopenF15AndRejectCorruptionBeforeUse()throws Exception{
        int[][] rows=training(1550);
        ModelReplaySU2.Library lib=new ModelReplaySU2.Library(rows,16L<<20,StatsR27.sha256("campaign"),THROUGH,null);
        CommitteeSU2 model=committee(lib);
        MatrixSnapshotSU2.Data data=MatrixSnapshotSU2.capture(model,lib,THROUGH);
        MatrixEvidenceSU2R24.Product p=MatrixEvidenceSU2R24.initial(model.key(),THROUGH,data);
        assertEquals(1550,p.rows);assertTrue(p.teachers>0);assertFalse(p.factors.isEmpty());
        assertEquals(1550,p.stream.time());
        Map<String,Double> support=MatrixSnapshotSU2.support(p.factors,p.stream,2,7);
        assertFalse(support.isEmpty());assertTrue(support.values().stream().allMatch(Double::isFinite));
        assertNotEquals(support,MatrixSnapshotSU2.support(p.factors,p.stream,2,56));
        assertThrows(IllegalArgumentException.class,()->MatrixEvidenceSU2R24.initial(StatsR27.sha256("other"),THROUGH,data));
        assertThrows(IllegalArgumentException.class,()->MatrixEvidenceSU2R24.initial(model.key(),THROUGH+1,data));
        for(String[] edit:new String[][]{{"[1,2,3,4,5,6,7,8,9,10]","[1,2,3,4,5,6,7,8,10,9]"},
                {"ATOMNET_LOGIT_WEIGHT","PROBABILITY"},{"MILLI_NATS_ABOVE_UNIFORM_PER_POSITION","PERCENT"},
                {"\"teacherWarmup\":1500","\"teacherWarmup\":1400"}}){
            String changed=data.json.replace(edit[0],edit[1]);
            assertNotEquals(data.json,changed);
            assertThrows(IllegalArgumentException.class,()->MatrixEvidenceSU2R24.open(model.key(),THROUGH,changed,data.factors,data.stream,THROUGH));
        }
        assertThrows(IllegalArgumentException.class,()->new MatrixSnapshotSU2.Factor(1,0,Integer.MAX_VALUE,"wrong",new double[10]));
        assertThrows(IllegalArgumentException.class,()->new MatrixSnapshotSU2.Factor(0,0,0,"wrong",new double[10]));
        data.factors[data.factors.length-1]^=1;
        assertThrows(IllegalArgumentException.class,()->MatrixEvidenceSU2R24.initial(model.key(),THROUGH,data));
        data.factors[data.factors.length-1]^=1;
        data.stream[data.stream.length-1]^=1;
        assertThrows(IllegalArgumentException.class,()->MatrixEvidenceSU2R24.initial(model.key(),THROUGH,data));
    }
    @Test public void earlyWindowCannotClaimTeacherGain(){
        ModelReplaySU2.Library lib=new ModelReplaySU2.Library(training(300),16L<<20,StatsR27.sha256("short"),THROUGH,null);
        CommitteeSU2 model=committee(lib);
        MatrixSnapshotSU2.Data data=MatrixSnapshotSU2.capture(model,lib,THROUGH);
        assertEquals(0,MatrixEvidenceSU2R24.initial(model.key(),THROUGH,data).teachers);
        assertThrows(IllegalArgumentException.class,()->MatrixSnapshotSU2.capture(model,lib,THROUGH+1));
    }
}
