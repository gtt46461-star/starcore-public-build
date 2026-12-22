package com.ethk3.novaonepro;

import java.util.Locale;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.FormulaWindowR24.Domain.*;

public final class FormulaStabilityR24Test {
    private static String key(int n){return String.format(Locale.ROOT,"%012d",n);}
    private static FormulaWindowR24 page(int low,int high,int wins){
        var w=new FormulaWindowR24(REAL,"asset");
        for(int i=low;i<=high;i++){
            boolean ok=i-low<wins;
            w.settle(key(i),ok,ok?6.9:-3.0,"valid");
        }
        return w;
    }
    @Test public void concatenatesNewestFirstPagesButComputesRunsAndDrawdownForward(){
        var d=new FormulaStabilityR24(REAL,"asset");
        d.accept(page(61,120,0));d.accept(page(1,60,30));
        var a=d.all();assertEquals(120,a.span);assertEquals(120,a.acts);
        assertEquals(30,a.hits);assertEquals(-6300,a.net);
        assertEquals(90,a.longest);assertEquals(27000,a.drawdown);
        assertEquals(key(1),a.first);assertEquals(key(120),a.last);
        assertEquals(72,d.recent(72).longest);assertNull(d.earlier(72));
        assertTrue(d.contrast(72).contains("无法比较"));
        assertEquals(key(73),d.earlier(24).first);
        assertEquals(key(96),d.earlier(24).last);
        assertEquals(key(97),d.recent(24).first);
        assertTrue(d.contrast(24).contains("个百分点"));
        assertEquals(24,d.preferred());
    }
    @Test public void denominatorAndPriceAreVerifiedAcrossEveryBoundary(){
        var d=new FormulaStabilityR24(REAL,"asset");
        var w=new FormulaWindowR24(REAL,"asset");
        for(int i=0;i<20;i++)w.settle(key(i),i<7,i<7?6.9:-3.0,"bound");
        w.waitFor(key(20));w.abstain(key(21));w.reject(key(22));
        w.settle(key(23),true,9.9,"gross amount is not a net");
        d.accept(w);
        var b=d.recent(24);
        assertEquals(24,b.span);assertEquals(7,b.hits);assertEquals(20,b.acts);
        assertEquals(35,b.band());assertEquals(1,b.pass);assertEquals(1,b.waiting);
        assertEquals(2,b.invalid);assertEquals(930,b.net);
        assertTrue(d.contrast(24).contains("7/20"));
        for(int n:new int[]{0,6,7,8,10,20}){
            var q=new FormulaStabilityR24(REAL,"asset");q.accept(page(1,20,n));
            int expected=n>=10?50:n>=8?40:n>=7?35:0;
            assertEquals(expected,q.all().band());
        }
    }
    @Test public void independentWindowsNoCrossRoleOrOverlapAndNoInventedZeros(){
        var d=new FormulaStabilityR24(OBSERVE,"asset");
        for(int k=23;k>=0;k--){
            var w=new FormulaWindowR24(OBSERVE,"asset");
            for(int j=k*60;j<(k+1)*60;j++){
                if(k<12)w.abstain(key(j));else w.settle(key(j),j%3==1,null,"observed");
            }
            d.accept(w);
        }
        assertTrue(d.full());assertEquals(720,d.preferred());
        assertEquals(240,d.recent(720).hits);assertEquals(720,d.recent(720).acts);
        assertEquals(0,d.earlier(720).acts);assertEquals(-1,d.earlier(720).band());
        assertFalse(d.contrast(720).contains("个百分点"));
        assertTrue(d.contrast(720).contains("不比较命中率"));
        String actions=d.rateEnvelope();
        assertTrue(actions.contains("每段 125 次")&&actions.contains("每段 250 次"));
        assertFalse(actions.contains("每段 500 次"));
        assertTrue(d.contrast(250).contains("个百分点"));
        assertEquals(actions,d.rateEnvelope());
        assertEquals(250,d.recent(250).acts);assertEquals(250,d.earlier(250).acts);
        assertThrows(IllegalArgumentException.class,()->d.accept(page(20,30,1)));
        var other=new FormulaStabilityR24(REAL,"asset");
        other.accept(page(61,120,23));
        assertThrows(IllegalArgumentException.class,()->other.accept(page(2,61,30)));
        var wrong=new FormulaStabilityR24(REAL,"different");
        assertThrows(IllegalArgumentException.class,()->wrong.accept(page(1,30,3)));
        assertThrows(IllegalArgumentException.class,()->other.accept(new FormulaWindowR24(OBSERVE,"asset")));
        assertThrows(IllegalArgumentException.class,()->other.earlier(721));
    }
    @Test public void calendarProfilePreservesOddBoundariesAndDoesNotClassifyNoExposure(){
        var d=new FormulaStabilityR24(REAL,"asset");
        d.accept(page(4,7,1));d.accept(page(1,3,2));
        String p=d.calendarProfile();
        assertTrue(p,p.contains("前 3 条    2/3")&&p.contains("后 4 条    1/4"));
        assertTrue(p,p.contains("相差 41.67 个百分点")&&p.contains("超出 3 点"));
        assertFalse(p.contains("历史筛选"));
        var no=new FormulaStabilityR24(OBSERVE,"asset");
        var w=new FormulaWindowR24(OBSERVE,"asset");
        w.waitFor(key(1));w.abstain(key(2));w.reject(key(3));
        no.accept(w);
        String msg=no.calendarProfile();
        assertFalse(msg.contains("相差"));assertTrue(msg.contains("没有已结样本"));
    }
    @Test public void crossChecksActualPerPageTotalsAndRejectsSummaries(){
        var real=new FormulaStabilityR24(REAL,"asset");
        var w=page(101,160,23);w.cents++;
        assertThrows(IllegalArgumentException.class,()->real.accept(w));
        var d=new FormulaStabilityR24(SELECT,"asset");
        var summary=new FormulaWindowR24(SELECT,"asset");
        assertThrows(IllegalArgumentException.class,()->summary.history("set",45,9,21,8,6));
        summary.history("set",45,21,8,9,6);
        assertThrows(IllegalArgumentException.class,()->d.accept(summary));
    }
}
