package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.K3ActionSpaceEngine;
import com.ethk3.novaonepro.V51Models;
import java.util.Map;

/** Read through the exact original at the boundary with the 1200-action
 * universe. The complete policy has a risk-adjusted site choice, which
 * need not coincide with the largest raw three-number mass. No other
 * combination is executable even if its uncalibrated sum is higher. */
final class BoardActionSurfaceR24 {
    private final double[] cells;
    private final int site;
    private final int original;
    private BoardActionSurfaceR24(int pos,int a,int b,int c,double[] values){
        site=pos;
        original=K3ActionSpaceEngine.globalOrdinal(pos,a,b,c);
        cells=values.clone();
    }
    static BoardActionSurfaceR24 read(Map<String,Object> proof,PolicySpecR27 spec,String policy,
            long target,String issue,int pos,double[] row,int a,int b,int c,long deadline,long revision,long schema){
        byte[] raw=ProbabilityOriginalR24.encode(row);
        if(spec.position==BoardProgramR24.DOMAIN){
            BoardFieldR24.Frame verified=BoardOriginalR24.original(proof,spec,policy,target,issue,pos,
                    raw,a,b,c,deadline,revision,schema);
            if(verified==null)throw new IllegalArgumentException("R24_FORMAL_BOARD_REQUIRED");
            return new BoardActionSurfaceR24(pos,a,b,c,verified.values);
        }
        if(!BoardOriginalR24.archived(proof,spec,policy,target,issue,pos,raw,a,b,c,deadline,revision,schema))
            throw new IllegalArgumentException("R24_FORMAL_BOARD_OWNER");
        return new BoardActionSurfaceR24(pos,a,b,c,row);
    }
    boolean joint(){return cells.length==100;}
    boolean selected(V51Models.PositionAction action){
        return K3ActionSpaceEngine.globalOrdinal(action.position,action.n1,action.n2,action.n3)==original;
    }
    double mass(V51Models.PositionAction a){
        // A historically fixed-position proof has just its one disclosed
        // vector. Keep its exact legacy arithmetic on every other row.
        if(!joint()&&a.position!=site)return .30d;
        int base=joint()?(a.position-1)*10:0;
        return cells[base+a.n1-1]+cells[base+a.n2-1]+cells[base+a.n3-1];
    }
    int project(V51Models.PositionAction[] actions,double[] masses,Integer[] order){
        K3ActionSpaceEngine.validateOrThrow(actions);
        int head=-1;
        for(int i=0;i<actions.length;i++){
            order[i]=i;
            masses[i]=mass(actions[i]);
            if(selected(actions[i]))head=i;
        }
        if(head<0)throw new IllegalStateException("R31_R27_FROZEN_HEAD_ABSENT");
        final int chosen=head;
        java.util.Arrays.sort(order,(i,j)->{
            if(i==chosen)return j==chosen?0:-1;
            if(j==chosen)return 1;
            int cmp=Double.compare(masses[j],masses[i]);
            if(cmp!=0)return cmp;
            var a=actions[i];var b=actions[j];
            return Integer.compare(K3ActionSpaceEngine.globalOrdinal(a.position,a.n1,a.n2,a.n3),
                    K3ActionSpaceEngine.globalOrdinal(b.position,b.n1,b.n2,b.n3));
        });
        return chosen;
    }
}
