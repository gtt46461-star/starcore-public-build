package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OnlineStructureR24.*;

/** The online timeline is a second, independently denominated view. Its
 * high water mark, all gaps and each rechecked original belong to one lease. */
public final class OnlineStructureReadR24 {
    private static final int WIDTH=256;
    private final SQLiteDatabase db;
    private final String version;
    private final long first,last;
    private final int window,endpoint;
    public OnlineStructureReadR24(SQLiteDatabase db,String query){
        this.db=db;
        version=OriginalResearchR24.version(db);
        String[] choices=query.isEmpty()?new String[]{"32","3"}:query.split("/",-1);
        if(choices.length!=2||!choices[0].matches("8|32|128|512")||!choices[1].matches("[123]"))
            throw new IllegalArgumentException("R02_WINDOW_ENDPOINT");
        window=Arrays.binarySearch(StructureStudyR30R1.WINDOWS,Integer.parseInt(choices[0]));
        endpoint=Integer.parseInt(choices[1])-1;
        try(Cursor c=db.rawQuery("SELECT min(target),max(target) FROM "+TABLE,null)){
            if(!c.moveToFirst()||c.isNull(0)){first=last=0;}
            else{first=c.getLong(0);last=c.getLong(1);}
        }
        requireSnapshot();
    }
    private void requireSnapshot(){
        if(!version.equals(OriginalResearchR24.version(db)))throw new OriginalResearchR24.Changed();
    }
    private static double n(Object x){return MatrixContractR24.real(x);}
    private String observe(long ordinal,Map<String,Object> row){
        Saved f=saved(db,ordinal);
        if(f==null)return "NO_RECORDED_OPPORTUNITY";
        row.put("issue",f.issue);row.put("preDrawHash",f.hash);row.put("opened",f.deadline);
        row.put("prepared",f.prepared);row.put("reread",f.reopened);
        if(!"MEASURED".equals(f.state))return f.state;
        Label resolved=label(db,f.issue);
        if(resolved==null||resolved.seen<resolved.open)return "LABEL_UNAVAILABLE";
        try{
            if(!f.valid(db,System.currentTimeMillis(),true))return "PRE_DRAW_RECEIPT_MISSING";
            Map<String,Object> scores=score(f,resolved);
            String json=JsonR27.write(scores);
            try(Cursor c=db.rawQuery("SELECT observed_at,label_hash,score_hash FROM "+TABLE+
                    " WHERE target=? AND scores=?",new String[]{Long.toString(ordinal),json})){
                if(!c.moveToFirst()||c.getLong(0)<resolved.seen||!resolved.hash.equals(c.getString(1))||
                    !StatsR27.sha256(json).equals(c.getString(2)))return "LABEL_OR_SCORE_CHANGED";
            }
            Map<?,?> frozen=MatrixContractR24.map(JsonR27.parse(f.payload));
            List<?> p=(List<?>)frozen.get("p"),res=(List<?>)scores.get("residual"),
                a=(List<?>)scores.get("brier"),b=(List<?>)scores.get("baselineBrier");
            List<Object> positions=new ArrayList<>();
            double left=0,right=0;
            for(int pos=0;pos<10;pos++){
                int i=30*window+3*pos+endpoint;
                if(a.get(i)==null)return "WINDOW_UNAVAILABLE";
                left+=n(a.get(i));right+=n(b.get(i));
                positions.add(Arrays.asList(pos+1,p.get(i),res.get(i),a.get(i),b.get(i)));
            }
            row.put("producer",scores.get("producer"));row.put("labelHash",resolved.hash);
            row.put("cutoff",frozen.get("cutoff"));row.put("latestKnownAt",frozen.get("latestKnownAt"));
            row.put("forecastReceipt",f.key);row.put("reopenReceipt",f.sealKey);
            row.put("fields",Arrays.asList("position","p","yMinusP","loss","baseLoss"));
            row.put("positions",positions);row.put("model",left/10);row.put("baseline",right/10);
            row.put("value",(right-left)/10);
            return "VERIFIED_LIVE_STRUCTURE";
        }catch(IllegalArgumentException | ClassCastException | IndexOutOfBoundsException invalid){
            return "ORIGINAL_CONFLICT";
        }
    }
    public Map<String,Object> read(long page,java.util.function.BooleanSupplier proceed){
        requireSnapshot();
        long total=last==0?0:last-first+1,pages=Math.max(1,(total+WIDTH-1)/WIDTH);
        if(page<0||page>=pages)throw new IllegalArgumentException("R02_PAGE");
        long end=last-WIDTH*page,start=Math.max(first,end-WIDTH+1);
        List<Object> records=new ArrayList<>(),points=new ArrayList<>();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("viewId","R02");result.put("role",ROLE);result.put("researchOnly",true);
        result.put("window",StructureStudyR30R1.WINDOWS[window]);result.put("endpoint",StructureStudyR30R1.TARGETS[endpoint]);
        result.put("pageCount",pages);result.put("page",page+1);result.put("moreOriginals",page+1<pages);
        result.put("totalRows",total);result.put("fromOrdinal",start);result.put("throughOrdinal",end);
        result.put("snapshot",StatsR27.sha256(version+"|"+first+"|"+last+"|"+window+"|"+endpoint));
        result.put("status",total==0?"EMPTY":"INSUFFICIENT");
        result.put("points",points);result.put("sourceRecords",records);
        result.put("series",Arrays.asList("结构损失","基准损失","配对差"));
        long measured=0;
        if(total>0){
            ResearchGainR30R1 gain=new ResearchGainR30R1(start,end,64,4,200,ResearchGainR30R1.Loss.BINARY_BRIER);
            for(long t=start;t<=end;t++){
                if(!proceed.getAsBoolean())throw new android.os.OperationCanceledException();
                Map<String,Object> row=new LinkedHashMap<>();row.put("structureTarget",t);
                String status=observe(t,row);row.put("status",status);
                if("VERIFIED_LIVE_STRUCTURE".equals(status)){
                    gain.add(t,n(row.get("baseline")),n(row.get("model")));measured++;
                }
                records.add(row);
            }
            for(int j=0;j<records.size();j+=64){
                int count=0;
                double model=0,base=0;
                for(int k=j;k<Math.min(records.size(),j+64);k++){
                    Map<?,?> row=(Map<?,?>)records.get(k);
                    if(row.get("value")!=null){count++;model+=n(row.get("model"));base+=n(row.get("baseline"));}
                }
                Map<String,Object> p=ResearchObservatoryR30R1.point(Long.toString(start+j),
                        count==64?(base-model)/64:null,count,"每期十位平均，完整 64 期才绘制区块");
                p.put("stack",count==64?Arrays.asList(model/64,base/64,(base-model)/64):Arrays.asList(null,null,null));
                points.add(p);
            }
            ResearchGainR30R1.Estimate e=gain.estimate();
            result.put("completeBlocks",e.completeBlocks);result.put("lower95",e.lower95);
            result.put("upper95",e.upper95);result.put("meanPairedGain",e.meanBlockGain);
            result.put("analysisContractHash",e.analysisContractHash);
            if(e.completeBlocks>0)result.put("status","MEASURED_RESEARCH_ONLY");
        }
        Collections.reverse(records);
        result.put("verified",measured);result.put("pageRows",records.size());
        result.put("missing",records.size()-measured);
        requireSnapshot();
        return result;
    }
}
