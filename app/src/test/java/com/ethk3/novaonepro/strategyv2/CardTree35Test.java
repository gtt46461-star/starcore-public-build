package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.*;
import static com.ethk3.novaonepro.strategyv2.CardTreeR35.*;
import static com.ethk3.novaonepro.strategyv2.CardField35Test.*;

public final class CardTree35Test {
    @Test public void lexicographicCodesCoverEveryDistinctK3Once(){
        int n=0;
        for(int p=0;p<10;p++)for(int i=0;i<10;i++)for(int j=i+1;j<10;j++)for(int k=j+1;k<10;k++){
            int mask=(1<<i)|(1<<j)|(1<<k);
            assertEquals(++n,code(p,mask));
            assertEquals(p,site(n));assertEquals(mask,bits(n));
        }
        assertEquals(1200,n);
        invalid(()->site(0));invalid(()->code(-1,7));invalid(()->code(10,7));
        invalid(()->code(1,15));invalid(()->bits(1201));
        var tied=new double[100];Arrays.fill(tied,.1);var v=new Vote(tied);
        assertEquals(0,v.action);assertEquals(1,v.proposal);
    }
    static CardFieldR35 fit(ReplayDatasetR27 d,int start){
        var field=new CardFieldR35();
        for(int i=start;i<start+96;i++)field.train(at(d,i),d.draws[i]);
        return field;
    }
    static void train(ReplayDatasetR27 d,int start,CardTreeR35... heads){
        for(int i=start;i<start+48;i++){
            var x=new Input(at(d,i));
            for(var h:heads)h.update(x,d.draws[i]);
        }
        for(var h:heads)h.seal();
    }
    @Test public void removeAllParentPathsAndRetrainFromColdIncludingFusion(){
        var d=fixture();var f=fit(d,24);
        var a=new CardTreeR35(hash("a"),f,Law.H02,Node.PATH);
        var b=new CardTreeR35(hash("b"),f,Law.H25,Node.INTERACTION);
        train(d,120,a,b);
        String id=hash("c");
        var g=fit(d,168);
        var child=new CardTreeR35(id,g,Law.H28,Node.CHANGE,a,b);
        assertEquals(0,child.updates());assertEquals(2,child.depth);
        assertEquals("FUSE",child.operation());
        invalid(()->new CardTreeR35(id,g,Law.H28,Node.CHANGE,b,b));
        invalid(()->new CardTreeR35(id,f,Law.H28,Node.CHANGE,a,b));
        invalid(()->child.drop(2));
        var left=child.drop(1);var right=child.drop(0);
        var onlyA=new CardTreeR35(hash("single"),g,Law.H28,Node.CHANGE,a);
        var none=new CardTreeR35(hash("seed"),g,Law.H28,Node.CHANGE);
        var again=left.drop(0);
        train(d,264,child,left,right,onlyA,none,again);
        assertEquals(left.state(),onlyA.state());assertEquals(none.state(),again.state());
        assertNotEquals(left.state(),right.state());
        var clone=new CardTreeR35(id,g,Law.H28,Node.CHANGE,a,b);
        clone.load(child.coefficients(),child.state(),child.updates(),child.through());
        invalid(()->clone.update(new Input(at(d,312)),d.draws[312]));
        int changed=0;
        for(int i=312;i<492;i++){
            Input x=new Input(at(d,i));
            var vote=child.predict(x);
            assertEquals(vote.action,clone.predict(x).action);
            assertEquals(left.predict(x).proposal,onlyA.predict(x).proposal);
            assertEquals(again.predict(x).proposal,none.predict(x).proposal);
            if(vote.proposal!=left.predict(x).proposal&&vote.proposal!=right.predict(x).proposal)changed++;
        }
        System.out.println("SYNTHETIC_DROP both="+changed+" of=180");
        assertTrue(changed>0);
        assertEquals(48,child.updates());assertEquals(48,a.updates());assertEquals(48,b.updates());
    }
}
