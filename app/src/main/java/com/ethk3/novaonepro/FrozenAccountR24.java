package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.*;
import static com.ethk3.novaonepro.FormulaAccountsR24.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** Statistical readback of R958 opportunities. One row per registered
 * model and period. No score, HOLD or unverified label is a payment.
 * No scheduling, model update, certificate or REAL writer is reachable. */
final class FrozenAccountR24 {
    private static final String PREFIX="algorithm:";
    private static final String OWNER=ResearchCaptureLedgerR932.TABLE;
    private final SQLiteDatabase db;
    private final CancellationSignal stop;
    private final Page page=new Page();
    private FrozenAccountR24(SQLiteDatabase database,CancellationSignal signal){
        db=database;stop=signal;
    }
    private Cursor query(String sql,String...args){
        stop.throwIfCanceled();
        return db.rawQuery(sql,args,stop);
    }
    private long scalar(String sql){
        try(Cursor c=query(sql)){
            if(!c.moveToFirst())throw new IllegalStateException("FROZEN_ACCOUNT_ABSENT");
            return c.getLong(0);
        }
    }
    static Page load(SQLiteDatabase db,CancellationSignal signal,long ceiling,String after,String only,String earlier){
        return new FrozenAccountR24(db,signal).read(ceiling,after,only,earlier);
    }
    private Page read(long ceiling,String after,String only,String earlier){
        long version=scalar("PRAGMA data_version");
        String[] required={OWNER,ResearchCaptureLedgerR932.EVENT,ResearchEvaluationRunR967.ALL,
                FrozenCandidateAdapterR958.PREDRAW,CandidateExecutionAuditR932.TABLE,
                DbHelper.TABLE_R36_SETTLEMENT_TASK,DbHelper.TABLE_R811_DRAW_CANONICAL,DrawDependencyInputCP12.SOURCE};
        for(String name:required)try(Cursor c=query("SELECT 1 FROM sqlite_master WHERE type IN ('table','view') AND name=?",name)){
            if(!c.moveToFirst()){page.status="等待来源 "+name;return page;}
        }
        page.ceiling=ceiling<0?scalar("SELECT coalesce(max(rowid),0) FROM "+OWNER):ceiling;
        List<String> ids=new ArrayList<>();
        String sql="SELECT DISTINCT candidate_key FROM "+OWNER+
                " WHERE candidate_key GLOB 'algorithm:R958-F-*' AND rowid<=? AND candidate_key"+
                (only.isEmpty()?">?":"=?")+" ORDER BY candidate_key LIMIT "+(PAGE+1);
        try(Cursor c=query(sql,""+page.ceiling,PREFIX+(only.isEmpty()?after:only))){
            while(c.moveToNext()){
                if(ids.size()==PAGE){page.next=ids.get(PAGE-1);break;}
                String key=c.getString(0);
                if(key.length()>160)throw new IllegalStateException("FROZEN_ACCOUNT_KEY");
                ids.add(key.substring(PREFIX.length()));
            }
        }
        for(String id:ids)page.items.add(readModel(id,earlier,!only.isEmpty()));
        if(scalar("PRAGMA data_version")!=version)throw new IllegalStateException("ACCOUNT_SOURCE_CHANGED");
        if(page.items.isEmpty())page.status=FormulaWindowR24.Domain.FROZEN.empty;
        return page;
    }

