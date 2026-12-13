package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.strategyv2.JsonR27;
import java.util.*;
import static com.ethk3.novaonepro.r952.LegacyPrefixR24.need;
import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/**
 * Fit a shared conditional multinomial from the last complete supervised
 * period (10 observations). Channel masks are independent refits on the
 * identical ten positions. No selection or performance label is visible.
 * The chosen digit indexes an extra factor for a new research graph only.
 */
final class TeacherLessonR24 {
    static final int ALL=7;
    static final int[] MASKS={ALL,5,3,1,6};
    static double x(TeacherSurfaceR24 board,int p,int n,int channel) {
        switch(channel){
            case 0:return board.prefix.deep[p][n];
            case 1:return board.cells[0][p][n].value;
            case 2:return board.cells[1][p][n].value;
            default:throw new IllegalArgumentException("TEACHER_CHANNEL");
        }
    }

    static double[] probabilities(TeacherSurfaceR24 board,int p,double[] weights){
        double[] row=new double[10];
        double max=-Double.MAX_VALUE,z=0;
        for(int n=0;n<10;n++) {
            for(int j=0;j<3;j++)row[n]+=weights[j]*x(board,p,n,j);
            max=Math.max(max,row[n]);
        }
        for(int n=0;n<10;n++)z+=(row[n]=StrictMath.exp(row[n]-max));
        for(int n=0;n<10;n++)row[n]/=z;
        return row;
    }
    static int choice(double[] p){
        int best=0;
        for(int n=1;n<p.length;n++)if(p[n]>p[best])best=n;
        return best;
    }

    static final class Fit {
        final int mask;
        final double[] weights=new double[3];
        final double[][] predictions=new double[10][];
        final double[] lossBefore=new double[10],lossAfter=new double[10];
        final int[] selected=new int[10];
        final String id;
        Fit(TeacherSurfaceR24 prior,LegacyPrefixR24.Original observed,TeacherSurfaceR24 current,int mask){
            this.mask=mask;
            double[] gradient=new double[3];
            for(int p=0;p<10;p++){
                int truth=observed.digits[p]-1;
                double[] row=probabilities(prior,p,weights);
                lossBefore[p]=-StrictMath.log(row[truth]);
                for(int n=0;n<10;n++)for(int j=0;j<3;j++)if((mask&(1<<j))!=0)
                    gradient[j]+=(row[n]-(n==truth?1:0))*x(prior,p,n,j);
            }
            for(int j=0;j<3;j++)weights[j]=-gradient[j]/10;
            id=sha256(JsonR27.write(Arrays.asList(TeacherSurfaceR24.ABI,prior.prefix.source,
                    prior.prefix.output,prior.surfaceHash,observed.identity(),mask,weights)));
            for(int p=0;p<10;p++) {
                lossAfter[p]=-StrictMath.log(probabilities(prior,p,weights)[observed.digits[p]-1]);
                predictions[p]=probabilities(current,p,weights);
                selected[p]=choice(predictions[p]);
            }
        }
        Map<String,Object> summary(){
            Map<String,Object> values=new TreeMap<>();
            values.put("weights",weights);values.put("model",id);values.put("mask",mask);
            values.put("lossBefore",lossBefore);values.put("lossAfter",lossAfter);
            values.put("chosenZeroBased",selected);values.put("outputs",Arrays.asList(predictions));
            return values;
        }
    }

    final TeacherSurfaceR24 previous,now;
    final Fit main;
    final List<Fit> experiments=new ArrayList<>();
    final String proof,body;

    TeacherLessonR24(LegacyPrefixR24 before,LegacyPrefixR24 current) {
        need(before.target.equals(current.base) && before.cutoff<current.cutoff &&
                before.rows.size()==LegacyPrefixR24.WIDTH && current.rows.size()==LegacyPrefixR24.WIDTH,
                "MIXED_TARGET");
        for(int i=1;i<before.rows.size();i++)
            need(before.rows.get(i).identity().equals(current.rows.get(i-1).identity()),"REVISION_DRIFT");
        LegacyPrefixR24.Original label=current.rows.get(current.rows.size()-1);
        need(before.cutoff<=label.opened-5000 && label.available<current.cutoff,"TARGET_LEAK");
        previous=new TeacherSurfaceR24(before);
        now=new TeacherSurfaceR24(current);
        List<Object> rows=new ArrayList<>();
        for(int mask:MASKS){
            Fit fit=new Fit(previous,label,now,mask);
            experiments.add(fit);
            rows.add(fit.summary());
        }
        main=experiments.get(0);
        Map<String,Object> details=new LinkedHashMap<>();
        details.put("abi",TeacherSurfaceR24.ABI);
        details.put("scope",LegacyPrefixR24.ROLE);
        details.put("before",inputs(previous));
        details.put("current",inputs(now));
        details.put("label",label.identity());
        details.put("fits",rows);
        details.put("objective","ONE_FULL_BATCH_TEN_POSITION_MULTINOMIAL_NLL");
        details.put("independentQualification",false);
        body=JsonR27.write(details);
        proof=sha256(body);
        need(body.length()<=245760,"LESSON_LIMIT");
    }

    private static Map<String,Object> inputs(TeacherSurfaceR24 active) {
        LegacyPrefixR24 prefix=active.prefix;
        Map<String,Object> data=new LinkedHashMap<>();
        data.put("source",prefix.source);
        data.put("cutoff",prefix.cutoff);
        data.put("target",prefix.target);
        data.put("through",prefix.base);
        data.put("newest",prefix.latest);
        data.put("features",prefix.output);
        data.put("deep",Arrays.asList(prefix.deep));
        data.put("surface",active.surfaceHash);
        data.put("eligible",active.eligible);
        data.put("cells",active.evidence);
        return data;
    }

    static TeacherLessonR24 load(android.database.sqlite.SQLiteDatabase db,String base,long cutoff){
        LegacyPrefixR24 current=LegacyPrefixR24.read(db,base,cutoff);
        int last=current.rows.size()-1;
        LegacyPrefixR24.Original previous=current.rows.get(last-1);
        long earlier=Math.min(current.rows.get(last).opened-5000L,previous.opened+55000L);
        return new TeacherLessonR24(LegacyPrefixR24.read(db,previous.issue,earlier),current);
    }

    static double delta(Fit left,Fit right,int p) {
        double maximum=0;
        for(int n=0;n<10;n++)maximum=Math.max(maximum,Math.abs(left.predictions[p][n]-right.predictions[p][n]));
        return maximum;
    }
    boolean responds(int p) {
        // Identical output under removal of both teachers cannot earn a teacher receipt.
        return delta(main,experiments.get(3),p)>1e-12;
    }
    Map<String,Object> contrast(int p){
        List<Object> comparisons=new ArrayList<>();
        for(int i=1;i<experiments.size();i++){
            Fit removed=experiments.get(i);
            comparisons.add(Arrays.asList(removed.mask,delta(main,removed,p),main.selected[p]!=removed.selected[p],
                    removed.selected[p],removed.lossAfter[p]-main.lossAfter[p]));
        }
        Map<String,Object> record=new LinkedHashMap<>();
        record.put("position",p+1);
        record.put("digit",main.selected[p]);
        record.put("maxDeltaRankChangeAndTrainingLoss",comparisons);
        record.put("responds",responds(p));
        return record;
    }
}
