package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static com.ethk3.novaonepro.ReportLayersR24.*;

/** Joins original assets, installed bytes, two owner samples and the pinned SQL image.
 * This receipt only establishes comparability. It cannot authorize a decision or a release. */
final class ReportEvidenceR35 {
    static final String ASSET="diagnostics/construction-rev35.json";
    private ReportEvidenceR35() {}

    static Map<String,Object> reopen(Map<?,?> watermark, Map<?,?> index, Map<?,?> last,
                                     Map<?,?> metrics) {
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("format","REV35_REOPEN_1");
        result.put("canGrant",false);
        result.put("pairedEffectAccepted",false);
        String failure="";
        try {
            result.putAll(identity(watermark));
        } catch (IOException e) {
            failure=e.getMessage();
        } catch (RuntimeException e) {
            failure="R35_MALFORMED_IDENTITY";
        }
        // Still diagnose objects if the owner was stopped, or an older report lacked a pin.
        try {
            same(index,last.get("objectIndex"),"R35_CHAPTER_OBJECTS");
            same(watermark.get("sourceCommit"),index.get("sourceCommit"),"R35_OBJECT_REVISION");
            same(watermark.get("factsReadAt"),index.get("sourceSnapshot"),"R35_OBJECT_WATERMARK");
            result.put("objectIndex",objects(index,map(last.get("capabilityRepairR32"))));
            require(list(metrics.get("unsupportedClaims")).isEmpty(),"R35_UNSUPPORTED_METRIC");
        } catch (IOException e) {
            result.put("objectOrMetricConflict",e.getMessage());
            if (failure.isEmpty()) failure=e.getMessage();
        } catch (RuntimeException e) {
            if (failure.isEmpty()) failure="R35_MALFORMED_OBJECT";
        }
        result.put("firstConflict",failure);
        result.put("comparable",failure.isEmpty());
        return result;
    }

    private static String hash(Map<?,?> row,String key) throws IOException {
        String s=text(row,key);
        require(s.matches("[0-9a-f]{64}"),"R35_DIGEST_"+key);
        return s;
    }

    private static String bounded(Map<?,?> row,String key) throws IOException {
        Object raw=row.get(key);
        require(raw instanceof String && ((String)raw).length()<=8192,"R35_MISSING_"+key);
        return (String)raw;
    }

