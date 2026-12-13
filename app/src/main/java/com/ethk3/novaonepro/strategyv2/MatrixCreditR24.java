package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** A child has one research budget vote. Keep every comparison, match
 * actual parents, and report the weakest measured lower bound separately.
 * No summing sample sizes from overlapping calendar periods. */
final class MatrixCreditR24 {
    private MatrixCreditR24(){}
    static List<String> parents(SQLiteDatabase db,PolicySpecR27 child){
        Set<String> declared=new TreeSet<>();
        if(child.meta!=null)for(String id:child.meta.parents)declared.add(hash(id));
        try(Cursor c=db.rawQuery("SELECT DISTINCT parent_hash FROM r27_lineage WHERE child_hash=? "
                +"ORDER BY parent_hash LIMIT 65",new String[]{child.policyHash()})){
            while(c.moveToNext())declared.add(hash(c.getString(0)));
        }
        check(!declared.isEmpty()&&declared.size()<=64,"PARENT_SET");
        return new ArrayList<>(declared);
    }
    static List<Map<String,Object>> select(List<?> originals){
        Map<String,List<Map<?,?>>> groups=new LinkedHashMap<>();
        check(originals.size()<=64,"CREDIT_POINT_BOUND");
        for(Object point:originals){
            Map<?,?> p=map(point);
            String child=hash(p.get("childHash"));
            groups.computeIfAbsent(child,k->new ArrayList<>()).add(p);
        }
        List<Map<String,Object>> result=new ArrayList<>();
        for(Map.Entry<String,List<Map<?,?>>> group:groups.entrySet()){
            List<Map<?,?>> pairs=group.getValue();
            Map<?,?> base=pairs.get(0);
            List<?> parents=list(base.get("parentsR24"));Set<String> expected=new TreeSet<>();
            for(Object id:parents)check(expected.add(hash(id)),"DUP_PARENT");
            check(expected.size()>=1&&expected.size()<=64&&!expected.contains(group.getKey()),"PARENT_SET");
            check(base.get("operator") instanceof String&&!((String)base.get("operator")).isEmpty(),"OPERATOR");
            Set<String> supplied=new TreeSet<>();
            Map<?,?> selected=null;
            boolean complete=true;
            String family=String.valueOf(base.get("family"));
            for(Map<?,?> pair:pairs){
                String parent=hash(pair.get("parentHash"));
                check(expected.contains(parent)&&supplied.add(parent),"CREDIT_LINEAGE");
                equal(parents,pair.get("parentsR24"),"PARENT_CONFLICT");
                equal(base.get("operator"),pair.get("operator"),"OPERATOR_CONFLICT");
                equal(base.get("family"),pair.get("family"),"FAMILY_CONFLICT");
                equal(base.get("nodeCost"),pair.get("nodeCost"),"COST_CONFLICT");
                check(number(pair.get("nodeCost"))>0&&pair.get("family") instanceof String&&!family.isEmpty(),"CREDIT_CHILD");
                if(number(pair.get("n"))<200||pair.get("lower")==null||pair.get("upper")==null||pair.get("value")==null){
                    complete=false;
                    continue;
                }
                double lo=real(pair.get("lower")),hi=real(pair.get("upper")),value=real(pair.get("value"));
                check(lo<=value&&value<=hi&&Math.abs(value)<=1,"CREDIT_INTERVAL");
                if(selected==null||lo<real(selected.get("lower"))||
                        (lo==real(selected.get("lower"))&&parent.compareTo(hash(selected.get("parentHash")))<0))selected=pair;
            }
            complete&=supplied.equals(expected)&&selected!=null;
            Map<String,Object> row=new LinkedHashMap<>();
            for(String key:new String[]{"childHash","operator","family","nodeCost","parentsR24"})row.put(key,base.get(key));
            row.put("parentCount",(long)expected.size());
            row.put("basis",complete?"MINIMUM_PARENT_LOWER95":"INCOMPLETE_PARENT_COMPARISONS");
            for(String key:new String[]{"value","lower","upper","parentHash"})row.put(key,complete?selected.get(key):null);
            row.put("n",complete?number(selected.get("n")):0L);
            result.add(row);
        }
        return result;
    }

