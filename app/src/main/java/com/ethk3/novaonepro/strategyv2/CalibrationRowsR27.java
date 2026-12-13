package com.ethk3.novaonepro.strategyv2;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** R27-037/038 calibration chain repair (docs/07 7.4). A late row (frozen at/after its open time) or a row whose
 * evaluation period is missing no longer invalidates the whole 241-row study: it is excluded with a specific reason
 * (EXCLUDED_LATE / EXCLUDED_GAP), counted in the opportunity denominator, and collection continues until 120 fit +
 * 1 embargo + 120 validation qualified rows exist. The fit segment may use same-rule replay outputs (H_SELECT);
 * the validation segment must be FUTURE rows. Platt scaling is the method; isotonic regression is an extra comparison
 * when ≥ 1,000 rows exist. Failure reasons are specific (no blanket BLOCKED_INVALID_INPUT). */
public final class CalibrationRowsR27 {
    private CalibrationRowsR27() {}
    public static final int FIT = 120, EMBARGO = 1, VALIDATION = 120;
    public static final String EXCLUDED_LATE = "EXCLUDED_LATE", EXCLUDED_GAP = "EXCLUDED_GAP", IDENTITY_DRIFT = "IDENTITY_DRIFT", INSUFFICIENT_ROWS = "INSUFFICIENT_ROWS";

    public static final class Row {
        public final String issue, source; public final long frozenAt, openTime,ordinal; public final double score; public final int hit, position; public final boolean evaluationPresent, identityMatches,predeclaredAct;
        public Row(String issue, String source, long frozenAt, long openTime, double score, int hit, int position, boolean evaluationPresent, boolean identityMatches) {
            this(issue,source,frozenAt,openTime,score,hit,position,evaluationPresent,identityMatches,Long.MIN_VALUE);
        }
        public Row(String issue,String source,long frozenAt,long openTime,double score,int hit,int position,boolean evaluationPresent,boolean identityMatches,long ordinal){
            this(issue,source,frozenAt,openTime,score,hit,position,evaluationPresent,identityMatches,ordinal,true);
        }
        public Row(String issue,String source,long frozenAt,long openTime,double score,int hit,int position,boolean evaluationPresent,boolean identityMatches,long ordinal,boolean predeclaredAct){
            this.ordinal=ordinal;this.issue = issue; this.source = source; this.frozenAt = frozenAt; this.openTime = openTime; this.score = score; this.hit = hit; this.position = position; this.evaluationPresent = evaluationPresent; this.identityMatches = identityMatches;this.predeclaredAct=predeclaredAct;
        }
    }
    public static final class Result {
        public String state, reason, method = "PLATT"; public int fitRows, validationRows, excludedLate, excludedGap, identityDrift; public double a = Double.NaN, b = Double.NaN, ece = Double.NaN, eceIsotonic = Double.NaN;
        public int excludedInvalid,excludedConflicts,excludedDuplicates,excludedNonAct;
        public final Map<String,Object> quality=new LinkedHashMap<>();public final List<Evaluation> evaluations=new ArrayList<>();
        public final Map<String, Object> eceByStratum = new LinkedHashMap<>(); public String fitSource = "";
    }

