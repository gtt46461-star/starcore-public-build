package com.ethk3.novaonepro.research.slowstage.overlay;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** Research only. No repository, publication, acknowledgement or authorization methods. */
public final class InlineDelta {
    private InlineDelta(){}
    public interface Projector { byte[] apply(byte[] privateCopy,int[] previousDraw); }
    public interface Clock { long now(); }
    public static final class Published {
        private final String game,version;
        private final long at,validUntil,through;
        private final byte[] state;
        public Published(String game,String version,long at,long validUntil,long through,byte[] state){
            this.game=game;this.version=version;this.at=at;this.validUntil=validUntil;this.through=through;
            this.state=state==null?null:state.clone();
        }
        public byte[] copy(){return state==null?null:state.clone();}
    }
    /** A row from an independently verified frozen frame or an authoritative pending receipt.
     * parentDigest binds model bytes. sampleDigest binds the exact settled forecast record. */
    public static final class Row {
        private final String game,version,parentDigest,sampleDigest;
        private final long due,first,received;
        private final int[] draw;
        public Row(String g,String v,String p,String s,long d,long f,long r,int[] y){
            game=g;version=v;parentDigest=p;sampleDigest=s;due=d;first=f;received=r;draw=y==null?null:y.clone();
        }
    }
    public static final class Result {
        public final String reason;
        public final boolean shadowOnly=true;
        public final long originalPublication;
        private final byte[] temporary;
        private Result(String s,long p,byte[] x){reason=s;originalPublication=p;temporary=x==null?null:x.clone();}
        public byte[] inferenceCopy(){return temporary==null?null:temporary.clone();}
    }
    public static String digest(byte[] b){
        try{
            byte[] hash=MessageDigest.getInstance("SHA-256").digest(b);
            StringBuilder out=new StringBuilder();
            for(byte v:hash)out.append(Integer.toHexString((v&255)+256).substring(1));
            return out.toString();
        }catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static Result skip(String s){return new Result(s,-1,null);}
    private static boolean valid(int[] y){
        if(y==null||y.length!=10)return false;
        int mask=0;for(int v:y){if(v<1||v>10)return false;mask|=1<<v;}
        return mask==2046;
    }
    /** All metadata must come from ONE pre-cut read snapshot. T denotes target due time. */
    public static Result project(String game,long T,long latest,int depth,boolean verified,
            Published model,Row last,Row[] pending,boolean noEarlierDebt,Clock clock,Projector op){
        try{
            if(!verified||model==null||last==null||pending==null||clock==null||op==null)return skip("UNVERIFIED");
            if(T<120000||depth<24||depth>5000)return skip("FRAME");
            long prev=T-60000,cut=prev+4000,end=prev+5000;
            long now=clock.now();
            if(now<cut||now>end)return skip("TIME");
            if(!noEarlierDebt||pending.length!=1||pending[0]==null)return skip("QUEUE");
            Row r=pending[0];
            if(game==null||game.length()==0||!game.equals(model.game)||!game.equals(r.game)||!game.equals(last.game))return skip("GAME");
            if(model.version==null||model.version.length()==0||!model.version.equals(r.version)||!model.version.equals(last.version))return skip("VERSION");
            if(model.through!=prev-60000||r.due!=prev||last.due!=prev)return skip("GAP");
            if(model.at<model.through||model.at>=cut||now>=model.validUntil)return skip("STALE");
            if(r.first<prev||r.received<r.first||r.received>=cut||r.first!=last.first||
                    r.received!=last.received||latest<r.first||latest>=cut)return skip("VISIBILITY");
            if(!valid(last.draw)||!Arrays.equals(last.draw,r.draw))return skip("DRAW");
            if(model.state==null||model.state.length==0||!digest(model.state).equals(last.parentDigest)||
                !last.parentDigest.equals(r.parentDigest)||last.sampleDigest==null||
                !last.sampleDigest.matches("[0-9a-f]{64}")||!last.sampleDigest.equals(r.sampleDigest))return skip("DIGEST");
            byte[] projected=op.apply(model.copy(),r.draw.clone());
            if(projected==null||projected.length==0)return skip("EMPTY");
            long done=clock.now();
            if(done<now||done>end||done>=model.validUntil)return skip("OVERRUN");
            return new Result("TEMPORARY_ONLY",model.at,projected);
        }catch(RuntimeException ex){return skip("FAILED");}
    }
}
