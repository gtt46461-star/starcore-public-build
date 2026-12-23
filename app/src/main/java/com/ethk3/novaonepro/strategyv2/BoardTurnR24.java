package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardRaceR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Paired exposure accounting on the two pre-draw streams. Row = choice
 * without new labels. Column = choice using only already arrived labels.
 * An absent ticket has a different meaning from an explicit abstention.
 * On the diagonal the number set may change, the physical site cannot.
 * No other position receives credit for a realized hit.
 */
public final class BoardTurnR24 {
    static final String KEY="tenSiteFeedbackR24",VERSION="PAIRED_POSITION_FLOW_1";
    static final int CELLS=100,COUNT=0,DIFFERENT=1,BETTER=2,WORSE=3,SHARED=4;
    static final int ONLY_NEW=0,ONLY_FIXED=1,MISSING_FIXED=2,MISSING_NEW=3;
    private BoardTurnR24(){}

    public static final class Half {
        final int[][] cells=new int[CELLS][5];
        final int[][] singles=new int[4][2];
        int kept,changed,sameSite,plus,minus,tiedHits;
        int fixedSites,learnedSites;
        public int common(){return kept;}
        public int crossed(){return changed-sameSite;}
        public int newNumbers(){return sameSite;}
        public int recovered(){return plus;}
        public int lost(){return minus;}
        public int learned(){return tiedHits+plus;}
        public int stopped(){return tiedHits+minus;}
        public int countAt(int k){return cells[k][COUNT];}
        public int changedAt(int k){return cells[k][DIFFERENT];}
        public int savedAt(int k){return cells[k][BETTER];}
        public int lostAt(int k){return cells[k][WORSE];}
        public int learnedAt(int k){return cells[k][SHARED]+savedAt(k);}
        public int fixedAt(int k){return cells[k][SHARED]+lostAt(k);}
        public int single(int kind,boolean hits){return singles[kind][hits?1:0];}

