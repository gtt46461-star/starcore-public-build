package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.FactorRulesR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.Cut;

/**
 * Bound and explain a frozen factor program. Readback does not have a
 * learner, cache or access to future labels. A full comparison is rebuilt
 * from the issuing prefix before admission, separate from this display.
 */
final class FactorSheetR24 {
    final int trials,restarts,axesChosen,generated,removed,open,depth;
    final int changed,recovered,used,observations,stale,shifts;
    final int changedSettled,corrected,damaged;
    final double gain;
    final String program;
    private int at,seen,levels,projected;
    private FactorSheetR24(Map<String,Object> raw,int available,int receipts,int predictions,int held){
        check(raw.size()==7);
        int[] x=SurfaceReceiptR24.cells(raw,"issued",6,Math.max(available*NODES,1));
        int[] t=SurfaceReceiptR24.cells(raw,"training",4,available*BOUND);
        int[] b=SurfaceReceiptR24.cells(raw,"branches",4,available*NODES);
        int[] f=SurfaceReceiptR24.cells(raw,"paired",3,receipts);
        int[] s=SurfaceReceiptR24.cells(raw,"search",4,1_500*(available+1+10000));
        observations=t[0];stale=t[2];shifts=t[3];
        trials=s[0];restarts=s[1];axesChosen=s[2];int eras=s[3];
        recovered=x[4];changed=x[5];used=x[1];
        generated=b[0];removed=b[1];open=b[2];depth=b[3];
        changedSettled=f[0];corrected=f[1];damaged=f[2];
        double delta=finite(raw.get("logGain"));gain=delta;
        check(x[0]+held<=available&&used<=x[0]&&observations<=Math.min(x[0],receipts)
                &&used<=x[2]&&x[2]<=used*NODES&&x[2]+x[3]<=x[0]*NODES
                &&recovered+changed<=Math.min(used,predictions)&&changedSettled<=changed
                &&corrected+damaged<=changedSettled&&(used>0||gain==0));
        check(generated<=observations*NODES&&generated-removed==open&&open<=NODES
                &&depth<=Math.min(generated,NODES)&&(generated==0)==(depth==0)
                &&(depth>0||used==0&&x[3]==0)&&axesChosen<=generated);
        check(t[1]<=observations*BOUND&&stale<=observations*BOUND-t[1]
                &&shifts<=Math.min(removed,restarts)&&restarts<=t[1]);
        int children=trials-eras*TRIALS-restarts;
        check(eras>=1&&eras<=10001&&children>=0&&children%FactorAxesR24.WIDTH==0
                &&children<=generated*(TRIALS-FactorAxesR24.WIDTH));
        check(raw.get("program") instanceof String);
        program=(String)raw.get("program");check(program.length()<=7*NODES+1);
        parse(10,0,null,null);
        check(at==program.length()&&seen==open&&levels<=depth&&projected<=axesChosen);
    }
    static FactorSheetR24 read(Map<String,Object> raw,int available,int receipts,int predictions,int held){
        check(available>=0&&available<=10000&&receipts>=0&&receipts<=available
                &&predictions>=0&&predictions<=available&&held>=0&&held<=available-predictions);
        return new FactorSheetR24(raw,available,receipts,predictions,held);
    }
    boolean improved(){return used>0&&gain>0&&corrected>=damaged;}
    boolean inactive(Cut cut){
        // An exact comparison against the predecessor is always mandatory.
        return cut==Cut.ONE_SPLIT&&depth<=1||cut==Cut.NO_RESTART&&restarts==0
                ||cut==Cut.NO_AXES&&axesChosen==0;
    }
    private static final String[] RANK={"转移秩","转移弯曲","窗口秩","窗口弯曲"};
    private static final String[] TRIPLE={"转移","转移平方","强度","间隔","转移×强度","转移×间隔","强度×间隔","三元剩余"};
    private static String name(int k,String role){
        if(k>=8)return k==8?"联合误差方向":"杠杆值";
        if(FactorLawR24.tensor(role))return TRIPLE[k];
        if(k<4)return RANK[k];
        String pair=RANK[(k-4)/2]+"与"+RANK[2+(k-4)%2];
        return pair+(FactorLawR24.PATH.equals(role)?"的三期面积":"的交互剩余");
    }
    private char take(){check(at<program.length());return program.charAt(at++);}
    private void parse(int size,int level,StringBuilder out,String role){
        char start=take();
        if(start=='.')return;
        check(start=='('&&size>1&&level<NODES&&++seen<=NODES);
        levels=Math.max(levels,level+1);
        int axis=take()-'0';check(axis>=0&&axis<FactorAxesR24.WIDTH&&take()=='/');
        if(axis>=8)projected++;
        int left=take()-'0';char direction=take();
        check(left>0&&left<size&&(direction=='+'||direction=='-'));
        if(out!=null){
            out.append("\n");
            for(int k=0;k<level;k++)out.append("　");
            out.append(name(axis,role)).append(" · ").append(size).append(" 取前 ").append(left)
                    .append(direction=='+'?" 提升组内权重":" 降低组内权重");
        }
        parse(left,level+1,out,role);
        parse(size-left,level+1,out,role);
        check(take()==')');
    }
    void append(StringBuilder out,String role){
        out.append("\n递归分支 · 新建 ").append(generated).append(" · 淘汰 ").append(removed)
                .append(" · 当前 ").append(open).append(" · 最深 ").append(depth).append(" 层")
                .append("\n已反馈 ").append(observations).append(" 期 · 反转重学 ").append(shifts)
                .append(" · 舍弃过期比较 ").append(stale)
                .append("\n分支参与 ").append(used).append(" 期 · 恢复预测 ").append(recovered)
                .append(" · 换号已揭晓 ").append(changedSettled).append("/").append(changed)
                .append(" · 改对 ").append(corrected).append(" · 改错 ").append(damaged)
                .append(String.format(Locale.ROOT," · 对数增益 %+.3f",gain));
        if(open==0)out.append("\n本段末无有效分支");
        else{
            at=seen=projected=levels=0;
            parse(10,0,out,role);
        }
    }
}
