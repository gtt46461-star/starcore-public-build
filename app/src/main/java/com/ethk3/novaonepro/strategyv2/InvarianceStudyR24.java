package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/** A paired test on SELECT, never a birth. Fix the intervention from the
 * executable before observing labels. Exactly one exchange per teacher, with
 * no constant folding, redistribution or reassociation of floating point ops. */
final class InvarianceStudyR24 {
    static final String PLAN="R24_FIRST_DISTINCT_BINARY_SWAP_PREORDER_1";
    private static final String CHANGE="PREDECLARED_COMMUTATIVE_BINARY_CHILD_SWAP_ONLY";
    private static final double EPS=1e-12;
    private InvarianceStudyR24(){}

    static final class Pair {
        final PolicySpecR27 source,alternative;
        final int index;
        final String operation;
        Pair(PolicySpecR27 p,int index,Node node){
            source=p;this.index=index;operation=node.op;
            Node exchange=new Node(node.op,node.ints,node.param,node.kids[1],node.kids[0]);
            alternative=p.withAst(PolicyAstR27.replace(p.ast,index,exchange),p.meta);
        }
    }
    static Pair exchange(PolicySpecR27 p){
        if(!ResearchStudyTaskR30R1.supported(p)||SetIntersectionPolicyR30.exact(p))return null;
        List<Node> tree=PolicyAstR27.nodes(p.ast);
        for(int k=0;k<tree.size();k++){
            Node n=tree.get(k);
            if(n.kids.length!=2||(!n.op.equals("add")&&!n.op.equals("mul"))
                    ||n.kids[0].equals(n.kids[1]))continue;
            Pair pair=new Pair(p,k,n);
            if(!p.policyHash().equals(pair.alternative.policyHash()))return pair;
        }
        return null;
    }

    static MatrixTensorR30R1.Tensor evaluate(List<PolicySpecR27> teachers,EvalContextR27 c,long revision){
        List<Pair> plans=new ArrayList<>();
        for(PolicySpecR27 teacher:teachers){
            Pair p=exchange(teacher);
            if(p!=null)plans.add(p);
        }
        if(plans.isEmpty())return null;
        int from=c.split.selectFrom,to=c.split.selectTo;
        List<String> axis=new ArrayList<>();
        List<Object> receipts=new ArrayList<>();
        double[][] values=new double[plans.size()][3];
        long[][] support=new long[plans.size()][3];
        for(int i=0;i<plans.size();i++){
            Pair p=plans.get(i);
            Map<String,Object> r=new LinkedHashMap<>();
            double temperature=calibrate(c,p.source,r);
            ReplayEvaluatorR27.Trace left=ReplayEvaluatorR27.selectTraceWithProbabilities(p.source,c,temperature);
            ReplayEvaluatorR27.Trace right=ReplayEvaluatorR27.selectTraceWithProbabilities(p.alternative,c,temperature);
            // Both traces carry the full TRAIN prefix to restore their own
            // online state. The paired observations start strictly at SELECT.
            check(left.from==c.split.trainFrom&&right.from==c.split.trainFrom
                    &&c.split.trainTo<=from&&left.to==to&&right.to==to
                    &&left.position==right.position&&left.temperature==temperature&&right.temperature==temperature,"PAIRED_SPLIT");
            int n=0,prob=0,choice=0;
            double worst=0;
            StringBuilder observations=new StringBuilder(to-from);
            for(int t=from;t<to;t++){
                double[] a=left.probabilityRows[t],b=right.probabilityRows[t];
                if(a==null||b==null){
                    observations.append(a==null?(b==null?'-':'R'):'L');
                    continue;
                }
                n++;
                double error=0;
                for(int k=0;k<10;k++)error=Math.max(error,Math.abs(a[k]-b[k]));
                check(Double.isFinite(error)&&error<=1,"PAIRED_PROBABILITY");
                worst=Math.max(worst,error);
                boolean same=left.act[t]==right.act[t]&&left.signature(t)==right.signature(t);
                if(same)choice++;
                if(error<=EPS)prob++;
                // Two independent flags per aligned issue. '-' is a shared gap,
                // L/R a one-sided gap, neither is a zero or an agreement.
                observations.append((char)('0'+(same?1:0)+(error<=EPS?2:0)));
            }
            Arrays.fill(support[i],n);
            if(n!=0){
                values[i][0]=prob/(double)n;values[i][1]=choice/(double)n;values[i][2]=worst;
            }
            axis.add(p.source.policyHash());
            r.put("original",p.source.policyHash());r.put("transformed",p.alternative.policyHash());
            r.put("transform",CHANGE);r.put("sameFrozenTemperature",temperature);
            r.put("program",p.source.canonical());r.put("preorder",p.index);r.put("operator",p.operation);
            r.put("aligned",observations.toString());r.put("maxErrorHex",Double.toHexString(worst));
            r.put("comparisonHash",bind(r,c.data.datasetHash,revision,c.data.ordinals[from],c.data.ordinals[to-1],i));
            receipts.add(r);
        }
        Map<String,Object> details=new LinkedHashMap<>();
        details.put("interventionPlan",PLAN);details.put("transforms",receipts);
        return MatrixEvidenceR30R1.tensor("INVARIANCE",c,revision,axis,
                Arrays.asList("PROBABILITY_MATCH_RATE","DECISION_MATCH_RATE","MAX_PROBABILITY_ABSOLUTE_ERROR"),
                values,support,details);
    }

