package com.ethk3.novaonepro.r952;
import android.database.Cursor;import android.database.sqlite.SQLiteDatabase;import com.ethk3.novaonepro.DbStore;import java.io.*;import java.nio.charset.StandardCharsets;import java.util.*;
/** Sole pinned Atom catalog writer, prerequisite of existing IMPORT/seed/family lane. No scheduler or numerical evaluation. */
public final class AtomCatalogImportCP12 {
 private AtomCatalogImportCP12(){}
 public static final String TABLE="research_atom_catalog_import_cp12";public static final int PAGE_ROWS=96,PAGE_BYTES=65536,LINE_BYTES=8192;
 public static final class ImportCursor {
  public final long offset,generation;public final int row;public final String prefixHash,state;private final byte[] sha;
  private ImportCursor(long offset,int row,long gen,String prefix,String state,byte[] sha){this.offset=offset;this.row=row;generation=gen;prefixHash=prefix;this.state=state;this.sha=sha.clone();need(offset>=0&&offset<=AtomCatalogPinnedCP12.BYTES&&row>=0&&row<=AtomCatalogPinnedCP12.ROWS&&gen>=0&&Arrays.asList("IMPORTING","COMPLETE").contains(state),"ATOM_IMPORT_CURSOR");need(prefix.equals(ResumableSha256CP12.restore(this.sha,offset).digestHex()),"ATOM_IMPORT_PREFIX_HASH");if(state.equals("COMPLETE"))need(row==AtomCatalogPinnedCP12.ROWS&&offset==AtomCatalogPinnedCP12.BYTES&&prefix.equals(AtomCatalogPinnedCP12.SHA256),"ATOM_IMPORT_COMPLETE_IDENTITY");}
  public byte[] shaState(){return sha.clone();}
 }
 public static void schemaCP12(SQLiteDatabase db){need(db.inTransaction(),"ATOM_IMPORT_SCHEMA_TX");for(String sql:new String[]{"CREATE TABLE IF NOT EXISTS research_atom_catalog_import_cp12(\n asset_sha256 TEXT PRIMARY KEY CHECK(length(asset_sha256)=64),\n asset_name TEXT NOT NULL, expected_rows INTEGER NOT NULL CHECK(expected_rows>0), expected_bytes INTEGER NOT NULL CHECK(expected_bytes>0),\n next_row INTEGER NOT NULL DEFAULT 0 CHECK(next_row>=0 AND next_row<=expected_rows),\n next_offset INTEGER NOT NULL DEFAULT 0 CHECK(next_offset>=0 AND next_offset<=expected_bytes),\n prefix_sha256 TEXT NOT NULL CHECK(length(prefix_sha256)=64), sha_state BLOB NOT NULL CHECK(length(sha_state)=111),\n generation INTEGER NOT NULL DEFAULT 0 CHECK(generation>=0),\n state TEXT NOT NULL CHECK(state IN('IMPORTING','COMPLETE')), updated_at INTEGER NOT NULL,\n CHECK(state<>'COMPLETE' OR (next_row=expected_rows AND next_offset=expected_bytes AND prefix_sha256=asset_sha256)));","CREATE TRIGGER IF NOT EXISTS cp12_atom_catalog_identity BEFORE UPDATE ON research_atom_catalog_import_cp12\n WHEN NEW.asset_sha256<>OLD.asset_sha256 OR NEW.asset_name<>OLD.asset_name OR NEW.expected_rows<>OLD.expected_rows OR NEW.expected_bytes<>OLD.expected_bytes\n BEGIN SELECT RAISE(ABORT,'ATOM_CATALOG_IDENTITY_IMMUTABLE'); END;","CREATE TRIGGER IF NOT EXISTS cp12_revision_atom_catalog_insert AFTER INSERT ON research_atom_catalog_import_cp12 BEGIN\n INSERT OR REPLACE INTO research_row_revision_v2(source_table,source_rowid) VALUES('research_atom_catalog_import_cp12',NEW.rowid); END;","CREATE TRIGGER IF NOT EXISTS cp12_revision_atom_catalog_update AFTER UPDATE ON research_atom_catalog_import_cp12 BEGIN\n DELETE FROM research_row_revision_v2 WHERE source_table='research_atom_catalog_import_cp12' AND source_rowid=OLD.rowid;\n INSERT OR REPLACE INTO research_row_revision_v2(source_table,source_rowid) VALUES('research_atom_catalog_import_cp12',NEW.rowid); END;","CREATE TRIGGER IF NOT EXISTS cp12_revision_atom_catalog_delete AFTER DELETE ON research_atom_catalog_import_cp12 BEGIN\n DELETE FROM research_row_revision_v2 WHERE source_table='research_atom_catalog_import_cp12' AND source_rowid=OLD.rowid; END;"})db.execSQL(sql);}
 private static boolean installed(SQLiteDatabase db){try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{TABLE})){return c.moveToFirst();}}
 public static ImportCursor readCursorCP12(SQLiteDatabase db){need(installed(db),"ATOM_IMPORT_MIGRATION_REQUIRED");try(Cursor c=db.rawQuery("SELECT asset_name,expected_rows,expected_bytes,next_row,next_offset,prefix_sha256,sha_state,generation,state FROM "+TABLE+" WHERE asset_sha256=?",new String[]{AtomCatalogPinnedCP12.SHA256})){if(!c.moveToFirst()){ResumableSha256CP12 sha=new ResumableSha256CP12();return new ImportCursor(0,0,0,sha.digestHex(),"IMPORTING",sha.checkpoint());}need(c.getString(0).equals(AtomCatalogPinnedCP12.ASSET)&&c.getInt(1)==AtomCatalogPinnedCP12.ROWS&&c.getLong(2)==AtomCatalogPinnedCP12.BYTES,"ATOM_IMPORT_PINNED_MANIFEST");return new ImportCursor(c.getLong(4),c.getInt(3),c.getLong(7),c.getString(5),c.getString(8),c.getBlob(6));}}
 public static boolean completeCP12(SQLiteDatabase db){return installed(db)&&readCursorCP12(db).state.equals("COMPLETE");}
 public static final class Page {
  public final ImportCursor before,after;public final List<AtomSpecCP4> rows;public final String pageHash;
  private Page(ImportCursor a,ImportCursor b,List<AtomSpecCP4> rows){before=a;after=b;this.rows=Collections.unmodifiableList(new ArrayList<>(rows));String h=MatrixProjectionCP12.hash("ATOM_CATALOG_PAGE_CP12|"+AtomCatalogPinnedCP12.SHA256+'|'+a.row+'|'+a.offset+'|'+a.generation+'|'+a.prefixHash+'|'+b.row+'|'+b.offset+'|'+b.prefixHash);for(AtomSpecCP4 s:rows)h=MatrixProjectionCP12.hash(h+'|'+s.atomId+'|'+s.specHash+'|'+s.outputType+'|'+s.minimumHistory+'|'+s.missingPolicy);pageHash=h;}
 }
 /** Input begins exactly at cursor.offset; bounded offset opener must not skip/re-read earlier bytes. */
 public static Page preparePageCP12(InputStream atOffset,ImportCursor cursor,long deadlineNanos)throws IOException{
  need(atOffset!=null&&cursor!=null&&!cursor.state.equals("COMPLETE"),"ATOM_IMPORT_PREPARE_INPUT");
  if(System.nanoTime()+50000000L>=deadlineNanos)return null;
  ResumableSha256CP12 digest=ResumableSha256CP12.restore(cursor.sha,cursor.offset);
  ArrayList<AtomSpecCP4> rows=new ArrayList<>();
  int read=0,used=0;
  byte[] buffer=new byte[(int)Math.min(PAGE_BYTES,AtomCatalogPinnedCP12.BYTES-cursor.offset)];
  while(read<buffer.length){
   int n=atOffset.read(buffer,read,buffer.length-read);
   if(n<0)break;
   need(n>0,"ATOM_CATALOG_NO_INPUT_PROGRESS");read+=n;
  }
  int limit=com.ethk3.novaonepro.ResearchWorkBudgetR927.pageLimitR35(PAGE_ROWS);
  while(rows.size()<limit&&cursor.row+rows.size()<AtomCatalogPinnedCP12.ROWS){
   if(System.nanoTime()+50000000L>=deadlineNanos)break;
   int end=used;
   while(end<read&&buffer[end]!=10){
    need(buffer[end]!=13,"ATOM_CATALOG_NONCANONICAL_NEWLINE");
    need(end-used<LINE_BYTES,"ATOM_CATALOG_LINE_BOUND");end++;
   }
   if(end==read){
    if(read==PAGE_BYTES&&used>0)break; // Resume exactly at the unconsumed line.
    throw new IllegalStateException("ATOM_CATALOG_TRUNCATED");
   }
   String json=new String(buffer,used,end-used,StandardCharsets.UTF_8);
   byte[] bytes=json.getBytes(StandardCharsets.UTF_8);
   need(bytes.length==end-used,"ATOM_CATALOG_UTF8");
   for(int pos=0;pos<bytes.length;pos++)need(bytes[pos]==buffer[used+pos],"ATOM_CATALOG_UTF8");
   rows.add(AtomSpecCP4.fromAssetLine(json));
   used=end+1;
  }
  if(rows.isEmpty())return null;
  digest.update(buffer,0,used);
  long offset=cursor.offset+used;
  int next=cursor.row+rows.size();
  boolean eof=next==AtomCatalogPinnedCP12.ROWS;
  if(eof){
   need(offset==AtomCatalogPinnedCP12.BYTES&&used==read&&atOffset.read()==-1,"ATOM_CATALOG_TOTAL_BYTES_ROWS");
   need(digest.digestHex().equals(AtomCatalogPinnedCP12.SHA256),"ATOM_CATALOG_FULL_SHA256");
  }
  return new Page(cursor,new ImportCursor(offset,next,cursor.generation+1,digest.digestHex(),eof?"COMPLETE":"IMPORTING",digest.checkpoint()),rows);
 }
 /** Short sole-writer transaction: immutable metadata comparisons and generation/offset/prefix CAS only. */
 public static int applyPageCP12(SQLiteDatabase db,Page page,long now){need(db.inTransaction()&&page!=null&&page.rows.size()<=PAGE_ROWS,"ATOM_IMPORT_WRITER_TX");ImportCursor actual=readCursorCP12(db);boolean replay=actual.row==page.after.row&&actual.offset==page.after.offset&&actual.generation==page.after.generation&&actual.prefixHash.equals(page.after.prefixHash);need(replay||actual.row==page.before.row&&actual.offset==page.before.offset&&actual.generation==page.before.generation&&actual.prefixHash.equals(page.before.prefixHash),"ATOM_IMPORT_CURSOR_CAS");
  // Keep each statement below the existing bind and row caps. The readback
  // checks all immutable fields for every member including ignored inserts.
  for(int start=0;start<page.rows.size();start+=32){
   int end=Math.min(start+32,page.rows.size());
   StringBuilder sql=new StringBuilder("INSERT OR IGNORE INTO research_atom_spec_v2(atom_id,family,spec_version,params_json,position,output_type,min_history,spec_hash,missing_policy,state) VALUES");
   Map<String,AtomSpecCP4> check=new LinkedHashMap<>();
   List<Object> args=new ArrayList<>();
   for(int i=start;i<end;i++){
    AtomSpecCP4 s=page.rows.get(i);
    if(i>start)sql.append(',');
    sql.append("(?,?,?,?,?,?,?,?,?,?)");
    Collections.addAll(args,s.atomId,s.family,s.version,s.canonicalSpec,s.position,s.outputType,s.minimumHistory,s.specHash,s.missingPolicy,s.state);
    need(check.put(s.atomId,s)==null,"ATOM_CATALOG_DUPLICATE_ID");
   }
   db.execSQL(sql.toString(),args.toArray());
   String placeholders=String.join(",",Collections.nCopies(check.size(),"?"));
   try(Cursor c=db.rawQuery("SELECT family,spec_version,params_json,position,output_type,min_history,spec_hash,missing_policy,atom_id"
           +" FROM research_atom_spec_v2 WHERE atom_id IN ("+placeholders+")",check.keySet().toArray(new String[0]))){
    while(c.moveToNext()){
     AtomSpecCP4 s=check.remove(c.getString(8));
     need(s!=null&&c.getString(0).equals(s.family)&&c.getString(1).equals(s.version)&&c.getString(2).equals(s.canonicalSpec)
       &&c.getInt(3)==s.position&&c.getString(4).equals(s.outputType)&&c.getInt(5)==s.minimumHistory&&c.getString(6).equals(s.specHash)
       &&c.getString(7).equals(s.missingPolicy),"ATOM_IMPORT_IMMUTABLE_SPEC_CONFLICT");
    }
    need(check.isEmpty(),"ATOM_IMPORT_IMMUTABLE_SPEC_CONFLICT");
   }
  }
  if(replay)return actual.row;
  ResumableSha256CP12 empty=new ResumableSha256CP12();db.execSQL("INSERT OR IGNORE INTO "+TABLE+"(asset_sha256,asset_name,expected_rows,expected_bytes,next_row,next_offset,prefix_sha256,sha_state,generation,state,updated_at) VALUES(?,?,?,?,0,0,?,?,0,'IMPORTING',?)",new Object[]{AtomCatalogPinnedCP12.SHA256,AtomCatalogPinnedCP12.ASSET,AtomCatalogPinnedCP12.ROWS,AtomCatalogPinnedCP12.BYTES,empty.digestHex(),empty.checkpoint(),now});
  db.execSQL("UPDATE "+TABLE+" SET next_row=?,next_offset=?,prefix_sha256=?,sha_state=?,generation=?,state=?,updated_at=? WHERE asset_sha256=? AND next_row=? AND next_offset=? AND generation=? AND prefix_sha256=? AND state='IMPORTING'",new Object[]{page.after.row,page.after.offset,page.after.prefixHash,page.after.shaState(),page.after.generation,page.after.state,now,AtomCatalogPinnedCP12.SHA256,page.before.row,page.before.offset,page.before.generation,page.before.prefixHash});try(Cursor c=db.rawQuery("SELECT changes()",null)){need(c.moveToFirst()&&c.getInt(0)==1,"ATOM_IMPORT_CURSOR_CAS");}return page.after.row;
 }
 /** Preserve this invocation's write/commit cause; the Director owns retry and durable task state. */
 public static String drainOneCP12(final DbStore store,long deadlineNanos){if(completeCP12(store.readable()))return "ATOMS_COMPLETE:"+AtomCatalogPinnedCP12.ROWS;ImportCursor cursor=readCursorCP12(store.readable());long deadline=Math.min(deadlineNanos,System.nanoTime()+250000000L);try(com.ethk3.novaonepro.r952.MemoryBudgetCP4.Lease scratch=com.ethk3.novaonepro.RuntimeMemoryGuardR811.algorithmAtomMatrixBudget().acquire(524288);InputStream in=store.openResearchAtomCatalogAtCP12(cursor.offset)){final Page page=preparePageCP12(in,cursor,deadline);if(page==null)return "ATOMS_IMPORT_YIELD";Integer next=store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("CP12_ATOM_CATALOG_IMPORT",db->applyPageCP12(db,page,System.currentTimeMillis()));need(next!=null,"ATOM_IMPORT_COMMIT_FAILED");return (page.after.state.equals("COMPLETE")?"ATOMS_COMPLETE:":"ATOMS_IMPORTED:")+next+"/"+AtomCatalogPinnedCP12.ROWS;}catch(IOException e){throw new IllegalStateException("ATOM_CATALOG_IO",e);}}
 private static void need(boolean v,String code){if(!v)throw new IllegalStateException(code);}
}
