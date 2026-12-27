package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.util.*;
import org.json.*;

/** Immutable engineering calendar. Scope belongs to the event producer.
 * A draw, a later settlement or the APK opening the report cannot assign
 * an unscoped attempt to a build. No selection or authority consumers. */
final class VersionWindowR35 {
    static final String KEY="versionCalendarR35",MEMBER="runtime-version-calendar-r35.json";
    static final String ORIGINAL="e60d20a39ad3fcd6173761779d892e885d47242a";
    private static final String ORIGINAL_RELEASE="85158ae5eda44168a1201c461ed60927cc3c5fde5c9802344d5a26268429f0d1";
    private static final String GAME=ReleaseManifestR926.GAME_CODE;
    private static final String S=RuntimeObservationScopeR341.EVENT_SCOPE,E=RuntimeEventLedgerR926.TABLE_EVENT;
    private static final String FORMAT="R35_VERSION_CALENDAR_1";
    private static final int WIDTH=120,ANCHORS=8192,MAX_EVENTS=16384;
    private static final String[] EVENTS={"requested","started","bound","canonical","rejected","expired","settled","learned"};
    private static final String[] LIVE={"engines","durable","settlementReturn","historyWait"};
    private static final String[] TICKETS={"submitted","paid","hit"};
    private static final String[] GROUPS={"original","rev35"};
    private VersionWindowR35(){}

