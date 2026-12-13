package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.K3ActionSpaceEngine;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OnlineModelsSU2.Model;
import static com.ethk3.novaonepro.strategyv2.NeuralFamilyR26.Intervention;

/**
 * Single-member SELECT interventions. The conditional probability table,
 * the legal marginal table and the one chosen K3 are separate identities.
 * Does not calibrate, authorize an action, or modify any held learner.
 */
final class FamilyContrastR24 {
    private FamilyContrastR24(){}
    static final String ABI="R26_SELECT_SAME_STATE_1";
    static String family(String kind){
        if("MATCHING".equals(kind))return "F17";
        return kind.matches("R26F(0[1-9]|1[0-9]|2[0-4])")?kind.substring(3):"";
    }
    static byte[] bytes(Model model)throws IOException{
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(DataOutputStream o=new DataOutputStream(b)){model.write(o);}
        if(b.size()>1<<20)throw new IOException("R24_MEMBER_STATE_BOUND");
        return b.toByteArray();
    }
    static String digest(byte[] data){return PolicyIdentityR26.sha256(Base64.getEncoder().encodeToString(data));}
    static float[][] floats(double[][] result){
        float[][] p=new float[10][10];
        for(int i=0;i<10;i++)for(int n=0;n<10;n++)p[i][n]=(float)result[i][n];
        return p;
    }
    static SetReadoutR26.Action top(float[][] p){
        double[] mass=new double[10];int[][] top=new int[10][3];
        int pos=ModelLiveSU2.rankK3R24(p,mass,top,new Integer[10]);
        int[] a=top[pos];Arrays.sort(a);
        return new SetReadoutR26.Action(pos,a[0],a[1],a[2],mass[pos],mass[pos]);
    }
    static final class Prediction {
        final String input,marginals,raw;
        final SetReadoutR26.Action action;
        final int ordinal;
        final float[][] p;
        final float[] auxiliary;
        final long nanos;
        Prediction(Model model,float[][] table,float[] auxiliary,boolean useUtility,long started)throws IOException{
            p=LegalReadoutR26.project(table);
            this.auxiliary=auxiliary;
            ByteArrayOutputStream before=new ByteArrayOutputStream(),after=new ByteArrayOutputStream();
            try(DataOutputStream b=new DataOutputStream(before);DataOutputStream a=new DataOutputStream(after)){
                for(int i=0;i<10;i++){
                    double row=0,column=0;
                    for(int n=0;n<10;n++){
                        row+=p[i][n];column+=p[n][i];b.writeFloat(table[i][n]);a.writeFloat(p[i][n]);
                    }
                    if(!(Math.abs(row-1)<1e-5&&Math.abs(column-1)<1e-5))throw new IOException("R24_MARGINAL");
                }
            }
            action=model instanceof SetFamilyR26?((SetFamilyR26)model).chooseR24(p,useUtility):top(p);
            ordinal=K3ActionSpaceEngine.globalOrdinal(action.position+1,action.a+1,action.b+1,action.c+1);
            if(ordinal<0||ordinal>=1200)throw new IOException("R24_K3_ORDINAL");
            nanos=System.nanoTime()-started;
            input=digest(before.toByteArray());marginals=digest(after.toByteArray());
            raw=Base64.getEncoder().encodeToString(after.toByteArray());
        }
        double loss(int[] target){
            OnlineModelsSU2.requireDraw(target);double log=0;
            for(int i=0;i<10;i++)log-=StrictMath.log(Math.max(1e-12,p[i][target[i]-1]));
            return log/10;
        }
        boolean hit(int[] draw){
            OnlineModelsSU2.requireDraw(draw);int d=draw[action.position]-1;
            return d==action.a||d==action.b||d==action.c;
        }
    }
    static String[] controls(String family,Model model){
        switch(family){
            case "F01":return list("OWN_LAGS_ONLY");
            case "F02":return list("UNARY_ONLY");
            case "F03":return list("WITHOUT_TRIPLES");
            case "F04":return list("WITHOUT_SHORT_LAYER","WITHOUT_LONG_LAYER");
            case "F05":return list("UNIFORM_ATTENTION","DELAY_ATTENTION");
            case "F06":return list("FIXED_SELECTION","RESET_MEMORY");
            case "F07":return list("SELF_EDGES","WITHOUT_GRU_GATES");
            case "F08":return list("UNIFORM_TRANSITION");
            case "F09":return list("POOLED_DURATION_HAZARD");
            case "F10":return list("HAZARD_PRIOR_ONLY");
            case "F11":return list("FIXED_DISTANCE");
            case "F12":return list("PARENT_SUFFIX");
            case "F13":case "F14":{
                SymbolicFamilyR26 f=(SymbolicFamilyR26)model;
                if(f.usesMacroR24())return list("BYPASS_MACRO");
                String[] leaves=new String[f.leavesR24()];
                for(int i=0;i<leaves.length;i++)leaves[i]="REMOVE_LEAF_"+i;
                return leaves;
            }
            case "F15":return list("MASS_ONLY");
            case "F16":return list("LEFT_ONLY","RIGHT_ONLY","EQUAL_ROUTE");
            case "F17":return list("REMOVE_LAG");
            case "F18":return list("WITHOUT_PREFIX_COEFFICIENTS");
            case "F19":{
                if(model instanceof FamilyF19KernelR26)return list("V1_WITHOUT_POSITION");
                FamilyF19TensorR26 t=(FamilyF19TensorR26)model;
                if(t.usesStateR24())return list("WITHOUT_POSITION","WITHOUT_STATE");
                return t.usesPositionR24()?list("WITHOUT_POSITION"):list();
            }
            case "F20":return model instanceof FamilyF20KernelR26?list("NONE","MISMATCH","EXPIRED"):list();
            case "F21":return list("ROTATE_SOURCE");
            case "F22":return ((ResidualFamilyR26)model).frozenR24()?list("PARENT_ONLY","ZERO_RESIDUAL"):list();
            case "F24":return list("SINGLE_F01","SINGLE_F09","SINGLE_F11","EQUAL_PORTFOLIO");
            default:return list();
        }
    }
    private static String[] list(String... names){return names;}
    private static float[][] hazardPrior(OnlineModelsSU2.Bocpd m){
        // In this ABI the hazard itself is fixed. Replace the posterior over
        // run lengths with the truncated geometric prior, keeping sufficient statistics.
        float[][] out=new float[10][10];
        for(int p=0;p<10;p++){
            double[] value=new double[10];double tail=1;
            for(int i=0;i<m.R;i++){
                double mass=i+1==m.R?tail:tail*m.hazard;tail-=mass;
                int base=(p*m.R+i)*10;double n=10*m.alpha;
                for(int j=0;j<10;j++)n+=m.C[base+j];
                for(int j=0;j<10;j++)value[j]+=mass*(m.C[base+j]+m.alpha)/n;
            }
            for(int j=0;j<10;j++)out[p][j]=(float)value[j];
        }
        return out;
    }
    static Prediction read(String family,Model model,String arm)throws IOException{
        if(!"FULL".equals(arm)&&!Arrays.asList(controls(family,model)).contains(arm))
            throw new IllegalArgumentException("R24_INTERVENTION_NOT_APPLICABLE");
        long start=System.nanoTime();
        float[] info=new float[model.stateWidth()];float[][] p;
        if("FULL".equals(arm)||family.equals("F15")){
            p=new float[10][10];model.predict(p,info);
        }else switch(family){
            case "F01":p=floats(((FamilyF01KernelR26)model).contrastR24());break;
            case "F02":p=floats(((FamilyF02KernelR26)model).contrastR24());break;
            case "F03":case "F04":case "F05":case "F06":case "F07":
                p=floats(((NeuralFamilyR26)model).contrastR24(Intervention.valueOf(arm)));break;
            case "F08":p=floats(((FamilyF08KernelR26)model).contrastR24());break;
            case "F09":p=floats(((FamilyF09KernelR26)model).contrastR24());break;
            case "F10":p=hazardPrior((OnlineModelsSU2.Bocpd)model);break;
            case "F11":p=floats(((FamilyF11KernelR26)model).contrastR24());break;
            case "F12":p=floats(((FamilyF12KernelR26)model).contrastR24());break;
            case "F13":case "F14":p=floats(((SymbolicFamilyR26)model).contrastR24(
                    arm.equals("BYPASS_MACRO")?-1:Integer.parseInt(arm.substring("REMOVE_LEAF_".length()))));break;
            case "F16":p=((SetFamilyR26)model).contrastR24(arm.equals("LEFT_ONLY")?1:arm.equals("RIGHT_ONLY")?0:.5);break;
            case "F17":p=floats(((PermutationModelR26)model).contrastR24());break;
            case "F18":p=((FamilyF18KernelR26)model).contrastR24();break;
            case "F19":p=model instanceof FamilyF19KernelR26?
                    floats(((FamilyF19KernelR26)model).contrastR24()):
                    floats(((FamilyF19TensorR26)model).contrastR24(arm.equals("WITHOUT_POSITION")));break;
            case "F20":p=new float[10][10];
                ((FamilyF20KernelR26)model).contrastR24(p,info,FamilyF20KernelR26.Retrieval.valueOf(arm));break;
            case "F21":p=((FamilyF21KernelR26)model).contrastR24();break;
            case "F22":p=floats(((ResidualFamilyR26)model).contrastR24(arm.equals("PARENT_ONLY")));break;
            case "F24":p=((PortfolioFamilyR26)model).contrastR24(arm.equals("SINGLE_F01")?0:
                    arm.equals("SINGLE_F09")?1:arm.equals("SINGLE_F11")?2:-1);break;
            default:throw new IllegalArgumentException("R24_MISSING_FAMILY");
        }
        return new Prediction(model,p,info,!arm.equals("MASS_ONLY"),start);
    }
    static String extra(Model model){
        if(model instanceof PortfolioFamilyR26)return Arrays.toString(((PortfolioFamilyR26)model).routeR24());
        if(model instanceof ResidualFamilyR26)return ((ResidualFamilyR26)model).parentR24();
        if(model instanceof FamilyF21KernelR26)return Double.toString(((FamilyF21KernelR26)model).supportR24());
        if(model instanceof SetFamilyR26)return Double.toString(((SetFamilyR26)model).routeR24());
        return "";
    }
    static final class Pair {
        final String family,arm,state,extra;
        final Prediction full,control;
        Pair(Model model,String family,String arm,byte[] original)throws IOException{
            this.family=family;this.arm=arm;
            if(!Arrays.equals(original,bytes(model)))throw new IOException("R24_MEMBER_RESTORE_DRIFT");
            state=digest(original);extra=extra(model);
            full=read(family,model,"FULL");
            control=read(family,model,arm);
            if(!Arrays.equals(original,bytes(model)))throw new IOException("R24_CHANGED_FROZEN_MEMBER");
        }
    }
    static Model restore(Model model,byte[] bytes)throws IOException{
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(bytes))){
            model.read(in);if(in.read()!=-1)throw new IOException("R24_MEMBER_TRAILING");
        }
        if(!Arrays.equals(bytes,bytes(model)))throw new IOException("R24_MEMBER_RESTORE_DRIFT");
        return model;
    }
}
