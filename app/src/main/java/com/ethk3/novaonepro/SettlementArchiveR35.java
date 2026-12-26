package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import org.json.*;
import static com.ethk3.novaonepro.RetentionArchiveProtocolCP12.*;

/** Stream the existing CP12 CAS file off the writer. A row locator or an
 * archive-range summary alone is never an input. Do not materialize raw_json,
 * blobs, a model, or an arbitrary SQL identifier from an archive. */
final class SettlementArchiveR35 {
    static final String A="research_evidence_archive_v2",M="research_evidence_archive_member_v2";
    static final String D=DbHelper.TABLE_DRAWS,C=DbHelper.TABLE_R811_DRAW_CANONICAL,
            O=DbHelper.TABLE_R35_SHADOW_OBSERVATION,T=DbHelper.TABLE_R36_SETTLEMENT_TASK;
    static final String[] DRAW={"_id","issue","open_time","fetch_time","source_line","n1","n2","n3","n4","n5","n6",
            "n7","n8","n9","n10","dirty","dirty_reason","first_seen_at","draw_hash_version","draw_hash_v2"};
    static final String[] CONFIRMED={"target_issue","status","canonical_draw_hash","evidence_hash","source_count","conflict_count","updated_at"};
    static final String[] FROZEN={"target_issue","record_hash","pre_draw_frozen","settled","commit_at","snapshot_hash","history_hash",
            "game_code","base_issue","history_max_issue","position","n1","n2","n3","action_space_hash","deadline_at"};
    static final String[] DUTY={"target_issue","draw_issue","status","draw_hash","settlement_hash","completed_at"};
    static String[] fields(String name){
        if(D.equals(name))return DRAW;
        if(C.equals(name))return CONFIRMED;
        if(O.equals(name))return FROZEN;
        if(T.equals(name))return DUTY;
        throw new IllegalArgumentException("R35_UNKNOWN_RETENTION_TABLE");
    }
    static boolean relevant(String name){return D.equals(name)||C.equals(name)||O.equals(name)||T.equals(name);}
    private static void need(boolean ok,String message)throws IOException{
        if(!ok)throw new IOException("R35_ARCHIVE_"+message);
    }

    static final class Meta {
        final String id,table,hash,schema,manifest,request,summaryHash;
        final int count;
        Meta(SQLiteDatabase db,String archive)throws IOException{
            id=archive;
            try(Cursor c=db.rawQuery("SELECT source_table,row_count,archive_hash,relative_path,source_schema_hash,"
                    +"manifest_hash,state,summary_json,summary_hash FROM main."+A+" WHERE archive_id=?",new String[]{archive})){
                need(c.moveToFirst(),"INDEX_MISSING");
                table=c.getString(0);count=c.getInt(1);hash=c.getString(2);schema=c.getString(4);manifest=c.getString(5);
                String summary=c.getString(7);summaryHash=c.getString(8);
                need(relevant(table)&&c.getType(1)==Cursor.FIELD_TYPE_INTEGER&&count>0&&count<=MAX_PAGE
                        &&c.getLong(1)==count&&id.equals("RET-"+hash)&&Batch2ContractCoreR926.isSha256(hash)
                        &&(CAS_DIRECTORY+"/"+hash+".scrow").equals(c.getString(3))
                        &&Batch2ContractCoreR926.isSha256(schema)&&Batch2ContractCoreR926.isSha256(manifest),"IDENTITY");
                need(Arrays.asList("VERIFIED","REFERENCED","PRUNED").contains(c.getString(6)),"UNAVAILABLE");
                need(summary!=null&&summary.length()<=MAX_REQUEST&&sha(summary.getBytes(StandardCharsets.UTF_8)).equals(summaryHash)
                        &&!c.moveToNext(),"SUMMARY_HASH");
                try{
                    JSONObject json=new JSONObject(summary);
                    request=json.getString("requestId");
                    need("RETENTION_PAGE_CP12_1".equals(json.getString("revision"))&&json.getInt("rowCount")==count
                            &&Batch2ContractCoreR926.isSha256(request),"SUMMARY");
                }catch(JSONException invalid){throw new IOException("R35_ARCHIVE_SUMMARY",invalid);}
            }
        }