    static Map<String,Object> identity(Map<?,?> w) throws IOException {
        Map<?,?> source=map(w.get("sourceManifest")), assets=map(source.get("assets"));
        String raw=bounded(source,"rev35Build");
        Map<?,?> build=map(JsonR27.parse(raw)), ref=map(assets.get(ASSET));
        String assetHash=hash(ref,"sha256");
        require(StatsR27.sha256(raw).equals(assetHash)
                && raw.getBytes(StandardCharsets.UTF_8).length==count(ref,"bytes"),"R35_BUILD_BYTES");
        same("REV35_BUILD_1",build.get("format"),"R35_FORMAT");
        same(V51BuildManifest.REV35_PLAN,build.get("plan"),"R35_PLAN");
        same(V51BuildManifest.WAVE_PLAN,build.get("wavePlan"),"R35_W_LOCK");
        same(BuildConfig.R24_REPAIR_WAVE,build.get("wave"),"R35_WAVE");
        same(V51BuildManifest.REV35_CLOCK,build.get("clock"),"R35_CLOCK");
        String type=BuildConfig.BUILD_TYPE;
        String role="inspection".equals(type)?"INSPECTION":"overlay".equals(type)?"OVERLAY":
                "release".equals(type)?"W_CANDIDATE":"DEVELOPMENT";
        same(role,build.get("role"),"R35_BUILD_ROLE");
        same(BuildConfig.APPLICATION_ID,build.get("app"),"R35_PACKAGE");
        require(count(build,"versionCode")==BuildConfig.VERSION_CODE,"R35_VERSION");
        require(!BuildConfig.SOURCE_DIRTY_R31,"R35_DIRTY");
        same(BuildConfig.SOURCE_TREE_R31,build.get("sourceTree"),"R35_TREE");
        same(ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256,hash(source,"generatedRuleSha256"),"R35_RULES");
        Map<?,?> installed=map(source.get("verifiedInstallationR341"));
        same("VERIFIED_INSTALLATION",installed.get("state"),"R35_INSTALLATION");
        require(count(installed,"installedVersionCode")==BuildConfig.VERSION_CODE,"R35_INSTALLED_VERSION");
        String apk=hash(source,"apkSha256"),certificate=hash(source,"signingCertificateSha256");
        same(apk,installed.get("apkSha256"),"R35_APK");
        same(certificate,installed.get("certificateSha256"),"R35_CERTIFICATE");
        same(ReleaseManifestR926.MANIFEST_SHA256,installed.get("releaseManifestSha256"),"R35_RELEASE");
        same(ReleaseManifestR926.MANIFEST_SHA256,source.get("releaseSha256"),"R35_CAPTURE_RELEASE");
        same(ReleaseManifestR926.MANIFEST_SHA256,build.get("releaseSha256"),"R35_ASSET_RELEASE");
        String identity=V51BuildManifest.reportFingerprintR35(apk,certificate,assetHash);
        same(identity,source.get("rev35Fingerprint"),"R35_IDENTITY");
        Map<?,?> originals=map(build.get("historicalAssets"));
        require(originals.size()==4,"R35_ORIGINAL_COUNT");
        for (String name:new String[]{"IDENTITY.json","REQUIREMENTS_1832.csv","CARDS_299.csv","SUBITEMS.csv"}) {
            String key="construction-current-"+name;
            var captured=map(assets.get("diagnostics/"+key));
            require(count(captured,"bytes")>0,"R35_EMPTY_R997");
            same(hash(originals,key),captured.get("sha256"),"R35_CHANGED_R997");
        }

        String pinBytes=bounded(source,"rev35PinOriginal");
        Map<?,?> pin=map(JsonR27.parse(pinBytes)), sidecar=map(source.get("snapshotPinR344"));
        same(StatsR27.sha256(pinBytes),sidecar.get("originalSha256"),"R35_PIN_DIGEST");
        same("R344_SNAPSHOT_PIN_V1",pin.get("format"),"R35_PIN_FORMAT");
        same(text(sidecar,"captureId"),pin.get("captureId"),"R35_PIN_ID");
        same(text(w,"reportJobId"),pin.get("jobId"),"R35_JOB");
        String snapshot=hash(source,"snapshotSha256");
        same(snapshot,pin.get("snapshotSha256"),"R35_SNAPSHOT");
        require(count(source,"snapshotBytes")>0 && count(source,"snapshotBytes")==count(pin,"snapshotBytes"),
                "R35_SNAPSHOT_BYTES");
        var start=map(source.get("r341ProcessStartScope"));
        var owner=map(source.get("r341BusinessScope"));
        var observer=map(source.get("r341SqlObservationScope"));
        for (var row:Arrays.asList(w,build,source,installed,pin,start,owner,observer))
            same(BuildConfig.SOURCE_COMMIT_R26,row.get("sourceCommit"),"R35_REVISION");
        for (var row:Arrays.asList(start,owner,observer)) {
            same("R341_RUNTIME_SCOPE_1",row.get("schema"),"R35_SCOPE");
            same(text(owner,"bootId"),row.get("bootId"),"R35_BOOT");
            same(ReleaseManifestR926.MANIFEST_SHA256,row.get("releaseId"),"R35_SCOPE_RELEASE");
        }
        same(ReleaseManifestR926.MANIFEST_SHA256,pin.get("releaseId"),"R35_PIN_RELEASE");
        same("PROCESS_SAMPLE",start.get("scopeKind"),"R35_START");
        same("PROCESS_SAMPLE",owner.get("scopeKind"),"R35_OWNER");
        same("SQL_SNAPSHOT",observer.get("scopeKind"),"R35_OBSERVER");
        same(snapshot,observer.get("sqlWatermark"),"R35_WATERMARK");
        String db=text(owner,"databaseIdentity"),process=text(owner,"processEpoch");
        for (String value:Arrays.asList(db,process,text(owner,"bootId"),text(observer,"processEpoch")))
            require(!"UNRESOLVED".equals(value)&&!"LEGACY_UNSCOPED".equals(value),"R35_UNRESOLVED");
        same(db,pin.get("databaseIdentity"),"R35_PIN_DB");
        same(db,observer.get("databaseIdentity"),"R35_OBSERVER_DB");
        if (!"UNRESOLVED".equals(start.get("databaseIdentity")))
            same(db,start.get("databaseIdentity"),"R35_START_DB");
        same(process,start.get("processEpoch"),"R35_OWNER_CHANGED");
        same(process,pin.get("producerEpoch"),"R35_PIN_OWNER");
        same(text(observer,"processEpoch"),pin.get("observerEpoch"),"R35_PIN_OBSERVER");
        require(!process.equals(observer.get("processEpoch")) && count(pin,"producerPid")>0
                && count(pin,"observerPid")>0 && count(pin,"observerPid")!=count(pin,"producerPid"),
                "R35_OBSERVER_IS_OWNER");
        require(count(start,"sampleWallAt")>0 && count(start,"sampleWallAt")<=count(owner,"sampleWallAt")
                && count(owner,"sampleWallAt")<=count(observer,"sampleWallAt")
                && count(start,"sampleMonoAt")<=count(owner,"sampleMonoAt")
                && count(owner,"sampleMonoAt")<=count(pin,"mainBeforeMonoMs")
                && count(pin,"mainBeforeMonoMs")<=count(pin,"pinBeforeMonoMs")
                && count(pin,"pinBeforeMonoMs")<=count(pin,"pinAfterMonoMs")
                && count(pin,"pinAfterMonoMs")<=count(pin,"mainAfterMonoMs")+1
                && count(pin,"mainAfterMonoMs")<=count(observer,"sampleMonoAt"),"R35_CLOCK_ORDER");
        var result=new LinkedHashMap<String,Object>();
        result.put("build",identity);
        result.put("role",role);
        result.put("owner",digest(Arrays.asList(db,process,owner.get("bootId"))));
        result.put("capture",digest(Arrays.asList(snapshot,w.get("reportJobId"),pin.get("captureId"))));
        return result;
    }

