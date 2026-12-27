package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.check;
import static com.ethk3.novaonepro.strategyv2.DiscoverySummaryR24.BYTE_CAP;

/**
 * Keep the original readback cap. Large generation receipts also contain
 * the unrelated null population and proposal catalogue. Scan the single
 * row as ordered BLOB pages; never ask for a complete oversized value,
 * and never store or trust a second, pre-rendered summary. Preserve exact
 * UTF-8 and numeric tokens of the selected original subtrees. The normal
 * decoder and evidence checks still own those subtrees.
 */
final class DiscoveryPagesR24 {
    // The wire record includes all audits. The decoded, selected
    // subtree remains capped at BYTE_CAP even in a multi-pass scan.
    static final int PAGE=16384,LIMIT=8*BYTE_CAP;
    static final String SQL="WITH RECURSIVE pages(p) AS (SELECT 0 UNION ALL SELECT p+"+PAGE+
            " FROM pages WHERE p+"+PAGE+"<CAST(? AS INTEGER)) "+
            "SELECT p,substr(CAST(g.detail_json AS BLOB),p+1,"+PAGE+") FROM r27_generation g CROSS JOIN pages "+
            "WHERE g.loop=? AND g.generation=? AND g.dataset_hash=? AND length(CAST(g.detail_json AS BLOB))="+
            "CAST(? AS INTEGER) ORDER BY p";
    static String read(SQLiteDatabase db,CancellationSignal cancel,int generation,String source,long bytes){
        return read(db,cancel,generation,source,bytes,null);
    }
    static Map<String,Object> board(SQLiteDatabase db,CancellationSignal cancel,int id,String source,long bytes){
        return DiscoverySectionsR24.board(id,source,part->read(db,cancel,id,source,bytes,part));
    }
    static String describe(SQLiteDatabase db,CancellationSignal cancel,int id,String source,long bytes){
        String view;
        try{view=read(db,cancel,id,source,bytes);}
        catch(DiscoverySectionsR24.Overflow full){
            return DiscoverySectionsR24.describe(id,source,part->read(db,cancel,id,source,bytes,part),bytes>3*BYTE_CAP);
        }
        return DiscoverySummaryR24.describe(id,source,view);
    }
    private static String read(SQLiteDatabase db,CancellationSignal cancel,int generation,String source,long bytes,
                               DiscoverySectionsR24 part){
        check(bytes>BYTE_CAP&&bytes<=LIMIT&&source!=null&&source.matches("[0-9a-f]{64}"));
        String n=Long.toString(bytes);
        String[] args={n,RuntimeR27.LOOP,Integer.toString(generation),source,n};
        try(Cursor c=db.rawQuery(SQL,args,cancel)){
            String text=project((int)bytes,offset->{
                cancel.throwIfCanceled();
                check(c.moveToNext()&&c.getLong(0)==offset&&!c.isNull(1));
                return c.getBlob(1);
            },part);
            check(!c.moveToNext());
            cancel.throwIfCanceled();return text;
        }
    }
    static boolean keep(String key){
        if(CoverageStudyR35.KEY.equals(key))return true;
        if(BoardParentsR24.KEY.equals(key)||BoardNominationR24.KEY.equals(key)||BoardTimingR24.KEY.equals(key)||BoardProcessNoteR24.KEY.equals(key))return true;
        if(PathStudyR24.keep(key)||RankDestinationNoteR24.KEY.equals(key)||DiscoveryTurnR24.KEY.equals(key)||StableSelectionR24.KEY.equals(key)||ActionDriftLedgerR24.KEY.equals(key))return true;
        if(MatrixReceiptR24.keep(key)||TripleReceiptR24.keep(key)||LagReceiptR24.keep(key)||OrderReceiptR24.keep(key)||CircuitReceiptR24.keep(key)||MotionReceiptR24.keep(key)||SurfaceReceiptR24.keep(key))return true;
        if(ProposalDiversityR24.KEY.equals(key)||ResearchSheetR24.KEY.equals(key)||"generation".equals(key)||"datasetHash".equals(key)||InductionLedgerR24.KEY.equals(key)
                ||DiscoveryCohortR24.KEY.equals(key)||TrajectoryStudyR24.KEY.equals(key)
                ||TrajectoryStudyR24.PAIR.equals(key)||TrajectoryStudyR24.NEXT.equals(key)
                ||RuleStudyR24.KEY.equals(key)||RuleStudyR24.PAIR.equals(key)
                ||ActionStudyR24.NEXT.equals(key)||BondStudyR24.NEXT.equals(key))return true;
        for(String k:ActionStudyR24.ROLES)if((ActionStudyR24.KEY+k).equals(key)||(ActionStudyR24.PAIR+k).equals(key))return true;
        for(String k:BondStudyR24.FIELDS)if((BondStudyR24.KEY+k).equals(key)||(BondStudyR24.PAIR+k).equals(key))return true;
        return false;
    }
    interface Fetch {byte[] page(int offset);}
    static String project(int bytes,Fetch fetch){
        return project(bytes,fetch,null);
    }
    static String project(int bytes,Fetch fetch,DiscoverySectionsR24 part){
        check(bytes>BYTE_CAP&&bytes<=LIMIT);
        var view=new DiscoveryPagesR24(bytes,fetch,part);
        view.object(0);
        check(view.offset==bytes);
        byte[] result=view.result.toByteArray();
        String text=new String(result,StandardCharsets.UTF_8);
        check(Arrays.equals(result,text.getBytes(StandardCharsets.UTF_8)));
        return text;
    }
    private final int length;
    private final Fetch fetch;
    private int offset;
    private boolean copying;
    private byte[] page;
    private final ByteArrayOutputStream result=new ByteArrayOutputStream(32768);
    private final DiscoverySectionsR24 section;
    private DiscoveryPagesR24(int length,Fetch fetch,DiscoverySectionsR24 part){
        this.length=length;this.fetch=fetch;section=part;
    }
    private int peek(){
        if(offset==length)return -1;
        if(page==null){
            page=fetch.page(offset);check(page!=null&&page.length==Math.min(PAGE,length-offset));
        }
        return page[offset%PAGE]&255;
    }
    private void put(int c){
        if(result.size()>=BYTE_CAP)throw new DiscoverySectionsR24.Overflow();
        result.write(c);
    }
    private int take(){
        int c=peek();check(c>=0);
        if(++offset%PAGE==0)page=null;
        if(section!=null)section.next(c);
        if(copying)put(c);return c;
    }
    private void string(){
        check(take()=='"');
        for(;;){
            int ch=take();check(ch>=32);
            if(ch=='"')return;
            if(ch!='\\')continue;
            int escape=take();
            if(escape=='u'){
                for(int i=0;i<4;i++)check(Character.digit((char)take(),16)>=0);
            }else check("\"\\/bfnrt".indexOf(escape)>=0);
        }
    }
    private void literal(String token){
        for(int j=0;j<token.length();j++)check(take()==token.charAt(j));
    }
    private boolean digit(){int x=peek();return x>='0'&&x<='9';}
    private void digits(){check(digit());do{take();}while(digit());}
    private void number(){
        if(peek()=='-')take();
        if(peek()=='0')take();else digits();
        if(peek()=='.'){take();digits();}
        if(peek()=='E'||peek()=='e'){
            take();
            if(peek()=='-'||peek()=='+')take();
            digits();
        }
    }

