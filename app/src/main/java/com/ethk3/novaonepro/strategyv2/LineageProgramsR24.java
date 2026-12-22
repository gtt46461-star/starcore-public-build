package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/**
 * Rebuild the required comparisons from the actual executable programs.
 * No catalog of winning rules. The same mechanism may have several policies
 * and one frozen executable may serve several roles without creating more
 * observations. Removal arms are observer-only and cannot become candidates.
 */
final class LineageProgramsR24 {
    static final String CHILD="CHILD",PRIOR="PRIOR_CHAMPION",SELECT="STRONG_SELECT",
            CURRENT="INCUMBENT",BASELINE="FIXED_EQUAL",KEY="lineageProgramsR24";
    static final int MAX_ROLES=20;
    static final class Program {
        final PolicySpecR27 spec;
        final double tau;
        final String key;
        Program(PolicySpecR27 p,double tau){
            if(p==null||!Double.isFinite(tau)||tau<=0||!BoardProgramR24.contract(p)||BoardProgramR24.root(p)&&tau!=1)
                throw new IllegalArgumentException("MISSING_PROGRAM_OR_WEIGHTS");
            spec=p;this.tau=tau;key=hash("R24_ARM_PROGRAM_1",spec.policyHash(),tau);
        }
    }
    final LinkedHashMap<String,Program> unique=new LinkedHashMap<>();
    final LinkedHashMap<String,String> roles=new LinkedHashMap<>();
    final List<Object> edits=new ArrayList<>();
    final Program child;
    final String family,mechanism;
    private void add(String role,Program p){
        if(p==null)throw new IllegalArgumentException("MISSING_ARM:"+role);
        if(!role.equals(CHILD)&&p.spec.policyHash().equals(child.spec.policyHash()))
            throw new IllegalArgumentException("CHILD_REUSED:"+role);
        if(roles.size()>=MAX_ROLES||roles.put(role,p.key)!=null)
            throw new IllegalArgumentException("AMBIGUOUS_OR_EXCESS_ARMS");
        unique.putIfAbsent(p.key,p);
    }
    LineageProgramsR24(Program child,List<Program> parents,Program best,Program previous,Program incumbent){
        this.child=child;
        PolicySpecR27 spec=child.spec;
        if(!FailureProfileR30.legal(spec)||spec.meta==null)throw new IllegalArgumentException("ILLEGAL_CHILD");
        var graph=new FormulaMechanismR24(spec);
        family=graph.substantive?graph.idea:spec.meta.idea;
        mechanism=graph.substantive?graph.strategy:FormulaIdentityR341.structure(spec);
        add(CHILD,child);
        List<String> ids=spec.meta.parents;
        if(ids.size()!=parents.size()||new LinkedHashSet<>(ids).size()!=ids.size()||
                ("F_STACK".equals(spec.meta.operator)&&ids.size()<2))
            throw new IllegalArgumentException("INCOMPLETE_OR_DUPLICATE_PARENTAGE");
        List<PolicySpecR27> original=new ArrayList<>();
        for(int i=0;i<ids.size();i++){
            Program p=parents.get(i);
            if(p==null||!p.spec.policyHash().equals(ids.get(i))||!FailureProfileR30.legal(p.spec))
                throw new IllegalArgumentException("PARENT_VERSION_MISMATCH");
            add("PARENT_"+i,p);
            original.add(p.spec);
            var diff=new ArrayList<>();
            for(var edit:FormulaIdentityR341.diff(p.spec.ast,spec.ast))diff.add(edit.fields());
            edits.add(Arrays.asList(ids.get(i),p.key,FormulaIdentityR341.structure(p.spec),diff));
        }
        if(best==null||!FailureProfileR30.legal(best.spec)||previous!=null&&!FailureProfileR30.legal(previous.spec)
                ||incumbent!=null&&!FailureProfileR30.legal(incumbent.spec))throw new IllegalArgumentException("REQUIRED_BASELINE");
        add(SELECT,best);
        if(previous!=null)add(PRIOR,previous);
        if(incumbent!=null)add(CURRENT,incumbent);
        if(!original.isEmpty()&&"F_STACK".equals(spec.meta.operator))fusion(original);
        else reductions(original);
    }
    private static double[] weights(Node sum,List<PolicySpecR27> parents){
        int n=parents.size();
        double[] fitted=new double[n];
        for(int i=n-1;i>=0;i--){
            Node term=sum;
            if(i>0){
                if(!"add".equals(sum.op))return null;
                term=sum.kids[1];sum=sum.kids[0];
            }
            if(!"mul".equals(term.op)||!"c".equals(term.kids[0].op)
                    ||!term.kids[1].equals(op("zscore",parents.get(i).ast)))return null;
            fitted[i]=term.kids[0].param;
            if(!Double.isFinite(fitted[i])||fitted[i]==0)return null;
        }
        return fitted;
    }
    private void fusion(List<PolicySpecR27> original){
        var spec=child.spec;
        if(BranchUpdateR24.present(spec.ast)){
            if(!BranchUpdateR24.complete(spec)||original.size()!=2)throw new IllegalArgumentException("INCOMPLETE_BRANCH");
            Node a=spec.ast.kids[0],b=spec.ast.kids[1];
            Node[] off=new Node[2];
            for(int i=0;i<2;i++){
                var live=spec.ast.kids[i];
                if(!BranchUpdateR24.kind(live.op)||Double.compare(unique.get(roles.get("PARENT_"+i)).tau,live.kids[1].param)!=0
                        ||!live.equals(BranchUpdateR24.branch(original.get(i),live.kids[1].param,true)))
                    throw new IllegalArgumentException("LEARNER_CHANGED_PARENT");
                off[i]=BranchUpdateR24.branch(original.get(i),live.kids[1].param,false);
            }
            drop("REMOVE_0",b);drop("REMOVE_1",a);
            drop("FIX_LEFT_UPDATER",op(spec.ast.op,off[0],b));
            drop("FIX_RIGHT_UPDATER",op(spec.ast.op,a,off[1]));
            drop("FIX_BOTH_UPDATERS",op(spec.ast.op,off[0],off[1]));
            drop(BASELINE,op("add",op("zscore",a),op("zscore",b)));
            return;
        }
        double[] scales=weights(spec.ast,original);
        String how=scales!=null?"TRAIN_WEIGHTED_ZSCORE":"if".equals(spec.ast.op)?"REGIME_TWO_BRANCH":"RANK_VOTE";
        if(how.equals("REGIME_TWO_BRANCH")&&original.size()!=2)throw new IllegalArgumentException("EXCESS_REGIME_PARENTS");
        if(!spec.ast.equals(FusionOpsR27.combineR341(original,scales,how,original.get(0))))
            throw new IllegalArgumentException("UNREPRODUCIBLE_FUSION");
        for(int i=0;i<original.size();i++){
            var subset=new ArrayList<>(original);subset.remove(i);
            double[] rest=null;
            if(scales!=null){
                rest=new double[scales.length-1];
                System.arraycopy(scales,0,rest,0,i);
                System.arraycopy(scales,i+1,rest,i,rest.length-i);
            }
            drop("REMOVE_"+i,FusionOpsR27.combineR341(subset,rest,how,original.get(0)));
        }
        double[] unit=new double[original.size()];Arrays.fill(unit,1);
        drop(BASELINE,FusionOpsR27.weighted(original,unit,original.get(0)).ast);
    }
    private void drop(String role,Node node){
        // Remove the branch while preserving the child's frozen readout and
        // selector. Do not refit to scores in the confirmation window.
        add(role,new Program(child.spec.withAst(node,null),child.tau));
    }
    private void reductions(List<PolicySpecR27> original){
        PolicySpecR27 spec=child.spec;
        if(original.size()==1&&spec.position==original.get(0).position){
            Node undone=FormulaIdentityR341.revertSingleEditR341(original.get(0).ast,spec.ast);
            if(undone!=null&&!undone.equals(spec.ast))drop("UNDO_EDIT",undone);
        }
        // Test each binary decision with one branch removed in turn. A
        // threshold and its predicate are a single gate, not two parents.
        List<Node> nodes=nodes(spec.ast);
        int pairs=0;
        for(int i=0;i<nodes.size();i++){
            Node n=nodes.get(i);
            if(n.kids.length<2)continue;
            int l=n.op.equals("if")?2:0,r=l+1;
            if(BranchUpdateR24.kind(n.op))throw new IllegalArgumentException("UNDECLARED_LEARNER");
            if(type(n.kids[l])==Type.CONST||type(n.kids[r])==Type.CONST)continue;
            drop("NODE_"+i+"_DROP_LEFT",replace(spec.ast,i,n.kids[r]));
            drop("NODE_"+i+"_DROP_RIGHT",replace(spec.ast,i,n.kids[l]));
            pairs++;
        }
        if(original.size()>1&&pairs==0)throw new IllegalArgumentException("NO_PARENT_BRANCH_WITNESS");
    }

