package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.LifecycleSchemaR31;
import java.util.*;

/**
 * Bounded transaction-local business counters. A slot is a capability AND a
 * measurement unit. Never sum actions with checkpoints or fit rows with live
 * labels. No model selection, qualification or settlement code reads this table.
 */
public final class CapabilityMeterR24 {
    private CapabilityMeterR24() {}

    static final String TABLE = "r344_capability_meter";
    static final String BUILD = BuildConfig.VERSION_CODE + "-" + BuildConfig.SOURCE_COMMIT_R26;
    static final String[] FIELDS = {"capability","lane","build_id","num","den","used","first_ms","last_ms",
            "all_num","all_den","all_used","all_first_ms","all_last_ms"};
    static final String DDL = "CREATE TABLE IF NOT EXISTS " + TABLE + "("
            + "capability TEXT NOT NULL,lane TEXT NOT NULL,build_id TEXT NOT NULL,"
            + "num INTEGER NOT NULL,den INTEGER NOT NULL,used INTEGER NOT NULL,first_ms INTEGER,last_ms INTEGER,"
            + "all_num INTEGER NOT NULL,all_den INTEGER NOT NULL,all_used INTEGER NOT NULL,all_first_ms INTEGER,all_last_ms INTEGER,"
            + "PRIMARY KEY(capability,lane),CHECK(num BETWEEN 0 AND den AND den<=all_den AND num<=all_num AND all_num<=all_den),"
            + "CHECK(used BETWEEN 0 AND all_used),CHECK(typeof(all_num)='integer' AND typeof(all_den)='integer' AND typeof(all_used)='integer'))";
    public static void install(SQLiteDatabase db) {
        db.execSQL(DDL);
        try (Cursor c=db.rawQuery("SELECT sql FROM sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})) {
            if (!c.moveToFirst() || !LifecycleSchemaR31.canonical(DDL).equals(LifecycleSchemaR31.canonical(c.getString(0))))
                throw new IllegalStateException("CAPABILITY_METER_LAYOUT");
        }
    }

    enum Lane {
        F_FIT("训练动作数 / 已训练期数（含预热）", "已关联历史标签", "FoundryCampaignR26"),
        F_LIVE("提交反馈标签 / 已更新在线检查点", "已消费实时标签", "LivePoolR26"),
        E_FIT("配对样本推进数 / 本批分配的样本数", "无独立下游凭证", "ExpertWorkshopR26"),
        E_AUDIT("有产物的审计 / 已入账审计", "无独立下游凭证", "ExpertWorkshopR26"),
        E_PROPOSE("已落子策略 / 专家提案", "关联子策略的提案", "StoreR27"),
        I_REPLAY("回放动作数 / 排定机会（按计分写入）", "无独立下游凭证", "StoreR27"),
        I_SHADOW("按时冻结的动作 / 影子机会", "按时使用策略预测", "LiveShadowsR27"),
        A_PUBLISH("已发布检查点 / 提交状态切换", "无独立下游凭证", "AtomNetPublicationR31"),
        A_FORECAST("及时引用模型 / 预测位置", "原子网络模型预测位置", "AtomNetRuntimeR30"),
        M_NATIVE("有数据的矩阵 / 入库矩阵", "无独立下游凭证", "ResearchEvolutionStoreR930"),
        M_TYPED("有数据的研究张量 / 入库研究张量", "无独立下游凭证", "MatrixTensorR30R1"),
        M_USAGE("可追溯消费 / 矩阵使用", "已验证来源的研究使用", "ResearchStoreR30R1"),
        S_CHECKPOINT("教师矩阵写入数 / 已落库检查点", "无独立下游凭证", "MatrixStoreSU2"),
        S_GRADING("有非零支撑的动作 / 已评分动作", "已评分动作", "MatrixStoreSU2");
        final String ratio, consumer, owner;
        Lane(String ratio,String consumer,String owner) { this.ratio=ratio;this.consumer=consumer;this.owner=owner; }
        boolean accepts(String id) {
            switch (name().charAt(0)) {
                case 'F': return id.matches("F(0[1-9]|1[0-9]|2[0-4])");
                case 'E': return id.matches("E(0[1-9]|1[0-6])");
                case 'I': return id.matches("I([01][0-9]|20)");
                case 'A': return "ATOMNET".equals(id);
                case 'S': return ("MATRIX:"+MatrixRegistryR30.SU2_ID).equals(id);
                case 'M': return id.startsWith("MATRIX:R930:") && MatrixRegistryR30.measuredKindR24(id.substring(12));
                default: return false;
            }
        }
    }

    // The summary is bounded by the registry, irrespective of training volume.
    // Only committed work is counted. Rollback undoes both the row and all totals.
    static final class Batch {
        final Map<Lane,Map<String,long[]>> slots=new EnumMap<>(Lane.class);
        void add(String id,Lane lane,long num,long den,long used) {
            if (id==null || !lane.accepts(id)) return; // Unregistered aliases cannot claim a registered capability.
            if (num<0 || den<num || den<0 || used<0)
                throw new IllegalArgumentException("CAPABILITY_INVALID_UNIT");
            long[] r=slots.computeIfAbsent(lane,k->new LinkedHashMap<>()).computeIfAbsent(id,k->new long[3]);
            r[0]=Math.addExact(r[0],num);r[1]=Math.addExact(r[1],den);r[2]=Math.addExact(r[2],used);
        }
        void flush(SQLiteDatabase db) { flush(db,BUILD,System.currentTimeMillis()); }
        void flush(SQLiteDatabase db,String build,long at) {
            if (slots.isEmpty()) return;
            if (!db.inTransaction()) throw new IllegalStateException("CAPABILITY_TRANSACTION_REQUIRED");
            if (at<=0 || build==null || build.isEmpty()) throw new IllegalArgumentException("CAPABILITY_SOURCE");
            // Compatibility with old, partially migrated and single-owner repair databases.
            // Their snapshots expose METER_NOT_INSTALLED and never receive backfilled totals.
            try (Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})) {
                if (!c.moveToFirst()) return;
            }
            for (Map.Entry<Lane,Map<String,long[]>> group:slots.entrySet())
                for (Map.Entry<String,long[]> slot:group.getValue().entrySet()) {
                    long[] r=slot.getValue();
                    store(db,slot.getKey(),group.getKey(),build,at,r[0],r[1],r[2]);
                }
            slots.clear();
        }
    }
    private static void store(SQLiteDatabase db,String id,Lane lane,String build,long now,long num,long den,long used) {
        db.execSQL("INSERT OR IGNORE INTO "+TABLE+" VALUES(?,?,?,0,0,0,NULL,NULL,0,0,0,NULL,NULL)",
                new Object[]{id,lane.name(),build});
        Long consumed=used==0?null:now;
        db.execSQL("UPDATE "+TABLE+" SET num=(CASE WHEN build_id=? THEN num ELSE 0 END)+?,"
                +"den=(CASE WHEN build_id=? THEN den ELSE 0 END)+?,used=(CASE WHEN build_id=? THEN used ELSE 0 END)+?,"
                +"first_ms=coalesce(CASE WHEN build_id=? THEN first_ms END,?),"
                +"last_ms=coalesce(?,CASE WHEN build_id=? THEN last_ms END),"
                +"all_num=all_num+?,all_den=all_den+?,all_used=all_used+?,"
                +"all_first_ms=coalesce(all_first_ms,?),all_last_ms=coalesce(?,all_last_ms),build_id=? "
                +"WHERE capability=? AND lane=?",new Object[]{build,num,build,den,build,used,build,now,consumed,build,
                    num,den,used,now,consumed,build,id,lane.name()});
    }
    static void record(SQLiteDatabase db,String id,Lane lane,long num,long den,long used) {
        Batch b=new Batch();b.add(id,lane,num,den,used);b.flush(db);
    }

    static long changed(SQLiteDatabase db) {
        try (Cursor c=db.rawQuery("SELECT changes()",null)) {
            if (!c.moveToFirst()) throw new IllegalStateException("CAPABILITY_WRITE_WITHOUT_COUNT");
            return c.getLong(0);
        }
    }
    static String scalar(SQLiteDatabase db,String sql,String key) {
        if (key==null) return null;
        try (Cursor c=db.rawQuery(sql,new String[]{key})) {
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    static void trained(SQLiteDatabase db,ModelGenomeSU2 g,long active,long ticks,long labels) {
        if (StructuralProposalR26.control(g)) return;
        Set<String> distinct=new HashSet<>();
        for (ModelGenomeSU2.Member m:g.members) {
            if ("MATCHING".equals(m.kind)) distinct.add("F17");
            else if (m.kind.startsWith("R26F")) distinct.add(m.kind.substring(3));
        }
        Batch b=new Batch();
        for (String id:distinct) b.add(id,Lane.F_FIT,active,ticks,labels);
        b.flush(db);
    }
    static void live(SQLiteDatabase db,String policy,boolean label) {
        record(db,scalar(db,"SELECT family_id FROM r26_live_model WHERE policy_hash=?",policy),
                Lane.F_LIVE,label?1:0,1,label?1:0);
    }
    public static void nativeMatrix(SQLiteDatabase db,String kind,long cells) {
        record(db,"MATRIX:R930:"+kind,Lane.M_NATIVE,cells>0?1:0,1,0);
    }
    // This is called immediately after the guarded source -> BORN child write.
    // Only a newly inserted, independently reopened receipt can credit usage.
    static void matrixBirth(SQLiteDatabase db,String run,String proposal,String child,Map<String,Object> link) {
        Object result=link.get("resultContractR31");
        if (!(result instanceof Map)) return;
        Map<?,?> typed=(Map<?,?>)result;
        String view=String.valueOf(typed.get("view"));
        if (!view.startsWith("MATRIX:") || !Boolean.TRUE.equals(typed.get("validated"))
                || !"ACTUAL_BORN_CONSUMPTION_NOT_EFFECTIVENESS".equals(typed.get("state"))
                || changed(db)!=1) return;
        String kind=view.substring(7);
        if (!MatrixRegistryR30.measuredKindR24(kind)) return;
        try (Cursor q=db.rawQuery("SELECT payload_json FROM r30r1_research_measure WHERE run_id=? AND measure_key=? "
                    +"AND kind='RESEARCH_SOURCE_CONSUMPTION' AND parent_hash=? AND block_id='ORIGINAL_BIRTH_GATE_RECEIPT'",
                new String[]{run,"CONSUMED_BY:"+proposal,child})) {
            if (!q.moveToFirst() || !JsonR27.write(link).equals(q.getString(0))) return;
        }
        record(db,"MATRIX:R930:"+kind,Lane.M_USAGE,1,1,1);
    }
    static void teacher(SQLiteDatabase db,long count) {
        if (count>0) record(db,"MATRIX:"+MatrixRegistryR30.SU2_ID,Lane.S_CHECKPOINT,count,count,0);
    }
    static void graded(SQLiteDatabase db,long actions,long missing) {
        if (actions+missing>0) record(db,"MATRIX:"+MatrixRegistryR30.SU2_ID,Lane.S_GRADING,
                actions,Math.addExact(actions,missing),actions);
    }
    private static long count(Object x) { return ((Number)x).longValue(); }

    /** Observe only the concrete owner operations in the unchanged immutable payload.
     * Flush after the original row counts, before the final deadline and source fences. */
    static final class Research {
        final Batch counts = new Batch();
        final List<Object[]> proposals = new ArrayList<>();
        final Map<String,long[]> ideas = new LinkedHashMap<>();
        final Set<String> preparing = new HashSet<>();
        void before(SQLiteDatabase db,ResearchWriteQueueR27.Op op) {
            if (op.sql.startsWith("UPDATE r31_atomnet_publication SET status='PUBLISHED',") && op.args.length==1) {
                String id=(String)op.args[0];
                if ("PREPARED".equals(scalar(db,"SELECT status FROM r31_atomnet_publication WHERE publication_id=?",id)))
                    preparing.add(id);
            }
        }
        void changedRow(SQLiteDatabase db,ResearchWriteQueueR27.Op op) {
            String sql=op.sql;
            Object[] a=op.args;
            if (sql.startsWith("INSERT OR REPLACE INTO r27_replay_score(policy_hash,dataset_hash,split,n_sched,n_act,")
                    && a.length==15 && changed(db)==1) {
                long n=count(a[3]),act=count(a[4]);
                if (act<0 || n<act) return;
                long[] pair=ideas.computeIfAbsent((String)a[0],k->new long[5]);
                pair[0]+=act;pair[1]+=n;
            } else if (sql.startsWith("INSERT OR IGNORE INTO r27_live_frozen(policy_hash,target_ordinal,")
                    && (a.length==11 || a.length==7) && changed(db)==1) {
                try (Cursor c=db.rawQuery("SELECT act,status,frozen_at,deadline_at FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal=?",
                        new String[]{(String)a[0],String.valueOf(a[1])})) {
                    if (!c.moveToFirst()) return;
                    boolean onTime="FROZEN".equals(c.getString(1))&&!c.isNull(2)&&!c.isNull(3)&&c.getLong(2)>0&&c.getLong(2)<c.getLong(3);
                    long[] pair=ideas.computeIfAbsent((String)a[0],k->new long[5]);
                    pair[2]+=onTime && c.getInt(0)==1?1:0;
                    pair[3]++;
                    if (onTime) pair[4]++;
                }
            } else if (sql.startsWith("INSERT OR IGNORE INTO r27_expert_proposal(generation,expert,proposal_json,")
                    && a.length==5 && changed(db)==1) {
                proposals.add(new Object[]{a[1],a[3]});
            } else if (sql.startsWith("INSERT OR IGNORE INTO research_matrix_snapshot_r930(matrix_hash,")
                    && a.length==18 && "TYPED_RESEARCH".equals(a[6]) && !"SYNTHETIC".equals(a[14]) && changed(db)==1) {
                counts.add("MATRIX:R930:"+a[4],Lane.M_TYPED,count(a[11])>0?1:0,1,0);
            } else if (sql.startsWith("UPDATE r31_atomnet_publication SET status='PUBLISHED',") && a.length==1
                    && preparing.remove(a[0]) && changed(db)==1) {
                String state=scalar(db,"SELECT status FROM r31_atomnet_publication WHERE publication_id=?",(String)a[0]);
                counts.add("ATOMNET",Lane.A_PUBLISH,"PUBLISHED".equals(state)?1:0,1,0);
            } else if (sql.startsWith("INSERT OR IGNORE INTO r30_atomnet_forecast VALUES(") && a.length==8 && changed(db)==1) {
                boolean valid=linkedForecast(db,a);
                counts.add("ATOMNET",Lane.A_FORECAST,valid?1:0,1,valid?1:0);
            }
        }
        private String observedHash;
        private long observedThrough,available;
        private boolean linkedForecast(SQLiteDatabase db,Object[] row) {
            if (!(row[2] instanceof String) || !((String)row[2]).matches("[a-f0-9]{64}")
                    || count(row[6])<=0 || count(row[6])>=count(row[7])) return false;
            String key=(String)row[2];
            if (!key.equals(observedHash)) {
                observedHash=key;available=0;
                if (scalar(db,"SELECT name FROM sqlite_master WHERE type='table' AND name=?","r30_model_artifact")==null) return false;
                try (Cursor c=db.rawQuery("SELECT trained_through_ordinal,available_at FROM r30_model_artifact "
                        +"WHERE model_hash=? AND feature_abi=? AND length(weights)>0",
                        new String[]{key,AtomNetSessionR30.ABI})) {
                    if (!c.moveToFirst()) return false;
                    observedThrough=c.getLong(0);available=c.getLong(1);
                }
            }
            return observedThrough==count(row[3]) && available>0 && available<=count(row[6]);
        }
        void finish(SQLiteDatabase db) {
            for (Map.Entry<String,long[]> e:ideas.entrySet()) {
                String id=scalar(db,"SELECT idea_family FROM r27_policy WHERE policy_hash=?",e.getKey());
                long[] a=e.getValue();
                if (a[1]>0) counts.add(id,Lane.I_REPLAY,a[0],a[1],0);
                if (a[3]>0) counts.add(id,Lane.I_SHADOW,a[2],a[3],a[4]);
            }
            for (Object[] proposal:proposals) {
                String key=(String)proposal[1];
                int linked=scalar(db,"SELECT policy_hash FROM r27_policy WHERE policy_hash=?",key)!=null?1:0;
                counts.add((String)proposal[0],Lane.E_PROPOSE,linked,1,linked);
            }
            counts.flush(db);
        }
    }
}
