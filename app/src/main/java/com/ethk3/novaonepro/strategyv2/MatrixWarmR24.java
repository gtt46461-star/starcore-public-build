package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;

/**
 * Single owner: r27-live. An optional, one-use working set for the next
 * bounded data window. There are no speculative draws, no policy choices
 * and no writes here. Only the matrix input to the ordinary replay moves
 * off the critical path. The selector, risk gate, freeze, settlement and
 * all source guards still run in their original order.
 *
 * If the hot table is full, precompute from row 1, not row 0. Retaining
 * one extra historical training example in an optimizer would silently
 * change the deployed algorithm. A correction or even a change in a
 * visibility cut forces an ordinary cold evaluation.
 */
final class MatrixWarmR24 implements AutoCloseable {
    static final class Request {
        final Node node;
        final int position;
        final MatrixTurnsR24.Cost cost;
        Request(PolicySpecR27 p){node=p.ast;position=p.position;cost=new MatrixTurnsR24.Cost(p);}
    }
    private static boolean isolated(Node node){
        if(node.modelPositions!=0||"family".equals(node.op)||"model_surface".equals(node.op))return false;
        for(var child:node.kids)if(!isolated(child))return false;
        return true;
    }
    private static boolean destination(Node node){
        return ClockExchangeR24.joint(node.op)&&node.kids.length==(ClockExchangeR24.kind(node.op)?4:1)
                &&isolated(node.kids[0]);
    }
    private static boolean transport(Node node){
        return (ActionSetR24.transported(node.op)||AssignmentR24.OP.equals(node.op)||RelationalKernelR24.OP.equals(node.op)||PairedTransportR24.OP.equals(node.op))&&ActionSetR24.validate(node)==null&&isolated(node);
    }
    /** The two parents may be independently patched even when the draw
     * prefix is unchanged. Never commit a speculative parent or use a
     * digest in place of equality. Only the trained prefix is compared. */
    static final class TransportDraft implements AutoCloseable {
        final PolicyAstR27.ScopedScoresR31 left,right;
        final ActionSetR24.ReplayCursor cursor;
        static double[] copy(Node n,FeatureCacheR27 f,int position){
            try(var stream=PolicyAstR27.evalScopedR31(n,f,position)){
                var frozen=new double[f.data.size()*K];
                for(int i=0;i<frozen.length;i++){
                    if((i&1023)==0)CooperativeContinuationR26.poll();
                    frozen[i]=stream.at(i);
                }
                return frozen;
            }
        }
        TransportDraft(Request r,ReplayDatasetR27 prefix,FeatureCacheR27 frame,BooleanSupplier stop){
            var pair=CooperativeContinuationR26.inSpareTimeR24(stop,()->{
                try(var f=frame.shiftedWindowR24(prefix)){
                    double[] a=copy(r.node.kids[0],f,r.position);
                    double[] b=copy(r.node.kids[1],f,r.position);
                    CooperativeContinuationR26.poll();
                    return new double[][]{a,b};
                }
            });
            cursor=PairedTransportR24.OP.equals(r.node.op)
                    ?new PairedTransportR24.Cursor(r.node,prefix,r.position,prefix.size()+2,ActionSetR24.Cut.FULL,null)
                    :RelationalKernelR24.OP.equals(r.node.op)
                    ?new RelationalKernelR24.Cursor(r.node,prefix,r.position,prefix.size()+2,ActionSetR24.Cut.FULL,null)
                    :AssignmentR24.OP.equals(r.node.op)
                    ?new AssignmentR24.Cursor(r.node,prefix,r.position,prefix.size()+2,ActionSetR24.Cut.FULL,null)
                    :new InnovationTransportR24.Cursor(r.node,prefix,r.position,prefix.size()+2,
                    ActionSetR24.Cut.FULL,null,true);
            left=PolicyAstR27.ScopedScoresR31.legacy(pair[0]);
            right=PolicyAstR27.ScopedScoresR31.legacy(pair[1]);
        }
        boolean matches(PolicyAstR27.ScoreInputR31 a,PolicyAstR27.ScoreInputR31 b,int done){
            for(int i=0;i<done*K;i++){
                if((i&1023)==0)CooperativeContinuationR26.poll();
                if(Double.doubleToLongBits(left.at(i))!=Double.doubleToLongBits(a.at(i))
                        ||Double.doubleToLongBits(right.at(i))!=Double.doubleToLongBits(b.at(i)))return false;
            }
            return true;
        }
        @Override public void close(){left.close();right.close();}
    }
    static final class Draft implements AutoCloseable {
        final BoardFieldR24.Stream field;
        final BoardFieldR24.Tape sites;
        final TransportDraft joint;
        final MatrixPolicyR24 model;
        final RankDestinationR24 rank;
        final PathMarketR24.Prefix paths;
        final PolicyAstR27.ScopedScoresR31 base;
        final MemoryBudgetR31.Lease lease;
        final double[] values;
        final String formula;
        final int position;
        int done;
        Draft(Request r,ReplayDatasetR27 d,FeatureCacheR27 frame,MemoryBudgetR31.Lease allocation,
              BooleanSupplier stop){
            lease=allocation;formula=r.node.toString();position=r.position;
            values=new double[(d.size()+2)*K];Arrays.fill(values,Double.NaN);
            paths=OrthogonalPathR24.legal(r.node)?new PathMarketR24.Prefix(r.node,position,d):null;
            joint=transport(r.node)?new TransportDraft(r,d,frame,stop):null;
            field=BoardProgramR24.kind(r.node.op)?new BoardFieldR24.Stream(r.node,d):null;
            sites=field==null?null:new BoardFieldR24.Tape(d.size()+2);
            if(paths!=null||joint!=null||field!=null){
                model=null;rank=null;base=null;
            }else if(destination(r.node)){
                model=null;
                rank=new RankDestinationR24(r.node,position,RankDestinationR24.Cut.FULL,null);
                var raw=CooperativeContinuationR26.inSpareTimeR24(stop,()->{
                    try(var cache=frame.shiftedWindowR24(d);
                        var parent=PolicyAstR27.evalScopedR31(r.node.kids[0],cache,position)){
                        CooperativeContinuationR26.poll();
                        return parent.copyForPublicCaller();
                    }
                });
                base=PolicyAstR27.ScopedScoresR31.legacy(raw);
            }else{
                model=MatrixPolicyR24.prefix(r.node,d,r.position);
                rank=null;base=null;
            }
        }
        void advance(ReplayDatasetR27 d){
            if(field!=null)field.emit(sites,d.draws,done,values,true,false);
            else if(joint!=null)joint.cursor.step(done,d.draws,joint.left,joint.right,values);
            else if(paths!=null)paths.advance(done,values);
            else if(rank==null)model.step(done,values);
            else rank.step(d,base,d.draws,done,values);
            done++;
        }
        boolean sameParent(PolicyAstR27.ScoreInputR31 parent){
            if(rank==null)return parent==null;
            for(int i=0;i<done*K;i++){
                if((i&1023)==0)CooperativeContinuationR26.poll();
                if(Double.doubleToLongBits(base.at(i))!=Double.doubleToLongBits(parent.at(i)))return false;
            }
            return true;
        }
        void complete(ReplayDatasetR27 live,double[] dst,PolicyAstR27.ScoreInputR31 parent){
            require(done>0&&live.size()*K<=dst.length);
            if(field!=null){
                // bind() has compared every value, issue, provenance and
                // availability clock in the outgoing and incoming prefixes.
                require(field.next==done&&sites.position.length==live.size());
                field.d=live;
            }else if(paths!=null)paths.resume(live,done);
            else if(rank==null){
                require(done==model.clock.now+1);
                model.clock=model.clock.resumeMatrix(live);
            }
            System.arraycopy(values,0,dst,0,done*K);
            Arrays.fill(dst,done*K,dst.length,Double.NaN);
            for(int t=done;t<live.size();t++){
                if((t&15)==0)CooperativeContinuationR26.poll();
                if(field!=null)field.emit(sites,live.draws,t,dst,t+1<live.size(),t+1==live.size());
                else if(paths!=null)paths.advance(t,dst);
                else if(rank==null)model.step(t,dst);
                else rank.step(live,parent,live.draws,t,dst);
            }
            if(field!=null)sites.observations=field.consumed;
            if(model!=null)model.finish();
        }
        @Override public void close(){
            if(joint!=null)joint.close();
            if(base!=null)base.close();
            lease.close();
        }
    }
    private final Map<String,Draft> ready=new LinkedHashMap<>(),building=new LinkedHashMap<>();
    private final Map<String,Request> requests=new LinkedHashMap<>();
    private FeatureCacheR27 frame;
    private ReplayDatasetR27 actual,prefix;
    private MemoryBudgetR31.Lease inputLease;
    private String scope;
    private long spent;
    private BoardFieldR24.WindowCost windowCost;
    private volatile long staged,resumed,reused,misses,invalidated,denied;
    private volatile int lastSaved;
    private static void dispose(Map<String,Draft> drafts){
        for(Draft slot:drafts.values())slot.close();
        drafts.clear();
    }
    void releaseReady(){dispose(ready);}
    @Override public void close(){
        releaseReady();dispose(building);requests.clear();
        actual=null;prefix=null;frame=null;scope=null;spent=0;windowCost=null;
        if(inputLease!=null){inputLease.close();inputLease=null;}
    }
    static boolean extendsExactly(ReplayDatasetR27 prefix,ReplayDatasetR27 future){
        int n=prefix.size();
        if(n<1||future.size()!=n+2||prefix.legacyIdentityR31||future.legacyIdentityR31
                ||future.rejectedRows!=0||prefix.rejectedRows!=0||!future.causal.placeholder(n+1)
                ||prefix.causal.placeholder(n-1)||!future.provenanceRecordedR31[n]
                ||!future.consecutive(n+1,2))return false;
        for(int i=0;i<n;i++){
            if(!prefix.provenanceRecordedR31[i]||!future.provenanceRecordedR31[i]
                    ||prefix.ordinals[i]!=future.ordinals[i]||!prefix.issues[i].equals(future.issues[i])
                    ||prefix.openTimeR31[i]!=future.openTimeR31[i]||prefix.knownAtR31[i]!=future.knownAtR31[i]
                    ||!prefix.readerAbiR31[i].equals(future.readerAbiR31[i])
                    ||!prefix.knowledgeScopeR31[i].equals(future.knowledgeScopeR31[i])
                    ||prefix.causal.label(i)!=future.causal.label(i)
                    ||prefix.causal.before(i)!=future.causal.before(i)
                    ||!Arrays.equals(prefix.draws[i],future.draws[i]))return false;
        }
        return true;
    }
    void bind(ReplayDatasetR27 observed,FeatureCacheR27 next,String abiAndSchema){
        if(next==frame)return;
        releaseReady();
        if(!building.isEmpty()){
            if(frame!=null&&frame.memoryBudgetR31()==next.memoryBudgetR31()
                    &&scope!=null&&scope.equals(abiAndSchema)&&extendsExactly(prefix,next.data)){
                // Carry the very same delayed-disclosure heap and sufficient
                // statistics. Replaying full banks in the live call defeats
                // the purpose of staging a prefix off the critical path.
                for(Draft draft:building.values()){
                    if(draft.model==null)continue;
                    var archive=draft.model.scales.fragments.archive;
                    if(archive!=null)archive.extendChecked(prefix,next.data);
                }
                ready.putAll(building);building.clear();
            }else{invalidated+=building.size();dispose(building);}
        }
        requests.clear();prefix=null;spent=0;windowCost=null;
        // Retain the input reservation until all consumers finish.
        if(ready.isEmpty())releaseInput();
        frame=next;scope=abiAndSchema;actual=observed;
    }
    private void releaseInput(){
        if(inputLease!=null){inputLease.close();inputLease=null;}
    }
    private String key(PolicySpecR27 spec){
        return spec.position+"|"+spec.ast.toString();
    }
    // Invoked only after the existing live consumer has asked for this key.
    // Never fabricate a request for a formula the owner did not evaluate.
    void serving(PolicySpecR27 spec){
        Request r=requests.get(key(spec));
        if(r!=null)r.cost.first=true;
    }
    PolicyAstR27.ScopedScoresR31 input(PolicySpecR27 p,FeatureCacheR27 cache){
        if(p.ast.modelPositions!=0||cache!=frame||scope==null||(!(BoardProgramR24.root(p)&&BoardProgramR24.contract(p))&&!destination(p.ast)&&!transport(p.ast)&&!OrthogonalPathR24.legal(p.ast)&&(!head(p.ast.op)||!valid(p.ast)))||LearningStepsR24.measuring()
                ||!cache.data.causal.placeholder(cache.data.size()-1))
            return PolicyAstR27.evalRealtimeScopedR31(p.ast,cache,p.position);
        ReplayEvaluatorR27.checkEvolutionRangeR30(cache.data.size());
        String k=key(p);
        requests.putIfAbsent(k,new Request(p));
        Draft found=ready.remove(k);
        if(found==null||found.done==0){
            if(found!=null)found.close();
            misses++;lastSaved=0;
            return PolicyAstR27.evalRealtimeScopedR31(p.ast,cache,p.position);
        }
        if(found.joint!=null){
            try(Draft loan=found;
                var a=PolicyAstR27.evalRealtimeScopedR31(p.ast.kids[0],cache,p.position);
                var b=PolicyAstR27.evalRealtimeScopedR31(p.ast.kids[1],cache,p.position)){
                require(loan.position==p.position&&loan.formula.equals(p.ast.toString()));
                if(loan.joint.matches(a,b,loan.done)){
                    var scores=cache.scratchPoolR31().borrow(true);
                    boolean complete=false;
                    try{
                        scores.resumeTransportR24(loan,cache.data,a,b);
                        reused+=loan.done;lastSaved=loan.done;resumed++;
                        complete=true;return scores;
                    }finally{if(!complete)scores.close();}
                }
                invalidated++;misses++;lastSaved=0;
            }finally{if(ready.isEmpty())releaseInput();}
            return PolicyAstR27.evalRealtimeScopedR31(p.ast,cache,p.position);
        }
        try(Draft loan=found;
            var parent=loan.rank==null?null:PolicyAstR27.evalRealtimeScopedR31(p.ast.kids[0],cache,p.position)){
            require(loan.position==p.position&&loan.formula.equals(p.ast.toString()));
            if(!loan.sameParent(parent)){
                invalidated++;misses++;lastSaved=0;
                return PolicyAstR27.freshDestinationR24(p.ast,cache,p.position,parent);
            }
            var scores=cache.scratchPoolR31().borrow(true);
            boolean complete=false;
            try{
                scores.resumeMatrixR24(loan,cache.data,parent);
                reused+=loan.done;lastSaved=loan.done;resumed++;
                complete=true;return scores;
            }finally{if(!complete)scores.close();}
        }finally{if(ready.isEmpty())releaseInput();}
    }
    // Called only after all pending live owners have run. A partial
    // prefix is useful. Yield to the caller between short row groups.
    // Quotas govern optional work in this call, never family eligibility.
    int stage(long maxRows,BooleanSupplier stop){
        releaseReady();
        if(prefix==null)releaseInput();
        if(requests.isEmpty()||maxRows<=0||frame==null||scope==null
                ||actual==null||actual.legacyIdentityR31||actual.rejectedRows!=0
                ||actual.size()<10||actual.size()>RuntimeR27.DATASET_ROWS||stop.getAsBoolean())return 0;
        ReplayEvaluatorR27.checkEvolutionRangeR30(frame.data.size());
        var budget=frame.memoryBudgetR31();
        if(prefix==null){
            int n=Math.min(actual.size(),RuntimeR27.DATASET_ROWS-1);
            long cost=(2L<<20)+512L*n;
            var permit=budget.tryAcquire("live-matrix-window",MemoryBudgetR31.Kind.FEATURE_CACHE,
                    cost,()->Thread.currentThread().isInterrupted());
            if(!permit.acquired()){denied++;return 0;}
            inputLease=permit.lease;
            try{
                var source=actual.tail(n);
                prefix=source.withDraws(source.draws);
                spent=cost;
            }finally{if(prefix==null)releaseInput();}
        }
        int n=prefix.size(),done=0;

        var turns=new MatrixTurnsR24(requests,actual.ordinals[actual.size()-1]+1);
        while(done<maxRows){
            String k=turns.next();
            if(k==null)break;
            Draft draft=building.get(k);
            if(draft!=null&&draft.done==n){turns.close(0,false);continue;}
            if(stop.getAsBoolean())break;
            Node root=requests.get(k).node;
            long begin=System.nanoTime();
            boolean more=false;
            try{
                if(BoardProgramR24.kind(root.op)&&windowCost==null)
                    windowCost=new BoardFieldR24.WindowCost(prefix,n);
                long bytes=(BoardProgramR24.kind(root.op)?windowCost.bytes(root)+80L*(n+2):
                        transport(root)?ActionSetR24.bytes(root.op,n+2)+252L*(n+2):
                        destination(root)?RankDestinationR24.bytes(root)+160L*(n+2):
                        (OrthogonalPathR24.legal(root)?PathMarketR24.storage(root):MatrixPolicyR24.BYTES)
                                +80L*(n+2))+(512L<<10);
                if(draft==null){
                    // This is a cache, not a claim on critical-path capacity.
                    // A large blend can exceed the remaining cache allowance
                    // while a later single program still fits. Defer it
                    // only for this call and keep the other turns.
                    if(bytes>budget.heapLimitR24()/8-spent){denied++;continue;}
                    var admit=budget.tryAcquire("live-matrix-fit",MemoryBudgetR31.Kind.FEATURE_CACHE,
                            bytes,()->Thread.currentThread().isInterrupted());
                    if(!admit.acquired()){
                        denied++;
                        if(admit.reason==MemoryBudgetR31.WaitReason.DECLARED_CAPACITY)continue;
                        break;
                    }
                    boolean retained=false;
                    try{
                        draft=new Draft(requests.get(k),prefix,frame,admit.lease,stop);
                        building.put(k,draft);retained=true;spent+=bytes;
                    }catch(CooperativeContinuationR26.EndSpareR24 timeout){
                        denied++;break;
                    }catch(MemoryBudgetR31.CapacityWait pressure){
                        denied++;continue;
                    }finally{if(!retained)admit.lease.close();}
                }
                boolean clean=false;
                try{
                    int end=Math.min(n,draft.done+MatrixTurnsR24.PAGE);
                    while(draft.done<end&&done<maxRows){
                        if((done&7)==0){
                            CooperativeContinuationR26.poll();
                            if(stop.getAsBoolean()){clean=true;return done;}
                        }
                        draft.advance(prefix);
                        done++;staged++;
                    }
                    more=draft.done<n;
                    clean=true;
                }finally{
                    if(!clean){building.remove(k);draft.close();spent-=bytes;}
                }
            }finally{turns.close(System.nanoTime()-begin,more);}
        }
        if(building.isEmpty()){prefix=null;spent=0;windowCost=null;releaseInput();}
        return done;
    }
    Map<String,Object> snapshot(){
        var r=new LinkedHashMap<String,Object>();
        r.put("scope","VOLATILE_PREFIX_CACHE_ONLY");
        r.put("computedRows",staged);r.put("consumedRows",reused);r.put("lastReused",lastSaved);
        r.put("resumed",resumed);r.put("cold",misses);r.put("invalidated",invalidated);
        r.put("deferred",denied);
        return r;
    }
}
