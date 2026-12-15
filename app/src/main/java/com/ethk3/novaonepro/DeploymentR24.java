package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.RealConsentR24.*;

/** Half-open schedules. Each append is made in the user's consent transaction,
 * before any subsequent freeze. No strategy can start a deployment by winning. */
final class DeploymentR24 {
    static final String EVENT_KEY="R24.REAL.SCHEDULE.1.";
    static final long MINUTE=60_000L;
    static final String POPULATION="R24_AUTHORIZED_DEPLOYMENT_DUE_TARGETS_V1";
    static final String GAME=V51Repository.GAME_CODE;
    static final String NONE="NOT_DEPLOYED", UNKNOWN="DEPLOYMENT_UNKNOWN";
    static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}

    static final class Clock {
        final String issue;
        final long open,ordinal,due;
        Clock(String issue,long open,long now){
            require(open>0&&open<=now,"SOURCE_CLOCK_CONFLICT");
            this.issue=issue;this.open=open;ordinal=TargetIssueResolver.sequenceOrdinalSU1(issue);
            due=Math.addExact(ordinal,(now-open)/MINUTE);
            TargetIssueResolver.fromSequenceOrdinalSU1(due+1);
        }
        long dueAt(long at){return ordinal+Math.floorDiv(at-open,MINUTE);}
    }
    static Clock clock(SQLiteDatabase db,long now){
        try(Cursor c=db.rawQuery("SELECT issue,open_time FROM draws WHERE dirty=0 ORDER BY issue DESC LIMIT 1",null)){
            if(!c.moveToFirst())throw new IllegalArgumentException("SOURCE_CLOCK_MISSING");
            return new Clock(c.getString(0),c.getLong(1),now);
        }
    }
    static boolean table(SQLiteDatabase db,String name){
        try(Cursor c=db.rawQuery("SELECT 1 FROM main.sqlite_master WHERE type='table' AND name=?",new String[]{name})){
            return c.moveToFirst();
        }
    }
    private static boolean previous(SQLiteDatabase db,String table,String target){
        if(!table(db,table))return false;
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" WHERE target_issue=? LIMIT 1",new String[]{target})){
            return c.moveToFirst();
        }
    }
    static String key(long generation,String id){return EVENT_KEY+String.format(Locale.ROOT,"%019d",generation)+"."+id;}
    static void append(SQLiteDatabase db,State before,State after,ConsentDirectoryR24.Entry reviewed){
        if(!db.inTransaction())throw new IllegalStateException("R24_SCHEDULE_TRANSACTION");
        long at=after.changed;
        String source="",first="",why="NO_SOURCE_CLOCK";long wall=0;
        if(table(db,"draws")){
            try{
                Clock time=clock(db,at);String next=TargetIssueResolver.fromSequenceOrdinalSU1(time.due+1);
                boolean frozen=previous(db,UnifiedResearchChoiceR932.TABLE,next)||
                        previous(db,DbHelper.TABLE_R35_SHADOW_OBSERVATION,next)||previous(db,DbHelper.TABLE_TRADES,next);
                source=time.issue;wall=time.open;
                first=frozen?TargetIssueResolver.fromSequenceOrdinalSU1(time.due+2):next;
                why=frozen?"AFTER_FROZEN_TARGET":"NEXT_DUE_TARGET";
            }catch(IllegalArgumentException|ArithmeticException invalid){why="CLOCK_UNAVAILABLE";}
            catch(android.database.sqlite.SQLiteException notReady){
                if(reviewed!=null)throw notReady;
                why="CLOCK_UNAVAILABLE";
            }
        }
        String body=JsonR27.write(Arrays.asList(GAME,BuildConfig.SOURCE_COMMIT_R26,BuildConfig.VERSION_CODE,
                before.id,after.id,after.mask,at,source,wall,first,why,reviewed==null?"OFF":reviewed.route.name(),
                reviewed==null?"":reviewed.candidate,reviewed==null?"":reviewed.certificate,reviewed==null?"":reviewed.seal,
                reviewed==null?"":NaturalDeploymentR24.identity(db,at)));
        if(reviewed!=null&&!first.isEmpty())
            db.execSQL("INSERT OR IGNORE INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                    new Object[]{ExposureSegmentsR24.FIRST,first,at});
        String key=key(after.generation,after.id);
        db.execSQL("INSERT INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)",
                new Object[]{key,HashingSU1.fields(key,body)+"|"+body,at});
    }

    static final class Change {
        final long generation,at,first,version;
        final int mask;
        final String id,route,candidate,certificate,build,seal,reason,installation;
        Change(String key,String envelope,String raw,long time,String previous,long expected,Clock clock){
            require(envelope!=null&&envelope.length()>=67&&envelope.length()<=8192&&envelope.charAt(64)=='|',"SCHEDULE_BODY");
            String body=envelope.substring(65);
            seal=HashingSU1.fields(key,body);
            require(envelope.startsWith(seal),"SCHEDULE_DIGEST");
            List<?> x=(List<?>)JsonR27.parse(body);
            require(x.size()==16&&GAME.equals(x.get(0))&&previous.equals(x.get(3)),"SCHEDULE_CHAIN");
            build=(String)x.get(1);version=n(x,2);id=(String)x.get(4);generation=expected;
            require(key(generation,id).equals(key)&&build!=null&&!build.isEmpty()&&version>0,"SCHEDULE_GENERATION");
            State state=parse(id,raw);at=state.changed;mask=state.mask;
            require(state.generation==generation&&time==at&&n(x,6)==at&&n(x,5)==mask,"SCHEDULE_AUTHORITY");
            String[] parts=raw.split("[|]",-1);
            route=(String)x.get(11);candidate=(String)x.get(12);certificate=(String)x.get(13);
            require(parts[5].equals(previous)&&parts[6].equals(route)&&parts[7].equals(x.get(14)),"SCHEDULE_SCOPE");
            require(mask==0?candidate.isEmpty()&&certificate.isEmpty():!certificate.isEmpty()&&
                    RealConsentR24.route(candidate)==Route.valueOf(route),"SCHEDULE_CANDIDATE");
            reason=(String)x.get(10);
            installation=(String)x.get(15);
            require(installation.isEmpty()||ExposureFeedbackR24.hash(installation),"PREREGISTRATION_SOURCE");
            if(((String)x.get(9)).isEmpty()){
                require(mask==0&&clock==null,"DEPLOYMENT_START_UNKNOWN");first=0;
            }else{
                Clock start=new Clock((String)x.get(7),n(x,8),at);
                first=TargetIssueResolver.sequenceOrdinalSU1((String)x.get(9));
                require("NEXT_DUE_TARGET".equals(reason)&&first==start.due+1||
                        "AFTER_FROZEN_TARGET".equals(reason)&&first==start.due+2,"SCHEDULE_EDGE");
                // floorDiv projects a timestamp onto an interval. Testing
                // only one direction admits an earlier open by up to 59,999 ms.
                // Check that both original clocks lie on the same minute grid.
                if(clock!=null)require(clock.dueAt(start.open)==start.ordinal
                        &&start.dueAt(clock.open)==clock.ordinal,"SOURCE_CLOCK_DRIFT");
            }
        }
        Map<String,Object> summary(){
            var x=new LinkedHashMap<String,Object>();
            x.put("generation",generation);x.put("registeredAt",at);x.put("sourceCommit",build);
            x.put("versionCode",version);x.put("scopeMask",mask);x.put("route",route);
            x.put("reviewedCandidate",candidate);x.put("certificate",certificate);
            x.put("first",first==0?null:TargetIssueResolver.fromSequenceOrdinalSU1(first));x.put("boundary",reason);
            x.put("grant",id);x.put("receipt",seal);x.put("registeredInstallation",installation);return x;
        }
        static long n(List<?> x,int index){
            Number v=(Number)x.get(index);long n=v.longValue();require(n==v.doubleValue(),"SCHEDULE_INTEGER");return n;
        }
    }
    static final class Schedule {
        final ArrayList<Change> events=new ArrayList<>();
        final NavigableMap<Long,Change> edges=new TreeMap<>();
        final long through;
        long first,periods,paused;
        String digest=HashingSU1.text(POPULATION);
        Schedule(long through){this.through=through;}
        Change active(long ordinal){
            var e=edges.floorEntry(ordinal);
            return e!=null&&e.getValue().mask!=0?e.getValue():null;
        }
        long allDue(){return first==0?0:Math.max(0,through+1-first);}
        long applicable(Change start){
            if(start.mask==0)return 0;
            long end=through+1;
            for(int i=(int)start.generation;i<events.size();i++){
                Change change=events.get(i);
                if(change.mask==0||change.route.equals(start.route)){end=Math.min(end,change.first);break;}
            }
            return Math.max(0,end-start.first);
        }
        void add(Change c){
            Change prior=events.isEmpty()?null:events.get(events.size()-1);
            if(prior!=null)require(c.at>=prior.at&&c.first>=prior.first,"SCHEDULE_REGRESSION");
            if(c.mask!=0)require(c.mask==((prior==null?0:prior.mask)|Route.valueOf(c.route).bit),"SCOPE_MASK");
            if(c.mask!=0&&first==0)first=c.first;
            if(c.first>0)edges.put(c.first,c);
            digest=HashingSU1.fields(digest,c.seal);events.add(c);
        }
        void close(){
            for(var e:edges.entrySet()){
                if(e.getKey()>through||e.getValue().mask==0)continue;
                Long next=edges.higherKey(e.getKey());
                periods+=Math.min(through+1,next==null?through+1:next)-e.getKey();
            }
            paused=allDue()-periods;
            require(paused>=0,"SCHEDULE_OVERLAP");
        }
    }

    static Schedule read(SQLiteDatabase db,Clock clock,long now,CancellationSignal cancel){
        Schedule result=new Schedule(clock==null?0:clock.due);
        State head=RealConsentR24.read(db);
        String prior="";long expected=1;
        try(Cursor c=db.rawQuery("SELECT e.state_key,e.state_value,e.updated_at,g.state_value,g.updated_at FROM app_state e "+
                " LEFT JOIN app_state g ON g.state_key=?||substr(e.state_key,-64) "+
                " WHERE e.state_key GLOB ? ORDER BY e.state_key",new String[]{EVENT,EVENT_KEY+"*"},cancel)){
            while(c.moveToNext()){
                if(cancel!=null)cancel.throwIfCanceled();
                long at=c.getLong(2);
                require(c.getLong(4)==at&&at<=now,"SCHEDULE_TIME");
                var item=new Change(c.getString(0),c.getString(1),c.getString(3),at,prior,expected++,
                        result.first==0&&head.generation>0&&c.getString(3)!=null&&c.getString(3).contains("|OFF|")?null:clock);
                result.add(item);prior=item.id;
            }
        }
        try(Cursor c=db.rawQuery("SELECT count(*) FROM app_state WHERE state_key GLOB ?",new String[]{EVENT+"*"},cancel)){
            require(c.moveToFirst()&&c.getLong(0)==result.events.size(),"MISSING_DEPLOYMENT_EVENTS");
        }
        require(head.generation==result.events.size()&&prior.equals(head.id)&&!NO_SCOPE.equals(head.reason),"SCHEDULE_HEAD");
        if(result.first>0){
            require(clock!=null,"DEPLOYMENT_CLOCK_UNKNOWN");
            try(Cursor c=db.rawQuery("SELECT state_value FROM app_state WHERE state_key=?",new String[]{ExposureSegmentsR24.FIRST},cancel)){
                require(c.moveToFirst()&&TargetIssueResolver.fromSequenceOrdinalSU1(result.first).equals(c.getString(0)),"DEPLOYMENT_ANCHOR");
            }
        }
        result.close();return result;
    }
    private DeploymentR24(){}
}
