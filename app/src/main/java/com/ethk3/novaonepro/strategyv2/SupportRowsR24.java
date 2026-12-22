package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DrawDependencyInputCP12.OriginalR24;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;

/** Dense chronological projection. Missing rows stay at their registered
 * offsets. No intersection of observed dates, no utility for an invalid arm. */
final class SupportRowsR24 {
    static final int LIMIT=64;
    static final String SQL=ClosedSegmentR24.ROWS.replace(" FROM r27_live_frozen f ",
            ",t.on_time,EXISTS(SELECT 1 FROM r30_pit_violation p WHERE p.policy_hash=f.policy_hash"+
            " AND p.target_ordinal=f.target_ordinal AND p.source='LIVE') FROM r27_live_frozen f ")+
            " WHERE f.policy_hash=? AND f.target_ordinal BETWEEN ? AND ? ORDER BY f.target_ordinal LIMIT 65";
    static final class Original {
        final FreezeReturnR24.Fact fact;
        final String state,proof,issue;
        final long ordinal;
        final int act,hit;
        final double utility;
        Original(Cursor c,FreezeReturnR24.Fact fact){
            this.fact=fact;
            RankedResultR24 f=fact.f;
            ordinal=f.ordinal;issue=f.issue;act=f.act;hit=f.hit;utility=c.getDouble(43);state=c.getString(44);
            proof=FreezeReturnR24.hash("R24_MATCHED_ROW_1",fact.freezeHash,fact.proof,fact.verdict.seal,
                    fact.verdict.input,c.getString(39),state,c.getLong(45),utility);
        }
        String behavior(){
            var f=fact.f;
            return act==1?f.pos+"/"+f.a+"/"+f.b+"/"+f.c:"HOLD";
        }
        double mass(){
            var f=fact.f;double[] p=StoreR27.unpack(f.raw);
            return Math.min(1,p[f.a-1]+p[f.b-1]+p[f.c-1]);
        }
    }
    final Original[] valid;
    final String[] gap;
    final long start,end;
    SupportRowsR24(SQLiteDatabase db,ClosedSegmentR24 prefix,long first,long through,
                   Map<String,OriginalR24> labels,PolicySpecR27 program){
        start=first;end=through;
        if(first<=0||through<first||through-first>=LIMIT)throw new IllegalArgumentException("R24_PAIR_PAGE_RANGE");
        valid=new Original[(int)(through-first+1)];gap=new String[valid.length];Arrays.fill(gap,"MISSING");
        if(prefix==null){Arrays.fill(gap,"PREFIX");return;}
        String id=prefix.experiment;
        int[] sites=BoardOriginalR24.sites(db,program,id,first,through);
        try(Cursor c=db.rawQuery(SQL,new String[]{id,String.valueOf(first),String.valueOf(through)})){
            int previous=-1;
            while(c.moveToNext()){
                CooperativeContinuationR26.poll();
                var f=new FreezeReturnR24.Fact(c);
                int i=(int)(f.f.ordinal-first);
                if(i<0||i>=gap.length||i<=previous){
                    Arrays.fill(gap,"DUPLICATE_OR_WRONG_ORDER");Arrays.fill(valid,null);return;
                }
                previous=i;
                gap[i]=sites[i]==0||f.f.pos!=sites[i]?"WRONG_POSITION":problem(c,prefix,f,labels.get(f.f.issue));
                if(gap[i]==null&&!legalHold(program,f))gap[i]="ABSTENTION_NOT_DECLARED";
                if(gap[i]==null)valid[i]=new Original(c,f);
            }
        }
    }
    static Map<String,OriginalR24> labels(SQLiteDatabase db,long first,long through){
        if(first<=0||through<first||through-first>=LIMIT)throw new IllegalArgumentException("R24_PAIR_PAGE_RANGE");
        List<String> issues=new ArrayList<>();
        for(long o=first;o<=through;o++)issues.add(TargetIssueResolver.fromSequenceOrdinalSU1(o));
        return new LiveInputR24(db).page(db,issues);
    }
    static boolean legalHold(PolicySpecR27 spec,FreezeReturnR24.Fact fact){
        if(fact.hold())return SetIntersectionPolicyR30.exact(spec);
        return fact.f.act==1||spec.rule!=PolicySpecR27.Rule.ALWAYS;
    }
    static String fields(Cursor c){
        if(c.getColumnCount()!=48)return "MISSING_FIELD";
        for(int i=0;i<c.getColumnCount();i++){
            if(c.isNull(i))return "MISSING_FIELD";
            switch(i){
                case 0:case 2:case 9:case 16:case 19:case 20:case 21:case 24:case 27:case 28:
                case 29:case 30:case 37:case 38:case 39:case 40:case 44:
                    if(c.getType(i)!=Cursor.FIELD_TYPE_STRING)return "TEXT";break;
                case 4:if(c.getType(i)!=Cursor.FIELD_TYPE_BLOB)return "PAYLOAD";break;
                case 43:if(c.getType(i)!=Cursor.FIELD_TYPE_FLOAT&&c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return "UTILITY";break;
                default:if(c.getType(i)!=Cursor.FIELD_TYPE_INTEGER)return "INTEGER";
            }
        }
        return null;
    }
    private static String problem(Cursor c,ClosedSegmentR24 s,FreezeReturnR24.Fact fact,OriginalR24 d){
        var f=fact.f;
        if(!f.wellTyped||!LiveInputR24.exact(f.issue,f.ordinal))return "WRONG_ISSUE";
        if(!fact.calendar||s.first!=fact.first||s.registered!=fact.registered||f.ordinal<fact.first)return "REGISTRATION";
        if("DEADLINE_MISSED".equals(fact.status))return "CONTROL_OR_POLICY_MISSED";
        String timing=fact.predraw();
        if(timing!=null)return timing;
        // Preserve separate timing and pending-label debts before inspecting
        // the complete receipt. Do not coerce NULL strings into valid seals.
        if(f.hit>=0&&fact.verdict!=null&&s.contains(f.ordinal)){
            String fields=fields(c);
            if(fields!=null)return fields;
        }
        if(c.getInt(46)!=1||c.getInt(47)!=0)return "PIT_OR_STAMP";
        if(fact.verdict!=null&&!"VALID".equals(fact.verdict.reason))return fact.verdict.reason;
        if(d==null)return "DRAW_ORIGINAL";
        if(f.hit<0||f.settled<=0||fact.verdict==null)return "PENDING_SETTLEMENT";
        if(!fact.same(d))return "INVALID_LABEL";
        if(!s.contains(f.ordinal))return "UNCONSUMED";
        if(c.isNull(39)||c.isNull(44))return "MISSING_RECEIPT";
        if(c.getLong(34)!=d.at(f.pos)||c.getLong(35)!=f.hit||c.getLong(41)!=f.act||
                c.getLong(42)!=(f.act==1?f.hit:-1)||!s.matches(fact,c))return "RECEIPT_SCORE";
        return null;
    }
}
