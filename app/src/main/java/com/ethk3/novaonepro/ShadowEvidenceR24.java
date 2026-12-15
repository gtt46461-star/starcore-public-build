package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.ShadowOrderingR24.*;

/** QF01. A single read statement over the retained owner ledgers. This
 * report has no candidate, trading, label-writing or training privileges.
 * A missing mirror is a visible gap, never a miss or an invented 30%. */
public final class ShadowEvidenceR24 {
    private static final int LIMIT=12000;
    private static final String SQL="SELECT "+LegacyHandoffR24.PERIOD_COLUMNS+
            // 26..34
            ",s.target_issue,s.base_issue,s.commit_at,s.deadline_at,s.settled,s.predictability,"+
            "s.position,s.n1,s.n2,"+
            // 35..44
            "s.n3,s.record_hash,s.snapshot_hash,s.history_hash,s.action_space_hash,"+
            "s.runtime_version,a.artifact_bundle_hash,a.cohort_id,v.domain_id,a.probability_owner,"+
            // 45..54
            "a.rank_owner,v.record_hash,s.bundle_hash,s.contract_hash,s.authorization_hash,a.decision_id,"+
            "o.settled_at,o.provenance_hash,o.record_hash,d.first_seen_at,"+
            // 55..57
            "CASE WHEN s.game_code=? AND s.decision_action='SHADOW' AND s.lane='SHADOW'"+
            " AND s.reject_code='MODEL_NOT_PROVEN' AND s.model_proven=0 AND s.selected_hit_p=-1"+
            " AND s.history_max_issue=s.base_issue AND s.pre_draw_frozen=1 AND s.request_at>0 AND s.request_at<=s.commit_at"+
            " AND v.game_code=s.game_code AND v.lane=s.lane AND v.decision_action=s.decision_action"+
            " AND v.reject_code=s.reject_code AND v.selected_hit_p=s.selected_hit_p AND v.predictability=s.predictability"+
            " AND v.position=s.position AND v.n1=s.n1 AND v.n2=s.n2 AND v.n3=s.n3"+
            " AND v.contract_hash=s.contract_hash AND v.bundle_hash=s.bundle_hash AND v.authorization_hash=s.authorization_hash"+
            " AND a.decision_id=v.decision_id AND a.record_hash=v.record_hash AND a.game_code=s.game_code"+
            " AND a.bundle_hash=s.bundle_hash AND a.contract_hash=s.contract_hash AND a.authorization_hash=s.authorization_hash"+
            " AND NOT EXISTS(SELECT 1 FROM "+DbHelper.TABLE_TRADES+" b WHERE b.target_issue=s.target_issue"+
            " AND b.action='BET' AND b.stat_scope='REAL_TRADE') THEN 1 ELSE 0 END,"+
            "CASE WHEN v.settled=1 AND v.settlement_hash=o.record_hash AND s.settlement_hash=o.record_hash"+
            " AND v.result=CASE s.hit_label WHEN 1 THEN 'HIT' ELSE 'MISS' END AND o.game_code=s.game_code"+
            " AND o.selected_hit_p=-1 AND o.brier=-1 AND o.prediction_created_at=s.commit_at AND o.base_issue=s.base_issue"+
            " AND o.strict_oos=1 AND o.pre_draw_frozen=1 AND o.position=s.position AND o.n1=s.n1 AND o.n2=s.n2 AND o.n3=s.n3"+
            " AND o.actual_number=s.actual_number AND s.actual_number=c.actual_number AND o.hit_label=s.hit_label"+
            " AND s.hit_label=c.hit_label AND o.settled_at=s.settled_at AND s.settled_at<=t.completed_at"+
            " AND d.dirty=0 AND d.draw_hash_v2=t.draw_hash AND t.draw_issue=s.target_issue"+
            " AND d.open_time=o.draw_open_time AND s.record_hash=c.predraw_record_hash THEN 1 ELSE 0 END,"+
            "CASE WHEN d.issue IS NULL AND o.target_issue IS NULL AND c.target_issue IS NULL AND v.settled=0 THEN 1 ELSE 0 END"+
            " FROM "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" s"+
            " LEFT JOIN "+V51Repository.SELECTED+" v ON v.target_issue=s.target_issue"+
            " LEFT JOIN "+V51Repository.AUTH+" a ON a.target_issue=s.target_issue AND a.decision_id=v.decision_id"+
            " LEFT JOIN "+DbHelper.TABLE_R35_OOS_LABEL+" o ON o.target_issue=s.target_issue"+
            " LEFT JOIN "+DrawDependencyInputCP12.SOURCE+" d ON d.issue=s.target_issue"+
            " LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" t ON t.target_issue=s.target_issue"+
            " LEFT JOIN "+DbHelper.TABLE_R906_ISSUE_CLOSURE+" c ON c.target_issue=s.target_issue"+
            " WHERE s.lane='SHADOW' OR s.decision_action='SHADOW' ORDER BY s.target_issue DESC LIMIT "+(LIMIT+1);

