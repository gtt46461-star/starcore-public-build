package com.ethk3.novaonepro;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import java.util.function.Consumer;
import static com.ethk3.novaonepro.LiveResearchDiagnosisOrchestrator.*;

/** Resolve C15 from the same immutable bundle as the stage chapters. The
 * dependency cut is an order for retesting, never a causal diagnosis. */
final class FindingTraceR35 {
    private final DiagnosisBundle bundle;
    private final EnumMap<Stage,Finding> findings=new EnumMap<>(Stage.class);
    private final EnumMap<Stage,EnumSet<Stage>> parents=new EnumMap<>(Stage.class);
    private final EnumMap<Stage,EnumSet<Stage>> roots=new EnumMap<>(Stage.class);
    private final List<String> gaps=new ArrayList<>();

    // RSEC, primary F batch, preserved W wave and card from Rev34 checks.csv.
    private static String route(Stage s){
        switch(s){
            case DATA:return "RSEC-048 F03 W03 A07";
            case RUNTIME:return "RSEC-052 F03 W04 A13";
            case LEDGER:return "RSEC-053 F04 W03 A10";
            case NUMBER_SURFACE:return "RSEC-054 F05 W07 A22";
            case CROSS_POSITION:return "RSEC-055 F05 W07 A22";
            case K3_FUNNEL:return "RSEC-056 F04 W09 A28";
            case ACTION_SPACE:return "RSEC-057 F04 W09 A28";
            case RANKER:return "RSEC-058 F06 W09 A28";
            case CALIBRATION:return "RSEC-059 F06 W09 A26";
            case FREQUENCY:return "RSEC-060 F08 W09 A28";
            case FAILURE_TREE:return "RSEC-061 F07 W01 A03";
            case ABLATION:return "RSEC-067 F07 W07 A21";
            case CODE_OWNER:return "RSEC-070 F03 W01 A03";
            case IMPROVEMENT:return "RSEC-072 F07 W09 A27";
            default:throw new IllegalArgumentException("R35_FINDING_UNMAPPED_STAGE");
        }
    }
    FindingTraceR35(DiagnosisBundle bundle){
        this.bundle=bundle;
        Set<String> ids=new HashSet<>();
        for(Finding f:bundle.findings){
            StageArtifact a=bundle.stage(f.stage);
            if(findings.put(f.stage,f)!=null||!ids.add(f.id))gaps.add(f.id+"/DUPLICATE");
            if(a==null||!a.owner.equals(f.owner)||a.status!=f.status)gaps.add(f.id+"/STAGE_MISMATCH");
            parents.put(f.stage,EnumSet.noneOf(Stage.class));
        }
        if(bundle.validation==null||!bundle.validation.valid)gaps.add("BUNDLE_INVALID");
        if(findings.size()!=Stage.values().length)gaps.add("FINDING_SET_INCOMPLETE");
        for(DependencyEdge e:bundle.edges){
            if(e.kind!=EdgeKind.REQUIRES&&e.kind!=EdgeKind.BLOCKS)continue;
            Finding from=bundle.finding(e.fromFinding),to=bundle.finding(e.toFinding);
            if(from==null||to==null){gaps.add(e.checksum+"/UNKNOWN_EDGE");continue;}
            if(from.status==Status.FAIL||from.status==Status.READ_ERROR
                    ||(e.kind==EdgeKind.BLOCKS&&from.status==Status.NOT_PROVEN))
                parents.get(to.stage).add(from.stage);
        }
    }
    private EnumSet<Stage> first(Stage s,EnumSet<Stage> visiting){
        EnumSet<Stage> prior=roots.get(s);
        if(prior!=null)return prior;
        if(!visiting.add(s)){gaps.add(s+"/CYCLE");return EnumSet.noneOf(Stage.class);}
        EnumSet<Stage> result=EnumSet.noneOf(Stage.class);
        for(Stage upstream:parents.get(s))result.addAll(first(upstream,visiting));
        visiting.remove(s);
        if(result.isEmpty())result.add(s);
        roots.put(s,result);
        return result;
    }
    private static boolean review(Status status){
        return status==Status.FAIL||status==Status.READ_ERROR||status==Status.NOT_PROVEN
                ||status==Status.WARN||status==Status.RETEST_REQUIRED;
    }
    private static Object original(ReportTextCP12.Context report,String text){
        if(report==null||!text.contains(ReportTextCP12.REF_BEGIN))return text;
        // A reference may be embedded in a larger string. Resolve and hash its
        // complete bytes rather than emitting an escaped, unusable file token.
        return Map.of("resolvedSha256",ReportTextCP12.sha256(report,text));
    }
    private Map<String,Object> proof(ReportTextCP12.Context report,Evidence e){
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("id",e.id);m.put("grade",e.grade.name());m.put("source",e.source);
        m.put("observation",original(report,e.observation));
        m.put("counterEvidence",original(report,e.counterEvidence));
        m.put("samples",e.sampleSize);m.put("read",e.readSuccessful);m.put("sha256",e.checksum);
        // Preserve the exact interval endpoints for independent receipt replay.
        m.put("lower",Double.toHexString(e.lowerBound));m.put("upper",Double.toHexString(e.upperBound));
        return m;
    }
    Status append(ReportTextCP12.Context report,Consumer<String> output){
        Map<Stage,List<String>> grouped=new EnumMap<>(Stage.class);
        Set<String> seen=new HashSet<>();
        output.accept("首错复核顺序按依赖和阻塞关系归并。解释关系不计为阻塞，原始结论逐条保留。\n");
        for(Finding f:bundle.findings){
            if(report!=null)report.checkpoint();
            StageArtifact a=bundle.stage(f.stage);
            List<String> firstIds=new ArrayList<>();
            if(review(f.status)){
                for(Stage s:first(f.stage,EnumSet.noneOf(Stage.class))){
                    firstIds.add(findings.get(s).id);
                    grouped.computeIfAbsent(s,k->new ArrayList<>()).add(f.id);
                }
            }
            List<Map<String,Object>> sources=new ArrayList<>();
            List<String> actual=new ArrayList<>();
            if(a!=null)for(Evidence e:a.evidence){
                if(!seen.add(e.id))gaps.add(f.id+"/DUPLICATE_EVIDENCE");
                actual.add(e.id);
                sources.add(proof(report,e));
            }
            if(!f.evidenceIds.equals(actual))gaps.add(f.id+"/FOREIGN_EVIDENCE");
            if(actual.isEmpty())gaps.add(f.id+"/NO_EVIDENCE");
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("finding",f.id);m.put("findingHash",f.checksum);m.put("route",route(f.stage));
            m.put("status",f.status.name());m.put("stage",f.stage.name());m.put("owner",f.owner);
            m.put("location",f.codeLocation);m.put("first",firstIds);m.put("proof",sources);
            if(a!=null){
                m.put("stageHash",a.checksum);m.put("source",a.source);
                String content=report==null||!a.detail.contains(ReportTextCP12.REF_BEGIN)
                        ?V51ChecksumEngine.sha256(a.detail):ReportTextCP12.sha256(report,a.detail);
                m.put("detailSha256",content);
                m.put("collectedAt",a.collectedAt);m.put("readError",a.readError);
            }
            output.accept("R35_FINDING "+JsonR27.write(m)+"\n");
        }
        // A missing or ambiguous reference must not produce a trusted repair grouping.
        if(gaps.isEmpty())for(Map.Entry<Stage,List<String>> entry:grouped.entrySet()){
            Finding f=findings.get(entry.getKey());
            output.accept("R35_FIRST "+JsonR27.write(Map.of("finding",f.id,"route",route(f.stage),
                    "review",entry.getValue(),"validation",f.validation,"rollback",f.rollback))+"\n");
        }
        output.accept("R35_SCOPE "+JsonR27.write(Map.of("target",bundle.targetIssue,"createdAt",bundle.createdAt,
                "diagnosisHash",bundle.diagnosisHash,"gaps",gaps))+"\n");
        return gaps.isEmpty()?bundle.overallStatus:Status.READ_ERROR;
    }
}