    // Drive the date range from the opportunity index, including unselected
    // rows. Restrict large execution receipts before entering CursorWindow.
    private static final String DATES=
        "SELECT o.target_issue,o.frozen,o.full1200,o.status,o.reason,o.record_hash,o.updated_at,"+
        "o.system_available,o.eligible,o.selected,o.execution_started,"+
        "p.record_hash,p.input_hash,p.position,p.n1,p.n2,p.n3,p.score,p.captured_at,"+
        "p.settled,p.hit,p.label_hash,p.settlement_hash,p.proof_error,"+
        "e.structural_hash,e.input_hash,e.base_issue,e.prediction_hash,e.ranking_hash,e.score_hash,"+
        "e.action_count,e.max_error,e.frozen_at,e.proof_hash,"+
        "CASE WHEN length(CAST(e.payload AS BLOB))<=262144 THEN e.payload END,"+
        "e.code_hash,e.schema_hash,e.atom_graph_hash FROM "+OWNER+" o "+
        "LEFT JOIN "+FrozenCandidateAdapterR958.PREDRAW+" p ON p.target_issue=o.target_issue AND p.candidate_id=? "+
        "LEFT JOIN "+CandidateExecutionAuditR932.TABLE+" e ON e.candidate_key=o.candidate_key AND e.target_issue=o.target_issue "+
        "WHERE o.candidate_key=? AND o.rowid<=? AND o.target_issue<? ORDER BY o.target_issue DESC LIMIT "+(FormulaWindowR24.LIMIT+1);

    private Item readModel(String id,String earlier,boolean detail){
        FrozenCandidateAdapterR958.Frozen model=null;
        try(Cursor c=query("SELECT candidate_id,learner_id,ast,model_payload,structural_hash,model_hash,"+
                "trained_until_issue,created_issue,run_hash,rule_hash,integrity_epoch,update_endpoint,created_at,source_artifact "+
                "FROM "+ResearchEvaluationRunR967.ALL+" WHERE candidate_id=? LIMIT 2",id)){
            if(c.moveToFirst()){
                try{
                    for(int col=0;col<14;col++)if(c.isNull(col))throw new IllegalArgumentException("MISSING_MODEL");
                    model=new FrozenCandidateAdapterR958.Frozen(c);
                    if((model.ast.formatVersion==3)==model.model.isLegacy())model=null;
                    else if(!model.model.isLegacy()){
                        var fitted=model.model.modern();
                        fitted.requireManifest(model.ast.graphSpec.manifest);
                        if(model.ast.family!=fitted.family||model.ast.graphSpec.modelKind!=fitted.kind
                                ||!model.trainedUntil.equals(fitted.trainedUntil))model=null;
                    }
                }
                catch(IllegalArgumentException|IllegalStateException bad){model=null;}
                if(c.moveToNext())model=null;
            }
        }
        Item item=new Item(FormulaWindowR24.Domain.FROZEN,id,id,null,model==null?"模型待核查":FrozenFormulaR24.title(model));
        String program=model==null?"":sha256(model.ast.canonical);
        item.note=model==null?"冻结模型原件缺失或身份不符，暂停计分":
                FrozenFormulaR24.outline(model)+"\n训练截至 "+model.trainedUntil+" · 冻结起点 "+model.createdIssue+"\n模型 "+model.modelHash+
                "\n计算图 "+program+"\n学习器 "+model.learner;
        ArrayDeque<Result> rows=new ArrayDeque<>();
        boolean more=false;
        try(Cursor c=query(DATES,id,PREFIX+id,""+page.ceiling,earlier.isEmpty()?"~":earlier)){
            while(c.moveToNext()){
                stop.throwIfCanceled();
                if(rows.size()==FormulaWindowR24.LIMIT){more=true;break;}
                String issue=c.getString(0);
                try{
                    require(model!=null&&TargetIssueResolver.isValid(issue));
                    rows.addFirst(check(c,issue,model,program,detail?item:null));
                }catch(Invalid|JSONException invalid){rows.addFirst(new Result(issue,State.REJECTED));}
            }
        }
        for(Result r:rows)r.apply(item.window);
        if(more)item.earlier=item.window.first;
        return item;
    }

