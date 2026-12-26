package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.io.IOException;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public final class ReportEvidenceR35Test {
    private static final String HEAD=BuildConfig.SOURCE_COMMIT_R26;
    private static final String RELEASE=ReleaseManifestR926.MANIFEST_SHA256;
    private static String sha(String text){return StatsR27.sha256(text);}
    private static Map<String,Object> scope(String process,long time,String snapshot){
        return new RuntimeObservationScopeR341(RELEASE,HEAD,process,"KERNEL_BOOT:1",
                "database",time+50000,time,snapshot).exportEnvelope();
    }
    private static Map<String,Object> fixture(){
        Map<String,Object> assets=new TreeMap<>(),history=new TreeMap<>();
        for(String key:new String[]{"IDENTITY.json","REQUIREMENTS_1832.csv","CARDS_299.csv","SUBITEMS.csv"}){
            String name="construction-current-"+key;
            history.put(name,sha(name));
            assets.put("diagnostics/"+name,new HashMap<>(Map.of("sha256",sha(name),"bytes",name.length())));
        }
        String raw=JsonR27.write(Map.ofEntries(
                Map.entry("format","REV35_BUILD_1"), Map.entry("plan",V51BuildManifest.REV35_PLAN),
                Map.entry("wavePlan",V51BuildManifest.WAVE_PLAN),Map.entry("wave",BuildConfig.R24_REPAIR_WAVE),
                Map.entry("clock",V51BuildManifest.REV35_CLOCK),
                Map.entry("role",Map.of("inspection","INSPECTION","overlay","OVERLAY","release","W_CANDIDATE")
                    .getOrDefault(BuildConfig.BUILD_TYPE,"DEVELOPMENT")),
                Map.entry("app",BuildConfig.APPLICATION_ID),Map.entry("versionCode",BuildConfig.VERSION_CODE),
                Map.entry("sourceCommit",HEAD),Map.entry("sourceTree",BuildConfig.SOURCE_TREE_R31),
                Map.entry("releaseSha256",RELEASE),Map.entry("historicalAssets",history)));
        assets.put(ReportEvidenceR35.ASSET,Map.of("sha256",sha(raw),"bytes",raw.length()));
        var source=new TreeMap<String,Object>();
        source.put("assets",assets);source.put("rev35Build",raw);
        source.put("releaseSha256",RELEASE);source.put("sourceCommit",HEAD);
        source.put("generatedRuleSha256",ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256);
        String apk=sha("apk"),cert=sha("cert"),snap=sha("snap");
        source.put("apkSha256",apk);source.put("signingCertificateSha256",cert);
        source.put("verifiedInstallationR341", Map.of("sourceCommit",HEAD,"installedVersionCode",BuildConfig.VERSION_CODE,
                "apkSha256",apk,"certificateSha256",cert,"releaseManifestSha256",RELEASE,"state","VERIFIED_INSTALLATION"));
        source.put("rev35Fingerprint",V51BuildManifest.reportFingerprintR35(apk,cert,sha(raw)));
        source.put("snapshotSha256",snap);source.put("snapshotBytes",8192);
        String pin=JsonR27.write(Map.ofEntries(
                Map.entry("format","R344_SNAPSHOT_PIN_V1"), Map.entry("sourceCommit",HEAD),
                Map.entry("releaseId",RELEASE),Map.entry("jobId","job"),Map.entry("captureId","capture"),
                Map.entry("snapshotSha256",snap),Map.entry("snapshotBytes",8192),Map.entry("databaseIdentity","database"),
                Map.entry("producerEpoch","app"),Map.entry("observerEpoch","reader"),
                Map.entry("producerPid",100),Map.entry("observerPid",103),
                Map.entry("mainBeforeMonoMs",81),Map.entry("pinBeforeMonoMs",83),
                Map.entry("pinAfterMonoMs",90),Map.entry("mainAfterMonoMs",94)));
        source.put("snapshotPinR344",Map.of("originalSha256",sha(pin),"captureId","capture"));
        source.put("rev35PinOriginal",pin);
        source.put("r341ProcessStartScope",scope("app",21,null));
        source.put("r341BusinessScope",scope("app",80,null));
        source.put("r341SqlObservationScope",scope("reader",98,snap));
        return Map.of("sourceCommit",HEAD,"sourceManifest",source,"reportJobId","job","factsReadAt",12345L);
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> asMap(Object x){return (Map<String,Object>)x;}
    @Test public void changingOnlyOneOfTwoIndependentSourcesRevokesTheReference() throws Exception {
        var w=fixture();
        var first=ReportEvidenceR35.identity(w);
        assertEquals(first,ReportEvidenceR35.identity(asMap(JsonR27.parse(JsonR27.write(w)))));
        assertFalse(first.toString().contains(sha("cert")));
        for(String key:List.of("apkSha256","signingCertificateSha256","sourceCommit","generatedRuleSha256",
                "rev35Build","rev35PinOriginal","snapshotSha256","rev35Fingerprint","releaseSha256")){
            var changed=fixture();
            asMap(changed.get("sourceManifest")).put(key,sha("other"));
            assertThrows(key,Exception.class,()->ReportEvidenceR35.identity(changed));
        }
        for(String key:List.of("processEpoch","bootId","databaseIdentity","sourceCommit","sampleMonoAt","sampleWallAt")){
            var changed=fixture();
            var source=asMap(changed.get("sourceManifest"));
            asMap(source.get("r341BusinessScope")).put(key,key.startsWith("sample")?0L:"other");
            assertThrows(key,IOException.class,()->ReportEvidenceR35.identity(changed));
        }
        var refs=asMap(asMap(w.get("sourceManifest")).get("assets"));
        asMap(refs.get("diagnostics/construction-current-CARDS_299.csv")).put("sha256",sha("changed rows"));
        assertThrows(IOException.class,()->ReportEvidenceR35.identity(w));
    }

    private static Map<String,Object> index() {
        var groups=new TreeMap<String,List<Map<String,Object>>>();
        for(String key:List.of("capabilities","matrices","legacyCharts","researchCharts","logicalTables"))
            groups.put(key,new ArrayList<>());
        for(var d:CapabilityRegistryR30.all())groups.get("capabilities").add(d.json());
        for(var d:MatrixRegistryR30.all())groups.get("matrices").add(Map.of("id",d.id));
        for(var d:ChartRegistryR31.all())
            groups.get(d.group==ChartRegistryR31.Group.RESEARCH?"researchCharts":"legacyCharts").add(Map.of("id",d.id));
        for(String id:ResearchTableAdaptersR30R1.ids())groups.get("logicalTables").add(Map.of("id",id));
        var meter=groups.get("capabilities").get(0);
        meter.put("callable",true);meter.put("runtimeEvidenceR33",Map.of("count",501));
        var result=new TreeMap<String,Object>();
        groups.forEach((group,rows)->result.put(group,Map.of("objects",rows)));
        result.put("sourceCommit",HEAD);result.put("sourceSnapshot",12345L);
        return result;
    }
    @Test @SuppressWarnings("unchecked") public void reconcileRealRegistryAndRejectMeterOnlyOrMixedRevision() throws Exception {
        var idx=index();
        var diagnosis=RepairDiagnosisR32.build(idx);
        var chapter=Map.of("objectIndex",idx,"capabilityRepairR32",diagnosis);
        var measured=ReportEvidenceR35.reopen(fixture(),idx,chapter,Map.of("unsupportedClaims",List.of()));
        assertEquals(measured.toString(),true,measured.get("comparable"));
        var summary=asMap(measured.get("objectIndex"));
        assertEquals(165,summary.get("matched"));
        assertEquals(false,summary.get("pairedEffectAccepted"));
        assertEquals(false,measured.get("canGrant"));
        System.out.println("SYNTHETIC C65 same snapshot "+summary);
        var rows=(List<Map<String,Object>>)diagnosis.get("rows");
        var original=rows.get(0);
        assertNull(original.get("effective"));
        original.put("effective",true);
        assertThrows(IOException.class,()->ReportEvidenceR35.objects(idx,diagnosis));
        original.put("effective",null);
        var contract=asMap(original.get("evidenceContract"));
        contract.put("sourceCommit","0".repeat(40));
        assertThrows(IOException.class,()->ReportEvidenceR35.objects(idx,diagnosis));
        contract.put("sourceCommit",HEAD);
        assertEquals(165,ReportEvidenceR35.objects(idx,diagnosis).get("matched"));
        rows.remove(0);
        assertThrows(IOException.class,()->ReportEvidenceR35.objects(idx,diagnosis));
        rows.add(rows.get(0));
        assertThrows(IOException.class,()->ReportEvidenceR35.objects(idx,diagnosis));
        var revoked=ReportEvidenceR35.reopen(fixture(),idx,chapter,Map.of("unsupportedClaims",List.of()));
        assertEquals(false,revoked.get("comparable"));
        assertTrue(revoked.get("firstConflict").toString().contains("DUPLICATE"));
        System.out.println("SYNTHETIC C65 collision "+revoked.get("firstConflict"));
    }
}