    private static double calibrate(EvalContextR27 c,PolicySpecR27 spec,Map<String,Object> r){
        List<String> profile=new ArrayList<>();
        int a=c.split.trainFrom,b=c.split.trainTo;
        check(a>=0&&a<b&&b<=c.split.selectFrom,"TRANSFORM_FIT_SPLIT");
        int[] count={0};
        double temperature=spec.temperature;
        if(spec.fitTemperature){
            double[] loss=new double[ReplayEvaluatorR27.TEMPERATURES.length];
            try(PolicyAstR27.ScopedScoresR31 scores=c.borrowScoresR24(spec,b)){
                temperature=ReplayEvaluatorR27.fitTemperatureScopedR31(spec,scores,c.labels,a,b,c.data,count,loss);
            }
            if(count[0]>0)for(double value:loss)profile.add(Double.toHexString(value));
        }
        r.put("trainingFrom",c.data.ordinals[a]);r.put("trainingThrough",c.data.ordinals[b-1]);
        r.put("trainingRows",b-a);r.put("calibratedRows",count[0]);r.put("trainingMeanNllHex",profile);
        r.put("temperatureHex",Double.toHexString(temperature));
        return temperature;
    }

    /** Re-evaluate tie breaking on the persisted TRAIN objective. Fixed
     * temperatures and unfitted fallback carry no invented observations. */
    private static void verifyFit(PolicySpecR27 spec,Map<?,?> r,long selectFrom){
        long a=number(r.get("trainingFrom")),b=number(r.get("trainingThrough"));
        long rows=number(r.get("trainingRows")),n=number(r.get("calibratedRows"));
        check(a>=0&&b>=a&&b<selectFrom&&rows>0&&rows<=b-a+1&&n>=0&&n<=rows,"TRANSFORM_FIT_RANGE");
        List<?> means=list(r.get("trainingMeanNllHex"));
        check(spec.fitTemperature||n==0,"TRANSFORM_FIT_MODE");
        double[] grid=ReplayEvaluatorR27.TEMPERATURES;
        check(means.size()==(n>0?grid.length:0),"TRANSFORM_GRID_SIZE");
        double best=Double.POSITIVE_INFINITY,tau=spec.temperature;
        for(int k=0;k<means.size();k++){
            String text=String.valueOf(means.get(k));
            check(text.length()<=32,"TRANSFORM_FIT_LENGTH");
            double loss=Double.parseDouble(text);
            check(Double.isFinite(loss)&&loss>=0&&loss<=28&&Double.toHexString(loss).equals(text),"TRANSFORM_FIT_LOSS");
            if(loss<best-1e-12){best=loss;tau=spec.temperature*grid[k];}
        }
        check(tau>0&&Double.isFinite(tau)&&real(r.get("sameFrozenTemperature"))==tau,"TRANSFORM_TEMPERATURE");
        equal(Double.toHexString(tau),r.get("temperatureHex"),"TRANSFORM_TEMPERATURE_BITS");
    }