    boolean dynamic(){
        for(Program p:unique.values())if(p.spec.ast.modelPositions!=0)return true;
        return false;
    }
    Map<String,Object> document(){
        var out=new LinkedHashMap<String,Object>();
        var m=new LinkedHashMap<String,Object>();
        for(var entry:unique.entrySet()){
            var v=entry.getValue();
            m.put(entry.getKey(),Arrays.asList(v.spec.fullJson(),v.tau,v.spec.policyHash()));
        }
        out.put("roles",roles);out.put("programs",m);
        out.put("edits",edits);out.put("family",family);out.put("mechanism",mechanism);
        out.put("derivation",child.spec.meta.operator);
        out.put("inputs",child.spec.inputs());out.put("protocol",LineageContrastR24.contract());
        return out;
    }
    private static Program load(Map<?,?> roles,Map<?,?> programs,String role){
        if(!roles.containsKey(role))return null;
        var a=(List<?>)programs.get(roles.get(role));
        if(a==null||a.size()!=3)throw new IllegalArgumentException("LINEAGE_VERSION_MISSING");
        var x=new Program(PolicySpecR27.parse((String)a.get(0)),((Number)a.get(1)).doubleValue());
        if(!x.key.equals(roles.get(role))||!x.spec.policyHash().equals(a.get(2)))throw new IllegalArgumentException("WRONG_ROLE_VERSION");
        return x;
    }
    static LineageProgramsR24 reopen(Map<?,?> doc){
        Map<?,?> roles=(Map<?,?>)doc.get("roles"),programs=(Map<?,?>)doc.get("programs");
        Program child=load(roles,programs,CHILD);
        if(child==null||child.spec.meta==null||roles.size()>MAX_ROLES)throw new IllegalArgumentException("MISSING_CHILD_VERSION");
        List<Program> parents=new ArrayList<>();
        for(int i=0;i<child.spec.meta.parents.size();i++)parents.add(load(roles,programs,"PARENT_"+i));
        var group=new LineageProgramsR24(child,parents,load(roles,programs,SELECT),load(roles,programs,PRIOR),load(roles,programs,CURRENT));
        if(!JsonR27.write(group.document()).equals(JsonR27.write(doc)))throw new IllegalArgumentException("CHANGED_COMPARISON_SET");
        return group;
    }
}