    /** ReportSemanticVerifierR31 already checks registry membership independently.
     * Compare the two actual projections, including unknowns, instead of adding meter counts. */
    static Map<String,Object> objects(Map<?,?> index,Map<?,?> diagnosis) throws IOException {
        for(String key:new String[]{"sourceSnapshot","sourceCommit"})
            same(index.get(key),diagnosis.get(key),"R35_DIAGNOSIS_"+key);
        var remaining=new HashMap<String,Map<?,?>>();
        for(String group:new String[]{"capabilities","matrices","legacyCharts","researchCharts","logicalTables"})
            for(Object raw:list(map(index.get(group)).get("objects"))) {
                var row=map(raw);
                require(remaining.put(group+"/"+text(row,"id"),row)==null,"R35_DUPLICATE_SOURCE");
            }
        require(remaining.size()==165,"R35_REGISTRY_COUNT");
        var links=new TreeMap<String,String>();
        var gaps=new TreeMap<String,Integer>();
        for (Object raw:list(diagnosis.get("rows"))) {
            var row=map(raw);
            String id=text(row,"group")+"/"+text(row,"id");
            var source=remaining.remove(id);
            require(source!=null,"R35_UNKNOWN_OR_DUPLICATE_DIAGNOSIS");
            var contract=map(row.get("evidenceContract"));
            same(index.get("sourceSnapshot"),row.get("sourceSnapshot"),"R35_ROW_WATERMARK");
            same(index.get("sourceSnapshot"),contract.get("sourceSnapshot"),"R35_LINK_WATERMARK");
            same(index.get("sourceCommit"),contract.get("sourceCommit"),"R35_LINK_REVISION");
            String hash=hash(contract,"sourceObjectSha256");
            same(StatsR27.sha256(JsonR27.write(source)),hash,"R35_OBJECT_BYTES");
            for (String field:new String[]{"implemented","callable","inputAvailable","produced","consumed","effective"})
                require(row.containsKey(field)&&Objects.equals(source.get(field),row.get(field)),"R35_"+field);
            if (source.get("label") instanceof String)
                same(source.get("label"),row.get("label"),"R35_NAME");
            links.put(id,hash);
            gaps.merge(text(row,"firstKnownGap"),1,Integer::sum);
        }
        require(remaining.isEmpty(),"R35_MISSING_DIAGNOSIS");
        var result=new LinkedHashMap<String,Object>();
        result.put("matched",links.size());
        result.put("matchedSha256",digest(links));
        result.put("firstGapCounts",gaps);
        result.put("pairedEffectAccepted",false);
        return result;
    }
}
