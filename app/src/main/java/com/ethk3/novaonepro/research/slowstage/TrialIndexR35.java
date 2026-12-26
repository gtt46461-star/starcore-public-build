package com.ethk3.novaonepro.research.slowstage;

import android.database.sqlite.SQLiteDatabase;

/** The queue is a projection of immutable actions, publications and return
 * stamps. A queue entry can only move forward with its actual source row.
 * A crash between the two commits leaves state 1 for exact recomputation. */
final class TrialIndexR35 {
    private TrialIndexR35(){}
    static final String[] DDL={
        "CREATE TABLE s35_trial_wait(game TEXT NOT NULL,issue TEXT NOT NULL,state INTEGER NOT NULL "
                +"CHECK(state IN(0,1,2)),legacy INTEGER NOT NULL CHECK(legacy IN(0,1)),PRIMARY KEY(game,issue),"
                +"FOREIGN KEY(game,issue) REFERENCES s35_trial_action(game,issue))",
        "CREATE INDEX s35_trial_debt ON s35_trial_wait(game,state,issue)",
        "CREATE TRIGGER s35_trial_enqueued AFTER INSERT ON s35_trial_action BEGIN "
                +"INSERT INTO s35_trial_wait VALUES(NEW.game,NEW.issue,0,0); END",
        "CREATE TRIGGER s35_trial_written AFTER INSERT ON s35_trial_learn BEGIN "
                +"UPDATE s35_trial_wait SET state=1 WHERE game=NEW.game AND issue=NEW.issue AND state=0; "
                +"SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'trial orphan publication') END; END",
        "CREATE TRIGGER s35_trial_stamped AFTER INSERT ON s35_ack WHEN NEW.event='TRIAL_LEARN' AND NEW.status='DURABLE' BEGIN "
                +"UPDATE s35_trial_wait SET state=2 WHERE game=NEW.game AND issue=NEW.issue AND state=1; "
                +"SELECT CASE WHEN changes()<>1 THEN RAISE(ABORT,'trial orphan confirmation') END; END",
        "CREATE TRIGGER s35_trial_wait_insert BEFORE INSERT ON s35_trial_wait WHEN "
                +"EXISTS(SELECT 1 FROM s35_trial_wait WHERE game=NEW.game AND issue=NEW.issue) OR "
                +"((NEW.legacy<>0 OR NEW.state<>0) AND EXISTS(SELECT 1 FROM s35_upgrade WHERE version=6)) "
                +"BEGIN SELECT RAISE(ABORT,'trial queue initialization'); END",
        "CREATE TRIGGER s35_trial_wait_guard BEFORE UPDATE ON s35_trial_wait WHEN NEW.game<>OLD.game "
                +"OR NEW.issue<>OLD.issue OR NEW.legacy<>OLD.legacy OR NEW.state<>OLD.state+1 "
                +"OR (NEW.state=1 AND NOT EXISTS(SELECT 1 FROM s35_trial_learn WHERE game=NEW.game AND issue=NEW.issue)) "
                +"OR (NEW.state=2 AND NOT EXISTS(SELECT 1 FROM s35_ack WHERE game=NEW.game AND issue=NEW.issue "
                +"AND event='TRIAL_LEARN' AND status='DURABLE')) BEGIN SELECT RAISE(ABORT,'trial queue source'); END",
        "CREATE TRIGGER s35_trial_wait_delete BEFORE DELETE ON s35_trial_wait BEGIN SELECT RAISE(ABORT,'trial queue retained'); END",
        "CREATE TABLE s35_trial_arm(game TEXT NOT NULL,issue TEXT NOT NULL,arm TEXT NOT NULL "
                +"CHECK(arm IN('front','slowbg','expertbg','pulsebg','all','inline','evolve','frozen')),"
                +"prior TEXT NOT NULL,version TEXT NOT NULL,seen INTEGER NOT NULL CHECK(seen>=1),"
                +"expert_steps INTEGER NOT NULL,slow_steps INTEGER NOT NULL,early_steps INTEGER NOT NULL,"
                +"decision TEXT NOT NULL,applied_model TEXT NOT NULL,result_model TEXT NOT NULL,"
                +"selected INTEGER NOT NULL CHECK(selected BETWEEN -1 AND 1199),hit INTEGER NOT NULL,reason TEXT NOT NULL,"
                +"naive INTEGER NOT NULL,naive_hit INTEGER NOT NULL,natural_ticket INTEGER NOT NULL,natural_hit INTEGER NOT NULL,"
                +"slow_ticket INTEGER NOT NULL,slow_hit INTEGER NOT NULL,primary_ticket INTEGER NOT NULL,primary_hit INTEGER NOT NULL,"
                +"rescue INTEGER NOT NULL,rescue_hit INTEGER NOT NULL,through INTEGER NOT NULL,"
                +"CHECK(length(version)=64 AND length(prior)=64 AND prior<>version AND length(decision)=64 "
                +"AND length(applied_model)=64 AND length(result_model)=64),"
                +"CHECK(early_steps BETWEEN 0 AND expert_steps AND expert_steps<=slow_steps AND slow_steps<=seen),"
                +"CHECK((selected=-1 AND hit=-1) OR (selected>=0 AND hit IN(0,1))),"
                +"CHECK(naive BETWEEN 0 AND 1199 AND natural_ticket BETWEEN 0 AND 1199 AND slow_ticket BETWEEN 0 AND 1199 "
                +"AND naive_hit IN(0,1) AND natural_hit IN(0,1) AND slow_hit IN(0,1)),"
                +"CHECK((primary_ticket=-1 AND primary_hit=-1) OR (primary_ticket BETWEEN 0 AND 1199 AND primary_hit IN(0,1))),"
                +"CHECK((rescue=-1 AND rescue_hit=-1) OR (rescue BETWEEN 0 AND 1199 AND rescue_hit IN(0,1))),"
                +"PRIMARY KEY(game,issue,arm),UNIQUE(game,arm,version),UNIQUE(game,arm,prior),"
                +"FOREIGN KEY(game,issue) REFERENCES s35_trial_learn(game,issue))",
        "CREATE TRIGGER s35_trial_arm_guard BEFORE INSERT ON s35_trial_arm WHEN "
                +"NOT EXISTS(SELECT 1 FROM s35_trial_wait w JOIN s35_trial_action a USING(game,issue) "
                +"WHERE w.game=NEW.game AND w.issue=NEW.issue AND w.state=1 AND (a.early=1 OR NEW.selected=-1)) OR "
                +"EXISTS(SELECT 1 FROM s35_trial_arm WHERE game=NEW.game AND arm=NEW.arm AND version=NEW.version) OR "
                +"EXISTS(SELECT 1 FROM s35_trial_arm WHERE game=NEW.game AND arm=NEW.arm AND prior=NEW.prior) OR "
                +"EXISTS(SELECT 1 FROM s35_trial_arm WHERE game=NEW.game AND arm=NEW.arm AND issue=NEW.issue) "
                +"BEGIN SELECT RAISE(ABORT,'trial arm lineage'); END",
        "CREATE TRIGGER s35_trial_arm_complete BEFORE INSERT ON s35_ack WHEN NEW.event='TRIAL_LEARN' "
                +"AND NEW.status='DURABLE' AND EXISTS(SELECT 1 FROM s35_trial_wait w WHERE w.game=NEW.game "
                +"AND w.issue=NEW.issue AND w.legacy=0) AND (SELECT count(*) FROM s35_trial_arm r "
                +"WHERE r.game=NEW.game AND r.issue=NEW.issue)<>8 BEGIN SELECT RAISE(ABORT,'trial incomplete arm set'); END",
        "CREATE TRIGGER s35_trial_arm_lock BEFORE UPDATE ON s35_trial_arm BEGIN SELECT RAISE(ABORT,'trial arm immutable'); END",
        "CREATE TRIGGER s35_trial_arm_keep BEFORE DELETE ON s35_trial_arm BEGIN SELECT RAISE(ABORT,'trial arm immutable'); END",
        "CREATE VIEW s35_trial_arm_settled AS SELECT r.*,t.early,t.lane,t.frame,l.revision,l.version AS checkpoint,"
                +"a.committed AS available,'SHADOW_ONLY' AS mode,0 AS real_allowed FROM s35_trial_arm r "
                +"JOIN s35_trial_selected t USING(game,issue) JOIN s35_trial_learn l USING(game,issue) "
                +"JOIN s35_ack a USING(game,issue) WHERE a.event='TRIAL_LEARN' AND a.status='DURABLE'"
    };
    static void migrate(SQLiteDatabase db){
        // Never invent historic per-arm receipts. Only already-written V5
        // publications are exempt from the V6 cardinality check.
        db.execSQL("INSERT INTO s35_trial_wait SELECT t.game,t.issue,CASE WHEN l.issue IS NULL THEN 0 "
                +"WHEN a.issue IS NULL THEN 1 ELSE 2 END,CASE WHEN l.issue IS NULL THEN 0 ELSE 1 END "
                +"FROM s35_trial_action t LEFT JOIN s35_trial_learn l USING(game,issue) LEFT JOIN s35_ack a "
                +"ON a.game=t.game AND a.issue=t.issue AND a.event='TRIAL_LEARN' AND a.status='DURABLE'");
    }
}
