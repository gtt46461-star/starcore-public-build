-- REV35 v1. Set foreign_keys=ON and recursive_triggers=ON on every connection.
-- Run this complete migration inside the caller's transaction. No main-chain writes.
CREATE TABLE IF NOT EXISTS s35_plan(
 game TEXT NOT NULL CHECK(length(game) BETWEEN 1 AND 128),
 issue TEXT NOT NULL CHECK(length(issue)=12 AND issue NOT GLOB '*[^0-9]*'
   AND substr(issue,1,1)='2' AND CAST(substr(issue,9) AS INTEGER) BETWEEN 1 AND 1440),
 due INTEGER NOT NULL CHECK(typeof(due)='integer' AND due>0),
 at INTEGER NOT NULL CHECK(typeof(at)='integer' AND at>=0 AND at<=due-56000),
 mode TEXT NOT NULL DEFAULT 'SHADOW_ONLY' CHECK(mode='SHADOW_ONLY'),
 PRIMARY KEY(game,issue), UNIQUE(game,due),
 CHECK((due-3000-60000*CAST(substr(issue,9) AS INTEGER))%86400000=0 AND
   strftime('%Y%m%d',(due-3000-60000*CAST(substr(issue,9) AS INTEGER))/1000,'unixepoch') IS substr(issue,1,8))
);
CREATE TABLE IF NOT EXISTS s35_frame(
 game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL CHECK(lane IN('EARLY','BACKGROUND')),
 at INTEGER NOT NULL CHECK(typeof(at)='integer'),
 prior_first INTEGER NOT NULL CHECK(typeof(prior_first)='integer'),
 latest INTEGER NOT NULL CHECK(typeof(latest)='integer' AND latest>=prior_first AND latest<=at),
 feedback INTEGER NOT NULL CHECK(typeof(feedback)='integer' AND feedback>=0),
 published INTEGER NOT NULL CHECK(typeof(published)='integer' AND published>=feedback AND published<=at),
 depth INTEGER NOT NULL CHECK(typeof(depth)='integer' AND depth BETWEEN 12 AND 5000),
 frame_id TEXT NOT NULL CHECK(length(frame_id) BETWEEN 1 AND 128),
 version TEXT NOT NULL CHECK(length(version) BETWEEN 1 AND 128),
 PRIMARY KEY(game,issue,lane), FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)
);
CREATE TABLE IF NOT EXISTS s35_end(
 game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL CHECK(lane IN('EARLY','BACKGROUND')),
 at INTEGER NOT NULL CHECK(typeof(at)='integer'), state TEXT NOT NULL CHECK(state IN('SHADOW','PASS','MISSED')),
 pos INTEGER NOT NULL DEFAULT 0, n1 INTEGER NOT NULL DEFAULT 0,n2 INTEGER NOT NULL DEFAULT 0,n3 INTEGER NOT NULL DEFAULT 0,
 CHECK(typeof(pos)='integer' AND typeof(n1)='integer' AND typeof(n2)='integer' AND typeof(n3)='integer'),
 CHECK((state='SHADOW' AND pos BETWEEN 1 AND 10 AND n1>=1 AND n1<n2 AND n2<n3 AND n3<=10)
    OR (state IN('PASS','MISSED') AND pos=0 AND n1=0 AND n2=0 AND n3=0)),
 PRIMARY KEY(game,issue,lane),FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)
);
CREATE TABLE IF NOT EXISTS s35_receipt(
 game TEXT NOT NULL,issue TEXT NOT NULL,at INTEGER NOT NULL CHECK(typeof(at)='integer'),
 first_visible INTEGER NOT NULL CHECK(typeof(first_visible)='integer' AND first_visible<=at),
 result TEXT NOT NULL CHECK(length(result)=10 AND length(CAST(result AS BLOB))=10 AND
 instr(result,'1') AND instr(result,'2') AND instr(result,'3') AND instr(result,'4') AND instr(result,'5') AND
 instr(result,'6') AND instr(result,'7') AND instr(result,'8') AND instr(result,'9') AND instr(result,'A')),
 PRIMARY KEY(game,issue), FOREIGN KEY(game,issue) REFERENCES s35_plan(game,issue)
);
-- Publishing a version and consuming its single sample are the same physical insert.
CREATE TABLE IF NOT EXISTS s35_learn(
 game TEXT NOT NULL,issue TEXT NOT NULL,lane TEXT NOT NULL,at INTEGER NOT NULL CHECK(typeof(at)='integer'),
 prior TEXT NOT NULL,version TEXT NOT NULL CHECK(length(version) BETWEEN 1 AND 128 AND version<>'seed'),
 checkpoint BLOB NOT NULL CHECK(typeof(checkpoint)='blob' AND length(checkpoint)>0),
 PRIMARY KEY(game,issue), UNIQUE(game,version),
 FOREIGN KEY(game,issue,lane) REFERENCES s35_end(game,issue,lane),
 FOREIGN KEY(game,issue) REFERENCES s35_receipt(game,issue)
);
CREATE INDEX IF NOT EXISTS s35_ip ON s35_plan(game,at);
CREATE INDEX IF NOT EXISTS s35_if ON s35_frame(game,at);
CREATE INDEX IF NOT EXISTS s35_ie ON s35_end(game,at);
CREATE INDEX IF NOT EXISTS s35_ir ON s35_receipt(game,at);
CREATE INDEX IF NOT EXISTS s35_il ON s35_learn(game,at);
CREATE VIEW IF NOT EXISTS s35_clock AS
 SELECT game,at FROM s35_plan UNION ALL SELECT game,at FROM s35_frame
 UNION ALL SELECT game,at FROM s35_end UNION ALL SELECT game,at FROM s35_receipt
 UNION ALL SELECT game,at FROM s35_learn;
