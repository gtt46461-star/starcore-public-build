package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.*;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** Keep the limited original source independently of draw retention. Only
 * immutable proposal receipts are durable here. An absent or expired surface
 * leaves the original family available with its unchanged input bank. */
public final class TeacherTapeR24 {
    private TeacherTapeR24(){}
    public static final String STEP="R24_TEACHER_FACTOR_V1";
    static final String TABLE="r24_teacher_factor";
    private static final int MAGIC=0x24500501;
    public static void install(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(action TEXT NOT NULL PRIMARY KEY,candidate TEXT NOT NULL,"+
                "ast TEXT NOT NULL,position INTEGER NOT NULL,feature TEXT NOT NULL,digit INTEGER NOT NULL,"+
                "base TEXT NOT NULL,target TEXT NOT NULL,cutoff INTEGER NOT NULL,source_hash TEXT NOT NULL,"+
                "archive BLOB NOT NULL CHECK(length(archive)<=32768),lesson_hash TEXT NOT NULL,"+
                "model_hash TEXT NOT NULL,delta TEXT NOT NULL,proof TEXT NOT NULL,created INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_"+TABLE+" ON "+TABLE+"(created)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_fixed BEFORE UPDATE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'TEACHER_FACTOR_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_once BEFORE INSERT ON "+TABLE+
                " WHEN EXISTS(SELECT 1 FROM "+TABLE+" WHERE action=NEW.action) "+
                "BEGIN SELECT RAISE(ABORT,'TEACHER_FACTOR_IMMUTABLE'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS "+TABLE+"_keep BEFORE DELETE ON "+TABLE+
                " BEGIN SELECT RAISE(ABORT,'TEACHER_FACTOR_IMMUTABLE'); END");
    }

