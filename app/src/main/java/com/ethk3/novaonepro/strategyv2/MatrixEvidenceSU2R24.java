package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** F15 factor weights are model coefficients. Teachers describe prequential
 * log scores after warm-up, never an independent future sample or a gate. */
final class MatrixEvidenceSU2R24 {
    private MatrixEvidenceSU2R24(){}
    static final String KEY="matrixEvidenceR24",VERSION="SU2_F15_CHECKPOINT_R24_1";
    static final int WARMUP=1500;
    static final List<Integer> POSITIONS=Collections.unmodifiableList(Arrays.asList(1,2,3,4,5,6,7,8,9,10));
    static final String UNIT="ATOMNET_LOGIT_WEIGHT",TEACHER="MILLI_NATS_ABOVE_UNIFORM_PER_POSITION";
    static void validateIndex(int kind,int a,int b,String name){
        int max=AtomStreamSU2.CATALOG.length;
        check(a>=0&&b>=0&&kind>=0&&kind<=3,"SU2_FACTOR_INDEX");
        check(a<(kind==3?AtomStreamSU2.N_GROUP:max),"SU2_FACTOR_AXIS");
        check(kind==1?b<max:kind==2?b<AtomStreamSU2.STATES.length:b==0,"SU2_SECOND_AXIS");
        String key=kind==3?"GROUP["+a+"]":AtomStreamSU2.CATALOG[a].name();
        if(kind==1)key+="×"+AtomStreamSU2.CATALOG[b].name();
        if(kind==2)key+="×"+AtomStreamSU2.STATES[b].name();
        equal(key,name,"SU2_AXIS_ALIAS");
    }
    static String identity(String key,long sequence,String json,byte[] factors){
        return HashingSU1.fields(VERSION,key,String.valueOf(sequence),HashingSU1.text(json),HashingSU1.bytes(factors));
    }
    static void describe(Map<String,Object> root,ModelReplaySU2.Library lib,long through,
                         List<MatrixSnapshotSU2.Factor> all,List<Object> blocks,AtomStreamSU2 state){
        check(lib.sourceThrough==through&&through>0&&lib.draws().length>0,"SU2_UNBOUND_WINDOW");
        Map<String,Object> e=new LinkedHashMap<>();
        e.put("version",VERSION);e.put("source",BuildConfig.SOURCE_COMMIT_R26);
        e.put("abi",FrozenConfirmationR30.currentSemantics());e.put("campaign",hash(lib.snapshotBinding));
        e.put("fromOrdinal",through-lib.draws().length+1);e.put("throughOrdinal",through);
        e.put("rowCount",lib.draws().length);e.put("teacherWarmup",WARMUP);
        e.put("axes",Arrays.asList("MODEL_FACTOR","POSITION"));e.put("positions",POSITIONS);
        e.put("units",UNIT);e.put("factorRows",all.size());e.put("modelBlocks",blocks);
        e.put("factorDigest",HashingSU1.bytes(MatrixSnapshotSU2.encode(all)));
        e.put("initialState",HashingSU1.bytes(MatrixSnapshotSU2.streamBytes(state)));
        e.put("teacherAxes",Arrays.asList("SUBMODEL","STATE","SIGN"));e.put("teacherUnit",TEACHER);
        e.put("factorMask","ALL_DECODED_COEFFICIENTS_FINITE");e.put("teacherMask","SCORE_PRESENT_IFF_N_POSITIVE");
        e.put("factorNormalization","SHARED_PLUS_POSITION_RESIDUAL");
        e.put("consumer","MatrixStoreSU2.maintain");e.put("permission",false);
        root.put(KEY,e);
    }
    static final class Product {
        final String digest,source,abi,campaign;
        final long through,rows,teachers;
        final List<MatrixSnapshotSU2.Factor> factors;
        final AtomStreamSU2 stream;
        final boolean variable;
        Product(String digest,Map<?,?> evidence,long through,long teachers,List<MatrixSnapshotSU2.Factor> factors,
                AtomStreamSU2 stream,boolean variable){
            this.digest=digest;this.source=(String)evidence.get("source");this.abi=(String)evidence.get("abi");
            this.campaign=hash(evidence.get("campaign"));this.through=through;this.rows=number(evidence.get("rowCount"));
            this.teachers=teachers;this.factors=Collections.unmodifiableList(factors);this.stream=stream;this.variable=variable;
        }
    }
    static Product open(String key,long sequence,String json,byte[] weights,byte[] state,long graded)throws IOException{
        Map<?,?> root=map(JsonR27.parse(json)),e=map(root.get(KEY));
        equal("SU2_MATRICES_V1",root.get("schema"),"SU2_SCHEMA");
        equal(MatrixRegistryR30.SU2_ID,root.get("matrix_registry_id"),"SU2_REGISTRY");
        equal(key,root.get("genome_key"),"SU2_FOREIGN_MODEL");
        equal(VERSION,e.get("version"),"SU2_VERSION");
        equal(false,e.get("permission"),"SU2_PERMISSION");
        check(e.get("source") instanceof String&&((String)e.get("source")).matches("[a-f0-9]{40}"),"SU2_SOURCE");
        check(e.get("abi") instanceof String&&!((String)e.get("abi")).isEmpty(),"SU2_ABI");
        long rows=number(e.get("rowCount"));
        check(rows>0&&rows<=5000&&number(e.get("teacherWarmup"))==WARMUP,"SU2_HISTORY");
        check(sequence>0&&sequence==number(root.get("checkpoint_sequence"))&&sequence==number(root.get("inputThroughOrdinal"))
                &&sequence==number(e.get("throughOrdinal"))&&sequence-rows+1==number(e.get("fromOrdinal")),"SU2_SEQUENCE");
        equal(TargetIssueResolver.fromSequenceOrdinalSU1(sequence),root.get("inputThroughIssue"),"SU2_ISSUE");
        equal(Arrays.asList("MODEL_FACTOR","POSITION"),e.get("axes"),"SU2_AXES");
        equal(JsonR27.write(POSITIONS),JsonR27.write(e.get("positions")),"SU2_POSITIONS");
        equal(UNIT,e.get("units"),"SU2_UNIT");
        equal(TEACHER,e.get("teacherUnit"),"SU2_TEACHER_UNIT");
        equal(Arrays.asList("SUBMODEL","STATE","SIGN"),e.get("teacherAxes"),"SU2_TEACHER_AXES");
        equal("ALL_DECODED_COEFFICIENTS_FINITE",e.get("factorMask"),"SU2_MASK");
        equal("SCORE_PRESENT_IFF_N_POSITIVE",e.get("teacherMask"),"SU2_TEACHER_MASK");
        equal("SHARED_PLUS_POSITION_RESIDUAL",e.get("factorNormalization"),"SU2_NORMALIZATION");
        equal("MatrixStoreSU2.maintain",e.get("consumer"),"SU2_CONSUMER");
        equal(HashingSU1.bytes(weights),e.get("factorDigest"),"SU2_FACTOR_SHA");
        List<MatrixSnapshotSU2.Factor> factors=MatrixSnapshotSU2.decode(weights);
        check(number(e.get("factorRows"))==factors.size(),"SU2_FACTOR_COUNT");
        boolean variable=validateModels(root,e,factors);
        long teachers=validateTeachers(root,rows);
        check(graded>=sequence&&state!=null&&state.length<=MatrixSnapshotSU2.MAX_BYTES,"SU2_STREAM_BOUND");
        if(graded==sequence)equal(HashingSU1.bytes(state),e.get("initialState"),"SU2_ORIGINAL_STREAM");
        AtomStreamSU2 stream=new AtomStreamSU2();
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(state));
        stream.read(in);
        check(in.available()==0&&stream.time()==Math.addExact(rows,graded-sequence),"SU2_STREAM_LENGTH");
        return new Product(identity(key,sequence,json,weights),e,sequence,teachers,factors,stream,variable);
    }
    private static double real(Object value){
        check(value instanceof Number&&Double.isFinite(((Number)value).doubleValue()),"SU2_NONFINITE");
        return ((Number)value).doubleValue();
    }
    private static boolean validateModels(Map<?,?> root,Map<?,?> e,List<MatrixSnapshotSU2.Factor> factors){
        int first=0,projected=0;Set<String> owners=new HashSet<>();
        List<?> visible=list(root.get("factor_matrix"));
        boolean variable=false;
        for(Object item:list(e.get("modelBlocks"))){
            Map<?,?> block=map(item);
            String owner=hash(block.get("modelHash"));
            long n=number(block.get("rows"));
            check(owners.add(owner)&&number(block.get("offset"))==first&&n>=0&&n<=factors.size()-first,"SU2_BLOCK");
            List<MatrixSnapshotSU2.Factor> ordered=new ArrayList<>(factors.subList(first,first+(int)n));
            first+=(int)n;
            for(MatrixSnapshotSU2.Factor f:ordered){
                validateIndex(f.kind,f.a,f.b,f.name);
                for(double v:f.weight)if(v!=f.weight[0])variable=true;
            }
            ordered.sort((a,b)->Double.compare(MatrixSnapshotSU2.importance(b.weight),MatrixSnapshotSU2.importance(a.weight)));
            for(MatrixSnapshotSU2.Factor factor:ordered.subList(0,Math.min(6,ordered.size()))){
                check(projected<visible.size(),"SU2_MISSING_DISPLAY_ROW");
                Map<?,?> row=map(visible.get(projected++));
                check(row.get("model_key") instanceof String,"SU2_VISIBLE_MODEL");
                equal(owner,HashingSU1.text((String)row.get("model_key")),"SU2_MODEL_BINDING");
                equal(factor.name,row.get("factor"),"SU2_FACTOR_ORDER");
                List<?> values=list(row.get("by_position"));check(values.size()==10,"SU2_DISPLAY_SHAPE");
                for(int i=0;i<10;i++)check(factor.weight[i]==real(values.get(i)),"SU2_WEIGHT");
                check(real(row.get("mean_abs_weight"))==MatrixSnapshotSU2.importance(factor.weight),"SU2_IMPORTANCE");
            }
        }
        check(first==factors.size()&&projected==visible.size(),"SU2_UNCLAIMED_FACTORS");
        return variable;
    }
    private static long validateTeachers(Map<?,?> root,long rows){
        long cells=0;
        List<?> teachers=list(root.get("teacher_matrix"));
        check(!teachers.isEmpty(),"SU2_NO_TEACHER");
        Set<String> expected=new LinkedHashSet<>();
        for(int j:MatrixSnapshotSU2.teacherStates())expected.add(AtomStreamSU2.STATES[j].name());
        check(expected.size()==5,"SU2_STATE_CATALOG");
        for(Object teacher:teachers){
            Map<?,?> t=map(teacher),states=map(t.get("gain_by_state"));
            hash(t.get("submodelHash"));
            equal(expected,states.keySet(),"SU2_STATES");
            for(Object item:states.values()){
                long support=0;Map<?,?> row=map(item);
                for(String prefix:Arrays.asList("high","low")){
                    long n=number(row.get(prefix+"_n"));
                    Object gain=row.get(prefix+"_mnat");
                    check(n>=0&&n<=rows*10&&row.containsKey(prefix+"_mnat")&&(n>0)==(gain!=null),"SU2_TEACHER_SUPPORT");
                    if(gain!=null){
                        double value=real(gain);
                        check(value>=1000*Math.log(1e-8)-1e-6&&value<=1000*Math.log(10)+1e-6,"SU2_GAIN_RANGE");
                        cells++;
                    }
                    support+=n;
                }
                check(support<=Math.max(0,rows-WARMUP)*10,"SU2_LABEL_OVERLAP");
            }
        }
        return cells;
    }
    static Product initial(String key,long sequence,MatrixSnapshotSU2.Data data){
        try{
            Product p=open(key,sequence,data.json,data.factors,data.stream,sequence);
            equal(BuildConfig.SOURCE_COMMIT_R26,p.source,"SU2_ACTIVE_SOURCE");
            equal(FrozenConfirmationR30.currentSemantics(),p.abi,"SU2_ACTIVE_ABI");
            return p;
        }catch(IOException e){throw new IllegalArgumentException("SU2_BAD_SNAPSHOT",e);}
    }
}
