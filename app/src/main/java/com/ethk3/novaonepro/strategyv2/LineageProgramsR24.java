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
    private static final String INDEPENDENT="SURVIVOR_SELECTOR_AND_UPDATE_R35";
    private final boolean independent;
    boolean hasSourceControls(){
        return independent||!"F_STACK".equals(child.spec.meta.operator)||BoardProgramR24.root(child.spec);
    }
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
        this(child,parents,best,previous,incumbent,true);
    }
    private LineageProgramsR24(Program child,List<Program> parents,Program best,Program previous,Program incumbent,boolean independent){
        this.independent=independent;
        this.child=child;
        PolicySpecR27 spec=child.spec;
        if(!BoardMatrixR24.legal(spec)||spec.meta==null)throw new IllegalArgumentException("ILLEGAL_CHILD");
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
            if(p==null||!p.spec.policyHash().equals(ids.get(i))||!BoardMatrixR24.legal(p.spec))
                throw new IllegalArgumentException("PARENT_VERSION_MISMATCH");
            add("PARENT_"+i,p);
            original.add(p.spec);
            var diff=new ArrayList<>();
            for(var edit:FormulaIdentityR341.diff(p.spec.ast,spec.ast))diff.add(edit.fields());
            edits.add(Arrays.asList(ids.get(i),p.key,FormulaIdentityR341.structure(p.spec),diff));
        }
        if(best==null||!BoardMatrixR24.legal(best.spec)||previous!=null&&!BoardMatrixR24.legal(previous.spec)
                ||incumbent!=null&&!BoardMatrixR24.legal(incumbent.spec))throw new IllegalArgumentException("REQUIRED_BASELINE");
        add(SELECT,best);
        if(previous!=null)add(PRIOR,previous);
        if(incumbent!=null)add(CURRENT,incumbent);
        if(BoardProgramR24.root(spec))field(original);
        else if(!original.isEmpty()&&"F_STACK".equals(spec.meta.operator))fusion(original);
        else reductions(original);
    }
    private void field(List<PolicySpecR27> originals){
        var s=child.spec;
        if(BoardBlendR24.fixed(s.ast)||originals.size()>2)throw new IllegalArgumentException("FIELD_CHILD");
        for(var p:originals)if(!BoardProgramR24.root(p)||BoardBlendR24.fixed(p.ast))
            throw new IllegalArgumentException("FIELD_PARENT");
        if(BoardBlendR24.blend(s.ast)){
            Node first=BoardBlendR24.arm(s.ast,0),second=BoardBlendR24.arm(s.ast,1);
            if(originals.size()==2){
                if(!BoardGrowthR24.COMBINE.equals(s.meta.operator)||
                        !s.ast.equals(BoardBlendR24.contested(s.ast)?
                                BoardBlendR24.contest(originals.get(0).ast,originals.get(1).ast):
                                BoardBlendR24.join(originals.get(0).ast,originals.get(1).ast,true)))
                    throw new IllegalArgumentException("FIELD_PAIR_CHANGED");
                drop("REMOVE_0",originals.get(1).ast);drop("REMOVE_1",originals.get(0).ast);
            }else if(originals.size()==1&&BoardBlendR24.blend(originals.get(0).ast)&&
                    (BoardGrowthR24.CHANGE.equals(s.meta.operator)||MechanismStudyR24.OP.equals(s.meta.operator))){
                Node before=originals.get(0).ast;
                Node left=BoardBlendR24.arm(before,0),right=BoardBlendR24.arm(before,1);
                if(BoardBlendR24.contested(before)!=BoardBlendR24.contested(s.ast))
                    throw new IllegalArgumentException("FIELD_CHANGED_COMPETITION");
                int shared=(first.equals(left)||first.equals(right)?1:0)+(second.equals(left)||second.equals(right)?1:0);
                if(shared!=1)throw new IllegalArgumentException("FIELD_EDIT_CHANGED_BOTH");
                drop("UNDO_EDIT",before);drop("REMOVE_0",second);drop("REMOVE_1",first);
            }else throw new IllegalArgumentException("FIELD_PAIR_MISSING");
            drop(BASELINE,BoardBlendR24.equal(s.ast));
            if(BoardBlendR24.contested(s.ast))drop("DISTRIBUTION_ONLY",BoardBlendR24.join(first,second,true));
        }else if(originals.size()==2){
            if(!BoardGrowthR24.JOIN.equals(s.meta.operator))throw new IllegalArgumentException("FIELD_UNDECLARED_JOIN");
            Node a=originals.get(0).ast,b=originals.get(1).ast;
            Node[] off=BoardBlendR24.reductions(s.ast,a,b);
            if(off==null)throw new IllegalArgumentException("FIELD_NO_DISTINCT_DONORS");
            drop("REMOVE_0",off[0]);drop("REMOVE_1",off[1]);
            drop(BASELINE,BoardBlendR24.join(a,b,false));
        }else if(originals.size()==1){
            if(!BoardGrowthR24.CHANGE.equals(s.meta.operator)&&!MechanismStudyR24.OP.equals(s.meta.operator)
                    &&!"REPAIR".equals(s.meta.operator))throw new IllegalArgumentException("FIELD_UNDECLARED_EDIT");
            if(BoardBlendR24.blend(originals.get(0).ast))throw new IllegalArgumentException("FIELD_PARENT_DROPPED");
            drop("UNDO_EDIT",originals.get(0).ast);
        }else if(!"GENERATE".equals(s.meta.operator))throw new IllegalArgumentException("FIELD_MISSING_ORIGIN");
        if(BoardPreferenceR24.OP.equals(s.ast.op)){
            drop("REMOVE_READOUT",BoardProgramR24.underlying(s.ast));
            if(BoardMatchedR24.root(s.ast))drop("REMOVE_ROLE_CONTEST",BoardMatchedR24.restore(s.ast));
            else if(BoardRoutingR24.member(s.ast))
                drop("REMOVE_ROLE_CONTEST",leaf(BoardPreferenceR24.OP,s.ast.ints[0],s.ast.ints[1],
                        BoardRoutingR24.original(s.ast.ints[2])));
        }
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
        boolean embedded=BranchUpdateR24.present(spec.ast);
        if(independent){
            var first=original.get(0);
            var expected=new PolicySpecR27(spec.ast,first.position,first.rule,first.program,first.threshold,first.rate,
                    1,!embedded,embedded?0:first.lr,embedded?0:first.forget,null);
            if(!expected.policyHash().equals(spec.policyHash()))
                throw new IllegalArgumentException("FUSION_SELECTOR_NOT_FROM_SURVIVOR");
            for(var parent:original)if(parent.meta==null||parent.meta.generation>=spec.meta.generation||
                    parent.position!=spec.position)throw new IllegalArgumentException("FUSION_PARENT_SCOPE");
        }
        if(embedded){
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
            remove("REMOVE_0",b,original.get(1),true);
            remove("REMOVE_1",a,original.get(0),true);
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
            var survivor=subset.get(0);
            remove("REMOVE_"+i,FusionOpsR27.combineR341(subset,rest,how,survivor),survivor,false);
            // Preserve the component deletion with the original coefficients.
            // A second fixed unit-weight arm discards every joint fitted value.
            if(independent&&scales!=null){
                double[] clean=new double[subset.size()];Arrays.fill(clean,1d);
                remove("NO_SOURCE_"+i,FusionOpsR27.weighted(subset,clean,survivor).ast,survivor,false);
            }
        }
        double[] unit=new double[original.size()];Arrays.fill(unit,1);
        drop(BASELINE,FusionOpsR27.weighted(original,unit,original.get(0)).ast);
    }
    private void remove(String role,Node node,PolicySpecR27 survivor,boolean embedded){
        if(!independent){drop(role,node);return;}
        // A surviving live branch already owns its optimizer and temperature.
        // No learned readout or route from the deleted parent can be reused.
        PolicySpecR27 reduced=new PolicySpecR27(node,survivor.position,survivor.rule,survivor.program,
                survivor.threshold,survivor.rate,1,false,embedded?0:survivor.lr,embedded?0:survivor.forget,null);
        add(role,new Program(reduced,1));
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
        if(independent&&"F_STACK".equals(child.spec.meta.operator)&&!BoardProgramR24.root(child.spec))
            out.put("sourceRemoval",INDEPENDENT);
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
        var group=new LineageProgramsR24(child,parents,load(roles,programs,SELECT),load(roles,programs,PRIOR),load(roles,programs,CURRENT),INDEPENDENT.equals(doc.get("sourceRemoval")));
        if(!JsonR27.write(group.document()).equals(JsonR27.write(doc)))throw new IllegalArgumentException("CHANGED_COMPARISON_SET");
        return group;
    }
}
