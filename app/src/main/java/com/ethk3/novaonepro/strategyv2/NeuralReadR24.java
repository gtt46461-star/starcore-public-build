package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BudgetedQueryR927;
import java.io.IOException;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** Read-only R14 joins. Surface coverage and verified calls use separate denominators.
 * A stored surface, an optimizer step and a call have three different owners. */
final class NeuralReadR24 {
    private NeuralReadR24(){}
    private static final String OP="SELECT policy_hash,target_ordinal,position,COUNT(*) attempts,"
            +"SUM(CASE WHEN status='MATCHED' THEN 1 ELSE 0 END) matches,"
            +"coalesce(min(CASE WHEN status='MATCHED' THEN call_key END),min(call_key)) pick FROM r30_model_call";
    private static final String FILTER=" WHERE policy_hash=? OR model_hash=? OR call_key=? OR CAST(target_ordinal AS TEXT)=?";
    private static final String GROUP=" GROUP BY policy_hash,target_ordinal,position";
    private static final String BASE="SELECT c.call_key,c.policy_hash,c.target_ordinal,c.position,c.model_hash,c.probability_hash,"
            +"c.status,c.reason,c.frozen_at,c.called_at,c.required_count,x.attempts,x.matches,"
            +"f.target_issue,f.status,f.frozen_at,f.deadline_at,f.hit,f.settled_at "
            +"FROM (%s) x JOIN r30_model_call c ON c.call_key=x.pick "
            +"LEFT JOIN r27_live_frozen f ON f.policy_hash=c.policy_hash AND f.target_ordinal=c.target_ordinal "
            +"ORDER BY c.target_ordinal DESC,c.policy_hash,c.position,c.call_key LIMIT ? OFFSET ?";
    private static class Missing extends IllegalArgumentException {
        Missing(String reason){super(reason);}
    }
    private static void require(boolean ok,String reason){if(!ok)throw new Missing(reason);}
    private static void problem(Map<String,Object> r,String reason){
        if(!r.containsKey("firstMissing"))r.put("firstMissing",reason);
    }