    private static void check(ReportNativeCP4.Control control)throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted()||!control.shouldContinue())
            throw new InterruptedIOException("R35_WINDOW_CANCELLED");
    }
    private static void need(boolean ok,String code)throws IOException{
        if(!ok)throw new IOException("R35_VERSION_"+code);
    }
    private static String sha(String s){return V51ChecksumEngine.sha256(s);}
    private static String canonical(JSONObject json){return JsonR27.write(JsonR27.parse(json.toString()));}
    private static String token(String code){return RuntimeScenarioRecorderR341.redact(code);}
    private static String field(String payload,String key){
        String name=key+"=";
        int i=payload.startsWith(name)?0:payload.indexOf("|"+name)+1;
        if(i==0&&!payload.startsWith(name))return "";
        int start=i+name.length(),end=payload.indexOf('|',start);
        return payload.substring(start,end<0?payload.length():end);
    }
    private static final class Period {
        final JSONObject row=new JSONObject();
        final Set<String> requests=new HashSet<>(),commits=new HashSet<>();
        final Map<String,String> history=new HashMap<>(),records=new HashMap<>();
        final Set<String> settlements=new HashSet<>();
        int n,other,invalid;
        Period(String target)throws JSONException{row.put("target",target);}
        void event(Cursor c,String release,String commit,String database,long wall)throws JSONException{
            if(!release.equals(c.getString(12))||!commit.equals(c.getString(13))
                ||!database.equals(c.getString(14))||c.getLong(15)>wall||c.getLong(15)<=0){
                other++;return;
            }
            String target=c.getString(0),id=c.getString(1),epoch=c.getString(2),attempt=c.getString(3);
            String type=c.getString(4),stage=c.getString(5),payload=c.getString(7);
            if(type==null||stage==null||payload==null||attempt==null||epoch==null||c.isNull(9)
                    ||c.isNull(16)||c.isNull(18)||c.isNull(19)||c.getInt(17)>16384||!sha(payload).equals(c.getString(8))
                    ||!sha(GAME+'|'+target+'|'+epoch+'|'+attempt+'|'+type+'|'+stage+'|'+c.getInt(6)
                        +'|'+c.getString(8)+'|'+c.getString(9)).equals(id)
                    ||c.getLong(10)<=0||c.getLong(10)>wall||c.getString(16).isEmpty()
                    ||c.getString(18).isEmpty()||c.getLong(19)<0){
                invalid++;return;
            }
            n++;
            String key=epoch+"/"+attempt;
            switch(type){
                case "REQUESTED":
                    if(!row.has("requested")){
                        row.put("trigger",!c.isNull(11)&&c.getString(11).matches("[A-Za-z0-9_.]{1,96}")?c.getString(11):"OTHER").put("requestOrigin",id);
                        row.put("requestReason",token(field(payload,"reason_code")));
                    }
                    row.put("requested",true);requests.add(key);break;
                case "STARTED": row.put("started",true);break;
                case "HISTORY_BOUND":
                    row.put("bound",true);
                    history.put(key,field(payload,"request_hash")+"/"+field(payload,"history_hash"));break;
                case "CANONICAL":
                    row.put("canonical",true);
                    if(!commits.add(key))row.put("duplicateCanonical",true);
                    records.put(key,field(payload,"canonical_hash")+"/"+field(payload,"snapshot_hash")+"/"+field(payload,"history_hash"));
                    break;
                case "REJECTED":case "EXPIRED":
                    row.put(type.equals("REJECTED")?"rejected":"expired",true);
                    if(!row.has("firstReject"))row.put("firstReject",token(stage)).put("firstRejectionEvent",id);
                    break;
                case "SETTLED":
                    row.put("settled",true);settlements.add(field(payload,"settlement_hash")+"/"+field(payload,"draw_hash"));break;
                case "LEARNED":row.put("learned",true);break;
                default:break;
            }
        }
        JSONObject finish()throws JSONException{
            return row.put("events",n).put("otherOrUnscoped",other).put("invalid",invalid)
                .put("requests",requests.size()).put("canonicalAttempts",commits.size());
        }
    }
    private static final String KINDS="('REQUESTED','STARTED','HISTORY_BOUND','CANONICAL','REJECTED','EXPIRED','SETTLED','LEARNED')";
    private static final String EDGES="SELECT e.target_issue FROM (SELECT event_id FROM "+S+
            " WHERE release_id=? AND source_commit=? AND database_identity=? AND sample_wall_at<=? AND sample_wall_at>0"+
            " ORDER BY sample_wall_at DESC,rowid DESC LIMIT "+ANCHORS+") s CROSS JOIN "+E+" e WHERE e.event_id=s.event_id"+
            " AND e.game_code=? AND e.event_type IN "+KINDS;
    private static final String DETAILS="SELECT e.target_issue,e.event_id,e.epoch_id,e.attempt_id,e.event_type,e.stage,"+
            "e.state_rank,substr(e.payload_text,1,16384),e.payload_hash,e.dedup_key,e.created_at,e.source,"+
            "s.release_id,s.source_commit,s.database_identity,s.sample_wall_at,s.boot_id,length(e.payload_text),"+
            "s.process_epoch,s.sample_mono_at FROM "+E+" e LEFT JOIN "+S+" s ON s.event_id=e.event_id"+
            " WHERE e.game_code=? AND e.target_issue BETWEEN ? AND ? AND e.event_type IN "+KINDS+
            " ORDER BY e.target_issue,e.seq LIMIT "+(MAX_EVENTS+1);

    private static JSONObject filter(SQLiteDatabase db,RuntimeObservationScopeR341 scope,
            boolean live,ReportNativeCP4.Control control)throws Exception{
        String commit=live?scope.sourceCommit:ORIGINAL,release=live?scope.releaseId:ORIGINAL_RELEASE;
        JSONObject out=new JSONObject().put("commit",commit).put("release",release);
        if(live&&ORIGINAL.equals(commit))return out.put("state","NO_DISTINCT_REV35_BUILD");
        String first="",last="";int n=0;
        try{
            check(control);
            try(Cursor c=db.rawQuery(EDGES,new String[]{release,commit,scope.databaseIdentity,
                    Long.toString(scope.sampleWallAt),GAME})){
                while(c.moveToNext()){
                    if((n++&63)==0)check(control);
                    String t=c.getString(0);
                    if(!TargetIssueResolver.isValid(t))continue;
                    if(first.isEmpty()||first.compareTo(t)>0)first=t;
                    if(last.compareTo(t)<0)last=t;
                }
            }
            if(last.isEmpty()){
                // If non-analysis events fill the probe, absence has not been established.
                try(Cursor c=db.rawQuery("SELECT 1 FROM "+S+" WHERE release_id=? AND source_commit=? "+
                        "AND database_identity=? AND sample_wall_at<=? LIMIT 1 OFFSET "+(ANCHORS-1),
                        new String[]{release,commit,scope.databaseIdentity,Long.toString(scope.sampleWallAt)})){
                    if(c.moveToFirst())return out.put("state","ANCHOR_NOT_OBSERVABLE");
                }
                return out.put("state",n==0?"NO_SCOPED_EVENTS":"INVALID_CALENDAR");
            }
            TreeMap<String,Period> periods=new TreeMap<>();
            for(String t=last;periods.size()<WIDTH&&TargetIssueResolver.isValid(t)&&t.compareTo(first)>=0;
                    t=TargetIssueResolver.previous(t)){
                periods.put(t,new Period(t));
                if(t.equals(first))break;
            }
            first=periods.firstKey();
            int events=0;
            check(control);
            try(Cursor c=db.rawQuery(DETAILS,new String[]{GAME,first,last})){
                while(c.moveToNext()){
                    if((events++&31)==0)check(control);
                    if(events>MAX_EVENTS)return out.put("state","EVENT_LIMIT_EXCEEDED");
                    Period p=periods.get(c.getString(0));
                    if(p!=null)p.event(c,release,commit,scope.databaseIdentity,scope.sampleWallAt);
                }
            }
            if(live)proofs(db,periods,new String[]{first,last},out,control);
            for(Period p:periods.values())if(!p.commits.isEmpty()){
                check(control);
                try{ticket(db,p);}
                catch(OperationCanceledException cancelled){throw cancelled;}
                catch(SQLiteException unavailable){check(control);p.row.put("ticketState","READ_ERROR");}
            }
            JSONArray rows=new JSONArray();
            for(Period period:periods.values())rows.put(period.finish());
            return out.put("state","OBSERVED").put("rows",rows);
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(SQLiteException failure){
            check(control);
            return out.put("state","READ_ERROR").put("errorType",failure.getClass().getSimpleName());
        }
    }

    // A canonical event alone does not measure durable return. Cross-read the
    // original request, seal, B05 products, canonical, transaction and ACK.
    private static final String RETURN="SELECT b.target,b.base,b.generation,b.request_hash,b.history_hash,b.planned,"+
        "b.received,b.frozen_at,b.cutoff,b.deadline,b.depth,b.source_hash,b.stop_reason,b.gap,"+
        "i.canonical,i.snapshot,i.decision,a.status,a.read_at,"+
        "(SELECT CASE WHEN count(*)=5 AND count(DISTINCT group_id)=5 AND count(DISTINCT feature_contract)=1"+
        " THEN 1 ELSE 0 END FROM "+EngineEvidenceR35.TABLE+" g WHERE g.target=b.target AND g.generation=b.generation"+
        " AND g.request_hash=b.request_hash AND g.history_hash=b.history_hash AND g.valid=1 AND length(g.checksum)=64"+
        " AND length(g.feature_contract)=64 AND g.observed_at BETWEEN b.frozen_at AND b.deadline),"+
        "CASE WHEN o.record_hash IS NOT NULL AND x.transaction_hash IS NOT NULL AND q.canonical_hash=i.canonical"+
        " AND i.body_at BETWEEN b.frozen_at AND a.end_wall AND a.read_at<=b.deadline AND a.read_mono<=i.stop_mono"+
        " AND a.end_wall<=a.returned AND a.returned<=a.read_at AND a.end_mono<=a.returned_mono"+
        " AND a.returned_mono<=a.read_mono THEN 1 ELSE 0 END,o.position,o.n1,o.n2,o.n3"+
        " FROM "+AnalysisSealR35.TABLE+" b JOIN "+DbHelper.TABLE_R36_ANALYSIS_REQUEST+" q"+
        " ON q.target_issue=b.target AND q.request_hash=b.request_hash AND q.history_hash=b.history_hash"+
        " AND q.generation=b.generation AND q.base_issue=b.base AND q.request_at=b.request_at"+
        " LEFT JOIN "+CanonicalAckR35.INTENT+" i ON i.target=b.target AND i.boot=b.boot AND i.bundle=b.bundle"+
        " LEFT JOIN "+CanonicalAckR35.ACK+" a ON a.target=i.target AND a.boot=i.boot AND a.canonical=i.canonical"+
        " LEFT JOIN "+DbHelper.TABLE_B03_TRANSACTION_AUDIT+" x ON x.idempotency_key=i.tx_key AND x.transaction_hash=i.tx_hash"+
        " AND x.operation='R36_CANONICAL' AND x.status='COMMITTED' AND x.target_issue=i.target"+
        " LEFT JOIN "+DbHelper.TABLE_R35_SHADOW_OBSERVATION+" o ON o.target_issue=i.target AND o.base_issue=b.base"+
        " AND o.authorization_hash=i.authorization AND o.record_hash=i.canonical AND o.history_hash=b.history_hash"+
        " AND o.bundle_hash=i.bundle AND o.snapshot_hash=i.snapshot AND o.decision_action=i.decision AND o.pre_draw_frozen=1"+
        " WHERE b.target BETWEEN ? AND ? ORDER BY b.target LIMIT 121";
    private static void confirmed(Period p,Cursor c)throws JSONException{
        if(p==null||c.getString(3).length()!=64)return;
        String key=c.getLong(2)+"/"+c.getString(3).substring(0,24)+"-"+c.getLong(2);
        if(!p.requests.contains(key)||!(c.getString(3)+"/"+c.getString(4)).equals(p.history.get(key)))return;
        JSONObject r=p.row;
        long planned=c.getLong(5),frozen=c.getLong(7);
        if(!TargetIssueResolver.exact(c.getString(1),c.getString(0)).valid||planned!=StageClock.due(c.getString(1))
                ||c.getLong(6)<planned||c.getLong(6)>=frozen||frozen>c.getLong(8)||c.getLong(8)>planned+4000
                ||c.getLong(9)!=c.getLong(8)+1000||c.getInt(10)<24||c.getInt(10)>240){
            r.put("conflict","INVALID_SEAL");return;
        }
        r.put("depth",c.getInt(10)).put("sourceHash",c.getString(11)).put("inputHash",c.getString(4))
            .put("planned",planned).put("receivedMs",c.getLong(6)-planned).put("frozenMs",frozen-planned)
            .put("inputEnd",token(c.getString(12))).put("engines",c.getInt(19)==1);
        if(TargetIssueResolver.isValid(c.getString(13)))r.put("gap",c.getString(13));
        if(c.isNull(14))return;
        if(p.commits.size()!=1||r.optBoolean("duplicateCanonical")
                ||!(c.getString(14)+"/"+c.getString(15)+"/"+c.getString(4)).equals(p.records.get(key))){
            r.put("conflict","AMBIGUOUS_OR_UNBOUND_CANONICAL");return;
        }
        r.put("record",c.getString(14)).put("decision",token(c.getString(16)));
        if(c.isNull(17))return;
        r.put("returnStatus",token(c.getString(17)));
        if(!CanonicalAckR35.DURABLE.equals(c.getString(17)))return;
        if(!r.getBoolean("engines")||c.getInt(20)!=1){r.put("conflict","DURABLE_CHAIN_BROKEN");return;}
        r.put("durable",true).put("durableMs",c.getLong(18)-planned);
        if("BET".equals(c.getString(16))){
            int pos=c.getInt(21),a=c.getInt(22),b=c.getInt(23),d=c.getInt(24);
            if(pos>=1&&pos<=10&&a>=1&&d<=10&&a<b&&b<d)
                r.put("position",pos).put("k3",new JSONArray().put(a).put(b).put(d));
            else r.put("conflict","INVALID_K3");
        }
    }
    private interface Reader {void accept(Period p,Cursor c)throws JSONException;}
    private static void read(SQLiteDatabase db,Map<String,Period> periods,String sql,String[] range,String section,
                JSONObject out,ReportNativeCP4.Control control,Reader reader)throws Exception{
        check(control);
        try(Cursor c=db.rawQuery(sql,range)){
            int n=0;
            while(c.moveToNext()){
                if((n++&15)==0)check(control);
                if(n>WIDTH){out.put(section,"AMBIGUOUS_ROWS");return;}
                Period p=periods.get(c.getString(0));
                if(p!=null)reader.accept(p,c);
            }
            out.put(section,"READ");
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(SQLiteException failure){check(control);out.put(section,"READ_ERROR");}
    }
    private static void proofs(SQLiteDatabase db,Map<String,Period> periods,String[] range,
            JSONObject out,ReportNativeCP4.Control control)throws Exception{
        read(db,periods,RETURN,range,"commitProof",out,control,VersionWindowR35::confirmed);
        read(db,periods,"SELECT target,disposition,depth,gap,claim,generation,request_hash FROM "+AnalysisAttemptsR35.TABLE+
                " a WHERE target BETWEEN ? AND ? AND claim=(SELECT min(claim) FROM "+AnalysisAttemptsR35.TABLE+
                " b WHERE b.target=a.target AND b.generation=a.generation AND b.request_hash=a.request_hash"+
                " AND b.disposition='WAIT_HISTORY') ORDER BY target LIMIT 121",range,"waitProof",out,control,(p,c)->{
            String hash=c.getString(6);
            if(hash==null||hash.length()!=64||!p.requests.contains(c.getLong(5)+"/"+hash.substring(0,24)+"-"+c.getLong(5)))return;
            p.row.put("historyWait",true).put("waitDepth",c.getInt(2)).put("waitClaim",c.getInt(4));
            if(TargetIssueResolver.isValid(c.getString(3)))p.row.put("waitGap",c.getString(3));
        });
        read(db,periods,"SELECT target,revision,draw_hash,kind,returned,first_seen FROM "+SettlementReceiptR35.TABLE+
                " WHERE target BETWEEN ? AND ? ORDER BY target LIMIT 121",range,"settlementProof",out,control,(p,c)->{
            if(!p.settlements.contains(c.getString(1)+"/"+c.getString(2)))return;
            if(p.row.has("settlementKind")){
                p.row.remove("settlementReturn");p.row.remove("settlementMs");p.row.put("settlementKind","MULTIPLE_REVISIONS");return;
            }
            p.row.put("settlementKind",token(c.getString(3)));
            if("RETURN_OBSERVED".equals(c.getString(3))&&c.getLong(4)>=c.getLong(5))
                p.row.put("settlementReturn",true).put("settlementMs",c.getLong(4)-c.getLong(5));
        });
    }

    /** Independent read of the original trade, not a projection of decision_action.
     * Even an exact ticket with a missing return remains in the outcome denominator. */
    private static void ticket(SQLiteDatabase db,Period p)throws JSONException{
        JSONObject r=p.row;
        String target=r.getString("target");
        TradeHistoryR24.Verdict v=TradeHistoryR24.read(db,target);
        r.put("ticketState",v.state.name());
        if(!v.exact()){
            if("BET".equals(r.optString("decision"))||v.state==TradeHistoryR24.State.UNKNOWN||
                    v.state==TradeHistoryR24.State.INVALID||v.state==TradeHistoryR24.State.LEGACY)
                r.put("ticketUnknown",token(v.reason));
            return;
        }
        FrozenTradeR24 t=v.origin;
        String record=p.records.size()==1?p.records.values().iterator().next():"";
        if(!record.startsWith(t.record+"/")||!record.endsWith("/"+t.history)||r.optBoolean("duplicateCanonical")){
            r.put("ticketUnknown","TICKET_CANONICAL_CONFLICT");return;
        }
        r.put("submitted",true).put("trade",t.trade).put("route",t.route.name())
            .put("position",t.position).put("k3",new JSONArray().put(t.n1).put(t.n2).put(t.n3));
        try(Cursor c=db.rawQuery("SELECT "+ExposureResultR24.COLUMNS+" FROM "+ExposureResultR24.TABLE+
                " WHERE target_issue=?",new String[]{target})){
            if(!c.moveToFirst()){r.put("outcome","NO_SETTLEMENT_ORIGINAL");return;}
            ExposureResultR24 result=new ExposureResultR24(c);
            if(!result.valid()||c.moveToNext()||result.id!=t.trade||!result.proof.equals(t.proof)
                    ||!result.version.equals(t.version)||!result.grant.equals(t.grant)||result.generation!=t.generation
                    ||!result.certificate.equals(t.certificate)||!result.model.equals(t.model)
                    ||result.position!=t.position||result.a!=t.n1||result.b!=t.n2||result.c!=t.n3){
                r.put("outcome","SETTLEMENT_CONFLICT");return;
            }
            r.put("paid",true).put("hit",result.hit==1).put("outcomeSeal",result.seal);
        }
    }
    private static void count(JSONObject totals,String key)throws JSONException{
        totals.put(key,totals.optInt(key)+1);
    }
    private static JSONObject aggregate(JSONObject filter,boolean live)throws Exception{
        JSONObject m=new JSONObject().put("release",filter.getString("release"))
                .put("commit",filter.getString("commit")).put("state",filter.getString("state"));
        String state=filter.getString("state");
        if(!"OBSERVED".equals(state)){
            if("NO_SCOPED_EVENTS".equals(state))m.put("calendar",0);
            else if(filter.has("errorType"))m.put("errorType",filter.getString("errorType"));
            return m;
        }
        JSONArray rows=filter.getJSONArray("rows");
        need(rows.length()>0&&rows.length()<=WIDTH,"ROW_COUNT");
        m.put("calendar",rows.length()).put("gaps",0).put("invalid",0).put("conflicts",0)
            .put("otherOrUnscoped",0).put("ticketUnknown",0).put("requests",0);
        for(String k:EVENTS)m.put(k,0);
        for(String k:TICKETS)m.put(k,0);
        for(String k:LIVE){
            String source="historyWait".equals(k)?"waitProof":"settlementReturn".equals(k)?"settlementProof":"commitProof";
            String proof=live?filter.getString(source):"NOT_INSTRUMENTED";
            m.put(source,proof);
            if("READ".equals(proof))m.put(k,0);
        }
        String previous="";
        for(int i=0;i<rows.length();i++){
            JSONObject r=rows.getJSONObject(i);
            String target=r.getString("target");
            need(TargetIssueResolver.isValid(target)&&(i==0||TargetIssueResolver.exact(previous,target).valid),"SEQUENCE");
            if(i==0)m.put("first",target);
            previous=target;
            if(r.getInt("events")==0)count(m,"gaps");
            for(String k:new String[]{"invalid","otherOrUnscoped","requests"})
                m.put(k,m.getInt(k)+r.getInt(k));
            if(r.has("ticketUnknown")||"READ_ERROR".equals(r.optString("ticketState")))count(m,"ticketUnknown");
            if(r.has("conflict")||r.optBoolean("duplicateCanonical")||"SETTLEMENT_CONFLICT".equals(r.optString("outcome")))count(m,"conflicts");
            for(String k:EVENTS)if(r.optBoolean(k))count(m,k);
            for(String k:TICKETS)if(r.optBoolean(k))count(m,k);
            for(String k:LIVE)if(m.has(k)&&r.optBoolean(k))count(m,k);
            need(!r.optBoolean("durable")||(r.optBoolean("engines")&&r.optBoolean("canonical")&&r.optBoolean("bound")
                    &&r.optBoolean("requested")&&r.getLong("durableMs")>=r.getLong("frozenMs")&&r.getLong("durableMs")<=5000),"ACK");
            need(!r.optBoolean("paid")||r.optBoolean("submitted"),"PAID");
            need(!r.optBoolean("hit")||r.optBoolean("paid"),"HIT");
            if(!m.has("firstReject")&&r.has("firstReject"))
                m.put("firstReject",r.getString("firstReject")).put("firstRejectedTarget",target);
            if(r.has("depth"))m.put("lastInput",target).put("depth",r.getInt("depth")).put("inputEnd",r.getString("inputEnd"));
            if(r.has("trigger"))m.put("lastTrigger",r.getString("trigger")).put("triggerIssue",target);
            if(r.has("frozenMs"))m.put("maxFrozenMs",Math.max(m.optLong("maxFrozenMs"),r.getLong("frozenMs")));
            if(r.has("durableMs"))m.put("maxDurableMs",Math.max(m.optLong("maxDurableMs"),r.getLong("durableMs")));
            if(r.has("settlementMs"))m.put("maxSettlementMs",Math.max(m.optLong("maxSettlementMs"),r.getLong("settlementMs")));
        }
        int pending=m.getInt("submitted")-m.getInt("paid");
        m.put("last",previous).put("pending",pending).put("hitLower",m.getInt("hit")).put("hitUpper",m.getInt("hit")+pending);
        return m;
    }
    private static JSONObject summarize(JSONObject full)throws Exception{
        JSONObject summary=new JSONObject().put("format",FORMAT).put("snapshot",full.getString("snapshot"))
                .put("asOf",full.getLong("asOf")).put("database",full.getString("database"));
        for(String key:GROUPS)summary.put(key,aggregate(full.getJSONObject(key),key.equals("rev35")));
        return summary;
    }
    static JSONObject capture(SQLiteDatabase db,RuntimeObservationScopeR341 scope,
            ReportNativeCP4.Control control)throws Exception{
        check(control);
        need(db.isReadOnly()&&scope.scopeKind==RuntimeObservationScopeR341.Kind.SQL_SNAPSHOT
                &&scope.identified()&&scope.sqlWatermark!=null&&scope.sqlWatermark.matches("[a-f0-9]{64}")
                &&scope.databaseIdentity.equals(RuntimeObservationScopeR341.databaseIdentity(db)),"SNAPSHOT_SCOPE");
        JSONObject full=new JSONObject().put("format",FORMAT).put("database",scope.databaseIdentity)
                .put("snapshot",scope.sqlWatermark).put("asOf",scope.sampleWallAt)
                .put("bounds","UP_TO_120_CONTIGUOUS_TARGETS_WITHIN_LATEST_8192_ORIGIN_EVENTS")
                .put("datasetRole","DIAGNOSTIC_ONLY").put("canGrant",false);
        for(String key:GROUPS)full.put(key,filter(db,scope,key.equals("rev35"),control));
        check(control);
        return full.put("summary",summarize(full));
    }
    static JSONObject reopen(File job,JSONObject descriptor,String snapshot,String commit,
                             ReportNativeCP4.Control control)throws Exception{
        check(control);
        String digest=descriptor.getString("sha256");
        need(MEMBER.equals(descriptor.getString("member"))&&digest.matches("[0-9a-f]{64}"),"MEMBER");
        File f=ReportArchiveVerifierCP12.inside(job,ReportAttachmentClosureCP12.fixedPath(digest));
        need(f.isFile()&&f.length()==descriptor.getLong("bytes")&&f.length()>0&&f.length()<=1_048_576,"MEMBER_BYTES");
        byte[] data=new byte[(int)f.length()];
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(f)))){
            in.readFully(data);need(in.read()==-1,"MEMBER_TRAILING");
        }
        check(control);
        need(ReportArchiveCP4.hex(java.security.MessageDigest.getInstance("SHA-256").digest(data)).equals(digest),"HASH");
        JSONObject full=new JSONObject(new String(data,java.nio.charset.StandardCharsets.UTF_8));
        JSONObject totals=verify(full,snapshot,commit);
        need(canonical(totals).equals(canonical(descriptor.getJSONObject("summary"))),"PROJECTION");
        return totals;
    }
    static JSONObject verify(JSONObject full,String snapshot,String commit)throws Exception{
        need(FORMAT.equals(full.getString("format"))&&snapshot.equals(full.getString("snapshot"))
                &&"DIAGNOSTIC_ONLY".equals(full.getString("datasetRole"))&&!full.getBoolean("canGrant"),"SCOPE");
        JSONObject old=full.getJSONObject("original"),now=full.getJSONObject("rev35");
        need(ORIGINAL.equals(old.getString("commit"))&&ORIGINAL_RELEASE.equals(old.getString("release"))
                &&commit.equals(now.getString("commit"))&&ReleaseManifestR926.MANIFEST_SHA256.equals(now.getString("release")),"BUILD");
        JSONObject computed=summarize(full);
        need(canonical(computed).equals(canonical(full.getJSONObject("summary"))),"RECOUNT");
        return computed;
    }
}