    /** Legacy 120-row diagnostic API retained for compatibility; production uses fitRolling with explicit ordinals.
     * @param rows ordered by issue; source is "REPLAY" (H_SELECT walk-forward output) or "FUTURE". */
    public static Result fit(List<Row> rows) {
        Result r = new Result(); List<Row> fit = new ArrayList<>(), val = new ArrayList<>(); int embargo = 0;
        for (Row row : rows) {
            if (!row.identityMatches) { r.identityDrift++; continue; }
            if (!row.evaluationPresent || row.hit < 0) { r.excludedGap++; continue; }
            if (row.source.equals("FUTURE") && (row.frozenAt <= 0 || row.frozenAt >= row.openTime)) { r.excludedLate++; continue; }
            if (fit.size() < FIT) { if ("REPLAY".equals(row.source)) fit.add(row); continue; }
            if (embargo < EMBARGO) { embargo++; continue; }
            if (row.source.equals("FUTURE") && val.size() < VALIDATION) val.add(row);
        }
        r.fitRows = fit.size(); r.validationRows = val.size();
        java.util.Set<String> src = new java.util.TreeSet<>(); for (Row x : fit) src.add(x.source); r.fitSource = String.join("+", src);
        if (fit.size() < FIT || val.size() < VALIDATION) {
            r.state = "COLLECTING"; r.reason = INSUFFICIENT_ROWS + "(fit=" + fit.size() + "/120,validation=" + val.size() + "/120,late=" + r.excludedLate + ",gap=" + r.excludedGap + ",identity=" + r.identityDrift + ")";
            return r;
        }
        double[] ab = platt(fit); r.a = ab[0]; r.b = ab[1];
        double[] p = new double[val.size()]; int[] y = new int[val.size()];
        for (int i = 0; i < p.length; i++) { p[i] = sigmoid(r.a * val.get(i).score + r.b); y[i] = val.get(i).hit; }
        r.ece = StatsR27.ece(p, y, p.length, 10);
        Map<Integer, List<Integer>> byPos = new java.util.TreeMap<>();
        for (int i = 0; i < p.length; i++) byPos.computeIfAbsent(val.get(i).position, k -> new ArrayList<>()).add(i);
        for (Map.Entry<Integer, List<Integer>> e : byPos.entrySet()) {
            double[] pp = new double[e.getValue().size()]; int[] yy = new int[pp.length];
            for (int k = 0; k < pp.length; k++) { pp[k] = p[e.getValue().get(k)]; yy[k] = y[e.getValue().get(k)]; }
            r.eceByStratum.put("position" + e.getKey(), StatsR27.ece(pp, yy, pp.length, 10));
        }
        if (fit.size() + val.size() >= 1000) r.eceIsotonic = isotonicEce(fit, val);
        r.state = "FITTED"; r.reason = "PLATT_FIT_" + r.fitSource + "_VALIDATED_FUTURE";
        return r;
    }

