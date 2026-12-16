package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.IOException;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationTrialR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.require;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;

/** A low hit rate motivates a falsifiable I14 comparison, never a claim
 * that intersection improves it. The worker uses the real, pinned R27
 * SELECT context, never HOLDOUT or an R26 model relabelled as an AST. */
final class StrictIntersectionR24 {
    static final int SHORT=8,LONG=32,PAGE=64;
    static final String DATA="r24_i14_selection",RUN="I14_SCORING",READY="WAIT_I14";
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DATA+"(trial TEXT,start INTEGER,stop INTEGER NOT NULL,"
                +"prior TEXT NOT NULL,payload TEXT NOT NULL,proof TEXT NOT NULL,created INTEGER NOT NULL,"
                +"PRIMARY KEY(trial,start),CHECK(stop>start AND stop-start<=64)) WITHOUT ROWID");
        for(String op:new String[]{"UPDATE","DELETE"})db.execSQL("CREATE TRIGGER IF NOT EXISTS "+DATA+"_"+op+
                " BEFORE "+op+" ON "+DATA+" BEGIN SELECT RAISE(ABORT,'R24_I14_TRACE_IMMUTABLE'); END");
    }
    private static PolicySpecR27 simple(int pos,String kind,int window){
        return new PolicySpecR27(PolicyAstR27.leaf(kind,pos,window),pos,PolicySpecR27.Rule.ALWAYS,0,1,1,
                false,0,0,new PolicySpecR27.Meta("I14","ONE_SOURCE_CONTROL",null,0,0,kind));
    }
    static class Arms {
        final PolicySpecR27 a,b,both;
        final ResearchHypothesisR31.Hypothesis h;
        final int pos;
        Arms(Original o){
            h=o.hypothesis("");
            require(LOW.equals(o.reason)&&h.supported(),"I14_DOMAIN");
            // The preregistered look fixes one target, independently of
            // build hashes. Never search positions or windows after scoring.
            pos=1+(o.look-1)%10;
            a=simple(pos,"freq",SHORT);b=simple(pos,"freqnb",LONG);
            both=SetIntersectionPolicyR30.spec(pos,SHORT,LONG,new PolicySpecR27.Meta("I14",
                    "STRICT_LAGGED_INTERSECTION",null,0,0,"Same target, abstain unless |A and B| = 3"));
        }
        String programs(){
            return JsonR27.write(Arrays.asList(a.fullJson(),b.fullJson(),both.fullJson()));
        }
        String protocol(int n,String provenance){
            Map<String,Object> protocol=new LinkedHashMap<>();
            protocol.put("hypothesis",h.json());protocol.put("target",pos);protocol.put("role",SplitR27.SELECT);
            protocol.put("parentRole","REVEALED_FAILED_LOOK");protocol.put("inherited",false);
            protocol.put("controlA","SAME_POSITION_FREQ_8");protocol.put("controlB","ADJACENT_POSITIONS_FREQ_32");
            protocol.put("budgetPerArm",n);protocol.put("reject","GAP_OR_SUPPORT_LT_300_OR_RATE_LE_NULL_OR_GAIN_LE_ZERO_VS_EITHER");
            protocol.put("sourceProvenance",provenance);
            return JsonR27.write(protocol);
        }
    }
    static final class Study extends Arms {
        final Contract t;
        Study(Original o,EvalContextR27 ctx,long revision){
            super(o);
            require(ctx.labels==ctx.data.draws,"I14_DOMAIN");
            int start=ctx.split.selectFrom,n=Math.min(ctx.split.selectSize(),Math.toIntExact(h.budgetUnits/3));
            require(n>=h.minimumSupport&&start>=LONG&&SplitR27.SELECT.equals(ctx.split.role(start+n-1)),"I14_SUPPORT");
            t=new Contract(o,R27,"FIXED_GRAPH_SELECT",h.id,ctx.data.datasetHash,revision,ctx.data.ordinals[start],
                    ctx.data.ordinals[start+n-1],ctx.data.openTimeR31[start],start,n,
                    programs(),protocol(n,ctx.data.provenanceHashR31));
        }
    }
    /** Fixed policy evaluation on one row. Uses the same AST, normalization,
     * K3 tie ordering, selector and PIT guard as ReplayEvaluatorR27. The three
     * programs have no fitted temperature, online bias or rolling selector. */
    static int action(PolicySpecR27 p,PolicyAstR27.ScoreInputR31 scores,ReplayDatasetR27 data,int i){
        double[] z=new double[10],prob=new double[10];
        if(!ReplayEvaluatorR27.standardizeScopedR31(scores,i,z))return 0;
        if(SetIntersectionPolicyR30.exact(p))scores.copyRow(i,prob);
        else ReplayEvaluatorR27.softmax(z,p.temperature,null,prob);
        int[] order=new int[10];
        ReplayEvaluatorR27.top3(prob,order);
        if(!new ReplayEvaluatorR27.SelectorStateR31(p).step(data.ordinals[i],
                prob[order[0]]+prob[order[1]]+prob[order[2]]))return 0;
        int[] k={order[0]+1,order[1]+1,order[2]+1};Arrays.sort(k);
        if(!ReplayEvaluatorR27.pitReplaySampleR30(p,data,i,k,prob))return -1;
        return 1<<order[0]|1<<order[1]|1<<order[2];
    }

    static final class Page {
        final int start,stop;
        final String prior,digest,payload;
        Page(Study s,EvalContextR27 ctx,int start,String prior){
            Contract t=s.t;
            require(start>=t.offset&&start<t.offset+t.n&&t.source.equals(ctx.data.datasetHash)
                    &&ctx.labels==ctx.data.draws,"I14_PAGE");
            this.start=start;this.stop=Math.min(start+PAGE,t.offset+t.n);this.prior=prior;
            List<Object> rows=new ArrayList<>();
            ReplayDatasetR27 data=ctx.data;
            ReplayEvaluatorR27.checkEvolutionRangeR30(stop);
            try(PolicyAstR27.ScopedScoresR31 a=ctx.borrowScoresR24(s.a,stop);
                PolicyAstR27.ScopedScoresR31 b=ctx.borrowScoresR24(s.b,stop);
                PolicyAstR27.ScopedScoresR31 both=ctx.borrowScoresR24(s.both,stop)){
                for(int i=start;i<stop;i++){
                    if((i&7)==0)CooperativeContinuationR26.poll();
                    int am=0,bm=0,m=0,truth=0;
                    long prev=data.knownAtR31[i-1],open=data.openTimeR31[i];
                    boolean usable=data.causal.label(i)&&data.causal.consecutive(i,LONG)&&prev>0&&prev<open
                            &&data.provenanceRecordedR31[i-1]&&data.provenanceRecordedR31[i];
                    if(usable){
                        Map<String,Object> support=SetIntersectionPolicyR30.support(s.both,ctx.cache,i);
                        am=action(s.a,a,data,i);bm=action(s.b,b,data,i);m=action(s.both,both,data,i);
                        if(am<=0||bm<=0||m<0)usable=false;
                        else{
                            int overlap=am&bm;
                            require(am==((Number)support.get("sourceAMask")).intValue()
                                    &&bm==((Number)support.get("sourceBMask")).intValue()
                                    &&m==(Integer.bitCount(overlap)==3?overlap:0),"I14_FABRICATED_ACTION");
                            truth=data.draws[i][s.both.position-1];
                        }
                    }
                    rows.add(Arrays.asList(data.ordinals[i],data.ordinals[i-1],prev,open,truth,am,bm,m,usable));
                }
            }
            payload=JsonR27.write(rows);
            digest=hash(t.proof,start,stop,prior,payload);
        }
    }
    static long ordinal(List<?> row,int i){
        Object x=row.get(i);
        require(x instanceof Long||x instanceof Integer,"I14_EXACT_INTEGER");
        return ((Number)x).longValue();
    }
    static int number(List<?> row,int i){
        long value=ordinal(row,i);
        require(value==(int)value,"I14_INTEGER_RANGE");
        return (int)value;
    }
    private static boolean validMask(int m){
        return m>0&&m<1024&&Integer.bitCount(m)==3;
    }
    static final class Progress {
        final Contract t;
        int cursor,gaps,holds,common,commonDelta;
        final int[] hits=new int[3],acts=new int[3];
        String head;
        Progress(Contract t){this.t=t;cursor=t.offset;head=t.proof;}
        void consume(List<?> row){
            require(row.size()==9&&row.get(8) instanceof Boolean,"I14_SHAPE");
            long target=t.first+(cursor-t.offset);
            require(cursor<t.offset+t.n&&ordinal(row,0)==target,"I14_TARGET");
            long prior=ordinal(row,1),known=ordinal(row,2),opened=ordinal(row,3);
            int y=number(row,4),a=number(row,5),b=number(row,6),both=number(row,7);
            if(Boolean.FALSE.equals(row.get(8))){
                require(y==0&&(a<=0||b<=0||both<0),"I14_GAP_LABEL");
                for(int m:new int[]{a,b,both})require(m==-1||m==0||validMask(m),"I14_GAP_MASK");
                cursor++;gaps++;return;
            }
            require(y>=1&&y<=10&&prior==target-1&&known>0&&known<opened
                    &&validMask(a)&&validMask(b)&&both==(Integer.bitCount(a&b)==3?a&b:0),"I14_ORIGINAL");
            cursor++;
            if(both==0)holds++;else{
                common++;
                int truth=1<<(y-1);
                commonDelta+=((both&truth)!=0?1:0)-((a&truth)!=0?1:0);
            }
            int[] masks={a,b,both};
            for(int i=0;i<3;i++)if(masks[i]!=0){
                acts[i]++;
                if((masks[i]&(1<<(y-1)))!=0)hits[i]++;
            }
        }
        void verify(int start,int stop,String prior,String payload,String proof){
            require(cursor==start&&cursor<t.offset+t.n&&head.equals(prior)&&payload!=null
                    &&payload.length()<=16384&&hash(t.proof,start,stop,prior,payload).equals(proof)
                    &&stop==Math.min(start+PAGE,t.offset+t.n),"I14_PAGE_HASH");
            Object decoded=JsonR27.parse(payload);
            require(decoded instanceof List&&((List<?>)decoded).size()==stop-start
                    &&payload.equals(JsonR27.write(decoded)),"I14_PAGE_SIZE");
            for(Object item:(List<?>)decoded){
                require(item instanceof List,"I14_ROW");consume((List<?>)item);
            }
            require(cursor==stop,"I14_PAGE_SIZE");
            head=proof;
        }
        long utility(int i){return 10L*hits[i]-3L*acts[i];}
        String state(){
            require(cursor==t.offset+t.n,"I14_UNFINISHED");
            if(gaps>0)return "INCOMPLETE_DEVELOPMENT";
            if(common<300)return "INSUFFICIENT_INTERSECTION_SUPPORT";
            if(utility(2)<=0||utility(2)<=Math.max(utility(0),utility(1)))return "TRAINED_NO_GAIN";
            return "WAIT_NEW_CONFIRMATION";
        }
        Map<String,Object> summary(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("role",SplitR27.SELECT);m.put("scoring","FIXED_GRAPH");m.put("truthRows",cursor-t.offset-gaps);
            m.put("gaps",gaps);m.put("holdsBelowThree",holds);m.put("commonActs",common);
            m.put("targetOrder",Arrays.asList("POSITION","NEIGHBORS","EXACT_INTERSECTION"));
            m.put("acts",Arrays.asList(acts[0],acts[1],acts[2]));m.put("hits",Arrays.asList(hits[0],hits[1],hits[2]));
            m.put("gainVsA",(utility(2)-utility(0))/(10.0*t.n));m.put("gainVsB",(utility(2)-utility(1))/(10.0*t.n));
            m.put("allOpportunityCount",t.n);m.put("commonGain",common==0?null:commonDelta/(double)common);
            m.put("commonRule","All three masks coincide whenever strict intersection acts");
            m.put("sealedTrace",head);m.put("futureInherited",false);
            return m;
        }
    }

    static Progress restored(SQLiteDatabase db,Contract t){
        Progress progress=new Progress(t);
        // A terminal or partial page must not hide a second suffix behind LIMIT.
        int pages=(t.n-1)/PAGE+1,seen=0;
        try(Cursor c=db.rawQuery("SELECT start,stop,prior,CASE WHEN length(CAST(payload AS BLOB))<=16384"
                +" THEN payload END,proof FROM "+DATA+" WHERE trial=? ORDER BY start LIMIT "+(pages+1),
                new String[]{t.id})){
            while(c.moveToNext()){
                require(++seen<=pages&&c.getType(0)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(0)==c.getInt(0)
                        &&c.getType(1)==Cursor.FIELD_TYPE_INTEGER&&c.getLong(1)==c.getInt(1)
                        &&c.getType(2)==Cursor.FIELD_TYPE_STRING&&c.getType(3)==Cursor.FIELD_TYPE_STRING
                        &&c.getType(4)==Cursor.FIELD_TYPE_STRING,"I14_STORED_PAGE");
                progress.verify(c.getInt(0),c.getInt(1),c.getString(2),c.getString(3),c.getString(4));
            }
        }
        return progress;
    }
    static final class Prepared {
        final ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        final int cursor;
        final String identity;
        Prepared(String prior){cursor=0;identity=prior;}
        Prepared(Contract t,int cursor){this.cursor=cursor;identity=hash(t.proof,cursor);}
    }
    static Prepared start(Study s,long at){
        Contract t=s.t;
        Prepared p=new Prepared(t,t.offset);
        p.b.guardBefore(db->{read(db,t.o.id,t.o.proof,READY);return 0;});
        t.append(p.b,at);
        p.b.guardAfter(db->{
            t.check(db);
            advance(db,t.o,READY,RUN,"THREE_FIXED_GRAPHS_NO_SCORE",t.hypothesis,t.id,at);
            return 0;
        });
        return p;
    }
    static Prepared score(SQLiteDatabase db,Study s,EvalContextR27 ctx,long at){
        Contract t=s.t;
        running(db,t,RUN);
        Progress progress=restored(db,t);
        Page page=new Page(s,ctx,progress.cursor,progress.head);
        progress.verify(page.start,page.stop,page.prior,page.payload,page.digest);
        Prepared p=new Prepared(t,page.stop);
        p.b.guardBefore(w->{
            running(w,t,RUN);
            try(Cursor c=w.rawQuery("SELECT stop,proof FROM "+DATA+" WHERE trial=? ORDER BY start DESC LIMIT 1",
                    new String[]{t.id})){
                if(c.moveToFirst())require(c.getInt(0)==page.start&&page.prior.equals(c.getString(1)),"I14_STALE_PAGE");
                else require(page.start==t.offset&&page.prior.equals(t.proof),"I14_MISSING_PREFIX");
            }
            return 0;
        });
        p.b.add("INSERT INTO "+DATA+" VALUES(?,?,?,?,?,?,?)",t.id,page.start,page.stop,page.prior,page.payload,page.digest,at);
        if(page.stop==t.offset+t.n){
            String state=progress.state();
            String summary=JsonR27.write(progress.summary());
            p.b.add("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?)",t.id,state,summary,hash(t.proof,state,summary),at);
            p.b.guardAfter(w->{
                advance(w,t.o,RUN,state,state.equals("WAIT_NEW_CONFIRMATION")?
                        "FRESH_SEALED_CONFIRMATION_REQUIRED":"NO_INHERITED_QUALIFICATION",t.hypothesis,t.id,at);
                return 0;
            });
        }
        return p;
    }
    /** An interrupted study belongs to its pin. Never concatenate traces
     * across revisions. A changed source must be independently re-registered. */
    static Prepared invalidate(Original o,String trial,String hypothesis,String oldProof,long at){
        Prepared p=new Prepared(oldProof);
        String reason="SOURCE_CHANGED_RETRY_WITH_NEW_PIN";
        p.b.guardBefore(w->{
            read(w,o.id,o.proof,RUN);
            try(Cursor c=w.rawQuery("SELECT 1 FROM "+WORK+" w JOIN "+PLAN+" t ON w.trial=t.id WHERE w.id=?"
                    +" AND w.trial=? AND w.hypothesis=? AND t.proof=?",new String[]{o.id,trial,hypothesis,oldProof})){
                require(c.moveToFirst(),"I14_STALE_REVISION");
            }
            return 0;
        });
        p.b.add("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?)",trial,reason,"{}",hash(oldProof,reason,"{}"),at);
        p.b.guardAfter(w->{advance(w,o,RUN,READY,reason,"","",at);return 0;});
        return p;
    }

    static Prepared nextPage(SQLiteDatabase db,EvalContextR27 ctx,long revision,long now)throws IOException{
        if(!installed(db)||ctx.labels!=ctx.data.draws||ctx.split.selectSize()<300||revision<0)return null;
        int i=ctx.split.selectFrom,n=Math.min(ctx.split.selectSize(),400);
        ReplayDatasetR27 data=ctx.data;
        try(Cursor c=db.rawQuery("SELECT w.id,w.trial,w.hypothesis,t.owner_proof,t.source,t.revision,t.proof,t.version"
                +" FROM "+WORK+" w JOIN "+PLAN+" t ON w.trial=t.id AND w.id=t.case_id WHERE w.status=?"
                +" ORDER BY w.last_change,w.id LIMIT 1",new String[]{RUN})){
            if(c.moveToFirst()){
                Original o=read(db,c.getString(0),c.getString(3),RUN);
                if(!data.datasetHash.equals(c.getString(4))||revision!=c.getLong(5)
                        ||!com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(c.getString(7)))
                    return invalidate(o,c.getString(1),c.getString(2),c.getString(6),now);
                return score(db,new Study(o,ctx,revision),ctx,now);
            }
        }
        if(i<LONG||!data.provenanceRecordedR31[i]||data.openTimeR31[i]<=0||data.openTimeR31[i+n-1]>=now
                ||data.ordinals[i+n-1]-data.ordinals[i]+1!=n)return null;
        Original o=next(db,READY,data.ordinals[i],data.openTimeR31[i]);
        if(o==null)return null;
        Study study=new Study(o,ctx,revision);
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+PLAN+" WHERE id=?",new String[]{study.t.id})){
            if(c.moveToFirst())return null;
        }
        return start(study,now);
    }
    static ResearchPoolR27.Outcome step(ResearchPoolR27.Worker w,EvalContextR27 ctx,long revision)throws Exception{
        Prepared p=nextPage(w.ro,ctx,revision,System.currentTimeMillis());
        if(p==null)return null;
        String dataset=ctx.data.datasetHash;
        p.b.guardBefore(db->{ResearchInputPinR30R1.require(db,dataset,revision);return 0;});
        try{RuntimeR27.submit(w,"RESEARCH_STUDY",p.b,false,p.identity);}
        catch(RuntimeException stale){
            if(ResearchStoreR30R1.stale(stale))return ResearchPoolR27.Outcome.idle("DEPENDENCY(RESEARCH_SOURCE_CHANGED_PREPARED_RETRY)",p.cursor,ctx.split.selectTo);
            throw stale;
        }
        return ResearchPoolR27.Outcome.progress(1,p.cursor);
    }
}
