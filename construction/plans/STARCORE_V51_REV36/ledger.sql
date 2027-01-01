-- Executable, isolated shadow extension reference. Never run directly against a production DB.
PRAGMA foreign_keys=ON;
CREATE TABLE IF NOT EXISTS v51r36_scope(
 id TEXT PRIMARY KEY NOT NULL, game TEXT NOT NULL, protocol TEXT NOT NULL, source TEXT NOT NULL,
 begin_seq INTEGER NOT NULL, config_hash TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN('REPLAY','SHADOW','FIXTURE')),
 UNIQUE(game,protocol,source,begin_seq,config_hash,kind));
CREATE TABLE IF NOT EXISTS v51r36_form(
 id TEXT PRIMARY KEY NOT NULL, scope TEXT NOT NULL REFERENCES v51r36_scope(id),
 structure TEXT NOT NULL, mechanism TEXT NOT NULL, generation INTEGER NOT NULL CHECK(generation>=0),
 parent_a TEXT, parent_b TEXT, seed TEXT NOT NULL, spec_hash TEXT NOT NULL,
 UNIQUE(scope,id), UNIQUE(scope,spec_hash),
 FOREIGN KEY(scope,parent_a) REFERENCES v51r36_form(scope,id),
 FOREIGN KEY(scope,parent_b) REFERENCES v51r36_form(scope,id),
 CHECK((parent_a IS NULL AND generation=0 AND parent_b IS NULL) OR (parent_a IS NOT NULL AND generation>0)),
 CHECK(parent_b IS NULL OR parent_a<>parent_b));
CREATE TRIGGER IF NOT EXISTS v51r36_parent BEFORE INSERT ON v51r36_form WHEN NEW.generation>0 BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM v51r36_form WHERE scope=NEW.scope AND id=NEW.parent_a AND generation<NEW.generation)
 OR (NEW.parent_b IS NOT NULL AND NOT EXISTS(SELECT 1 FROM v51r36_form WHERE scope=NEW.scope AND id=NEW.parent_b AND generation<NEW.generation))
 THEN RAISE(ABORT,'BAD_PARENT') END;
END;
CREATE TABLE IF NOT EXISTS v51r36_choice(
 scope TEXT NOT NULL, seq INTEGER NOT NULL, arm TEXT NOT NULL, form TEXT NOT NULL, feature TEXT NOT NULL,
 published_ms INTEGER NOT NULL, last_ms INTEGER NOT NULL, frozen_ms INTEGER NOT NULL, cutoff_ms INTEGER NOT NULL,
 decision TEXT NOT NULL CHECK(decision IN('ISSUE','PASS')), pos INTEGER, mask INTEGER, reason TEXT NOT NULL,
 PRIMARY KEY(scope,seq,arm),FOREIGN KEY(scope,form) REFERENCES v51r36_form(scope,id),
 CHECK(last_ms<frozen_ms AND published_ms<frozen_ms AND frozen_ms<=cutoff_ms AND last_ms>0 AND published_ms>0),
 CHECK((decision='PASS' AND pos IS NULL AND mask IS NULL) OR
 (decision='ISSUE' AND typeof(pos)='integer' AND pos BETWEEN 1 AND 10 AND typeof(mask)='integer' AND mask BETWEEN 1 AND 1023 AND
 (((mask>>0)&1)+((mask>>1)&1)+((mask>>2)&1)+((mask>>3)&1)+((mask>>4)&1)+((mask>>5)&1)+((mask>>6)&1)+((mask>>7)&1)+((mask>>8)&1)+((mask>>9)&1))=3)));
CREATE TRIGGER IF NOT EXISTS v51r36_choice_frozen BEFORE UPDATE ON v51r36_choice BEGIN SELECT RAISE(ABORT,'FROZEN'); END;
CREATE TABLE IF NOT EXISTS v51r36_delta(
 scope TEXT NOT NULL, seq INTEGER NOT NULL, arm TEXT NOT NULL, revision INTEGER NOT NULL CHECK(revision>=0),
 consumer TEXT NOT NULL, head TEXT NOT NULL, original_ref TEXT NOT NULL, outcome_hash TEXT NOT NULL,
 available_ms INTEGER NOT NULL, committed_ms INTEGER NOT NULL, before_id TEXT NOT NULL, after_id TEXT NOT NULL,
 PRIMARY KEY(scope,seq,arm,revision,consumer,head), FOREIGN KEY(scope,seq,arm) REFERENCES v51r36_choice(scope,seq,arm),
 CHECK(available_ms>0 AND committed_ms>=available_ms));
