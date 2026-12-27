package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.strategyv2.*;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.ChartScopeR24AndroidTest.*;

public final class LegacySnapshot35Test {
    static void setup(SQLiteDatabase db)throws Exception{
        schema(db);
        db.execSQL("ALTER TABLE draws ADD COLUMN _id INTEGER");
        db.execSQL("ALTER TABLE draws ADD COLUMN open_time INTEGER");
        db.execSQL("ALTER TABLE draws ADD COLUMN first_seen_at INTEGER");
        ExplorationLaneR83.ensure(db);
        LegacyCache35Test.prepare(db);
        for(int i=2;i<=31;i++){
            long at=1795708800000L+60000L*i;
            db.execSQL("INSERT INTO draws VALUES(?,2,1,3,4,5,6,7,8,9,10,0,?,?,?)",new Object[]{issue(i),i,at,at+1});
            pair(db,i,"model",1,.5);
            db.execSQL("INSERT INTO "+ExplorationLaneR83.TABLE+
                    " VALUES(?,1,1,2,3,.5,.3,20,.3,'EXPLORE','TEST',9)",new Object[]{issue(i)});
        }
        LegacyCache35Test.commit(db);
    }
    static List<String> original(SQLiteDatabase db,boolean render)throws Exception{
        var page=new ChartsRepositoryR27.Page(db);
        var report=ChartReadbackR24.capture(db,null,true,null,null);
        assertEquals(47,report.size());
        var shown=new ArrayList<String>();var digests=new ArrayList<String>();
        for(String id:ChartsRepositoryR27.panelIdsR31()){
            var panel=page.read(id,new CancellationSignal());
            var row=(Map<?,?>)report.get(id);
            String digest=ChartVisitsR24.digest(panel);
            System.out.println("R35_LEGACY "+id+" status="+panel.status+" values="+panel.finitePointCount+" exact="
                    +row.get("verifiedSource")+" produced="+row.get("produced")+" digest="+digest);
            assertEquals(id,digest,row.get("displaySha256"));digests.add(digest);
            assertEquals(id,panel.status,row.get("status"));assertEquals(id,panel.canDraw(),row.get("canDraw"));
            assertEquals(id,panel.finitePointCount,row.get("finiteSamples"));
            assertNull(id,row.get("shown"));
            if(id.equals("status"))assertNull(row.get("produced"));
            else if(panel.canDraw()){
                assertEquals(id,true,row.get("verifiedSource"));assertEquals(id,true,row.get("produced"));
                if(render)OriginalChartR24AndroidTest.draw(panel);
                shown.add(id);
            }else{
                assertNotEquals(id,"READY",panel.status);
                assertTrue(id,!panel.note.isEmpty()||!panel.reasonCode.isEmpty());
            }
            for(String field:new String[]{"objectId","sourceIssue","payloadSha256","positionIssueR35","drawWindowSha256R35"})
                assertEquals(id+" "+field,page.observation.get(field),row.get(field));
        }
        assertEquals(29,digests.size());
        for(String id:List.of("r83_all_hit","r83_act_hit","r83_action_candles","r83_number_candles",
                "r83_number_line","r83_hot_cold","r83_omission_heat","p16_capability_coverage_r30"))
            assertTrue(id+" "+shown,shown.contains(id));
        return digests;
    }
    @Test public void originalWritersReadOnlyRestartAndCanvas()throws Exception{
        File path=File.createTempFile("legacy35-",".db",androidx.test.platform.app.InstrumentationRegistry
                .getInstrumentation().getTargetContext().getCacheDir());
        try{
            try(var db=SQLiteDatabase.openOrCreateDatabase(path,null)){setup(db);}
            byte[] before=Files.readAllBytes(path.toPath());
            List<String> first;
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){first=original(db,true);}
            try(var db=SQLiteDatabase.openDatabase(path.getPath(),null,SQLiteDatabase.OPEN_READONLY)){assertEquals(first,original(db,false));}
            assertArrayEquals(before,Files.readAllBytes(path.toPath()));
        }finally{SQLiteDatabase.deleteDatabase(path);}
    }
    @SuppressWarnings("unchecked") @Test public void sealedForeignOrSplitSnapshotIsNotCurrent()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            setup(db);
            String original;
            try(var c=db.rawQuery("SELECT payload_json FROM r27_chart_cache WHERE panel_id='r30-charts' AND key='snapshot'",null)){
                assertTrue(c.moveToFirst());original=c.getString(0);
            }
            assertTrue(new ChartsRepositoryR27.Page(db).read("p16_capability_coverage_r30",null).canDraw());
            for(int mode=0;mode<3;mode++){
                var packet=(Map<String,Object>)JsonR27.parse(original);
                var mark=(Map<String,Object>)packet.get("snapshotWatermark");
                if(mode==0)packet.put("objectId","other-view");
                if(mode==1)mark.put("latestIssue",issue(30));
                if(mode==2)mark.put("sourceCommit",StatsR27.sha256("other"));
                if(mode!=0)for(Object element:(List<?>)packet.get("panels"))
                    ((Map<String,Object>)element).put("snapshotWatermark",mark);
                long now=System.currentTimeMillis();
                ChartCacheR27.sealR31(packet,issue(31),now);
                db.execSQL("UPDATE r27_chart_cache SET payload_json=?,updated_at=? WHERE panel_id='r30-charts' AND key='snapshot'",
                        new Object[]{JsonR27.write(packet),now});
                var page=new ChartsRepositoryR27.Page(db);
                for(String id:List.of("status","p15_paired_improvement_r30","p16_capability_coverage_r30")){
                    var panel=page.read(id,null);
                    assertTrue(id+" mode="+mode+" "+panel.status,panel.status.startsWith("READ_ERROR"));
                    assertFalse(panel.canDraw());
                }
            }
        }
    }
}
