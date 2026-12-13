package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.TeacherLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;

/** Private projection of one report SELECT. Cell keys include a colon so
 * original state bytes never enter facts or public rowsets. No VM access. */
final class TeacherReportR24 {
    private TeacherReportR24(){}
    static final String ORIGINAL="evidence:teacherSource",LATEST="evidence:teacherLatest",
            UPDATE_ROW="evidence:teacherUpdate";

    private static String packed(String... columns) {
        StringJoiner sql=new StringJoiner("||char(31)||");
        for(String column:columns)sql.add(column);
        return sql.toString();
    }
    static void register(ReportSnapshotR30.Query q) {
        String original="NULL",latest="NULL",step="NULL",read="NULL";
        if(q.has(SOURCE,"id","asset","teacher","state_hash","role","abi","trained","state_at","domain",
                "targets","program","weights","created") && q.has(BIND,"abi","source","consumer","proof","created")) {
            original="(SELECT "+packed("s.id","s.asset","s.teacher","s.state_hash","s.role","s.abi","s.trained",
                    "s.state_at","s.domain","s.targets","s.program","s.weights","s.created","b.consumer","b.proof",
                    "b.created")+" FROM "+SOURCE+" s JOIN "+BIND+" b ON b.source=s.id WHERE b.abi='"+ABI+
                    "' AND length(CAST(s.program AS BLOB))<=16384 AND length(CAST(s.weights AS BLOB))<=16384 LIMIT 1)";
            if(q.has("r26_checkpoint_receipt","checkpoint_hash","through_sample","policy_hash","snapshot_hash",
                    "scope","parent_hash","state_hash") && q.has(UPDATE,"seq","source","abi","campaign","policy",
                    "snapshot","member","at_index","target","checkpoint","teacher_input","teacher_actions","projection",
                    "before_model","after_model","payload","id","created")) {
                String from=" FROM "+UPDATE+" u JOIN "+BIND+" b ON b.abi=u.abi AND b.source=u.source "+
                        "JOIN r26_checkpoint_receipt r ON r.checkpoint_hash=u.checkpoint AND r.policy_hash=u.policy "+
                        "AND r.snapshot_hash=u.campaign AND r.through_sample=u.at_index+1 AND r.scope='EXPOSED_HISTORY' ";
                String where=" WHERE u.abi='"+ABI+"' AND length(CAST(u.payload AS BLOB))<=49152 "+
                        "AND length(CAST(u.member AS BLOB))<=2048 ORDER BY u.seq DESC LIMIT 1)";
                latest="(SELECT u.id"+from+where;
                String update=packed("u.id","u.source","u.campaign","u.snapshot","u.policy","u.member","u.at_index",
                        "u.target","u.checkpoint","u.teacher_input","u.teacher_actions","u.projection","u.before_model",
                        "u.after_model","u.payload","u.created","r.state_hash");
                step="(SELECT "+update+from+where;
                if(q.has(USE,"id","target","checkpoint","model","consumer","payload","proof","created")) {
                    read="(SELECT "+packed(update,"c.target","c.consumer","c.payload","c.proof","c.created")+
                            from+"JOIN "+USE+" c ON c.id=u.id AND c.checkpoint=u.checkpoint AND c.model=u.after_model "+
                            "JOIN r26_checkpoint_receipt f ON f.checkpoint_hash=c.consumer AND f.parent_hash=r.checkpoint_hash "+
                            "AND f.snapshot_hash=r.snapshot_hash AND f.policy_hash=r.policy_hash AND f.scope=r.scope "+
                            "AND f.through_sample>r.through_sample AND length(CAST(c.payload AS BLOB))<=24576"+where;
                }
            }
        }
        // Prefer a complete checkpoint and dependent use. Expose the
        // newest sealed id independently when it still awaits a reader.
        int reserved=original.equals("NULL")?0:q.inlineBudget.take("teacherProof",96*1024);
        q.add(ORIGINAL,reserved<8192?"NULL":bounded(original,8192),false);
        q.add(LATEST,reserved<8256?"NULL":bounded(latest,64),false);
        q.add(UPDATE_ROW,reserved<=8256?"NULL":bounded("COALESCE("+read+","+step+")",reserved-8256),false);
    }

    static String bounded(String text,int limit) {
        return "(SELECT CASE WHEN length(CAST(v AS BLOB))<="+limit+" THEN v ELSE 'OVERSIZE' END FROM (SELECT "+text+" AS v))";
    }
    private static void need(boolean valid,String code) {
        if(!valid)throw new IllegalArgumentException("F23_REPORT_"+code);
    }

