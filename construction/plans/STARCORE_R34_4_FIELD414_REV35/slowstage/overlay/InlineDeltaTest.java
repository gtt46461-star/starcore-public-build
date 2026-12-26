package com.ethk3.novaonepro.research.slowstage.overlay;
import static com.ethk3.novaonepro.research.slowstage.overlay.InlineDelta.*;
import java.util.Arrays;
public final class InlineDeltaTest {
    static final long P=1800000000000L;
    static final byte[] SEED={7,8};
    static final int[] Y={2,1,3,4,5,6,7,8,9,10};
    static final String D=digest(SEED), S=digest(new byte[]{9,4});
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError("check "+checks);checks++;}
    static final Projector op=new Projector(){
        public byte[] apply(byte[] a,int[] y){a[0]+=y[0];y[0]=0;return a;}
    };
    static Result test(final int defect){
        Published m=new Published("X","v1",defect==1?P+4000:P-1000,defect==2?P+4000:P+10000,
                defect==3?P:P-60000,defect==4?new byte[]{8}:SEED);
        Row f=new Row("X","v1",D,S,P,P+2000,P+3999,Y);
        Row r=new Row(defect==5?"Y":"X",defect==6?"v2":"v1",defect==7?S:D,defect==8?D:S,
                defect==9?P-60000:P,defect==10?P+2001:P+2000,defect==11?P+4000:P+3999,
                defect==12?new int[10]:Y);
        Row[] q=defect==13?new Row[0]:defect==14?new Row[]{r,r}:new Row[]{r};
        Clock c=new Clock(){int n;public long now(){return P+(n++==0?(defect==15?3999:4000):(defect==16?5001:defect==17?3999:5000));}};
        Projector failing=new Projector(){public byte[] apply(byte[] a,int[] y){a[0]=0;throw new IllegalStateException();}};
        Result x=project("X",P+60000,defect==18?P+4000:P+2000,defect==19?23:24,
                defect!=20,m,f,q,defect!=21,c,defect==22?failing:op);
        ok(Arrays.equals(m.copy(),new byte[]{7,8}) || defect==4);
        ok(x.shadowOnly&&Y[0]==2);
        return x;
    }
    public static void main(String[] args){
        Result r=test(0);
        ok(r.reason.equals("TEMPORARY_ONLY")&&r.inferenceCopy()[0]==9&&r.originalPublication==P-1000);
        r.inferenceCopy()[0]=11;ok(r.inferenceCopy()[0]==9);
        for(int i=1;i<=22;i++){Result z=test(i);ok(z.inferenceCopy()==null&&z.originalPublication==-1);}
        // Rebuild after restart from exactly the same parent and frozen frame.
        ok(Arrays.equals(test(0).inferenceCopy(),r.inferenceCopy()));
        // An independent background commit advances the real sample cursor once.
        byte[] live=SEED.clone();boolean consumed=false;int updates=0;
        for(int i=0;i<2;i++)if(!consumed){live=op.apply(live,Y.clone());consumed=true;updates++;}
        ok(updates==1&&Arrays.equals(live,r.inferenceCopy())&&SEED[0]==7);
        ok(test(3).reason.equals("GAP")&&test(13).reason.equals("QUEUE"));
        System.out.println("InlineDelta | "+checks+" checks | TEMPORARY_ONLY | OK");
    }
}