-- One lane per target. No late substitute may masquerade as EARLY.
CREATE VIEW IF NOT EXISTS s35_selected AS
 SELECT x.game,x.issue,x.lane,x.state,x.at,x.pos,x.n1,x.n2,x.n3,
        f.depth,f.frame_id,f.version,
        CASE WHEN x.lane='EARLY' AND x.state='SHADOW' AND f.depth>=24 THEN 1 ELSE 0 END AS depth24_review,
        'SHADOW_ONLY' AS mode,0 AS real_allowed
 FROM s35_end x JOIN s35_end early ON early.game=x.game AND early.issue=x.issue AND early.lane='EARLY'
 JOIN s35_frame f ON f.game=x.game AND f.issue=x.issue AND f.lane=x.lane
 WHERE x.state<>'MISSED' AND x.lane=CASE WHEN early.state='MISSED' THEN 'BACKGROUND' ELSE 'EARLY' END;
CREATE VIEW IF NOT EXISTS s35_pending AS
 SELECT a.*,r.at AS received,r.first_visible,r.result
 FROM s35_selected a JOIN s35_receipt r ON r.game=a.game AND r.issue=a.issue
 WHERE NOT EXISTS(SELECT 1 FROM s35_learn b WHERE b.game=a.game AND b.issue=a.issue);
CREATE TRIGGER IF NOT EXISTS s35_plan_guard BEFORE INSERT ON s35_plan BEGIN
 SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND (issue=NEW.issue OR due=NEW.due))
 OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)
 THEN RAISE(ABORT,'s35 plan conflict or clock') END;