    private static final class Invalid extends RuntimeException {}
    private static void require(boolean ok){if(!ok)throw new Invalid();}
    private static String digest(Cursor c,int column){
        String s=c.getString(column);
        require(c.getType(column)==Cursor.FIELD_TYPE_STRING&&CalibrationInputR24.hash(s));
        return s;
    }
    private static long number(Cursor c,int column){
        require(c.getType(column)==Cursor.FIELD_TYPE_INTEGER);
        return c.getLong(column);
    }
    private static int integer(Cursor c,int column){
        long n=number(c,column);
        require(n>=Integer.MIN_VALUE&&n<=Integer.MAX_VALUE);
        return (int)n;
    }
    private static double scalar(Cursor c,int column){
        int type=c.getType(column);
        require(type==Cursor.FIELD_TYPE_INTEGER||type==Cursor.FIELD_TYPE_FLOAT);
        double x=c.getDouble(column);
        require(Double.isFinite(x));
        return x;
    }
    private static void exact(JSONObject p,String key,Object value)throws JSONException{
        require(value!=null&&value.equals(p.get(key)));
    }
    private static void equalDouble(JSONObject p,String key,double expected)throws JSONException{
        Object n=p.get(key);
        require(n instanceof Number&&Double.compare(((Number)n).doubleValue(),expected)==0);
    }

    private Result check(Cursor c,String issue,FrozenCandidateAdapterR958.Frozen model,String program,Item detail)throws JSONException {
        String key=PREFIX+model.id;
        require(model.createdIssue.compareTo(issue)<=0&&model.trainedUntil.compareTo(issue)<0);
        if(integer(c,1)==0){
            require(integer(c,2)==0&&!"FROZEN".equals(c.getString(3))&&c.isNull(11)&&c.isNull(24));
            return new Result(issue,State.NO_FREEZE);
        }
        require(integer(c,1)==1&&integer(c,2)==1&&"FROZEN".equals(c.getString(3))&&"".equals(c.getString(23)));
        for(int i=7;i<=10;i++)require(integer(c,i)==1);
        String record=digest(c,5),input=digest(c,12),scoreHash=digest(c,29);
        String base=c.getString(26);
        int position=integer(c,13),a=integer(c,14),b=integer(c,15),d=integer(c,16);
        require(position==model.ast.position&&a<b&&b<d&&AppConfig.isValidPosition(position)&&DecisionGateEngine.b12K3(a,b,d)
                &&TargetIssueResolver.exact(base,issue).valid);
        int ordinal=K3ActionSpaceEngine.globalOrdinal(position,a,b,d);
        double score=scalar(c,17),error=scalar(c,31);
        require(score>=0&&score<=1&&error>=0&&error<=1e-12&&integer(c,30)==1200
                &&model.structure.equals(digest(c,24))&&record.equals(digest(c,11))&&record.equals(digest(c,27))
                &&input.equals(digest(c,25))
                &&record.equals(sha256("R958_FROZEN_PREDRAW|"+model.id+'|'+issue+'|'+input+'|'+scoreHash+'|'+ordinal)));
        long captured=number(c,18),frozen=number(c,32),recorded=number(c,6);
        require(model.createdAt>0&&captured>=model.createdAt&&frozen>=captured&&recorded>=frozen);
        String proof=digest(c,33),wire=c.getString(34);
        require(wire!=null&&proof.equals(sha256(wire)));
        JSONObject p=new JSONObject(wire);
        exact(p,"revision",CandidateExecutionAuditR932.REVISION);
        exact(p,"candidate_key",key);exact(p,"target_issue",issue);exact(p,"base_issue",base);
        exact(p,"prediction_hash",record);exact(p,"input_hash",input);exact(p,"structural_hash",model.structure);
        exact(p,"selected_ordinal",ordinal);exact(p,"selected_score_hex",Double.toHexString(score));
        equalDouble(p,"selected_score",score);equalDouble(p,"max_error",error);
        exact(p,"ranking_hash",digest(c,28));exact(p,"score_hash",scoreHash);
        exact(p,"program_hash",program);exact(p,"state_hash",model.modelHash);
        exact(p,"code_hash",digest(c,35));exact(p,"schema_hash",digest(c,36));exact(p,"atom_graph_hash",digest(c,37));
        exact(p,"action_count",1200);exact(p,"may_authorize_real",false);
        exact(p,"parity_scope","FULL1200_SERIALIZED_PROGRAM_STATE_REEXECUTION");
        String reason=c.getString(4);
        require(reason!=null);
        String event=sha256(issue+'|'+key+"|FROZEN|"+reason+'|'+record);
        try(Cursor e=query("SELECT at_ms FROM "+ResearchCaptureLedgerR932.EVENT+
                " WHERE event_hash=? AND target_issue=? AND candidate_key=? AND status='FROZEN' AND reason=? AND record_hash=?",
                event,issue,key,reason,record)){
            require(e.moveToFirst()&&number(e,0)==recorded&&!e.moveToNext());
        }
        int settled=integer(c,19),hit=integer(c,20);
        if(settled==0){
            require(hit==-1&&"".equals(c.getString(21))&&"".equals(c.getString(22)));
            return new Result(issue,State.PENDING);
        }
        require(settled==1);
        String label=digest(c,21),settlement=digest(c,22);
        int actual=outcome(issue,position,recorded,settlement);
        require(FormulaWindowR24.event(actual,a,b,d,hit)
                &&label.equals(sha256("R958_EVAL_LABEL|"+record+'|'+settlement+'|'+actual)));
        if(detail!=null&&model.ast.formatVersion==3)
            detail.origins.put(issue,new FrozenFormulaR24.Origin(model,issue,base,input,record,captured));
        return new Result(issue,hit==1?State.HIT:State.MISS,
                "位 "+position+" · "+a+" / "+b+" / "+d+" · 开 "+actual+" · "+(hit==1?"中":"未中")
                +"\n冻结凭据 "+proof+"\n结算凭据 "+settlement);
    }

