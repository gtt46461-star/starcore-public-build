package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardGrowthR24.Proposal;
import static com.ethk3.novaonepro.strategyv2.BoardActionPairR24.Window;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Compare complete executable field programs before attaching a learned
 * readout. Every lane runs the same causal learner and ordinal selector
 * used in a scheduled prediction. Two identical starts isolate feedback:
 * the control never takes a scoring interval's labels, while the adaptive
 * lane can consume them only after issue and timestamped release. The two
 * scoring bands never leave TRAIN. No future qualification credit.
 */
final class BoardRaceR24 {
    static final String KEY="fieldRaceR24",ABI="TRAIN_BOARD_AND_ACTION_1";
    static final int HIT=1<<16;
    private BoardRaceR24(){}
    static final class Segment {
        int ranked,acted,hits,all,positions;
        double score;
        void add(boolean act,int row,int chosen,int total,double mass){
            if(row<0||row>=K||chosen<0||chosen>1||total<chosen||total>9+chosen||
                    !Double.isFinite(mass)||mass<.3-1.e-9||mass>1.+1.e-9)
                throw new IllegalArgumentException("FIELD_RACE_ROW");
            ranked++;
            if(!act)return;
            acted++;hits+=chosen;all+=total;
            positions|=1<<row;
            // Log return against always forecasting .30, on the actual
            // preselected row. Do not count the other nine as attempts.
            if(chosen==1)score+=StrictMath.log(mass/.30);
            else score+=StrictMath.log(Math.max(1.e-15,1.-mass)/.70);
        }
        boolean informative(){
            return acted>=24&&K*hits>all&&score>0.;
        }
        List<Integer> report(){return Arrays.asList(ranked,acted,hits,all,positions);}
    }
    static final class Lane {
        final int begin,end,cut;
        final Segment[] band={new Segment(),new Segment()};
        final int[] submitted;
        Lane(int begin,int cut,int end){
            if(begin<0||cut<=begin||end<=cut)throw new IllegalArgumentException("FIELD_RACE_BANDS");
            this.begin=begin;this.cut=cut;this.end=end;
            submitted=new int[end-begin];Arrays.fill(submitted,-1);
        }
        // A mask and a physical site are one decision. Neither changing
        // the numbers at the same site nor changing sites is a no-op.
        void submit(int t,boolean act,int row,int[] masks,int[] outcome,double m){
            int i=t-begin;
            if(i<0||i>=submitted.length||submitted[i]!=-1)throw new IllegalStateException("FIELD_RACE_CLOCK");
            int total=0,win=0;
            for(int j=0;j<K;j++){
                int h=(masks[j]>>>(outcome[j]-1))&1;
                total+=h;
                if(j==row)win=h;
            }
            band[t<cut?0:1].add(act,row,win,total,m);
            submitted[i]=act?masks[row]|((row+1)<<11)|win*HIT:0;
        }
        Window compare(Lane other,int bandId){
            if(begin!=other.begin||cut!=other.cut||end!=other.end||bandId<0||bandId>1)
                throw new IllegalArgumentException("FIELD_RACE_PAIR");
            int first=bandId==0?0:cut-begin,last=bandId==0?cut-begin:submitted.length;
            Window w=new Window();
            for(int i=first;i<last;i++){
                if((i&127)==0)CooperativeContinuationR26.poll();
                int a=submitted[i],b=other.submitted[i];
                if(a<0||b<0){
                    w.missing++;if(a!=b)w.unmatched++;
                }else w.add(a>0,b>0,(a&~HIT)!=(b&~HIT),a>>>16,b>>>16);
            }
            return w;
        }
        double minimumGain(){
            return Math.min(band[0].score/band[0].acted,band[1].score/band[1].acted);
        }
        boolean superiorTo(Lane original){
            if(!band[0].informative()||!band[1].informative())return false;
            return FieldDuelR24.accept(original.compare(this,0),original.compare(this,1));
        }
    }
    static void measure(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int cut,int end,int depth){
        var c=g.c;
        var d=c.data;
        if(start<c.split.trainFrom||start>=freeze||end!=c.split.trainTo||end!=ReplayEvaluatorR27.allowedRowsR24(end)
                ||depth<need(proposal.n)||depth>MAX_LAG+1||proposal.fixed!=null)
            throw new IllegalArgumentException("FIELD_RACE_TRAIN");
        proposal.fixed=run(g,proposal,start,freeze,cut,end,depth,false);
        // Avoid a second fit when the unchanged whole-field support
        // requirements already veto a path.
        if(Double.isFinite(proposal.score()))proposal.lane=run(g,proposal,start,freeze,cut,end,depth,true);
    }
    private static Lane run(BoardGrowthR24 g,Proposal proposal,int start,int freeze,int cut,int end,int depth,boolean feedback){
        var c=g.c;
        var d=c.data;
        var lane=new Lane(freeze,cut,end);
        var spec=policy(proposal.n,null);
        var stream=new BoardFieldR24.Stream(proposal.n,d,c.cache);
        var selector=new ReplayEvaluatorR27.SelectorStateR31(spec);
        if(selector.calendar==null)throw new IllegalStateException("FIELD_RACE_CALENDAR");
        var row=new double[K];var order=new int[K];var k3=new int[3];
        // The preceding discovery segment supplied the path. Initialize
        // a fresh learner at the start of the fitting segment.
        stream.next=start;stream.lastCutoff=start==0?-1:d.causal.before(start-1);
        int trained=-1;
        for(int t=start;t<end;t++){
            if((t&3)==0)CooperativeContinuationR26.poll();
            selector.beginRow(d,t);
            // advance first consumes strictly prior available receipts,
            // then fixes the current K3s. It never looks up the current
            // label when issuing them. A late TRAIN receipt may update
            // only the adaptive learner after the fit boundary.
            boolean collect=(feedback||t<freeze)&&d.causal.label(t)&&!d.causal.placeholder(t)&&
                    (d.legacyIdentityR31||d.recordedDrawKnownByR341(t,d.causal.before(feedback?end:freeze)));
            var ticket=stream.advance(c.labels,t,collect);
            if(!feedback&&t==freeze){
                if(!stream.wait.isEmpty())throw new IllegalStateException("FIELD_RACE_PENDING");
                trained=stream.consumed;
                proposal.train=trained;
                if(stream.alignment instanceof BoardAssignmentR24)proposal.train=((BoardAssignmentR24)stream.alignment).updates;
                else if(stream.alignment instanceof BoardProcessR24)proposal.train=((BoardProcessR24)stream.alignment).updates;
                BoardProcessNoteR24.measured(proposal.training,stream);
            }
            if(ticket==null)continue;
            int chosen=stream.chosen;
            boolean issued=false,act=false;double m=Double.NaN;
            if(chosen>=0){
                System.arraycopy(stream.p,chosen*K,row,0,K);
                ReplayEvaluatorR27.top3(row,order);
                for(int k=0;k<3;k++)k3[k]=order[k]+1;
                Arrays.sort(k3);
                issued=ReplayEvaluatorR27.pitReplaySampleR30(spec,d,t,k3,row,chosen+1);
                if(issued){
                    if(ticket.masks[chosen]!=((1<<order[0])|(1<<order[1])|(1<<order[2])))
                        throw new IllegalStateException("FIELD_RACE_K3");
                    m=row[order[0]]+row[order[1]]+row[order[2]];
                    act=selector.step(d.ordinals[t],m,row);
                }
            }
            // Apply the common-date filter only AFTER fixing the choice.
            // A valid pre-draw score may advance the ordinal ring even if its label arrives too late.
            if(t<freeze||visible(d,t,depth)<depth||!g.allowed(t,t<cut?cut:end))continue;
            int part=t<cut?0:1;
            int[] truth=c.labels[t];
            if(!feedback){
                for(int j=0;j<K;j++)proposal.gain[part]+=StrictMath.log(K*stream.p[j*K+truth[j]-1])/K;
                proposal.count[part]++;
            }
            if(issued)lane.submit(t,act,chosen,ticket.masks,truth,m);
        }
        if(!feedback&&(trained<0||stream.consumed!=trained||!stream.wait.isEmpty()))
            throw new IllegalStateException("FIELD_RACE_REFIT");
        if(!stream.current())throw new ModelSurfaceProviderR30.Blocked("FIELD_RACE_INPUT_CHANGED");
        return lane;
    }
    static Proposal select(List<Proposal> list,Proposal original,Set<String> used,Map<String,Object> trial){
        if(original==null)return null;
        Proposal best=original;
        int tested=0,blocked=0;
        BoardTurnR24.Half[] held=null;
        for(var q:list){
            if(q==original||!Double.isFinite(q.score())||used.contains(q.n.op)&&!used.contains(original.n.op))continue;
            tested++;
            if(!q.lane.superiorTo(original.lane))continue;
            var effect=BoardTurnR24.read(q);
            if(BoardTurnR24.harm(effect)){blocked++;continue;}
            if(best==original||q.lane.minimumGain()>best.lane.minimumGain()){best=q;held=effect;}
        }
        var note=new LinkedHashMap<String,Object>();trial.put(KEY,note);
        note.put("abi",ABI);note.put("baseline",original.n.toString());note.put("selected",best.n.toString());
        note.put("fixedEarly",best.fixed.band[0].report());note.put("fixedLate",best.fixed.band[1].report());
        note.put("tested",tested);note.put("changed",best!=original);
        note.put("early",best.lane.band[0].report());note.put("late",best.lane.band[1].report());
        if(best!=original){
            note.put("priorEarly",original.lane.compare(best.lane,0).values());
            note.put("priorLate",original.lane.compare(best.lane,1).values());
        }
        BoardTurnR24.save(note,held==null?BoardTurnR24.read(best):held,blocked);
        return best;
    }
    // Persist only the receipt of a bound proposal, not a discarded lane.
    // These are proposal x date counts. Overlapping dates are never future
    // samples and cannot be transferred to a child as a win history.
    static void publish(Map<String,Object> note,Object source){
        if(!(source instanceof List))return;
        int[] total=new int[15];
        for(Object raw:(List<?>)source){
            var m=row(raw);
            if(!"PROPOSED".equals(m.get("state"))||m.get("policy")==null||!m.containsKey(KEY))continue;
            check("H_TRAIN".equals(m.get("scope"))&&Boolean.FALSE.equals(m.get("formal"))&&
                    Boolean.FALSE.equals(m.get("independent"))&&count(m,"positions",1023)==1023);
            var a=row(m.get(KEY));
            check(ABI.equals(a.get("abi"))&&a.get("baseline") instanceof String&&a.get("selected") instanceof String);
            boolean swapped=!a.get("baseline").equals(a.get("selected"));
            check(Boolean.valueOf(swapped).equals(a.get("changed")));
            int peers=count(a,"tested",4);
            check(!swapped||peers>0);
            total[0]++;total[1]+=peers;total[2]+=swapped?1:0;
            Window early=swapped?Window.read(a.get("priorEarly")):null;
            Window late=swapped?Window.read(a.get("priorLate")):null;
            if(swapped)check(FieldDuelR24.accept(early,late));
            int base=3;
            for(String label:new String[]{"early","late"}){
                var v=list(a.get(label),5);check(v.size()==5);
                int n=BoardProcessNoteR24.val(v,0,10000),k=BoardProcessNoteR24.val(v,1,n);
                int h=BoardProcessNoteR24.val(v,2,k),all=BoardProcessNoteR24.val(v,3,9*k+h);
                int sites=BoardProcessNoteR24.val(v,4,1023);
                check(all>=h&&(sites==0)==(k==0)&&Integer.bitCount(sites)<=k);
                if(swapped){
                    Window w=base==3?early:late;
                    check(w.actions()==k&&w.childHits==h&&K*h>all);
                }
                total[base]+=n;total[base+1]+=k;total[base+2]+=h;total[base+3]+=all;
                var f=list(a.get(base==3?"fixedEarly":"fixedLate"),5);check(f.size()==5);
                int u=BoardProcessNoteR24.val(f,0,10000),veto=BoardProcessNoteR24.val(f,1,u);
                int fixedHits=BoardProcessNoteR24.val(f,2,veto);
                int fixedSites=BoardProcessNoteR24.val(f,4,1023);
                check((fixedSites==0)==(veto==0)&&Integer.bitCount(fixedSites)<=veto);
                check(BoardProcessNoteR24.val(f,3,9*veto+fixedHits)>=fixedHits);
                int j=base==3?11:13;
                total[j]+=veto;total[j+1]+=fixedHits;
                base+=4;
            }
        }
        if(total[0]==0)return;
        List<Integer> counts=new ArrayList<>();
        for(int n:total)counts.add(n);
        note.put(KEY,Arrays.asList(ABI,"H_TRAIN",counts));
        BoardTurnR24.publish(note,source);
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        var rec=list(note.get(KEY),3);
        check(rec.size()==3&&ABI.equals(rec.get(0))&&"H_TRAIN".equals(rec.get(1)));
        var u=list(rec.get(2),15);check(u.size()==15);
        int n=BoardProcessNoteR24.val(u,0,10000),peers=BoardProcessNoteR24.val(u,1,4*n);
        int changed=BoardProcessNoteR24.val(u,2,Math.min(n,peers));
        check(n>0);
        out.append("\n\n生成时的选位验证 · 训练段 ").append(n).append(" 条基础路径")
            .append("\n比较 ").append(peers).append(" 条其他路径，有 ").append(changed).append(" 条经两段对照后取代原选");
        for(int i=3;i<=7;i+=4){
            int rows=BoardProcessNoteR24.val(u,i,n*10000),k=BoardProcessNoteR24.val(u,i+1,rows);
            int h=BoardProcessNoteR24.val(u,i+2,k),all=BoardProcessNoteR24.val(u,i+3,9*k+h);
            check(all>=h);
            out.append(i==3?"\n前段":"\n后段").append(" · 给出选位 ").append(rows).append(" 次");
            int j=i==3?11:13;
            int fixedN=BoardProcessNoteR24.val(u,j,n*10000),fixedH=BoardProcessNoteR24.val(u,j+1,fixedN);
            out.append("，停更对照 ");
            if(fixedN>0)out.append(fixedH).append('/').append(fixedN);else out.append("无信号");
            if(k==0){out.append("，逐期学习无信号");continue;}
            out.append("，逐期学习选中位命中 ").append(h).append('/').append(k)
                    .append(String.format(Locale.ROOT,"（%.2f%%），同场十位平均 %.2f%%",100.*h/k,10.*all/k));
        }
        out.append("\n按路径和期次计，日期可重叠。后续公式可能另学选位规则。此处不计独立成绩或收益。");
    }
}