    private static String bind(Map<?,?> r,String dataset,long revision,long from,long through,int row){
        return StatsR27.sha256(PLAN+"|"+dataset+"|"+revision+"|"+from+"|"+through+"|"+row
                +"|"+r.get("original")+"|"+r.get("transformed")+"|"+r.get("trainingFrom")
                +"|"+r.get("trainingThrough")+"|"+r.get("trainingRows")+"|"+r.get("calibratedRows")
                +"|"+r.get("trainingMeanNllHex")+"|"+r.get("temperatureHex")+"|"+r.get("aligned")
                +"|"+r.get("maxErrorHex"));
    }

    /** Reconstruct both programs and recount the paired mask independently
     * of the producer's three aggregate cells, even on a rehashed payload. */
    static void reopen(Map<?,?> r,long calendar,long support,double[] values,
                       String dataset,long revision,long start,long end,int row){
        Object raw=r.get("program");
        check(raw instanceof String&&((String)raw).length()<=65536,"PROGRAM");
        PolicySpecR27 original;
        try{original=PolicySpecR27.parse((String)raw);}
        catch(RuntimeException bad){throw new IllegalArgumentException("TRANSFORM_PROGRAM",bad);}
        equal(original.canonical(),raw,"TRANSFORM_EXECUTABLE");
        equal(original.policyHash(),r.get("original"),"TRANSFORM_SOURCE");
        Pair expected=exchange(original);
        check(expected!=null&&expected.index==number(r.get("preorder")),"TRANSFORM_PREORDER");
        equal(expected.operation,r.get("operator"),"TRANSFORM_OPERATOR");
        equal(expected.alternative.policyHash(),r.get("transformed"),"TRANSFORM_TARGET");
        verifyFit(original,r,start);
        equal(bind(r,dataset,revision,start,end,row),r.get("comparisonHash"),"TRANSFORM_COMPARISON");
        check(calendar>0&&r.get("aligned") instanceof String,"TRANSFORM_ALIGNED");
        String pairs=(String)r.get("aligned");
        check(pairs.length()==calendar,"TRANSFORM_LENGTH");
        int paired=0,prob=0,chosen=0;
        for(int i=0;i<pairs.length();i++){
            char x=pairs.charAt(i);
            if(x=='L'||x=='R'||x=='-')continue;
            check(x>='0'&&x<='3',"TRANSFORM_SYMBOL");
            paired++;if(x=='3'||x=='2')prob++;if(x=='3'||x=='1')chosen++;
        }
        check(paired==support,"TRANSFORM_PAIRED");
        equal(Double.toHexString(values[2]),r.get("maxErrorHex"),"TRANSFORM_ERROR");
        check((values[2]<=EPS)==(paired==prob),"TRANSFORM_MAXIMUM");
        if(paired>0)check(values[0]==prob/(double)paired&&values[1]==chosen/(double)paired,"TRANSFORM_RATES");
    }

    /** A missing row is handled by the caller. A matching experiment may
     * veto a premise but never supplies independent future support. */
    static boolean stable(Map<?,?> details,int index,String source,long n,double probability,double decision,double worst){
        if(n<=0||probability!=1.0||decision!=1.0||!(worst>=0&&worst<=EPS)
                ||!PLAN.equals(details.get("interventionPlan")))return false;
        Object data=details.get("transforms");
        if(!(data instanceof List)||index<0||index>=((List<?>)data).size())return false;
        Object r=((List<?>)data).get(index);
        if(!(r instanceof Map)||!source.equals(((Map<?,?>)r).get("original")))return false;
        Object aligned=((Map<?,?>)r).get("aligned");
        if(!(aligned instanceof String)||!(details.get("calendarIssues") instanceof Number)
                ||((String)aligned).length()!=((Number)details.get("calendarIssues")).longValue())return false;
        int seen=0;
        for(int i=0;i<((String)aligned).length();i++){
            char code=((String)aligned).charAt(i);
            if(code=='3')seen++;else if(code!='-')return false;
        }
        return seen==n;
    }
}
