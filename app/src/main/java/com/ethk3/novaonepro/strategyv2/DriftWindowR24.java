package com.ethk3.novaonepro.strategyv2;

import java.util.*;

/** Keep the historical row-based JS result, but never treat a compressed
 * calendar as either of the preregistered adjacent 256-issue windows. */
final class DriftWindowR24 {
    static final String KEY="ordinalWindowR24";
    final int start,mid,end;
    final boolean valid;
    final Map<String,Object> evidence=new LinkedHashMap<>();
    private final ReplayDatasetR27 data;
    DriftWindowR24(ReplayDatasetR27 data,SplitR27 s) {
        this.data=data;
        end=s.selectTo;mid=Math.max(s.selectFrom,end-256);start=Math.max(s.selectFrom,mid-256);
        List<Object> holes=new ArrayList<>(),unavailable=new ArrayList<>();
        long missing=0;
        StringBuilder keys=new StringBuilder("SELECT|").append(data.datasetHash);
        for(int t=start;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            long ordinal=data.ordinals[t];
            if(t>start&&ordinal!=data.ordinals[t-1]+1){
                holes.add(Arrays.asList(data.ordinals[t-1]+1,ordinal-1));
                missing=Math.addExact(missing,ordinal-data.ordinals[t-1]-1);
            }
            if(!data.causal.label(t))unavailable.add(ordinal);
            keys.append('|').append(ordinal).append('=').append(data.issues[t]);
        }
        valid=mid-start==256&&end-mid==256&&holes.isEmpty()&&unavailable.isEmpty();
        evidence.put("scope",valid?"TWO_CONTIGUOUS_256_SELECT":"ROW_ONLY_INELIGIBLE_FOR_ALARM");
        evidence.put("rangeConvention","INCLUSIVE_ORDINAL");
        evidence.put("first",range(start,mid));evidence.put("second",range(mid,end));
        evidence.put("rows",Arrays.asList(mid-start,end-mid));evidence.put("missingCount",missing);
        evidence.put("missingRanges",holes);evidence.put("unknownLabelOrdinals",unavailable);
        evidence.put("sampleHash",StatsR27.sha256(keys.toString()));evidence.put("eligible",valid);
    }
    private List<Long> range(int a,int b){
        return a<b?Arrays.asList(data.ordinals[a],data.ordinals[b-1]):Collections.emptyList();
    }
    double divergence(int position) {
        double[] a=new double[10],b=new double[10];Arrays.fill(a,1);Arrays.fill(b,1);
        for(int t=start;t<mid;t++)a[data.draws[t][position]-1]++;
        for(int t=mid;t<end;t++)b[data.draws[t][position]-1]++;
        double js=0;
        for(int k=0;k<10;k++){
            a[k]/=mid-start+10;b[k]/=end-mid+10;double m=(a[k]+b[k])/2;
            js+=.5*(a[k]*Math.log(a[k]/m)+b[k]*Math.log(b[k]/m));
        }
        return js;
    }
    static boolean requests(Map<?,?> f,ReplayDatasetR27 d) {
        if(d==null||!"R15".equals(f.get("viewId"))||!"SELECT".equals(f.get("role"))||
                !d.datasetHash.equals(f.get("datasetHash"))||!(f.get("points") instanceof List))return false;
        DriftWindowR24 w=new DriftWindowR24(d,SplitR27.of(d,null));
        if(!w.valid||!JsonR27.write(w.evidence).equals(JsonR27.write(f.get(KEY))))return false;
        List<?> rows=(List<?>)f.get("points");
        if(rows.size()!=10)return false;
        boolean request=false;
        for(int i=0;i<10;i++) {
            if(!(rows.get(i) instanceof Map))return false;
            Map<?,?> row=(Map<?,?>)rows.get(i);Object v=row.get("value");
            double js=w.divergence(i);
            if(!("P"+(i+1)).equals(row.get("label"))||!(v instanceof Number)
                    ||!Double.isFinite(((Number)v).doubleValue())||Math.abs(((Number)v).doubleValue()-js)>1e-8
                    ||!Boolean.valueOf(js>.05).equals(row.get("inputAlarm")))return false;
            request|=js>.05;
        }
        return request;
    }
}
