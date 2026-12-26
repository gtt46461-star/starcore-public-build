package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixEvidenceR30R1.*;

/** One SELECT read owns these traces. No static cache survives the dataset,
 * role, model publication, reader or temperature fit. Archive teachers here
 * never supply the separate original VM required by F23. */
final class MatrixForecastR35 {
    private static final String TEACHER="EVIDENCE_TEACHER",DIVERSITY="TEACHER_DIVERSITY",
            JOINT="ALGORITHM_COMPLEMENTARITY",ACTION="ACTION_UTILITY",FORWARD="FORWARD_REASONING",
            CONFLICT="CONTRADICTION",INVARIANT="INVARIANCE";
    private final EvalContextR27 c;
    private final int from,end;
    private final long publication;
    private final Map<String,Observed> observed=new LinkedHashMap<String,Observed>(8,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Observed> entry){return size()>4;}
    };

    MatrixForecastR35(EvalContextR27 c){
        this.c=c;from=c.split.selectFrom;end=c.split.selectTo;
        publication=c.cache.modelSourceVersion();
    }
    static boolean handles(String kind){
        return TEACHER.equals(kind)||DIVERSITY.equals(kind)||JOINT.equals(kind)||ACTION.equals(kind)
                ||FORWARD.equals(kind)||CONFLICT.equals(kind)||INVARIANT.equals(kind);
    }
    private static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private static String hex(byte[] bytes){
        StringBuilder s=new StringBuilder(bytes.length*2);
        for(byte b:bytes)s.append(Integer.toHexString(256+(b&255)).substring(1));
        return s.toString();
    }
    private final class Observed {
        final ReplayEvaluatorR27.Trace trace;
        final String receipt;
        final int known,normalized;
        int finite=-1;
        Observed(PolicySpecR27 p){
            trace=FusionStudyR30R1.trace(p,c);
            check(trace.from==c.split.trainFrom&&trace.to==end&&trace.position==p.position
                    &&trace.probabilityRows!=null,"FORECAST_RANGE");
            MessageDigest sha=digest();
            ByteBuffer b=ByteBuffer.allocate(128);
            b.putLong(c.data.ordinals[c.split.trainFrom]).putLong(c.data.ordinals[c.split.trainTo-1]);
            b.putDouble(trace.temperature);sha.update(b.array(),0,b.position());
            int n=0,valid=0;
            for(int t=from;t<end;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                b.clear();b.putLong(c.data.ordinals[t]).putInt(p.position);
                double[] forecast=trace.probabilityRows[t];
                if(trace.skipped[t]||forecast==null)b.put((byte)0);
                else{
                    n++;
                    boolean ok=Double.isFinite(FusionStudyR30R1.realized(trace,c,t));
                    b.put((byte)(ok?1:2));
                    if(ok){
                        valid++;
                        b.putInt(trace.k3[t]).put((byte)(trace.act[t]?1:0)).put(trace.hit[t]);
                        b.putDouble(trace.pHit[t]);
                        for(double value:forecast)b.putDouble(value);
                    }
                }
                sha.update(b.array(),0,b.position());
            }
            receipt=hex(sha.digest());known=n;normalized=valid;
        }
        int available(PolicySpecR27 p){
            if(finite>=0)return finite;
            int n=0;
            try(PolicyAstR27.ScopedScoresR31 scores=c.borrowScoresR24(p,end)){
                double[] row=new double[10];
                for(int t=from;t<end;t++){
                    if((t&31)==0)CooperativeContinuationR26.poll();
                    if(ReplayEvaluatorR27.logitsR24(p.ast,scores,t,row))n++;
                }
            }
            return finite=n;
        }
    }
    private void current(PolicySpecR27 p){
        check(p.ast.modelPositions==0||publication==c.cache.modelSourceVersion(),"FORECAST_CHANGED_MODEL");
    }
    private Observed read(PolicySpecR27 p){
        current(p);
        Observed o=observed.get(p.policyHash());
        if(o==null){
            o=new Observed(p);current(p);
            observed.put(p.policyHash(),o);
        }
        return o;
    }

    MatrixTensorR30R1.Tensor produce(String kind,List<PolicySpecR27> programs,long revision){
        if(programs.isEmpty()||from>=end)return null;
        boolean pair=DIVERSITY.equals(kind)||JOINT.equals(kind);
        if(pair&&programs.size()<2)return null;
        check(c.labels==c.data.draws&&c.split.trainFrom>=0&&c.split.trainTo>c.split.trainFrom
                &&c.split.trainTo<=from&&end<=c.data.size(),"FORECAST_ROLE");
        MatrixOriginalR35.requireVisible(kind,c.data,c.split.trainFrom,end);
        if(INVARIANT.equals(kind))return InvarianceStudyR24.evaluate(programs,c,revision);
        List<PolicySpecR27> ps=ACTION.equals(kind)?programs.subList(0,1):programs;
        int size=ps.size();
        List<String> receipts=new ArrayList<>(size);
        Observed[] all=new Observed[size];
        for(int i=0;i<size;i++){
            PolicySpecR27 p=ps.get(i);
            check(p.position==ps.get(0).position&&ResearchStudyTaskR30R1.supported(p),"FORECAST_TARGET");
            all[i]=read(p);receipts.add(all[i].receipt);
        }
        Map<String,Object> d=new LinkedHashMap<>();
        d.put("selectTraceR35",receipts);
        d.put("targetPosition",ps.get(0).position);
        MatrixTensorR30R1.Tensor t;
        if(pair)t=pairs(kind,ps,all,d,revision);
        else if(TEACHER.equals(kind)){
            double[][] v=new double[size][10];long[][] n=new long[size][10];
            for(int i=0;i<size;i++){
                ReplayEvaluatorR27.Trace tr=all[i].trace;
                check(all[i].known==all[i].normalized,"TEACHER_INVALID_FORECAST");
                for(int row=from;row<end;row++){
                    if(tr.skipped[row]||tr.probabilityRows[row]==null)continue;
                    for(int k=0;k<10;k++)v[i][k]+=tr.probabilityRows[row][k];
                }
                if(all[i].known>0)for(int k=0;k<10;k++){
                    n[i][k]=all[i].known;v[i][k]/=all[i].known;
                }
            }
            d.put("teacherKind","ORIGINAL_ARCHIVE_POLICY_AS_RESEARCH_TEACHER_NOT_F23_VM_SUBSTITUTE");
            d.put("teacherPrograms",programs(ps));
            t=tensor(kind,c,revision,names(ps),MatrixResearchR30R1.labels("number",10),v,n,d);
        }else if(ACTION.equals(kind)){
            ReplayEvaluatorR27.Trace tr=all[0].trace;
            check(all[0].known==all[0].normalized,"ACTION_INVALID_FORECAST");
            double[][] v=new double[2][3];long[][] n=new long[2][3];
            for(int row=from;row<end;row++)if(!tr.skipped[row]&&tr.probabilityRows[row]!=null){
                int a=tr.act[row]?1:0;
                v[a][0]+=tr.hit[row];v[a][1]+=1-tr.hit[row];v[a][2]+=a==1?tr.hit[row]-.3:0;
                for(int k=0;k<3;k++)n[a][k]++;
            }
            for(int a=0;a<2;a++)for(int k=0;k<3;k++)if(n[a][k]>0)v[a][k]/=n[a][k];
            d.put("actionPolicy",ps.get(0).fullJson());
            d.put("unitUtility","ACT: K3_hit-0.30; SKIP:0, research-only bounded unit utility, not financial REAL PnL");
            t=tensor(kind,c,revision,Arrays.asList("DECLARED_SKIP","DECLARED_ACT"),
                    Arrays.asList("COUNTERFACTUAL_K3_HIT_RATE","COUNTERFACTUAL_K3_MISS_RATE",
                            "REALIZED_RESEARCH_UNIT_UTILITY"),v,n,d);
        }else{
            boolean conflict=CONFLICT.equals(kind);
            check(conflict||FORWARD.equals(kind),"FORECAST_KIND");
            double[][] v=new double[size][3];long[][] n=new long[size][3];
            for(int i=0;i<size;i++){
                PolicySpecR27 p=ps.get(i);Observed o=all[i];int available=o.available(p);
                boolean valid=PolicyContractR30.violations(p).isEmpty();
                n[i][0]=1;n[i][1]=end-from;n[i][2]=o.known;
                v[i][0]=valid!=conflict?1:0;
                v[i][1]=(conflict?end-from-available:available)/(double)(end-from);
                if(o.known>0)v[i][2]=(conflict?o.known-o.normalized:o.normalized)/(double)o.known;
            }
            d.put("programsAndPremises",programs(ps));
            d.put("qualityMeaning","Type/PIT/output premise checks only; no forward outcome advantage asserted");
            t=tensor(kind,c,revision,names(ps),conflict?Arrays.asList("CONTRACT_CONTRADICTION",
                    "MISSING_PREMISE_RATE","NONNORMALIZED_OUTPUT_RATE"):Arrays.asList("TYPE_PIT_PREMISE_VALID",
                    "AVAILABLE_PREMISE_RATE","NORMALIZED_FORWARD_OUTPUT_RATE"),v,n,d);
        }
        for(PolicySpecR27 p:ps)current(p);
        return t;
    }

    private MatrixTensorR30R1.Tensor pairs(String kind,List<PolicySpecR27> ps,Observed[] all,
                                           Map<String,Object> d,long revision){
        boolean js=DIVERSITY.equals(kind);int size=ps.size();
        double[][] v=new double[size][size];long[][] n=new long[size][size];
        List<Object> pairs=new ArrayList<>();
        for(int i=0;i<size;i++)for(int j=0;j<=i;j++){
            PolicySpecR27 left=ps.get(i),right=ps.get(j);
            FusionStudyR30R1.Pair p=FusionStudyR30R1.pair(left,right,c,all[i].trace,all[j].trace);
            if(js||p.eitherMiss>0){
                n[i][j]=n[j][i]=p.n;
                v[i][j]=v[j][i]=js?p.meanJS:1-p.bothMiss/(double)p.eitherMiss;
            }
            Map<String,Object> entry=p.json();
            entry.put("a",left.policyHash());entry.put("b",right.policyHash());pairs.add(entry);
        }
        d.put("pairs",pairs);d.put("teacherPrograms",programs(ps));
        d.put("estimator",js?"MEAN_PREDRAW_FORECAST_JENSEN_SHANNON_DISTANCE_NO_LABELS":
                "ONE_MINUS_SAME_TARGET_COMMON_FAILURE_OVER_EITHER_FAILURE");
        d.put("fusedBenefit",null);
        d.put("fusedBenefitReason","A new fusion must separately pass actual paired proper-score gain against every parent in FusionOps; matrix screening is not that result");
        return tensor(kind,c,revision,names(ps),names(ps),v,n,d);
    }

    /** Re-evaluate exact program bytes against this reader's TRAIN and SELECT
     * only. The opaque scheduler dependency is independently bound in the
     * publication receipt and is the only field outside the numeric replay. */
    void verify(String kind,Map<?,?> frame){
        if(!handles(kind))return;
        Map<?,?> details=map(frame.get("details"));
        List<PolicySpecR27> ps=new ArrayList<>();
        if(ACTION.equals(kind))ps.add(PolicySpecR27.parse((String)details.get("actionPolicy")));
        else if(INVARIANT.equals(kind)){
            for(Object tr:list(details.get("transforms")))
                ps.add(PolicySpecR27.parse((String)map(tr).get("program")));
        }else{
            String key=FORWARD.equals(kind)||CONFLICT.equals(kind)?"programsAndPremises":"teacherPrograms";
            for(Object wire:list(details.get(key)))ps.add(PolicySpecR27.parse((String)wire));
        }
        check(ps.size()>=1&&ps.size()<=4&&teachers(ps).size()==ps.size(),"FORECAST_PROGRAM_SET");
        MatrixTensorR30R1.Tensor t=produce(kind,ps,number(frame.get("sourceRevision")));
        check(t!=null,"FORECAST_EMPTY");
        Map<Object,Object> data=new LinkedHashMap<>(frame);data.remove("dependencyR24");
        equal(t.payload,JsonR27.write(data),"FORECAST_ORIGINAL");
    }
}