    private void value(int depth){
        check(depth<=96);
        int ch=peek();
        if(ch=='{')object(depth);
        else if(ch=='['){
            take();
            if(peek()!=']'){
                value(depth+1);
                while(peek()==','){take();value(depth+1);}
            }
            check(take()==']');
        }else if(ch=='"')string();
        else if(ch=='t')literal("true");
        else if(ch=='f')literal("false");
        else if(ch=='n')literal("null");
        else number();
    }
    private void object(int depth){
        check(take()=='{');
        if(depth!=0){
            if(peek()!='}')for(;;){
                string();check(take()==':');value(depth+1);
                if(peek()!=',')break;
                take();
            }
            check(take()=='}');return;
        }
        // Top-level keys of JsonR27 receipts are plain ASCII identifiers.
        // Enforce canonical order so an escaped or repeated name cannot
        // replace a subtree that a control verified on an earlier page.
        put('{');String prev="";boolean any=false;
        for(;;){
            check(take()=='"');StringBuilder name=new StringBuilder();
            for(int ch=take();ch!='"';ch=take()){
                check(ch>32&&ch<=126&&ch!='\\'&&name.length()<128);
                name.append((char)ch);
            }
            String key=name.toString();check(key.compareTo(prev)>0);prev=key;
            check(take()==':');
            if(keep(key)&&(section==null||section.key(key))){
                if(any)put(',');
                any=true;put('"');
                for(int i=0;i<key.length();i++)put(key.charAt(i));
                put('"');put(':');copying=true;
            }
            value(1);copying=false;
            if(section!=null)section.finishValue();
            if(peek()!=',')break;
            take();
        }
        check(take()=='}'&&any);put('}');
    }
}
