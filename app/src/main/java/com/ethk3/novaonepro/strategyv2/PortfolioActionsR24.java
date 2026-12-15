package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/**
 * Same paid ordinals for every verified, unrevoked certificate. Target and
 * K3 are compared as a set. Changing rank order, temperatures, family or ID
 * does not create a new action. This is a behavioral count, not proof of
 * stochastic independence or a rule to combine conflicting selections.
 */
final class PortfolioActionsR24 {
    static final int WIDTH=720, CAP=32;
    static final int WIN=1<<14, ACTION=WIN-1;
    static final String FORMAT="COMMON_PAID_SUFFIX_720_K3_MASK_PLUS_RESULT_V1";
    static int encode(int pos,int a,int b,int c,int hit){
        if(pos<1||pos>10||a<1||a>10||b<1||b>10||c<1||c>10||a==b||b==c||a==c||(hit!=0&&hit!=1))
            throw new IllegalArgumentException("R24_PORTFOLIO_ACTION");
        return pos<<10|1<<(a-1)|1<<(b-1)|1<<(c-1)|hit*WIN;
    }
    static int code(SupportRowsR24.Original row){
        if(row==null)throw new IllegalArgumentException("R24_PORTFOLIO_ORIGINAL");
        if(row.act==0)return 0;
        var x=row.fact.f;
        return encode(x.pos,x.a,x.b,x.c,row.hit);
    }
    static final class Member {
        final String id;
        final long first;
        final PolicySpecR27 spec;
        Member(String id,long first,PolicySpecR27 spec){this.id=id;this.first=first;this.spec=spec;}
    }
    static Map<String,Object> read(SQLiteDatabase db,List<Member> active,long last,CancellationSignal cancel){
        if(active.size()>CAP)throw new IllegalArgumentException("R24_PORTFOLIO_CAP");
        long from=last-WIDTH+1;
        for(Member candidate:active)from=Math.max(from,candidate.first);
        if(active.isEmpty())return compare(last,Collections.emptyMap());
        if(from<1||last-from+1<CertificateGateR27.MIN_ACTS)throw new IllegalArgumentException("R24_PORTFOLIO_TOO_SHORT");
        var inputs=new TreeMap<String,int[]>();
        var sources=new HashMap<String,ClosedSegmentR24>();
        for(Member a:active){
            if(inputs.put(a.id,new int[(int)(last-from+1)])!=null)
                throw new IllegalArgumentException("R24_PORTFOLIO_DUPLICATE");
            ClosedSegmentR24 closed=ClosedSegmentR24.read(db,a.id);
            if(closed==null||closed.first!=a.first||!closed.endsAt(last))
                throw new IllegalArgumentException("R24_PORTFOLIO_NOT_CURRENT");
            sources.put(a.id,closed);
        }
        for(long p=from;p<=last;p+=SupportRowsR24.LIMIT){
            long through=Math.min(p+SupportRowsR24.LIMIT-1,last);
            var labels=SupportRowsR24.labels(db,p,through);
            for(Member a:active){
                if(cancel!=null)cancel.throwIfCanceled();
                var page=new SupportRowsR24(db,sources.get(a.id),p,through,labels,a.spec);
                int[] target=inputs.get(a.id);
                for(int i=0;i<page.valid.length;i++)target[(int)(p-from)+i]=code(page.valid[i]);
            }
        }
        return compare(last,inputs);
    }
    static Map<String,Object> compare(long last,Map<String,int[]> observations){
        if(last<1||observations.size()>CAP)throw new IllegalArgumentException("R24_PORTFOLIO_SHAPE");
        var actions=new TreeMap<String,int[]>(observations);
        TreeMap<String,List<String>> families=new TreeMap<>();
        var detail=new LinkedHashMap<String,Object>();
        int width=-1;
        for(var item:actions.entrySet()){
            int[] row=item.getValue();
            if(width<0)width=row.length;
            if(width>WIDTH||width<1||row.length!=width||last<width)throw new IllegalArgumentException("R24_PORTFOLIO_RAGGED");
            StringBuilder selection=new StringBuilder(2*width),results=new StringBuilder(2*width);
            int acts=0,hits=0;
            for(int x:row){
                int a=x&ACTION;
                if(x!=0){
                    if(x<0||x>=2*WIN||a>>10<1||a>>10>10||Integer.bitCount(a&1023)!=3)
                        throw new IllegalArgumentException("R24_PORTFOLIO_BITS");
                    acts++;if((x&WIN)!=0)hits++;
                }
                selection.append((char)(0x4000+a));results.append((char)(0x4000+x));
            }
            String signature=hash(FORMAT,last,width,selection.toString());
            if(acts>0)families.computeIfAbsent(signature,k->new ArrayList<>()).add(item.getKey());
            detail.put(item.getKey(),Arrays.asList(signature,hash(FORMAT,last,width,results.toString()),acts,hits));
        }
        long bothWays=0,splitWins=0;
        List<Object> pairs=new ArrayList<>();
        for(String a:actions.keySet())for(String b:actions.tailMap(a,false).keySet()){
            long same=0,left=0,right=0,both=0,different=0,liftA=0,liftB=0,bothLost=0;
            int[] x=actions.get(a),y=actions.get(b);
            for(int t=0;t<width;t++){
                if(x[t]==0&&y[t]==0)continue;
                if(x[t]==0){right++;continue;}
                if(y[t]==0){left++;continue;}
                both++;
                if((x[t]&ACTION)==(y[t]&ACTION)){
                    if(x[t]!=y[t])throw new IllegalArgumentException("R24_PORTFOLIO_LABEL_CONFLICT");
                    same++;
                }else different++;
                if((x[t]&WIN)==0&&(y[t]&WIN)==0)bothLost++;
                if((x[t]&WIN)>(y[t]&WIN))liftA++;
                if((y[t]&WIN)>(x[t]&WIN))liftB++;
            }
            if(left>0&&right>0)bothWays++;
            if(liftA>0&&liftB>0)splitWins++;
            pairs.add(Arrays.asList(a,b,left,right,both,same,different,bothLost,liftA,liftB));
        }
        var out=new LinkedHashMap<String,Object>();
        out.put("format",FORMAT);out.put("through",last);out.put("periods",Math.max(0,width));
        out.put("from",width<0?null:last-width+1);
        out.put("verifiedCertificates",actions.size());out.put("distinctNonemptyBehaviors",families.size());
        out.put("columns",Arrays.asList("actionHash","resultHash","acts","hits"));
        out.put("assets",detail);out.put("identityGroups",families);
        out.put("pairColumns",Arrays.asList("left","right","leftOnly","rightOnly","bothAct","sameK3","differentK3",
                "bothLost","leftWinsRightLoses","rightWinsLeftLoses"));
        out.put("pairs",pairs);out.put("twoWayCoveragePairs",bothWays);out.put("twoWayDiscordancePairs",splitWins);
        out.put("use","DESCRIPTIVE_ONLY_NO_CAUSAL_GAIN_OR_AUTHORITY");
        out.put("proof",hash(out));return out;
    }
    private PortfolioActionsR24(){}
}