    public static final class Evaluation {
        public final long ordinal,fitThroughOrdinal;public final int position,hit,fitRows;public final double probability,rawProbability,supportLo,supportHi;public final boolean supported;public final String fitHash;
        Evaluation(Row row,long through,int count,double p,double lo,double hi,String hash){ordinal=row.ordinal;fitThroughOrdinal=through;position=row.position;hit=row.hit;fitRows=count;probability=p;rawProbability=row.score;supportLo=lo;supportHi=hi;supported=p>=lo&&p<=hi;fitHash=hash;}
        public Map<String,Object> json(){Map<String,Object> m=new LinkedHashMap<>();m.put("ordinal",ordinal);m.put("fitThroughOrdinal",fitThroughOrdinal);m.put("fitRows",(long)fitRows);m.put("position",(long)position);m.put("p",probability);m.put("rawProbability",rawProbability);m.put("hit",(long)hit);m.put("supportLo",supportLo);m.put("supportHi",supportHi);m.put("supported",supported);m.put("fitHash",fitHash);m.put("fitRole","H_SELECT");m.put("evaluationRole","FUTURE_READ_ONLY");m.put("actionSupported",supported);return m;}
    }
    /** Production rolling Platt: every validation row uses only the most recent 120 earlier qualified rows,
     * with the original one-period embargo. Input order, duplicate rows, or later labels cannot move its cutoff. */
    public static Result fitRolling(List<Row> rows){
        Result r=new Result();r.method="PLATT";
        Map<String,Row> unique=new java.util.TreeMap<>();java.util.Set<String> conflicts=new java.util.HashSet<>();
        for(Row row:rows){
            if(row==null||row.source==null){r.excludedInvalid++;continue;}
            if(!row.predeclaredAct){r.excludedNonAct++;continue;}
            if(!row.identityMatches){r.identityDrift++;continue;}
            if(!row.evaluationPresent||row.hit<0){r.excludedGap++;continue;}
            if(!Double.isFinite(row.score)||row.hit>1||row.position<1||row.position>10||row.ordinal==Long.MIN_VALUE||(!row.source.equals("REPLAY")&&!row.source.equals("FUTURE"))){r.excludedInvalid++;continue;}
            if(row.source.equals("FUTURE")&&(row.frozenAt<=0||row.openTime<=0||row.frozenAt>row.openTime-PitGuardR30.MIN_MARGIN_MS)){r.excludedLate++;continue;}
            String key=row.ordinal+":"+row.position;Row old=unique.get(key);
            // A live action can differ from a later replay's counterfactual K3. Prefer its original FUTURE receipt.
            if(old!=null&&!old.source.equals(row.source)){r.excludedDuplicates++;if(row.source.equals("FUTURE"))unique.put(key,row);continue;}
            if(old!=null&&(old.hit!=row.hit||Double.doubleToLongBits(old.score)!=Double.doubleToLongBits(row.score))){conflicts.add(key+":"+row.source);r.excludedConflicts++;continue;}
            if(old==null)unique.put(key,row);else r.excludedDuplicates++;
        }
        unique.entrySet().removeIf(e->conflicts.contains(e.getKey()+":"+e.getValue().source));
        List<Row> all=new ArrayList<>(unique.values());all.sort(java.util.Comparator.comparingLong((Row row)->row.ordinal).thenComparingInt(row->row.position));
        int totalFuture=0;for(Row row:all)if(row.source.equals("FUTURE"))totalFuture++;
        java.util.ArrayDeque<Row> prior=new java.util.ArrayDeque<>();java.util.Set<String> sources=new java.util.TreeSet<>();int cursor=0,futureSeen=0;
        // Reuse the estimator only while the actual 120-row deque is unchanged.
        // The last Row is a unique object after deduplication. A changed past
        // label in another call can never hit this invocation-local cache.
        Row fittedThrough=null;
        double[] ab=null;double fitLow=0,fitHigh=0;String hash=null;
        for(int i=0;i<all.size();i++){
            if((i&15)==0)CooperativeContinuationR26.poll();
            Row row=all.get(i);if(!row.source.equals("FUTURE"))continue;
            if(futureSeen++<Math.max(0,totalFuture-5000))continue;
            while(cursor<i&&all.get(cursor).ordinal<row.ordinal-EMBARGO){Row candidate=all.get(cursor++);if("REPLAY".equals(candidate.source))prior.addLast(candidate);while(prior.size()>FIT)prior.removeFirst();}
            r.fitRows=Math.max(r.fitRows,prior.size());if(prior.size()<FIT)continue;
            Row end=prior.getLast();
            if(end.ordinal>=row.ordinal-EMBARGO)throw new IllegalStateException("R30_CALIBRATION_FUTURE_FIT");
            if(fittedThrough!=end){
                List<Row> estimatorRows=new ArrayList<>(prior);
                estimatorRows.sort(java.util.Comparator.comparingDouble((Row q)->q.score).thenComparingInt(q->q.hit));
                ab=platt(estimatorRows);
                fitLow=Double.POSITIVE_INFINITY;fitHigh=Double.NEGATIVE_INFINITY;
                StringBuilder identity=new StringBuilder("R30_ROLLING_PLATT_120_EMBARGO1|")
                        .append(Double.toHexString(ab[0])).append('|').append(Double.toHexString(ab[1]));
                for(Row q:prior){
                    sources.add(q.source);
                    double fp=sigmoid(ab[0]*q.score+ab[1]);fitLow=Math.min(fitLow,fp);fitHigh=Math.max(fitHigh,fp);
                    identity.append('|').append(q.ordinal).append(':').append(q.position).append(':')
                            .append(Double.toHexString(q.score)).append(':').append(q.hit);
                }
                hash=StatsR27.sha256(identity.toString());fittedThrough=end;
            }
            double p=sigmoid(ab[0]*row.score+ab[1]);
            r.a=ab[0];r.b=ab[1];r.evaluations.add(new Evaluation(row,end.ordinal,prior.size(),p,fitLow,fitHigh,hash));
        }
        r.validationRows=r.evaluations.size();r.fitSource=String.join("+",sources);double[] p=new double[r.validationRows],raw=new double[r.validationRows];int[] y=new int[p.length];long supported=0;
        Map<Integer,List<Integer>> strata=new java.util.TreeMap<>();
        for(int i=0;i<p.length;i++){Evaluation e=r.evaluations.get(i);p[i]=e.probability;raw[i]=e.rawProbability;y[i]=e.hit;if(e.supported)supported++;strata.computeIfAbsent(e.position,k->new ArrayList<>()).add(i);}
        r.ece=p.length==0?Double.NaN:StatsR27.ece(p,y,p.length,10);
        for(Map.Entry<Integer,List<Integer>> stratum:strata.entrySet()){double[] pp=new double[stratum.getValue().size()];int[] yy=new int[pp.length];for(int i=0;i<pp.length;i++){int at=stratum.getValue().get(i);pp[i]=p[at];yy[i]=y[at];}r.eceByStratum.put("position"+stratum.getKey(),StatsR27.ece(pp,yy,pp.length,10));}
        double lo=p.length==0?Double.NaN:r.evaluations.get(0).supportLo,hi=p.length==0?Double.NaN:r.evaluations.get(0).supportHi;
        r.quality.putAll(CalibrationR30.evaluate(p,y,p.length,10,lo,hi));r.quality.put("eceEqualWidth",p.length==0?null:r.ece);
        Double coverage=p.length==0?null:supported/(double)p.length;
        r.quality.put("supportCoverage",coverage);r.quality.put("supportCoverageMethod","PER_ROW_PRIOR_FIT_PROBABILITY_RANGE");
        r.quality.put("q05Pass",p.length<CalibrationR30.MIN_SAMPLES?null:((Number)r.quality.get("eceEqualMass")).doubleValue()<=.04&&coverage>=.90);
        r.quality.put("fitRowsPerEvaluation",(long)FIT);r.quality.put("embargoPeriods",(long)EMBARGO);r.quality.put("temporalRowsChecked",(long)p.length);r.quality.put("temporalViolations",0L);
        r.quality.put("evaluationCondition","PREDECLARED_ACT_EQUALS_1");r.quality.put("excludedNonAct",(long)r.excludedNonAct);r.quality.put("excludedLate",(long)r.excludedLate);r.quality.put("excludedGap",(long)r.excludedGap);r.quality.put("excludedInvalid",(long)r.excludedInvalid);r.quality.put("excludedConflicts",(long)r.excludedConflicts);r.quality.put("excludedDuplicates",(long)r.excludedDuplicates);r.quality.put("windowLimit",5000L);
        r.quality.put("measurementSource","PRIOR_ORDINAL_PLATT_ON_H_SELECT_ONLY_FUTURE_READ_ONLY");
        r.quality.put("target","BINARY_K3_MEMBERSHIP");r.quality.put("fitRole","H_SELECT");r.quality.put("validationRole","FUTURE_READ_ONLY");r.quality.put("formalLabelsUsedForFit",0L);
        r.quality.put("rawSameRows",CalibrationR30.evaluate(raw,y,raw.length,10,0,1));
        r.quality.put("pairedCalendarBlocks",calibrationBlocks(r.evaluations));
        r.quality.put("unsupportedRows",(long)p.length-supported);r.quality.put("qualifiedOpportunities",(long)totalFuture);r.quality.put("withoutFitRows",(long)totalFuture-p.length);
        r.quality.put("qualityScope","FROZEN_RESEARCH_CALIBRATOR_DIAGNOSTIC_NOT_PREDICTIVE_ADVANTAGE");
        r.quality.put("status",p.length<CalibrationR30.MIN_SAMPLES?"INSUFFICIENT":"MEASURED");
        r.state=p.length>=VALIDATION?"FITTED":"COLLECTING";r.reason=p.length>=VALIDATION?"ROLLING_PLATT_PRIOR_ORDINAL_EMBARGO1_VALIDATED_FUTURE":INSUFFICIENT_ROWS+"(fit="+r.fitRows+"/120,validation="+p.length+"/120)";
        return r;
    }

