package com.ethk3.novaonepro.strategyv2;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * When a single projection fills the reader, scan the same byte-bounded
 * record twice. A pass retains the header and just ONE group of fields.
 * Both passes verify the original, unpartitioned receipt. No alternate
 * receipt is written, trusted, or substituted for the stored generation.
 */
final class DiscoverySectionsR24 {
    static final class Overflow extends IllegalStateException {
        Overflow(){super("R24_DISCOVERY_PROJECTION");}
    }
    interface Scan {String read(DiscoverySectionsR24 part);}
    private final boolean surface;
    private final MessageDigest digest;
    private final byte[] chunk=new byte[8192];
    private int length;
    private boolean comma,inValue,ended,found;
    private DiscoverySectionsR24(boolean surface){
        this.surface=surface;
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
        if("generation".equals(k)||"datasetHash".equals(k))return true;
        boolean included=SurfaceReceiptR24.keep(k)==surface;
        if(surface&&included)found=true;
        return included;
    }
    void next(int c){
        if(inValue){
            chunk[length++]=(byte)c;
            if(length==chunk.length)flush();
        }
    }
    void finishValue(){inValue=false;}
    private String verify(Map<String,Object> record,int gen,String source){
        check(!ended&&(!surface||found)&&!inValue);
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
    private static final class Lines {
        final StringBuilder head;
        final String pin,last;
        Lines(StringBuilder b,String p,String l){head=b;pin=p;last=l;}
    }
    private static Lines first(int gen,String source,Scan scan){
        var base=new DiscoverySectionsR24(false);
        var r=exact(scan.read(base));
        String pin=base.verify(r,gen,source);
        var head=DiscoverySummaryR24.introduction(r,gen,source);
        if(head.length()!=0)head.append('\n');
        ResearchSheetR24.begin(head,r,gen,source);
        var rest=new StringBuilder();
        ResearchSheetR24.end(rest,r,gen,source);
        return new Lines(head,pin,rest.toString());
    }
    static String describe(int gen,String source,Scan scan){
        check(source!=null&&source.matches("[0-9a-f]{64}"));
        // first() releases the first projection and decoded maps before
        // the second cursor is opened. Withhold all lines on any failure.
        Lines rendered=first(gen,source,scan);
        var part=new DiscoverySectionsR24(true);
        var records=exact(scan.read(part));
        check(rendered.pin.equals(part.verify(records,gen,source)));
        SurfaceReceiptR24.append(rendered.head,records,gen,source);
        return rendered.head.append(rendered.last).toString();
    }
}
