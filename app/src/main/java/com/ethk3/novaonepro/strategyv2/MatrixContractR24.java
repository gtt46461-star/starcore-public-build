package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1.labels;

/** Shared producer, storage and consumer contract for the typed R930 namespace.
 * Fixed axes have exactly one order. A different order must be migrated before
 * use, never interpreted as the array index of a position. Dynamic axes are
 * matched against the original program, component, task or model identifiers. */
final class MatrixContractR24 {
    static final String VERSION="R344_R24_TYPED_AXES_2";
    static final List<String> CONFIDENCE=Arrays.asList("LOW_PREDRAW_CONFIDENCE",
            "MEDIUM_PREDRAW_CONFIDENCE","HIGH_PREDRAW_CONFIDENCE");
    static final List<Double> CUTS=Collections.unmodifiableList(Arrays.asList(0.0,.30,.45,1.0));
    private static final double TOL=1e-9;

    static String unit(String kind){
        switch(kind){
            case "NUMBER_POSITION_COMPATIBILITY":return "LAPLACE_PROBABILITY";
            case "CROSS_POSITION_FLOW":return "EXCESS_SAME_CLASS_RATE_OVER_0.10";
            case "STUDENT_ERROR":return "RATE_AND_HALF_BRIER";
            case "FEEDBACK":case "RESIDUAL_MECHANISM":return "PER_CONDITION_RATE_OR_RESIDUAL";
            case "EVIDENCE_TEACHER":return "MEAN_CLASS_PROBABILITY";
            case "FORWARD_REASONING":case "CONTRADICTION":return "CONTRACT_INDICATOR_AND_PREMISE_RATES";
            case "REVERSE_REASONING":return "CONDITIONAL_LAPLACE_PROBABILITY";
            case "COUNTERFACTUAL":case "COUNTER_EVIDENCE":return "SIGNED_PAIRED_LOSS_GAIN_BY_BLOCK";
            case "TEACHER_DIVERSITY":return "MEAN_JENSEN_SHANNON_NATS";
            case "TEMPORAL_PRECEDENCE":return "MEASURED_TIME_DIFFERENCE_MS";
            case "INVARIANCE":return "MATCH_RATE_AND_ABSOLUTE_PROBABILITY_ERROR";
            case "CAUSAL_SUPPORT":return "RESEARCH_INDICATORS_AND_COMPLETE_BLOCKS";
            case "ACTION_UTILITY":return "RATES_AND_HIT_MINUS_0.30_RESEARCH_UNITS";
            case "ALGORITHM_COMPLEMENTARITY":return "ONE_MINUS_COMMON_MISS_RATE";
            case "EVOLUTION_CREDIT":return "SIGNED_PAIRED_CHILD_GAIN";
            case "RESOURCE_EFFICIENCY":return "CPU_MS_QUANTA_BYTES_QUEUE_MS";
            default:throw invalid("UNKNOWN_KIND");
        }
    }
    static String basis(String kind){
        switch(kind){
            case "CAUSAL_SUPPORT":return "COMPONENT_EVIDENCE_AND_EVALUATED_ISSUES";
            case "COUNTERFACTUAL":case "COUNTER_EVIDENCE":return "ISSUES_IN_ORIGINAL_BLOCK";
            case "EVOLUTION_CREDIT":return "PAIRED_CHILD_EVALUATIONS";
            case "RESOURCE_EFFICIENCY":return "MEASURED_TASK_QUANTA";
            case "TEMPORAL_PRECEDENCE":return "MODEL_FREEZE";
            case "FORWARD_REASONING":case "CONTRADICTION":return "PROGRAM_AND_ELIGIBLE_PREMISES";
            default:return "ELIGIBLE_ISSUES";
        }
    }
    static IllegalArgumentException invalid(String name){return new IllegalArgumentException("MATRIX_CONTRACT_"+name);}
    static void check(boolean ok,String reason){if(!ok)throw invalid(reason);}
    static void equal(Object expected,Object actual,String name){check(Objects.equals(expected,actual),name);}
    static long number(Object x){
        check(x instanceof Long||x instanceof Integer,"INTEGER");
        return ((Number)x).longValue();
    }
    static double real(Object x){
        check(x instanceof Number&&Double.isFinite(((Number)x).doubleValue()),"NUMBER");
        return ((Number)x).doubleValue();
    }
    static String hash(Object x){
        check(x instanceof String&&ResearchDutyR24.hex((String)x),"HASH");
        return (String)x;
    }
    static Map<?,?> map(Object x){check(x instanceof Map,"OBJECT");return (Map<?,?>)x;}
    static List<?> list(Object x){check(x instanceof List,"ARRAY");return (List<?>)x;}
    private static List<String> axis(Object x){
        List<?> source=list(x);
        check(!source.isEmpty()&&source.size()<=64,"DIMENSION");
        List<String> out=new ArrayList<>();
        for(Object a:source){
            check(a instanceof String&&!((String)a).isEmpty()&&((String)a).length()<=1024&&!out.contains(a),"AXIS");
            out.add((String)a);
        }
        return out;
    }
    final String kind,dataset,policy,role;
    final List<String> rows,cols;
    final Map<?,?> details;
    final long revision,through;
    final long[][] counts;
    final double[][] values;
    final int h,w,total;
    final long calendar;

