package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.ResearchCapabilityExperimentR31.*;
import static com.ethk3.novaonepro.strategyv2.FactoryDesignR24.*;

/** Algorithm tests on controlled generators. Never used for field qualification. */
public class FactoryDesignR24Test {
    @Test public void legacyAliasesAndDisjointPredeclaredDraws(){
        Set<Long> domains=new HashSet<>();
        Set<String> inputs=new HashSet<>();
        for(int i=0;i<20;i++){
            long s=SLOT+i;
            assertEquals(content(generateStream(Arm.NULL_UNIFORM,s,9000,3,.30)),
                    content(generateStream(Arm.SIGNAL_DISABLED,s,9000,3,.30)));
        }
        for(int t:new int[]{0,34,37,40}){
            List<Map<String,Object>> originals=new ArrayList<>();
            for(Arm arm:Arm.values()){
                if(t!=0&&arm!=Arm.SIGNAL)continue;
                for(long s=SLOT;s<SLOT+20;s++){
                    var row=new LinkedHashMap<String,Object>();
                    row.put("arm",arm.name());row.put("seed",s);
                    var draw=generateStream(arm,data(t,arm,s),9000,3,strength(t));
                    String hash=content(draw);
                    assertTrue(inputs.add(hash));assertTrue(domains.add(data(t,arm,s)));assertTrue(domains.add(search(t,arm,s)));
                    addIdentity(row,t,arm,s,hash);
                    originals.add(row);
                }
            }
            assertTrue(independent(originals,t));
            var first=originals.get(0);
            Object actual=first.put("inputSha256",originals.get(1).get("inputSha256"));
            assertFalse(independent(originals,t));
            first.put("inputSha256",actual);
            first.put("searchSeed",first.get("dataSeed"));
            assertFalse(independent(originals,t));
        }
        assertEquals(180,inputs.size());assertEquals(360,domains.size());
        assertThrows(IllegalArgumentException.class,()->key("DATA",34,Arm.NULL_UNIFORM,SLOT));
        assertThrows(IllegalArgumentException.class,()->strength(39));
    }
    @Test public void conditionalCeilingIsNotObservedPower(){
        int i=0;
        for(int t:new int[]{0,34,37,40}){
            var b=preflight(t);
            assertEquals(18,b.get("minimumDetectedForPowerLower95"));
            assertEquals(new double[]{.41902,.0047,.01751,.0493}[i++],(double)b.get("probabilityCeilingFromStreakAlone"),.0001);
            assertTrue((double)b.get("probabilityOfMeetingDesignUpperBound")<.00002);
        }
    }
    @Test public void stoppedOrFailedTrialGetsNoConfidenceLimit(){
        List<Map<String,Object>> all=new ArrayList<>();
        for(int i=0;i<20;i++){
            var m=new LinkedHashMap<String,Object>();all.add(m);
            m.put("arm","SIGNAL");m.put("status",i==19?"FAILED":"NOT_DETECTED");
            assertNull(((Map<?,?>)funnel(all,Arm.SIGNAL).get("allOriginalGates")).get("upper95"));
        }
        all.get(19).put("status","NOT_DETECTED");
        assertEquals(1-Math.pow(.05,.05),(double)((Map<?,?>)funnel(all,Arm.SIGNAL).get("allOriginalGates")).get("upper95"),1e-10);
    }
    @Test public void companionCannotResumeAsPrimaryOrSilentlyChangeInput(){
        String save;
        try(var s=new FactoryCapabilityExperimentR31("DEV_TEST",37)){
            s.step();save=s.storeSnapshot();
            assertEquals(20,s.summary().get("plannedTrials"));
        }
        var parsed=(Map<?,?>)JsonR27.parseCursorR24(save);
        String input=(String)parsed.get("inputSha256");
        assertTrue(digest(input));assertFalse(FactoryCapabilityExperimentR31.protocolHash().equals(parsed.get("protocolHash")));
        try(var again=FactoryCapabilityExperimentR31.restore(save)){
            assertEquals(37,again.tier());again.step();assertNull(again.pendingArtifact());
            assertEquals(input,((Map<?,?>)JsonR27.parseCursorR24(again.snapshot())).get("inputSha256"));
        }
        try(var wrong=FactoryCapabilityExperimentR31.restore(save.replace(input,StatsR27.sha256("wrong")))){
            assertThrows(IllegalStateException.class,wrong::step);
        }
    }

    @org.junit.Rule public org.junit.rules.TemporaryFolder tmp=new org.junit.rules.TemporaryFolder();
    @Test public void cliRejectsCrossTierRestartAndUnexpectedTrialFiles()throws Exception{
        java.nio.file.Path dir=tmp.newFolder().toPath();
        String src="CONTROLLED_NO_GATE";
        assertFalse(QualityExperimentR341.run(src,dir,1,40));
        String saved=StatsR27.sha256(java.nio.file.Files.readAllBytes(dir.resolve("checkpoint.json")));
        assertThrows(IllegalStateException.class,()->QualityExperimentR341.run(src,dir,1,37));
        assertThrows(IllegalStateException.class,()->QualityExperimentR341.run("FOREIGN",dir,1,40));
        java.nio.file.Files.write(dir.resolve("trials/SIGNAL-710016.json"),"{}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThrows(IllegalStateException.class,()->QualityExperimentR341.run(src,dir,1,40));
        assertEquals(saved,StatsR27.sha256(java.nio.file.Files.readAllBytes(dir.resolve("checkpoint.json"))));
    }
}
