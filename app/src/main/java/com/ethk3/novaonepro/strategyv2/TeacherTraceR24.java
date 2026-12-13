package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.LegacyTeacherOwnerR26;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;

/** Captured by the original student's own SGD step. The next-decision
 * counterfactual keeps the *same* observed history and freezes just the
 * learned weights. No perturbed values are supplied to a live prediction. */
final class TeacherTraceR24 {
    final int index;
    final long target, started;
    final String member, beforeModel;
    String afterModel, vmInput, actions, projection, body;
    private final Map<String,Object> update=new LinkedHashMap<>();

    static String state(DistillationFamilyR26 student) {
        try {
            ByteArrayOutputStream bytes=new ByteArrayOutputStream(9300);
            try(DataOutputStream out=new DataOutputStream(bytes)){student.write(out);}
            return StatsR27.sha256(bytes.toByteArray());
        } catch(IOException error){throw new IllegalStateException("F23_STUDENT_CODEC",error);}
    }

    TeacherTraceR24(DistillationFamilyR26 student,String member,int index,long target,
                   long started,Map<String,Object> outputs) {
        this.index=index;
        this.target=target;
        this.started=started;
        this.member=member;
        beforeModel=state(student);
        update.put("beforePrediction",outputs);
    }

    static List<double[]> rows(float[][] grid) {
        List<double[]> result=new ArrayList<>(10);
        if(grid==null||grid.length!=10)throw new IllegalStateException("F23_POSITION_COUNT");
        for(float[] row:grid) {
            if(row.length!=10)throw new IllegalStateException("F23_DIGIT_COUNT");
            double[] r=new double[10];
            for(int i=0;i<10;i++)r[i]=row[i];
            result.add(r);
        }
        return result;
    }

    static Map<String,Object> outputs(float[][] raw,float[][] used,float[][] combined,
                                      ModelLiveSU2.Decision decision,long predictionNanos) {
        Map<String,Object> result=new TreeMap<>();
        result.put("member",rows(raw));
        result.put("afterCalibration",rows(used));
        result.put("pooled",rows(combined));
        result.put("predictionNanos",predictionNanos);
        result.put("t",decision.t);
        result.put("position",decision.position);
        result.put("mask",decision.mask);
        result.put("actedInHistory",decision.act);
        result.put("scope","EXPOSED_HISTORY");
        return result;
    }

    private static double square(double d){return d*d;}

