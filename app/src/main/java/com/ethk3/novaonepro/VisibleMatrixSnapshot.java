package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.PositionFieldsR35;
import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35;
import com.ethk3.novaonepro.research.slowstage.WindowMatrixR35.Cut;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;

/**
 * A closed, detached view of a single frame. The declaration includes the
 * exact source revision, ordinal interval, support and both time bounds.
 * Incomplete windows never stand in for their nominal support.
 */
final class VisibleMatrixSnapshot {
    static final String ABI="R35.axis.site-token.sign-destination-minus-origin.L1,2,5,10.v1";
    private static final int[] WINDOWS={5000,3400,2000,1000,500,300,200,120,100,64,50,24,20,12};
    final String source,issue,digest;
    final long target,cutoff,latestFirst,latestValidation;
    final int depth;
    final Cut entire;
    final PositionFieldsR35 fields;
    private final Map<Integer,Cut> ranges;
    private final Map<Integer,int[]> marginal;
    private final byte[] board;

    private static void need(boolean ok,String code){
        if(!ok)throw new IllegalArgumentException("R35_MATRIX_"+code);
    }
    static VisibleMatrixSnapshot build(VisibleHistoryR35 input){
        need(input!=null&&input.depth>=12&&input.depth<=5000&&input.latest<input.cutoff,"HISTORY");
        return new VisibleMatrixSnapshot(input);
    }
    Cut full(int width){return ranges.get(width);}
    int count(int width,int site,int digit){
        int[] cells=marginal.get(width);
        need(cells!=null&&site>=0&&site<10&&digit>=0&&digit<10,"WINDOW_OR_AXIS");
        return cells[site*10+digit];
    }
    int token(int lag,int site){
        need(lag>=1&&lag<=depth&&site>=0&&site<10,"ORDERED_LAG");
        return board[(depth-lag)*10+site];
    }
    private VisibleMatrixSnapshot(VisibleHistoryR35 input){
        source=input.id;issue=input.target;cutoff=input.cutoff;depth=input.depth;
        target=TargetIssueResolver.sequenceOrdinalSU1(issue);
        board=new byte[10*depth];
        long first=0,admitted=0;
        WindowMatrixR35 window=new WindowMatrixR35(depth);
        int[] row=new int[10];
        for(int t=0;t<depth;t++){
            long at=input.firstAt(t),checked=input.visibleAt(t);
            need(at>0&&at<=checked&&checked<cutoff,"HIDDEN_SOURCE");
            for(int d=0;d<10;d++)board[t*10+d]=(byte)(row[d]=input.digitAt(t,d));
            window.append(target-depth+t,checked,row);
            first=Math.max(first,at);admitted=Math.max(admitted,checked);
        }
        latestFirst=first;latestValidation=admitted;
        entire=window.cut(target,cutoff);
        Map<Integer,Cut> cuts=new LinkedHashMap<>();
        for(int w:WINDOWS)if(w<=depth){
            window.shrink(w);
            cuts.put(w,w==depth?entire:window.cut(target,cutoff));
        }
        ranges=Collections.unmodifiableMap(cuts);
        int[] cells=new int[100];int support=0;
        Map<Integer,int[]> completed=new LinkedHashMap<>();
        for(int w:input.supports().keySet()){
            if(w>depth)break;
            while(support<w){
                int base=10*(depth-1-support++);
                for(int d=0;d<10;d++)cells[10*d+board[base+d]]++;
            }
            completed.put(w,cells.clone());
        }
        marginal=Collections.unmodifiableMap(completed);
        fields=new PositionFieldsR35(board);
        digest=hash();
    }
    private String hash(){
        try{
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(63000);
            try(DataOutputStream out=new DataOutputStream(bytes)){
                out.writeUTF(ABI);out.writeUTF(PositionFieldsR35.REVISION);out.writeUTF(source);
                out.writeLong(target);out.writeLong(cutoff);out.writeLong(latestFirst);out.writeLong(latestValidation);
                out.writeInt(depth);out.writeInt(marginal.size());
                for(Map.Entry<Integer,int[]> m:marginal.entrySet()){
                    out.writeInt(m.getKey());for(int x:m.getValue())out.writeShort(x);
                }
                out.writeInt(ranges.size());
                for(Cut c:ranges.values()){
                    out.writeInt(c.width);out.writeLong(c.latest);
                    for(int i=0;i<800;i++)out.writeShort(c.count(i));
                    for(int a=0;a<4;a++)out.writeShort(c.ticket(a));
                }
                for(int j=0;j<PositionFieldsR35.N;j++){
                    out.writeShort(fields.support(j));
                    for(int i=0;i<100;i++)out.writeDouble(fields.at(j,i));
                }
            }
            return StatsR27.sha256(bytes.toByteArray());
        }catch(IOException impossible){throw new IllegalStateException(impossible);}
    }

    // Retain bit-for-bit results of the first ordinary background control.
    double[] baseline(double[] alpha){
        need(alpha.length==100,"PARENT");
        double[] p=new double[100];
        for(int d=0;d<10;d++){
            double total=0;
            for(int k=0;k<10;k++)total+=alpha[d*10+k];
            for(int i=10*d;i<10*(d+1);i++)
                p[i]=(alpha[i]/total+entire.probability(0,i)+entire.probability(1,i))/3d;
        }
        return p;
    }
}
