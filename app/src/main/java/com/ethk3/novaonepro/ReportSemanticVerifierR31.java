package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** The generated document and its actual delivered ZIP share a hash-bound
 * semantic receipt. ZIP readback streams every member/CRC, including split ZIPs;
 * it does not expand another complete report object in memory. */
public final class ReportSemanticVerifierR31 {
    private ReportSemanticVerifierR31() {}
    public static final String RECEIPT="R31_SEMANTIC_RECEIPT.json";
    private static Map<?,?> map(Object value)throws IOException {
        if(!(value instanceof Map))throw new IOException("REPORT_SEMANTIC_OBJECT_MISSING");return (Map<?,?>)value;
    }
    private static List<?> list(Object value)throws IOException {
        if(!(value instanceof List))throw new IOException("REPORT_SEMANTIC_ARRAY_MISSING");return (List<?>)value;
    }
    private static void require(boolean condition,String reason)throws IOException {if(!condition)throw new IOException("REPORT_SEMANTIC_"+reason);}
    private static void exactIds(Object values,String field,Set<String> expected,String reason)throws IOException {
        Set<String> actual=new HashSet<>();
        for(Object value:list(values)) {
            Object id=map(value).get(field);
            require(id instanceof String&&actual.add((String)id),reason+"_DUPLICATE_OR_MISSING_ID");
        }
        require(actual.equals(expected),reason+"_ID_SET");
    }
    private static void checkpoint(ReportNativeCP4.Control control)throws IOException {
        if(Thread.currentThread().isInterrupted()||!control.shouldContinue())throw new InterruptedIOException("REPORT_SEMANTIC_CANCELLED");
    }
    public static void validateDocument(Map<String,Object> document,ReportJobJournalCP12.Job job)throws IOException {
        require(list(document.get("chapters")).size()==12,"CHAPTER_COUNT");
        require(MetricDefinitionsR29.R31_VERSION.equals(document.get("metricRegistryVersion")),"METRIC_VERSION");
        Map<?,?> watermark=map(document.get("snapshotWatermark"));
        require(job.jobId.equals(watermark.get("reportJobId")),"JOB_ID");
        require(job.snapshotSha.equals(map(watermark.get("sourceManifest")).get("snapshotSha256")),"SNAPSHOT_ID");
        Set<String> chapters=new HashSet<>();for(int i=1;i<=12;i++)chapters.add(String.format(Locale.ROOT,"R30_%02d",i));
        exactIds(document.get("chapters"),"sectionId",chapters,"CHAPTER");
        if(document.containsKey("sourceHealthR341")){
            List<Map<?,?>> rows=new ArrayList<>();for(Object item:list(document.get("chapters")))rows.add(map(item));
            require(com.ethk3.novaonepro.strategyv2.ReportR29.sourceHealthR341(rows).equals(document.get("sourceHealthR341")),"SOURCE_HEALTH_ROLLUP");
        }else if(map(watermark.get("sourceManifest")).containsKey("checksR341"))throw new IOException("REPORT_SEMANTIC_SOURCE_HEALTH_REQUIRED");
        Set<String> metrics=new HashSet<>();for(Object raw:list(document.get("metricResults"))) {
            Map<?,?> metric=map(raw);String id=String.valueOf(metric.get("metricId"));
            require(metrics.add(id),"DUPLICATE_METRIC");require(metric.get("r31Definition") instanceof Map&&metric.get("r31Evaluation") instanceof Map,"UNWIRED_METRIC:"+id);
        }
        require(metrics.size()==44,"METRIC_COUNT");for(CheckMetricCrosswalkR31.Metric definition:CheckMetricCrosswalkR31.definitions())require(metrics.contains(definition.id),"MISSING_METRIC:"+definition.id);
        Map<?,?> objects=map(document.get("objectIndex"));
        for(Object[] expected:new Object[][]{{"legacyCharts",29},{"researchCharts",18},{"matrices",20},{"logicalTables",16},{"capabilities",82}})
            require(list(map(objects.get(expected[0])).get("objects")).size()==(Integer)expected[1],"OBJECT_COUNT:"+expected[0]);
        Set<String> legacy=new HashSet<>(ChartRegistryR31.visibleLegacyIds()),research=new HashSet<>(),matrices=new HashSet<>(),capabilities=new HashSet<>();
        for(ChartRegistryR31.Entry entry:ChartRegistryR31.all())if(entry.group==ChartRegistryR31.Group.RESEARCH)research.add(entry.id);
        for(MatrixRegistryR30.Definition entry:MatrixRegistryR30.all())matrices.add(entry.id);
        for(CapabilityRegistryR30.Definition entry:CapabilityRegistryR30.all())capabilities.add(entry.id);
        for(Object[] expected:new Object[][]{{"legacyCharts",legacy},{"researchCharts",research},{"matrices",matrices},{"capabilities",capabilities}}) {
            @SuppressWarnings("unchecked") Set<String> ids=(Set<String>)expected[1];
            exactIds(map(objects.get(expected[0])).get("objects"),"objectId",ids,"OBJECT:"+expected[0]);
        }
        require(list(document.get("researchTables")).size()==16,"TABLE_READ_RECEIPTS");
        Set<String> tables=new HashSet<>(ResearchTableAdaptersR30R1.ids());
        exactIds(document.get("researchTables"),"id",tables,"TABLE_READER");
        exactIds(map(objects.get("logicalTables")).get("objects"),"id",tables,"TABLE_OBJECT");
        for(Object raw:list(document.get("chapters"))) {
            Map<?,?> chapter=map(raw);require(Objects.equals(watermark,chapter.get("snapshotWatermark")),"CHAPTER_WATERMARK");
            if("R30_12".equals(chapter.get("sectionId"))) {
                Map<?,?> complete=map(chapter.get("completeSnapshotEvidenceR31"));
                require("R31_COMPLETE_CAPTURED_EVIDENCE_V1".equals(complete.get("format")),"COMPLETE_EVIDENCE_VERSION");
                require(Objects.equals(watermark,complete.get("snapshotWatermark")),"COMPLETE_EVIDENCE_WATERMARK");
                map(complete.get("facts"));map(complete.get("sources"));list(complete.get("sourceErrors"));
            }
        }
        // Preserve structural error ownership before checking exact shared evidence references.
        try{ReportEvidenceProjectionR33.validateDocument(document);}catch(RuntimeException invalid){throw new IOException("REPORT_SEMANTIC_REFERENCE_INVALID:"+invalid.getMessage(),invalid);}
    }
    private static void combine(byte[] total,String name,String hash)throws Exception {
        byte[] value=MessageDigest.getInstance("SHA-256").digest((name+"\u0000"+hash).getBytes(StandardCharsets.UTF_8));
        for(int i=0;i<total.length;i++)total[i]^=value[i];
    }
    public static File writeReceipt(File directory,Map<String,Object> document,ReportCatalogCP4.Result catalog,
            ReportJobJournalCP12.Job job,boolean raw,ReportNativeCP4.Control control)throws Exception {
        validateDocument(document,job);Set<String> expected=new TreeSet<>();for(CheckMetricCrosswalkR31.Check check:CheckMetricCrosswalkR31.checks())expected.add(check.id);
        ReportBodyRefsR35 texts=new ReportBodyRefsR35();
        Map<String,Object> checks=new TreeMap<>();byte[] catalogDigest=new byte[32];int pages=0;
        for(File page:catalog.indexFiles) {
            checkpoint(control);String hash=ReportArchiveCP4.hash(page,control);combine(catalogDigest,page.getName(),hash);pages++;
            try(ReportArchiveVerifierCP12.LineReader lines=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(page),131072)) {
                byte[] line;while((line=lines.next())!=null) {
                    checkpoint(control);JSONObject row=new JSONObject(new String(line,StandardCharsets.UTF_8));
                    if(!"check_result".equals(row.optString("kind")))continue;
                    if("EXECUTED".equals(row.optString("execution_state")))texts.collect(row.getString("evidence"));
                    String id=row.getString("id");require(expected.contains(id)&&!checks.containsKey(id),"CHECK_ID:"+id);
                    Map<String,Object> result=new LinkedHashMap<>();for(String field:new String[]{"execution_state","domain_outcome","health","completes_contract"})result.put(field,row.opt(field));checks.put(id,result);
                }
            }
        }
        require(checks.keySet().equals(expected)&&checks.size()==96,"CHECK_COUNT_OR_SET");
        Map<String,Object> receipt=new LinkedHashMap<>();receipt.put("format","R31_REPORT_SEMANTICS_V1");receipt.put("jobId",job.jobId);receipt.put("snapshotSha256",job.snapshotSha);
        receipt.put("sourceCommit",map(document.get("snapshotWatermark")).get("sourceCommit"));receipt.put("reportSha256",ReportArchiveCP4.hash(new File(directory,"R30_REPORT.json"),control));
        receipt.put(ReportBodyRefsR35.RECEIPT_KEY,texts.freeze(directory,control));
        receipt.put("readableSha256R35",ReportArchiveCP4.hash(new File(directory,"REPORT_DETAILS.txt"),control));
        receipt.put("chapters",12);receipt.put("metrics",44);receipt.put("checks",checks);receipt.put("catalogPages",pages);receipt.put("catalogHashXor",ReportArchiveCP4.hex(catalogDigest));receipt.put("rawEvidence",raw);
        List<Map<String,Object>> sections=new ArrayList<>();
        boolean auditExecuted="EXECUTED".equals(map(checks.get("RSEC-018")).get("execution_state"));
        for (int section=0;auditExecuted && section<14;section++) {
            File cursor=new File(directory,"audit-018-"+section+".json");
            if (!cursor.isFile()) break;
            JSONObject part=new JSONObject(ReportJobJournalCP12.readAtomic(cursor,1024*1024));
            String body=part.getString("body"), key=part.getString("key");
            require(part.getString("sha256").equals(V51ChecksumEngine.sha256(key+"|"+body)),"AUDIT_SECTION_HASH");
            JSONObject parsed=new JSONObject(body);
            Map<String,Object> row=new LinkedHashMap<>();
            row.put("section",section);row.put("sha256",part.getString("sha256"));row.put("elapsedMs",parsed.getLong("elapsedMs"));
            if (parsed.has("acceptanceWindow")) row.put("acceptanceWindow",JsonR27.parse(parsed.getJSONObject("acceptanceWindow").toString()));
            sections.add(row);
        }
        receipt.put("auditSectionsR344",sections);
        Map<String,Object> observedAssessmentR24=assessChecksR342(checks);
        ReportCoverageR24.verify(map(map(document.get("snapshotWatermark")).get("sourceManifest")),
                observedAssessmentR24,job.jobId,job.snapshotSha);
        receipt.put("checkAssessmentR342",observedAssessmentR24);
        receipt.put(ReportLayersR24.KEY,ReportLayersR24.read(document,checks));
        File sourceOutput=new File(directory,ReportCoverageR24.SEALED);
        String sourceText=ReportCoverageR24.readSource(sourceOutput);
        Map<?,?> sourceMap=map(JsonR27.parse(sourceText));
        ReportCoverageR24.verify(sourceMap,observedAssessmentR24,job.jobId,job.snapshotSha);
        receipt.put(LegacyReportBindingR35.RECEIPT,LegacyReportBindingR35.read(
                directory,job.snapshotSha,sourceMap,control));
        Object versions=sourceMap.get(VersionWindowR35.KEY);
        Object projected=map(map(document.get("snapshotWatermark")).get("sourceManifest")).get(VersionWindowR35.KEY);
        File inputFile=new File(directory,ReportCoverageR24.SOURCE);
        Map<?,?> sourceInput=map(JsonR27.parse(ReportCoverageR24.readSource(inputFile)));
        Object captured=sourceInput.get(VersionWindowR35.KEY);
        Object shadow=sourceMap.get(ShadowReportR35.KEY);
        require(Objects.equals(shadow,sourceInput.get(ShadowReportR35.KEY))
                &&Objects.equals(shadow,map(map(document.get("snapshotWatermark")).get("sourceManifest"))
                        .get(ShadowReportR35.KEY))&&(shadow==null||versions!=null),"SHADOW_CALENDAR_PROJECTION");
        require(Objects.equals(versions,projected)&&Objects.equals(versions,captured),"VERSION_WINDOW_PROJECTION");
        if(versions!=null){
            JSONObject ref=new JSONObject(JsonR27.write(map(versions)));
            JSONObject totals=VersionWindowR35.reopen(directory,ref,job.snapshotSha,
                    String.valueOf(receipt.get("sourceCommit")),control);
            require(Objects.equals(JsonR27.parse(totals.toString()),map(versions).get("summary")),"VERSION_WINDOW_TOTALS");
            if(shadow!=null){
                JSONObject research=new JSONObject(JsonR27.write(map(shadow)));
                JSONObject observed=ShadowReportR35.reopen(directory,research,job.snapshotSha,totals.getString("database"),control);
                require(Objects.equals(JsonR27.parse(observed.toString()),map(shadow).get("summary")),"SHADOW_CALENDAR_TOTALS");
                receipt.put(ShadowReportR35.KEY,shadow);
            }
            checkpoint(control);
            receipt.put(ObjectReadbackR35.KEY,ObjectReadbackR35.capture(document,(String)receipt.get("sourceCommit"),
                    job.snapshotSha,(String)receipt.get("reportSha256")));
            checkpoint(control);
            receipt.put(VersionWindowR35.KEY,versions);
            receipt.put("coverageR24",sourceMap.get("coverageR24"));
            receipt.put("omittedPayloads",sourceMap.get("omittedPayloads"));
        }
        String inputHash=ReportArchiveCP4.hash(inputFile,control);
        require(inputHash.equals(map(sourceMap.get("coverageR24")).get("inputSha256")),"SOURCE_INPUT_DIGEST");
        receipt.put("sourceInputSha256R24",inputHash);
        receipt.put("sourceOutputSha256R24",ReportArchiveCP4.hash(sourceOutput,control));
        if(document.get("sourceHealthR341") instanceof Map){
            Map<?,?> health=(Map<?,?>)document.get("sourceHealthR341");
            Map<String,Object> overview=new LinkedHashMap<>();
            for(String key:new String[]{"health","sourceCount","ok","empty","unavailable"})overview.put(key,health.get(key));
            overview.put("observationsSha256",V51ChecksumEngine.sha256(JsonR27.write(health)));
            receipt.put("sourceHealthR341",overview);
        }
        File frozenAttachments=new File(directory,"attachments.jsonl");
        if(frozenAttachments.isFile()){
            Map<String,Object> coverage=new LinkedHashMap<>();coverage.put("mode",raw?"FULL_RAW":"DIAGNOSTIC");
            coverage.put("snapshotSha256",job.snapshotSha);coverage.put("snapshotCapturedAt",job.snapshotWallMs);
            coverage.put("attachmentDescriptorSha256",ReportArchiveCP4.hash(frozenAttachments,control));
            coverage.put("excludedKinds",raw?Collections.emptyList():Arrays.asList("DATABASE_SNAPSHOT","INSTALLED_APK","MODEL_AND_TRAINING_ORIGINALS"));
            boolean complete=raw && describeTrainingInventory(new File(directory,"training-requests-r344.jsonl"),coverage,control);
            coverage.put("allRequestedRawPayload",complete);
            coverage.put("status",raw?(complete?"COMPLETE":"INCOMPLETE"):"DIAGNOSTIC");
            receipt.put("rawPayloadCoverageR341",coverage);
        }
        receipt.put("scope","DOCUMENT_IDENTITY_OBJECT_AND_CHECK_COVERAGE_NOT_BUSINESS_HEALTH_OR_NATURAL_QUALITY");
        File file=new File(directory,RECEIPT);ReportJobJournalCP12.writeAtomic(file,JsonR27.write(receipt));return file;
    }

    static boolean describeTrainingInventory(File inventory,Map<String,Object> coverage,
                                            ReportNativeCP4.Control control)throws Exception {
        // Historical interrupted jobs may have no frozen training inventory.
        if (!inventory.isFile()) return false;
        int missing=0, verified=0;
        try(ReportArchiveVerifierCP12.LineReader lines=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(inventory),8192)){
            byte[] line;
            while((line=lines.next())!=null){
                checkpoint(control);
                String state=new JSONObject(new String(line,StandardCharsets.UTF_8)).getString("state");
                if ("VERIFIED_BYTES".equals(state)) verified++;
                else if ("MISSING_SCHEMA".equals(state)||"MISSING_ORIGINAL".equals(state)) missing++;
                else throw new IOException("REPORT_TRAINING_INVENTORY_STATE");
            }
        }
        coverage.put("trainingInventorySha256",ReportArchiveCP4.hash(inventory,control));
        coverage.put("verifiedTrainingMembers",verified);
        coverage.put("missingTrainingEntries",missing);
        return missing==0;
    }

    static Map<String,Object> assessChecksR342(Map<String,Object> checks)throws IOException {
        Map<String,Object> summary=new LinkedHashMap<>();
        Map<String,Integer> execution=new TreeMap<>();
        Map<String,Integer> outcomes=new TreeMap<>();
        Map<String,List<String>> unresolved=new LinkedHashMap<>();
        for(CheckMetricCrosswalkR31.Check contract:CheckMetricCrosswalkR31.checks()){
            if(!checks.containsKey(contract.id))continue;
            Map<?,?> result=map(checks.get(contract.id));
            String executionState=String.valueOf(result.get("execution_state"));
            String outcome=String.valueOf(result.get("domain_outcome"));
            String health=String.valueOf(result.get("health"));
            execution.merge(executionState,1,Integer::sum);
            outcomes.merge(outcome,1,Integer::sum);
            if(!"EXECUTED".equals(executionState)
                    ||!Arrays.asList("PASS","OBSERVED","NOT_APPLICABLE").contains(health)
                    ||"OBSERVED_EMPTY".equals(outcome))
                unresolved.put(contract.id,contract.metrics);
        }
        summary.put("registeredCheckDenominator",CheckMetricCrosswalkR31.checks().size());
        summary.put("execution",execution);
        summary.put("evidenceConclusion",outcomes);
        summary.put("affectedMetricIdsByCheck",unresolved);
        summary.put("businessAcceptance","INDEPENDENT_METRIC_AND_FIELD_RECEIPTS_REQUIRED");
        return summary;
    }
    private static final class FrozenAttachment {
        final long bytes;final String hash;
        FrozenAttachment(long bytes,String hash){this.bytes=bytes;this.hash=hash;}
    }
    private static Map<String,FrozenAttachment> expectedAttachmentsR341(File directory,JSONObject receipt,
            ReportNativeCP4.Control control)throws Exception {
        Map<String,FrozenAttachment> expected=new HashMap<>();
        JSONObject coverage=receipt.optJSONObject("rawPayloadCoverageR341");
        if(coverage==null)return expected;
        File manifest=ReportArchiveVerifierCP12.inside(directory,"attachments.jsonl");
        String hash=coverage.getString("attachmentDescriptorSha256");
        require(manifest.isFile()&&hash.equals(ReportArchiveCP4.hash(manifest,control)),"RAW_ATTACHMENT_DESCRIPTOR_HASH");
        expected.put("attachments.jsonl",new FrozenAttachment(manifest.length(),hash));
        try(ReportArchiveVerifierCP12.LineReader rows=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(manifest),8192)){
            byte[] line;while((line=rows.next())!=null){
                checkpoint(control);
                JSONObject entry=new JSONObject(new String(line,StandardCharsets.UTF_8));
                String name=entry.getString("logicalName"), digest=entry.getString("sha256");long bytes=entry.getLong("bytes");
                require(expected.size()<200000&&bytes>=0&&digest.matches("[0-9a-f]{64}")&&"FIXED_VERIFIED".equals(entry.optString("state")),"RAW_ATTACHMENT_DESCRIPTOR");
                require(expected.put(name,new FrozenAttachment(bytes,digest))==null,"RAW_ATTACHMENT_DUPLICATE");
            }
        }
        require(!receipt.getBoolean("rawEvidence")||expected.containsKey("installed-app.apk"),"FULL_RAW_INSTALLED_APK_MISSING");
        if (coverage.has("trainingInventorySha256")) {
            File inventory=ReportArchiveVerifierCP12.inside(directory,"training-requests-r344.jsonl");
            FrozenAttachment frozen=expected.get(inventory.getName());
            require(frozen!=null && frozen.hash.equals(coverage.getString("trainingInventorySha256")) &&
                    frozen.hash.equals(ReportArchiveCP4.hash(inventory,control)),"RAW_TRAINING_INVENTORY_HASH");
            int present=0,absent=0;
            Set<String> names=new HashSet<>();
            try(ReportArchiveVerifierCP12.LineReader lines=new ReportArchiveVerifierCP12.LineReader(new FileInputStream(inventory),8192)){
                byte[] line;
                while ((line=lines.next())!=null) {
                    checkpoint(control);
                    JSONObject row=new JSONObject(new String(line,StandardCharsets.UTF_8));
                    String state=row.getString("state");
                    if ("MISSING_SCHEMA".equals(state)) { absent++; continue; }
                    String member=row.getString("member");
                    require(names.add(member),"RAW_TRAINING_DUPLICATE");
                    FrozenAttachment actual=expected.get(member);
                    if ("MISSING_ORIGINAL".equals(state)) {
                        require(actual==null,"RAW_TRAINING_CONTRADICTORY_ABSENCE"); absent++;
                    } else {
                        require("VERIFIED_BYTES".equals(state) && actual!=null && actual.bytes==row.getLong("bytes")
                                && actual.hash.equals(row.getString("sha256")),"RAW_TRAINING_MEMBER");
                        present++;
                    }
                }
            }
            require(present==coverage.getInt("verifiedTrainingMembers") && absent==coverage.getInt("missingTrainingEntries")
                    && (absent==0)==coverage.getBoolean("allRequestedRawPayload"),"RAW_TRAINING_COUNTS");
        }
        return expected;
    }
    private static final class Parts extends InputStream {
        final List<File> files;int at;InputStream current;
        Parts(List<File> files){this.files=files;}
        @Override public int read()throws IOException{byte[] one=new byte[1];int n=read(one,0,1);return n<0?-1:one[0]&255;}
        @Override public int read(byte[] bytes,int offset,int length)throws IOException {
            if(length==0)return 0;for(;;){if(current==null){if(at>=files.size())return -1;current=new FileInputStream(files.get(at++));}
                int n=current.read(bytes,offset,length);if(n>=0)return n;current.close();current=null;}
        }
        @Override public void close()throws IOException{if(current!=null){current.close();current=null;}}
    }
    /** Called under both cleanup locks only after the complete ZIP has
     * passed verifyDelivery. Recheck the descriptor and the private copies.
     * The archive retains the original bytes, including training members.
     * An unreferenced file is never presumed to be scratch. */
    private static final Set<String> COPIES_R35=new HashSet<>(Arrays.asList(
            "R30_REPORT.json","R30_REPORT.md","REPORT_DETAILS.txt","DIAGNOSTIC_SCOPE.json","STORAGE_CENSUS.txt",
            "R26_POLICY_IDENTITIES.jsonl","R26_FROZEN_SURFACE.json","R27_REPORT.md","R26_REPORT.json",
            "UPGRADE_DIAGNOSIS.md","UPGRADE_DIAGNOSIS.json","STRATEGY_MATRICES.json","FILE_STATE.jsonl"));
    static long[] retireVerifiedCopiesR35(File directory,ReportJobJournalCP12.Job job,ReportNativeCP4.Control control)throws Exception{
        Map<String,FrozenAttachment> rendered=new LinkedHashMap<>();
        verifyDelivery(directory,job,control,rendered);
        File receiptFile=ReportArchiveVerifierCP12.inside(directory,RECEIPT);
        JSONObject receipt=new JSONObject(ReportJobJournalCP12.readAtomic(receiptFile,65536));
        Map<String,FrozenAttachment> verified=expectedAttachmentsR341(directory,receipt,control);
        Map<String,Long> lengths=new LinkedHashMap<>();
        for(FrozenAttachment entry:verified.values()){
            Long old=lengths.put(entry.hash,entry.bytes);
            require(old==null||old.longValue()==entry.bytes,"R35_FIXED_LENGTH_CONFLICT");
        }
        List<File> safe=new ArrayList<>();
        long covered=0;
        for(Map.Entry<String,Long> row:lengths.entrySet()){
            checkpoint(control);
            String hash=row.getKey();
            String path="attachments/"+hash.substring(0,2)+"/"+hash.substring(2,4)+"/"+hash+".fixed";
            File local=ReportArchiveVerifierCP12.inside(directory,path);
            if(!local.exists())continue;
            require(local.isFile()&&local.length()==row.getValue()&&hash.equals(ReportArchiveCP4.hash(local,control)),
                    "R35_PRIVATE_ATTACHMENT_CHANGED");
            safe.add(local);covered=Math.addExact(covered,local.length());
        }
        // Only members from the verified delivery get a path. Do not follow
        // links, infer file names from extensions, or discard a newer render.
        for(Map.Entry<String,FrozenAttachment> row:rendered.entrySet()){
            checkpoint(control);
            File local=ReportArchiveVerifierCP12.inside(directory,row.getKey());
            if(!local.exists())continue;
            FrozenAttachment copy=row.getValue();
            require(local.isFile()&&local.length()==copy.bytes&&copy.hash.equals(ReportArchiveCP4.hash(local,control)),
                    "R35_RENDER_CHANGED");
            safe.add(local);covered=Math.addExact(covered,local.length());
        }
        for(File file:safe){
            checkpoint(control);
            if(!file.delete())throw new IOException("R35_ATTACHMENT_CLEANUP");
        }
        return new long[]{verified.size()+rendered.size(),safe.size(),covered};
    }

    /** Reads exactly the files the Provider/SAF consumers receive, before READY. */
    public static void verifyDelivery(File directory,ReportJobJournalCP12.Job job,ReportNativeCP4.Control control)throws Exception {
        verifyDelivery(directory,job,control,null);
    }
    private static void verifyDelivery(File directory,ReportJobJournalCP12.Job job,ReportNativeCP4.Control control,
                                       Map<String,FrozenAttachment> rendered)throws Exception{
        File receiptFile=new File(directory,RECEIPT);JSONObject receipt=new JSONObject(ReportJobJournalCP12.readAtomic(receiptFile,65536));
        require(job.jobId.equals(receipt.getString("jobId"))&&job.snapshotSha.equals(receipt.getString("snapshotSha256")),"RECEIPT_IDENTITY");
        JSONObject index=new JSONObject(ReportJobJournalCP12.readAtomic(new File(directory,"delivery/index.json"),65536));require(job.jobId.equals(index.getString("jobId")),"DELIVERY_JOB_ID");
        require(Arrays.asList("SCREPORT_SINGLE_ZIP_R992",ReportPublicationCP12.ZIP_PART_FORMAT_R30).contains(index.getString("format")),"DELIVERY_FORMAT");
        if(ReportPublicationCP12.ZIP_PART_FORMAT_R30.equals(index.getString("format")))ReportPublicationCP12.verifyPartsR30(directory,index,control);
        JSONArray rows=index.getJSONArray("files");require(rows.length()>0&&rows.length()<=128,"DELIVERY_COUNT");List<File> files=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject row=rows.getJSONObject(i);File file=ReportArchiveVerifierCP12.inside(directory,row.getString("path"));require(file.length()==row.getLong("bytes")&&ReportArchiveCP4.hash(file,control).equals(row.getString("sha256")),"DELIVERY_FILE_HASH");files.add(file);}
        Set<String> required=new HashSet<>(Arrays.asList("R30_REPORT.json","R30_REPORT.md",RECEIPT,"REPORT_DETAILS.txt","R26_REPORT.json","R27_REPORT.md","R26_POLICY_IDENTITIES.jsonl","R26_FROZEN_SURFACE.json","STORAGE_CENSUS.txt",receipt.getBoolean("rawEvidence")?"snapshot.db":"DIAGNOSTIC_SCOPE.json"));
        Map<String,FrozenAttachment> attachments=expectedAttachmentsR341(directory,receipt,control);
        // Legacy receipts are still readable. New receipts bind both members, including
        // the exact pre-check input retained across interrupted export attempts.
        boolean coverage=receipt.has("sourceInputSha256R24")||receipt.has("sourceOutputSha256R24");
        if(coverage){required.add(ReportCoverageR24.SOURCE);required.add(ReportCoverageR24.ORIGINAL);}
        ReportBodyRefsR35 texts=receipt.has(ReportBodyRefsR35.RECEIPT_KEY)?new ReportBodyRefsR35():null;
        byte[] catalogDigest=new byte[32];int pages=0;String reportHash=null,receiptHash=null;Set<String> names=new HashSet<>();
        try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new Parts(files),32768))) {
            ZipEntry entry;byte[] buffer=new byte[32768];while((entry=zip.getNextEntry())!=null) {
                checkpoint(control);String name=entry.getName();require(!name.startsWith("/")&&!name.contains("..")&&!name.contains("\\"),"ZIP_PATH");
                require(names.size()<200000&&names.add(name),"ZIP_DUPLICATE_OR_EXCESS_MEMBERS");
                MessageDigest digest=MessageDigest.getInstance("SHA-256");int n;long count=0;while((n=zip.read(buffer))!=-1){checkpoint(control);digest.update(buffer,0,n);count=Math.addExact(count,n);}zip.closeEntry(); // CRC is checked by ZipInputStream.
                String hash=ReportArchiveCP4.hex(digest.digest());required.remove(name);
                if(rendered!=null){
                    if(COPIES_R35.contains(name))rendered.put(name,new FrozenAttachment(count,hash));
                    if(name.matches("catalog-[0-9]{4,}[.]jsonl"))
                        rendered.put("catalog/"+name,new FrozenAttachment(count,hash));
                }
                if(texts!=null&&name.startsWith("report-text-"))texts.observe(name,count,hash);
                FrozenAttachment expected=attachments.remove(name);
                if(expected!=null)require(expected.bytes==count&&expected.hash.equals(hash),"ZIP_FROZEN_ATTACHMENT_HASH:"+name);
                // Earlier receipts did not bind this independent human copy.
                if(name.equals("REPORT_DETAILS.txt")&&receipt.has("readableSha256R35"))
                    require(hash.equals(receipt.getString("readableSha256R35")),"ZIP_READABLE_DIGEST");
                if(name.equals(LegacyReportBindingR35.MEMBER)&&receipt.has(LegacyReportBindingR35.RECEIPT))
                    require(hash.equals(receipt.getString(LegacyReportBindingR35.RECEIPT)),"ZIP_R26_DIGEST");
                if(name.equals("snapshot.db"))require(job.snapshotSha.equals(hash)&&job.snapshotBytes==count,"ZIP_SNAPSHOT_HASH");
                if(name.equals("R30_REPORT.json"))reportHash=hash;if(name.equals(RECEIPT))receiptHash=hash;
                if(coverage&&ReportCoverageR24.SOURCE.equals(name))
                    require(hash.equals(receipt.getString("sourceOutputSha256R24")),"ZIP_SOURCE_OUTPUT_DIGEST");
                if(coverage&&ReportCoverageR24.ORIGINAL.equals(name))
                    require(hash.equals(receipt.getString("sourceInputSha256R24")),"ZIP_SOURCE_INPUT_DIGEST");
                // The existing archive protocol names catalog pages at its root;
                // their private source paths are catalog/catalog-NNNN.jsonl.
                if(name.matches("catalog-[0-9]{4,}\\.jsonl")){combine(catalogDigest,name,hash);pages++;}
            }
        }
        if(texts!=null)require(texts.digest().equals(receipt.getString(ReportBodyRefsR35.RECEIPT_KEY)),"ZIP_TEXT_SET");
        require(required.isEmpty(),"ZIP_MISSING_MEMBERS:"+required);
        require(attachments.isEmpty(),"ZIP_MISSING_FROZEN_ATTACHMENT_COUNT:"+attachments.size());
        require(receipt.getString("reportSha256").equals(reportHash)&&ReportArchiveCP4.hash(receiptFile,control).equals(receiptHash),"ZIP_DOCUMENT_OR_RECEIPT_HASH");
        require(pages==receipt.getInt("catalogPages")&&ReportArchiveCP4.hex(catalogDigest).equals(receipt.getString("catalogHashXor")),"ZIP_CHECK_EVIDENCE_CLOSURE");
    }
}
