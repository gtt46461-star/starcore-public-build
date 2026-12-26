package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchWorkBudgetR927;
import com.ethk3.novaonepro.SeedLedgerR35;
import java.util.*;
import java.nio.charset.StandardCharsets;
import static com.ethk3.novaonepro.SeedLedgerR35.LINK;
import static com.ethk3.novaonepro.r952.ModernSeedFactoryCP12.*;
import static com.ethk3.novaonepro.r952.RuleStreamR24.SOURCE;

/** Per-line proof, shared by fresh CP12 imports, partial upgrades and both
 * original consumers. Never renumber R24 entries, families or work in place. */
final class SeedBindingR35 {
    private SeedBindingR35(){}
    // An isolated R24 stream can predate the entire CP12 catalog. Its pointers
    // are not an admission source for the Director or a CP12 family.
    static boolean catalog(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name IN(?,?,?) LIMIT 1",
                new String[]{CHECKPOINT,IMPORT,LINK})){return c.moveToFirst();}
    }
    private static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",
                new String[]{LINK})){return c.moveToFirst();}
    }
    static MoleculeSeedPageCP12.Cursor tail(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT seq,offset_bytes,generation,prefix,sha_state,asset,revision"
                +" FROM "+LINK+" ORDER BY seq DESC LIMIT 1",null)){
            if(!c.moveToFirst())return MoleculeSeedPageCP12.Cursor.zero();
            need(ASSET_SHA.equals(c.getString(5))&&REVISION.equals(c.getString(6)),"R35_SEED_VERSION");
            return new MoleculeSeedPageCP12.Cursor(c.getInt(0),c.getLong(1),c.getLong(2),c.getString(3),c.getBlob(4));
        }
    }
    static boolean current(SQLiteDatabase db,Checkpoint cp){
        if(!installed(db))return false;
        MoleculeSeedPageCP12.Cursor end=tail(db);
        return end.generation<=cp.generation&&equalCursor(cp.material,end);
    }
    static String atoms(SeedRow row){
        return StrictCanonicalJson.write(new ArrayList<>(row.ast.graphSpec.manifest.atomSpecHashes));
    }
    static final String JOIN=" JOIN "+LINK+" l ON s.seed_hash=l.seed_hash AND s.position=l.position"
            +" AND s.source_hash=l.source_hash AND s.source_seed_id=l.source_id AND s.output_type=l.output_type"
            +" AND s.compiler_revision=l.revision AND s.alias_of IS NULL";
    // Shape/count alone cannot authenticate a catalog. The immutable ledger
    // fixes membership and byte order. Recompile the selected graph on read.
    static boolean members(SQLiteDatabase db,int n){
        try(Cursor c=db.rawQuery("SELECT count(*) FROM "+LINK+" l LEFT JOIN "+SOURCE
                +" s ON l.seed_hash=s.seed_hash WHERE s.state IS NOT 'VALIDATED' OR s.compiler_revision IS NOT l.revision"
                +" OR s.source_hash IS NOT l.source_hash OR s.source_seed_id IS NOT l.source_id"
                +" OR s.position IS NOT l.position OR s.output_type IS NOT l.output_type OR s.alias_of IS NOT NULL",null)){
            if(!c.moveToFirst()||c.getLong(0)!=0)return false;
        }
        return RuleStreamR24.number(db,"SELECT count(*) FROM "+LINK)==n;
    }

    // Build SHA continuations on the research worker. The SQL callback only
    // checks the predecessor, typed CAS and contiguous receipt insertion.
    static final class Page {
        final MoleculeSeedPageCP12.Page raw;
        final List<SeedRow> checked;
        private final List<Object[]> links=new ArrayList<>();
        Page(MoleculeSeedPageCP12.Page page,List<SeedRow> rows,long generation){
            raw=page;checked=new ArrayList<>(rows);
            need(page.authenticated&& !rows.isEmpty()&&rows.size()==page.rawRows.size(),"R35_SEED_PAGE_LENGTH");
            long offset=page.before.offset;
            ResumableSha256CP12 sha=ResumableSha256CP12.restore(page.before.shaState(),offset);
            String prior=page.before.prefix;
            for(int i=0;i<rows.size();i++){
                SeedRow r=rows.get(i);
                String line=page.rawRows.get(i);
                need(r.row==page.before.row+i&&r.raw.equals(line),"R35_SEED_PAGE_ORDER");
                byte[] bytes=(line+"\n").getBytes(StandardCharsets.UTF_8);
                sha.update(bytes,0,bytes.length);offset+=bytes.length;
                String prefix=sha.digestHex();
                if((r.row+1)%BATCH==0)need(SeedBlocksR35.at(r.row+1).equals(prefix),"R35_SEED_BLOCK_DRIFT");
                links.add(new Object[]{r.row+1,ASSET_SHA,REVISION,r.sourceId,r.sourceHash,r.position,r.hash,
                        r.outputType,r.ast.structuralHash,atoms(r),prior,prefix,offset,sha.checkpoint(),generation});
                prior=prefix;
            }
            need(offset==page.after.offset&&prior.equals(page.after.prefix)&&Arrays.equals(sha.checkpoint(),
                    page.after.shaState()),"R35_SEED_PREFIX_DIGEST");
        }
        void append(SQLiteDatabase db){
            SeedLedgerR35.require(db);
            MoleculeSeedPageCP12.Cursor now=tail(db);
            need(equalCursor(now,raw.before),"R35_SEED_PREDECESSOR_CHANGED");
            for(Object[] row:links){
                ResearchWorkBudgetR927.checkpointRealtime();
                db.execSQL("INSERT INTO "+LINK+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",row);
            }
            need(equalCursor(raw.after,tail(db)),"R35_SEED_READBACK");
        }
        String restore(SQLiteDatabase db,Checkpoint snapshot){
            need(same(snapshot,readCheckpoint(db))&&snapshot.scan.fullyVerified()
                    &&raw.after.row<=snapshot.material.row,"R35_SEED_RESTORE_RACE");
            if(raw.after.row==snapshot.material.row)
                need(equalCursor(raw.after,snapshot.material),"R35_SEED_OLD_PREFIX_MISMATCH");
            for(SeedRow r:checked)verifyLegacy(db,r);
            append(db);
            return "SEEDS_PREFIX_VERIFIED:"+raw.after.row+"/"+snapshot.material.row;
        }
    }

    static void verifyRow(SQLiteDatabase db,SeedRow row){
        try(Cursor c=db.rawQuery("SELECT l.ast_hash,l.atoms FROM "+SOURCE+" s"+JOIN
                +" WHERE s.seed_hash=? AND s.source_hash=? AND s.source_seed_id=? AND s.position=?"
                +" AND s.compiler_revision=? AND s.state='VALIDATED' AND s.graph_json=? AND l.asset=?",
                new String[]{row.hash,row.sourceHash,row.sourceId,""+row.position,REVISION,row.graphJson,ASSET_SHA})){
            need(c.moveToFirst()&&row.ast.structuralHash.equals(c.getString(0))&&atoms(row).equals(c.getString(1)),
                    "R35_SEED_INPUT_DRIFT");
        }
    }
    static SeedRow reopen(SQLiteDatabase db,String hash,int position){
        if(verifiedMaterializedCountR343(db)==0)
            throw new DevelopmentProductionCP12.Wait("WAIT_MOLECULE_CATALOG_VERIFICATION");
        try(Cursor c=db.rawQuery("SELECT l.seq,l.source_id,l.source_hash,s.graph_json FROM "+SOURCE+" s"+JOIN
                +" WHERE l.seed_hash=? AND l.position=? AND s.state='VALIDATED'",new String[]{hash,""+position})){
            if(!c.moveToFirst())throw new DevelopmentProductionCP12.Wait("WAIT_PROPOSED_ORIGINAL_SEED");
            SeedRow row=new SeedRow(StrictCanonicalJson.write(fields("graphHash",hash,"seedId",c.getString(1),
                    "sourceSha256",c.getString(2),"graph",StrictCanonicalJson.readObject(c.getString(3)))),c.getInt(0)-1,db);
            verifyRow(db,row);
            return row;
        }
    }

    static void use(SQLiteDatabase db,String action,int slot,SeedRow row,String recipe,String ast,String issue,long at){
        SeedLedgerR35.require(db);
        Checkpoint cp=readCheckpoint(db);
        if(cp==null||!cp.scan.fullyVerified()||cp.baseRow!=cp.material.row||!current(db,cp))
            throw new DevelopmentProductionCP12.Wait("WAIT_MOLECULE_CATALOG_VERIFICATION");
        verifyRow(db,row);
        try(Cursor c=db.rawQuery("SELECT l.seed_hash,l.ast_hash,u.input_ast,u.output_ast,u.issue,u.recipe,h.prefix,"
                +"u.last_prefix,u.through_seq FROM "+SeedLedgerR35.USE+" u JOIN "+LINK+" l ON l.seq=u.seq"
                +" JOIN "+LINK+" h ON h.seq=u.through_seq WHERE action_id=? AND slot=?",new String[]{action,""+slot})){
            if(c.moveToFirst()){
                need(row.hash.equals(c.getString(0))&&row.ast.structuralHash.equals(c.getString(1))
                        &&row.ast.structuralHash.equals(c.getString(2))&&ast.equals(c.getString(3))
                        &&issue.equals(c.getString(4))&&recipe.equals(c.getString(5))&&c.getString(6).equals(c.getString(7))
                        &&c.getInt(8)<=cp.material.row,"R35_SEED_USE_DRIFT");
                return;
            }
        }
        db.execSQL("INSERT INTO "+SeedLedgerR35.USE+" SELECT ?,?,l.seq,?,?,?,l.ast_hash,?,?,?"
                +" FROM "+SOURCE+" s"+JOIN+" WHERE s.seed_hash=? AND s.state='VALIDATED' AND l.asset=? AND l.revision=?",
                new Object[]{action,slot,cp.material.row,cp.material.prefix,recipe,ast,issue,at,row.hash,ASSET_SHA,REVISION});
        need(changes(db)==1,"R35_SEED_USE_SOURCE_CAS");
    }
}