    // Recompute the signed paired interval from the registered calendar
    // blocks, not from the displayed point estimate or the number of cells.
    static void verifyBlocks(Map<?,?> pair,long from,long to){
        check(from>0&&to>=from&&to-from<1000000,"CREDIT_WINDOW");
        long next=from,missing=0;
        List<Double> means=new ArrayList<>();
        for(Object item:list(pair.get("blocks"))){
            Map<?,?> b=map(item);
            long size=Math.min(64L,to-next+1),present=number(b.get("presentIssues"));
            check(size>0&&size==number(b.get("expectedIssues"))&&present>=0&&present<=size
                &&next==number(b.get("fromOrdinal"))&&number(b.get("throughOrdinal"))==next+size-1,"CREDIT_CALENDAR");
            boolean include=size==64&&present==64;
            equal(include,b.get("included"),"CREDIT_MASK");
            if(present==0)check(b.get("meanGain")==null,"CREDIT_EMPTY");
            else check(Math.abs(real(b.get("meanGain")))<=1,"CREDIT_LOSS");
            if(include)means.add(real(b.get("meanGain")));
            next+=size;missing+=size-present;
        }
        check(next==to+1&&number(pair.get("completeBlocks"))==means.size()
                &&number(pair.get("missingIssues"))==missing&&number(pair.get("n"))==means.size()*64L
                &&number(pair.get("excludedTailIssues"))==(to-from+1)%64,"CREDIT_COUNT");
        equal(StatsR27.sha256("PAIRED_BLOCK_V1|"+from+'|'+to+"|64|4|200|TAIL=EXCLUDE_FIXED_REMAINDER|LOSS=MULTICLASS_BRIER_HALF|STAT=MEAN_BLOCK_T95_DESCRIPTIVE"),
                pair.get("analysisContractHash"),"CREDIT_ESTIMATOR");
        equal("MULTICLASS_BRIER_HALF",pair.get("lossTarget"),"CREDIT_TARGET");
        check(real(pair.get("statisticScale"))==1,"CREDIT_SCALE");
        if(means.size()<4){
            check(pair.get("value")==null&&pair.get("lower")==null&&pair.get("upper")==null,"CREDIT_SUPPORT");
            return;
        }
        double mean=0,ss=0;
        for(double value:means)mean+=value;
        mean/=means.size();
        for(double value:means)ss+=(value-mean)*(value-mean);
        double half=ResearchGainR30R1.critical95(means.size()-1)*Math.sqrt(ss/(means.size()-1)/means.size());
        check(Math.abs(real(pair.get("value"))-mean)<1e-12&&Math.abs(real(pair.get("lower"))-(mean-half))<1e-12
                &&Math.abs(real(pair.get("upper"))-(mean+half))<1e-12,"CREDIT_AGGREGATE");
    }

    private static final String Q="SELECT r.run_id,m.payload_json,r.contract_hash,r.from_ordinal,r.through_ordinal,r.recorded_at"
            +" FROM r30r1_research_measure m JOIN r30r1_analysis_run r ON r.run_id=m.run_id"
            +" WHERE m.measure_key='R10' AND m.kind='OPERATOR_GAIN_COST' AND r.role='SELECT' AND r.status='COMMITTED'"
            +" AND r.dataset_hash=? AND r.source_revision=? AND r.source_commit=?"
            +" AND r.summary_json=m.payload_json AND m.parent_hash=r.policy_hash"
            +" AND m.from_ordinal=r.from_ordinal AND m.to_ordinal=r.through_ordinal"
            +" AND length(CAST(r.summary_json AS BLOB)) BETWEEN 2 AND 1048576";
    static void checkSource(SQLiteDatabase db,String dataset,long revision,String source,String run,String digest,
                            long from,long to,long recorded,Map<?,?> body){
        equal("SELECT",body.get("role"),"CREDIT_ROLE");
        equal("R10",body.get("viewId"),"CREDIT_VIEW");
        equal(dataset,body.get("datasetHash"),"CREDIT_DATASET");
        check(number(body.get("fromOrdinal"))==from&&number(body.get("throughOrdinal"))==to&&recorded>0,"CREDIT_BOUNDARY");
        equal(StatsR27.sha256(ResearchObservatoryR30R1.VERSION+"|R335|R10|"+revision+'|'+hash(digest)+'|'+source),run,"CREDIT_RUN");
        List<?> points=list(body.get("points"));
        check(points.size()<=4,"CREDIT_ROW_LIMIT");
        for(Object item:points){
            Map<?,?> p=map(item);
            String childHash=hash(p.get("childHash")),parentHash=hash(p.get("parentHash"));
            try(Cursor c=db.rawQuery("SELECT p.spec_json,a.spec_json FROM r27_policy p JOIN r27_policy a"
                    +" ON a.policy_hash=? WHERE p.dataset_hash=? AND p.policy_hash=? AND EXISTS("
                    +"SELECT 1 FROM r27_lineage l WHERE l.child_hash=p.policy_hash AND l.parent_hash=a.policy_hash)",
                    new String[]{parentHash,dataset,childHash})){
                check(c.moveToFirst(),"CREDIT_MISSING_LINEAGE");
                PolicySpecR27 child=PolicySpecR27.parse(c.getString(0)),parent=PolicySpecR27.parse(c.getString(1));
                equal(childHash,child.policyHash(),"CREDIT_CHILD_HASH");
                equal(parentHash,parent.policyHash(),"CREDIT_PARENT_HASH");
                check(child.meta!=null&&parent.position==child.position&&number(p.get("nodeCost"))==child.ast.size(),"CREDIT_SHAPE");
                equal(child.meta.idea,p.get("family"),"CREDIT_FAMILY");
                equal(child.meta.operator,p.get("operator"),"CREDIT_OPERATOR");
                equal(parents(db,child),p.get("parentsR24"),"CREDIT_PARENT_SET");
            }
            verifyBlocks(p,from,to);
        }
        select(points);
    }