    /** Includes the gradients of both active parameter groups. Rows show
     * marginal cross entropy. The exact joint objective uses a shared log Z
     * whose contributions cannot be arbitrarily assigned to positions. */
    void measure(String teacherId,TrainingDiagnosticsR26.Step step,int[] previous,int[] observed,
                 double[][] labels,double alpha,double[][] prediction,double[][] fitted,
                 double[][] bias,double[][] context,double[][] newBias,double[][] newContext) {
        Map<String,Object> vm=LegacyTeacherOwnerR26.auditCurrentFrame();
        if(!"ORIGINAL_VM_EXECUTED".equals(vm.get("availability"))||
                !teacherId.equals(vm.get("teacherIdentity"))||!Boolean.FALSE.equals(vm.get("naturalQualification")))
            throw new IllegalStateException("F23_WRONG_TRACE_SOURCE");
        vmInput=(String)vm.get("originalVMInputDigest");
        actions=(String)vm.get("originalVMActionDigest");
        projection=(String)vm.get("preferenceProjectionDigest");
        List<Object> positions=new ArrayList<>(10);
        double grad=0,delta=0;
        for(int p=0;p<10;p++) {
            Map<String,Object> row=new LinkedHashMap<>();
            double left=0,right=0,norm=0,change=0,blendEffect=0;
            double[] gradients=new double[10],prior=new double[10],post=new double[10];
            for(int n=0;n<10;n++) {
                double hard=observed[p]==n+1?1:0;
                double q=(1-alpha)*hard+alpha*labels[p][n];
                left-=q*Math.log(Math.max(1e-12,prediction[p][n]));
                right-=q*Math.log(Math.max(1e-12,fitted[p][n]));
                gradients[n]=prediction[p][n]-q;
                norm+=square(gradients[n]);
                blendEffect+=square(q-hard);
                change+=square(newBias[p][n]-bias[p][n]);
                if(previous!=null) {
                    int k=previous[p]-1;
                    prior[n]=context[p*10+n][k];
                    post[n]=newContext[p*10+n][k];
                    norm+=square(gradients[n]);
                    change+=square(post[n]-prior[n]);
                }
            }
            row.put("position",p+1);
            row.put("inputColumn",previous==null?null:previous[p]);
            row.put("projection",labels[p]);
            row.put("gradient",gradients);
            row.put("gradientNorm",Math.sqrt(norm));
            row.put("weightDeltaNorm",Math.sqrt(change));
            row.put("teacherShiftFromHardTarget",Math.sqrt(blendEffect));
            row.put("marginalLossBefore",left);
            row.put("marginalLossAfter",right);
            row.put("preWeights",sha256(JsonR27.write(Arrays.asList(bias[p],prior))));
            row.put("postWeights",sha256(JsonR27.write(Arrays.asList(newBias[p],post))));
            positions.add(row);
            grad+=norm;
            delta+=change;
        }
        if(Math.abs(Math.sqrt(grad)-step.gradientNorm)>1e-9 ||
                Math.abs(Math.sqrt(delta)-step.parameterDeltaNorm)>1e-9)
            throw new IllegalStateException("F23_GRADIENT_LEDGER_DRIFT");
        update.put("vm",vm);
        update.put("teacherWeight",alpha);
        update.put("positions",positions);
        update.put("jointLossBefore",step.lossBefore);
        update.put("jointLossAfter",step.lossAfter);
        update.put("optimizerStep",step.update);
        update.put("input",step.inputHash);
        update.put("gradientNorm",step.gradientNorm);
        update.put("weightDeltaNorm",step.parameterDeltaNorm);
        update.put("label",sha256(JsonR27.write(observed)));
        update.put("predictThroughUpdateNanos",System.nanoTime()-started);
        // This is the next history's input context. No next observation is present.
        double[][] held=new double[10][10],withoutTeacher=new double[10][10];
        for(int p=0;p<10;p++)for(int n=0;n<10;n++)
        {
            double active=context[p*10+n][observed[p]-1];
            held[p][n]=bias[p][n]+active;
            // Same weights and exposure, with alpha=0 just for this update.
            double hardGradient=prediction[p][n]-(observed[p]==n+1?1:0);
            double nextBias=DistillationFamilyR26.bound(bias[p][n]-.02*hardGradient);
            if(previous!=null && previous[p]==observed[p])
                active=DistillationFamilyR26.bound(active-.02*hardGradient);
            withoutTeacher[p][n]=nextBias+active;
        }
        update.put("nextWithNoSGD",surface(held));
        update.put("nextWithHardLabelOnly",surface(withoutTeacher));
        update.put("sourceGroup",FamilyRegistryR26.legacyBinding().get("teacher"));
        update.put("independentSupport",false);
    }

    private static List<double[]> surface(double[][] logits) {
        double[][] baseline=ExactPermutationR26.infer(logits,null).marginal;
        List<double[]> frozen=new ArrayList<>();
        for(double[] row:baseline) {
            for(int n=0;n<row.length;n++)row[n]=(float)row[n];
            frozen.add(row);
        }
        return frozen;
    }

    void finish(DistillationFamilyR26 student) {
        afterModel=state(student);
        update.put("throughControlNanos",System.nanoTime()-started);
        body=JsonR27.write(update);
        if(body.length()>49152)throw new IllegalStateException("F23_TRACE_LIMIT");
        update.clear();
    }
}
