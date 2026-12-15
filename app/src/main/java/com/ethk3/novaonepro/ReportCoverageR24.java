package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.CheckMetricCrosswalkR31;
import java.io.File;
import java.io.IOException;
import java.io.Writer;
import java.util.*;
import org.json.JSONObject;

/** Derive the public source manifest from this job's actual catalog pages.
 * The original request checkpoint is immutable, even across crash recovery. */
final class ReportCoverageR24 {
    static final String SOURCE="source-manifest.json";
    static final String ORIGINAL="source-input-r24.json";
    static final String SEALED="source-result-r24.json";
    // The two fixed source documents carry the retention counters for every
    // owner plus the pinned writer evidence. They are not 64 KiB job journals.
    // Leave room for the measured 96-check closure without modifying the input.
    static final int INPUT_BYTES=192*1024;
    static final int RESULT_BYTES=INPUT_BYTES+4096;
    static int limit(File file)throws IOException{
        switch(file.getName()){
            case SOURCE:return INPUT_BYTES;
            case SEALED:return RESULT_BYTES;
            default:throw new IOException("REPORT_SOURCE_MEMBER");
        }
    }
    static String readSource(File file)throws IOException{
        return ReportJobJournalCP12.readAtomic(file,limit(file));
    }
    private final Set<String> remaining=new HashSet<>();
    private final int total;
    private int executed,readErrors,cancelled;

    ReportCoverageR24() {
        for (CheckMetricCrosswalkR31.Check c:CheckMetricCrosswalkR31.checks())
            if (!remaining.add(c.id)) throw new IllegalStateException("REPORT_COVERAGE_DUPLICATE_CONTRACT");
        total=remaining.size();
    }
    void observe(JSONObject row) throws Exception {
        if (!"check_result".equals(row.optString("kind"))) return;
        String id=row.getString("id");
        if (!remaining.remove(id)) throw new IOException("REPORT_COVERAGE_DUPLICATE_OR_FOREIGN");
        switch(row.getString("execution_state")) {
            case "EXECUTED":executed++;break;
            case "READ_ERROR":readErrors++;break;
            case "CANCELLED":cancelled++;break;
            default:throw new IOException("REPORT_COVERAGE_EXECUTION");
        }
    }

    private static String summary(int total,int done,int errors,int cancelled) {
        return "同一快照已执行 "+done+"/"+total+" 项，读取错误 "+errors+" 项，取消 "+cancelled
                +" 项。执行计数不代表业务通过，未附内容见 omittedPayloads。";
    }

    JSONObject seal(JSONObject fixed,String job,String snapshot,String originalHash) throws Exception {
        if (total!=96||!remaining.isEmpty()||total!=executed+readErrors+cancelled)
            throw new IOException("REPORT_COVERAGE_INCOMPLETE");
        if (!job.matches("[a-f0-9]{64}")||!snapshot.matches("[a-f0-9]{64}")
                ||!originalHash.matches("[a-f0-9]{64}")||!snapshot.equals(fixed.getString("snapshotSha256")))
            throw new IOException("REPORT_COVERAGE_IDENTITY");
        JSONObject result=new JSONObject(fixed.toString());
        result.put("coverage",summary(total,executed,readErrors,cancelled));
        result.put("coverageR24",new JSONObject().put("jobId",job).put("snapshotSha256",snapshot)
                .put("registered",total).put("executed",executed).put("readErrors",readErrors)
                .put("cancelled",cancelled).put("inputMember",ORIGINAL).put("inputSha256",originalHash));
        return result;
    }

    void append(File directory,String job,String snapshot,Writer members,ReportNativeCP4.Control control)throws Exception {
        File input=ReportArchiveVerifierCP12.inside(directory,SOURCE);
        String hash=ReportArchiveCP4.hash(input,control);
        JSONObject closure=new JSONObject(ReportJobJournalCP12.readAtomic(new File(directory,"inputs-complete.json"),4096));
        if (!hash.equals(closure.getString("sourceSha256"))||!snapshot.equals(closure.getString("snapshotSha256")))
            throw new IOException("REPORT_COVERAGE_SOURCE_CHANGED");
        JSONObject original=new JSONObject(readSource(input));
        File report=ReportArchiveVerifierCP12.inside(directory,SEALED);
        ReportJobJournalCP12.writeSourceAtomic(report,seal(original,job,snapshot,hash).toString());
        ReportMemberPlanCP12.append(members,SOURCE,SEALED,ReportArchiveCP4.hash(report,control),report.length());
    }

    // The semantic receipt re-opens the catalog independently of the human-readable export.
    static void verify(Map<?,?> source,Map<String,Object> assessment,String job,String snapshot)throws IOException {
        Object raw=source.get("coverageR24"),states=assessment.get("execution");
        if (!(raw instanceof Map) || !(states instanceof Map)) throw new IOException("REPORT_COVERAGE_REQUIRED");
        Map<?,?> counts=(Map<?,?>)raw,observed=(Map<?,?>)states;
        int done=count(observed,"EXECUTED"),errors=count(observed,"READ_ERROR"),stop=count(observed,"CANCELLED");
        int all=count(assessment,"registeredCheckDenominator");
        if (all!=96||done+errors+stop!=all||!job.equals(counts.get("jobId"))||!snapshot.equals(counts.get("snapshotSha256"))
                ||!snapshot.equals(source.get("snapshotSha256"))||!ORIGINAL.equals(counts.get("inputMember"))
                ||!String.valueOf(counts.get("inputSha256")).matches("[0-9a-f]{64}")
                ||!counts.keySet().containsAll(Arrays.asList("executed","readErrors","cancelled","registered"))
                ||count(counts,"registered")!=all||count(counts,"executed")!=done||count(counts,"readErrors")!=errors
                ||count(counts,"cancelled")!=stop||!summary(all,done,errors,stop).equals(source.get("coverage")))
            throw new IOException("REPORT_COVERAGE_MISMATCH");
    }
    private static int count(Map<?,?> m,String key)throws IOException {
        if(!m.containsKey(key))return 0;
        Object n=m.get(key);
        if(!(n instanceof Number)||!n.toString().matches("0|[1-9][0-9]?"))
            throw new IOException("REPORT_COVERAGE_COUNT");
        return ((Number)n).intValue();
    }
}
