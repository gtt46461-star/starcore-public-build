package com.ethk3.novaonepro;

import android.util.JsonReader;
import android.util.JsonToken;
import com.ethk3.novaonepro.strategyv2.ReportMetricContractR26;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CodingErrorAction;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.*;

/** Reopen the rendered R26 document against the same frozen job as R30. Read once,
 * discarding research payloads, and bind exactly those bytes through delivery. */
final class LegacyReportBindingR35 {
    static final String MEMBER="R26_REPORT.json";
    static final String RECEIPT="legacyReportSha256R35";
    private static final Set<String> R27=new HashSet<>(Arrays.asList("R27_01_WIN_RATE_TRUTH",
            "R27_02_EVOLUTION_TRUTH","R27_03_CONTINUOUS_RUNTIME","R27_04_UPGRADE_CONTINUITY"));
    private static final String GAPS="R29_12_ACCEPTANCE_GAPS";
    private final Map<?,?> source;
    private final Set<String> sections=new HashSet<>();
    private final Map<String,Object> identity=new LinkedHashMap<>(),build=new LinkedHashMap<>();

    private LegacyReportBindingR35(Map<?,?> source, String snapshot) throws IOException {
        this.source=source;
        check(snapshot.equals(source.get("snapshotSha256")) && snapshot.matches("[0-9a-f]{64}"),"SNAPSHOT");
        check(BuildConfig.SOURCE_COMMIT_R26.equals(source.get("sourceCommit")),"COMMIT");
        for(String key:Arrays.asList("apkSha256","sourceTreeSha256","generatedRuleSha256"))
            check(source.get(key) instanceof String && ((String)source.get(key)).matches("[0-9a-f]{64}"),"SOURCE");
        identity.put("repoCommit",source.get("sourceCommit"));
        identity.put("generatedHash",source.get("generatedRuleSha256"));
        identity.put("apkHash",source.get("apkSha256"));
        identity.put("snapshotHash",snapshot);
        build.put("checkout",source.get("sourceCommit"));
        build.put("tree",source.get("sourceTreeSha256"));
        build.put("generated",source.get("generatedRuleSha256"));
        build.put("apk",source.get("apkSha256"));
        build.put("signature",source.get("signingCertificateSha256"));
        build.put("applicationId",BuildConfig.APPLICATION_ID);
        build.put("versionCode",(long)BuildConfig.VERSION_CODE);
    }