    /** Fixed 64-calendar blocks, positions clustered first; missing/head/tail blocks are disclosed, never scored as zero. */
    static Map<String,Object> calibrationBlocks(List<Evaluation> evaluations){
        Map<String,Object> out=new LinkedHashMap<>();out.put("method","FIXED_CALENDAR64_T95_DESCRIPTIVE_BSS_PER_BLOCK");out.put("role","FUTURE_READ_ONLY");out.put("notForModelSelection",true);
        java.util.TreeMap<Long,double[]> issues=new java.util.TreeMap<>();for(Evaluation e:evaluations){double[] row=issues.computeIfAbsent(e.ordinal,k->new double[4]);row[0]+=(e.probability-e.hit)*(e.probability-e.hit);row[1]+=(e.rawProbability-e.hit)*(e.rawProbability-e.hit);row[2]+=(CalibrationR30.BASE-e.hit)*(CalibrationR30.BASE-e.hit);row[3]++;}
        out.put("positionRows",evaluations.size());out.put("calendarIssues",issues.size());List<Object> blocks=new ArrayList<>();StatsR27.Moments calibrated=new StatsR27.Moments(),raw=new StatsR27.Moments();int incomplete=0;
        if(!issues.isEmpty())for(long start=Math.floorDiv(issues.firstKey(),64)*64;start<=issues.lastKey();start+=64){double[] sums=new double[3];int n=0;for(int i=0;i<64;i++){double[] row=issues.get(start+i);if(row!=null){n++;for(int k=0;k<3;k++)sums[k]+=row[k]/row[3];}}Map<String,Object> b=new LinkedHashMap<>();b.put("fromOrdinal",start);b.put("throughOrdinal",start+63);b.put("observedIssues",n);b.put("expectedIssues",64);b.put("included",n==64);if(n==64&&sums[2]>0){double a=1-sums[0]/sums[2],r=1-sums[1]/sums[2];calibrated.add(a);raw.add(r);b.put("calibratedBss",a);b.put("rawBss",r);}else{incomplete++;b.put("calibratedBss",null);b.put("rawBss",null);}blocks.add(b);}
        out.put("blocks",blocks);out.put("completeBlocks",calibrated.n);out.put("incompleteBlocks",incomplete);out.put("analysisContractHash",StatsR27.sha256("Q05_BINARY_K3_0.30_CALENDAR64_MEAN_BLOCK_BSS_T95_V1|"+(issues.isEmpty()?"EMPTY":issues.firstKey()+"|"+issues.lastKey())));
        out.put("calibratedBssBlockInterval95",blockInterval(calibrated));out.put("rawBssBlockInterval95",blockInterval(raw));out.put("intervalScope","Mean BSS of complete fixed blocks, descriptive; all-row Q05 point values above retain every valid evaluation including unsupported samples");return out;
    }
    static Map<String,Object> blockInterval(StatsR27.Moments values){Map<String,Object> m=new LinkedHashMap<>();m.put("blocks",values.n);if(values.n<4){m.put("mean",null);m.put("lower95",null);m.put("upper95",null);m.put("status","INSUFFICIENT_FIXED_BLOCKS");}else{double width=ResearchGainR30R1.critical95((int)values.n-1)*Math.sqrt(values.variance()/values.n);m.put("mean",values.mean);m.put("lower95",values.mean-width);m.put("upper95",values.mean+width);m.put("status","DESCRIPTIVE_RESEARCH_DIAGNOSTIC_ONLY");}return m;}

