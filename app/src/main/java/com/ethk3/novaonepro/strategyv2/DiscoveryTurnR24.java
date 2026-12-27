package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.number;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.row;
import static com.ethk3.novaonepro.strategyv2.TripleRuleR24.require;

/**
 * Schedule only the generator places left after the ordinary and directed
 * proposals, never the admission positions or the formal action. A cursor
 * over actual opportunities avoids phase-lock between an intermittent
 * budget, the generation number and a particular family's role count.
 * The only value carried by this queue is a place in line.
 */
final class DiscoveryTurnR24 {
    static final String PREVIOUS="discoveryFirstR24",KEY="discoveryTurnsR24",ABI="R24_DISCOVERY_TURN_1";
    enum Stream {
        ACTION("actionSlotsR24",Arrays.asList(ActionSetR24.INNOVATION,ActionSetR24.PARTITION,ActionSetR24.RESPONSE,ActionSetR24.ASSIGN,ActionSetR24.RELATION,ActionSetR24.PAIRED)),
        SURFACE("surfaceSlotsR24",SurfaceDesignR24.LAWS),
        FACTOR("factorSlotsR24",FactorLawR24.PROGRAMS),
        ALLOCATION("allocationSlotsR24",AllocationPolicyR24.LAWS),
        MOMENT("momentSlotsR24",HankelScreenR24.LAWS),
        FLOW(FlowStudyR24.SLOTS,FlowStudyR24.LAWS),
        MOTION(MotionLineageR24.SLOTS), CIRCUIT(CircuitLineageR24.SLOTS),
        ORDER(OrderDiscoveryR24.SLOTS), LAG(LagLineageR24.SLOTS),
        TRIPLE(TripleLineageR24.SLOTS), MATRIX(MatrixLineageR24.SLOTS);
        final String key;
        final List<String> roles;
        Stream(String k){this(k,Collections.singletonList(k));}
        Stream(String k,List<String> r){key=k;roles=r;}
        boolean open(Map<String,Object> stats,boolean flexible){
            switch(this){
                case ACTION:return flexible;
                case SURFACE:case FACTOR:case ALLOCATION:case MOMENT:
                    return stats.get(SurfaceDesignR24.PREVIOUS)!=null;
                case FLOW:return stats.containsKey(FlowStudyR24.PREVIOUS);
                case ORDER:return stats.containsKey(OrderDiscoveryR24.PREVIOUS);
                default:return true;
            }
        }
    }
    static final class Task {
        final Stream stream;
        final String role;
        final int id;
        Task(Stream s,String r,int i){stream=s;role=r;id=i;}
        String title(){return stream.name()+"/"+role;}
    }
    static final List<Task> tasks;
    static final String dictionary,previousDictionary,regressionDictionary,assignmentDictionary,kernelDictionary;
    static final List<Task> previousTasks,regressionTasks,assignmentTasks,kernelTasks;
    static{
        var list=new ArrayList<Task>();
        var names=new LinkedHashSet<String>();
        for(Stream s:Stream.values())for(String role:s.roles){
            var task=new Task(s,role,list.size());
            require(names.add(task.title()));
            list.add(task);
        }
        tasks=Collections.unmodifiableList(list);
        dictionary=digest(new ArrayList<>(names));
        var old=new ArrayList<Task>();var titles=new ArrayList<String>();
        var regression=new ArrayList<Task>();var regTitles=new ArrayList<String>();
        var assignment=new ArrayList<Task>();var assignmentTitles=new ArrayList<String>();
        var kernel=new ArrayList<Task>();var kernelTitles=new ArrayList<String>();
        for(Task t:list){
            if(t.stream==Stream.ACTION&&ActionSetR24.PAIRED.equals(t.role))continue;
            kernel.add(new Task(t.stream,t.role,kernel.size()));kernelTitles.add(t.title());
            if(t.stream==Stream.ACTION&&ActionSetR24.RELATION.equals(t.role))continue;
            assignment.add(new Task(t.stream,t.role,assignment.size()));assignmentTitles.add(t.title());
            if(t.stream==Stream.ACTION&&ActionSetR24.ASSIGN.equals(t.role))continue;
            regression.add(new Task(t.stream,t.role,regression.size()));regTitles.add(t.title());
            if(t.stream==Stream.ACTION&&ActionSetR24.RESPONSE.equals(t.role))continue;
            old.add(new Task(t.stream,t.role,old.size()));titles.add(t.title());
        }
        kernelTasks=Collections.unmodifiableList(kernel);kernelDictionary=digest(kernelTitles);
        assignmentTasks=Collections.unmodifiableList(assignment);assignmentDictionary=digest(assignmentTitles);
        regressionTasks=Collections.unmodifiableList(regression);regressionDictionary=digest(regTitles);
        previousTasks=Collections.unmodifiableList(old);previousDictionary=digest(titles);
    }
    private static List<Task> catalogue(Map<String,Object> stats){
        if(stats.containsKey(KEY)&&kernelDictionary.equals(row(stats.get(KEY)).get("dictionary")))return kernelTasks;
        if(stats.containsKey(KEY)&&assignmentDictionary.equals(row(stats.get(KEY)).get("dictionary")))return assignmentTasks;
        if(stats.containsKey(KEY)&&regressionDictionary.equals(row(stats.get(KEY)).get("dictionary")))return regressionTasks;
        if(stats.containsKey(KEY)&&previousDictionary.equals(row(stats.get(KEY)).get("dictionary")))return previousTasks;
        return tasks;
    }
    static List<Task> order(int first,Map<String,Object> stats,boolean flexible){
        List<Task> tasks=catalogue(stats);
        require(first>=0&&first<tasks.size());
        var queue=new ArrayList<Task>();
        for(int i=0;i<tasks.size();i++){
            Task t=tasks.get((first+i)%tasks.size());
            if(t.stream.open(stats,flexible))queue.add(t);
        }
        return queue;
    }
    // When the matrix stream gets early access, do not let its variable
    // batch consume another waiting direction's first attempt.
    static int grant(Task t,int free,int remaining){
        require(free>=0&&remaining>=0);
        return free==0?0:t.stream==Stream.MATRIX?Math.max(1,free-remaining):1;
    }
    static int start(Map<String,Object> stats){
        return stats.get(PREVIOUS)==null?0:number(stats.get(PREVIOUS));
    }
    interface Generate { int offer(Task task,int capacity); }
    static final class Turn {
        final Map<String,Object> stats;
        final CreationBudgetR31 budget;
        final int generation,initial,first;
        final String dataset,build;
        final boolean flexible;
        final List<Task> queue,registry;
        final List<Object> records=new ArrayList<>();
        int free,waiting=-1,deferred=-1;
        long cost,waits;
        Turn(Map<String,Object> stats,CreationBudgetR31 budget,int generation,String dataset,
             String build,boolean flexible,int available){
            this.stats=stats;this.budget=budget;this.generation=generation;
            this.dataset=dataset;this.build=build;this.flexible=flexible;
            first=start(stats);initial=free=available;
            require(available>=0&&(budget==null||!stats.containsKey(KEY)));
            registry=catalogue(stats);queue=order(first,stats,flexible);
        }
        void note(Task t,int allowed,int submitted,long spent,long denied){
            require(allowed>=0&&allowed<=free&&submitted>=0&&submitted<=allowed&&spent>=0&&denied>=0);
            if(allowed==0){
                require(spent==0&&denied==0);
                if(waiting<0)waiting=t.id;
            }
            if(denied>0&&deferred<0)deferred=t.id;
            cost=Math.addExact(cost,spent);waits=Math.addExact(waits,denied);
            records.add(Arrays.asList(t.id,t.title(),free,allowed,submitted,spent,denied));
            free-=submitted;
        }
        int next(){
            if(initial==0)return first;
            // A request that cannot fit even in a fresh slice must never
            // monopolize first place. Also rotate after a full pass if any
            // operation was deferred. An empty offer needs no reservation.
            if(deferred>=0){
                for(int i=1;i<queue.size();i++)if(queue.get(i).id==deferred)return deferred;
                return (queue.get(0).id+1)%registry.size();
            }
            return waiting>=0?waiting:0;
        }
        Map<String,Object> record(){
            var m=new LinkedHashMap<String,Object>();
            m.put("version",ABI);m.put("dictionary",registry==tasks?dictionary:registry==kernelTasks?kernelDictionary:registry==assignmentTasks?assignmentDictionary:registry==regressionTasks?regressionDictionary:previousDictionary);
            m.put("generation",generation);m.put("dataset",dataset);m.put("build",build);
            m.put("formal",false);m.put("independent",false);m.put("flexible",flexible);
            m.put("inputs",Arrays.asList(Stream.SURFACE.open(stats,flexible),Stream.FLOW.open(stats,flexible),
                    Stream.ORDER.open(stats,flexible)));
            m.put("initial",initial);m.put("first",first);m.put("queue",records);
            m.put("submitted",initial-free);m.put("spent",cost);m.put("deferred",waits);m.put("next",next());
            m.put("digest",digest(m));return m;
        }
        void run(Generate generator){
            require(budget!=null&&!stats.containsKey(KEY));
            long origin=budget.spentThisGeneration(),blocked=budget.blockedComparisonsR24();
            var counters=new EnumMap<Stream,int[]>(Stream.class);
            for(int j=0;j<queue.size();j++){
                CooperativeContinuationR26.poll();
                Task t=queue.get(j);
                int grant=grant(t,free,queue.size()-1-j);
                long start=budget.spentThisGeneration(),prior=budget.blockedComparisonsR24();
                int actual=grant==0?0:generator.offer(t,grant);
                if(grant>0&&t.stream!=Stream.MATRIX){
                    int[] slot=counters.get(t.stream);
                    if(slot==null)counters.put(t.stream,slot=new int[]{free,0});
                    slot[1]+=actual;
                }
                note(t,grant,actual,budget.spentThisGeneration()-start,budget.blockedComparisonsR24()-prior);
            }
            require(cost==budget.spentThisGeneration()-origin&&waits==budget.blockedComparisonsR24()-blocked);
            for(var e:counters.entrySet()){
                var v=e.getValue();stats.put(e.getKey().key,Arrays.asList(v[0],v[1]));
            }
            stats.put(KEY,record());
        }
    }
    // The read path reconstructs the queue and every debit. A digest alone
    // would not notice an impossible grant in a re-sealed checkpoint.
    static long units(Object raw){
        require(raw instanceof Integer||raw instanceof Long);
        long x=((Number)raw).longValue();require(x>=0);return x;
    }
    static int reopen(Map<String,Object> stats,String dataset,String build,int g){
        var m=row(stats.get(KEY));
        require(m.get("flexible") instanceof Boolean);
        var open=new Turn(stats,null,g,dataset,build,Boolean.TRUE.equals(m.get("flexible")),number(m.get("initial")));
        var rows=(List<?>)m.get("queue");
        require(rows!=null&&rows.size()==open.queue.size());
        for(int j=0;j<open.queue.size();j++){
            var r=(List<?>)rows.get(j);require(r!=null&&r.size()==7);
            var t=open.queue.get(j);
            open.note(t,grant(t,open.free,open.queue.size()-1-j),number(r.get(4)),units(r.get(5)),units(r.get(6)));
        }
        require(digest(m).equals(digest(open.record())));
        return open.next();
    }
    static Integer carry(Map<String,Object> stats,String dataset,String build,int g){
        if(g<1||stats.get(KEY)==null)return null;
        var m=row(stats.get(KEY));
        if(!dataset.equals(m.get("dataset"))||!build.equals(m.get("build"))
                ||number(m.get("generation"))!=g-1)return null;
        int position=reopen(stats,dataset,build,g-1);
        var old=catalogue(stats);
        if(old!=tasks){
            String name=old.get(position).title();
            for(Task t:tasks)if(t.title().equals(name))return t.id;
            throw new IllegalArgumentException("R24_UNKNOWN_TASK");
        }
        return position;
    }
    static void submit(EvalContextR27 context,int g,int depth,int total,boolean flexible,
                       CreationBudgetR31 budget,Map<String,Object> stats,String build,GeneratorRoutesR35 routes){
        var births=routes.drafts;
        int available=Math.max(0,total-births.size()),before=births.size();
        var turn=new Turn(stats,budget,g,context.data.datasetHash,build,flexible,available);
        try(var room=budget.protectReplayR24(context.split.selectSize(),births)){
            turn.run((task,limit)->{
                PolicySpecR27 child;
                switch(task.stream){
                    case ACTION:
                        child=ActionStudyR24.propose(context,g,depth,task.role,budget,stats);break;
                    case SURFACE:case FACTOR:case ALLOCATION:case MOMENT:
                        child=SurfaceStudyR24.propose(context,g,depth,task.role,budget,stats);break;
                    case FLOW:
                        child=FlowStudyR24.propose(context,g,depth,task.role,budget,stats);break;
                    case MOTION:
                        child=RemapStudyR24.propose(context,g,depth,budget,stats,build);break;
                    case CIRCUIT:
                        child=CircuitStudyR24.propose(context,g,depth,budget,stats,build);break;
                    case ORDER:
                        child=OrderStudyR24.propose(context,g,depth,budget,stats,build);break;
                    case LAG:
                        child=LagStudyR24.propose(context,g,depth,budget,stats,build);break;
                    case TRIPLE:
                        child=TripleStudyR24.propose(context,g,depth,budget,stats,build);break;
                    case MATRIX:
                        var group=MatrixStudyR24.propose(context,g,depth,limit,budget,stats,build);
                        routes.group("DISCOVERY",task.title(),group);return group.size();
                    default:throw new IllegalArgumentException();
                }
                if(child!=null)budget.protectCandidateR24(child);
                return routes.offer("DISCOVERY",task.title(),child)?1:0;
            });
        }
        require(births.size()-before==available-turn.free&&turn.next()==reopen(stats,context.data.datasetHash,build,g));
    }
    private static String display(Task t){
        switch(t.stream){
            case ACTION:return ActionSetR24.PAIRED.equals(t.role)?"双轨排序":ActionSetR24.RELATION.equals(t.role)?"双段关系核":ActionSetR24.ASSIGN.equals(t.role)?"联合指派":ActionSetR24.RESPONSE.equals(t.role)?"多期误差回归":ActionSetR24.INNOVATION.equals(t.role)?"集合增量":"集合分区";
            case SURFACE:return RankSurfaceR24.JOINT.equals(t.role)?"联合响应":
                    RankSurfaceR24.AREA.equals(t.role)?"路径面积":"多维张量";
            case FACTOR:return FactorLawR24.RANK.equals(t.role)?"分支排名":
                    FactorLawR24.PATH.equals(t.role)?"分支路径":"分支三元关系";
            case ALLOCATION:return AllocationPolicyR24.PAIR.equals(t.role)?"位置互换":"循环分配";
            case MOMENT:return HankelScreenR24.POINT.equals(t.role)?"时序矩":"时序面积";
            case FLOW:return FlowPolicyR24.TREE.equals(t.role)?"退役公式分支":"退役公式投影";
            case MOTION:return "位置迁移";
            case CIRCUIT:return "关系组合";
            case ORDER:return "顺序关系";
            case LAG:return "时滞组合";
            case TRIPLE:return "三元迁移";
            case MATRIX:return "多窗口矩阵";
            default:throw new IllegalArgumentException();
        }
    }
    static void append(StringBuilder text,Map<String,Object> r,int g,String source){
        if(!r.containsKey(KEY))return;
        var m=row(r.get(KEY));
        // No private parent inputs or unbounded precursor objects need
        // to be loaded by the UI. These are availability bits only.
        var tags=(List<?>)m.get("inputs");
        require(tags!=null&&tags.size()==3&&m.get("build") instanceof String);
        var projection=new LinkedHashMap<String,Object>();
        projection.put(PREVIOUS,m.get("first"));
        projection.put(KEY,m);
        if(Boolean.TRUE.equals(tags.get(0)))projection.put(SurfaceDesignR24.PREVIOUS,true);
        if(Boolean.TRUE.equals(tags.get(1)))projection.put(FlowStudyR24.PREVIOUS,true);
        if(Boolean.TRUE.equals(tags.get(2)))projection.put(OrderDiscoveryR24.PREVIOUS,true);
        int next=reopen(projection,source,(String)m.get("build"),g);
        var tasks=catalogue(projection);
        text.append("\n\n研究轮转 · 可用名额 ").append(m.get("initial"))
                .append("，提交候选 ").append(m.get("submitted")).append(" 个");
        for(Object item:(List<?>)m.get("queue")){
            var a=(List<?>)item;
            int allowed=number(a.get(3)),used=number(a.get(4));
            text.append("\n").append(display(tasks.get(number(a.get(0))))).append(" · ");
            if(allowed==0)text.append("等待名额");
            else{
                text.append("分配 ").append(allowed).append("，提交 ").append(used);
                if(units(a.get(6))>0)text.append("，预算不足，延后 ").append(a.get(6)).append(" 项计算");
                else if(used==0)text.append("，未形成候选");
            }
        }
        text.append("\n下轮从").append(display(tasks.get(next))).append("开始，跳过缺少输入的方向。");
        text.append("提交后仍须验收、训练和独立验证。");
    }
    private DiscoveryTurnR24(){}
}
