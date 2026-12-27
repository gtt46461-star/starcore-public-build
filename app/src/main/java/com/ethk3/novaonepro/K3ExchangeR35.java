package com.ethk3.novaonepro;

import java.util.*;
import org.json.*;

/** Same frozen selector at one physical site. Ties use the smaller number
 * before looking at the draw. The observed label can never select a swap. */
final class K3ExchangeR35 {
    static final String KEY="k3AuditR35";
    private K3ExchangeR35(){}
    static int[] order(double[] score){
        if(score.length!=10)throw new IllegalArgumentException("R35_NUMBER_WIDTH");
        int[] order=new int[10];
        for(int i=0;i<10;i++){
            if(!Double.isFinite(score[i])||score[i]<0||score[i]>1)throw new IllegalArgumentException("R35_NUMBER_VALUE");
            int j=i;
            while(j>0&&score[order[j-1]-1]<score[i]){order[j]=order[j-1];j--;}
            order[j]=i+1;
        }
        return order;
    }
    private static int coordinate(int position,int[] values){
        int[] three=Arrays.copyOf(values,3);
        Arrays.sort(three);
        return K3ActionSpaceEngine.globalOrdinal(position,three[0],three[1],three[2]);
    }
    static String actualKey(Models.Draw y){
        if(!y.isValid())throw new IllegalArgumentException("R35_DRAW");
        return V51ChecksumEngine.sha256(y.issue+"|"+y.openTime+"|"+Arrays.toString(y.numbers));
    }
    static int hit(int code,Models.Draw actual){
        if(code<0||code>=1200)throw new IllegalArgumentException("R35_ACTION");
        var k=K3ActionSpaceEngine.enumerateIdentityUniverse()[code];
        return k.contains(actual.getNumberAtPosition(k.position))?1:0;
    }
    static JSONObject compare(FrozenModuleInputR932.Input input,ModuleReplayR932.Result baseline,Models.Draw y)throws JSONException{
        var selected=K3ActionSpaceEngine.identity(baseline.selected);
        int p=selected.position-1;
        double[] q=input.q[p];
        int[] order=order(q);
        int weak=-1,outside=-1;
        for(int number:order){
            if(selected.contains(number))weak=number;
            else if(outside<0)outside=number;
        }
        int[] swap=selected.numbers();
        for(int i=0;i<3;i++)if(swap[i]==weak)swap[i]=outside;
        JSONObject m=new JSONObject();
        m.put("selected",selected.globalOrdinal);m.put("position",p+1);
        m.put("qOrder",new JSONArray(order));m.put("q",new JSONArray(q));
        m.put("numberOnly",coordinate(p+1,order));
        m.put("thirdSwap",coordinate(p+1,swap));m.put("out",weak);m.put("in",outside);
        m.put("margin",q[weak-1]-q[outside-1]);
        int rows=input.features.context.historyRows;
        JSONObject windows=new JSONObject();
        for(int j=0;j<V51TrajectoryFeatureEngine.WINDOWS.length;j++){
            int width=V51TrajectoryFeatureEngine.WINDOWS[j];
            if(width<12||width>rows)continue;
            double[] f=new double[10];
            for(int i=0;i<10;i++)f[i]=input.features.numberFeatures[p][i][V51TrajectoryFeatureEngine.IDX_FREQ_START+j];
            windows.put(""+width,coordinate(p+1,order(f)));
        }
        m.put("windows",windows);m.put("history",rows);
        // Counterfactuals are sealed before any outcome is applied.
        int actual=y.getNumberAtPosition(p+1);
        double loss=0;
        for(int j=0;j<10;j++){
            if(order[j]==actual)m.put("actualRank",j+1);
            double e=q[j]-(j==actual-1?1:0);loss+=e*e;
        }
        m.put("numberBrier",loss);m.put("actual",actual);
        m.put("numberOnlyHit",hit(m.getInt("numberOnly"),y));
        m.put("thirdHit",hit(m.getInt("thirdSwap"),y));
        return m;
    }
}
