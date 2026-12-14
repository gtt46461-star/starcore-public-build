package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** A dispatch has one identity even when a later worker sees only a subset.
 * Shadow, controls and observation are research roles. None is a trade. */
final class OpportunityR24 {
    static final String TABLE="r29_opportunity_member_r24";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"("+
            "policy_hash TEXT NOT NULL,target_ordinal INTEGER NOT NULL,target_issue TEXT NOT NULL,"+
            "role TEXT NOT NULL,registered_status TEXT NOT NULL,scheduled_at INTEGER NOT NULL,"+
            "PRIMARY KEY(policy_hash,target_ordinal))";
    static final String IX="CREATE INDEX IF NOT EXISTS idx_r29_opportunity_target_r24 ON "+TABLE+
            "(target_ordinal,role,policy_hash)";
    static final String LEGACY="r29_opportunity_unknown_r24";
    static final String LEGACY_DDL="CREATE TABLE IF NOT EXISTS "+LEGACY+"(target_ordinal INTEGER PRIMARY KEY)";
    static final String LIVE="LIVE_SHADOW";
    static String role(String status){
        if("ACTIVE".equals(status)||"ACTIVE_REPAIR1".equals(status))return LIVE;
        if("CONTROL_I00".equals(status)||"CONTROL_NULL".equals(status))return status;
        if(ImprovementStoreR31.PAIR_STATUS.equals(status))return "PAIRED_OBSERVER";
        if(LineageObserverR24.ACTIVE.equals(status))return "LINEAGE_OBSERVER";
        if("OBSERVE".equals(status)||"OBSERVE_REPAIR1".equals(status))return "OBSERVER";
        throw new IllegalArgumentException("R24_UNREGISTERED_ROLE");
    }
    static final String KNOWN="EXISTS(SELECT 1 FROM "+TABLE+
            " k WHERE k.target_ordinal=o.target_ordinal AND k.target_issue=o.target_issue AND k.role='"+LIVE+
            "') AND NOT EXISTS(SELECT 1 FROM "+LEGACY+" l WHERE l.target_ordinal=o.target_ordinal)";
    static final String MEMBER="SELECT m.policy_hash,m.target_ordinal,m.target_issue,m.role,m.registered_status,m.scheduled_at,"+
            "CASE WHEN t.on_time=1 AND t.target_issue=m.target_issue AND f.target_issue=m.target_issue"+
            " AND f.status IN('FROZEN','ABSTAIN_SET_SUPPORT') AND (v.reason IS NULL OR v.reason='VALID') THEN 1 ELSE 0 END AS frozen,"+
            "CASE WHEN f.status='FROZEN' AND f.act=1 THEN 1 ELSE 0 END AS decision,"+
            "CASE WHEN v.reason='VALID' AND v.target_issue=m.target_issue AND v.stamp_hash=t.stamp_hash"+
            " AND v.hit=f.hit AND v.settled_at=f.settled_at THEN 1 ELSE 0 END AS completed,"+
            "CASE WHEN f.status='DEADLINE_MISSED' OR t.returned_at>=f.deadline_at-5000"+
            " OR v.reason IN('SCHEDULED_MARGIN_MISSED','ACTUAL_MARGIN_MISSED','FIRST_SEEN_BEFORE_RETURN') THEN 1 ELSE 0 END AS missed"+
            " FROM "+TABLE+" m LEFT JOIN r27_live_frozen f ON f.policy_hash=m.policy_hash AND f.target_ordinal=m.target_ordinal"+
            " LEFT JOIN "+FreezeReturnR24.STAMP+" t ON t.policy_hash=m.policy_hash AND t.target_ordinal=m.target_ordinal"+
            " LEFT JOIN "+FreezeReturnR24.RESULT+" v ON v.policy_hash=m.policy_hash AND v.target_ordinal=m.target_ordinal";
    static final String DETAILS="SELECT policy_hash,target_ordinal,target_issue,role,registered_status,scheduled_at,"+
            "frozen,frozen*decision AS acted,frozen*completed AS settled,missed FROM ("+MEMBER+")";
    static final String REPORT="SELECT count(DISTINCT target_ordinal) AS targets,count(*) AS n_sched,"+
            "sum(frozen) AS n_frozen,sum(acted) AS n_act,sum(settled) AS n_settled,sum(missed) AS deadline_missed,"+
            "role,'REGISTERED' AS coverage FROM ("+DETAILS+") GROUP BY role"+
            " UNION ALL SELECT count(*),sum(scheduled),sum(frozen),sum(acted),sum(settled),sum(deadline_missed),"+
            "'LEGACY_UNKNOWN','UNKNOWN' FROM r27_opportunity o WHERE NOT ("+KNOWN+") HAVING count(*)>0";
    static void register(ResearchWriteQueueR27.Batch b,List<LiveShadowsR27.Shadow> roster,long target,String issue,long at){
        if(roster.isEmpty())return;
        if(!LiveInputR24.exact(issue,target))throw new IllegalArgumentException("R24_ROSTER_ISSUE");
        Map<String,Set<String>> groups=new LinkedHashMap<>();
        for(var s:roster)groups.computeIfAbsent(s.status,x->new LinkedHashSet<>()).add(s.id);
        b.add("INSERT OR IGNORE INTO "+LEGACY+" SELECT target_ordinal FROM r27_opportunity o"+
                " WHERE target_ordinal=? AND NOT ("+KNOWN+")",target);
        for(var e:groups.entrySet()){
            String slots=String.join(",",Collections.nCopies(e.getValue().size(),"?"));
            List<Object> args=new ArrayList<>(Arrays.asList(target,issue,role(e.getKey()),at,e.getKey()));
            args.addAll(e.getValue());
            b.add("INSERT OR IGNORE INTO "+TABLE+" SELECT policy_hash,?,?,?,status,? FROM r27_live_shadow"+
                    " WHERE status=? AND policy_hash IN ("+slots+")",args.toArray());
        }
        // The writer verifies the set before commit. An earlier member keeps
        // the original role even when the current roster has since changed.
        Map<String,String> expect=new HashMap<>();
        for(var row:roster)expect.put(row.id,row.status);
        b.guardAfter(db->{
            int found=0;
            try(Cursor c=db.rawQuery("SELECT policy_hash,target_issue FROM "+TABLE+" WHERE target_ordinal=?",
                    new String[]{String.valueOf(target)})){
                while(c.moveToNext()){
                    if(!issue.equals(c.getString(1)))return -1;
                    if(expect.containsKey(c.getString(0)))found++;
                }
            }
            return found==expect.size()?0:-1;
        });
        project(b,target);
    }
    /** A bounded set reduction inside the same commit as every stage.
     * The legacy row is retained unchanged when membership was never recorded. */
    static void project(ResearchWriteQueueR27.Batch b,long target){
        b.add("INSERT OR REPLACE INTO r27_opportunity"+
                "(target_ordinal,target_issue,scheduled,frozen,acted,settled,deadline_missed,recorded_at)"+
                " SELECT target_ordinal,target_issue,count(*),sum(frozen),sum(acted),sum(settled),sum(missed),max(scheduled_at)"+
                " FROM ("+DETAILS+") WHERE target_ordinal=? AND role='"+LIVE+"'"+
                " AND NOT EXISTS(SELECT 1 FROM "+LEGACY+" WHERE target_ordinal=?) GROUP BY target_ordinal,target_issue",target,target);
    }
    private OpportunityR24(){}
}
