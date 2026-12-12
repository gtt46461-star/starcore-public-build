package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import java.nio.file.*;
import static com.ethk3.novaonepro.ResearchVisualDataR82.*;
import com.ethk3.novaonepro.ResearchVisualDataR82;

/** Input adapters substitute Android cursor, pool sampling and post-threshold policy factory only. */
@SuppressWarnings({"unchecked","rawtypes"})
public class ChartHost19 {
    // PRODUCTION_BODY
    static class Cursor implements AutoCloseable {
        List<List<Object>> rows;
        int i=-1;
        Cursor(List<List<Object>> rows){this.rows=rows;}
        boolean moveToNext(){return ++i<rows.size();}
        Object cell(int j){return rows.get(i).get(j);}
        String getString(int j){return (String)cell(j);}
        long getLong(int j){return ((Number)cell(j)).longValue();}
        boolean isNull(int j){return cell(j)==null;}
        public void close(){}
    }
    static class Stub {
        Stub pool=this;
        List<List<Object>> rows=new ArrayList<>();
        List<Map<String,Object>> cpu=new ArrayList<>();
        List<Map<String,Object>> researchCosts(){return cpu;}
        Cursor rawQuery(String sql,Object args){return new Cursor(rows);}
    }
    static class Base {int position=1;}
    static Map<String,Object> frame(Stub db) {
        Stub rt=db; Map<String,Object> f=map();
        f.put("points",new ArrayList<>());f.put("viewId","R16");f.put("status","MEASURED_RESEARCH_ONLY");
        // PRODUCTION_BUDGET
        if(points(f).isEmpty())f.put("status","INSUFFICIENT");
        classifyFrameR335(f);
        return f;
    }
    static String action(Map<String,Object> f,Base base){
        // PRODUCTION_THRESHOLD
        return sum>0?"POSITIVE":"NEGATIVE";
    }
    static List<Object> snapshot(Map<String,Object> f){
        String hash=JsonR27.write(f);
        classifyFrameR335(f);
        if(!hash.equals(JsonR27.write(f)))throw new AssertionError("double classification drift");
        int index=Integer.parseInt(((String)f.get("viewId")).substring(1))-1;
        Map<String,Object> bounded=ResearchFrameBoundR30R1.project(f);
        Panel panel=panel(ResearchGraphSpecsR30R1.ALL.get(index),bounded,"fixed","SELECT",0,"fixture");
        return new ArrayList<>(Arrays.asList(panel.canDraw(),panel.finitePointCount,
                ((Number)f.get("validPointCount")).longValue(),f.get("usableResearchProduct")));
    }
    static Map<String,Object> cpu(String task,long cost,String session){
        Map<String,Object> row=map();
        row.put("task",task); row.put("actualContinuationCpuNs",cost); row.put("session",session);
        return row;
    }
    static List<Object> progress(String task,String session,long pending){
        return Arrays.asList(task,1L,pending,2L,3L,"unit","key",session);
    }
    static List<Object> sample(Stub db){return snapshot(frame(db));}
    static Object malformed(Stub db){
        try{return sample(db);}catch(IllegalArgumentException invalid){return invalid.getMessage();}
    }
    static List<Object> support(long n,double expected,double observed,boolean flag,int position){
        Map<String,Object> f=map(); List<Object> bins=new ArrayList<>();
        f.put("points",bins);f.put("viewId","R13");f.put("role","SELECT");
        f.put("event","ORIGINAL_ACT_K3");f.put("eligiblePredeclaredActs",n);
        f.put("position",position);f.put("futureLabelsUsed",0);
        f.put("status","MEASURED_RESEARCH_ONLY");
        for(int i=0;i<10;i++){
            boolean selected=i==3;
            Map<String,Object> row=point("confidence["+i/10.0+","+(i+1)/10.0+")",
                    selected?Double.valueOf(observed):null,selected?n:0,"test");
            row.put("expected",selected?Double.valueOf(expected):null);
            row.put("supported",selected&&flag);bins.add(row);
        }
        classifyFrameR335(f);
        List<Object> result=snapshot(f);
        String change=action(f,new Base());
        result.add(change==null?"NONE":change);
        return result;
    }
    public static void main(String[] args)throws Exception{
        Map<String,Object> out=map();
        Map<String,Object> r=(Map<String,Object>)JsonR27.parse(Files.readString(Path.of(args[0])));
        Stub old=new Stub(); old.cpu=(List)r.get("actualTaskCpu");
        String session=(String)old.cpu.get(0).get("session");
        for(Map<String,Object> p:(List<Map<String,Object>>)r.get("points"))
            old.rows.add(progress((String)p.get("label"),session,((Number)p.get("n")).longValue()));
        // Attached point rows do not carry session data. Test both bounds instead of ascribing that identity.
        out.put("retainedR16Projection",snapshot(classifiedCopy(r)));
        out.put("rebuildFromCostsAndSixProgressKeysAssumeSame",sample(old));
        for(List<Object> row:old.rows)row.set(7,"older");
        out.put("rebuildFromCostsAndSixProgressKeysAssumePrior",sample(old));
        Stub db=new Stub();
        db.cpu.add(cpu("a",8000000,"current"));
        out.put("costOnly",sample(db));
        db.rows.add(progress("b","current",4));
        out.put("disjoint",sample(db));
        db.rows.clear();db.rows.add(progress("a","current",12));
        out.put("matching",sample(db));
        db.rows.clear();db.rows.add(progress("a","prior",12));
        Map<String,Object> foreign=frame(db);
        out.put("pendingWithStaleSession",((Map<?,?>)points(foreign).get(0)).get("n"));
        db.cpu.add(cpu("a",8000000,"current"));
        out.put("duplicateCost",sample(db));
        db.cpu.add(cpu("a",8000001,"current"));
        out.put("conflictingCost",malformed(db));
        db.cpu.clear();db.cpu.add(cpu("a",0,"current"));db.rows.clear();
        out.put("zero",sample(db));
        db.cpu.clear();db.rows.add(progress("a","current",3));
        out.put("unknown",sample(db));
        out.put("n19",support(19,.35,6d/19d,false,1));
        out.put("n20",support(20,.35,.30,true,1));
        out.put("n199",support(199,.35,59d/199d,true,1));
        out.put("n200base",support(200,.35,.30,true,1));
        out.put("n200under",support(200,.349999999999,.30,true,1));
        out.put("n200negative",support(200,.35,.40,true,1));
        out.put("n200over",support(200,.36,.30,true,1));
        out.put("wrongPosition",support(200,.36,.30,true,2));
        out.put("inconsistentSupport",support(200,.36,.30,false,1));
        out.put("impossibleProbability",support(200,1.2,.30,true,1));
        System.out.println(JsonR27.write(out));
    }
    static Map<String,Object> classifiedCopy(Map<String,Object> f){
        Map<String,Object> out=new LinkedHashMap<>(f);classifyFrameR335(out);return out;
    }
}