    private static List<?> load(SQLiteDatabase db,String dataset,long revision,String source,long from,long to,String expectedRun,
                                  Map<String,Object> output){
        ResearchInputPinR30R1.requireReady(db);
        String sql=Q+" AND ("+ResearchInputPinR30R1.validRunSql("r")+")"
                +(expectedRun==null?"":" AND r.run_id=?")+" ORDER BY r.recorded_at DESC,r.run_id DESC LIMIT 1";
        List<String> args=new ArrayList<>(Arrays.asList(dataset,Long.toString(revision),source));
        if(expectedRun!=null)args.add(expectedRun);
        try(Cursor q=db.rawQuery(sql,args.toArray(new String[0]))){
            if(!q.moveToFirst())return Collections.emptyList();
            String run=q.getString(0),digest=q.getString(2);
            check(from==q.getLong(3)&&to==q.getLong(4),"CREDIT_SPLIT");
            Map<?,?> raw=map(JsonR27.parse(q.getString(1))),frame=map(raw.get("frame"));
            equal(digest,StatsR27.sha256(JsonR27.write(frame)),"CREDIT_HASH");
            equal("R10",raw.get("viewId"),"CREDIT_VIEW");
            equal(digest,raw.get("inputHash"),"CREDIT_INPUT");
            checkSource(db,dataset,revision,source,run,digest,from,to,q.getLong(5),frame);
            output.put("sourceRun",run);
            output.put("sourceHash",digest);
            output.put("sourceRecordedAt",q.getLong(5));
            return list(frame.get("points"));
        }
    }
    static void reopen(SQLiteDatabase db,MatrixContractR24 v,String source,long produced){
        Map<String,Object> receipt=new LinkedHashMap<>();
        List<?> points=load(db,v.dataset,v.revision,source,number(v.details.get("fromOrdinal")),v.through,
                hash(v.details.get("sourceRun")),receipt);
        check(!points.isEmpty()&&number(receipt.get("sourceRecordedAt"))<=produced,"CREDIT_ORIGIN");
        for(String key:receipt.keySet())equal(receipt.get(key),v.details.get(key),"CREDIT_ORIGIN_"+key);
        equal(points,v.details.get("parentComparisonsR24"),"CREDIT_POINTS");
    }
    static MatrixTensorR30R1.Tensor tensor(SQLiteDatabase db,EvalContextR27 ctx,long revision){
        Map<String,Object> details=new LinkedHashMap<>();
        List<?> points=load(db,ctx.data.datasetHash,revision,com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,
                ctx.data.ordinals[ctx.split.selectFrom],ctx.data.ordinals[ctx.split.selectTo-1],null,details);
        if(points.isEmpty())return null;
        List<Map<String,Object>> rows=select(points);
        List<String> operators=new ArrayList<>(),children=new ArrayList<>();
        for(Map<?,?> p:rows){
            String op=(String)p.get("operator");
            if(!operators.contains(op))operators.add(op);
            children.add((String)p.get("childHash"));
        }
        double[][] values=new double[operators.size()][children.size()];
        long[][] counts=new long[operators.size()][children.size()];
        for(int j=0;j<rows.size();j++){
            Map<?,?> p=rows.get(j);int i=operators.indexOf(p.get("operator"));
            if(p.get("value")!=null){values[i][j]=real(p.get("value"));counts[i][j]=number(p.get("n"));}
        }
        details.put("pairedChildren",rows);
        details.put("parentComparisonsR24",points);
        details.put("objectCpu","UNKNOWN_NOT_SUBSTITUTED_FROM_POOL");
        return MatrixEvidenceR30R1.tensor("EVOLUTION_CREDIT",ctx,revision,operators,children,values,counts,details);
    }
}