    private static Source original(String value) {
        String[] a=value.split("\u001f",-1);
        need(a.length==16,"SOURCE_SIZE");
        Map<String,String> binding=new TreeMap<>();
        binding.put("asset",a[1]);
        binding.put("teacher",a[2]);
        binding.put("state",a[3]);
        binding.put("scope",a[4]);
        binding.put("abi",a[5]);
        Source s=new Source(binding,a[10],a[11],a[6],Long.parseLong(a[7]));
        need(s.id.equals(a[0]) && s.consumer.equals(a[13]) && s.proof().equals(a[14]) &&
                DOMAIN.equals(a[8]) && "1023".equals(a[9]) && Long.parseLong(a[12])>0 && Long.parseLong(a[15])>0,
                "BINDING");
        return s;
    }

    private static List<?> ten(Object value) {
        need(value instanceof List && ((List<?>)value).size()==10,"POSITIONS");
        return (List<?>)value;
    }

    private static double finite(Object value) {
        double d=JsonR27.num(value);
        need(Double.isFinite(d),"NONFINITE");
        return d;
    }
    private static void checkProbs(Object value) {
        for(Object row:ten(value)) {
            double sum=0;
            for(Object v:ten(row)) {
                double d=finite(v);
                need(d>=0 && d<=1,"RANGE");
                sum+=d;
            }
            need(Math.abs(sum-1)<1e-5,"ROW_MASS");
        }
    }

    static Map<String,Object> describe(Map<String,Object> values) {
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","EXPOSED_HISTORY");
        out.put("abi",ABI);
        out.put("bound",null);
        out.put("distilled",null);
        out.put("restoredInference",null);
        out.put("independentPerformance",null);
        out.put("officialSettlement",null);
        out.put("reason","MISSING_ORIGINAL_OR_PROCESS_PROOF_FOR_CURRENT_ABI");
        if(values.get(ORIGINAL)==null)return out;
        try {
            Source source=original((String)values.get(ORIGINAL));
            out.put("bound",true);
            out.put("source",source.id);
            out.put("binding",source.binding);
            out.put("trainingThrough",source.trained);
            out.put("effectiveAt",source.at);
            out.put("support",DOMAIN);
            out.put("targetMask",1023);
            out.put("latestSealed",values.get(LATEST));
            out.put("reason","NO_RETAINED_ORIGINAL_TEACHER_STEP_WITH_CHECKPOINT");
            if(values.get(UPDATE_ROW)==null)return out;
            inspect(out,source,(String)values.get(UPDATE_ROW));
        }catch(RuntimeException blocked) {
            String cause=blocked.getMessage();
            out.put("reason",cause!=null && cause.matches("(F23_REPORT|R24_TEACHER)_[A-Z0-9_]{1,80}")?
                    cause:"F23_REPORT_INVALID_WITNESS");
        }
        return out;
    }

