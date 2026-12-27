package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import static org.junit.Assert.*;

/** The five actual expert proposals rejected by NextGrant35Test on API 29.
 * Use the same 3,200 observations and the default, unmodified cost gate.
 * This measures the evaluation path alone. Allocation and grant redemption
 * still require the entire generation and the separate restart test. */
public final class BoardCost35Test {
    private static final String INPUT="33b2c7c217825397f3e86a85c99e1fb048db22a83d5879467a5c2b025f80d4bc";
    static final String[] PROGRAMS={
        "(field_preference 1073741858 10 21042088)",
        "(field_innovation 1073741824 1073741839)",
        "(field_monodromy 1073741858 0)",
        "(field_monodromy 1073741824 1073741839)",
        "(field_order 1073741824 10)"
    };
    @Test public void actualExpertProgramsUnderOriginalTrainProbe()throws Exception{
        ReplayDatasetR27 data;
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            data=PinColdR24AndroidTest.create(db,3200,false,true);
        }
        assertEquals(INPUT,data.datasetHash);
        int end=SplitR27.of(data,null).trainTo;
        int eligible=0;
        try(var cache=new FeatureCacheR27(data)){
            var gate=new BirthGateR27(cache,end);
            for(int i=0;i<PROGRAMS.length;i++){
                var ast=PolicyAstR27.parse(PROGRAMS[i]);
                assertEquals(PROGRAMS[i],ast.toString());
                String family=i<2?"E09":i<4?"E13":"E12";
                var spec=BoardProgramR24.policy(ast,IdeaFamilyR27.meta("EXPERT:"+family,"GENERATE",9,0,"cost replay"));
                long started=System.nanoTime();
                var verdict=gate.check(spec);
                long took=System.nanoTime()-started;
                System.out.println("R35_BOARD_COST program="+PROGRAMS[i]+" dataset="+data.datasetHash
                        +" end="+end+" native="+BoardMathR35.AVAILABLE+" elapsedNs="+took
                        +" verdict="+verdict.code()+" detail="+verdict.detail);
                if(verdict.ok){
                    assertNotNull(verdict.signature);
                    eligible++;
                }else assertEquals(verdict.detail,BirthGateR27.Reason.COST,verdict.reason);
            }
        }
        assertTrue("No expert graph passed the original cost gate",eligible>0);
    }
}
