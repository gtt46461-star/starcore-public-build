package com.ethk3.novaonepro;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.PredictionOutputContractR815.*;

public final class CanonicalTimingR24Test {
    @Test public void snapshotDecimalsAndWireLengthsAreTheOriginalValues()throws Exception{
        var r=new Random(551907L);
        var text=new DeferredEvidenceSnapshotR36.MetaFeatureText();
        for(int n:new int[]{0,1,97,128,129,4096,96,96,2047,5,0}){
            var bytes=new ByteArrayOutputStream();
            var out=new DataOutputStream(bytes);
            var source=new double[n];
            var expected=new StringBuilder();
            for(int j=0;j<n;j++){
                double x=j%5==0?-0.:j%7==0?Double.NaN:j%3==0?1.0/7:Double.longBitsToDouble(r.nextLong());
                source[j]=x;
                if(j>0)expected.append(',');
                expected.append(Double.toString(Double.isFinite(x)?x:0.));
            }
            text.write(out,source);out.flush();
            var original=expected.toString().getBytes(StandardCharsets.UTF_8);
            var actual=new DataInputStream(new ByteArrayInputStream(bytes.toByteArray()));
            byte[] payload=new byte[actual.readInt()];actual.readFully(payload);assertEquals(-1,actual.read());
            assertArrayEquals(original,payload);assertEquals(expected.toString(),text.encode(source));
        }
        assertEquals("",text.encode(null));
        var large=new double[90000];Arrays.fill(large,1./7.);
        assertThrows(IllegalStateException.class,()->text.encode(large));
        assertEquals("1.0",text.encode(new double[]{1}));
    }
    static V51Models.PositionAction action(double[] values){
        return new V51Models.PositionAction(1,1,4,7,0,.6,.52,.104,.204,.304,.404,values,"指标",1,"frozen");
    }
    static V51RuntimeResult result(V51Models.PositionAction[] a,V51Models.SelectedActionEnvelope s,
                                   V51Models.AuthorizedDecision issued){
        return new V51RuntimeResult(true,null,null,null,null,null,a,s,issued,null,"OK",31,"input");
    }
    @Test public void preparedRoundTripSurvivesPartialPagesAndSharedAction()throws Exception{
        var r=new Random(137L);
        for(int n:new int[]{0,1,127,128,129,255,256,258,4097}){
            double[] values=new double[n];
            for(int j=0;j<n;j++)values[j]=j%13==0?-0.:j%17==0?
                    Double.longBitsToDouble(0x7ff80000000000a9L):Double.longBitsToDouble(r.nextLong());
            var a=action(values);
            var input=result(new V51Models.PositionAction[]{a,action(values),a},null,null);
            var encoded=PreparedCanonicalCodecR335.encode(input);
            var decoded=PreparedCanonicalCodecR335.decode(encoded);
            assertSame(decoded.actions[0],decoded.actions[2]);assertNotSame(decoded.actions[0],decoded.actions[1]);
            assertArrayEquals(encoded,PreparedCanonicalCodecR335.encode(decoded));
            for(int i=0;i<n;i++)assertEquals(Double.doubleToRawLongBits(values[i]),
                    Double.doubleToRawLongBits(decoded.actions[0].metaFeatures[i]));
        }
    }
    @Test public void canonicalFailureRetainsOriginalCodeDigestAndBoundedReason(){
        var active=selectionFailureR24("202611220001",100,1200,1,"PIT_OPEN_WINDOW_EXHAUSTED");
        var noisy=selectionFailureR24("202611220001",100,1200,1,"untrusted |value");
        assertEquals("UNSPECIFIED",noisy.refusal);
        assertEquals("CANONICAL_SELECTION_INVALID",active.code);
        assertEquals(active.checksum,noisy.checksum);assertFalse(active.valid);
        assertFalse(noisy.summary().contains("untrusted"));
        assertTrue(assertThrows(IllegalStateException.class,()->requireCanonicalReady(active))
                .getMessage().endsWith("|refusal=PIT_OPEN_WINDOW_EXHAUSTED"));
        var pick=action(new double[96]);var rival=action(new double[96]);
        var selected=new V51Models.SelectedActionEnvelope(null,pick,.4,null,null,
                V51Enums.Lane.CONTROLLED_PROBE,.1,.2,"test");
        var a=new V51Models.AuthorizedDecision(V51Enums.DecisionAction.BET,V51Enums.RejectCode.NONE,
                selected,"test","invalid","unused");
        var copy=new V51Models.SelectedActionEnvelope(null,pick,.4,null,null,
                V51Enums.Lane.CONTROLLED_PROBE,.1,.2,"test");
        assertEquals("MISSING_AUTHORIZATION",selectionRefusalR24(result(null,selected,null),pick));
        assertEquals("RANK_ONE_REBOUND",selectionRefusalR24(result(null,selected,a),rival));
        assertEquals("ENVELOPE_REBOUND",selectionRefusalR24(result(null,copy,a),pick));
        assertEquals("MISSING_AUTHORIZED_CONTRACT",selectionRefusalR24(result(null,selected,a),pick));
    }
    @Test public void priorInterruptedFinishIsRecoveredBeforeAdmittingSameScope()throws Exception{
        File dir=Files.createTempDirectory("r24-lease").toFile();
        var cfg=new StorageBudgetR31.Config(8<<20,8<<20,1024,8192,"HOST_CAPACITY_FIXTURE");
        var budget=new StorageBudgetR31(dir,cfg,r->64L<<20);
        var kind=StorageBudgetR31.Category.REPORT_WORKSPACE;
        var first=budget.reserve("a",1,kind,"files/report",65536,true);
        first.beforeChunk(1024);
        var report=new File(dir,"files/report");
        assertTrue(report.mkdirs()||report.isDirectory());
        Files.write(new File(report,"previous").toPath(),new byte[1024]);
        try{
            Thread.currentThread().interrupt();
            assertThrows(IOException.class,first::close);
        }finally{Thread.interrupted();}
        assertEquals(1,((List<?>)budget.snapshot().get("owners")).size());
        try(var next=budget.reserve("b",2,kind,"files/report",65536,true)){
            var snap=budget.snapshot();assertEquals(1,((List<?>)snap.get("owners")).size());
            assertTrue(snap.get("receipts").toString().contains("RECOVERED_OWNER_TERMINATED_FILES_PRESERVED"));
            assertEquals(0,budget.recoverReservations());
            assertThrows(IOException.class,()->budget.reserve("c",3,kind,"files/report/sub",4096,true));
            assertThrows(IOException.class,()->first.beforeChunk(1));
            next.beforeChunk(1);
        }
        assertEquals(1024,new File(report,"previous").length());
        assertTrue(((List<?>)budget.snapshot().get("owners")).isEmpty());
    }
}
