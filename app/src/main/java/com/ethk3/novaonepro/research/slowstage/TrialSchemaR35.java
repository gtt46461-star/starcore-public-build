package com.ethk3.novaonepro.research.slowstage;

import java.util.*;

/** V5 additive research extension. No grant or production decision columns. */
final class TrialSchemaR35 {
    private TrialSchemaR35(){}
    static String[] create(){
        ArrayList<String> ddl=new ArrayList<>();
        ddl.add("CREATE TABLE s35_trial_input(game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,"
            +"frame TEXT NOT NULL,prior TEXT NOT NULL,published INTEGER NOT NULL,observed INTEGER NOT NULL,"
            +"cut INTEGER NOT NULL,deadline INTEGER NOT NULL,session TEXT NOT NULL,digest TEXT NOT NULL,body BLOB NOT NULL,"
            +"CHECK(published>0 AND published<observed AND observed<cut AND cut<=deadline),"
            +"CHECK(length(frame)=64 AND length(digest)=64 AND length(body)>0),PRIMARY KEY(game,issue,lane),"
            +"FOREIGN KEY(game,issue,lane) REFERENCES s35_frame(game,issue,lane))");
        ddl.add("CREATE TABLE s35_trial_action(game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,"
            +"frame TEXT NOT NULL,at INTEGER NOT NULL,early INTEGER NOT NULL CHECK(early IN(0,1)),"
            +"n INTEGER NOT NULL CHECK(n>=0),prior TEXT NOT NULL,diagnosis TEXT NOT NULL,"
            +"digest TEXT NOT NULL CHECK(length(digest)=64),body BLOB NOT NULL CHECK(length(body)>0),"
            +"PRIMARY KEY(game,issue),FOREIGN KEY(game,issue,lane) REFERENCES s35_trial_input(game,issue,lane),"
            +"FOREIGN KEY(game,issue,lane) REFERENCES s35_end(game,issue,lane))");
        ddl.add("CREATE TABLE s35_trial_inline(game TEXT NOT NULL,issue TEXT NOT NULL,at INTEGER NOT NULL,"
            +"reason TEXT NOT NULL,elapsed INTEGER NOT NULL CHECK(elapsed>=0),sample TEXT NOT NULL,temporary_hash TEXT NOT NULL,"
            +"digest TEXT NOT NULL CHECK(length(digest)=64),body BLOB NOT NULL CHECK(length(body)>0),PRIMARY KEY(game,issue),"
            +"FOREIGN KEY(game,issue) REFERENCES s35_trial_action(game,issue))");
        ddl.add("CREATE TABLE s35_trial_learn(game TEXT NOT NULL,issue TEXT NOT NULL,at INTEGER NOT NULL,prior TEXT NOT NULL,"
            +"version TEXT NOT NULL,revision TEXT NOT NULL,through INTEGER NOT NULL,continuous INTEGER NOT NULL CHECK(continuous IN(0,1)),"
            +"assessment TEXT NOT NULL,digest TEXT NOT NULL CHECK(length(digest)=64),body BLOB NOT NULL CHECK(length(body)>0),"
            +"observation BLOB NOT NULL,PRIMARY KEY(game,issue),UNIQUE(game,version),UNIQUE(game,prior),"
            +"FOREIGN KEY(game,issue) REFERENCES s35_trial_action(game,issue),"
            +"FOREIGN KEY(game,issue) REFERENCES s35_learn(game,issue))");
        ddl.add("CREATE INDEX s35_trial_publication ON s35_trial_learn(game,at)");
        ddl.add("CREATE INDEX s35_trial_order ON s35_trial_action(game,early,issue)");
        ddl.add("CREATE VIEW s35_trial_selected AS SELECT t.*,a.committed,'SHADOW_ONLY' AS mode,0 AS real_allowed "
            +"FROM s35_trial_action t JOIN s35_ack a ON a.game=t.game AND a.issue=t.issue AND a.event='TRIAL_ACTION' "
            +"JOIN s35_selected s ON s.game=t.game AND s.issue=t.issue AND s.lane=t.lane AND s.frame_id=t.frame "
            +"WHERE a.status='DURABLE'");
        ddl.add("CREATE TRIGGER s35_trial_input_guard BEFORE INSERT ON s35_trial_input WHEN NOT EXISTS("
            +"SELECT 1 FROM s35_frame f JOIN s35_plan p USING(game,issue) WHERE f.game=NEW.game AND f.issue=NEW.issue "
            +"AND f.lane=NEW.lane AND f.frame_id=NEW.frame AND f.at>=NEW.observed AND f.at<=NEW.cut "
            +"AND NEW.cut<=p.due-CASE NEW.lane WHEN 'EARLY' THEN 56000 ELSE 5000 END "
            +"AND NEW.deadline<=p.due-CASE NEW.lane WHEN 'EARLY' THEN 55000 ELSE 5000 END) "
            +"BEGIN SELECT RAISE(ABORT,'trial frame'); END");
        ddl.add("CREATE TRIGGER s35_trial_action_guard BEFORE INSERT ON s35_trial_action WHEN NOT EXISTS("
            +"SELECT 1 FROM s35_trial_input f JOIN s35_selected a USING(game,issue,lane) "
            +"WHERE f.game=NEW.game AND f.issue=NEW.issue AND f.lane=NEW.lane AND f.frame=NEW.frame AND f.prior=NEW.prior "
            +"AND a.at<=NEW.at AND NEW.at<=f.deadline AND NEW.early=(f.lane='EARLY' AND a.depth>=24)) "
            +"BEGIN SELECT RAISE(ABORT,'trial action'); END");
        ddl.add("CREATE TRIGGER s35_trial_inline_guard BEFORE INSERT ON s35_trial_inline WHEN NOT EXISTS("
            +"SELECT 1 FROM s35_trial_selected a JOIN s35_trial_input f USING(game,issue,lane) "
            +"WHERE a.game=NEW.game AND a.issue=NEW.issue AND a.early=1 AND a.committed<=NEW.at "
            +"AND NEW.at BETWEEN f.cut AND f.deadline) BEGIN SELECT RAISE(ABORT,'trial projection'); END");
        ddl.add("CREATE TRIGGER s35_trial_learn_guard BEFORE INSERT ON s35_trial_learn WHEN NOT EXISTS("
            +"SELECT 1 FROM s35_trial_selected a JOIN s35_source s USING(game,issue) JOIN s35_learn l USING(game,issue) "
            +"WHERE a.game=NEW.game AND a.issue=NEW.issue AND s.revision=NEW.revision AND l.at<=NEW.at "
            +"AND NEW.prior=coalesce((SELECT version FROM s35_trial_learn WHERE game=NEW.game ORDER BY rowid DESC LIMIT 1),'seed')) "
            +"BEGIN SELECT RAISE(ABORT,'trial update'); END");
        for(String s:new String[]{"input","action","inline","learn"}){
            String name="s35_trial_"+s;
            for(String op:new String[]{"UPDATE","DELETE"})
                ddl.add("CREATE TRIGGER "+name+"_"+op.toLowerCase(Locale.ROOT)+" BEFORE "+op+" ON "+name
                        +" BEGIN SELECT RAISE(ABORT,'s35 immutable'); END");
        }
        return ddl.toArray(new String[0]);
    }
}