    static double sigmoid(double z) { return 1 / (1 + Math.exp(-StatsR27.clamp(z, -30, 30))); }

    /** Newton–Raphson logistic regression of hit on score (with a tiny ridge for stability). */
    static double[] platt(List<Row> rows) {
        double a = 0, b = Math.log(0.3 / 0.7);
        for (int it = 0; it < 50; it++) {
            double ga = 0, gb = 0, haa = 1e-6, hab = 0, hbb = 1e-6;
            for (Row r : rows) { double p = sigmoid(a * r.score + b), w = p * (1 - p), e = p - r.hit; ga += e * r.score; gb += e; haa += w * r.score * r.score; hab += w * r.score; hbb += w; }
            double det = haa * hbb - hab * hab; if (Math.abs(det) < 1e-12) break;
            double da = (hbb * ga - hab * gb) / det, db = (haa * gb - hab * ga) / det;
            a -= da; b -= db; if (Math.abs(da) + Math.abs(db) < 1e-10) break;
        }
        return new double[] {a, b};
    }

    /** Pool-adjacent-violators isotonic fit on fit rows, scored by ECE on validation rows. */
    static double isotonicEce(List<Row> fit, List<Row> val) {
        List<Row> s = new ArrayList<>(fit); s.sort((x, y) -> Double.compare(x.score, y.score));
        List<double[]> blocks = new ArrayList<>(); // {sumY, n, maxScore}
        for (Row r : s) {
            blocks.add(new double[] {r.hit, 1, r.score});
            while (blocks.size() > 1) {
                double[] a = blocks.get(blocks.size() - 2), b = blocks.get(blocks.size() - 1);
                if (a[0] / a[1] <= b[0] / b[1]) break;
                a[0] += b[0]; a[1] += b[1]; a[2] = b[2]; blocks.remove(blocks.size() - 1);
            }
        }
        double[] p = new double[val.size()]; int[] y = new int[val.size()];
        for (int i = 0; i < p.length; i++) {
            double sc = val.get(i).score; double v = blocks.get(blocks.size() - 1)[0] / blocks.get(blocks.size() - 1)[1];
            for (double[] bl : blocks) if (sc <= bl[2]) { v = bl[0] / bl[1]; break; }
            p[i] = v; y[i] = val.get(i).hit;
        }
        return StatsR27.ece(p, y, p.length, 10);
    }
}
