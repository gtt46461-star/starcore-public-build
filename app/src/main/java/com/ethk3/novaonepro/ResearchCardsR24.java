package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.*;
import com.ethk3.novaonepro.strategyv2.ResearchGraphSpecsR30R1;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;

/** A refresh is wholly local to its acquisition. No connection or database
 * transaction is kept alive between foreground ticks. */
final class ResearchCardsR24 {
    final ResearchPageStampR24 stamp;
    final Map<String,Panel> panels=new LinkedHashMap<>();
    final Map<String,String> displays=new LinkedHashMap<>();
    final Map<String,String> originals=new LinkedHashMap<>();
    boolean changed,independent;
    private static ResearchPageStampR24 probe(SQLiteDatabase db,int group,Handler ui,CancellationSignal stop){
        try{
            return ChartPageReadR34.read(stop,ui,3000,item->new ResearchPageStampR24(db,group,item));
        }catch(OperationCanceledException canceled){stop.throwIfCanceled();return null;}
        catch(RuntimeException incompatible){return null;}
    }
    ResearchCardsR24(SQLiteDatabase db,int group,Handler ui,CancellationSignal stop,
                     ResearchCardsR24 previous,boolean force){
        ResearchPageStampR24 before=probe(db,group,ui,stop);
        ResearchWorkbenchRepositoryR30R1.Page page=new ResearchWorkbenchRepositoryR30R1.Page(db,group);
        for(ResearchGraphSpecsR30R1.Spec spec:page.specs){
            stop.throwIfCanceled();
            Panel old=previous==null?null:previous.panels.get(spec.id);
            if(!force&&old!=null&&!old.status.startsWith("READ_")&&!previous.changed&&!previous.independent&&
                    before!=null&&before.matches(previous.stamp,spec.id)){
                panels.put(spec.id,old);
                displays.put(spec.id,previous.displays.get(spec.id));
                originals.put(spec.id,previous.originals.get(spec.id));
                continue;
            }
            Panel timeout=ResearchWorkbenchRepositoryR30R1.missing(spec,"READ_TIMEOUT","本图读取超时，可重新选择本组重试。");
            var source=new LinkedHashMap<String,Object>();
            Panel data=ChartPageReadR34.panel(stop,ui,5000,item->page.read(spec,item,source),timeout);
            originals.put(spec.id,ChartVisitsR24.original(spec.id,source));
            panels.put(spec.id,data);
            displays.put(spec.id,ChartVisitsR24.digest(data));
        }
        stamp=probe(db,group,ui,stop);
        independent=before==null||stamp==null||stamp.uncertain||before.uncertain;
        if(before!=null&&stamp!=null){
            for(ResearchGraphSpecsR30R1.Spec spec:page.specs){
                if(Objects.equals(before.keys.get(spec.id),stamp.keys.get(spec.id)))continue;
                changed=true;
                Panel waiting=ResearchWorkbenchRepositoryR30R1.missing(spec,"WAITING_ANALYSIS",
                        "核对过程中原件已更新，等待读取新一页。");
                panels.put(spec.id,waiting);originals.remove(spec.id);
                displays.put(spec.id,ChartVisitsR24.digest(waiting));
            }
        }
        stop.throwIfCanceled();
    }
}
