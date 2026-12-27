package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** One private source per module. The UI and exporter see identical frozen bytes.
 * This is a reader experiment, never a claim of field data or deployment. */
public final class DisplaySources35Test {
    private static void source(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec)throws Exception{
        String id=spec.id;
        switch(id){
            case "R06":StudyPageR24Fixture.build(db,spec);break;
            case "R07":StudyPageR24Fixture.currentMolecule(db);break;
            case "R11":ConfirmationReadR24AndroidTest.evaluate(db);break;
            case "R14":NeuralReadR24AndroidTest.setUp(db);break;
            case "R18":ExactGraphR24AndroidTest.setup(db,3);break;
            default:HeadSource35Fixture.publish(db,spec);
        }
    }
    private static Map<?,?> read(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec,boolean render)throws Exception{
        var page=new ResearchWorkbenchRepositoryR30R1.Page(db,spec.group);
        var stop=new CancellationSignal();
        stop.cancel();
        try{page.read(spec,stop);fail("cancelled "+spec.id);}
        catch(OperationCanceledException expected){}
        var panel=page.read(spec,new CancellationSignal());
        assertTrue(spec.id+" "+panel.status+" "+panel.note,panel.canDraw());
        var head=new ResearchHeadR24.Reader(db).read(spec,null);
        var proof=VisualProofR24.audit(db,spec,head);
        assertEquals(proof.toString(),Boolean.TRUE,proof.get("verified"));
        var heads=Map.of("value",Map.of(spec.id,Map.of("displayR24",proof)));
        var row=(Map<?,?>)ChartReadbackR24.capture(db,null,true,heads,null).get(spec.id);
        assertEquals(row.toString(),true,row.get("verifiedSource"));
        assertEquals(row.toString(),true,row.get("produced"));
        assertEquals(panel.points.size(),row.get("pointsRead"));
        assertEquals(ChartVisitsR24.digest(panel),row.get("displaySha256"));
        assertNull(row.get("shown"));
        if(VisualProofR24.direct(spec.id))assertEquals("NOT_APPLICABLE_READ_ONLY",row.get("researchEligibility"));
        if(render)OriginalChartR24AndroidTest.draw(panel);
        return row;
    }
    public static void exercise(String id,boolean render)throws Exception{
        var spec=ResearchGraphSpecsR30R1.ALL.get(Integer.parseInt(id.substring(1))-1);
        assertEquals(id,spec.id);
        File file=File.createTempFile("rev35-display-",".db").getCanonicalFile();
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                source(db,spec);
            }
            String before=ReportArchiveCP4.hash(file);
            Map<?,?> receipt;
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                receipt=read(db,spec,render);
            }
            try(var db=SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY)){
                var again=read(db,spec,false);
                assertEquals(receipt.get("displaySha256"),again.get("displaySha256"));
                assertEquals(receipt.get("readBindingR35"),again.get("readBindingR35"));
            }
            assertEquals("reader wrote "+id,before,ReportArchiveCP4.hash(file));
            System.out.println("R35_DISPLAY_REOPEN "+id+" render="+render+" snapshot="+before+" "+JsonR27.write(receipt));
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void everyProducerReopensWithTheSameVisualProof()throws Exception{
        for(var spec:ResearchGraphSpecsR30R1.ALL)exercise(spec.id,true);
    }
}
