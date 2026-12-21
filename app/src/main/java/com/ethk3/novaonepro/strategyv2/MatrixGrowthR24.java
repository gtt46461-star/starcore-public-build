package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.Node;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.op;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;
import static com.ethk3.novaonepro.strategyv2.MotionLineageR24.digest;

/** Grow matrix terms, not a list of completed forecasts. All directions
 * come from a TRAIN prefix or from a bound earlier cohort. A failed
 * interaction is allowed to suggest a different term. It cannot donate
 * confidence, rankings, predictions, votes or qualification. */
final class MatrixGrowthR24 {
    static final class Atom {
        final Node node;
        final double gain;
        final int support;
        Atom(Node n,MatrixPanelR24 panel){
            node=n;
            var expr=new MatrixExpressionR24(n);
            int seen=0;
            double[] cross=new double[K],norm=new double[K];
            for(int t=panel.low;t<panel.cut[1];t++){
                if((t&127)==0)CooperativeContinuationR26.poll();
                if(!panel.offer(t,expr))continue;
                double[] x=expr.values[0];seen++;
                for(int i=0;i<K;i++){
                    cross[i]+=x[i*K+panel.response(t,i)];
                    double q=0.;
                    for(int j=0;j<K;j++)q+=x[i*K+j]*x[i*K+j];
                    norm[i]+=q;
                }
            }
            double sum=0.;
            for(int p=0;p<K;p++)sum+=cross[p]*cross[p]/(1.+norm[p]);
            support=seen;gain=sum/Math.max(1,seen);
        }
    }
    final MatrixPanelR24 panel;
    final String law;
    final int depth,phase,limit;
    final List<Atom> basis=new ArrayList<>();
    final List<Object> diary=new ArrayList<>();
    final Set<String> attempted=new HashSet<>(),discard;
    final Set<String> shapes=new HashSet<>();
    List<PolicySpecR27> parents=Collections.emptyList();
    MatrixTransferR24 best;
    String method;
    int tried,repeated,malformed,uninformative,transferred;
    boolean confirmed;
    MatrixGrowthR24(MatrixPanelR24 data,String name,int maxDepth,int step,Set<String> avoid){
        panel=data;law=name;depth=maxDepth;phase=step;discard=avoid;
        limit=steps(panel.stop-panel.low,depth);
    }
    static int steps(int rows,int depth){
        return OPS.size()+Math.max(1,31-Integer.numberOfLeadingZeros(rows))-2+depth;
    }
    private void features(){
        // Preserve weak univariate terms too. A pair may matter jointly
        // even when neither has a large marginal contrast.
        int j=0;
        for(int w:panel.spans){
            int role=(int)Math.floorMod((long)phase+j++,ROLLING.size());
            for(int k=0;k<2;k++){
                var a=new Atom(leaf(ROLLING.get((role+2*k)%ROLLING.size()),0,w-1),panel);
                if(a.support>=48)basis.add(a);
            }
        }
        basis.sort((a,b)->{
            int r=Double.compare(b.gain,a.gain);
            return r==0?a.node.toString().compareTo(b.node.toString()):r;
        });
    }
    private Node pick(long index){
        return basis.get((int)Math.floorMod(index,(long)basis.size())).node;
    }
    private Node contrast(Node a,long start){
        for(int i=0;i<basis.size();i++){
            Node b=pick(start+i);
            if(a.ints[1]!=b.ints[1]&&Math.max(a.ints[1],b.ints[1])>=9)return b;
        }
        return null;
    }
    private String combineAt(long shift){
        return OPS.get((int)Math.floorMod(phase+shift,(long)OPS.size()));
    }
    private void offer(Node child,String action,List<PolicySpecR27> prior){
        if(tried>=limit)return;
        tried++;
        Node n=op(law,child);
        if(!BirthGateR27.fitsR24(n,depth)||!valid(n)){malformed++;return;}
        if(discard.contains(n.toString())||!attempted.add(n.toString())
                ||!shapes.add(topology(n,false))){repeated++;return;}
        var trial=new MatrixTransferR24(n);
        boolean passed=trial.form(panel);
        var record=trial.record();record.put("edit",action);
        diary.add(record);
        if(!passed){uninformative++;return;}
        transferred++;
        if(best==null||trial.score>best.score){
            best=trial;method=action;parents=prior;
        }
    }
    static Node mutate(Node n,int chosen,String kind,int[] cursor){
        if(n.leaf()){
            if(cursor[0]++!=chosen)return n;
            return leaf(kind,n.ints[0],n.ints[1]);
        }
        Node a=mutate(n.kids[0],chosen,kind,cursor),b=mutate(n.kids[1],chosen,kind,cursor);
        return combine(n.op,a,b);
    }
    private void rewrite(PolicySpecR27 parent,PolicySpecR27 donor,int weak){
        if(parent==null)return;
        var prior=Collections.singletonList(parent);Node root=parent.ast.kids[0];
        var expr=new MatrixExpressionR24(root);
        int leafCount=0,which=0;
        for(int i=0;i<expr.root;i++)if(expr.nodes[i].leaf()){
            if(i==weak)which=leafCount;
            leafCount++;
        }
        if(weak<0)which=phase%leafCount;
        int j=0;
        for(var node:expr.nodes)if(node.leaf()&&j++==which){
            boolean timed=ROLLING.contains(node.op);
            var group=timed?ROLLING:Arrays.asList(BALANCE,CURRENT,CYCLE);
            int k=group.indexOf(node.op);
            String alternative=group.get((k+1+phase%(group.size()-1))%group.size());
            offer(mutate(root,which,alternative,new int[1]),"REPLACE_MECHANISM",prior);
            break;
        }
        if(weak>=0){
            // Compare the sibling's explanatory power in a different
            // operation, never inherit the parent's old score.
            String alternate=OPS.get((OPS.indexOf(root.op)+1+phase%(OPS.size()-1))%OPS.size());
            offer(combine(alternate,root.kids[0],root.kids[1]),"CHANGE_OPERATOR",prior);
        }
        offer(combine(combineAt(1),root,pick(phase)),"GROW_ANCESTOR",prior);
        if(donor!=null&&!parent.policyHash().equals(donor.policyHash())
                &&!root.equals(donor.ast.kids[0])){
            offer(combine(combineAt(2),root,donor.ast.kids[0]),"JOIN_EXPRESSIONS",Arrays.asList(parent,donor));
        }
    }
    // Compile a prior TRAIN discovery into a new, executable hypothesis.
    // The two operands now read disjoint raw intervals. Contracted
    // evidence needs the exact prior expression on BOTH sides.
    static Node fromContext(PolicySpecR27 parent,int signal){
        require(parent!=null&&valid(parent.ast)&&signal>=0&&signal<MatrixContextR24.FIELDS);
        int group=signal/MatrixContextR24.CHANNELS;
        int width=MatrixScalesR24.MARKS[group],limit=MatrixScalesR24.MARKS[group+1];
        int type=signal%MatrixScalesR24.D;
        String channel=ROLLING.get(type%ROLLING.size());
        Node a=leaf(channel,0,width-1),b=leaf(channel,width,limit-1);
        if(type>=ROLLING.size()){
            a=combine(CHAIN,parent.ast.kids[0],a);
            b=combine(CHAIN,parent.ast.kids[0],b);
        }
        Node relation=combine(signal%MatrixContextR24.CHANNELS<MatrixScalesR24.D?ANGLE:ENERGY,a,b);
        // Equal-length adjacent halves alone are one scale. Remove the
        // full-span response as a separate operand for this contrast.
        return 2*width==limit?combine(PROJECT,relation,leaf(channel,0,limit-1)):relation;
    }
    // Compile an observed cross-field contribution into a new local
    // product program. Centering and scaling in the symbolic program
    // are freshly fitted on TRAIN. No previous weights enter the AST.
    private static Node term(PolicySpecR27 parent,int f,int first,int end){
        Node raw=leaf(ROLLING.get(f%ROLLING.size()),first,end-1);
        return f<ROLLING.size()?raw:combine(CHAIN,parent.ast.kids[0],raw);
    }
    static Node fromInteraction(PolicySpecR27 parent,int code){
        require(parent!=null&&valid(parent.ast)&&code>=0&&code<MatrixAttributionR24.COUNT);
        int band=code/MatrixProductsR24.L,i=code%MatrixProductsR24.L/MatrixScalesR24.D,j=code%MatrixScalesR24.D;
        int width=MatrixScalesR24.MARKS[band],total=MatrixScalesR24.MARKS[band+1];
        Node fresh=term(parent,i,0,width),old=term(parent,j,width,total);
        Node product=combine(LOCAL,fresh,old);
        if(2*width==total)
            return combine(PROJECT,product,leaf(ROLLING.get(i%ROLLING.size()),0,total-1));
        return product;
    }
    int signal=-1,interaction=-1;
    private void disjoint(){
        // Rank the raw components on the first TRAIN block only. The
        // two different geometries compete in the next block as usual.
        for(int j=0;j<basis.size();j++){
            Node a=pick((long)phase+j);
            int width=a.ints[1]+1;
            for(int k=0;k<basis.size();k++){
                Node b=pick((long)phase+k);
                int total=b.ints[1]+1;
                if(total-width<4||total==2*width||Math.max(width,total-width)<10)continue;
                Node prior=leaf(b.op,width,total-1);
                offer(combine(ANGLE,a,prior),"DIRECTION_INTERACTION",Collections.emptyList());
                offer(combine(ENERGY,a,prior),"SCALE_INTERACTION",Collections.emptyList());
                return;
            }
        }
    }
    void grow(PolicySpecR27 parent,PolicySpecR27 donor,int weak){
        grow(parent,donor,weak,-1);
    }
    void grow(PolicySpecR27 parent,PolicySpecR27 donor,int weak,int lesson){
        grow(parent,donor,weak,lesson,-1);
    }
    void grow(PolicySpecR27 parent,PolicySpecR27 donor,int weak,int lesson,int pair){
        require(pair>=-1&&pair<MatrixAttributionR24.COUNT&&(pair<0||parent!=null));
        interaction=pair;
        require(lesson>=-1&&lesson<MatrixContextR24.FIELDS&&(lesson<0||parent!=null));
        signal=lesson;
        features();
        if(basis.size()<2||contrast(pick(0),1)==null)return;
        if(pair>=0)offer(fromInteraction(parent,pair),"COMPILE_PRODUCT",Collections.singletonList(parent));
        if(signal>=0)offer(fromContext(parent,signal),"COMPILE_CONTEXT",Collections.singletonList(parent));
        rewrite(parent,donor,weak);
        disjoint();
        while(tried<limit){
            int j=tried;
            Node a=pick(j+(long)phase),b=contrast(a,2L*j+1);
            if(b==null)break;
            String op=combineAt(j);
            if(j%4==0&&depth>=4){
                int offset=Math.min(a.ints[1],b.ints[1]);
                String kind=SOURCES.get(Math.floorMod(j/4+phase,3));
                Node edge=leaf(kind,0,offset);
                a=combine(combineAt(j+2),a,edge);
            }
            if(j>=OPS.size()&&best!=null&&j%3==1&&best.program.depth()<depth){
                offer(combine(op,best.program.kids[0],b),"RECURSE",parents);
            }else if(j>=OPS.size()&&best!=null&&j%3==2){
                Node previous=best.program.kids[0];
                offer(combine(op,previous.kids[0],previous.kids[1]),"RECOMPOSE",parents);
            }else if(depth>=4&&j%5==3){
                // Two different rates of change may interact with a
                // third relation on an immediately preceding interval.
                int offset=Math.min(a.ints[1],b.ints[1])+1;
                if(offset*2<=panel.spans.last()){
                    Node past=leaf(FLOW,offset,2*offset-1);
                    b=combine(combineAt(j+1),b,past);
                }
                offer(combine(op,a,b),"ADJACENT_WINDOWS",Collections.emptyList());
            }else offer(combine(op,a,b),"DISCOVER",Collections.emptyList());
        }
        if(best!=null)confirmed=best.confirm(panel);
    }
    Map<String,Object> record(){
        var r=panel.account();
        var inputs=new ArrayList<Object>();
        for(Atom a:basis)inputs.add(Arrays.asList(a.node.toString(),a.support,a.gain));
        r.put("contextField",signal);r.put("interaction",interaction);
        r.put("basis",inputs);r.put("phase",phase);r.put("limit",limit);r.put("law",law);
        r.put("attempts",tried);r.put("repeated",repeated);r.put("malformed",malformed);
        r.put("rejected",uninformative);r.put("transfers",transferred);
        require(tried==repeated+malformed+uninformative+transferred);
        r.put("candidates",diary);r.put("method",method);
        var lineage=new ArrayList<String>();for(var v:parents)lineage.add(v.policyHash());
        r.put("parents",lineage);r.put("selected",best==null?null:best.record());
        r.put("confirmed",confirmed);
        r.put("basisDigest",digest(inputs));
        return r;
    }
}