    static void page(SQLiteDatabase db,Map<String,Object> f,String filter,long offset,int limit){
        f.put("role","FUTURE");f.put("formalReadOnly",true);f.put("scope","R14_RESEARCH_SHADOW_CALLS_ONLY");
        f.put("qualifyingQualityState","INDEPENDENT_FUTURE_MEASURE_REQUIRED");
        f.put("formalSettlement",null);f.put("independentFutureQuality",null);
        boolean all=filter==null||filter.isEmpty();List<String> args=new ArrayList<>();
        if(!all)args.addAll(Collections.nCopies(4,filter));
        String opportunities=OP+(all?"":FILTER)+GROUP;
        String counts="SELECT count(*),coalesce(sum(attempts),0),coalesce(sum(matches=1),0),"
                +"coalesce(sum(matches>1),0) FROM ("+opportunities+")";
        try(Cursor c=BudgetedQueryR927.query(db,counts,args.toArray(new String[0]))){
            require(c.moveToFirst(),"R14_SCOPE");
            f.put("totalRows",c.getLong(0));f.put("callAttempts",c.getLong(1));
            f.put("uniqueMatchedCallKeys",c.getLong(2));f.put("ambiguousMatches",c.getLong(3));
        }
        f.put("denominator","DISTINCT_POLICY_TARGET_POSITION_FILTERED_BEFORE_GROUPING");
        f.put("checkedScope","THIS_PAGE_ORIGINALS_ONLY");
        args.add(String.valueOf(limit));args.add(String.valueOf(offset));
        Map<String,Map<String,Object>> cache=new HashMap<>();
        int checked=0,full=0;
        var originals=new Originals(db);
        try(Cursor c=BudgetedQueryR927.query(db,String.format(Locale.ROOT,BASE,opportunities),args.toArray(new String[0]))){
            while(c.moveToNext()){
                Map<String,Object> r=call(db,c,cache,originals);
                if(Boolean.TRUE.equals(r.get("readBack")))checked++;
                if(Boolean.TRUE.equals(r.get("fullChain")))full++;
                points(f).add(r);
            }
        }
        int n=points(f).size();
        f.put("pageRows",n);f.put("pageOffset",offset);f.put("pageReadBack",checked);f.put("completeChainsOnPage",full);
        f.put("moreOriginals",offset+n<(Long)f.get("totalRows"));
        f.put("chainScope","REOPENED_WEIGHTS_TEN_POSITIONS_ACTUAL_CALL_AND_FROZEN_RESULT");
    }
    /** Requested off the UI thread. Re-open the complete filtered population once, with a bounded
     * model cache. Neither the graph page cap nor blocked retries change the denominator. */
    static Map<String,Object> census(SQLiteDatabase db,String filter,java.util.function.BooleanSupplier proceed){
        boolean all=filter==null||filter.isEmpty();
        List<String> args=new ArrayList<>();if(!all)args.addAll(Collections.nCopies(4,filter));
        String opportunities=OP+(all?"":FILTER)+GROUP;
        args.add("-1");args.add("0");
        Map<String,Map<String,Object>> cache=new LinkedHashMap<String,Map<String,Object>>(8,.75f,true){
            @Override protected boolean removeEldestEntry(Map.Entry<String,Map<String,Object>> entry){return size()>8;}
        };
        Map<String,Object> result=map();
        long rows=0,attempts=0,read=0,complete=0,pending=0,full=0;
        var originals=new Originals(db);
        try(Cursor c=BudgetedQueryR927.query(db,String.format(Locale.ROOT,BASE,opportunities),args.toArray(new String[0]))){
            while(c.moveToNext()){
                if(!proceed.getAsBoolean())throw new java.util.concurrent.CancellationException("R14_SCAN_CANCELLED");
                CooperativeContinuationR26.poll();
                Map<String,Object> r=call(db,c,cache,originals);rows++;attempts+=c.getLong(11);
                if(Boolean.TRUE.equals(r.get("readBack")))read++;
                if(Boolean.TRUE.equals(r.get("completeSurface")))complete++;
                if(Boolean.TRUE.equals(r.get("fullChain")))full++;
                if("AWAITING_SHADOW_RESULT".equals(r.get("firstMissing")))pending++;
                if(r.get("firstMissing")!=null&&!result.containsKey("firstMissing")){
                    result.put("firstMissing",r.get("firstMissing"));result.put("firstCallKey",r.get("callKey"));
                }
            }
        }
        result.put("totalRows",rows);result.put("attempts",attempts);result.put("reopened",read);
        result.put("completePositions",complete);result.put("fullChain",full);result.put("awaitingShadow",pending);
        result.put("formalSettlement",null);return result;
    }
    // Rows are ordered by target, policy and position. Reopen the original
    // result once per consecutive policy and keep no unbounded issue cache.
    private static final class Originals {
        final SQLiteDatabase db;
        RankSourcesR24 ranks;
        RankedResultR24 last;
        PolicySpecR27 spec;
        Originals(SQLiteDatabase db){this.db=db;}
        RankedResultR24 verify(String policy,long target,String model,long frozen,long deadline,int required){
            if(ranks==null){
                require(RankedResultR24.has(db,"r27_live_shadow"),"NO_POLICY_ORIGINAL");
                require(RankedResultR24.has(db,"r27_chart_cache")&&RankedResultR24.hasTimes(db),
                        "NO_SETTLEMENT_SOURCE");
                ranks=new RankSourcesR24(db);
            }
            if(last==null||!policy.equals(last.policy)||target!=last.ordinal){
                String[] key={policy,Long.toString(target)};
                PolicySpecR27 decoded;
                try(Cursor c=BudgetedQueryR927.query(db,"SELECT spec_json,base_policy FROM r27_live_shadow "+
                            "WHERE policy_hash=?",new String[]{policy})){
                    require(c.moveToFirst(),"NO_POLICY_ORIGINAL");
                    try{decoded=PolicySpecR27.parse(c.getString(0));}
                    catch(RuntimeException bad){
                        ChartFactsR24.failure(bad);
                        throw new Missing("INVALID_POLICY_ORIGINAL");
                    }
                    require(decoded.policyHash().equals(c.getString(1))&&!c.moveToNext(),"POLICY_IDENTITY");
                }
                String sql=RankedResultR24.projection(ranks.pit,ranks.journal)+
                        " WHERE f.policy_hash=? AND f.target_ordinal=? LIMIT 2";
                try(Cursor q=BudgetedQueryR927.query(db,sql,key)){
                    require(q.moveToFirst(),"NO_FROZEN_ORIGINAL");
                    var row=ranks.check(q,System.currentTimeMillis(),null);
                    require(!q.moveToNext()&&row.ordinal==target&&policy.equals(row.policy),"FROZEN_IDENTITY");
                    require(decoded.position==0||decoded.position==row.pos,"FROZEN_POSITION");
                    spec=decoded;
                    last=row;
                }
            }
            require(last.freeze==frozen&&last.deadline==deadline,"FROZEN_CLOCK_OR_POLICY");
            require(Integer.bitCount(spec.ast.modelPositions)==required
                    &&BoardPublicationR24.matches(db,policy,target,frozen,deadline,spec.ast.modelPositions,model),
                    "MODEL_CALL_SET_MISMATCH");
            return last;
        }
    }