    public final int attempted,accepted,unknown;
    public final String first,last;
    public final List<Study> studies;
    public final Map<String,Integer> gaps;
    public final Map<String,List<String>> sourceVersions;
    public final Map<String,String> excluded;
    private ShadowEvidenceR24(int n,int unknown,String first,String last,List<Row> rows,Map<String,Long> opening,
            Map<String,List<String>> sources,Map<String,Integer> reasons,Map<String,String> rejected,CancellationSignal stop){
        attempted=n;accepted=rows.size();this.unknown=unknown;
        this.first=first;this.last=last;
        gaps=Collections.unmodifiableMap(reasons);sourceVersions=Collections.unmodifiableMap(sources);
        excluded=Collections.unmodifiableMap(rejected);
        if(accepted+excluded.size()!=attempted)throw new IllegalStateException("R24_SHADOW_POPULATION");
        studies=compare(rows,stop==null?null:stop::isCanceled,opening);
    }
    public Map<String,Object> details(){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("role","RETAINED_UNPROVEN_SHADOW_DEVELOPMENT");
        out.put("input","predictability");out.put("target","frozenPositionTop3Hit");
        out.put("attempted",attempted);out.put("verified",accepted);out.put("unversioned",unknown);
        out.put("first",first);out.put("last",last);out.put("gaps",gaps);out.put("excluded",excluded);
        out.put("canGrant",false);out.put("independentFuture",false);
        out.put("trainingCutoff",null);out.put("trainingCutoffReason","NOT_IN_R35_FROZEN_OWNER");
        out.put("calibrationVersion",null);out.put("calibrationReason",NO_PROBABILITY);
        out.put("dimensions",Arrays.asList("runtime","artifact","cohort","domain","probabilityOwner","rankOwner"));
        out.put("versions",sourceVersions);
        List<Object> data=new ArrayList<>();
        for(Study s:studies)data.add(s.details());
        out.put("studies",data);
        return out;
    }
    private static void require(boolean value,String reason){
        if(!value)throw new IllegalArgumentException(reason);
    }
    private static boolean sha(String value){return Batch2ContractCoreR926.isSha256(value);}
    private static Row row(Cursor c,Map<String,List<String>> versions){
        String target=c.getString(26),base=c.getString(27),original=c.getString(36),snapshot=c.getString(37),
                history=c.getString(38),space=c.getString(39),bundle=c.getString(47),contract=c.getString(48),
                auth=c.getString(49),decision=c.getString(50),artifact=c.getString(41);
        long commit=c.getLong(28),deadline=c.getLong(29);
        require(c.getInt(55)==1,"SELECTION_OR_ROLE");
        require(TargetIssueResolver.exact(base,target).valid&&commit>0&&commit<deadline,"LATE_OR_UNKNOWN_FREEZE");
        for(int col:new int[]{28,29,30,32,33,34,35})require(c.getType(col)==Cursor.FIELD_TYPE_INTEGER,"ORIGINAL_TYPE");
        int pos=c.getInt(32),a=c.getInt(33),b=c.getInt(34),d=c.getInt(35);
        require(pos>=1&&pos<=10&&DecisionGateEngine.b12K3(a,b,d),"ORIGINAL_ACTION");
        require((c.getType(31)==Cursor.FIELD_TYPE_FLOAT||c.getType(31)==Cursor.FIELD_TYPE_INTEGER)
                &&Double.isFinite(c.getDouble(31))&&c.getDouble(31)>=0&&c.getDouble(31)<=1,"RANK_MISSING");
        for(String h:new String[]{original,snapshot,history,space,bundle,contract,decision})
            require(sha(h),"ORIGINAL_HASH");
        require(V51ChecksumEngine.sha256("R36_SNAPSHOT|"+target+'|'+history+'|'+bundle+'|'+contract+'|'+space)
                .equals(c.getString(46)),"SELECTED_HASH");
        String[] wire=(auth==null?"":auth).split("\\|",-1);
        require(wire.length==8&&"V51AUTH".equals(wire[0])&&decision.equals(wire[1])&&contract.equals(wire[2])
                &&sha(wire[3])&&"SHADOW".equals(wire[4])&&"MODEL_NOT_PROVEN".equals(wire[5])
                &&V51AuthorizationCore.authorizationTime(auth)>0&&V51AuthorizationCore.authorizationTime(auth)<=commit
                &&sha(wire[7]),"AUTHORIZATION_WIRE");
        require(sha(artifact)&&V51ChecksumEngine.sha256("V51_DECISION|"+target+'|'+contract+'|'+artifact)
                .equals(decision),"PROGRAM_MISSING_OR_MISMATCHED");
        int hit=-1;long settled=0;
        if(c.getInt(30)==1){
            require(c.getInt(56)==1,"LABEL_OR_MIRROR");
            for(int col:new int[]{22,23,51,54})require(c.getType(col)==Cursor.FIELD_TYPE_INTEGER,"LABEL_TYPE");
            LegacyHandoffR24.Period paid;
            try{paid=new LegacyHandoffR24.Period(c);}
            catch(IllegalArgumentException|IllegalStateException bad){throw new IllegalArgumentException("CLOSURE_MISMATCH",bad);}
            catch(LegacyHandoffR24.Hold problem){throw new IllegalArgumentException("CLOSURE_MISSING",problem);}
            settled=c.getLong(51);hit=c.getInt(23);
            require(c.getString(53)!=null&&c.getString(53).equals(paid.expected)
                    &&FrozenFeedbackProofR335.observedLabelTime(paid.d.openTime,c.getLong(54),settled),"LABEL_TIME");
            FrozenFeedbackProofR335.verify(target,base,base,commit,deadline,paid.d.openTime,c.getLong(54),pos,
                    new int[]{a,b,d},paid.d.numbers,c.getInt(22),hit,original,snapshot,space,history,c.getString(13),
                    c.getString(52),paid.expected);
        }else require(c.getInt(30)==0&&c.getInt(57)==1,"PARTIAL_SETTLEMENT");
        var key=new ArrayList<String>();
        boolean named=true;
        StringBuilder identity=new StringBuilder("R24_R35_SELECTION|");
        for(int col=40;col<=45;col++){
            String value=c.getString(col);
            if(value==null||value.trim().isEmpty()||value.length()>256){named=false;break;}
            key.add(value);identity.append(value.length()).append(':').append(value);
        }
        String version=named?V51ChecksumEngine.sha256(identity.toString()):UNKNOWN;
        if(named)versions.put(version,Collections.unmodifiableList(key));
        String receipt=V51ChecksumEngine.sha256(original+'|'+snapshot+'|'+history+'|'+space+'|'+bundle+'|'+contract+
                '|'+auth+'|'+version+'|'+pos+'|'+a+'|'+b+'|'+d+'|'+c.getString(53)+'|'+c.getString(25));
        return new Row(target,version,receipt,commit,settled,c.getDouble(31),hit);
    }
    public static ShadowEvidenceR24 read(SQLiteDatabase db,CancellationSignal stop){
        int unknown=0,n=0;
        var opening=new HashMap<String,Long>();
        var versions=new TreeMap<String,List<String>>();
        var gaps=new TreeMap<String,Integer>();
        var excluded=new TreeMap<String,String>();
        var rows=new ArrayList<Row>();
        String first=null,last=null;
        try(Cursor c=db.rawQuery(SQL,new String[]{V51Repository.GAME_CODE},stop)){
            while(c.moveToNext()){
                if(stop!=null)stop.throwIfCanceled();
                if(++n>LIMIT)throw new IllegalStateException("R24_SHADOW_RETAINED_RANGE_TOO_WIDE");
                String target=c.getString(26);
                require(TargetIssueResolver.isValid(target)&&!target.equals(first),"DUPLICATE_OR_INVALID_TARGET");
                if(last==null)last=target;
                first=target;
                // An earlier broken row cannot silently move today's threshold
                // past a late settlement. An unknown time closes the day.
                opening.merge(target.substring(0,8),Math.max(0,c.getLong(28)),Math::min);
                try{
                    Row r=row(c,versions);
                    if(UNKNOWN.equals(r.version))unknown++;
                    rows.add(r);
                }catch(IllegalArgumentException invalid){
                    String reason=invalid.getMessage();
                    if(reason==null||!reason.matches("[A-Z0-9_]{1,80}"))reason="ORIGINAL_INVALID";
                    gaps.merge(reason,1,Integer::sum);excluded.put(target,reason);
                }
            }
        }
        return new ShadowEvidenceR24(n,unknown,first,last,rows,opening,versions,gaps,excluded,stop);
    }
}
