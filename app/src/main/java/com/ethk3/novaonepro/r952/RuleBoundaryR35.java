package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.RuleBoundaryLedgerR35;
import static com.ethk3.novaonepro.r952.RuleDirectorR24.hash;
import static com.ethk3.novaonepro.r952.RuleGrammarR24.scalar;
import static com.ethk3.novaonepro.r952.RuleStreamR24.require;

/** Independent of birth, training, and statistical credit. Compare the
 * executable CP4 masks and values before the IMPORT transaction. */
final class RuleBoundaryR35 {
    static final String ABI="R35.CP4.edge.e-9.ulp.relative-11.v1";
    static final String REVIEW="BOUNDARY_STABILITY_REVIEW";
    private static final double E=1e-9;
    private static final double[] PIVOT={-1e150,-1,-.125,-0d,0,.125,1,1e150};
    private static final double[] EDGE={Math.nextAfter(-E,Double.NEGATIVE_INFINITY),-E,Math.nextUp(-E),-Double.MIN_VALUE,0,
            Double.MIN_VALUE,Math.nextAfter(E,Double.NEGATIVE_INFINITY),E,Math.nextUp(E)};
    private static final double LIMIT=1e-11;
    private static final class Trace {
        final StringBuilder masks=new StringBuilder(ABI),numbers=new StringBuilder(ABI);
        final RuleProgramR24 program;
        Trace(RuleProgramR24 program){this.program=program;}
        double take(double a,boolean av,double b,boolean bv){
            var value=program.evaluate(scalar(a,av),scalar(b,bv));
            boolean used=value.present[0];
            masks.append(used?'1':'0');numbers.append('|');
            if(!used){numbers.append('?');return Double.NaN;}
            double x=value.x[0];
            require(Double.isFinite(x),"R35_BOUNDARY_NONFINITE");
            numbers.append(Double.toHexString(x==0?0:x));return x;
        }
    }
    final String prior,mask,values,priorMask,priorValues;
    private int points,maskDiff,valueDiff;
    private double maxDiff;
    private String first="";
    RuleBoundaryR35(RuleProgramR24 program,RuleProgramR24 reference){
        Trace x=new Trace(program),y=reference==null?null:new Trace(reference);
        prior=reference==null?"":reference.id;
        for(double a:PIVOT){
            for(double b:EDGE){take(x,y,a,true,b,true);take(x,y,b,true,a,true);}
            take(x,y,a,true,a,true);take(x,y,a,true,Math.nextUp(a),true);
            take(x,y,a,true,Math.nextAfter(a,Double.NEGATIVE_INFINITY),true);
            take(x,y,a,false,E,true);take(x,y,a,true,-E,false);take(x,y,a,false,-E,false);
        }
        take(x,y,Double.MAX_VALUE,true,-Double.MAX_VALUE,true);
        take(x,y,Double.MAX_VALUE,true,Double.MAX_VALUE,true);
        mask=hash(x.masks.toString());values=hash(x.numbers.toString());
        priorMask=y==null?"":hash(y.masks.toString());priorValues=y==null?"":hash(y.numbers.toString());
    }
    static RuleBoundaryR35 prepare(SQLiteDatabase db,RuleProgramR24 p,String witness){
        require(!db.inTransaction(),"R35_BOUNDARY_UNDER_LOCK");
        RuleProgramR24 reference=null;
        try(Cursor c=db.rawQuery("SELECT rule,program FROM "+RuleSearchR24.PROGRAM+" WHERE witness=?",
                new String[]{witness})){
            if(c.moveToFirst()){
                reference=new RuleProgramR24(c.getString(1));
                require(reference.id.equals(c.getString(0))&&RuleGrammarR24.witness(reference).equals(witness)
                    &&!c.moveToNext(),"R35_BOUNDARY_PRIOR");
            }
        }
        return new RuleBoundaryR35(p,reference);
    }
    private void take(Trace x,Trace y,double l,boolean lv,double r,boolean rv){
        points++;
        double a=x.take(l,lv,r,rv);
        if(y==null)return;
        double b=y.take(l,lv,r,rv);
        if(Double.isNaN(a)!=Double.isNaN(b))maskDiff++;
        else if(!Double.isNaN(a)){
            double scale=Math.max(1,Math.max(Math.abs(a),Math.abs(b)));
            double error=Math.abs(a/scale-b/scale);
            maxDiff=Math.max(maxDiff,error);
            if(error>LIMIT)valueDiff++;
        }
        if(first.isEmpty()&&(maskDiff!=0||valueDiff!=0))
            first=points+"|"+(lv?Double.toHexString(l):"?")+"|"+(rv?Double.toHexString(r):"?")
                    +"|"+Double.toHexString(a)+"|"+Double.toHexString(b);
    }
    boolean changed(){return maskDiff!=0||valueDiff!=0;}
    void record(SQLiteDatabase db,RuleSearchR24.Proposal p,String result,long now){
        RuleBoundaryLedgerR35.require(db);
        var trial=p.trial;
        db.execSQL("INSERT INTO "+RuleBoundaryLedgerR35.TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            new Object[]{p.design.mechanism,p.variant,p.program.id,prior,ABI,points,mask,values,priorMask,priorValues,
                maskDiff,valueDiff,Double.toHexString(maxDiff),first,p.witness,trial==null?"":trial.meaning.structure,
                trial==null?"":trial.meaning.parameters,result,now});
    }
}
