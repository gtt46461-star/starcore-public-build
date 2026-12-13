package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.GraphCaptureR24.Product;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.GraphCaptureR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.LagBirthR24AndroidTest.single;

@RunWith(AndroidJUnit4.class)
public class GraphStudyR24AndroidTest {
    static IdeaFamilyR27.Context direction(EvalContextR27 ctx,ResearchContextR30R1 r,PolicySpecR27 parent){
        IdeaFamilyR27.Context i=new IdeaFamilyR27.Context();
        i.evaluation=ctx;i.research=r;i.generation=7;
        if(parent!=null){i.archive=Collections.singletonList(parent);i.champion=parent;}
        return i;
    }
    static String publish(SQLiteDatabase db,EvalContextR27 ctx,String view)throws Exception{
        long rev=ResearchInputPinR30R1.revision(db,ctx.data.datasetHash);
        Map<String,Object> report=ResearchObservatoryR30R1.compute(view,ctx,Collections.emptyList(),rev);
        apply(db,ResearchObservatoryR30R1.product(view,ResearchMeasureKindR31.fromViewId(view).name(),ctx,rev,report,19,System.currentTimeMillis()));
        return s(report,"runId");
    }
    static void variation(GraphCaptureR24 cap,String view)throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            ReplayDatasetR27 d="R07".equals(view)?MoleculeR24AndroidTest.seed(db,true,2800):
                    PinColdR24AndroidTest.create(db,3300,false,"R03".equals(view),false,
                            "R01".equals(view)||"R02".equals(view)?1:0);
            for(String sql:SchemaR27.DDL)db.execSQL(sql);
            FailureEditR24AndroidTest.ResearchEvolutionStoreFixture.schema(db);
            try(FeatureCacheR27 cache=new FeatureCacheR27(d);EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                String run="R07".equals(view)?s(MoleculeR24AndroidTest.publish(db,ctx),"runId"):publish(db,ctx,view);
                Product p=cap.published(db,view,run,ctx);
                ResearchContextR30R1 r=ResearchContextR30R1.read(db,ctx),ablation=r.withoutSourceRunR31(run);
                if("R04".equals(view)){
                    int ignored=0,other=0;
                    for(int seed=0;seed<64;seed++){
                        StatsR27.SplitMix rng=new StatsR27.SplitMix(seed);
                        int[] pair=r.intersectionHintR335(rng,1,8,32);
                        if(pair==null){ignored++;assertEquals(seed,rng.state);}
                        else{other++;assertFalse(pair[0]==8&&pair[1]==32);}
                    }
                    assertTrue(ignored>0&&other>0);
                }
                IdeaFamilyR27[] families="R03".equals(view)?new IdeaFamilyR27[]{new IdeaI04CrossPositionR27()}:
                    "R04".equals(view)?new IdeaFamilyR27[]{new SetIntersectionPolicyR30()}:
                    "R07".equals(view)?new IdeaFamilyR27[]{new IdeaI09SymbolicFormulaR27()}:StructureGeneratorRegistryR30.ALL;
                for(IdeaFamilyR27 f:families)for(int seed=0;seed<512;seed++){
                    PolicySpecR27 a=ablation.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,ablation,null));
                    PolicySpecR27 b=r.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,r,null));
                    if(a==null||b==null||a.policyHash().equals(b.policyHash())||!ResearchContextR30R1.references(b).contains(run))continue;
                    assertFalse(ResearchContextR30R1.references(a).contains(run));
                    Product.Change change=p.start("ResearchContextR30R1#proposeFamilyR31","CANDIDATE",f.id()+"/"+seed,
                            obj("programHash",a.policyHash()),a.fullJson());
                    PolicySpecR27 after=r.proposeFamilyR31(f,new StatsR27.SplitMix(seed),direction(ctx,r,null));
                    assertEquals(b.policyHash(),after.policyHash());
                    assertTrue(ResearchContextR30R1.references(after).contains(run));
                    change.finish(obj("programHash",after.policyHash()),after.fullJson(),null,null);
                    p.reject();return;
                }
                fail(view+" no effective change in seeded population");
            }
        }
    }
    @Test public void originalEventsAndGatesForEachView()throws Exception{
        try(GraphCaptureR24 cap=new GraphCaptureR24()){
            for(String view:Arrays.asList("R01","R02","R03","R04","R07"))variation(cap,view);
            for(String view:Arrays.asList("R11","R14","R18"))try(SQLiteDatabase db=SQLiteDatabase.create(null)){
                if(view.equals("R11"))ConfirmationReadR24AndroidTest.evaluate(db);
                else if(view.equals("R14"))NeuralReadR24AndroidTest.setUp(db);
                else ExactGraphR24AndroidTest.setup(db,3);
                db.execSQL("PRAGMA query_only=ON");
                cap.observe(db,view);
            }
        }
    }
}
