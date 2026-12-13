package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

public final class StudyPageR24Fixture {
    private StudyPageR24Fixture(){}
    public static void build(SQLiteDatabase db,ResearchGraphSpecsR30R1.Spec spec)throws Exception{
        String view=spec.id;
        if(view.equals("R05")){FailureEditR24AndroidTest.displayFixture(db);return;}
        ReplayDatasetR27 d=view.equals("R06")?GrantR24AndroidTest.schema(db,true,3200):
                view.equals("R07")?MoleculeR24AndroidTest.seed(db,true,2800):MechanismR24AndroidTest.seed(db);
        try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            if(view.equals("R06")){
                GrantPairR24AndroidTest.study(db,d,PruneLinkR24AndroidTest.parent(),c);return;
            }
            if(view.equals("R07")){MoleculeR24AndroidTest.publish(db,c);return;}
            long revision=ResearchInputPinR30R1.revision(db,d.datasetHash);
            List<PolicySpecR27> parents=MechanismR24AndroidTest.pair;
            Map<String,Object> frame;
            if(view.equals("R10")){
                for(int i=0;i<2;i++){
                    PolicySpecR27 p=parents.get(i);
                    PolicySpecR27 child=p.withAst(PolicyAstR27.op("add",p.ast,PolicyAstR27.leaf("crosscond",i+3)),
                            IdeaFamilyR27.meta("I09","M_GROW",2,i,"test alternative",p.policyHash()));
                    MoleculeR24AndroidTest.record(db,d,child);
                    db.execSQL("INSERT INTO r27_lineage VALUES(?,?,?,?,?,?,?,?)",new Object[]{child.policyHash(),
                            p.policyHash(),"MUTATION","M_GROW",2,i+1,"R27",""});
                }
                frame=ResearchObservatoryR30R1.stored(view,c,db,null);
            }else frame=ResearchObservatoryR30R1.compute(view,c,parents,revision);
            apply(db,ResearchObservatoryR30R1.product(view,spec.measure,c,revision,frame,17,System.currentTimeMillis()));
        }
    }
}