CREATE TRIGGER IF NOT EXISTS v51r36_after BEFORE INSERT ON v51r36_delta BEGIN
 SELECT CASE WHEN NOT EXISTS(SELECT 1 FROM v51r36_choice c WHERE c.scope=NEW.scope AND c.seq=NEW.seq AND c.arm=NEW.arm
 AND c.frozen_ms<NEW.available_ms) THEN RAISE(ABORT,'FUTURE') END;
END;
CREATE TABLE IF NOT EXISTS v51r36_pointer(
 scope TEXT NOT NULL REFERENCES v51r36_scope(id), consumer TEXT NOT NULL, version TEXT NOT NULL,
 generation INTEGER NOT NULL CHECK(generation>=0),PRIMARY KEY(scope,consumer));
CREATE TABLE IF NOT EXISTS v51r36_evidence(
 scope TEXT NOT NULL REFERENCES v51r36_scope(id), event_id TEXT NOT NULL, seq INTEGER NOT NULL, stage TEXT NOT NULL,
 kind TEXT NOT NULL, cause TEXT NOT NULL, ref TEXT NOT NULL, body_hash TEXT NOT NULL, recorded_ms INTEGER NOT NULL,
 PRIMARY KEY(scope,event_id));
CREATE INDEX IF NOT EXISTS v51r36_by_seq ON v51r36_evidence(scope,seq,stage,event_id);
CREATE INDEX IF NOT EXISTS v51r36_by_arm ON v51r36_choice(scope,arm,seq);
CREATE INDEX IF NOT EXISTS v51r36_by_model ON v51r36_delta(scope,consumer,committed_ms);

-- This fixture is append-only for immutable facts. Purging is a separate
-- production retention task and must first preserve the active dependencies.
CREATE TRIGGER IF NOT EXISTS v51r36_generation BEFORE INSERT ON v51r36_form WHEN NEW.generation>0 BEGIN
 SELECT CASE WHEN NEW.generation<>1+(SELECT MAX(generation) FROM v51r36_form
 WHERE scope=NEW.scope AND id IN(NEW.parent_a,NEW.parent_b)) THEN RAISE(ABORT,'GENERATION') END;
END;
CREATE TRIGGER IF NOT EXISTS v51r36_scope_immutable_DELETE BEFORE DELETE ON v51r36_scope BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_scope_immutable_UPDATE BEFORE UPDATE ON v51r36_scope BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_scope_immutable_INSERT BEFORE INSERT ON v51r36_scope WHEN EXISTS(SELECT 1 FROM v51r36_scope WHERE id=NEW.id OR (game=NEW.game AND protocol=NEW.protocol AND source=NEW.source AND begin_seq=NEW.begin_seq AND config_hash=NEW.config_hash AND kind=NEW.kind)) BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_form_immutable_DELETE BEFORE DELETE ON v51r36_form BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_form_immutable_UPDATE BEFORE UPDATE ON v51r36_form BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_form_immutable_INSERT BEFORE INSERT ON v51r36_form WHEN EXISTS(SELECT 1 FROM v51r36_form WHERE id=NEW.id OR (scope=NEW.scope AND spec_hash=NEW.spec_hash)) BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_choice_immutable_DELETE BEFORE DELETE ON v51r36_choice BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_choice_immutable_INSERT BEFORE INSERT ON v51r36_choice WHEN EXISTS(SELECT 1 FROM v51r36_choice WHERE scope=NEW.scope AND seq=NEW.seq AND arm=NEW.arm) BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_delta_immutable_DELETE BEFORE DELETE ON v51r36_delta BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_delta_immutable_UPDATE BEFORE UPDATE ON v51r36_delta BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_delta_immutable_INSERT BEFORE INSERT ON v51r36_delta WHEN EXISTS(SELECT 1 FROM v51r36_delta WHERE scope=NEW.scope AND seq=NEW.seq AND arm=NEW.arm AND revision=NEW.revision AND consumer=NEW.consumer AND head=NEW.head) BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_evidence_immutable_DELETE BEFORE DELETE ON v51r36_evidence BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_evidence_immutable_UPDATE BEFORE UPDATE ON v51r36_evidence BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
CREATE TRIGGER IF NOT EXISTS v51r36_evidence_immutable_INSERT BEFORE INSERT ON v51r36_evidence WHEN EXISTS(SELECT 1 FROM v51r36_evidence WHERE scope=NEW.scope AND event_id=NEW.event_id) BEGIN SELECT RAISE(ABORT,'IMMUTABLE'); END;
