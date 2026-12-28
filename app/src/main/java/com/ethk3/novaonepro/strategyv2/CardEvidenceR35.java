package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;

/** Retain each whole development block including abstentions, losses and
 * all control branches. Probe similarities never enter a utility score. */
final class CardEvidenceR35 {
    static final class Actions {
        final int[] action=new int[N],proposal=new int[N];
        int count;
        void add(int i,Vote v){
            action[i]=v.action;proposal[i]=v.proposal;
            if(v.action>0)count++;
        }
        boolean near(Actions previous){
            int shared=0;
            for(int i=0;i<N;i++)if(action[i]!=0&&action[i]==previous.action[i])shared++;
            return 39*shared>=19*(count+previous.count);
        }
        boolean effect(int[] prior){
            boolean used=false;int changed=0;
            for(int i=0;i<N;i++)if(proposal[i]!=prior[i]){
                changed++;
                if(action[i]!=0)used=true;
            }
            return changed>=26&&used;
        }
        void write(DataOutputStream out)throws IOException{
            for(int v:action)out.writeShort(v);
            for(int v:proposal)out.writeShort(v);
        }
        static Actions read(DataInputStream in)throws IOException{
            var result=new Actions();
            for(int i=0;i<N;i++){
                result.action[i]=in.readUnsignedShort();
                if(result.action[i]!=0)result.count++;
            }
            for(int i=0;i<N;i++){
                int v=in.readUnsignedShort();result.proposal[i]=v;
                require(v>=1&&v<=1200&&(result.action[i]==0||result.action[i]==v));
            }
            return result;
        }
    }
    static final class Archive {
        private final Set<String> structures=new HashSet<>();
        private final List<Actions> first=new ArrayList<>(),effective=new ArrayList<>();
        private final Set<String> accepted=new HashSet<>();
        String decide(CardTreeR35 model,Actions a,int[] cold,int[][] removed,String before){
            if(!structures.add(model.phenotype))return "SAME_GRAPH";
            if(a.count==0)return "NO_ACTION";
            for(var prev:first)if(a.near(prev))return "NEAR_CLONE";
            first.add(a);
            if(model.updates()<=0||model.state().equals(before))return "NO_UPDATE";
            if(!a.effect(cold))return "WEAK_TRAINING";
            if(!accepted.containsAll(Arrays.asList(model.edges)))return "UNVERIFIED_PARENT";
            for(int[] row:removed)if(!a.effect(row))return "WEAK_PARENT";
            for(var prev:effective){
                int changes=0;
                for(int t=0;t<N;t++)if(a.proposal[t]!=prev.proposal[t])changes++;
                if(changes<26)return "SAME_PROPOSAL";
            }
            effective.add(a);
            require(accepted.add(model.trial));
            return "DISTINCT_TRAIN_EFFECT";
        }
        static boolean representative(String reason){
            return !("SAME_GRAPH".equals(reason)||"NO_ACTION".equals(reason)||"NEAR_CLONE".equals(reason));
        }
    }
    /** A fixed 3 x 32 tape. Cumulative regret and streaks span all blocks. */
    static final class Tape {
        final int[] moves=new int[VALIDATE],labels=new int[VALIDATE];
        final int[] acts=new int[BLOCKS],hits=new int[BLOCKS],losses=new int[BLOCKS];
        final double[] q=new double[VALIDATE],squared=new double[BLOCKS];
        int maxMiss,streak,total,count;
        void add(int t,int code,double p,int[] y){
            record(t,code,p,code==0?-1:correct(code,y)?1:0);
        }
        void record(int t,int code,double p,int label){
            require(t==count++&&t<VALIDATE&&p>=0&&p<=1&&code>=0&&code<=1200);
            require(code==0?label==-1:label==0||label==1);
            int block=t/BLOCK;
            moves[t]=code;q[t]=p;
            if(code==0){labels[t]=-1;return;}
            boolean ok=label==1;
            labels[t]=label;
            acts[block]++;
            if(ok){hits[block]++;total++;streak=0;}
            else{losses[block]++;maxMiss=Math.max(maxMiss,++streak);}
            squared[block]+=(p-labels[t])*(p-labels[t]);
        }
        void add(int t,Vote v,int[] y){add(t,v.action,v.prob,y);}
        int net(int block){return 10*hits[block]-3*acts[block];}
        int worst(Tape other){
            require(count==VALIDATE&&other.count==VALIDATE);
            int low=Integer.MAX_VALUE;
            for(int j=0;j<BLOCKS;j++)low=Math.min(low,net(j)-other.net(j));
            return low;
        }
        // Same calendar and matched exposure are distinct estimands.
        int[][] paired(Tape other){
            int[][] pairs=new int[BLOCKS][6];
            for(int i=0;i<VALIDATE;i++){
                int[] row=pairs[i/BLOCK];
                if(labels[i]<0||other.labels[i]<0){row[4]++;continue;}
                if(labels[i]>other.labels[i])row[0]++;
                else if(labels[i]<other.labels[i])row[1]++;
                else if(labels[i]==0)row[2]++;
                else row[3]++;
                if(moves[i]==other.moves[i])row[5]++;
            }
            return pairs;
        }
        boolean dominates(Tape other){
            if(worst(other)<=0||maxMiss>other.maxMiss)return false;
            int[][] pair=paired(other);
            for(int j=0;j<BLOCKS;j++){
                int[] r=pair[j];
                if(r[4]>BLOCK/4||r[0]<=r[1]||squared[j]*other.acts[j]>other.squared[j]*acts[j])return false;
            }
            return true;
        }
        void write(DataOutputStream out)throws IOException{
            require(count==VALIDATE);
            for(int t=0;t<count;t++){
                out.writeShort(moves[t]);out.writeByte(labels[t]);out.writeDouble(q[t]);
            }
        }
    }
    static final class Trial {
        final CardTreeR35 model,cold,baseOnly;
        final CardTreeR35[] remove;
        final Actions actions=new Actions();
        final int[] untrained=new int[N];
        final int[][] dropped;
        final Tape tested=new Tape(),naive=new Tape(),frozen=new Tape(),equal=new Tape();
        final Tape[] predecessor,without;
        final String before;
        String execution,reason;
        Trial(CardTreeR35 model,CardFieldR35 zero){
            require(zero.steps()==0);
            this.model=model;
            cold=new CardTreeR35(model.trial,zero,model.law,model.node,model.parents);
            baseOnly=new CardTreeR35(model.trial,model.field,model.law,model.node,model.parents);
            before=cold.state();
            int count=model.parents.length;
            remove=new CardTreeR35[count];dropped=new int[count][N];
            without=new Tape[count];predecessor=new Tape[count];
            for(int j=0;j<count;j++){
                remove[j]=model.drop(j);without[j]=new Tape();predecessor[j]=new Tape();
            }
        }
        static String firstStep(CardTreeR35 model,Input input,String dispatch,String before,Vote first){
            return hash("FIRST_STEP",dispatch,model.trial,model.phenotype,input.x.target,
                    before,first.proposal,first.action,model.state());
        }
        void train(Input input,int[] y,String dispatch){
            Vote first=model.update(input,y);
            if(execution==null)execution=firstStep(model,input,dispatch,before,first);
            for(var drop:remove)drop.update(input,y);
        }
        void seal(){
            require(model.updates()==READOUT&&execution!=null);
            model.seal();for(var h:remove)h.seal();
        }
        void probe(Input input,int t){
            actions.add(t,model.predict(input));
            untrained[t]=cold.predict(input).proposal;
            for(int j=0;j<remove.length;j++)dropped[j][t]=remove[j].predict(input).proposal;
        }
        void evaluate(Input x,int t,int[] y){
            tested.add(t,model.predict(x),y);
            naive.add(t,1,.3,y);
            frozen.add(t,baseOnly.predict(x),y);
            for(int j=0;j<remove.length;j++){
                predecessor[j].add(t,new Vote(x.read(model.parents[j])),y);
                without[j].add(t,remove[j].predict(x),y);
            }
            if(remove.length==2)equal.add(t,new Vote(mix(x.read(model.parents[0]),x.read(model.parents[1]),.5)),y);
        }
        boolean aided(){
            if(!tested.dominates(naive)||!tested.dominates(frozen))return false;
            for(int j=0;j<remove.length;j++)if(!tested.dominates(predecessor[j])||!tested.dominates(without[j]))return false;
            return remove.length!=2||tested.dominates(equal);
        }
        boolean eligible(){return "DISTINCT_TRAIN_EFFECT".equals(reason);}
    }
}
