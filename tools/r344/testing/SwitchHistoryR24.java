package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoundHistoryR24.*;
import static com.ethk3.novaonepro.strategyv2.SwitchTreeR24.Cut;

/**
 * Exercise the production learner on an externally bound set of old
 * executables, before reading their later intervals. A past sample of
 * executed parents is not itself a surviving population. Never authorize,
 * promote, or feed its answers into the application.
 */
public final class SwitchHistoryR24 {
    private static void check(boolean ok){if(!ok)throw new IllegalArgumentException("R24_SWITCH_INPUT");}
    static final class Family{
        Program old,full,alt;
        String reference;
        Family(Frame f,EvalContextR27 c,String[] seed){
            var p=PolicySpecR27.parse(seed[3]);
            check(p.policyHash().equals(seed[1]));
            reference=seed[1];
            if(p.rule==PolicySpecR27.Rule.QUANTILE&&ScoreCalendarR24.delayedTrain(c))
                p=ScoreCalendarR24.register(p);
            p=p.withMeta(IdeaFamilyR27.meta("I01","PRIOR_EXECUTABLE",0,11,"Reopen a previously executed graph"));
            old=new Program(f,p,Double.parseDouble(seed[2]));
            var m=new EvolutionLoopR27.Member();m.spec=p;
            Map<String,Object> out=new LinkedHashMap<>();
            var budget=new CreationBudgetR31(27,1L<<40,1L<<32);
            var s=SwitchStudyR24.propose(c,Collections.singletonList(m),1,6,budget,out);
            Map<String,Object> log=new LinkedHashMap<>();
            log.put("kind","attempt");log.put("origin",f.index);log.put("reference",reference);
            log.put("base",old.key);log.put("search",out.get(SwitchStudyR24.KEY));
            if(s!=null){
                var test=FormulaExecutionR24.evaluate(c,s);
                full=new Program(f,s,test.tau);
                PolicySpecR27 b=SwitchContrastR24.arms(s)[1];
                alt=new Program(f,b,c.temperature(b));
                var current=new EvolutionLoopR27.Pending();current.spec=s;current.state="BORN";
                current.trace=test.trace;current.tau=test.tau;
                SwitchStudyR24.measure(out,Collections.singletonList(current),c);
                log.put("result",out.get(SwitchStudyR24.PAIR));
            }
            System.err.println(JsonR27.write(log));
        }
        void follow(Frame f,EvalContextR27 c){
            if(f!=old.source&&f.start<=old.source.last)return;
            var first=c.selectTrace(old.model,old.scale);
            consume(old,f,first,"PRIOR",reference,null,0);
            if(full==null)return;
            var t=c.selectTrace(full.model,full.scale);
            consume(full,f,t,"SWITCH",reference,first,1);
            var second=c.selectTrace(alt.model,alt.scale);
            consume(alt,f,second,"ALTERNATE",reference,t,2);
            int n=3;
            for(Cut mode:new Cut[]{Cut.NO_SPLITS,Cut.STATIC_MIX,Cut.FROZEN}){
                var cut=SwitchContrastR24.cut(c,full.model,f.s.trainFrom,f.s.selectTo,full.scale,mode,null);
                consume(full,f,cut,mode.name(),reference,t,n++);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        List<Frame> frames=frames();
        List<Family> all=new ArrayList<>();
        List<String[]> inputs=new ArrayList<>();
        try(var in=new java.io.BufferedReader(new java.io.InputStreamReader(
                new java.io.FileInputStream(args[0]),"UTF-8"))){
            for(String line;(line=in.readLine())!=null;){
                String[] row=line.split(" ",4);
                check(row[0].equals("3")||row[0].equals("1"));
                inputs.add(row);
            }
        }
        for(Frame f:frames){
            if(f.index!=0&&f.index!=1&&f.index!=3)continue;
            try(var cache=new FeatureCacheR27(f.d);EvalContextR27 c=new EvalContextR27(cache,f.s,null)){
                for(String[] s:inputs)if(f.index==Integer.parseInt(s[0]))all.add(new Family(f,c,s));
                for(var item:all)item.follow(f,c);
            }
        }
        check(all.size()==inputs.size());
    }
}
