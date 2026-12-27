package com.ethk3.novaonepro;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.LiveResearchDiagnosisOrchestrator.*;

public final class FindingTrace35Test {
    static DiagnosisBundle bundle(boolean failed,boolean missing)throws Exception{
        return bundle(failed,missing,"observation-");
    }
    static DiagnosisBundle bundle(boolean failed,boolean missing,String prefix)throws Exception{
        List<StageArtifact> stages=new ArrayList<>();
        for(Stage step:Stage.values()){
            Status status=step==Stage.DATA&&failed?Status.READ_ERROR:
                    step==Stage.RUNTIME||step==Stage.LEDGER||step==Stage.FAILURE_TREE?Status.FAIL:Status.PASS;
            String receipt="receipt-"+step;
            Evidence e=new Evidence(receipt,step==Stage.DATA&&failed?EvidenceGrade.READ_ERROR:EvidenceGrade.DATABASE_OBSERVATION,
                    "source-"+step,prefix+step,"counter-"+step+"\nline2",12,.2,.6,status!=Status.READ_ERROR);
            stages.add(new StageArtifact(step,status,"caller-"+step,"source-"+step,"summary-"+step,"details",
                    status==Status.READ_ERROR?"busy":"",111,List.of(),missing&&step==Stage.RUNTIME?List.of():List.of(e)));
        }
        var method=LiveResearchDiagnosisOrchestrator.class.getDeclaredMethod("assemble",long.class,String.class,List.class);
        method.setAccessible(true);
        return (DiagnosisBundle)method.invoke(new LiveResearchDiagnosisOrchestrator(),111L,"202612250528",stages);
    }
    static LiveDiagnosticReportEngine.ChapterSource chapter(DiagnosisBundle bundle)throws Exception{
        var m=LiveDiagnosticReportEngine.class.getDeclaredMethod("findingChapter",DiagnosisBundle.class);
        m.setAccessible(true);
        return (LiveDiagnosticReportEngine.ChapterSource)m.invoke(new LiveDiagnosticReportEngine(),bundle);
    }
    @Test public void originalFindingRendersItsOwnSourceObservationAndCounterexample()throws Exception{
        var b=bundle(true,false);
        String body=chapter(b).detail;
        assertTrue(body.contains("FindingHash="));
        assertTrue("missing original receipt",body.contains("receipt-RUNTIME"));
        assertTrue(body.contains("observation-RUNTIME"));
        assertTrue(body.contains("counter-RUNTIME"));
        assertTrue(body.contains("caller-RUNTIME"));
        assertTrue(body.contains("RSEC-052"));
        assertTrue(body.contains("F03"));
    }
    static Map<String,Map<?,?>> entries(String body,String type){
        var result=new TreeMap<String,Map<?,?>>();
        for(String line:body.split("\n")){
            if(!line.startsWith(type+" "))continue;
            Map<?,?> m=(Map<?,?>)com.ethk3.novaonepro.strategyv2.JsonR27.parse(line.substring(type.length()+1));
            assertNull(result.put(m.get("finding").toString(),m));
        }
        return result;
    }
    @Test public void sameFindingIdsWithDifferentEvidenceCannotReuseSourceDigest()throws Exception{
        var a=bundle(true,false);
        var b=bundle(true,false,"second-view-");
        assertEquals(a.findings.get(0).checksum,b.findings.get(0).checksum);
        assertNotEquals(a.diagnosisHash,b.diagnosisHash);
        assertNotEquals(chapter(a).sourceHash,chapter(b).sourceHash);
    }
    @Test public void cyclesAndForeignReceiptsAreReadFailuresEvenWhenTheCachedBundleWasValid()throws Exception{
        var original=bundle(true,false);
        var edges=new ArrayList<>(original.edges);
        edges.add(new DependencyEdge("B14-F020-RUNTIME","B14-F010-DATA",EdgeKind.REQUIRES,"cycle"));
        var stages=new ArrayList<>(original.stages);
        StageArtifact a=stages.get(0);
        stages.set(0,new StageArtifact(a.stage,a.status,a.owner,a.source,a.summary,a.detail,a.readError,
                a.collectedAt,a.metrics,stages.get(1).evidence));
        var swapped=new DiagnosisBundle(original.createdAt,original.targetIssue,stages,original.findings,
                edges,original.overallStatus,original.primaryFindingId,original.canonicalPayload,
                original.diagnosisHash,original.validation);
        var c=chapter(swapped);
        assertEquals(Status.READ_ERROR,c.status);
        assertTrue(c.detail.contains("/CYCLE"));
        assertTrue(c.detail.contains("/FOREIGN_EVIDENCE"));
        assertTrue(entries(c.detail,"R35_FIRST").isEmpty());
    }
    @Test public void firstDependencyIsUniqueButRelatedAndIndependentFailuresRemain()throws Exception{
        var b=bundle(true,false);
        var chapter=chapter(b);
        var findings=entries(chapter.detail,"R35_FINDING");
        var groups=entries(chapter.detail,"R35_FIRST");
        assertEquals(Stage.values().length,findings.size());
        String data="B14-F010-DATA",runtime="B14-F020-RUNTIME",ledger="B14-F030-LEDGER",tree="B14-F110-FAILURE_TREE";
        assertEquals(Set.of(data,tree),groups.keySet());
        assertEquals(Set.of(data,runtime,ledger),new HashSet<>((List<?>)groups.get(data).get("review")));
        assertEquals(List.of(tree),groups.get(tree).get("review"));
        assertEquals(List.of(data),findings.get(ledger).get("first"));
        assertEquals("RSEC-052 F03 W04 A13",findings.get(runtime).get("route"));
        for(Finding f:b.findings){
            var row=findings.get(f.id);
            assertEquals(f.checksum,row.get("findingHash"));
            assertEquals(f.owner,row.get("owner"));
            var stage=b.stage(f.stage);
            assertEquals(stage.checksum,row.get("stageHash"));
            var proof=(Map<?,?>)((List<?>)row.get("proof")).get(0);
            assertEquals(stage.evidence.get(0).checksum,proof.get("sha256"));
            assertEquals(stage.evidence.get(0).counterEvidence,proof.get("counterEvidence"));
        }
        String original=chapter.detail;
        var retest=chapter(bundle(false,false));
        assertEquals(Set.of(runtime,tree),entries(retest.detail,"R35_FIRST").keySet());
        assertEquals(original,chapter(b).detail);
        assertNotEquals(original,retest.detail);
        assertEquals(Status.FAIL,retest.status);
    }
    @Test public void missingProofCannotProduceATrustedFirstFailureList()throws Exception{
        var c=chapter(bundle(false,true));
        assertEquals(Status.READ_ERROR,c.status);
        assertTrue(c.detail.contains("B14-F020-RUNTIME/NO_EVIDENCE"));
        assertTrue(entries(c.detail,"R35_FIRST").isEmpty());
        assertEquals(Stage.values().length,entries(c.detail,"R35_FINDING").size());
    }
    @Test public void snapshotAndLiveChapterAgreeAfterSpoolingAndReopen()throws Exception{
        var b=bundle(true,false);
        var direct=chapter(b);
        java.io.File dir=AttemptWindow35Test.job();
        String ref;
        try(var db=AttemptWindow35Test.make(dir,1,0,false)){
            String hash=ReportArchiveCP4.hash(new java.io.File(db.getPath()));
            try(var ctx=AttemptWindow35Test.open(db,hash,new android.os.CancellationSignal())){
                String[] detail=new String[1];
                ctx.runCheck("RSEC-074",unused->{
                    var c=new LiveDiagnosticReportEngine().findingChapterSnapshotCP4(ctx,b);
                    assertEquals(direct.sourceHash,c.sourceHash);
                    assertEquals(direct.status,c.status);
                    detail[0]=c.detail;
                    return new ReportCatalogCP4.CheckResult(c.status.name(),"controlled",c.detail);
                },null,ReportCheckSliceR344.CHECK_MS);
                ref=detail[0];
            }
            assertEquals(hash,ReportArchiveCP4.hash(new java.io.File(db.getPath())));
        }
        var files=ReportBodyRefsR35.parse(ref);
        assertEquals(1,files.size());
        var member=files.get(0);
        member.verify(dir,()->true);
        var f=new java.io.File(dir,member.name);
        assertEquals(V51ChecksumEngine.sha256(direct.detail),ReportArchiveCP4.hash(f));
        try(var out=new java.io.RandomAccessFile(f,"rw")){out.seek(0);out.write(0);}
        assertThrows(java.io.IOException.class,()->member.verify(dir,()->true));
    }
}
