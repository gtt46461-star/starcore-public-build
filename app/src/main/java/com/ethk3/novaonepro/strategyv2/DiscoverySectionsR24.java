package com.ethk3.novaonepro.strategyv2;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * When a single projection fills the reader, scan the same byte-bounded
 * record in bounded passes. Never split a plan from its verdict.
 * All passes verify the original, unpartitioned receipt. No alternate
 * receipt is written, trusted, or substituted for the stored generation.
 */
final class DiscoverySectionsR24 {
    static final class Overflow extends IllegalStateException {
        Overflow(){super("R24_DISCOVERY_PROJECTION");}
    }
    interface Scan {String read(DiscoverySectionsR24 part);}
    private static final int BASE=1,MOTION=2,CIRCUIT=4,ORDER=8,LAG=16,TRIPLE=32,MATRIX=64,SURFACE=128,PATH=256;
    private final int mask;
    private final int[] sizes=new int[9];
    private int present,group;
    private static int group(String key){
        if(PathStudyR24.keep(key))return PATH;
        if(MotionReceiptR24.keep(key))return MOTION;
        if(CircuitReceiptR24.keep(key))return CIRCUIT;
        if(OrderReceiptR24.keep(key))return ORDER;
        if(LagReceiptR24.keep(key))return LAG;
        if(TripleReceiptR24.keep(key))return TRIPLE;
        if(MatrixReceiptR24.keep(key))return MATRIX;
        if(SurfaceReceiptR24.keep(key))return SURFACE;
        return BASE;
    }
    private final MessageDigest digest;
    private final byte[] chunk=new byte[8192];
    private int length;
    private boolean comma,inValue,ended;
    private DiscoverySectionsR24(int mask){
        this.mask=mask;
        try{digest=MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
        put("["+JsonR27.write(ResearchSheetR24.DOMAIN)+",false,{");
    }
    private void put(String token){
        flush();
        digest.update(token.getBytes(StandardCharsets.UTF_8));
    }
    private void flush(){
        if(length>0){digest.update(chunk,0,length);length=0;}
    }
    // Input keys are checked, strictly increasing JSON names. The original
    // seal is the canonical list [domain,false,{whole selected subset}].
    // Every retained value is also round-tripped on its owning pass.
    boolean key(String k){
        check(!ended&&!inValue);
        if(ResearchSheetR24.KEY.equals(k))return true;
        if(comma)put(",");
        put(JsonR27.write(k));put(":");comma=true;inValue=true;
        group=-1;
        if("generation".equals(k)||"datasetHash".equals(k))return true;
        int tag=group(k);
        present|=tag;
        group=Integer.numberOfTrailingZeros(tag);
        sizes[group]+=k.length()+4;
        return (mask&tag)!=0;
    }
    void next(int c){
        if(inValue){
            if(group>=0)sizes[group]++;
            chunk[length++]=(byte)c;
            if(length==chunk.length)flush();
        }
    }
    void finishValue(){inValue=false;}
    private String verify(Map<String,Object> record,int gen,String source){
        check(!ended&&!inValue);
        ended=true;put("}]");
        StringBuilder hex=new StringBuilder(64);
        for(byte b:digest.digest()){
            hex.append(Character.forDigit(b>>>4&15,16));
            hex.append(Character.forDigit(b&15,16));
        }
        String pin=hex.toString();
        check(pin.equals(record.get(ResearchSheetR24.KEY)));
        check(gen==count(record,"generation",Integer.MAX_VALUE)&&source.equals(record.get("datasetHash")));
        return pin;
    }
    private static Map<String,Object> exact(String original){
        check(original.length()<=DiscoverySummaryR24.BYTE_CAP);
        var r=row(JsonR27.parse(original));
        check(original.equals(JsonR27.write(r)));return r;
    }
    // One pass for the feedback map. All selected bytes still feed the
    // original complete record digest, including every skipped section.
    static Map<String,Object> board(int generation,String source,Scan scan){
        var base=new DiscoverySectionsR24(BASE);
        var r=exact(scan.read(base));
        base.verify(r,generation,source);
        return r;
    }
    private static final class Lines {
        final StringBuilder head;
        final String pin,last;
        final DiscoverySectionsR24 original;
        Lines(StringBuilder b,DiscoverySectionsR24 first,String p,String l){
            head=b;original=first;pin=p;last=l;
        }
    }
    private static Lines first(int gen,String source,Scan scan,int mask){
        var base=new DiscoverySectionsR24(mask);
        var r=exact(scan.read(base));
        String pin=base.verify(r,gen,source);
        var head=DiscoverySummaryR24.introduction(r,gen,source);
        if(head.length()!=0)head.append('\n');
        ResearchSheetR24.begin(head,r,gen,source);
        var rest=new StringBuilder();
        ResearchSheetR24.end(rest,r,gen,source);
        return new Lines(head,base,pin,rest.toString());
    }
    private static void append(int gen,String source,Scan scan,Lines result,int mask){
        var part=new DiscoverySectionsR24(mask);
        var r=exact(scan.read(part));
        check(result.pin.equals(part.verify(r,gen,source)));
        check(result.original.present==part.present&&(part.present&mask)==mask);
        ResearchSheetR24.relations(result.head,r,gen,source);
        SurfaceReceiptR24.append(result.head,r,gen,source);
        PathReceiptR24.append(result.head,r,gen,source);
    }
    static String describe(int gen,String source,Scan scan){
        return describe(gen,source,scan,false);
    }
    static String describe(int gen,String source,Scan scan,boolean measure){
        check(source!=null&&source.matches("[0-9a-f]{64}"));
        Lines rendered;
        try{rendered=first(gen,source,scan,measure?BASE:SURFACE-1);}
        catch(Overflow large){
            // The joint relation receipts can now exceed the first
            // projection on their own. Measure exact encoded lengths on
            // the verified base pass, then pack complete subtrees in UI
            // order. Every cursor must reproduce the very same full seal.
            rendered=first(gen,source,scan,BASE);
        }
        var first=rendered.original;
        int todo=first.present&~first.mask;
        check(todo!=0);
        while(todo!=0){
            int mask=0,bytes=256; // punctuation, receipt hash, id and generation
            for(int tag=MOTION;tag<=PATH;tag<<=1)if((todo&tag)!=0){
                int cost=first.sizes[Integer.numberOfTrailingZeros(tag)];
                if(mask!=0&&bytes+cost>DiscoverySummaryR24.BYTE_CAP)break;
                bytes+=cost;mask|=tag;
            }
            check(mask!=0);
            append(gen,source,scan,rendered,mask);
            todo&=~mask;
        }
        return rendered.head.append(rendered.last).toString();
    }
}
