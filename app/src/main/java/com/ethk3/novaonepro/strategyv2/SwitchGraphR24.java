package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

/** Discover a complementary executable from the parent's actual subtrees
 * and the ten source-to-target transition matrices. Search pairs of
 * supported components a second time, including non-linear interactions.
 * Only the early TRAIN prefix contributes. Which old program survived
 * SELECT is exposed information, so this is always development research. */
final class SwitchGraphR24 {
    static final int MAX_INPUTS=18, MAX_JOINS=9, MAX_TRIALS=MAX_INPUTS+MAX_JOINS;
    private static final int MIN_EXCLUSIVE=12;
    static boolean open(Node n){
        // This branch subsequently indexes a constant label column. Joint
        // owners have their own switch law and field-conditioned action study.
        if(BoardProgramR24.present(n))return false;
        for(Node part:nodes(n)){
            switch(part.op){
                case BranchUpdateR24.STATE:case "adapt":case "family":case "model_surface":
                case "set_intersection":case "set_intersection_when_repeat":return false;
            }
        }
        return true;
    }
    private static final class Trial {
        final Node alternate;
        final int[][] a=new int[2][4],b=new int[2][4];
        final int[] usable=new int[2],apart=new int[2];
        String pattern="";
        int value=-1;
        Trial(Node n){alternate=n;}
        // Require the same direction in each contiguous half. Count the
        // disputed labels once, even when a top-three boundary was tied.
        int evidence(int route,boolean left){
            int strength=Integer.MAX_VALUE;
            for(int h=0;h<2;h++){
                int wins=a[h][route],loss=b[h][route],n=wins+loss;
                int edge=left?wins-loss:loss-wins;
                if(n<MIN_EXCLUSIVE||edge<=0)return 0;
                strength=Math.min(strength,10000*edge/(n+20));
            }
            return strength;
        }
        void score(){
            if(Math.min(usable[0],usable[1])<64||Math.min(apart[0],apart[1])<48)return;
            int bestA=0,bestB=0,ra=-1,rb=-1;
            for(int k=0;k<4;k++){
                int l=evidence(k,true),r=evidence(k,false);
                if(l>bestA){bestA=l;ra=k;}
                if(r>bestB){bestB=r;rb=k;}
            }
            if(ra<0||rb<0||ra==rb)return;
            value=Math.min(bestA,bestB);pattern=ra+">A/"+rb+">B";
        }
        Map<String,Object> row(){
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("alternate",alternate.toString());m.put("regimes",pattern);m.put("floor",value);
            m.put("exposures",Arrays.asList(usable[0],usable[1]));
            m.put("disputed",Arrays.asList(apart[0],apart[1]));
            List<Integer> outcomes=new ArrayList<>();
            for(int i=0;i<2;i++)for(int k=0;k<4;k++){
                outcomes.add(a[i][k]);outcomes.add(b[i][k]);
            }
            m.put("exclusive",outcomes);
            return m;
        }
    }
    // A tied boundary is not three distinct preferences. Drop that
    // diagnostic row instead of rewarding the numeral tie-break.
    private static int mask(ScoreInputR31 input,int t,double[] v){
        input.copyRow(t,v);int bits=0;
        for(int j=0;j<10;j++){
            if(!Double.isFinite(v[j]))return 0;
            if(RankTableR24.bucket(v,j)<2)bits|=1<<j;
        }
        return Integer.bitCount(bits)==3?bits:0;
    }
    private static void compare(Trial trial,EvalContextR27 c,PolicySpecR27 p,int[] parent,int start,int end){
        int mid=(start+end)/2,prior=0,prev=-1;
        double[] v=new double[10];
        try(var scores=c.borrowScoresR24(p.withAst(trial.alternate,p.meta),end)){
            for(int t=start;t<end;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                int x=parent[t-start];
                if(x==0||!RankRepairR24.known(c.data,t,end))continue;
                int y=mask(scores,t,v);
                if(y==0)continue;
                int label=1<<(c.labels[t][p.position-1]-1);
                int key=((x&label)!=0?1:0)+((y&label)!=0?2:0);
                if(prev==t-1&&t>start&&c.data.causal.consecutive(t,1)){
                    int h=t<mid?0:1;
                    trial.usable[h]++;
                    if(x!=y)trial.apart[h]++;
                    if(key==1)trial.a[h][prior]++;
                    if(key==2)trial.b[h][prior]++;
                }
                prior=key;prev=t;
            }
        }
        trial.score();
    }
    private static boolean eligible(PolicySpecR27 p,Node b,int depth){
        Node n=op(SwitchTreeR24.OP,p.ast,b);
        return !RouteGuardR24.same(p.ast,b)&&BirthGateR27.fitsR24(n,depth)
                &&RouteGuardR24.reject(n)==null&&FormulaMechanismR24.hasRelation(b)
                &&BirthGateR27.candidateContract(p.withAst(b,p.meta)).ok
                &&BirthGateR27.candidateContract(p.withAst(n,p.meta)).ok;
    }
    private static int ordering(Trial a,Trial b){
        int cmp=Integer.compare(b.value,a.value);
        if(cmp==0)cmp=Integer.compare(Math.min(b.apart[0],b.apart[1]),Math.min(a.apart[0],a.apart[1]));
        if(cmp==0)cmp=a.alternate.toString().compareTo(b.alternate.toString());
        return cmp;
    }
    static Node derive(EvalContextR27 c,PolicySpecR27 parent,int end,int depth,Set<String> skip,Map<String,Object> log){
        if(c.labels!=c.data.draws||end>c.split.trainTo||end<=c.split.trainFrom||end>=c.data.size())
            throw new IllegalArgumentException("R24_SWITCH_TRAIN");
        if(!open(parent.ast))return null;
        int start=Math.max(c.split.trainFrom,end-4096);
        log.put("from",start);log.put("to",end);log.put("half",(start+end)/2);
        int[] masks=new int[end-start];
        double[] v=new double[10];
        try(var scores=c.borrowScoresR24(parent,end)){
            for(int t=start;t<end;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                masks[t-start]=mask(scores,t,v);
            }
        }
        Set<String> tried=new HashSet<>();
        List<Trial> trials=new ArrayList<>();
        List<Node> inputs=new ArrayList<>();
        // Prefer a real constituent of a deep parent to another rescaling.
        for(Node n:nodes(parent.ast)){
            if(inputs.size()>=MAX_INPUTS-10)break;
            if(n==parent.ast||n.kids.length==1||SwitchTreeR24.present(n)||RankTableR24.present(n)
                    ||ReceiptMatrixR24.present(n)||BoundaryRankR24.present(n)||RankTransportR24.present(n)||TripleRuleR24.present(n)||LagWordR24.present(n)||RelationCircuitR24.present(n)||MotionWordR24.present(n)||FlowPolicyR24.present(n)||RankResponseR24.present(n)||EpisodeRankR24.present(n))continue;
            if(eligible(parent,n,depth)&&tried.add(n.toString()))inputs.add(n);
        }
        for(int pos=1;pos<=10;pos++){
            Node atom=leaf("crosscond",pos);
            if(eligible(parent,atom,depth)&&tried.add(atom.toString()))inputs.add(atom);
        }
        for(Node input:inputs){
            Trial t=new Trial(input);
            compare(t,c,parent,masks,start,end);
            trials.add(t);
        }
        // Grow a second layer from the supported part of this particular
        // search. Re-test the joined executable, never average its parents'
        // measured rates. No future period may choose the operands.
        trials.sort(SwitchGraphR24::ordering);
        int keep=Math.min(3,trials.size());
        for(int i=0;i<keep;i++)for(int j=i+1;j<keep;j++){
            Node x=op("zscore",trials.get(i).alternate),y=op("zscore",trials.get(j).alternate);
            for(String join:new String[]{"mul","sub","max"}){
                Node n=op(join,x,y);
                if(!eligible(parent,n,depth)||!tried.add(n.toString()))continue;
                Trial test=new Trial(n);
                compare(test,c,parent,masks,start,end);trials.add(test);
            }
        }
        trials.sort(SwitchGraphR24::ordering);
        Trial winner=null;
        List<Object> evidence=new ArrayList<>();
        int proven=0,excluded=0;
        for(var t:trials){
            evidence.add(t.row());
            if(t.value<=0)continue;
            proven++;
            String identity=key(parent.ast,t.alternate);
            if(skip.contains(identity)){excluded++;continue;}
            if(winner==null)winner=t;
        }
        log.put("tested",trials.size());log.put("repeatable",proven);log.put("excluded",excluded);
        log.put("comparisons",StatsR27.sha256(JsonR27.write(evidence)));
        if(winner==null)return null;
        log.put("chosen",winner.row());
        log.put("pairKey",key(parent.ast,winner.alternate));
        return op(SwitchTreeR24.OP,parent.ast,winner.alternate);
    }
    static String key(Node a,Node b){
        String left=a.toString(),right=b.toString();
        return StatsR27.sha256(left.compareTo(right)<0?left+"|"+right:right+"|"+left);
    }
    private SwitchGraphR24(){}
}
