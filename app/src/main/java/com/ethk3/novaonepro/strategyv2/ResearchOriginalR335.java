package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.util.JsonReader;
import android.util.JsonToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;

/** Verifies the complete stored research summary without putting it or its frame in a CursorWindow. */
public final class ResearchOriginalR335 {
    public final Map<String,Object> fields = new HashMap<>();
    public String originalHash, frameHash;
    public Boolean eligibleForResearchR24(){
        if(Boolean.TRUE.equals(headR24.get("formalReadOnly")))return false;
        Object usable=headR24.get("usableResearchProduct");
        if(usable instanceof Boolean)return (Boolean)usable;
        return fields.get("supported") instanceof Boolean?(Boolean)fields.get("supported"):null;
    }
    public String intersectionHashR24(){return (String)headR24.get(IntersectionRowsR24.DIGEST);}
    public String lagHashR24(){return (String)headR24.get(LagResearchR24.DIGEST);}
    final Map<String,Object> headR24=new LinkedHashMap<>();
    final Map<String,Object> displayR24=new LinkedHashMap<>();
    Map<String,Object> expandedArchive;
    public Map<String,Object> display(Map<String,Object> cache){
        return expandedArchive==null?cache:new LinkedHashMap<>(expandedArchive);
    }
    // Capture only projection inputs on display reads. The digest still covers all streamed data.
    private static final class Selected extends Writer {
        final StringBuilder value=new StringBuilder();
        long remaining=2L*1024*1024;
        @Override public void write(char[] b,int off,int count)throws IOException{
            if((remaining-=count)<0)throw new IOException("DISPLAY_INPUT_BUDGET");
            value.append(b,off,count);
        }
        @Override public void flush(){}
        @Override public void close(){}
    }
    private static final Set<String> HEAD_R24=new HashSet<>(Arrays.asList("role","datasetHash","viewId",
            "fromOrdinal","throughOrdinal","reason","status","formalReadOnly","usableResearchProduct",
            ResearchDenominatorR24.COUNT,ResearchDenominatorR24.UNIT,ResearchDenominatorR24.MATCHED,"dependencyR24","studentHashR24","receiptHashR24",LagResearchR24.DIGEST,IntersectionRowsR24.DIGEST));
    private static final Set<String> PROJECTIONS = new HashSet<>(Arrays.asList("sourceContract","viewId",
            "inputHash","computationNs","mean","lower95","upper95","componentPath","counterfactualHash",
            "status","evaluatedIssues"));
    private static final Set<String> COMPONENT = new HashSet<>(Arrays.asList("checkpoint","runId","loss",
            "protocol","observedCalendarIssues","missingIssues","completeBlocks","incompleteBlocks",
            "incompleteFullBlocks","excludedTailIssues","blocks","supported"));
    private ResearchOriginalR335() {}

    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static String hex(byte[] data) {
        StringBuilder s=new StringBuilder(2*data.length);
        for(byte b:data) s.append(Character.forDigit((b&255) >> 4,16)).append(Character.forDigit(b&15,16));
        return s.toString();
    }
    // The source digest still covers every field, including large nested
    // policy documents. Keep only fields consumed by the display projector.
    // Its longest string input is clipped at 256 UTF-16 code units. Keeping
    // a longer prefix preserves the exact truncation and clipping count.
    private static List<Object> displayPoints(JsonReader in,Writer out,CancellationSignal cancel,Selected scratch)
            throws IOException{
        Set<String> display=new HashSet<>(ResearchFrameBoundR30R1.pointFields(false,true));
        List<Object> values=new ArrayList<>();
        in.beginArray();out.write('[');
        while(in.hasNext()){
            if(cancel!=null)cancel.throwIfCanceled();
            if(values.size()>=120)throw new IOException("RESEARCH_FRAME_POINT_PAGINATION_REQUIRED");
            if(!values.isEmpty())out.write(',');
            in.beginObject();out.write('{');
            String previous=null;
            Map<String,Object> point=new LinkedHashMap<>();
            while(in.hasNext()){
                String key=in.nextName();
                if(previous!=null){
                    if(previous.compareTo(key)>=0)throw new IOException("UNORDERED_OR_DUPLICATE_FRAME_KEY");
                    out.write(',');
                }
                previous=key;
                out.write(JsonR27.write(key));out.write(':');
                if(!display.contains(key)){canonical(in,out,cancel);continue;}
                if(in.peek()==JsonToken.STRING){
                    String raw=in.nextString();
                    out.write(JsonR27.write(raw));
                    point.put(key,raw.length()>512?raw.substring(0,512):raw);
                }else{
                    scratch.value.setLength(0);
                    canonical(in,scratch,cancel);
                    String raw=scratch.value.toString();
                    out.write(raw);point.put(key,JsonR27.parse(raw));
                }
            }
            in.endObject();out.write('}');values.add(point);
        }
        in.endArray();out.write(']');
        return values;
    }
    private static void canonical(JsonReader in, Writer out, CancellationSignal cancel) throws IOException {
        canonical(in,out,cancel,null,null);
    }
    private static void canonical(JsonReader in,Writer out,CancellationSignal cancel,ResearchOriginalR335 original,Selected selected) throws IOException {
        if (cancel!=null) cancel.throwIfCanceled();
        switch (in.peek()) {
            case BEGIN_OBJECT:
                in.beginObject(); out.write('{'); String previous=null;
                while(in.hasNext()) {
                    String key=in.nextName();
                    if(previous!=null) {
                        if(previous.compareTo(key)>=0) throw new IOException("UNORDERED_OR_DUPLICATE_FRAME_KEY");
                        out.write(',');
                    }
                    out.write(JsonR27.write(key)); out.write(':');
                    if(selected!=null&&"points".equals(key)&&in.peek()==JsonToken.BEGIN_ARRAY){
                        original.displayR24.put(key,displayPoints(in,out,cancel,selected));
                    }else if(selected!=null&&ResearchFrameBoundR30R1.neededForDisplayR24(key)){
                        selected.value.setLength(0);
                        canonical(in,selected,cancel);
                        String raw=selected.value.toString();
                        out.write(raw);
                        Object parsed=JsonR27.parse(raw);
                        original.displayR24.put(key,parsed);
                        if(HEAD_R24.contains(key)){
                            if(parsed instanceof Map||parsed instanceof List)throw new IOException("HEAD_NOT_SCALAR");
                            original.headR24.put(key,parsed);
                        }
                    }else if(original!=null&&HEAD_R24.contains(key)){
                        if(in.peek()==JsonToken.BEGIN_ARRAY||in.peek()==JsonToken.BEGIN_OBJECT)throw new IOException("HEAD_NOT_SCALAR");
                        StringWriter v=new StringWriter();
                        canonical(in,v,cancel);
                        out.write(v.toString());
                        original.headR24.put(key,JsonR27.parse(v.toString()));
                    }else canonical(in,out,cancel);
                    previous=key;
                }
                in.endObject(); out.write('}'); return;
            case BEGIN_ARRAY:
                in.beginArray(); out.write('['); boolean first=true;
                while(in.hasNext()) { if(!first) out.write(','); canonical(in,out,cancel); first=false; }
                in.endArray(); out.write(']'); return;
            case STRING: out.write(JsonR27.write(in.nextString())); return;
            case NUMBER: out.write(in.nextString()); return;
            case BOOLEAN: out.write(Boolean.toString(in.nextBoolean())); return;
            case NULL: in.nextNull(); out.write("null"); return;
            default: throw new IOException("INVALID_ORIGINAL_TOKEN");
        }
    }
    public static ResearchOriginalR335 read(SQLiteDatabase db,String run,CancellationSignal cancel) {
        return read(db,run,com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26,cancel,true,false);
    }
    /** Archived frames may be displayed after their original source and digest are verified. */
    public static ResearchOriginalR335 readForDisplay(SQLiteDatabase db,String run,String sourceCommit,CancellationSignal cancel){
        return read(db,run,sourceCommit,cancel,com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26.equals(sourceCommit),true);
    }
    private static ResearchOriginalR335 read(SQLiteDatabase db,String run,String commit,CancellationSignal cancel,boolean current,boolean display) {
        if(commit==null||!commit.matches("[0-9a-f]{40}"))throw new IllegalStateException("RESEARCH_ORIGINAL_COMMIT");
        if(cancel!=null) cancel.throwIfCanceled();
        String predicate=" FROM r30r1_analysis_run WHERE run_id=? AND source_commit=? AND status='COMMITTED'";
        // Most frames fit in one bounded scalar. This path needs no CursorWindow
        // or shared file descriptor. Large originals still stream from SQLite.
        String sql="SELECT CASE WHEN length(CAST(summary_json AS BLOB))<=131072 THEN summary_json END"+predicate;
        try(SQLiteStatement statement=db.compileStatement(sql)){
            statement.bindString(1,run);statement.bindString(2,commit);
            String compact=statement.simpleQueryForString();
            if(compact!=null){
                try{return decode(new ByteArrayInputStream(compact.getBytes(StandardCharsets.UTF_8)),commit,cancel,current,display);}
                catch(IOException malformed){throw new IllegalStateException("RESEARCH_ORIGINAL_READ_FAILED",malformed);}
            }
        }
        sql="SELECT CAST(summary_json AS BLOB)"+predicate;
        try(SQLiteStatement statement=db.compileStatement(sql)) {
            statement.bindString(1,run);statement.bindString(2,commit);
            ParcelFileDescriptor descriptor=statement.simpleQueryForBlobFileDescriptor();
            if(descriptor==null) throw new IOException("RESEARCH_DESCRIPTOR_UNAVAILABLE");
            return decode(new ParcelFileDescriptor.AutoCloseInputStream(descriptor),commit,cancel,current,display);
        } catch(IOException | android.database.sqlite.SQLiteBlobTooBigException | UnsupportedOperationException failure) {
            // Some SQLite bridges return closed or unusable file descriptors. Restart
            // at byte zero with a fresh hash. Never continue a partial frame.
            if(cancel!=null)cancel.throwIfCanceled();
            try {
                return decode(new ArchiveStreamR24(db,run,commit,cancel),commit,cancel,current,display);
            } catch(IOException invalid) {
                invalid.addSuppressed(failure);
                throw new IllegalStateException("RESEARCH_ORIGINAL_READ_FAILED",invalid);
            }
        }
    }
    private static ResearchOriginalR335 decode(InputStream stream,String commit,CancellationSignal cancel,boolean current,boolean display) throws IOException {
            MessageDigest full=digest();
            try(JsonReader reader=new JsonReader(new InputStreamReader(new DigestInputStream(stream,full),StandardCharsets.UTF_8))) {
                ResearchOriginalR335 result=new ResearchOriginalR335();
                reader.beginObject();
                while(reader.hasNext()) {
                    String key=reader.nextName();
                    if("frame".equals(key)) {
                        if(reader.peek()!=JsonToken.BEGIN_OBJECT || result.frameHash!=null) throw new IOException("INVALID_MACHINE_FRAME");
                        MessageDigest sha=digest();
                        OutputStream sink=new OutputStream() {
                            public void write(int b){sha.update((byte)b);}
                            public void write(byte[] bytes,int start,int length){sha.update(bytes,start,length);}
                        };
                        Writer writer=new BufferedWriter(new OutputStreamWriter(sink,StandardCharsets.UTF_8));
                        canonical(reader,writer,cancel,result,display?new Selected():null); writer.flush(); result.frameHash=hex(sha.digest());
                    } else if(display&&COMPONENT.contains(key)){
                        if(result.fields.containsKey(key))throw new IOException("DUPLICATE_COMPONENT_FIELD");
                        Selected selected=new Selected();
                        canonical(reader,selected,cancel);
                        result.fields.put(key,JsonR27.parse(selected.value.toString()));
                    } else if(PROJECTIONS.contains(key)) {
                        if(result.fields.containsKey(key)) throw new IOException("DUPLICATE_ORIGINAL_FIELD");
                        StringWriter value=new StringWriter(); canonical(reader,value,cancel);
                        result.fields.put(key,JsonR27.parse(value.toString()));
                    } else reader.skipValue();
                }
                reader.endObject();
                if(reader.peek()!=JsonToken.END_DOCUMENT) throw new IOException("ORIGINAL_TRAILING_DATA");
                result.originalHash=hex(full.digest());
                Object raw=result.fields.get("sourceContract");
                if(!(raw instanceof Map)||!commit.equals(((Map<?,?>)raw).get("source")))
                    throw new IllegalStateException("ORIGINAL_RESEARCH_SOURCE_MISMATCH");
                if(current&&!ResearchStoreR30R1.currentSource(commit,JsonR27.write(Collections.singletonMap("sourceContract",raw))))
                    throw new IllegalStateException("CURRENT_ORIGINAL_RESEARCH_SOURCE_REQUIRED");
                return result;
            }
    }
}
