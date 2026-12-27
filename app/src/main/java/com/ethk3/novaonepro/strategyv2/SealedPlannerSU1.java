package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import java.util.*;

/** One champion, chosen before a disjoint future span; never opens a second winner on that span. */
public final class SealedPlannerSU1 {
    private SealedPlannerSU1() {}
    public static void plan(SQLiteDatabase db,CampaignStateSU1 state,long now,Models.Draw latest){
        if(!db.inTransaction())throw new IllegalStateException("SU1_PLAN_OWNER");
        if(latest==null||!TargetIssueResolver.isValid(latest.issue)||state.foundry.ranked().isEmpty())return;
        if(StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_sealed_plan p WHERE NOT EXISTS(SELECT 1 FROM su1_sealed_cancelled x WHERE x.campaign_id=p.campaign_id) AND NOT EXISTS(SELECT 1 FROM su1_sealed_result r WHERE r.plan_campaign=p.campaign_id)"))return;
        List<StrategyFoundrySU1.Ranked> finalists=new ArrayList<>(state.foundry.ranked().subList(0,Math.min(4,state.foundry.ranked().size())));
        finalists.sort(Comparator.comparingDouble((StrategyFoundrySU1.Ranked r)->r.valFitness).reversed().thenComparing(r->r.genome.key()));
        StrategyFoundrySU1.Ranked champion=state.foundry.champion()==null?finalists.get(0):state.foundry.champion();if(champion.valFitness<=-1)return;
        // Completion can be hours after the training snapshot. Choose from the wall clock,
        // the canonical latest issue and the training boundary, never an already seen target.
        long first=Math.max(state.through+1,TargetIssueResolver.firstFutureOrdinalSU1(latest,now));
        long last=first+1439,offset=state.through-state.foundry.valEnd+1;
        String parent=StrategyRepositorySU1.findParent(db,champion.genome.parent);if(!champion.genome.parent.isEmpty()&&parent==null)return;
        String second=StrategyRepositorySU1.findParent(db,champion.genome.secondaryParent);if(!champion.genome.secondaryParent.isEmpty()&&second==null)return;
        String id=StrategyRepositorySU1.candidate(db,champion.genome.text,champion.genome.coverage,champion.genome.margin,champion.genome.arm,parent,state.campaign,state.through,state.datasetBlob,champion.fitness,now);
        if(second!=null)StrategyRepositorySU1.lineage(db,second,id,"FUSE",state.through,HashingSU1.text(champion.genome.text),now);
        StrategyRepositorySU1.row(db,"su1_sealed_plan","campaign_id",state.campaign,"strategy_id",id,"dev_first",offset+state.foundry.devStart,"dev_last",offset+state.foundry.devEnd-1,"val_first",offset+state.foundry.valStart,"val_last",offset+state.foundry.valEnd-1,"first_sequence",first,"last_sequence",last,"selected_at",now);
    }
    private static String issue(long sequence){return TargetIssueResolver.fromSequenceOrdinalSU1(sequence);}
    private static long terminalCount(SQLiteDatabase db,long first,long last){
        // A one-day span can cross midnight. An extra 1441 or 0000 between
        // its endpoints must never hide a missing legal period.
        if(first<=0 || last-first!=TargetIssueResolver.ISSUES_PER_DAY-1)return 0;
        String a=issue(first),b=issue(last);
        try(Cursor c=db.rawQuery("SELECT count(DISTINCT target_issue) FROM "+DbHelper.TABLE_R36_SETTLEMENT_TASK
                +" WHERE target_issue>=? AND target_issue<=? AND status='COMPLETED'"
                +" AND length(target_issue)=12 AND substr(target_issue,1,8) IN (?,?)"
                +" AND substr(target_issue,9) GLOB '[0-9][0-9][0-9][0-9]'"
                +" AND substr(target_issue,9) BETWEEN '0001' AND '1440'"
                +" AND length(settlement_hash)=64 AND settlement_hash NOT GLOB '*[^0-9a-f]*'"
                +" AND completed_at>0",new String[]{a,b,a.substring(0,8),b.substring(0,8)})){
            if(!c.moveToFirst())throw new IllegalStateException("SU1_SEALED_TERMINALS_UNREADABLE");
            return c.getLong(0);
        }
    }
    static String[] nextPlan(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT p.campaign_id,p.strategy_id,p.dev_first,p.dev_last,p.val_first,"
                +"p.val_last,p.first_sequence,p.last_sequence,p.selected_at FROM su1_sealed_plan p "
                +"JOIN su1_runtime_program k ON k.strategy_id=p.strategy_id WHERE k.kernel_hash=? "
                +"AND NOT EXISTS(SELECT 1 FROM su1_sealed_cancelled x WHERE x.campaign_id=p.campaign_id) "
                +"AND NOT EXISTS(SELECT 1 FROM su1_sealed_result r WHERE r.plan_campaign=p.campaign_id) "
                +"ORDER BY p.selected_at,p.campaign_id LIMIT 1",new String[]{TrainingCodeIdentityR964.SHA256})){
            if(!c.moveToFirst())return null;
            String[] row=new String[9];
            for(int i=0;i<row.length;i++)row[i]=c.getString(i);
            return row;
        }
    }

    /** Reconstruct the existing V1 evidence bytes in ordinal order. A missing
     * action remains in the calendar denominator. An actual pending action
     * must finish settlement before its result can be opened. */
    static final class Window {
        final String rows,receipts;
        Window(String rows,String receipts){this.rows=rows;this.receipts=receipts;}
    }
    private static String actual(){
        StringBuilder sql=new StringBuilder("CASE s.position");
        for(int i=1;i<=10;i++)sql.append(" WHEN ").append(i).append(" THEN coalesce(d.n")
                .append(i).append(",x.n").append(i).append(")");
        return sql.append(" END").toString();
    }
    static Window frozenRows(SQLiteDatabase db,String[] r){
        long first=Long.parseLong(r[6]),last=Long.parseLong(r[7]);
        if(terminalCount(db,first,last)!=TargetIssueResolver.ISSUES_PER_DAY)return null;
        String a=issue(first),b=issue(last);
        // Start with immutable attempts. A compacted, missing or unsettled
        // FROZEN action must not silently become a skip. Verify the reverse
        // count as well so a detached prediction cannot disappear either.
        String query="SELECT count(*),count(original),group_concat(original,'|'),group_concat(receipt,'|'),"
                +"(SELECT count(*) FROM su1_live_shadow WHERE strategy_id=? AND sequence_ordinal BETWEEN ? AND ?) FROM ("
                +"SELECT CASE WHEN s.hit IN (0,1) AND s.captured_at>=? AND s.captured_at<s.target_open_time"
                +" AND s.captured_at=f.created_at AND s.target_open_time=t.target_open_time AND s.settled_at=t.completed_at"
                +" AND t.legacy_settlement_hash=q.settlement_hash AND t.completed_at=q.completed_at"
                +" AND q.status='COMPLETED' AND q.draw_issue=t.target_issue AND t.target_issue=(CASE WHEN s.sequence_ordinal<=CAST(? AS INTEGER)"
                +" THEN ? ELSE ? END)||printf('%04d',1+(s.sequence_ordinal-1)%1440)"
                +" AND coalesce(d.dirty,x.dirty)=0 AND coalesce(d.draw_hash_v2,x.draw_hash_v2)=q.draw_hash"
                +" AND coalesce(d.open_time,x.open_time)=t.target_open_time AND s.settled_at>=t.target_open_time"
                +" AND coalesce(d.first_seen_at,x.first_seen_at)>s.captured_at"
                +" AND coalesce(d.first_seen_at,x.first_seen_at)<=s.settled_at"
                +" AND s.hit=((s.number_mask>>(("+actual()+")-1))&1)"
                +" THEN s.sequence_ordinal||':'||s.hit||':'||s.captured_at||':'||s.position||':'||s.number_mask"
                +" END AS original,q.settlement_hash||':'||q.draw_hash||':'||q.completed_at||':'||t.target_open_time"
                +" ||':'||coalesce(d.first_seen_at,x.first_seen_at) AS receipt FROM su1_live_attempt f"
                +" LEFT JOIN su1_live_shadow s ON s.strategy_id=f.strategy_id AND s.sequence_ordinal=f.sequence_ordinal"
                +" LEFT JOIN su1_live_target t ON t.sequence_ordinal=s.sequence_ordinal"
                +" LEFT JOIN "+DbHelper.TABLE_R36_SETTLEMENT_TASK+" q ON q.target_issue=t.target_issue"
                +" LEFT JOIN draws d ON d.issue=t.target_issue"
                +" LEFT JOIN "+DrawDependencyInputCP12.TABLE+" x ON x.issue=t.target_issue AND d.issue IS NULL"
                +" WHERE f.strategy_id=? AND f.sequence_ordinal BETWEEN ? AND ? AND f.outcome='FROZEN'"
                +" ORDER BY f.sequence_ordinal)";
        long midnight=first+TargetIssueResolver.ISSUES_PER_DAY-1-(first-1)%TargetIssueResolver.ISSUES_PER_DAY;
        try(Cursor c=db.rawQuery(query,new String[]{r[1],r[6],r[7],r[8],Long.toString(midnight),a.substring(0,8),
                b.substring(0,8),r[1],r[6],r[7]})){
            if(!c.moveToFirst()||c.getLong(0)!=c.getLong(1)||c.getLong(0)!=c.getLong(4))return null;
            if(c.getLong(0)==0)return new Window("","");
            return new Window(c.getString(2),c.getString(3));
        }
    }
    static boolean unchanged(SQLiteDatabase db,String[] plan,Window rows){
        if(!db.inTransaction())throw new IllegalStateException("SU1_SEALED_WRITER_REQUIRED");
        if(rows==null||!Arrays.equals(plan,nextPlan(db)))return false;
        Window current=frozenRows(db,plan);
        return current!=null&&rows.rows.equals(current.rows)&&rows.receipts.equals(current.receipts);
    }
    public static void maintain(DbStore store){
        String[] r=nextPlan(store.readable());
        if(r==null)return;
        Window snapshot=frozenRows(store.readable(),r);
        if(snapshot==null)return;
        String originals=snapshot.rows;
        long first=Long.parseLong(r[6]),last=Long.parseLong(r[7]);
        int actions=0,hits=0;
        int[] bn=new int[4],bk=new int[4];
        StringBuilder source=new StringBuilder("SU1_PRESELECTED_FUTURE_V1|").append(r[0]).append('|').append(r[1]);
        if(!originals.isEmpty()){
            source.append('|').append(originals);
            long prior=first-1;
            for(String row:originals.split("[|]")){
                String[] parts=row.split(":");
                long ordinal=Long.parseLong(parts[0]);
                if(ordinal<=prior||ordinal>last)throw new IllegalStateException("SU1_SEALED_ORDER");
                prior=ordinal;
                int hit=Integer.parseInt(parts[1]),block=(int)((ordinal-first)*4/(last-first+1));
                actions++;hits+=hit;bn[block]++;bk[block]+=hit;
            }
        }
        Map<String,Object> report=new TreeMap<>();report.put("protocol","SU1_PRESELECTED_FUTURE_V1");report.put("plan",r[0]);report.put("selectedAt",Long.parseLong(r[8]));report.put("first",first);report.put("last",last);report.put("actions",actions);report.put("hits",hits);report.put("calendarN",last-first+1);report.put("source",HashingSU1.text(source.toString()));List<Object> blocks=new ArrayList<>();for(int i=0;i<4;i++)blocks.add(Arrays.asList(bn[i],bk[i]));report.put("blocks",blocks);
        String payload=StrictCanonicalJson.write(report);boolean eligible=FoldStabilityFitnessSU1.wilsonLower(hits,actions)>.30;for(int i=0;i<4;i++)eligible&=bn[i]>=30&&bk[i]/(double)Math.max(1,bn[i])>.30;final boolean passes=eligible;
        store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("SU1_OPEN_PRESELECTED_SEALED",db->{
            if(StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_sealed_result WHERE plan_campaign=?",r[0]))return 0;
            // A completed/cancelled or superseded plan is never reopened.
            // A changed input must be evaluated afresh on another dispatch.
            if(!unchanged(db,r,snapshot))return 0;
            long now=System.currentTimeMillis();
            String config="{\"kind\":\"PRESELECTED_FUTURE_SEALED\",\"plan\":\""+r[0]+"\"}",campaign=StrategyRepositorySU1.beginCampaign(db,"HISTORY_REPLAY",last,config,now);
            String[] kinds={"DEV","VAL","SEALED"};long[][] ranges={{Long.parseLong(r[2]),Long.parseLong(r[3])},{Long.parseLong(r[4]),Long.parseLong(r[5])},{first,last}};String sealed=null;
            for(int i=0;i<3;i++){String era=HashingSU1.fields(campaign,kinds[i]);StrategyRepositorySU1.row(db,"su1_era","era_id",era,"campaign_id",campaign,"kind",kinds[i],"first_sequence",ranges[i][0],"last_sequence",ranges[i][1]);if(i==2)sealed=era;}
            String result=StrategyRepositorySU1.blob(db,payload,"SU1_SEALED_RESULT_V1",now);StrategyRepositorySU1.row(db,"su1_sealed_open","era_id",sealed,"campaign_id",campaign,"strategy_id",r[1],"opened_at",now,"result_hash",result);
            StrategyRepositorySU1.row(db,"su1_sealed_result","plan_campaign",r[0],"open_campaign",campaign,"eligibility",passes?"PASS_SCREEN":"FAIL_SCREEN","recorded_at",now);
            db.execSQL("UPDATE su1_campaign SET status='DONE',finished_at=?,programs_evaluated=1 WHERE campaign_id=?",new Object[]{now,campaign});
            if(passes&&StrategyRepositorySU1.exists(db,"SELECT 1 FROM su1_runtime_program WHERE strategy_id=? AND coverage>=0.999 AND EXISTS(SELECT 1 FROM su1_strategy_version v WHERE v.strategy_id=su1_runtime_program.strategy_id AND v.calibration_state='FROZEN')",r[1])){
                Models.Draw latest=store.getLatestDraw();if(latest!=null){String next=issue(TargetIssueResolver.firstFutureOrdinalSU1(latest,now));String parent=Su1ParentClaimR24.declared(db,r[1]);
                if("".equals(parent))return 0;
                PromotionPipelineSU1.fromSealed(db,campaign,r[1],parent,HashingSU1.fields("SU1_FOUNDRY_LINEAGE_V1",TrainingCodeIdentityR964.SHA256),next,TargetIssueResolver.sequenceOrdinalSU1(latest.issue),4096);}
            }
            return 0;
        });
    }
}
