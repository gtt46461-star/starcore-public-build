package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.HankelTraceR24.*;
import static com.ethk3.novaonepro.strategyv2.RankSurfaceR24.WAIT;
import static com.ethk3.novaonepro.strategyv2.SurfaceDesignR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.*;

/**
 * Discover a pair of fields whose temporal responses transfer beyond
 * each fitted prefix. Use only the EARLY TRAIN slice.
 * No screen state, fitted vector, label or success count is transferred
 * to a candidate. Its forecast has to start again from an empty state.
 */
final class HankelScreenR24 {
    static final String POINT="moment_square",PATH="moment_area";
    static final List<String> LAWS=Collections.unmodifiableList(Arrays.asList(POINT,PATH));
    static final String PROBES="momentPilots",WORK_KEY="momentWork",ROUTES="momentDesigns",PAPER="transferMode";
    static final int WORK=229376;
    static boolean kind(String role){return POINT.equals(role)||PATH.equals(role);}
    static int index(String role){check(kind(role));return PATH.equals(role)?1:0;}
    // Each fitted expression predicts only subsequent issues. When the
    // prefix doubles, freeze its successor. Late labels settle the exact
    // expression exposed at issue, even across a later doubling. Resets
    // discard pending exposures, never already settled measurements.
    static final class Span {
        final int created,size;
        final HankelModeR24.Mode direction;
        int held,first=-1,last=-1;
        double projection,energy;
        Span(int t,HankelWindowsR24.Prefix p){created=t;size=p.span;direction=p.last;}
        void settle(int issue,double pred,double u,double v){
            check(issue>=created);
            held++;
            first=first<0?issue:Math.min(first,issue);last=Math.max(last,issue);
            projection+=pred*(direction.first*u+direction.second*v);
            energy+=pred*pred;
        }
        List<Object> evidence(){
            return Arrays.asList(created,size,direction.key(),first,last,held,projection,energy);
        }
    }
    static final class Probe {
        final boolean path;
        final HankelWindowsR24.Prefix fit;
        final List<Span> spans=new ArrayList<>();
        final Span[] pending=new Span[WAIT];
        final double[] frozen=new double[WAIT];
        HankelModeR24.Mode direction;
        Span current;
        double energy,projection;
        int held,largest;
        Probe(boolean oriented){path=oriented;fit=new HankelWindowsR24.Prefix(oriented);}
        void reset(){
            fit.reset();current=null;
            Arrays.fill(pending,null);
        }
        boolean usable(HankelIssueR24 f){return f.mask!=0&&(!path||f.adjacent);}
        void issue(HankelIssueR24 f){
            int k=f.time%WAIT;pending[k]=null;
            if(!usable(f)||current==null)return;
            pending[k]=current;
            var m=current.direction;
            frozen[k]=m.value(f.x,f.previous)*squash(m.strength);
        }
        void accept(HankelIssueR24 f,int visible,double u,double v){
            if(!usable(f))return;
            int k=f.time%WAIT;
            var actual=pending[k];pending[k]=null;
            if(actual!=null)actual.settle(f.time,frozen[k],u,v);
            if(fit.add(f.x,f.previous,u,v)){
                current=fit.last==null?null:new Span(visible,fit);
                if(current!=null){direction=fit.last;spans.add(current);}
            }
        }
        void finish(){
            held=largest=0;energy=projection=0.;
            for(var s:spans){
                held+=s.held;largest=Math.max(largest,s.held);
                projection+=s.projection;energy+=s.energy;
            }
        }
        double gain(){return 2.*projection-energy;}
        boolean supported(){return largest>=TERMS&&gain()>0.&&energy>0.;}
        Map<String,Object> proof(){
            check(supported());
            var ledger=new ArrayList<List<Object>>();
            for(var s:spans)if(s.held!=0)ledger.add(s.evidence());
            var m=new LinkedHashMap<String,Object>();
            m.put("oriented",path);m.put("schedule",ledger);m.put("evaluated",held);
            m.put("transfer",gain());m.put("projection",projection);m.put("energy",energy);
            return m;
        }
    }
    static Probe[] screen(EvalContextR27 c,Design d,int from,int end){
        check(c.labels==c.data.draws&&from==c.split.trainFrom&&end<=c.split.trainTo&&end<c.data.size()
                &&end<CAP&&from<end&&d.interval==null);
        var clock=new OrbitSpectrumR24.Clock(c.data);
        var raw=d.allPositions(c,end);
        var history=new HankelTraceR24(end+1);
        Probe[] probes={new Probe(false),new Probe(true)};
        HankelIssueR24[] pending=new HankelIssueR24[WAIT];
        int latest=-2;
        double[] previous=new double[TERMS];
        for(int t=0;t<=end;t++){
            if((t&3)==0)CooperativeContinuationR26.poll();
            boolean reset=clock.advance(t);
            history.advance(t,reset);
            if(reset){
                for(Probe probe:probes)probe.reset();
                latest=-2;
                for(var f:pending)if(f!=null)f.time=-1;
            }
            for(int i=Math.max(clock.first,t-WAIT);i<t;i++){
                var f=pending[i%WAIT];if(f==null||f.time!=i)continue;
                if(clock.visible(i)){
                    if(c.data.causal.label(i)){
                        var label=c.labels[i];AllocationLossR24.checkPermutation(label);
                        double u=matched(f.a,label),v=matched(f.b,label);
                        history.record(i,u,v,f.hasU,f.hasV);
                        for(Probe probe:probes)probe.accept(f,t,u,v);
                    }
                    f.time=-1;
                }else if(t-i>=WAIT)f.time=-1;
            }
            if(t==end)break;
            if(!raw.read(t)||t<from)continue;
            int slot=t%WAIT;
            if(pending[slot]==null)pending[slot]=new HankelIssueR24();
            var f=pending[slot];check(f.time==-1);
            if(!f.prepare(raw.path,raw.context,true,true))continue;
            f.time=t;f.mask=history.read(f.x);f.adjacent=latest==t-1;
            if(f.adjacent)System.arraycopy(previous,0,f.previous,0,TERMS);
            for(Probe probe:probes)probe.issue(f);
            System.arraycopy(f.x,0,previous,0,TERMS);latest=t;
        }
        for(Probe probe:probes)probe.finish();
        return probes;
    }
    static void consider(Probe q,String law,Design d,Information info,List<?> memory,List<?> outcomes,
                         Map<String,Double> scores,Map<String,Map<String,Object>> winners){
        if(!q.supported()||!(info.value()>0.))return;
        double value=q.gain()/price(memory,law,d.family,d.key);
        if(value<=scores.getOrDefault(law,0.))return;
        var note=d.note(outcomes,info);note.put(PAPER,q.proof());
        winners.put(law,note);scores.put(law,value);
    }
    static Map<?,?> designs(Map<?,?> map){
        return map.containsKey(ROUTES)?object(map.get(ROUTES)):Collections.emptyMap();
    }
    static void validate(Map<?,?> ticket,int from,int end,long pilots){
        if(!ticket.containsKey(ROUTES)){
            check(!ticket.containsKey(PROBES)&&!ticket.containsKey(WORK_KEY));return;
        }
        long probes=number(ticket.get(PROBES));var selected=designs(ticket);
        check(probes>=0&&probes<=pilots&&number(ticket.get(WORK_KEY))==probes*end*WORK
                &&(probes>0||selected.isEmpty())&&LAWS.containsAll(selected.keySet()));
        for(var row:selected.entrySet()){
            String role=(String)row.getKey();
            var note=object(row.getValue());
            check(!note.containsKey("interval"));decode(note);
            verify(object(note.get("matrix")),from,end);
            var m=object(note.get(PAPER));
            check(m.size()==6&&Boolean.valueOf(PATH.equals(role)).equals(m.get("oriented")));
            check(m.get("schedule") instanceof List);
            var spans=(List<?>)m.get("schedule");
            long total=0,max=0,until=from-1;
            double projection=0.,energy=0.;
            for(var raw:spans){
                var span=InductionReadbackR24.list(raw,8);
                long at=number(span.get(0)),width=number(span.get(1));
                check(at>until&&at<=end&&width>=TERMS&&width<=at-from&&width%TERMS==0
                        &&Long.bitCount(width/TERMS)==1&&span.get(2) instanceof String
                        &&((String)span.get(2)).matches("[a-f0-9]{64}"));
                long start=number(span.get(3)),last=number(span.get(4)),n=number(span.get(5));
                check(start>=at&&last>=start&&last<end&&n>0&&n<=last-start+1);
                double x=InductionReadbackR24.finite(span.get(6));
                double q=InductionReadbackR24.finite(span.get(7));
                check(q>=0&&q<=n&&x*x<=100.*n*q);
                total+=n;max=Math.max(max,n);projection+=x;energy+=q;until=last;
            }
            double gain=InductionReadbackR24.finite(m.get("transfer"));
            check(max>=TERMS&&total==number(m.get("evaluated"))&&total<=end-from&&energy>0&&gain>0
                    &&projection==InductionReadbackR24.finite(m.get("projection"))
                    &&energy==InductionReadbackR24.finite(m.get("energy"))&&gain==2.*projection-energy);
        }
    }
    private HankelScreenR24(){}
}
