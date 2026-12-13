package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.RuntimeMemoryGuardR811;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.DigestException;
import static com.ethk3.novaonepro.r952.MatrixProjectionCP12.*;
import static com.ethk3.novaonepro.r952.MatrixHistoricalDrawCP12.*;
import static com.ethk3.novaonepro.r952.MatrixSnapshotBusR952.CheckpointCP4;

/** A paused projection stores an immutable small vector of historical regimes
 * and a rolling prefix hash. It never retains a graph, a lease or a SQL cursor.
 * Training, uncached predraw, and opportunistic pages use the same producer. */
final class MatrixStepsR24 {
    private MatrixStepsR24(){}
    static final class Page {
        final String proof;
        final int rows;
        private final byte[] modes;
        private final Prefix source;
        private final String matrix;
        private Page(Spec spec,Prefix prefix,String value,int n,byte[] modes){
            source=prefix;matrix=spec.matrixId;proof=value;rows=n;this.modes=modes;
        }
        void verify(Spec s,Prefix owner){
            require(owner==source&&matrix.equals(s.matrixId),"MATRIX_PREFIX_PAGE_SCOPE");
        }
    }
    static void require(boolean ok,String reason){if(!ok)throw new IllegalArgumentException(reason);}
    private static final class Chain {
        private final byte[] raw=new byte[32],message=new byte[144];
        private final MessageDigest digest;
        private static final String HEX="0123456789abcdef";
        Chain(String previous){
            try{digest=MessageDigest.getInstance("SHA-256");}
            catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
            for(int i=0;i<64;i++)message[i]=(byte)previous.charAt(i);
        }
        // Same ASCII bytes as prefix V1. Reuse storage and SHA engine per page.
        void add(Prefix p,int i,String issue){
            int n=64;
            message[n++]='|';
            for(int j=0;j<issue.length();j++)message[n++]=(byte)issue.charAt(j);
            message[n++]='|';
            String time=Long.toString(p.time(i));
            for(int j=0;j<time.length();j++)message[n++]=(byte)time.charAt(j);
            for(int pos=1;pos<=10;pos++){
                int d=p.digit(i,pos);
                require(d>=0&&d<=9,"DRAW_MATRIX_DIGIT");
                message[n++]='|';message[n++]=(byte)('0'+d);
            }
            digest.update(message,0,n);
            try{digest.digest(raw,0,raw.length);}
            catch(DigestException e){throw new IllegalStateException(e);}
            for(int j=0;j<32;j++){
                int x=raw[j]&255;
                message[2*j]=(byte)HEX.charAt(x>>>4);message[2*j+1]=(byte)HEX.charAt(x&15);
            }
        }
        String value(){return new String(message,0,64,java.nio.charset.StandardCharsets.US_ASCII);}
    }
    static Page advance(Spec spec,Prefix source,Page prior,int maxRows,long end,boolean offline){
        MatrixWarmR24.check(end);
        require(drawable(spec.type),"DRAW_MATRIX_TYPE");
        Partition p=new Partition(spec.type,spec.partition);
        int rows=p.required(spec.type,spec.window),start=source.size()-rows;
        require(start>=0&&maxRows>0,"WAIT_MATRIX_HISTORY");
        if(prior!=null)prior.verify(spec,source);
        int begin=start+(prior==null?0:prior.rows);
        int first=source.size()-width(spec);
        boolean conditional=p.regime>=0;
        byte[] modes=conditional?(prior==null?new byte[spec.window]:prior.modes.clone()):null;
        Chain chain=new Chain(prior==null?hash("CP12_DRAW_MATRIX_PREFIX_V1|"+spec.manifest+'|'+source.target()+'|'+spec.partition):prior.proof);
        String previous=begin==start?null:source.issue(begin-1);
        long base=MatrixSourceRouterCP12.issueOrdinal(source.issue(start));
        int i=begin,stop=begin+Math.min(source.size()-begin,maxRows);
        try(AtomWindowCP4 ring=conditional?new AtomWindowCP4(RuntimeMemoryGuardR811.algorithmAtomMatrixBudget()):null){
            if(conditional){
                int rebuild=Math.max(begin,first);
                for(int t=rebuild-100;t<rebuild;t++)ring.append(base+(t-start),source.digit(t,p.position));
            }
            AtomEvaluatorCP4.RegimeScoresR24 score=conditional?new AtomEvaluatorCP4.RegimeScoresR24(ring,50):null;
            for(;i<stop;i++){
                if((i-begin)%16==0){
                    if(offline&&i>begin&&System.nanoTime()+6_000_000L>=end)break;
                    MatrixWarmR24.check(end);
                }
                String issue=source.issue(i);
                require(issue.compareTo(source.target())<0&&(previous==null||TargetIssueResolver.exact(previous,issue).valid),
                        "DRAW_MATRIX_PIT_SEQUENCE");
                chain.add(source,i,issue);previous=issue;
                if(!conditional||i<first)continue;
                modes[i-first]=(byte)score.best();
                ring.append(base+(i-start),source.digit(i,p.position));
            }
        }
        return new Page(spec,source,chain.value(),i-start,modes);
    }
    static int width(Spec s){return s.type==Type.DriftMatrix?2*s.window:s.window;}
    static CheckpointCP4 finish(Spec spec,Prefix source,Page page,long end){
        MatrixWarmR24.check(end);
        require(drawable(spec.type),"DRAW_MATRIX_TYPE");
        Partition p=new Partition(spec.type,spec.partition);
        int rows=p.required(spec.type,spec.window);
        require(page!=null&&rows==page.rows&&source.size()>=rows,"MATRIX_PREFIX_INCOMPLETE");
        page.verify(spec,source);
        int start=source.size()-rows,first=source.size()-width(spec);
        String previous=source.issue(source.size()-1);
        require(TargetIssueResolver.exact(previous,source.target()).valid,"DRAW_MATRIX_TARGET_GAP");
        long base=MatrixSourceRouterCP12.issueOrdinal(source.issue(start));
        require(base+rows-1L==MatrixSourceRouterCP12.issueOrdinal(previous),"DRAW_MATRIX_ORDINAL_GAP");
        boolean conditional=p.regime>=0;
        boolean transition=conditional||spec.type==Type.TransitionMatrix;
        State state=empty(spec);
        for(int i=first;i<source.size();i++){
            if((i&31)==0)MatrixWarmR24.check(end);
            long ordinal=base+(i-start);
            if(conditional&&p.regime!=page.modes[i-first]){
                advanceThroughCP12(state,ordinal);continue;
            }
            int actual=source.digit(i,p.position);
            int prior=transition?source.digit(i-p.lag,p.source):actual;
            apply(state,ordinal,new Sample(ordinal,0,prior,actual,conditional?p.regime:actual,0,0,0,0,0),null);
        }
        MatrixWarmR24.check(end);
        String receipt=hash("CP12_DRAW_MATRIX_REPLAY|"+page.proof+'|'+spec.matrixId+'|'+previous);
        CheckpointCP4 cp=new CheckpointCP4(spec.type.name(),spec.partition,spec.window,spec.manifest,SCHEMA_HASH,
                0,previous,receipt,state.samples(),encode(state));
        MatrixWarmR24.check(end);
        return cp;
    }
}