END;
CREATE TRIGGER IF NOT EXISTS s35_frame_guard BEFORE INSERT ON s35_frame BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue
   AND NEW.prior_first>=due-60000
   AND NEW.at<=due-CASE NEW.lane WHEN 'EARLY' THEN 56000 ELSE 5000 END
   AND max(NEW.latest,NEW.published)<due-CASE NEW.lane WHEN 'EARLY' THEN 56000 ELSE 5000 END)
 OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)
 OR EXISTS(SELECT 1 FROM s35_end WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane)
 OR EXISTS(SELECT 1 FROM s35_frame WHERE game=NEW.game AND issue=NEW.issue AND (lane=NEW.lane OR prior_first<>NEW.prior_first))
 OR EXISTS(SELECT 1 FROM s35_plan p JOIN s35_receipt r ON p.game=r.game AND p.issue=r.issue
   WHERE p.game=NEW.game AND p.due=(SELECT due-60000 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue)
   AND r.first_visible<>NEW.prior_first)
 OR NEW.version<>coalesce((SELECT version FROM s35_learn WHERE game=NEW.game ORDER BY at DESC,rowid DESC LIMIT 1),'seed')
 OR EXISTS(SELECT 1 FROM s35_learn l JOIN s35_receipt r ON l.game=r.game AND l.issue=r.issue
   WHERE l.game=NEW.game AND (l.at>NEW.published OR r.at>NEW.feedback))
 THEN RAISE(ABORT,'s35 frame invalid') END;
END;
CREATE TRIGGER IF NOT EXISTS s35_end_guard BEFORE INSERT ON s35_end BEGIN
 SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_end WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane)
 OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)
 OR NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue
 AND (NEW.state='MISSED')=(NEW.at>due-CASE NEW.lane WHEN 'EARLY' THEN 55000 ELSE 5000 END))
 OR (NEW.state<>'MISSED' AND NOT EXISTS(SELECT 1 FROM s35_frame WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane AND at<=NEW.at))
 THEN RAISE(ABORT,'s35 terminal invalid') END;
END;
CREATE TRIGGER IF NOT EXISTS s35_receipt_guard BEFORE INSERT ON s35_receipt BEGIN
 SELECT CASE WHEN EXISTS(SELECT 1 FROM s35_receipt WHERE game=NEW.game AND issue=NEW.issue)
 OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)
 OR NOT EXISTS(SELECT 1 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue AND due<=NEW.first_visible)
 OR EXISTS(SELECT 1 FROM s35_plan p JOIN s35_frame f ON p.game=f.game AND p.issue=f.issue
   WHERE p.game=NEW.game AND p.due=(SELECT due+60000 FROM s35_plan WHERE game=NEW.game AND issue=NEW.issue)
   AND NEW.first_visible<>f.prior_first)
 THEN RAISE(ABORT,'s35 receipt invalid') END;
END;
CREATE TRIGGER IF NOT EXISTS s35_learn_guard BEFORE INSERT ON s35_learn BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM s35_pending WHERE game=NEW.game AND issue=NEW.issue AND lane=NEW.lane
   AND received<NEW.at AND at<NEW.at)
 OR EXISTS(SELECT 1 FROM s35_clock WHERE game=NEW.game AND at>NEW.at)
 OR NEW.prior<>coalesce((SELECT version FROM s35_learn WHERE game=NEW.game ORDER BY at DESC,rowid DESC LIMIT 1),'seed')
 OR EXISTS(SELECT 1 FROM s35_learn WHERE game=NEW.game AND (issue=NEW.issue OR version=NEW.version))
 THEN RAISE(ABORT,'s35 learn invalid') END;
END;
CREATE TRIGGER IF NOT EXISTS s35_plan_update BEFORE UPDATE ON s35_plan BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_plan_delete BEFORE DELETE ON s35_plan BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_frame_update BEFORE UPDATE ON s35_frame BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_frame_delete BEFORE DELETE ON s35_frame BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_end_update BEFORE UPDATE ON s35_end BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_end_delete BEFORE DELETE ON s35_end BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_receipt_update BEFORE UPDATE ON s35_receipt BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_receipt_delete BEFORE DELETE ON s35_receipt BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_learn_update BEFORE UPDATE ON s35_learn BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
CREATE TRIGGER IF NOT EXISTS s35_learn_delete BEFORE DELETE ON s35_learn BEGIN SELECT RAISE(ABORT,'s35 immutable'); END;
