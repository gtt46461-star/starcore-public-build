package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixReceiptR24.n;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.FragmentArchiveR24.*;

/** Validate the inner comparison as well as the outer research digest.
 * An archived training example is never a posted prediction. */
final class FragmentReceiptR24 {
    private FragmentReceiptR24(){}
    static void show(StringBuilder text,Map<String,Object> record,int issued,int paid,int end){
        check(record.size()==6&&"COMPLETE_TRIPLE_HISTORY".equals(record.get("scope"))
                &&Boolean.FALSE.equals(record.get("formal"))&&Boolean.FALSE.equals(record.get("independent")));
        var blocks=list(record.get("blocks"),BANDS);
        text.append("\n分段转移学习 · 近 10 条连续记录作输入，历史仅取段内连续三期")
                .append("\n下列范围按原记录行距计算，断点不连边，历史样本不计命中");
        int supported=0;
        for(int j=0;j<BANDS;j++){
            var data=list(blocks.get(j),9);
            int seen=n(data,2),scored=n(data,3),active=n(data,4);
            int peak=n(data,5),external=n(data,6),joined=n(data,7);
            double gain=finite(data.get(8));
            check(n(data,0)==MARKS[j]&&n(data,1)==MARKS[j+1]&&active<=scored&&scored<=seen
                    &&scored<=paid&&seen<=issued&&seen<=Math.max(0,end-MARKS[j+1])
                    &&joined<=scored&&external<=peak&&peak<=capacity(j)
                    &&(joined==0)==(external==0));
            if(scored==0)check(peak==0&&gain==0.);
            else check(peak*2>=capacity(j)&&active<scored);
            supported+=active;
            if(seen==0)continue;
            text.append("\n向前 ").append(MARKS[j]+1).append("～").append(MARKS[j+1])
                    .append(" 条 · 已核对 ").append(scored).append('/').append(seen)
                    .append(" 次，参与合并 ").append(active).append(" 次，使用早期片段 ").append(joined).append(" 次");
            if(scored>0)text.append(String.format(Locale.ROOT,"，最多 %d 组完整转移，跨段来源最多 %d 组，对数得分变化 %+.4f",peak,external,gain));
        }
        text.append("\n连续窗口与原公式");proof(text,row(record.get("continuous")),paid);
        text.append("\n分段模型与此前结果");proof(text,row(record.get("archive")),Math.min(paid,supported));
    }
    private static void proof(StringBuilder text,Map<String,Object> source,int bound){
        var proof=new LinkedHashMap<>(source);
        var t=list(proof.remove("effect"),4);
        int paid=n(t,0),changed=n(t,1),won=n(t,2),lost=n(t,3);
        check(paid<=bound&&changed<=paid&&won+lost<=changed);
        SetExchangeR24.describe(text,proof,paid,changed,won,lost,true);
    }
}