    private static void inspect(Map<String,Object> out,Source s,String frame) {
        String[] a=frame.split("\u001f",-1);
        need(a.length==17 || a.length==22,"UPDATE_FIELDS");
        int index=Integer.parseInt(a[6]);
        long target=Long.parseLong(a[7]);
        need(s.id.equals(a[1]) && index>=24 && target>0 && a[0].equals(digest("F23_UPDATE_V1",s.id,ABI,
                a[2],a[3],a[4],a[5],index,target,a[8],a[9],a[10],a[11],a[12],a[13],sha256(a[14]))),"UPDATE_PROOF");
        Map<?,?> step=(Map<?,?>)JsonR27.parse(a[14]);
        Map<?,?> audit=(Map<?,?>)step.get("vm");
        need(s.consumer.equals(audit.get("teacherIdentity")) && "ORIGINAL_VM_EXECUTED".equals(audit.get("availability"))
                && s.binding.get("state").equals(audit.get("originalStateDigest")) &&
                s.trained.equals(audit.get("trainedUntil")) && a[9].equals(audit.get("originalVMInputDigest")) &&
                a[10].equals(audit.get("originalVMActionDigest")) && a[11].equals(audit.get("preferenceProjectionDigest"))
                && Boolean.FALSE.equals(audit.get("naturalQualification")),"VM");
        List<?> positions=ten(step.get("positions"));
        List<Object> projected=new ArrayList<>();
        for(int i=0;i<10;i++) {
            Map<?,?> row=(Map<?,?>)positions.get(i);
            need(finite(row.get("position"))==i+1 && finite(row.get("weightDeltaNorm"))>=0 &&
                    finite(row.get("gradientNorm"))>=0,"SGD");
            ten(row.get("gradient"));
            projected.add(row.get("projection"));
        }
        checkProbs(projected);
        need(sha256(PolicyIdentityR26.canonical(projected)).equals(a[11]),"PROJECTION");
        checkProbs(step.get("nextWithNoSGD"));
        checkProbs(step.get("nextWithHardLabelOnly"));
        need(s.binding.get("teacher").equals(step.get("sourceGroup")) &&
                Boolean.FALSE.equals(step.get("independentSupport")),"SAME_SOURCE");
        checkProbs(((Map<?,?>)step.get("beforePrediction")).get("member"));
        need(finite(step.get("teacherWeight"))==.35,"MIXTURE");
        out.put("distilled",true);
        out.put("sourceGroup",step.get("sourceGroup"));
        out.put("independentSupport",false);
        out.put("update",a[0]);
        out.put("campaign",a[2]);
        out.put("snapshot",a[3]);
        out.put("policy",a[4]);
        out.put("memberHash",sha256(a[5]));
        out.put("atIndex",index);
        out.put("target",target);
        out.put("checkpoint",a[8]);
        out.put("beforeModel",a[12]);
        out.put("afterModel",a[13]);
        out.put("updatedAt",Long.parseLong(a[15]));
        out.put("measurement",step);
        out.put("reason","NO_RETAINED_DEPENDENT_INFERENCE_WITH_CHECKPOINT");
        if(a.length==17)return;
        long next=Long.parseLong(a[17]);
        need(next>target && !a[8].equals(a[18]) &&
                a[20].equals(digest("F23_NEXT_V1",a[0],next,a[8],a[13],a[18],sha256(a[19]))),"NEXT_PROOF");
        Map<?,?> inference=(Map<?,?>)JsonR27.parse(a[19]);
        need(a[16].equals(inference.get("restoredState")) &&
                finite(inference.get("historyThrough"))==target && finite(inference.get("target"))==next &&
                finite(inference.get("inputAvailable"))<finite(inference.get("cutoff")),"CUTOFF");
        checkProbs(inference.get("member"));
        checkProbs(inference.get("afterCalibration"));
        checkProbs(inference.get("pooled"));
        List<?> actual=ten(inference.get("member")),control=ten(step.get("nextWithNoSGD"));
        List<?> delta=ten(inference.get("maxAbsDeltaWithoutUpdateByPosition"));
        List<?> label=ten(step.get("nextWithHardLabelOnly"));
        List<?> withoutTeacher=ten(inference.get("maxAbsDeltaWithoutTeacherByPosition"));
        Map<Object,Object> original=new LinkedHashMap<>(inference);
        Object hash=original.remove("frozenPredictionSha256");
        original.remove("targetLabelHash");
        for(String field:Arrays.asList("memberMarginalLogLoss","frozenMarginalLogLoss","hardLabelMarginalLogLoss"))
            for(Object loss:ten(original.remove(field)))need(finite(loss)>=0,"NEXT_LOSS");
        need(sha256(JsonR27.write(original)).equals(hash),"PRE_LABEL");
        int changed=0,teacherEffect=0;
        for(int i=0;i<10;i++) {
            double d=0;
            for(int j=0;j<10;j++)d=Math.max(d,Math.abs(finite(ten(actual.get(i)).get(j))-
                    finite(ten(control.get(i)).get(j))));
            need(Math.abs(d-finite(delta.get(i)))<=1e-12,"NO_UPDATE_CONTROL");
            if(d>0)changed++;
            double h=0;
            for(int j=0;j<10;j++)h=Math.max(h,Math.abs(finite(ten(actual.get(i)).get(j))-
                    finite(ten(label.get(i)).get(j))));
            need(Math.abs(h-finite(withoutTeacher.get(i)))<=1e-12,"HARD_LABEL_CONTROL");
            if(h>0)teacherEffect++;
        }
        out.put("nextMeasurement",inference);
        out.put("positionsChangedAfterUpdate",changed);
        out.put("positionsChangedByTeacher",teacherEffect);
        out.put("nextCheckpoint",a[18]);
        out.put("nextCommittedAt",Long.parseLong(a[21]));
        out.put("restoredInference",true);
        out.put("reason",null);
    }
}