    // Query one authoritative issue at a time. SOURCE prefers the hot draw
    // and uses its preserved dependency only after the hot copy is evicted.
    private int outcome(String issue,int position,long at,String settlement){
        try(Cursor c=query("SELECT d.open_time,d.first_seen_at,d.n1,d.n2,d.n3,d.n4,d.n5,d.n6,d.n7,d.n8,d.n9,d.n10,"+
                "d.dirty,d.draw_hash_v2,t.status,t.draw_issue,t.draw_hash,t.settlement_hash,t.completed_at,"+
                "a.status,a.canonical_draw_hash FROM "+DrawDependencyInputCP12.SOURCE+" d "+
                "JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=d.issue "+
                "JOIN "+DbHelper.TABLE_R811_DRAW_CANONICAL+" a ON a.target_issue=d.issue WHERE d.issue=? LIMIT 2",issue)){
            require(c.moveToFirst());
            Models.Draw draw=new Models.Draw();
            draw.issue=issue;draw.openTime=number(c,0);
            for(int i=0;i<10;i++)draw.numbers[i]=integer(c,i+2);
            require(draw.isValid()&&integer(c,12)==0&&at<draw.openTime&&at<number(c,1));
            String hash=DrawHashR36.sha256V2(draw);
            require(hash.equals(digest(c,13))&&"COMPLETED".equals(c.getString(14))
                    &&issue.equals(c.getString(15))&&hash.equals(digest(c,16))
                    &&settlement.equals(digest(c,17))&&number(c,18)>=draw.openTime
                    &&"CONFIRMED_CANONICAL_DRAW".equals(c.getString(19))
                    &&(hash.equals(digest(c,20))||DrawHashR36.sha256(draw).equals(digest(c,20)))
                    &&!c.moveToNext());
            return draw.getNumberAtPosition(position);
        }
    }

    private enum State { REJECTED, PENDING, NO_FREEZE, HIT, MISS }
    private static final class Result {
        final String issue,detail;
        final State state;
        Result(String issue,State s){this(issue,s,"");}
        Result(String issue,State s,String text){this.issue=issue;state=s;detail=text;}
        void apply(FormulaWindowR24 window){
            switch(state){
                case REJECTED:window.reject(issue);break;
                case PENDING:window.waitFor(issue);break;
                case NO_FREEZE:window.abstain(issue);break;
                case HIT:case MISS:window.settle(issue,state==State.HIT,null,detail);break;
            }
        }
    }
}
