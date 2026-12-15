package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.r952.OpportunityPlanR24.*;

public final class OpportunityPlanR24Test {
    static final String X=HashingSU1.text("A"),Y=HashingSU1.text("B"),H=HashingSU1.text("input");
    static String issue(int i){return String.format(Locale.ROOT,"20261001%04d",i);}
    static OpportunityPlanR24 plan(Role role,int start){
        return new OpportunityPlanR24("K",Arrays.asList(X,Y),role,issue(start),issue(start+119),3,"PK10",
                "C1","S1","V1",100,30);
    }
    static List<Cell> data(int start,boolean gaps){
        var rows=new ArrayList<Cell>();
        for(int i=0;i<N;i++)rows.add(new Cell(issue(start+i*(gaps?2:1)),H,i%2==0?0:3,7,i<18,31+i));
        return rows;
    }
    static Audit open(OpportunityPlanR24 plan,String member,int start){
        return plan.audit(member,member,plan.digest,plan.role,data(start,false),Collections.emptyList());
    }
    @Test public void declaredOneTwentyWithNineOfEighteenAndASwappedRoleNeverGrant(){
        var dev=plan(Role.TUNING,1);var confirm=plan(Role.CONFIRMATION,1);
        var d=open(dev,X,1);
        assertEquals(9,d.hits);assertEquals(18,d.selected);assertEquals(120,d.opportunities);
        assertFalse(d.canGrant);assertEquals("DEVELOPMENT_ONLY",d.reason);
        assertThrows(IllegalArgumentException.class,()->dev.audit(X,X,dev.digest,Role.CONFIRMATION,
                data(1,false),Collections.emptyList()));
        var reused=confirm.audit(X,X,confirm.digest,confirm.role,data(1,false),
                Arrays.asList(new Window(dev.end,dev.end,dev.role,d.identity)));
        assertEquals("EXPOSED_OPPORTUNITY",reused.reason);assertFalse(reused.independent);
        var first=open(confirm,X,1);
        assertEquals("ACTUAL_SUPPORT_TOO_SMALL",first.reason);assertFalse(first.canGrant);
        var copy=confirm.audit(X,X,confirm.digest,confirm.role,data(1,false),
                Collections.singletonList(new Window(confirm.begin,confirm.end,confirm.role,first.identity)));
        assertEquals(first.identity,copy.identity);assertEquals(first.reason,copy.reason);
        var changed=confirm.audit(Y,Y,confirm.digest,confirm.role,data(1,false),
                Collections.singletonList(new Window(confirm.begin,confirm.end,confirm.role,first.identity)));
        assertEquals("EXPOSED_OPPORTUNITY",changed.reason);
    }
    @Test public void disjointAlternatingOrIncompleteCalendarCannotBeCalledAPair(){
        var a=plan(Role.DEVELOPMENT,1);var b=plan(Role.DEVELOPMENT,121);
        var x=open(a,X,1);var y=open(a,Y,1);
        assertEquals(a.together(Arrays.asList(x,y)),a.together(Arrays.asList(y,x)));
        assertThrows(IllegalArgumentException.class,()->a.together(Arrays.asList(x,open(b,Y,121))));
        assertThrows(IllegalArgumentException.class,()->a.together(Arrays.asList(open(b,X,121),open(b,Y,121))));
        assertThrows(IllegalArgumentException.class,()->a.together(Arrays.asList(x,x)));
        assertThrows(IllegalArgumentException.class,()->a.audit(Y,Y,a.digest,a.role,data(1,true),Collections.emptyList()));
        var rows=data(1,false);rows.set(2,null);
        var missing=a.audit(Y,Y,a.digest,a.role,rows,Collections.emptyList());
        assertEquals(120,missing.opportunities);assertEquals(1,missing.missing);
        assertThrows(IllegalArgumentException.class,()->a.together(Arrays.asList(x,missing)));
        rows.set(2,new Cell(issue(3),H,4,7,true,31));
        assertThrows(IllegalArgumentException.class,()->a.together(Arrays.asList(x,
                a.audit(Y,Y,a.digest,a.role,rows,Collections.emptyList()))));
    }
    @Test public void sameTickIsLateAndEvenCleanSupportCannotOpenAnotherRoute(){
        var p=plan(Role.CONFIRMATION,1);var rows=data(1,false);
        for(int i=0;i<N;i++)rows.set(i,new Cell(issue(i+1),H,2,7,true,30+i));
        assertEquals("REGISTRATION_NOT_BEFORE_FREEZE",p.audit(X,X,p.digest,p.role,rows,Collections.emptyList()).reason);
        rows.set(0,new Cell(issue(1),H,2,7,true,31));
        var clean=p.audit(X,X,p.digest,p.role,rows,Collections.emptyList());
        assertFalse(clean.canGrant);assertFalse(clean.independent);assertEquals(120,clean.hits);
        assertThrows(IllegalArgumentException.class,()->p.together(Arrays.asList(clean,
                p.audit(Y,Y,p.digest,p.role,rows,Collections.emptyList()))));
    }
}
