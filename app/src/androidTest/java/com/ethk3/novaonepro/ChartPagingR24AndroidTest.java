package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import static com.ethk3.novaonepro.strategyv2.ChartPublicationFixtureR24.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ChartPagingR24AndroidTest {
    private static final String F="p06_idea_survival",T="p10_train_holdout_loss",G="p05_lineage";
    private static final String C="p08_bss",R="p09_rolling200";
    private static String label(int n){return String.format(Locale.ROOT,"%064x",n);}
    private static String checkAll(SQLiteDatabase db,String id,int total){
        Map<String,Object> info=new LinkedHashMap<>();
        String anchor=null;
        Set<String> found=new HashSet<>();
        for(int i=0;;i++){
            Panel p=ChartsRepositoryR27.cached(db,null,id,info,i,anchor);
            assertTrue(id+" "+p.note,p.canDraw());
            anchor=(String)info.get("payloadSha256");
            for(Point point:p.points)assertTrue(point.label,found.add(point.label));
            assertTrue(p.points.size()<=120);
            assertEquals(total,((Number)info.get("pointCount")).intValue());
            if(i+1==((Number)info.get("pageCount")).intValue())break;
            assertTrue(i<total);
        }
        assertEquals(total,found.size());
        for(int k=1;k<=total;k++)assertTrue(found.contains((T.equals(id)?"E":"idea-")+k));
        return anchor;
    }
    @Test public void everyFamilyEpochAndLineageEdgeIsAddressable(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            String previous=null;int old=0;
            for(int n:new int[]{119,120,121,500,501}){
                db.beginTransaction();
                try{
                    for(int i=old+1;i<=n;i++){
                        db.execSQL("INSERT INTO r27_policy VALUES(NULL,?,'ACTIVE',NULL,NULL)",new Object[]{"idea-"+i});
                        db.execSQL("INSERT INTO r27_atomnet_epoch VALUES('train',?,'H_TRAIN',0.25,1)",new Object[]{i});
                    }
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                build(db,F);build(db,T);
                if(previous!=null)assertFalse(ChartsRepositoryR27.cached(db,null,F,new LinkedHashMap<>(),0,previous).canDraw());
                previous=checkAll(db,F,n);
                checkAll(db,T,n);
                old=n;
            }
            db.execSQL("DELETE FROM r27_chart_cache WHERE panel_id=? AND key='r24-page-1'",new Object[]{F});
            assertFalse(ChartsRepositoryR27.cached(db,null,F).canDraw());
            assertTrue(ChartsRepositoryR27.cached(db,null,T).canDraw());
            build(db,F);
            db.execSQL("UPDATE r27_chart_cache SET payload_json='{}' WHERE panel_id=? AND key='r24-page-1'",new Object[]{F});
            assertFalse(ChartsRepositoryR27.cached(db,null,F).canDraw());
            for(int i=0;i<60;i++)db.execSQL("INSERT INTO r27_lineage VALUES(?,?,'source','fixture',0,?)",
                    new Object[]{label(2*i+1),label(2*i),i});
            build(db,G);
            Set<String> all=new HashSet<>();Map<String,Object> info=new LinkedHashMap<>();
            for(int i=0;;i++){
                Panel p=ChartsRepositoryR27.cached(db,null,G,info,i,(String)info.get("payloadSha256"));
                assertTrue(p.note,p.canDraw());assertEquals(p.edges.size(),p.drawableEdges);
                assertTrue(p.drawableNodes<=64);
                for(Edge e:p.edges){
                    assertEquals(64,e.from.length());assertTrue(all.add(e.from));assertTrue(all.add(e.to));
                }
                if(i+1==((Number)info.get("pageCount")).intValue())break;
            }
            assertEquals(120,all.size());for(int i=0;i<120;i++)assertTrue(all.contains(label(i)));
            db.execSQL("UPDATE r27_lineage SET parent_hash=?",new Object[]{label(0)});
            build(db,G);all.clear();info.clear();int edges=0;
            for(int i=0;;i++){
                Panel p=ChartsRepositoryR27.cached(db,null,G,info,i,(String)info.get("payloadSha256"));
                assertTrue(p.note,p.canDraw());assertEquals(p.edges.size(),p.drawableEdges);
                edges+=p.edges.size();for(Edge e:p.edges){all.add(e.from);all.add(e.to);}
                if(i+1==((Number)info.get("pageCount")).intValue())break;
            }
            assertEquals(60,edges);assertEquals(61,all.size());
            System.out.println("R24_ARCHIVE_PAGES categories=119,120,121,500,501 lost=0 duplicate=0 distinct=120 shared=61 interrupted=2");
        }
    }

    @Test public void observedBrierEndpointsAndModelIsolation(){
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            fixture(db);
            db.execSQL("INSERT INTO r27_brier_pair VALUES('202601010300','FUTURE','OTHER',0.3,0.3,1,0,1)");
            db.execSQL("INSERT INTO r27_brier_pair VALUES('202601010400','REPLAY','ATOMNET',0.3,0.3,1,0,1)");
            db.execSQL("INSERT INTO r27_brier_pair VALUES('202601010500','FUTURE','ATOMNET',0.3,0.3,2,0,1)");
            int previous=0;
            for(int n:new int[]{199,200,319,320,398,399,419}){
                double[] prob=new double[n];int[] target=new int[n];Arrays.fill(prob,0.3);
                db.beginTransaction();
                try{
                    for(int i=1;i<=n;i++){
                        int hit=i%3==0?1:0;target[i-1]=hit;
                        if(i<=previous)continue;
                        double v=i==419?1:0.3;prob[i-1]=v;
                        db.execSQL("INSERT INTO r27_brier_pair VALUES(?,'FUTURE','ATOMNET',?,0.3,?,?,1)",
                                new Object[]{String.format(Locale.ROOT,"20260101%04d",i),v,hit,(.3-hit)*(.3-hit)-(v-hit)*(v-hit)});
                    }
                    db.setTransactionSuccessful();
                }finally{db.endTransaction();}
                for(String id:new String[]{C,R}){
                    build(db,id);
                    Map<String,Object> info=new LinkedHashMap<>();
                    Panel p=ChartsRepositoryR27.cached(db,null,id,info);
                    assertEquals(p.note,n>=200,p.canDraw());
                    if(n<200)continue;
                    assertEquals(n,((Number)info.get("rawValid")).intValue());
                    assertEquals(1,((Number)info.get("rawRejected")).intValue());
                    assertEquals(Math.min(120,n-199),p.points.size());
                    assertEquals("#200",p.points.get(0).label);
                    Point last=p.points.get(p.points.size()-1);
                    assertEquals("#"+n,last.label);
                    if(C.equals(id)){
                        BrierSkillR27.Point expected=BrierSkillR27.cumulative(prob,target).get(n-200);
                        assertEquals(expected.bss,last.value,0);assertEquals(expected.low,last.lower,0);
                        assertEquals(expected.high,last.upper,0);
                    }else{
                        double[] expected=BrierSkillR27.rolling(prob,target,1,27).get(n-200);
                        assertEquals(expected[1],last.value,0);assertEquals(expected[2],last.lower,0);
                        assertEquals(expected[3],last.upper,0);
                    }
                }
                previous=n;
            }
        }
    }
}