    private static Map<String,Object> call(SQLiteDatabase db,Cursor c,Map<String,Map<String,Object>> cache,
                                           Originals originals){
        String call=c.getString(0),policy=c.getString(1),model=c.getString(4),probability=c.getString(5);
        long ordinal=c.getLong(2),freeze=c.getLong(8);int position=c.getInt(3);
        Map<String,Object> r=map();r.put("callKey",call);r.put("policy",policy);r.put("targetOrdinal",ordinal);
        r.put("position",position);r.put("modelHash",model);r.put("probabilityHash",probability);
        r.put("status",c.getString(6));r.put("reason",c.getString(7));r.put("requiredCount",c.getInt(10));
        r.put("attempts",c.getInt(11));r.put("targetIssue",c.getString(13));r.put("calledAt",c.getLong(9));
        r.put("readBack",false);r.put("fullChain",false);
        if(!"MATCHED".equals(c.getString(6))){problem(r,"NO_MATCHED_CALL");return r;}
        if(c.getInt(12)!=1||position<1||position>10||c.getInt(10)<1||c.getInt(10)>10||model==null||probability==null
                ||!("MATCHED:"+policy+":"+ordinal+":"+position).equals(call)){
            problem(r,"AMBIGUOUS_OR_WRONG_CALL_KEY");return r;
        }
        if(!"FROZEN".equals(c.getString(14))||freeze<=0||freeze!=c.getLong(15)||freeze>=c.getLong(16)
                ||c.getLong(9)<=0||c.getLong(9)>freeze){problem(r,"FROZEN_CLOCK_OR_POLICY");return r;}
        r.put("frozenAt",freeze);
        try{
            Map<String,Object> owner=cache.get(model);
            if(owner==null){owner=model(db,model);cache.put(model,owner);}
            r.putAll(owner);
            require((Long)owner.get("availableAt")<=freeze&&(Long)owner.get("throughOrdinal")<ordinal,"WEIGHT_CLOCK");
            if(owner.get("publishedAt")!=null)require((Long)owner.get("publishedAt")<=freeze,"PUBLISHED_TOO_LATE");
            surfaces(db,r,ordinal,freeze,c.getLong(16),model,position,probability);
            var original=originals.verify(policy,ordinal,model,freeze,c.getLong(16),c.getInt(10));
            if("PENDING".equals(original.reason)){
                problem(r,"AWAITING_SHADOW_RESULT");
            }else{
                require("VERIFIED".equals(original.reason),"SHADOW_"+original.reason);
                require(original.hit==c.getInt(17)&&original.settled==c.getLong(18),"SHADOW_RECEIPT_DRIFT");
                r.put("shadowHit",original.hit);r.put("shadowSettledAt",original.settled);
                r.put("shadowReceipt",original.seal);
                r.put("shadowPosition",original.pos);r.put("shadowActed",original.act==1);
            }
            r.put("readBack",true);
            r.put("fullChain",!r.containsKey("firstMissing"));
        }catch(Missing invalid){problem(r,invalid.getMessage());}
        catch(ModelSurfaceProviderR30.Blocked invalid){problem(r,invalid.getMessage());}
        catch(CheckpointArtifactsR26.ArtifactReadR31 missing){problem(r,"WEIGHTS_MISSING");}
        catch(IOException invalid){problem(r,"WEIGHTS_UNREADABLE");}
        return r;
    }
    private static Map<String,Object> model(SQLiteDatabase db,String model)throws IOException{
        Map<String,Object> out=map();
        byte[] weights;long through,at;
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT feature_abi,weights,trained_through_ordinal,available_at "
                +"FROM r30_model_artifact WHERE model_hash=?",new String[]{model})){
            require(c.moveToFirst()&&AtomNetSessionR30.ABI.equals(c.getString(0)),"WEIGHTS_OR_ABI");
            weights=CheckpointArtifactsR26.readOnlyOriginalR24(db,c.getBlob(1));
            through=c.getLong(2);at=c.getLong(3);
            require(weights!=null&&through>=0&&at>0&&!c.moveToNext(),"WEIGHTS_BOUNDARY");
        }
        ModelSurfaceProviderR30.FrozenModelRef ref=ModelSurfaceProviderR30.FrozenModelRef.archived(model,weights,through,at);
        AtomNetR27 net=ModelArtifactR29.network(weights);
        out.put("weightsHash",ref.weightsHash);out.put("featureABI",AtomNetSessionR30.ABI);
        out.put("throughOrdinal",through);out.put("availableAt",at);out.put("protocol",ref.learningProtocol);
        out.put("adamStep",net.updatesR24());
        String sql="SELECT p.publication_id,p.state_hash,p.previous_state_hash,p.dataset_hash,p.weights_hash,"
                +"p.weights_ref,p.model_available_at,p.through_ordinal,p.published_at,g.adam_step,g.input_hash,g.source_key,"
                +"g.role,g.gradient_norm,g.parameter_change,g.sample_count,g.recorded_at "
                +"FROM r31_atomnet_publication p LEFT JOIN r34_atomnet_optimizer_step g ON g.publication_id=p.publication_id "
                +"AND g.previous_state_hash=p.previous_state_hash AND g.state_hash=p.state_hash AND g.dataset_hash=p.dataset_hash "
                +"WHERE p.status='PUBLISHED' AND p.model_hash=? ORDER BY p.published_at DESC,p.publication_id LIMIT 2";
        try(Cursor c=BudgetedQueryR927.query(db,sql,new String[]{model})){
            if(!c.moveToFirst()){problem(out,"NO_MATCHED_PUBLICATION");return out;}
            String publication=c.getString(0),state=c.getString(1),previous=c.getString(2),dataset=c.getString(3);
            require(ref.weightsHash.equals(c.getString(4))&&at==c.getLong(6)&&through==c.getLong(7)
                    &&c.getLong(8)>=at&&Arrays.equals(weights,CheckpointArtifactsR26.readOnlyOriginalR24(db,c.getBlob(5))),
                    "PUBLICATION_WEIGHT_BINDING");
            out.put("publication",publication);out.put("publishedAt",c.getLong(8));out.put("stateHash",state);
            out.put("trainingDataset",dataset);
            if(c.isNull(9)){
                require(!c.moveToNext(),"AMBIGUOUS_PUBLICATION");problem(out,"OPTIMIZER_NOT_LINKED");return out;
            }
            require(c.getLong(9)==net.updatesR24()&&c.getLong(9)>0&&c.getLong(15)>0&&c.getLong(16)>0&&c.getLong(16)<=c.getLong(8)
                    &&Double.isFinite(c.getDouble(13))&&Double.isFinite(c.getDouble(14)),"OPTIMIZER_IDENTITY");
            String run=HashingSU1.fields("R342_ATOMNET_PARAMETER_TRANSITION",publication);
            try(Cursor proof=BudgetedQueryR927.query(db,"SELECT m.payload_json,a.contract_hash,a.source_commit "
                    +"FROM r30r1_research_measure m JOIN r30r1_analysis_run a ON a.run_id=m.run_id "
                    +"AND a.policy_hash=m.measure_key AND a.summary_json=m.payload_json AND a.dataset_hash=? "
                    +"AND a.status='COMMITTED_PARAMETER_TRANSITION' WHERE m.run_id=? AND m.measure_key=? "
                    +"AND m.kind='NEURAL_PARAMETER_TRANSITION' AND m.parent_hash=?",
                    new String[]{dataset,run,publication,state})){
                if(!proof.moveToFirst()){problem(out,"PARAMETER_ORIGINAL_MISSING");return out;}
                String text=proof.getString(0);
                require(StatsR27.sha256(text).equals(proof.getString(1)),"TRANSITION_DIGEST");
                Object parsed;
                try{parsed=JsonR27.parse(text);}catch(IllegalArgumentException malformed){throw new Missing("TRANSITION_FORMAT");}
                require(parsed instanceof Map,"PARAMETER_RECORD");Map<?,?> p=(Map<?,?>)parsed;
                require(publication.equals(p.get("publication"))&&state.equals(p.get("checkpoint"))&&previous.equals(p.get("previousCheckpoint"))
                        &&c.getString(10).equals(p.get("inputHash"))&&c.getString(11).equals(p.get("sourceKey"))
                        &&c.getString(12).equals(p.get("role"))&&Long.valueOf(c.getLong(9)).equals(p.get("optimizerStep"))
                        &&Long.valueOf(c.getLong(15)).equals(p.get("batchCount"))
                        &&numeric(p.get("gradientNorm"),c.getDouble(13))&&numeric(p.get("parameterDelta"),c.getDouble(14))
                        &&AtomNetR27.parameterHashR342(net.params()).equals(p.get("afterParameters")),"PARAMETER_ORIGINAL");
                out.put("transitionRun",run);out.put("sourceCommit",proof.getString(2));out.put("trainingInput",c.getString(10));
                out.put("trainingRole",c.getString(12));out.put("gradientNorm",c.getDouble(13));out.put("parameterChange",c.getDouble(14));
                out.put("beforeParameters",p.get("beforeParameters"));out.put("afterParameters",p.get("afterParameters"));
                out.put("trainingSamples",c.getLong(15));out.put("parametersChanged",p.get("parametersChanged"));
                require(!proof.moveToNext(),"AMBIGUOUS_TRANSITION");
            }
            require(!c.moveToNext(),"AMBIGUOUS_PUBLICATION");
        }
        return out;
    }
    private static boolean numeric(Object v,double d){return v instanceof Number&&((Number)v).doubleValue()==d;}
    private static void surfaces(SQLiteDatabase db,Map<String,Object> r,long ordinal,long freeze,long deadline,
            String model,int position,String probability){
        String history;
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT history_hash FROM r30_model_surface WHERE target_ordinal=?"
                +" AND position=? AND model_hash=? AND probability_hash=? AND frozen_at<=? LIMIT 2",
                new String[]{String.valueOf(ordinal),String.valueOf(position),model,probability,String.valueOf(freeze)})){
            require(c.moveToFirst(),"NO_SURFACE_FOR_CALL");history=c.getString(0);
            require(!c.moveToNext(),"AMBIGUOUS_HISTORY");
        }
        r.put("historyHash",history);
        int mask=0;
        ModelSurfaceProviderR30.Surface base=null;
        Map<String,Object> hashes=map();r.put("surfaceHashes",hashes);
        Map<String,Object> values=map();r.put("probabilities",values);
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT position,probabilities,probability_hash,trained_through_ordinal,"
                +"model_available_at,feature_through_ordinal,feature_available_at,prepared_at,frozen_at,deadline_at "
                +"FROM r30_model_surface WHERE target_ordinal=? AND model_hash=? AND history_hash=? ORDER BY position LIMIT 11",
                new String[]{String.valueOf(ordinal),model,history})){
            while(c.moveToNext()){
                int p=c.getInt(0);byte[] packed=c.getBlob(1);
                require(p>=1&&p<=10&&(mask&(1<<p))==0&&packed!=null&&packed.length==80,"POSITION_SHAPE");
                ModelSurfaceProviderR30.Surface s=ModelSurfaceProviderR30.archived(model,history,StoreR27.unpack(packed),
                        ordinal,c.getLong(3),c.getLong(4),c.getLong(5),c.getLong(6),p,c.getLong(7),c.getLong(8),c.getLong(9));
                require(s.trainedThroughOrdinal==(Long)r.get("throughOrdinal")&&s.modelAvailableAt==(Long)r.get("availableAt")
                        &&s.frozenAt<=(Long)r.get("calledAt")&&freeze<s.deadlineAt&&s.deadlineAt==deadline
                        &&s.featureThroughOrdinal==ordinal-1&&(base==null||BoardNeuralR24.same(base,s))
                        &&s.probabilityHash.equals(c.getString(2)),"SURFACE_HASH_OR_CLOCK");
                base=s;
                if(p==position)require(probability.equals(s.probabilityHash),"CALL_SURFACE_DRIFT");
                String key="P"+p;
                hashes.put(key,s.probabilityHash);
                List<Double> vector=new ArrayList<>(10);
                for(double value:s.probabilities())vector.add(value);
                values.put(key,vector);
                mask|=1<<p;
            }
        }
        require((mask&(1<<position))!=0,"CALL_POSITION_MISSING");
        r.put("positionCount",Integer.bitCount(mask));r.put("completeSurface",mask==2046);
        if(mask!=2046)problem(r,"INCOMPLETE_TEN_POSITIONS");
    }
    /** Published optimizer steps remain visible even without a strategy call. */
    static void steps(SQLiteDatabase db,Map<String,Object> frame,String filter,long offset,int limit,boolean detail){
        boolean all=filter==null||filter.isEmpty();
        String from=" FROM r34_atomnet_optimizer_step g JOIN r31_atomnet_publication p ON p.publication_id=g.publication_id"
                +" AND p.state_hash=g.state_hash AND p.previous_state_hash=g.previous_state_hash AND p.dataset_hash=g.dataset_hash "
                +"WHERE p.status='PUBLISHED'"+(all?"":" AND (g.source_key=? OR p.publication_id=? OR p.model_hash=? OR g.dataset_hash=?)");
        List<String> args=new ArrayList<>();if(!all)args.addAll(Collections.nCopies(4,filter));
        long total;
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT COUNT(*)"+from,args.toArray(new String[0]))){
            require(c.moveToFirst(),"STEP_COUNT");total=c.getLong(0);
        }
        frame.put("publishedSteps",total);
        args.add(String.valueOf(limit));args.add(String.valueOf(offset));
        List<Object> recent=new ArrayList<>();
        try(Cursor c=BudgetedQueryR927.query(db,"SELECT g.publication_id,g.source_key,g.role,g.gradient_norm,"
                +"g.parameter_change,g.state_hash,p.model_hash,g.adam_step,g.dataset_hash,g.input_hash,g.batch_loss,"
                +"p.published_at,g.sample_count"+from+" ORDER BY g.recorded_at DESC,g.publication_id LIMIT ? OFFSET ?",
                args.toArray(new String[0]))){
            while(c.moveToNext()){
                Map<String,Object> row=point(c.getString(1),c.getDouble(4),c.getLong(12),"实际训练步 · 未据此认定被策略采用");
                row.put("publication",c.getString(0));row.put("trainingRole",c.getString(2));row.put("gradientNorm",c.getDouble(3));
                row.put("stateHash",c.getString(5));row.put("modelHash",c.getString(6));row.put("adamStep",c.getLong(7));
                row.put("datasetHash",c.getString(8));row.put("inputHash",c.getString(9));row.put("loss",c.getDouble(10));
                row.put("publishedAt",c.getLong(11));row.put("recordType","OPTIMIZER_STEP");
                recent.add(row);
            }
        }
        if(detail){
            frame.put("pageRows",recent.size());frame.put("pageOffset",offset);frame.put("totalRows",total);
            frame.put("moreOriginals",offset+recent.size()<total);points(frame).addAll(recent);
        }else frame.put("recentPublishedSteps",recent);
    }
    @SuppressWarnings("unchecked")
    static void project(Map<String,Object> f,List<Object> records){
        List<Object> edges=(List<Object>)f.get("edges"),out=points(f);
        if(records.isEmpty()&&f.get("recentPublishedSteps") instanceof List)
            records=new ArrayList<>((List<?>)f.get("recentPublishedSteps"));
        for(int i=0;i<records.size();i++){
            Map<String,Object> r=(Map<String,Object>)records.get(i);
            String id=(i+1)+" ",a=id+"训练",b=id+"权重",c=id+"概率面",d=id+"调用",e=id+"冻结",z=id+"观察结算";
            if("OPTIMIZER_STEP".equals(r.get("recordType"))){
                out.add(point(a,r.get("value"),((Number)r.get("n")).longValue(),
                        "训练步 "+r.get("adamStep")+" · 发布 "+r.get("publication")+" · 梯度范数 "+r.get("gradientNorm")));
                continue;
            }
            int start=out.size(),begin=edges.size();
            if(r.containsKey("transitionRun")){
                out.add(point(a,r.get("parameterChange"),(Long)r.get("trainingSamples"),
                        "Adam "+r.get("adamStep")+" · 梯度范数 "+r.get("gradientNorm")+" · 原始发布 "+r.get("publication")));
            }
            if(r.containsKey("weightsHash")){
                out.add(point(b,1,1,"模型 "+r.get("modelHash")+" · 权重 "+r.get("weightsHash")));
                if(r.containsKey("transitionRun"))ResearchProvenanceGraphR30R1.edge(f,a,b,"ACTUAL_OPTIMIZER_PARAMETER_HASH");
            }
            if(Boolean.TRUE.equals(r.get("readBack"))){
                out.add(point(c,r.get("positionCount"),10,"模型可复核位置数 · 原历史 "+r.get("historyHash")));
                out.add(point(d,r.get("position"),1,"策略 "+r.get("policy")+" · 原调用 "+r.get("callKey")));
                out.add(point(e,1,1,"目标 "+r.get("targetIssue")+" · 冻结 "+r.get("frozenAt")));
                ResearchProvenanceGraphR30R1.edge(f,b,c,"EXACT_MODEL_HASH");
                ResearchProvenanceGraphR30R1.edge(f,c,d,"EXACT_TARGET_POSITION_PROBABILITY");
                ResearchProvenanceGraphR30R1.edge(f,d,e,"EXACT_CALL_FREEZE");
                if(r.get("shadowHit")!=null){
                    out.add(point(z,r.get("shadowHit"),1,"研究观察结算时间 "+r.get("shadowSettledAt")+" · 无正式盈亏"));
                    ResearchProvenanceGraphR30R1.edge(f,e,z,"EXACT_SHADOW_RESULT");
                }else out.add(point(z,null,-1,"等待可核对的观察结算"));
            }
            if(r.get("firstMissing")!=null)out.add(point(id+"缺环",null,-1,r.get("firstMissing")+" · "+r.get("callKey")));
            for(int k=start;k<out.size();k++)((Map<String,Object>)out.get(k)).put("originalCallR24",r.get("callKey"));
            for(int k=begin;k<edges.size();k++)((Map<String,Object>)edges.get(k)).put("originalCallR24",r.get("callKey"));
        }
    }
}