    static String read(File directory, String snapshot, Map<?,?> source, ReportNativeCP4.Control control)
            throws Exception {
        LegacyReportBindingR35 binding=new LegacyReportBindingR35(source,snapshot);
        File original=ReportArchiveVerifierCP12.inside(directory,MEMBER);
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try (InputStream file=new FileInputStream(original);
             InputStream input=new DigestInputStream(file,digest) {
                 @Override public int read(byte[] data,int off,int len)throws IOException{
                     if(Thread.currentThread().isInterrupted()||!control.shouldContinue())
                         throw new InterruptedIOException("REPORT_CANCELLED");
                     int n=super.read(data,off,len);
                     if(n>0)control.onHashedBytes(n);
                     return n;
                 }
             };
             JsonReader reader=new JsonReader(new InputStreamReader(input,
                     StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)))) {
            binding.document(reader);
            check(reader.peek()==JsonToken.END_DOCUMENT,"TRAILING_DATA");
        } catch (IllegalStateException | IllegalArgumentException invalid) {
            throw new IOException("REPORT_SEMANTIC_R26_FORMAT",invalid);
        }
        return ReportArchiveCP4.hex(digest.digest());
    }

    private static void check(boolean ok,String detail) throws IOException {
        if(!ok)throw new IOException("REPORT_SEMANTIC_R26_"+detail);
    }
    private static String key(JsonReader reader,Set<String> seen)throws IOException{
        String name=reader.nextName();
        check(seen.size()<512 && seen.add(name),"DUPLICATE_FIELD");
        return name;
    }
    private static String text(JsonReader reader)throws IOException{
        check(reader.peek()==JsonToken.STRING,"TEXT");
        return reader.nextString();
    }
    private static long number(JsonReader reader)throws IOException{
        check(reader.peek()==JsonToken.NUMBER,"NUMBER");
        return Long.parseLong(reader.nextString());
    }
    private void document(JsonReader reader)throws IOException {
        Set<String> names=new HashSet<>();
        long expected=-1,exported=-1;
        reader.beginObject();
        while(reader.hasNext()){
            String name=key(reader,names);
            switch(name){
                case "schema":check("R26_REPORT_2".equals(text(reader)),"SCHEMA");break;
                case "metricRegistrySha256":check(ReportMetricContractR26.REGISTRY_SHA256.equals(text(reader)),"REGISTRY");break;
                case "sourceCommit":check(text(reader).equals(source.get("sourceCommit")),"COMMIT");break;
                case "snapshotHash":check(text(reader).equals(source.get("snapshotSha256")),"SNAPSHOT");break;
                case "apkHash":check(text(reader).equals(source.get("apkSha256")),"APK");break;
                case "expectedSections":expected=number(reader);break;
                case "exportedSections":exported=number(reader);break;
                case "sections":
                    reader.beginArray();
                    while(reader.hasNext())section(reader);
                    reader.endArray();break;
                default:reader.skipValue();
            }
        }
        reader.endObject();
        check(names.containsAll(Arrays.asList("schema","metricRegistrySha256","sourceCommit",
                "snapshotHash","apkHash","sections")),"REQUIRED_FIELDS");
        check(expected==exported && expected==sections.size() && sections.containsAll(R27)
                && expected==ReportMetricContractR26.sections()+R27.size()+(sections.contains(GAPS)?1:0),"SECTIONS");
    }

    private void section(JsonReader reader)throws IOException {
        String id=null;
        Set<String> names=new HashSet<>();
        Map<String,Object> observed=new HashMap<>();
        List<String> required=new ArrayList<>();
        Set<String> observedNames=new HashSet<>();
        reader.beginObject();
        while(reader.hasNext()){
            String name=key(reader,names);
            switch(name){
                case "sectionId":id=text(reader);break;
                case "sourceCommit":check(text(reader).equals(source.get("sourceCommit")),"SECTION_COMMIT");break;
                case "sourceSnapshotId":check(text(reader).equals(source.get("snapshotSha256")),"SECTION_SNAPSHOT");break;
                case "apkHash":check(text(reader).equals(source.get("apkSha256")),"SECTION_APK");break;
                case "requiredMetrics":
                    reader.beginArray();
                    while(reader.hasNext()){
                        check(required.size()<512,"METRIC_COUNT");
                        required.add(text(reader));
                    }
                    reader.endArray();break;
                case "metricResults":
                    if(reader.peek()==JsonToken.BEGIN_OBJECT)metrics(reader,observed,observedNames);
                    else reader.skipValue();
                    break;
                default:reader.skipValue();
            }
        }
        reader.endObject();
        check(names.containsAll(Arrays.asList("sourceCommit","sourceSnapshotId","apkHash")),"SECTION_FIELDS");
        check(id!=null && sections.add(id),"SECTION_ID");
        if(!R27.contains(id)&&!GAPS.equals(id)){
            List<String> contract=ReportMetricContractR26.metrics(id);
            check(required.equals(contract) && observedNames.equals(new HashSet<>(contract)),"METRIC_SET");
        }
        if("IDENTITY".equals(id)){
            match(identity,observed);
            check(observed.get("exportedAt") instanceof Long && (long)observed.get("exportedAt")>0,"EXPORT_TIME");
        }
        if("BUILD_IDENTITY".equals(id))match(build,observed);
    }
    private static void match(Map<String,Object> required,Map<String,Object> found)throws IOException{
        for(var item:required.entrySet())
            check(found.containsKey(item.getKey()) && Objects.equals(item.getValue(),found.get(item.getKey())),"METRIC_"+item.getKey());
    }
    private void metrics(JsonReader reader,Map<String,Object> found,Set<String> names)throws IOException{
        reader.beginObject();
        while(reader.hasNext()){
            String metric=key(reader,names);
            if(!identity.containsKey(metric)&&!build.containsKey(metric)&&!"exportedAt".equals(metric)){
                reader.skipValue();continue;
            }
            Object value=null;
            String status=null;
            Set<String> fields=new HashSet<>();
            reader.beginObject();
            while(reader.hasNext()){
                String field=key(reader,fields);
                if("status".equals(field))status=text(reader);
                else if("value".equals(field)){
                    if(reader.peek()==JsonToken.NULL)reader.nextNull();
                    else if("versionCode".equals(metric)||"exportedAt".equals(metric))value=number(reader);
                    else value=text(reader);
                } else reader.skipValue();
            }
            reader.endObject();
            check(fields.contains("value") && (value==null?"INSUFFICIENT":"OBSERVED").equals(status),"METRIC_STATUS");
            found.put(metric,value);
        }
        reader.endObject();
    }
}