        List<Member> members(SQLiteDatabase db)throws IOException{
            List<Member> list=new ArrayList<>();
            int bytes=0;long previous=Long.MIN_VALUE;
            try(Cursor c=db.rawQuery("SELECT source_rowid,source_generation,key_canonical,source_key_hash,row_hash "
                    +"FROM main."+M+" WHERE archive_id=? AND source_table=? ORDER BY source_rowid LIMIT 129",
                    new String[]{id,table})){
                while(c.moveToNext()){
                    need(c.getType(0)==Cursor.FIELD_TYPE_INTEGER&&c.getType(1)==Cursor.FIELD_TYPE_INTEGER
                            &&c.getLong(0)>previous&&c.getLong(1)>=0&&c.getType(2)==Cursor.FIELD_TYPE_BLOB,"MEMBER");
                    previous=c.getLong(0);byte[] key=c.getBlob(2);
                    need(key.length>0&&key.length<=MAX_KEY&&(bytes+=key.length)<=MAX_KEY_TOTAL&&sha(key).equals(c.getString(3))
                            &&Batch2ContractCoreR926.isSha256(c.getString(4)),"KEY");
                    list.add(new Member(previous,c.getLong(1),key,c.getString(4)));
                }
            }
            need(list.size()==count,"MEMBERS_INCOMPLETE");
            return list;
        }
    }
    static final class Row {
        final String table,target;
        final Member index;
        private final Map<String,Object> cell;
        Row(String table,Member index,Map<String,Object> cell)throws IOException{
            this.table=table;this.index=index;this.cell=cell;
            target=text(D.equals(table)?"issue":"target_issue");
            need(TargetIssueResolver.isValid(target),"ISSUE");
        }
        String text(String key)throws IOException{
            Object v=cell.get(key);need(v instanceof String,"TEXT");return (String)v;
        }
        long integer(String key)throws IOException{
            Object v=cell.get(key);need(v instanceof Long,"INTEGER");return (Long)v;
        }
        Object[] values(){
            String[] names=fields(table);
            Object[] out=new Object[names.length];
            for(int i=0;i<names.length;i++)out[i]=cell.get(names[i]);
            return out;
        }
    }
    final Meta meta;
    final List<Row> rows;
    final long length;
    private SettlementArchiveR35(Meta meta,List<Row> rows,long length){
        this.meta=meta;this.rows=Collections.unmodifiableList(rows);this.length=length;
    }
    static SettlementArchiveR35 open(SQLiteDatabase db,File root,String id,RetentionRowCodecCP5.CancelCheck stop)throws IOException{
        if(db.inTransaction())throw new IllegalStateException("R35_ARCHIVE_NO_WRITER");
        Meta meta=new Meta(db,id);
        List<Member> members=meta.members(db);
        File f=casFile(root,meta.hash);
        need(f.isFile(),"BYTES_MISSING");
        List<Row> rows=new ArrayList<>();
        String[] snapshot={null};
        Set<String> keep=new HashSet<>(Arrays.asList(fields(meta.table))),issues=new HashSet<>();
        RetentionRowCodecCP5.ArchiveDigest digest;
        try(InputStream in=new BufferedInputStream(new FileInputStream(f),8192)){
            digest=RetentionRowCodecCP5.readVerify(in,new RetentionRowCodecCP5.RowConsumer(){
                RetentionRowCodecCP5.TableShape layout;
                Member index;
                Map<String,Object> fields;
                String key;
                ByteArrayOutputStream buf;
                int kind;
                Charset encoding;
                public void beginTable(RetentionRowCodecCP5.TableShape shape)throws IOException{
                    layout=shape;snapshot[0]=shape.snapshotId;
                    need(shape.tableName.equals(meta.table)&&shape.schemaHash.equals(meta.schema)
                            &&shape.orderedColumns.containsAll(keep),"SHAPE");
                    encoding=Charset.forName(shape.sqliteEncoding);
                }
                public void beginRow(long ordinal,byte[] pk)throws IOException{
                    need(ordinal==rows.size()&&ordinal<meta.count,"COUNT");
                    index=members.get((int)ordinal);
                    need(Arrays.equals(pk,index.key()),"ROW_KEY");
                    fields=new LinkedHashMap<>();
                }
                private void flush()throws IOException{
                    if(key==null)return;
                    byte[] bytes=buf.toByteArray();
                    if(kind==RetentionRowCodecCP5.NULL)fields.put(key,null);
                    else if(kind==RetentionRowCodecCP5.INTEGER)fields.put(key,ByteBuffer.wrap(bytes).getLong());
                    else if(kind==RetentionRowCodecCP5.TEXT)fields.put(key,encoding.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString());
                    else throw new IOException("R35_ARCHIVE_CELL");
                    key=null;buf=null;
                }
                public void cellHeader(int column,int type,long size)throws IOException{
                    flush();String name=layout.orderedColumns.get(column);
                    if(!keep.contains(name))return;
                    need(size<=4096,"CELL_SIZE");
                    key=name;kind=type;buf=new ByteArrayOutputStream((int)size);
                }
                public void cellBytes(int col,byte[] b,int offset,int count){if(key!=null)buf.write(b,offset,count);}
                public void endRow(String sha)throws IOException{
                    flush();need(sha.equals(index.rowHash)&&fields.size()==keep.size(),"ROW_HASH");
                    Row row=new Row(meta.table,index,fields);
                    need(issues.add(row.target),"DUPLICATE");
                    rows.add(row);
                }
                public void endTable(RetentionRowCodecCP5.ArchiveDigest total)throws IOException{
                    need(total.rowCount==meta.count,"ROWS");
                }
            },stop);
        }
        need(digest.byteCount==f.length()&&meta.hash.equals(digest.rawSha256),"FILE_HASH");
        need(meta.manifest.equals(manifestByRequest(meta.request,meta.hash,digest.byteCount,snapshot[0],
                digest.rowHashChainRoot,members)),"MANIFEST");
        return new SettlementArchiveR35(meta,rows,digest.byteCount);
    }
}