    // Complete finite set: at most one source per successful seeded family/variant.
    // O(122) originals, two cutoffs. No target label or live profile inside.
    static byte[] pack(TeacherLessonR24 lesson) {
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(25000);
            try(DataOutputStream w=new DataOutputStream(bytes)){
                w.writeInt(MAGIC);
                w.writeUTF(TeacherSurfaceR24.ABI);
                w.writeLong(lesson.previous.prefix.cutoff);
                w.writeLong(lesson.now.prefix.cutoff);
                List<Original> all=new ArrayList<>(lesson.previous.prefix.rows);
                all.add(lesson.now.prefix.rows.get(WIDTH-1));
                for(Original r:all) {
                    w.writeUTF(r.issue);
                    w.writeUTF(r.hash);
                    w.writeUTF(r.revision);
                    w.writeLong(r.opened);
                    w.writeLong(r.fetched);
                    w.writeLong(r.seen);
                    w.writeLong(r.confirmed);
                    for(int d:r.digits)w.writeByte(d);
                }
            }
            need(bytes.size()<=32768,"ARCHIVE_SIZE");
            return bytes.toByteArray();
        }catch(IOException e){throw new IllegalStateException("R24_ARCHIVE_ENCODING",e);}
    }

    static TeacherLessonR24 unpack(byte[] bytes,String digest) {
        need(bytes!=null&&bytes.length>0&&bytes.length<=32768&&sha256(bytes).equals(digest),"ARCHIVE_BYTES");
        List<Original> all=new ArrayList<>();
        try(DataInputStream r=new DataInputStream(new ByteArrayInputStream(bytes))){
            need(r.readInt()==MAGIC&&r.readUTF().equals(TeacherSurfaceR24.ABI),"ARCHIVE_HEADER");
            long prior=r.readLong(),cutoff=r.readLong();
            for(int k=0;k<=WIDTH;k++) {
                String issue=r.readUTF(),hash=r.readUTF(),revision=r.readUTF();
                long opened=r.readLong(),fetched=r.readLong(),seen=r.readLong(),confirmed=r.readLong();
                int[] row=new int[10];
                for(int i=0;i<10;i++)row[i]=r.readUnsignedByte();
                all.add(new Original(issue,opened,fetched,seen,confirmed,row,hash,revision,true));
            }
            need(r.read()==-1,"ARCHIVE_TAIL");
            String first=all.get(WIDTH-1).issue,last=all.get(WIDTH).issue;
            TeacherLessonR24 lesson=new TeacherLessonR24(
                    new LegacyPrefixR24("PK10",ROLE,first,last,prior,all.subList(0,WIDTH),WIDTH),
                    new LegacyPrefixR24("PK10",ROLE,last,TargetIssueResolver.next(last).targetIssue,
                            cutoff,all.subList(1,WIDTH+1),WIDTH));
            need(Arrays.equals(bytes,pack(lesson)),"ARCHIVE_ROUNDTRIP");
            return lesson;
        }catch(IOException e){throw new Unavailable("ARCHIVE_ENCODING");}
    }

    static boolean installed(SQLiteDatabase db){return FeatureProofR24.exists(db,TABLE);}

    static final class Choice {
        final String reason;
        final int digit;
        final String lesson,model,base,target;
        final long cutoff,deadline;
        final byte[] archive;
        final String input,contrast;
        final int position;
        final WindowClockR24 fence;
        String feature;
        Choice(String blocked,int p) {
            reason=blocked;position=p;digit=-1;lesson=null;archive=null;
            input=null;contrast=null;fence=null;
            model=base=target=null;cutoff=deadline=0;
        }
        Choice(TeacherLessonR24 lesson,int p,WindowClockR24 fence) {
            this.lesson=lesson.proof;position=p;this.fence=fence;
            model=lesson.main.id;base=lesson.now.prefix.base;target=lesson.now.prefix.target;
            cutoff=lesson.now.prefix.cutoff;deadline=lesson.now.prefix.rows.get(WIDTH-1).opened+55000L;
            need(p>=1 && p<=10,"POSITION");
            need(lesson.responds(p-1),"ZERO_EFFECT");
            reason="MEASURED";
            archive=pack(lesson);
            input=sha256(archive);
            digit=lesson.main.selected[p-1];
            contrast=JsonR27.write(lesson.contrast(p-1));
        }
        private String proof(String action,String candidate,String ast) {
            return sha256(JsonR27.write(Arrays.asList(TeacherSurfaceR24.ABI,action,candidate,ast,position,feature,
                    digit,base,target,cutoff,input,lesson,model,contrast)));
        }
        void insert(SQLiteDatabase db,String action,String candidate,CandidateAstR952 ast,long time) {
            need(db.inTransaction() && lesson!=null && ast.position==position &&
                    ast.graphSpec.featureOutputIds.contains(feature),"GRAPH");
            // Generation, canonical changes, a new head, or an elapsed
            // deadline must abort this proposal before any evidence lands.
            WindowClockR24 at=WindowClockR24.read(db);
            if(fence==null||at.token!=fence.token||!fence.same(at,true)||time<cutoff||
                    time>=deadline||!base.equals(RuleDirectorR24.latest(db)))
                throw new DevelopmentProductionCP12.Wait("WAIT_TEACHER_SOURCE_CHANGED");
            db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{action,candidate,ast.structuralHash,position,feature,digit,base,target,
                            cutoff,input,archive,lesson,model,contrast,
                            proof(action,candidate,ast.structuralHash),time});
        }
    }

    static Choice prepare(SQLiteDatabase db,String base,int p,long deadlineNs) {
        if(!installed(db))return new Choice("SCHEMA_UNAVAILABLE",p);
        if(System.nanoTime()+120000000L>=deadlineNs)return new Choice("WAIT_RESEARCH_BUDGET",p);
        long freeze=System.currentTimeMillis();
        try{
            if(!WindowClockR24.exact(db))return new Choice("WAIT_SOURCE_FENCE",p);
            WindowClockR24 at=WindowClockR24.read(db);
            try(Cursor head=db.rawQuery("SELECT open_time FROM draws WHERE issue=? AND dirty=0",new String[]{base})){
                if(!head.moveToFirst()||head.getLong(0)<=0||head.getLong(0)>=freeze
                        ||freeze>=head.getLong(0)+55000L)return new Choice("NO_TIMELY_DRAW_HEAD",p);
            }
            TeacherLessonR24 l=TeacherLessonR24.load(db,base,freeze);
            if(System.nanoTime()+10000000L>=deadlineNs)return new Choice("WAIT_RESEARCH_BUDGET",p);
            return new Choice(l,p,at);
        }catch(Unavailable missing){return new Choice(missing.reason,p);}
    }

    static String description(Choice choice,String family) {
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("family",family);
        if(choice!=null){
            row.put("teacherFactorStatus",choice.reason);
            if(choice.lesson!=null){
                row.put("lesson",choice.lesson);
                row.put("source",choice.input);
                row.put("model",choice.model);
                row.put("feature",choice.feature);
                row.put("digit",choice.digit);
            }
        }
        return StrictCanonicalJson.write(row);
    }

    static void verify(SQLiteDatabase db,String action,String candidate,CandidateAstR952 ast,String base,
                       String expected) {
        if(!installed(db)){
            need(expected==null,"MISSING_SCHEMA");
            return;
        }
        try(Cursor c=db.rawQuery("SELECT a.archive,a.source_hash,a.proof,a.feature,a.lesson_hash,a.model_hash,"+
                "a.position,a.digit,a.target,a.cutoff,a.created,a.delta,r.proposal_json FROM "+TABLE+
                " a JOIN research_action_v2 r ON r.action_id=a.action WHERE a.action=? AND a.candidate=? "+
                "AND a.ast=? AND a.base=?",new String[]{action,candidate,ast.structuralHash,base})){
            if(!c.moveToFirst()) {
                need(expected==null,"MISSING_READER");
                return;
            }
            need(c.getString(4).equals(expected),"PROPOSAL_BINDING");
            TeacherLessonR24 original=unpack(c.getBlob(0),c.getString(1));
            Choice reopened=new Choice(original,ast.position,null);
            reopened.feature=c.getString(3);
            LegacyPrefixR24 prefix=original.now.prefix;
            need(original.proof.equals(expected) && original.main.id.equals(c.getString(5))
                    && reopened.position==c.getInt(6) && reopened.digit==c.getInt(7)
                    && ast.graphSpec.featureOutputIds.contains(reopened.feature)
                    && prefix.base.equals(base) && prefix.target.equals(c.getString(8))
                    && prefix.cutoff==c.getLong(9) && prefix.cutoff<=c.getLong(10)
                    && c.getLong(10)<prefix.rows.get(WIDTH-1).opened+55000L
                    && reopened.contrast.equals(c.getString(11))
                    && description(reopened,ast.family.name()).equals(c.getString(12))
                    && reopened.proof(action,candidate,ast.structuralHash).equals(c.getString(2))
                    && !c.moveToNext(),"PROPOSAL_READBACK");
        }
    }

    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!installed(db))return;
        out.put("teacherProposalFactorR24",TrainingEvidenceR24.rows(db,
                "SELECT a.action,a.candidate,a.ast,a.position,a.feature,a.digit,a.base,a.target,a.cutoff,"+
                "a.source_hash,a.lesson_hash,a.model_hash,a.delta,a.proof,a.created,c.state "+
                "FROM "+TABLE+" a JOIN "+ModernFamilyFactoryCP12.CREATION+
                " c ON c.action_id=a.action AND c.ast_hash=a.ast AND c.candidate_id=a.candidate "+
                "ORDER BY a.created DESC LIMIT 12"));
    }
}
