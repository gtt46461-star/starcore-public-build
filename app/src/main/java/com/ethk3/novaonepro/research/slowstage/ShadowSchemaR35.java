package com.ethk3.novaonepro.research.slowstage;

import com.ethk3.novaonepro.ExactSchemaR35;

/** REV35 SQL v1. One element is one SQLite statement, including complete triggers. */
final class ShadowSchemaR35 {
    private ShadowSchemaR35(){}
    static final int REVISION=6;
    static final String[] LEDGER={
        "CREATE TABLE IF NOT EXISTS s35_plan(\n"
            +" game TEXT NOT NULL CHECK(length(game) BETWEEN 1 AND 128),\n"
            +" issue TEXT NOT NULL CHECK(length(issue)=12 AND issue NOT GLOB '*[^0-9]*'\n"
            +"   AND substr(issue,1,1)='2' AND CAST(substr(issue,9) AS INTEGER) BETWEEN 1 AND 1440),\n"
            +" due INTEGER NOT NULL CHECK(typeof(due)='integer' AND due>0),\n"
            +" at INTEGER NOT NULL CHECK(typeof(at)='integer' AND at>=0 AND at<=due-56000),\n"
            +" mode TEXT NOT NULL DEFAULT 'SHADOW_ONLY' CHECK(mode='SHADOW_ONLY'),\n"
            +" PRIMARY KEY(game,issue), UNIQUE(game,due),\n"
            +" CHECK((due-3000-60000*CAST(substr(issue,9) AS INTEGER))%86400000=0 AND\n"
            +"   strftime('%Y%m%d',(due-3000-60000*CAST(substr(issue,9) AS INTEGER))/1000,'unixepoch') IS substr(issue,1,8))\n"
            +")",
        "CREATE TABLE IF NOT EXISTS s35_frame(\n"
            +" game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL CHECK(lane IN('EARLY','BACKGROUND')),\n"
            +" at INTEGER NOT NULL CHECK(typeof(at)='integer'),\n"
            +" prior_first INTEGER NOT NULL CHECK(typeof(prior_first)='integer'),\n"
            +" latest INTEGER NOT NULL CHECK(typeof(latest)='integer' AND latest>=prior_first AND latest<=at),\n"
            +" feedback INTEGER NOT NULL CHECK(typeof(feedback)='integer' AND feedback>=0),\n"
            +" published INTEGER NOT NULL CHECK(typeof(published)='integer' AND published>=feedback AND published<=at),\n"
            +" depth INTEGER NOT NULL CHECK(typeof(depth)='integer' AND depth BETWEEN 12 AND 5000),\n"
            +" frame_id TEXT NOT NULL CHECK(length(frame_id) BETWEEN 1 AND 128),\n"
            +" version TEXT NOT NULL CHECK(length(version) BETWEEN 1 AND 128),\n"
            +" PRIMARY KEY(game,issue,lane), FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)\n"
            +")",
        "CREATE TABLE IF NOT EXISTS s35_end(\n"
            +" game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL CHECK(lane IN('EARLY','BACKGROUND')),\n"
            +" at INTEGER NOT NULL CHECK(typeof(at)='integer'), state TEXT NOT NULL CHECK(state IN('SHADOW','PASS','MISSED')),\n"
            +" pos INTEGER NOT NULL DEFAULT 0, n1 INTEGER NOT NULL DEFAULT 0,n2 INTEGER NOT NULL DEFAULT 0,n3 INTEGER NOT NULL DEFAULT 0,\n"
            +" CHECK(typeof(pos)='integer' AND typeof(n1)='integer' AND typeof(n2)='integer' AND typeof(n3)='integer'),\n"
            +" CHECK((state='SHADOW' AND pos BETWEEN 1 AND 10 AND n1>=1 AND n1<n2 AND n2<n3 AND n3<=10)\n"
            +"    OR (state IN('PASS','MISSED') AND pos=0 AND n1=0 AND n2=0 AND n3=0)),\n"
            +" PRIMARY KEY(game,issue,lane),FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)\n"
            +")",
        "CREATE TABLE IF NOT EXISTS s35_receipt(\n"
            +" game TEXT NOT NULL,issue TEXT NOT NULL,at INTEGER NOT NULL CHECK(typeof(at)='integer'),\n"
            +" first_visible INTEGER NOT NULL CHECK(typeof(first_visible)='integer' AND first_visible<=at),\n"
            +" result TEXT NOT NULL CHECK(length(result)=10 AND length(CAST(result AS BLOB))=10 AND\n"
            +" instr(result,'1') AND instr(result,'2') AND instr(result,'3') AND instr(result,'4') AND instr(result,'5') AND\n"
            +" instr(result,'6') AND instr(result,'7') AND instr(result,'8') AND instr(result,'9') AND instr(result,'A')),\n"
            +" PRIMARY KEY(game,issue), FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)\n"
            +")",
        "CREATE TABLE IF NOT EXISTS s35_learn(\n"
            +" game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,at INTEGER NOT NULL CHECK(typeof(at)='integer'),\n"
            +" prior TEXT NOT NULL,version TEXT NOT NULL CHECK(length(version) BETWEEN 1 AND 128 AND version<>'seed'),\n"
            +" checkpoint BLOB NOT NULL CHECK(typeof(checkpoint)='blob' AND length(checkpoint)>0),\n"
            +" PRIMARY KEY(game,issue), UNIQUE(game,version),\n"
            +" FOREIGN KEY(game,issue,lane) REFERENCES s35_end(game,issue,lane),\n"
            +" FOREIGN KEY(game,issue) REFERENCES s35_receipt(game,issue)\n"
            +")",
        "CREATE INDEX IF NOT EXISTS s35_ip ON s35_plan(game,at)",
        "CREATE INDEX IF NOT EXISTS s35_if ON s35_frame(game,at)",
        "CREATE INDEX IF NOT EXISTS s35_ie ON s35_end(game,at)",
        "CREATE INDEX IF NOT EXISTS s35_ir ON s35_receipt(game,at)",
        "CREATE INDEX IF NOT EXISTS s35_il ON s35_learn(game,at)",
        "CREATE VIEW IF NOT EXISTS s35_clock AS\n"
            +" SELECT game,at FROM s35_plan UNION ALL SELECT game,at FROM s35_frame\n"
            +" UNION ALL SELECT game,at FROM s35_end UNION ALL SELECT game,at FROM s35_receipt\n"
            +" UNION ALL SELECT game,at FROM s35_learn",
        "CREATE VIEW IF NOT EXISTS s35_selected AS\n"
            +" SELECT x.game,x.issue,x.lane,x.state,x.at,x.pos,x.n1,x.n2,x.n3,\n"
            +"        f.depth,f.frame_id,f.version,\n"
            +"        CASE WHEN x.lane='EARLY' AND x.state='SHADOW' AND f.depth>=24 THEN 1 ELSE 0 END AS depth24_review,\n"
            +"        'SHADOW_ONLY' AS mode,0 AS real_allowed\n"
            +" FROM s35_end x JOIN s35_end early ON early.game=x.game AND early.issue=x.issue AND early.lane='EARLY'\n"
            +" JOIN s35_frame f ON f.game=x.game AND f.issue=x.issue AND f.lane=x.lane\n"
            +" WHERE x.state<>'MISSED' AND x.lane=CASE WHEN early.state='MISSED' THEN 'BACKGROUND' ELSE 'EARLY' END",
        "CREATE VIEW IF NOT EXISTS s35_pending AS\n"
            +" SELECT a.*,r.at AS received,r.first_visible,r.result\n"
            +" FROM s35_selected a JOIN s35_receipt r ON r.game=a.game AND r.issue=a.issue\n"
            +" WHERE NOT EXISTS(SELECT 1 FROM s35_learn b WHERE b.game=a.game AND b.issue=a.issue)",
        "CREATE TRIGGER IF NOT EXISTS s35_plan_guard BEFORE INSERT ON s35_plan BEGIN\n"
            +" SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND (issue=NEW.issue OR due=NEW.due))\n"
            +" OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)\n"
            +" THEN RAISE(ABORT,'s35 plan conflict or clock') END;\n"
            +"END",
        "CREATE TRIGGER IF NOT EXISTS s35_frame_guard BEFORE INSERT ON s35_frame BEGIN\n"
            +" SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue\n"
            +"   AND NEW.prior_first>=due-60000\n"
            +"   AND NEW.at<=due-CASE NEW.lane WHEN 'EARLY' THEN 56000 ELSE 5000 END\n"
            +"   AND max(NEW.latest,NEW.published)<due-CASE NEW.lane WHEN 'EARLY' THEN 56000 ELSE 5000 END)\n"
            +" OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)\n"
            +" OR EXISTS(SELECT 1 FROM s35_end WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane)\n"
            +" OR EXISTS(SELECT 1 FROM s35_frame WHERE game=NEW.game AND issue=NEW.issue AND (lane=NEW.lane OR prior_first<>NEW.prior_first))\n"
            +" OR EXISTS(SELECT 1 FROM s35_plan p JOIN s35_receipt r ON p.game=r.game AND p.issue=r.issue\n"
            +"   WHERE p.game=NEW.game AND p.due=(SELECT due-60000 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue)\n"
            +"   AND r.first_visible<>NEW.prior_first)\n"
            +" OR NEW.version<>coalesce((SELECT version FROM s35_learn WHERE game=NEW.game ORDER BY at DESC,rowid DESC LIMIT 1),'seed')\n"
            +" OR EXISTS(SELECT 1 FROM s35_learn l JOIN s35_receipt r ON l.game=r.game AND l.issue=r.issue\n"
            +"   WHERE l.game=NEW.game AND (l.at>NEW.published OR r.at>NEW.feedback))\n"
            +" THEN RAISE(ABORT,'s35 frame invalid') END;\n"
            +"END",
        "CREATE TRIGGER IF NOT EXISTS s35_end_guard BEFORE INSERT ON s35_end BEGIN\n"
            +" SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_end WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane)\n"
            +" OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)\n"
            +" OR NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue\n"
            +" AND (NEW.state='MISSED')=(NEW.at>due-CASE NEW.lane WHEN 'EARLY' THEN 55000 ELSE 5000 END))\n"
            +" OR (NEW.state<>'MISSED' AND NOT EXISTS(SELECT 1 FROM s35_frame WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane AND at<=NEW.at))\n"
            +" THEN RAISE(ABORT,'s35 terminal invalid') END;\n"
            +"END",
        "CREATE TRIGGER IF NOT EXISTS s35_receipt_guard BEFORE INSERT ON s35_receipt BEGIN\n"
            +" SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_receipt WHERE game=NEW.game AND issue=NEW.issue)\n"
            +" OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)\n"
            +" OR NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue AND due<=NEW.first_visible)\n"
            +" OR EXISTS(SELECT 1 FROM s35_plan p JOIN s35_frame f ON p.game=f.game AND p.issue=f.issue\n"
            +"   WHERE p.game=NEW.game AND p.due=(SELECT due+60000 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue)\n"
            +"   AND NEW.first_visible<>f.prior_first)\n"
            +" THEN RAISE(ABORT,'s35 receipt invalid') END;\n"
            +"END",
        "CREATE TRIGGER IF NOT EXISTS s35_learn_guard BEFORE INSERT ON s35_learn BEGIN\n"
            +" SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM s35_pending WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane\n"
            +"   AND received<NEW.at AND at<NEW.at)\n"
            +" OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)\n"
            +" OR NEW.prior<>coalesce((SELECT version FROM s35_learn WHERE game=NEW.game ORDER BY at DESC,rowid DESC LIMIT 1),'seed')\n"
            +" OR EXISTS(SELECT 1 FROM s35_learn WHERE game=NEW.game AND (issue=NEW.issue OR version=NEW.version))\n"
            +" THEN RAISE(ABORT,'s35 learn invalid') END;\n"
            +"END",
        "CREATE TRIGGER IF NOT EXISTS s35_plan_update BEFORE UPDATE ON s35_plan BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_plan_delete BEFORE DELETE ON s35_plan BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_frame_update BEFORE UPDATE ON s35_frame BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_frame_delete BEFORE DELETE ON s35_frame BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_end_update BEFORE UPDATE ON s35_end BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_end_delete BEFORE DELETE ON s35_end BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_receipt_update BEFORE UPDATE ON s35_receipt BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_receipt_delete BEFORE DELETE ON s35_receipt BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_learn_update BEFORE UPDATE ON s35_learn BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER IF NOT EXISTS s35_learn_delete BEFORE DELETE ON s35_learn BEGIN SELECT RAISE(ABORT,'s35 immutable'); END"
    };
    // Local post-commit clocks, correction quarantine and the sealed training
    // inputs live in this private file, never in the formal business database.
    private static final String[] PROOFS={
        "CREATE TABLE s35_identity(singleton INTEGER PRIMARY KEY CHECK(singleton=1),owner TEXT NOT NULL,version INTEGER NOT NULL,fingerprint TEXT NOT NULL)",
        "CREATE TABLE s35_gap(game TEXT NOT NULL,issue TEXT NOT NULL,due INTEGER NOT NULL,detected INTEGER NOT NULL CHECK(detected>due-56000),reason TEXT NOT NULL,PRIMARY KEY(game,issue))",
        "CREATE TABLE s35_ack(game TEXT NOT NULL,issue TEXT NOT NULL,event TEXT NOT NULL,committed INTEGER NOT NULL,elapsed_ns INTEGER NOT NULL CHECK(elapsed_ns>=0),status TEXT NOT NULL CHECK(status IN('DURABLE','LATE_ACK','UNCERTAIN')),PRIMARY KEY(game,issue,event),FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue))",
        "CREATE TABLE s35_source(game TEXT NOT NULL,issue TEXT NOT NULL,revision TEXT NOT NULL,draw_hash TEXT NOT NULL,settled INTEGER NOT NULL,owner TEXT NOT NULL,PRIMARY KEY(game,issue),FOREIGN KEY(game,issue) REFERENCES s35_receipt(game,issue))",
        "CREATE TABLE s35_conflict(game TEXT NOT NULL,issue TEXT NOT NULL,kind TEXT NOT NULL,recorded INTEGER NOT NULL,prior_hash TEXT NOT NULL,incoming_hash TEXT NOT NULL,reason TEXT NOT NULL,PRIMARY KEY(game,issue,kind,incoming_hash))",
        "CREATE TABLE s35_input(game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,snapshot BLOB NOT NULL CHECK(length(snapshot)>0),digest TEXT NOT NULL,PRIMARY KEY(game,issue,lane),FOREIGN KEY(game,issue,lane) REFERENCES s35_frame(game,issue,lane))",
        "CREATE TABLE s35_action(game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,proof BLOB NOT NULL CHECK(length(proof)>0),digest TEXT NOT NULL,PRIMARY KEY(game,issue,lane),FOREIGN KEY(game,issue,lane) REFERENCES s35_end(game,issue,lane))",
        "CREATE TABLE s35_model(game TEXT NOT NULL,issue TEXT NOT NULL,abi TEXT NOT NULL,digest TEXT NOT NULL,trained_through TEXT NOT NULL,PRIMARY KEY(game,issue),FOREIGN KEY(game,issue) REFERENCES s35_learn(game,issue))",
        "CREATE TRIGGER s35_gap_only BEFORE INSERT ON s35_gap WHEN EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue) BEGIN SELECT RAISE(ABORT,'s35 planned'); END",
        "CREATE TRIGGER s35_no_backfill BEFORE INSERT ON s35_plan WHEN EXISTS(SELECT 1 FROM s35_gap WHERE game=NEW.game AND issue=NEW.issue) BEGIN SELECT RAISE(ABORT,'s35 cold gap'); END",
        "CREATE INDEX s35_ends ON s35_end(game,lane,issue)",
        "CREATE INDEX s35_models ON s35_learn(game,at DESC)",
        "CREATE INDEX s35_due ON s35_plan(game,due,issue)",
        "CREATE TRIGGER s35_identity_update BEFORE UPDATE ON s35_identity BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_identity_delete BEFORE DELETE ON s35_identity BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_gap_update BEFORE UPDATE ON s35_gap BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_gap_delete BEFORE DELETE ON s35_gap BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_ack_update BEFORE UPDATE ON s35_ack BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_ack_delete BEFORE DELETE ON s35_ack BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_source_update BEFORE UPDATE ON s35_source BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_source_delete BEFORE DELETE ON s35_source BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_conflict_update BEFORE UPDATE ON s35_conflict BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_conflict_delete BEFORE DELETE ON s35_conflict BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_input_update BEFORE UPDATE ON s35_input BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_input_delete BEFORE DELETE ON s35_input BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_action_update BEFORE UPDATE ON s35_action BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_action_delete BEFORE DELETE ON s35_action BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_model_update BEFORE UPDATE ON s35_model BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_model_delete BEFORE DELETE ON s35_model BEGIN SELECT RAISE(ABORT,'s35 immutable'); END"
    };
    private static final String[] CALENDAR={
        "CREATE TABLE s35_upgrade(version INTEGER PRIMARY KEY CHECK(version>1),previous TEXT NOT NULL,fingerprint TEXT NOT NULL)",
        "CREATE TABLE s35_session(game TEXT NOT NULL,session TEXT NOT NULL,generation INTEGER NOT NULL,process TEXT NOT NULL,boot TEXT NOT NULL,release TEXT NOT NULL,at INTEGER NOT NULL,mono INTEGER NOT NULL,kind TEXT NOT NULL CHECK(kind IN('START','STOPPED','DESTROYED')),PRIMARY KEY(game,session,kind))",
        "CREATE INDEX s35_session_at ON s35_session(game,at)",
        "CREATE TABLE s35_contiguous(game TEXT PRIMARY KEY,due INTEGER NOT NULL,issue TEXT NOT NULL,first_due INTEGER NOT NULL CHECK(first_due<=due))",
        "CREATE TABLE s35_notice(game TEXT NOT NULL,issue TEXT NOT NULL,stage TEXT NOT NULL,at INTEGER NOT NULL,reason TEXT NOT NULL,PRIMARY KEY(game,issue,stage))",
        "CREATE INDEX s35_gap_due ON s35_gap(game,due)",
        "CREATE TRIGGER s35_upgrade_no_update BEFORE UPDATE ON s35_upgrade BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_upgrade_no_delete BEFORE DELETE ON s35_upgrade BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_session_no_update BEFORE UPDATE ON s35_session BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_session_no_delete BEFORE DELETE ON s35_session BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_notice_no_update BEFORE UPDATE ON s35_notice BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_notice_no_delete BEFORE DELETE ON s35_notice BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_contiguous_guard BEFORE UPDATE ON s35_contiguous WHEN NEW.game<>OLD.game OR NEW.due<=OLD.due OR NEW.first_due<>OLD.first_due OR NEW.due-OLD.due>60000 OR NEW.issue<=OLD.issue OR (NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue AND due=NEW.due) AND NOT EXISTS(SELECT 1 FROM s35_gap WHERE game=NEW.game AND issue=NEW.issue AND due=NEW.due)) BEGIN SELECT RAISE(ABORT,'s35 cursor skipped'); END",
        "CREATE TRIGGER s35_contiguous_keep BEFORE DELETE ON s35_contiguous BEGIN SELECT RAISE(ABORT,'s35 immutable'); END"
    };
    static final ExactSchemaR35 V1=new ExactSchemaR35(LEDGER,PROOFS);
    static final ExactSchemaR35 V2=new ExactSchemaR35(LEDGER,PROOFS,CALENDAR);
    private static final String[] PREFIX={
        "CREATE TABLE s35_slice(digest TEXT PRIMARY KEY CHECK(length(digest)=64),body BLOB NOT NULL CHECK(length(body)>0 AND length(body)<=16384)) WITHOUT ROWID",
        "CREATE TABLE s35_seed(game TEXT PRIMARY KEY,abi TEXT NOT NULL,digest TEXT NOT NULL CHECK(length(digest)=64),body BLOB NOT NULL CHECK(length(body)>0 AND length(body)<=1048576)) WITHOUT ROWID",
        "CREATE TRIGGER s35_slice_update BEFORE UPDATE ON s35_slice BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_slice_delete BEFORE DELETE ON s35_slice BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_seed_update BEFORE UPDATE ON s35_seed BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_seed_delete BEFORE DELETE ON s35_seed BEGIN SELECT RAISE(ABORT,'s35 immutable'); END"
    };
    static final ExactSchemaR35 V3=new ExactSchemaR35(LEDGER,PROOFS,CALENDAR,PREFIX);
    private static final String[] EVALUATION={
        "CREATE TABLE s35_score(game TEXT NOT NULL,issue TEXT NOT NULL,frame TEXT NOT NULL,action_hash TEXT NOT NULL,"
            +"frozen_version TEXT NOT NULL,revision TEXT NOT NULL,cross_entropy TEXT NOT NULL,brier TEXT NOT NULL,"
            +"probability TEXT NOT NULL,actual INTEGER NOT NULL,hit INTEGER NOT NULL CHECK(hit IN(-1,0,1)),"
            +"proof TEXT NOT NULL,PRIMARY KEY(game,issue),FOREIGN KEY(game,issue) REFERENCES s35_learn(game,issue))",
        "CREATE TABLE s35_reopened(game TEXT NOT NULL,issue TEXT NOT NULL,event TEXT NOT NULL,"
            +"observed INTEGER NOT NULL,proof TEXT NOT NULL,PRIMARY KEY(game,issue,event),"
            +"FOREIGN KEY(game,issue,event) REFERENCES s35_ack(game,issue,event))",
        "CREATE INDEX s35_feedback_order ON s35_receipt(game,at,issue)",
        "CREATE INDEX s35_frame_version ON s35_frame(game,version,issue)",
        "CREATE TRIGGER s35_score_update BEFORE UPDATE ON s35_score BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_score_delete BEFORE DELETE ON s35_score BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_reopened_update BEFORE UPDATE ON s35_reopened BEGIN SELECT RAISE(ABORT,'s35 immutable'); END",
        "CREATE TRIGGER s35_reopened_delete BEFORE DELETE ON s35_reopened BEGIN SELECT RAISE(ABORT,'s35 immutable'); END"
    };
    static final ExactSchemaR35 V4=new ExactSchemaR35(LEDGER,PROOFS,CALENDAR,PREFIX,EVALUATION);
    static final ExactSchemaR35 V5=new ExactSchemaR35(LEDGER,PROOFS,CALENDAR,PREFIX,EVALUATION,TrialSchemaR35.create());
    static final ExactSchemaR35 V6=new ExactSchemaR35(LEDGER,PROOFS,CALENDAR,PREFIX,EVALUATION,TrialSchemaR35.create(),TrialIndexR35.DDL);
    static final ExactSchemaR35 EXACT=V6;
    static ExactSchemaR35 schema(int version){
        if(version==1)return V1;
        if(version==2)return V2;
        if(version==3)return V3;
        if(version==4)return V4;
        if(version==5)return V5;
        if(version==6)return V6;
        throw new IllegalStateException("R35_LEDGER_REVISION");
    }
}