        private void one(int arm,int mark){
            singles[arm][0]++;singles[arm][1]+=mark>>>16;
        }
        private int site(int mark){
            int value=mark&~HIT;
            int i=(value>>>11)-1;
            check(mark>0&&i>=0&&i<10&&(value&1024)==0&&Integer.bitCount(value&1023)==3);
            return i;
        }
        void add(int a,int b){
            check(a>=-1&&b>=-1);
            if(a<=0&&b<=0)return;
            int i=a>0?site(a):-1,j=b>0?site(b):-1;
            if(i>=0)fixedSites|=1<<i;
            if(j>=0)learnedSites|=1<<j;
            if(a<=0){one(a==0?ONLY_NEW:MISSING_FIXED,b);return;}
            if(b<=0){one(b==0?ONLY_FIXED:MISSING_NEW,a);return;}
            int[] c=cells[10*i+j];
            c[COUNT]++;kept++;
            if((a&~HIT)!=(b&~HIT)){
                c[DIFFERENT]++;changed++;
                if(i==j)sameSite++;
            }else check(a==b);
            if((a&HIT)==(b&HIT)){
                if((a&HIT)!=0){c[SHARED]++;tiedHits++;}
            }else if((a&HIT)==0){c[BETTER]++;plus++;}
            else {c[WORSE]++;minus++;}
        }
        public int times(boolean learned){
            int k=learned?ONLY_NEW:ONLY_FIXED;
            return kept+single(k,false)+single(k+2,false);
        }
        public int hits(boolean learned){
            int k=learned?ONLY_NEW:ONLY_FIXED;
            return (learned?learned():stopped())+single(k,true)+single(k+2,true);
        }
        void verify(boolean learned,int n,int wins,int sites){
            check(n==times(learned)&&wins==hits(learned)&&sites==(learned?learnedSites:fixedSites));
        }
        // A paired loss is a single discordant date, even if all ten
        // forecast rows differed. A Hoeffding-scale margin is used as a
        // training safeguard only. The dates need not be independent.
        boolean adverse(){
            int n=plus+minus;
            return n>0&&minus>plus&&minus-plus>=StrictMath.sqrt(2.*n*StrictMath.log(20.));
        }
        void merge(Half x){
            for(int k=0;k<CELLS;k++)for(int j=0;j<5;j++)cells[k][j]+=x.cells[k][j];
            for(int k=0;k<4;k++)for(int j=0;j<2;j++)singles[k][j]+=x.singles[k][j];
            kept+=x.kept;changed+=x.changed;sameSite+=x.sameSite;
            plus+=x.plus;minus+=x.minus;tiedHits+=x.tiedHits;
            fixedSites|=x.fixedSites;learnedSites|=x.learnedSites;
        }
        List<Object> freeze(){
            var a=new ArrayList<Object>();
            for(int k=0;k<CELLS;k++){
                var c=cells[k];
                if(c[COUNT]>0)a.add(Arrays.asList(k,c[0],c[1],c[2],c[3],c[4]));
            }
            var b=new ArrayList<Integer>();
            for(int[] x:singles){b.add(x[0]);b.add(x[1]);}
            return Arrays.asList(a,b,fixedSites,learnedSites);
        }
        static Half read(Object raw,int bound){
            var z=list(raw,4);check(z.size()==4);
            Half out=new Half();int last=-1,f=0,g=0;
            check(z.get(0) instanceof List&&((List<?>)z.get(0)).size()<=100);
            for(Object r:(List<?>)z.get(0)){
                var a=list(r,6);check(a.size()==6);
                int k=val(a,0,99);check(k>last);last=k;
                var c=out.cells[k];int i=k/10,j=k%10;
                int n=c[0]=val(a,1,bound-out.kept);check(n>0);
                int altered=c[1]=val(a,2,n);
                int gained=c[2]=val(a,3,altered),lost=c[3]=val(a,4,altered-gained);
                out.tiedHits+=c[4]=val(a,5,n-lost-gained);
                if(i==j)out.sameSite+=altered;else check(altered==n);
                out.kept+=n;out.changed+=altered;out.plus+=gained;out.minus+=lost;
                f|=1<<i;g|=1<<j;
            }
            var b=list(z.get(1),8);check(b.size()==8);
            int used=out.kept;
            for(int i=0;i<4;i++){
                int n=out.singles[i][0]=val(b,2*i,bound-used);used+=n;
                out.singles[i][1]=val(b,2*i+1,n);
            }
            out.fixedSites=val(z,2,1023);out.learnedSites=val(z,3,1023);
            out.match(f,out.fixedSites,false);out.match(g,out.learnedSites,true);
            return out;
        }
        void match(int present,int all,boolean newSide){
            check((all&present)==present&&Integer.bitCount(all^present)<=times(newSide)-kept
                    &&(all==0)==(times(newSide)==0));
        }
    }
    static int val(List<?> values,int i,int max){return BoardProcessNoteR24.val(values,i,max);}
    static Half compare(Lane fixed,Lane adapted,int part){
        check(fixed.begin==adapted.begin&&fixed.cut==adapted.cut&&fixed.end==adapted.end
                &&(part==0||part==1));
        int start=part==0?0:fixed.cut-fixed.begin,end=part==0?fixed.cut-fixed.begin:fixed.submitted.length;
        Half h=new Half();
        for(int j=start;j<end;j++){
            if((j&127)==0)CooperativeContinuationR26.poll();
            h.add(fixed.submitted[j],adapted.submitted[j]);
        }
        for(int side=0;side<2;side++){
            Segment r=(side==0?fixed:adapted).band[part];
            h.verify(side>0,r.acted,r.hits,r.positions);
        }
        return h;
    }
    static Half[] read(BoardGrowthR24.Proposal p){
        return new Half[]{compare(p.fixed,p.lane,0),compare(p.fixed,p.lane,1)};
    }
    // A challenger cannot earn a preference through increased volume
    // while consistently harming its own previously matched decisions.
    static boolean harm(Half[] x){return x[0].adverse()&&x[1].adverse();}
    static void save(Map<String,Object> trial,Half[] pair,int blocked){
        trial.put(KEY,Arrays.asList(VERSION,blocked,pair[0].freeze(),pair[1].freeze()));
    }
    public static final class Report {
        public final int generation;
        public final String dataset;
        final Half[] totals={new Half(),new Half()};
        int paths,declined;
        BoardTransferR24.Plan transfer;
        public BoardTransferR24.Plan transfer(){return transfer;}
        Report(int gen,String source){generation=gen;dataset=source;}
        public Half half(int band){return totals[band];}
        public int paths(){return paths;}
        public int declined(){return declined;}
        public Half whole(){
            var out=new Half();out.merge(totals[0]);out.merge(totals[1]);return out;
        }
        List<Object> encode(){
            return Arrays.asList(VERSION,"H_TRAIN",paths,declined,totals[0].freeze(),totals[1].freeze());
        }
        void add(Map<String,Object> trial){
            var z=list(trial.get(KEY),4);
            check(VERSION.equals(z.get(0)));
            int denied=val(z,1,count(trial,"tested",4));
            declined+=denied;
            for(int i=0;i<2;i++){
                var h=Half.read(z.get(i+2),10000);
                for(int side=0;side<2;side++){
                    String k=i==0?(side==0?"fixedEarly":"early"):(side==0?"fixedLate":"late");
                    var base=list(trial.get(k),5);
                    h.verify(side>0,val(base,1,10000),val(base,2,10000),val(base,4,1023));
                }
                totals[i].merge(h);
            }
            check(++paths<=10000);
        }
        void verify(Map<String,Object> parent){
            var race=list(parent.get(BoardRaceR24.KEY),3);
            check(ABI.equals(race.get(0))&&"H_TRAIN".equals(race.get(1)));
            var n=list(race.get(2),15);
            check(paths>0&&val(n,0,10000)==paths&&declined<=val(n,1,paths*4));
            for(int i=0;i<2;i++){
                Half h=totals[i];
                for(int side=0;side<2;side++){
                    int start=side==0?11+2*i:4+4*i;
                    check(h.times(side==1)==val(n,start,10000*paths));
                    check(h.hits(side==1)==val(n,start+1,10000*paths));
                }
            }
        }
    }
    static void publish(Map<String,Object> note,Object source){
        if(!(source instanceof List))return;
        Report result=new Report(0,"");
        boolean absent=false;
        for(Object item:(List<?>)source){
            var m=row(item);
            if(!"PROPOSED".equals(m.get("state"))||m.get("policy")==null||!m.containsKey(BoardRaceR24.KEY))continue;
            var trial=row(m.get(BoardRaceR24.KEY));
            if(trial.containsKey(KEY))result.add(trial);
            else absent=true;
        }
        // Older, already-started generations have no paired tickets.
        // Do not combine a partial set of new counts with old receipts.
        if(absent||result.paths==0)return;
        result.verify(note);
        note.put(KEY,result.encode());
    }
    static Report decode(Map<String,Object> parent,int gen,String source){
        if(!parent.containsKey(KEY))return null;
        var a=list(parent.get(KEY),6);
        check(VERSION.equals(a.get(0))&&"H_TRAIN".equals(a.get(1)));
        var r=new Report(gen,source);
        r.paths=val(a,2,10000);r.declined=val(a,3,4*r.paths);
        for(int i=0;i<2;i++)r.totals[i]=Half.read(a.get(4+i),10000*r.paths);
        r.verify(parent);
        if(parent.containsKey(BoardTransferR24.KEY))r.transfer=BoardTransferR24.read(parent.get(BoardTransferR24.KEY));
        return r;
    }
    static void append(StringBuilder out,Map<String,Object> m,int generation,String source){
        var r=decode(m,generation,source);
        if(r==null)return;
        var h=r.whole();
        out.append("\n两路共同信号 ").append(h.common()).append(" 次，换位 ").append(h.crossed())
            .append(" 次，同位置换号 ").append(h.newNumbers()).append(" 次")
            .append("\n逐期学习挽回 ").append(h.recovered()).append(" 次，丢失 ").append(h.lost())
            .append(" 次。两段持续受损而未优先的路径 ").append(r.declined()).append(" 条。");
    }
}
