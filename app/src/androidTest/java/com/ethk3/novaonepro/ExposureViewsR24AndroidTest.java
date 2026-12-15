package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.ReportR27;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.*;
import static com.ethk3.novaonepro.ExposureReportR24AndroidTest.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class ExposureViewsR24AndroidTest {
    static Map<String,Object> metric(Map<String,Object> view){
        var data=new LinkedHashMap<String,Object>();data.put(FormalCalendarR24.KEY,view);
        var input=new ReportR27.R30Input(Collections.emptyMap(),Collections.emptyMap(),data,Collections.emptyList());
        assertEquals(44,input.metricResults.size());
        for(var row:input.metricResults)if("Q02".equals(row.get("metricId")))return row;
        throw new AssertionError("Q02");
    }
    @Test public void homeReportMetricAndFormulaStatisticsReadTheSameTenPeriods()throws Exception{
        try(var db=SQLiteDatabase.create(null)){
            var last=ten(db,true);
            var report=ExposureReportR24.read(db,END,null);
            Models.RuntimeStats home=new Models.RuntimeStats();
            ExposureLedgerR24.current(db,home,END);
            assertEquals(3,home.committedTrades());assertEquals(1,home.openTrades);
            assertEquals(2,home.betCount);assertEquals(1,home.hitCount);assertEquals(1,home.missCount);
            assertEquals(7,home.shadowObservationCount);assertEquals(10,home.frozenAll);
            assertEquals(.5,home.hitRate,0);assertEquals(.3,home.freq100,0);
            String first=ExposureLedgerR24.key(home);
            var reader=new FormulaAccountsR24(db,new CancellationSignal(),END);
            var chart=reader.load(FormulaWindowR24.Domain.REAL,-1,"",last.candidate,"");
            assertFalse(chart.historicalOnly);assertEquals(report.readerDigest,chart.exposure.readerDigest);
            var window=chart.items.get(0).window;
            assertEquals(2,window.acts);assertEquals(1,window.pending);assertEquals(1,window.hits);
            assertEquals(Math.round(100*home.pnl),window.cents);
            assertEquals(report.readerDigest,home.exposureR24.readerDigest);
            var metric=metric(report.formal);
            assertEquals(3L,metric.get("numerator"));assertEquals(10L,metric.get("denominator"));
            assertEquals(10L,metric.get("sampleCount"));assertEquals(.3d,metric.get("value"));
            assertEquals("FORMAL_DEPLOYMENT_ONLY",metric.get("role"));
            assertEquals("INSUFFICIENT",metric.get("qualityDecision"));
            assertEquals(report.readerDigest,metric.get("evidenceSha256"));
            assertTrue(UiFormatter.statsLine1(home).contains("真实出手 3"));
            assertTrue(UiFormatter.statsLine2(home).contains("50.0% (1/2)"));
            assertTrue(ExposureLedgerR24.window(report).contains("30.0% (3/10)"));
            ExposureLedgerR24.current(db,home,END+MIN);
            assertNotEquals(first,ExposureLedgerR24.key(home));
            assertEquals(3,home.committedTrades());
            report.formal.put("coverage",.9d);
            assertEquals("DATA_CONFLICT",metric(report.formal).get("status"));
            db.execSQL("DROP TABLE "+TradeHistoryR24AndroidTest.F);
            ExposureLedgerR24.current(db,home,END+2*MIN);
            assertFalse(home.ledgerRead);assertEquals(END+MIN,home.ledgerLastValidAt);
            assertTrue(UiFormatter.statsLine1(home).contains("上次有效读取"));
        }
    }
}