    static MatrixContractR24 original(String kind,String payload,String expected){
        check(payload!=null&&payload.length()<=262144&&StatsR27.sha256(payload).equals(expected),"DIGEST");
        Map<?,?> m=map(JsonR27.parse(payload));
        equal(payload,JsonR27.write(m),"CANONICAL");
        return new MatrixContractR24(kind,m);
    }
    static MatrixContractR24 verify(MatrixTensorR30R1.Tensor t){
        MatrixContractR24 item=original(t.kind,t.payload,t.hash);
        equal(t.policyHash,item.policy,"POLICY");
        equal(t.datasetHash,item.dataset,"DATASET");
        check(t.revision==item.revision&&t.throughOrdinal==item.through&&t.presentCells==item.total,"IDENTITY");
        return item;
    }
    MatrixContractR24(String kind,Map<?,?> data){
        this.kind=kind;
        Map<String,Object> contract=MatrixTensorR30R1.contract(kind);
        for(Map.Entry<String,Object> field:contract.entrySet())equal(field.getValue(),data.get(field.getKey()),"VERSION_OR_CONTRACT");
        equal(MatrixTensorR30R1.VERSION,data.get("schema"),"SCHEMA");
        check(data.get("qualityEffective")==null,"NO_QUALITY_GRANT");
        equal("RESEARCH_ASSOCIATION_NOT_CAUSAL_OR_NATURAL_CERTIFICATE",data.get("qualityScope"),"SCOPE");
        role=kind.equals("TEMPORAL_PRECEDENCE")?"ONLINE_RESEARCH":"SELECT";
        equal(role,data.get("role"),"ROLE");
        dataset=hash(data.get("datasetHash"));policy=hash(data.get("policyHash"));
        through=number(data.get("inputThroughOrdinal"));revision=number(data.get("sourceRevision"));
        String last=String.valueOf(data.get("inputThrough"));
        check(revision>=0&&TargetIssueResolver.isValid(last)&&through==TargetIssueResolver.sequenceOrdinalSU1(last)
                &&TargetIssueResolver.exact(last,String.valueOf(data.get("effectiveAfterIssue"))).valid,"CALENDAR");
        equal(StatsR27.sha256(dataset+"|"+policy+"|"+through+"|"+revision+"|"+role),data.get("inputHash"),"INPUT_HASH");
        rows=axis(data.get("rows"));cols=axis(data.get("columns"));
        h=rows.size();w=cols.size();
        details=map(data.get("details"));
        if("FEEDBACK".equals(kind)||"STUDENT_ERROR".equals(kind)){
            equal("LAST_256_AVAILABLE_AND_PASS_INCLUDING_NON_ACTIONS",details.get("diagnosticPopulationR24"),"ACT_POPULATION");
            Map<?,?> original=map(details.get(ActLedgerR24.KEY));
            ActLedgerR24.require(original,dataset,policy,revision,(String)data.get("sourceCommitR24"),null);
            equal(details.get("position"),original.get("position"),"ACT_POSITION");
            check(number(original.get("throughOrdinal"))==through,"ACT_THROUGH");
        }
        if(details.containsKey("unitR31"))equal(unit(kind),details.get("unitR31"),"UNIT");
        if(details.containsKey("role"))equal(role,details.get("role"),"DETAIL_ROLE");
        if(details.containsKey("formalLabelsRead"))check(number(details.get("formalLabelsRead"))==0,"FORMAL_LEAK");
        values=new double[h][w];counts=new long[h][w];
        List<?> v=list(data.get("values")),n=list(data.get("support")),a=list(data.get("present"));
        check(h==v.size()&&h==n.size()&&h==a.size()&&number(data.get("totalCells"))==h*w,"HEIGHT");
        int found=0;
        for(int i=0;i<h;i++){
            List<?> actual=list(v.get(i)),support=list(n.get(i)),mask=list(a.get(i));
            check(actual.size()==w&&support.size()==w&&mask.size()==w,"WIDTH");
            for(int j=0;j<w;j++){
                long count=counts[i][j]=number(support.get(j));
                check(count>=0&&count<=Integer.MAX_VALUE,"SUPPORT");
                check((count==0)==(actual.get(j)==null)&&Boolean.valueOf(count>0).equals(mask.get(j)),"MASK");
                if(count==0)continue;
                values[i][j]=real(actual.get(j));found++;
            }
        }
        check(found==number(data.get("presentCells")),"PRESENT_COUNT");
        total=found;
        calendar=details.containsKey("calendarIssues")?number(details.get("calendarIssues")):0;
        if(calendar!=0){
            long start=number(details.get("fromOrdinal"));
            check(calendar>=1&&calendar<=5000&&number(details.get("throughOrdinal"))==through
                    &&start<=through&&through-start>=calendar-1,"CALENDAR_SUPPORT");
        }
        if(MatrixResearchR30R1.SOURCE_ONLY_KINDS_R31.contains(kind)
                ||MatrixResearchR30R1.STUDENT_KINDS_R31.contains(kind))basic();
        else if(kind.equals("COUNTERFACTUAL"))component();
        else{
            if(!kind.equals("TEMPORAL_PRECEDENCE")){
                equal(StatsR27.sha256("MATRIX_RESEARCH_SOURCE:"+kind),policy,"SOURCE_POLICY");
                equal(FrozenConfirmationR30.currentSemantics(),details.get("abi"),"ABI");
            }
            other();
        }
    }
    static void near(double x,double expected){
        check(Math.abs(x-expected)<=TOL,"VALUE");
    }
    static void range(double x,double lo,double hi){check(x>=lo&&x<=hi,"RANGE");}
    void dimensions(List<String> r,String... c){
        equal(r,rows,"ROW_AXIS");equal(Arrays.asList(c),cols,"COLUMN_AXIS");
    }
    void uniform(int i,long size){for(long x:counts[i])check(x==size,"SUPPORT_DISAGREEMENT");}
    static void probability(double x){range(x,0,1);}
    private void basic(){
        check(calendar>0&&calendar<=256&&number(details.get("calendarSpanR31"))==calendar
                &&number(details.get("formalRowsRead"))==0,"CALENDAR");
        equal(unit(kind),details.get("unitR31"),"UNIT");
        equal(Arrays.asList(h+"_ROWS",w+"_COLUMNS"),details.get("axesR31"),"DIMENSION_LABEL");
        equal("PER_CELL_SUPPORT_COUNT",details.get("supportScopeR31"),"BASIS");
        equal(false,details.get("mainChainPermissionR31"),"NO_GRANT");
        equal(MatrixRegistryR30.typedConsumers(kind),details.get("consumersR31"),"CONSUMER");
        String estimator;
        if(MatrixResearchR30R1.SOURCE_ONLY_KINDS_R31.contains(kind)){
            equal(StatsR27.sha256("SOURCE_ONLY"),policy,"SOURCE_ONLY");
            equal("OBSERVATIONAL_ASSOCIATION_NOT_INTERVENTION",details.get("semanticsR31"),"SOURCE_SCOPE");
            if(kind.equals("NUMBER_POSITION_COMPATIBILITY")){
                estimator="LAPLACE_STRICT_PAST_NUMBER_POSITION_FREQUENCY";
                equal(labels("number",10),rows,"NUMBERS");
                equal(labels("position",10),cols,"POSITIONS");
                // All positions are drawn without replacement on the same calendar.
                for(int i=0;i<10;i++){
                    uniform(i,calendar);
                    double rowSum=0,colSum=0;
                    for(int j=0;j<10;j++){
                        double v=values[i][j];
                        probability(v);
                        double observed=v*(calendar+10)-1;
                        near(observed,Math.rint(observed));range(observed,-TOL,calendar+TOL);
                        rowSum+=v;colSum+=values[j][i];
                    }
                    near(rowSum,1);near(colSum,1);
                }
            }else{
                estimator="DIRECTED_LAG_SAME_CLASS_EXCESS_OVER_0.10_ASSOCIATION_ONLY";
                equal(labels("targetPosition",10),rows,"TARGET");
                List<String> columns=new ArrayList<>();
                for(int pos=1;pos<=10;pos++)for(int lag:new int[]{1,2,5,10})columns.add("sourcePosition"+pos+"@lag"+lag);
                equal(columns,cols,"SOURCE_LAG");
                for(int j=0;j<w;j++){
                    long support=counts[0][j%4];double sum=0;
                    check(support<=calendar,"LAG_SUPPORT");
                    for(int i=0;i<h;i++){
                        check(support==counts[i][j],"LAG_CALENDAR");
                        if(support>0){
                            double p=values[i][j]+.1;
                            range(p,0,1);near(p*support,Math.rint(p*support));sum+=p;
                        }
                    }
                    if(support>0)near(sum,1);
                }
                // Every target position receives exactly one number from
                // one source position per supported board and lag.
                for(int i=0;i<10;i++)for(int lag=0;lag<4;lag++){
                    if(counts[i][lag]==0)continue;
                    double total=0;
                    for(int source=0;source<10;source++)total+=values[i][4*source+lag]+.1;
                    near(total,1);
                }
            }
        }else{
            equal("STUDENT_DIAGNOSTIC_FROZEN_BEFORE_LABEL",details.get("semanticsR31"),"STUDENT_SCOPE");
            equal("FROZEN_BEFORE_LABEL_FROM_CAUSAL_REPLAY",details.get("conditionScope"),"CONDITION");
            equal(CUTS,details.get("confidenceCutsR24"),"CUTS");
            long pos=number(details.get("position"));check(pos>=0&&pos<=10,"POSITION");
            List<?> means=list(details.get("confidenceBinMeanProbability"));
            List<?> sizes=list(details.get("confidenceCountsR24"));
            check(means.size()==3&&sizes.size()==3,"BINS");
            long available=0;
            for(int bin=0;bin<3;bin++){
                long n=number(sizes.get(bin));
                check(n>=0&&n<=calendar&&(n==0)==(means.get(bin)==null),"BIN_SUPPORT");
                if(n>0){
                    double mean=real(means.get(bin));
                    check(mean>=CUTS.get(bin)-TOL&&(bin==2?mean<=1+TOL:mean<CUTS.get(bin+1)),"BIN_ORDER");
                }
                available+=n;
            }
            check(available<=calendar,"STUDENT_SUPPORT");
            BoardMatrixR24.verify(details,policy,kind,calendar,available);
            if(kind.equals("STUDENT_ERROR")){
                estimator="SAME_TARGET_HIT_MISS_AND_NORMALIZED_TEN_CLASS_BRIER";
                dimensions(Collections.singletonList(policy),"K3_HIT","K3_MISS","TEN_CLASS_BRIER");
                uniform(0,available);
                if(available>0){outcomes(0);probability(values[0][2]);}
            }else{
                boolean feedback=kind.equals("FEEDBACK");
                estimator=feedback?"PREDRAW_CONFIDENCE_CONDITIONED_K3_ERROR":"PREDRAW_CONFIDENCE_CONDITIONED_TEN_CLASS_RESIDUAL";
                equal(CONFIDENCE,rows,"BIN_AXIS");
                equal(feedback?Arrays.asList("K3_HIT","K3_MISS"):labels("actualNumber",10),cols,"TARGET_AXIS");
                for(int i=0;i<3;i++){
                    uniform(i,number(sizes.get(i)));
                    if(counts[i][0]==0)continue;
                    if(feedback)outcomes(i);
                    else{
                        double sum=0;
                        for(double value:values[i]){range(value,-1,1);sum+=value;}
                        near(sum,0);
                    }
                }
            }
        }
        equal(estimator,details.get("estimator"),"ESTIMATOR");
    }
    private void outcomes(int i){
        probability(values[i][0]);probability(values[i][1]);near(values[i][0]+values[i][1],1);
        double hits=values[i][0]*counts[i][0];near(hits,Math.rint(hits));
    }
    private static PolicySpecR27 program(Object wire){
        check(wire instanceof String&&((String)wire).length()<=65536,"PROGRAM");
        try{
            PolicySpecR27 p=PolicySpecR27.parse((String)wire);
            equal(p.fullJson(),wire,"PROGRAM_BYTES");
            return p;
        }catch(IllegalArgumentException|ClassCastException|NullPointerException|IndexOutOfBoundsException malformed){
            throw invalid("PROGRAM");
        }
    }
    private void programs(String key){
        List<?> ps=list(details.get(key));check(ps.size()==h&&h<=4,"PROGRAM_COUNT");
        List<?> receipts=list(details.get("selectTraceR35"));check(receipts.size()==h,"PROGRAM_RECEIPTS");
        for(int i=0;i<h;i++){
            PolicySpecR27 p=program(ps.get(i));
            equal(p.policyHash(),rows.get(i),"PROGRAM_ORDER");
            check(p.position==number(details.get("targetPosition"))&&ResearchStudyTaskR30R1.supported(p),"PROGRAM_TARGET");
            hash(receipts.get(i));
        }
    }
    private void other(){
        switch(kind){
            case "EVIDENCE_TEACHER":
                programs("teacherPrograms");equal(labels("number",10),cols,"NUMBERS");
                for(int i=0;i<h;i++){
                    uniform(i,counts[i][0]);check(counts[i][0]<=calendar,"TEACHER_N");
                    if(counts[i][0]==0)continue;
                    double sum=0;
                    for(double p:values[i]){probability(p);sum+=p;}
                    near(sum,1);
                }
                break;
            case "FORWARD_REASONING":case "CONTRADICTION":
                programs("programsAndPremises");
                equal(kind.equals("FORWARD_REASONING")?Arrays.asList("TYPE_PIT_PREMISE_VALID","AVAILABLE_PREMISE_RATE","NORMALIZED_FORWARD_OUTPUT_RATE")
                        :Arrays.asList("CONTRACT_CONTRADICTION","MISSING_PREMISE_RATE","NONNORMALIZED_OUTPUT_RATE"),cols,"PREMISES");
                for(int i=0;i<h;i++){
                    check(counts[i][0]==1&&counts[i][1]==calendar&&counts[i][2]<=calendar,"PREMISE_SUPPORT");
                    for(double x:values[i])probability(x);
                    check(values[i][0]==0||values[i][0]==1,"BINARY");
                    for(int j=1;j<=2;j++){
                        double items=values[i][j]*counts[i][j];
                        near(items,Math.rint(items));
                    }
                }
                break;
            case "REVERSE_REASONING":
                equal(labels("targetNumber",10),rows,"TARGET_NUMBER");
                equal(labels("previousSourceNumber",10),cols,"PREVIOUS_SOURCE");
                long target=number(details.get("targetPosition"));
                check(target>=1&&target<=10&&number(details.get("sourcePosition"))==target%10+1
                        &&number(details.get("lag"))==1,"REVERSE_SOURCE");
                long totalN=0;
                for(int j=0;j<w;j++){
                    long support=counts[0][j];totalN+=support;
                    double sum=0;
                    for(int i=0;i<h;i++){
                        check(support==counts[i][j],"REVERSE_N");
                        if(support>0){
                            probability(values[i][j]);sum+=values[i][j];
                            double observed=(support+10)*values[i][j]-1;
                            near(observed,Math.rint(observed));range(observed,-TOL,support+TOL);
                        }
                    }
                    if(support>0)near(sum,1);
                }
                check(totalN<=calendar,"REVERSE_CALENDAR");break;
            case "INVARIANCE":
                equal(Arrays.asList("PROBABILITY_MATCH_RATE","DECISION_MATCH_RATE","MAX_PROBABILITY_ABSOLUTE_ERROR"),cols,"INVARIANCE_AXIS");
                equal(InvarianceStudyR24.PLAN,details.get("interventionPlan"),"TRANSFORM_RULE");
                List<?> transforms=list(details.get("transforms"));check(transforms.size()==h,"TRANSFORMS");
                for(int i=0;i<h;i++){
                    Map<?,?> t=map(transforms.get(i));
                    equal(hash(t.get("original")),rows.get(i),"ORIGINAL");
                    hash(t.get("transformed"));
                    equal("PREDECLARED_COMMUTATIVE_BINARY_CHILD_SWAP_ONLY",t.get("transform"),"TRANSFORM");
                    check(counts[i][0]<=calendar,"TRANSFORM_N");uniform(i,counts[i][0]);
                    InvarianceStudyR24.reopen(t,calendar,counts[i][0],values[i],
                            dataset,revision,number(details.get("fromOrdinal")),through,i);
                    for(double x:values[i])probability(x);
                }
                break;
            case "ACTION_UTILITY":
                dimensions(Arrays.asList("DECLARED_SKIP","DECLARED_ACT"),"COUNTERFACTUAL_K3_HIT_RATE",
                        "COUNTERFACTUAL_K3_MISS_RATE","REALIZED_RESEARCH_UNIT_UTILITY");
                check(program(details.get("actionPolicy")).position==number(details.get("targetPosition")),"ACTION_TARGET");
                check(list(details.get("selectTraceR35")).size()==1,"ACTION_RECEIPT");
                hash(list(details.get("selectTraceR35")).get(0));
                check(counts[0][0]+counts[1][0]<=calendar,"ACTION_OBSERVATIONS");
                for(int i=0;i<2;i++){
                    uniform(i,counts[i][0]);if(counts[i][0]==0)continue;
                    outcomes(i);near(values[i][2],i==0?0:values[i][0]-.30);
                }
                break;
            case "TEACHER_DIVERSITY":case "ALGORITHM_COMPLEMENTARITY":
                pairs();break;
            case "EVOLUTION_CREDIT":
                credit();break;
            case "TEMPORAL_PRECEDENCE":
                clocks();break;
            case "CAUSAL_SUPPORT":case "COUNTER_EVIDENCE":
                originalBlocks();break;
            case "RESOURCE_EFFICIENCY":
                equal(Arrays.asList("ACTUAL_CPU_MS","OBSERVED_QUANTA","MEMORY_BYTES_UNKNOWN","QUEUE_WAIT_MS_UNKNOWN"),
                        cols,"RESOURCE_AXES");
                List<?> tasks=list(details.get("actualTaskCosts"));
                check(tasks.size()==h,"TASKS");
                Object session=null;
                for(int i=0;i<h;i++){
                    Map<?,?> task=map(tasks.get(i));
                    equal(rows.get(i),task.get("task"),"TASK");
                    if(i==0)session=task.get("session");
                    check(session instanceof String&&!((String)session).isEmpty()&&session.equals(task.get("session")),"TASK_SESSION");
                    equal(ResearchPoolR27.TaskCostsR24.SCOPE,task.get("scope"),"TASK_SCOPE");
                    check(number(task.get("cpuClockResolutionNs"))==1000000L,"TASK_CLOCK");
                    long q=number(task.get("quanta")),cpu=number(task.get("actualContinuationCpuNs"));
                    check(q>0&&counts[i][0]==q&&counts[i][1]==q&&cpu>=0&&counts[i][2]==0&&counts[i][3]==0,"TASK_SUPPORT");
                    if(q>0){near(values[i][0],cpu/1000000.);near(values[i][1],q);}
                }
                break;
            default:throw invalid("UNSUPPORTED");
        }
    }
    private static long pairCount(Map<?,?> pair,String key,long bound){
        long n=number(pair.get(key));check(n>=0&&n<=bound,"PAIR_COUNT_"+key);return n;
    }
    private void pairs(){
        equal(rows,cols,"PAIR_AXIS");
        programs("teacherPrograms");
        check(h>=2&&calendar>0,"PAIR_PROGRAMS");
        for(String id:rows)hash(id);
        List<?> entries=list(details.get("pairs"));
        check(entries.size()==h*(h+1)/2,"PAIR_SIZE");
        boolean[][] seen=new boolean[h][w];
        for(Object x:entries){
            Map<?,?> pair=map(x);
            int i=rows.indexOf(hash(pair.get("a"))),j=cols.indexOf(hash(pair.get("b")));
            check(i>=0&&j>=0&&!seen[i][j],"PAIR_KEYS");
            seen[i][j]=seen[j][i]=true;
            check(counts[i][j]==counts[j][i]&&counts[i][j]<=calendar,"PAIR_SUPPORT");
            near(values[i][j],values[j][i]);
            long expected=through-number(details.get("fromOrdinal"))+1;
            long n=pairCount(pair,"calendarIssues",calendar);
            check(number(pair.get("expectedCalendarIssues"))==expected&&number(pair.get("missingCalendarIssues"))==expected-n
                    &&number(pair.get("resultRows"))==calendar&&number(pair.get("absentResultIssues"))==expected-calendar
                    &&number(pair.get("unavailableForecastRows"))==calendar-n,"PAIR_DENOMINATOR");
            long both=pairCount(pair,"bothMiss",n),either=pairCount(pair,"eitherMiss",n);
            long left=pairCount(pair,"leftOnlyHit",n),right=pairCount(pair,"rightOnlyHit",n);
            check(both+left+right==either,"PAIR_OUTCOMES");
            if(either>0)near(real(pair.get("commonFailureRate")),both/(double)either);
            else check(pair.get("commonFailureRate")==null,"PAIR_EMPTY");
            long act=pairCount(pair,"bothAct",n);
            long leftAct=pairCount(pair,"leftOnlyAct",n),rightAct=pairCount(pair,"rightOnlyAct",n);
            check(act+leftAct+rightAct+pairCount(pair,"bothPass",n)==n,"PAIR_ACTIONS");
            long failed=pairCount(pair,"bothActFailed",both);
            long rescuedLeft=pairCount(pair,"rescuedByLeft",left),rescuedRight=pairCount(pair,"rescuedByRight",right);
            long sharedHit=act-failed-rescuedLeft-rescuedRight;
            check(sharedHit>=0&&sharedHit<=n-either,"PAIR_RESCUE");
            Object raw=pair.get("residualCorrelation");
            double rho=raw==null?Double.NaN:real(raw);
            if(raw!=null)range(rho,-1,1);
            equal(n>=200&&n==expected&&left>0&&right>0&&Math.abs(rho)<FusionOpsR27.MAX_CORRELATION,
                    pair.get("complementaryResearchOnly"),"PAIR_COMPLEMENT");
            if(kind.equals("TEACHER_DIVERSITY")){
                check(counts[i][j]==n,"PAIR_DIVERGENCE_SUPPORT");
                range(values[i][j],-TOL,Math.log(2)+TOL);
            }else{
                check(counts[i][j]==(either==0?0:n),"PAIR_ORIGINAL_N");
                if(either>0)near(values[i][j],1-both/(double)either);
            }
            if(i==j){
                near(values[i][j],0);
                check(both==either&&leftAct==0&&rightAct==0&&(n==0||rho==1),"PAIR_SELF");
            }
        }
    }
    private void credit(){
        hash(details.get("sourceRun"));
        hash(details.get("sourceHash"));
        check(number(details.get("sourceRecordedAt"))>0,"CREDIT_SOURCE_TIME");
        List<?> comparisons=list(details.get("parentComparisonsR24"));
        equal(MatrixCreditR24.select(comparisons),details.get("pairedChildren"),"CREDIT_BUILD");
        for(Object p:comparisons)MatrixCreditR24.verifyBlocks(map(p),number(details.get("fromOrdinal")),through);
        boolean[][] seen=new boolean[h][w];
        for(String id:cols)hash(id);
        for(Object entry:list(details.get("pairedChildren"))){
            Map<?,?> child=map(entry);
            int i=rows.indexOf(child.get("operator")),j=cols.indexOf(hash(child.get("childHash")));
            check(i>=0&&j>=0&&!seen[i][j],"OPERATOR_CHILD");
            seen[i][j]=true;
            if(child.get("value")==null){check(counts[i][j]==0,"UNMEASURED_CHILD");continue;}
            check(counts[i][j]>0&&number(child.get("n"))==counts[i][j]&&counts[i][j]<=calendar,"CHILD_N");
            near(values[i][j],real(child.get("value")));
        }
        for(int i=0;i<h;i++)for(int j=0;j<w;j++)check(seen[i][j]||counts[i][j]==0,"INVENTED_CHILD");
    }
    private void clocks(){
        dimensions(Arrays.asList("CURRENT_MODEL","PREVIOUS_MODEL"),"AVAILABLE_BEFORE_FREEZE_MS","FREEZE_BEFORE_DEADLINE_MS");
        hash(details.get("sourceRun"));
        Map<?,?> source=map(details.get("originalReceipt"));
        hash(details.get("registrationHash"));
        MatrixTemporalR24.receipt(source,hash(details.get("sourceRun")),through+1);
        equal(policy,hash(source.get("currentModelHash")),"CURRENT_MODEL_HASH");
        long frozen=number(source.get("frozenAt")),deadline=number(source.get("deadlineAt"));
        check(frozen>0&&deadline>frozen,"FREEZE_TIME");
        for(int i=0;i<h;i++){
            long at=number(source.get(i==0?"currentAvailableAt":"previousAvailableAt"));
            check(at>0&&at<=frozen,"MODEL_TIME");
            uniform(i,1);near(values[i][0],frozen-at);near(values[i][1],deadline-frozen);
        }
    }
    private List<?> evidence(Map<?,?> d,String label,boolean direct){
        Map<?,?> contract=map(d.get("sourceContract"));
        equal("SELECT",contract.get("role"),"COMPONENT_ROLE");
        equal(dataset,contract.get("dataset"),"COMPONENT_DATASET");
        check(number(contract.get("revision"))==revision,"COMPONENT_REVISION");
        String parent=program(d.get("parent")).policyHash();
        equal(parent,contract.get("policy"),"COMPONENT_PROGRAM");
        if(direct)equal(policy,parent,"COMPONENT_POLICY");
        String path=String.valueOf(d.get("componentPath"));
        equal(direct?path:parent+":"+path,label,"COMPONENT_PATH");
        hash(d.get("counterfactualHash"));
        hash(d.get("runId"));
        if(!direct)equal(d.get("runId"),d.get("sourceRun"),"SOURCE_RUN");
        List<?> blocks=list(d.get("blocks"));
        long next=number(contract.get("from")),end=number(contract.get("through")),complete=0,n=0;
        check(next<=end&&end<=through&&!blocks.isEmpty()&&blocks.size()<=5000,"COMPONENT_WINDOW");
        for(Object item:blocks){
            Map<?,?> b=map(item);
            long size=number(b.get("expectedIssues")),present=number(b.get("presentIssues"));
            check(number(b.get("fromOrdinal"))==next&&size>0&&size<=5000&&present>=0&&present<=size
                    &&number(b.get("throughOrdinal"))==next+size-1,"BLOCK_CALENDAR");
            check((b.get("meanGain")!=null)==(present>0)&&b.get("included") instanceof Boolean,"BLOCK_MASK");
            if(present>0)real(b.get("meanGain"));
            if(Boolean.TRUE.equals(b.get("included"))){check(present==size,"BLOCK_INCOMPLETE");n+=size;complete++;}
            next+=size;
        }
        check(next==end+1&&n==number(d.get("evaluatedIssues"))&&complete==number(d.get("completeBlocks")),"BLOCK_SUPPORT");
        return blocks;
    }
    private void compareBlock(int i,int j,Map<?,?> b,boolean direct){
        long support=direct||Boolean.TRUE.equals(b.get("included"))?number(b.get("presentIssues")):0;
        check(support==counts[i][j],"BLOCK_N");
        if(support>0)near(values[i][j],real(b.get("meanGain")));
    }
    private void component(){
        check(h==1,"COMPONENT_ROWS");
        List<?> blocks=evidence(details,rows.get(0),true);
        check(w==blocks.size(),"BLOCKS");
        for(int j=0;j<w;j++){
            Map<?,?> b=map(blocks.get(j));
            equal("block:"+number(b.get("fromOrdinal")),cols.get(j),"BLOCK_AXIS");
            compareBlock(0,j,b,true);
        }
    }
    private void originalBlocks(){
        List<?> sources=list(details.get("sourceReceipts"));
        check(sources.size()==h,"SOURCES");
        boolean counter=kind.equals("COUNTER_EVIDENCE");
        if(!counter)equal(Arrays.asList("RESEARCH_ROLE_PROVED","EXACT_MEASURED_CHILD","COMPLETE_CALENDAR_BLOCKS"),
                cols,"CAUSAL_COLUMNS");
        int widest=0;
        for(int i=0;i<h;i++){
            Map<?,?> s=map(sources.get(i));
            List<?> blocks=evidence(s,rows.get(i),false);
            if(!counter){
                check(counts[i][0]==1&&counts[i][1]==1&&counts[i][2]==number(s.get("evaluatedIssues")),"CAUSAL_N");
                near(values[i][0],1);near(values[i][2],number(s.get("completeBlocks")));
                boolean exact=DirectedResearchPolicyR30R1.counterfactualR31(program(s.get("parent")),
                        (String)s.get("componentPath"),0).policyHash().equals(s.get("counterfactualHash"));
                near(values[i][1],exact?1:0);
            }else{
                check(real(s.get("upper95"))<0,"NOT_COUNTER_EVIDENCE");
                widest=Math.max(widest,Math.min(16,blocks.size()));
                for(int j=0;j<w;j++){
                    equal("REGISTERED_BLOCK_SLOT:"+j,cols.get(j),"BLOCK_AXIS");
                    if(j<blocks.size())compareBlock(i,j,map(blocks.get(j)),false);
                    else check(counts[i][j]==0,"BLOCK_OUTSIDE_WINDOW");
                }
            }
        }
        if(counter)check(w==widest,"BLOCK_WIDTH");
    }
}
