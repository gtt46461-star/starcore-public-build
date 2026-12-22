package com.ethk3.novaonepro.strategyv2;

/** The formula visible in statistics must be the same executable object
 * that generated the forecast. Display labels never define a family. */
public final class FormulaDescriptionR24 {
    public final String policy,idea,strategy,expression,recipe,mechanism,operator,origin;
    public final int position;
    public final boolean substantive,learnedPermutation,pathWindow,responseWindow,assignmentWindow,kernelWindow,pairedWindow;
    private FormulaDescriptionR24(PolicySpecR27 p) {
        policy=p.policyHash();
        position=p.position;pathWindow=ForecastWindowR24.tracked(p.ast);
        pairedWindow=ActionSetR24.PAIRED.equals(p.ast.op);
        kernelWindow=ActionSetR24.RELATION.equals(p.ast.op);
        assignmentWindow=ActionSetR24.ASSIGN.equals(p.ast.op);
        responseWindow=ActionSetR24.RESPONSE.equals(p.ast.op);
        FormulaMechanismR24 m=new FormulaMechanismR24(p);
        substantive=m.substantive;
        idea=m.idea;strategy=m.strategy;
        mechanism=m.relation;
        boolean learned=false;
        for(PolicyAstR27.Node n:PolicyAstR27.nodes(p.ast)) learned|=PermutationWordR24.supports(n.op)||OrbitSpectrumR24.kind(n.op);
        learnedPermutation=learned;
        expression=p.ast.toString();
        String detail=CouplingGrowthR24.describe(p);
        recipe=(detail.isEmpty()?"":detail+"\n")+PolicyAstR27.describe(p.ast)+(p.program==null?"":" · 选择条件 "+p.program.describe());
        origin=p.meta==null?"":p.meta.idea;
        operator=p.meta==null?"":p.meta.operator;
    }
    public static FormulaDescriptionR24 read(String policy,String original) {
        if(policy==null||original==null||original.length()>65536)throw new IllegalArgumentException("FORMULA_SIZE");
        PolicySpecR27 spec=PolicySpecR27.parse(original);
        if(!policy.equals(spec.policyHash()))throw new IllegalArgumentException("FORMULA_IDENTITY");
        return new FormulaDescriptionR24(spec);
    }
}
