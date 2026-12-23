package com.ethk3.novaonepro;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable, bounded, read-only chart transport. NaN means unavailable, never zero. */
public final class ResearchVisualDataR82 {
    private ResearchVisualDataR82() { }
    public static final int MAX_POINTS = 120;
    public static final int MAX_EDGES = 120;
    public static final class Point {
        public final String label, details;
        public final double value, lower, upper, open, expected;
        public final long n;
        /** R27: optional per-point component values (stacked bars / multi-line series); null when unused. */
        public final double[] stack;
        public final Boolean supported;
        public final boolean breakBefore;
        // Frozen research observations only. Never used as signals or actions.
        public final List<Integer> sitePairs;
        public Point(String label, double value, double lower, double upper, long n, String details, double open, double expected, double[] stack) {
            this(label,value,lower,upper,n,details,open,expected,stack,null);
        }
        public Point(String label, double value, double lower, double upper, long n, String details, double open, double expected, double[] stack, Boolean supported) {
            this(label,value,lower,upper,n,details,open,expected,stack,supported,false);
        }
        public Point(String label, double value, double lower, double upper, long n, String details,
                     double open, double expected, double[] stack, Boolean supported, boolean breakBefore) {
            this.breakBefore=breakBefore;sitePairs=Collections.emptyList();
            this.supported=supported;
            this.label=safe(label); this.value=value; this.lower=lower; this.upper=upper;
            if(n < -1)throw new IllegalArgumentException("sample n"); this.n=n; this.details=safe(details); this.open=open; this.expected=expected; this.stack=stack==null?null:stack.clone();
        }
        public Point(String label, double value, double lower, double upper, long n, String details) {
            this(label,value,lower,upper,n,details,Double.NaN,Double.NaN);
        }
        Point(Point source,List<Integer> counts){
            label=source.label;details=source.details;value=source.value;lower=source.lower;upper=source.upper;
            n=source.n;open=source.open;expected=source.expected;supported=source.supported;
            breakBefore=source.breakBefore;stack=source.stack==null?null:source.stack.clone();
            if(counts.size()!=100)throw new IllegalArgumentException("R09_BOARD_DIMENSIONS");
            sitePairs=bounded(counts,100);
        }
        public Point(String label, double value, double lower, double upper, long n, String details, double open) {
            this(label,value,lower,upper,n,details,open,Double.NaN);
        }
        public Point(String label, double value, double lower, double upper, long n, String details, double open, double expected) {
            this.label=safe(label); this.value=value; this.lower=lower; this.upper=upper;
            if(n < -1)throw new IllegalArgumentException("sample n"); this.n=n; this.details=safe(details); this.open=open; this.expected=expected; this.stack=null;this.supported=null;this.breakBefore=false;sitePairs=Collections.emptyList();
        }
    }
    public static final class Edge {
        public final String from,to,label;
        public Edge(String from,String to,String label) { this.from=safe(from);this.to=safe(to);this.label=safe(label); }
    }
    public static final class Panel {
        public final String page,title,kind,source,window,note,status;
        public final String displayState,reasonCode,sourceScope;
        public final int finitePointCount, drawableNodes, drawableEdges;
        public final List<String> matrixRows,matrixColumns;
        public final com.ethk3.novaonepro.strategyv2.IntersectionRowsR24 intersection;
        public final com.ethk3.novaonepro.strategyv2.LagResearchR24.Window lag;
        public final List<Point> points;
        public final List<Edge> edges;
        /** R27: horizontal reference lines (e.g. 30% baseline, luck ceiling) and series legend names. */
        public final List<Double> refs; public final List<String> series;
        public Panel(String page,String title,String kind,String source,String window,String note,String status,List<Point> points,List<Edge> edges,List<Double> refs,List<String> series) {
            intersection=null;lag=null;matrixRows=Collections.emptyList();matrixColumns=Collections.emptyList();
            this.page=safe(page);this.title=safe(title);this.kind=safe(kind);this.source=safe(source);
            this.window=safe(window);this.note=safe(note);this.status=safe(status);
            this.points=bounded(points,MAX_POINTS);this.edges=bounded(edges,MAX_EDGES);this.refs=bounded(refs,8);this.series=bounded(series,12);
            String reason=ReportSourceStateR341.reason(this.status);
            int samples=0;
            java.util.Set<String> nodes=new java.util.LinkedHashSet<>();
            for(Point point:this.points){
                if("GRAPH".equals(this.kind)) nodes.add(point.label);
                else if(drawableSample(this.kind,point)) samples++;
            }
            int links=0;
            for(Edge edge:this.edges) if(nodes.contains(edge.from)&&nodes.contains(edge.to)) links++;
            finitePointCount=samples;
            drawableNodes=nodes.size();
            drawableEdges=links;
            boolean data=(samples>0||drawableNodes>0)&&!java.util.Arrays.asList("STALE","SOURCE_ERROR",
                    "WAITING_SOURCE","CANCELLED","TIMED_OUT","PERMISSION_DENIED").contains(reason);
            displayState=data?"HAS_DATA":reason.isEmpty()||"OBSERVED_EMPTY".equals(reason)?"EMPTY":"UNAVAILABLE";
            reasonCode=data&&reason.isEmpty()?"":reason.isEmpty()?"OBSERVED_EMPTY":reason;
            sourceScope=this.source+"|"+this.window;
        }
        public Panel(String page,String title,String kind,String source,String window,long ignoredN,String note,String status,List<Point> points,List<Edge> edges) {
            this(page,title,kind,source,window,note,status,points,edges);
        }
        public Panel(String page,String title,String kind,String source,String window,String note,String status,List<Point> points,List<Edge> edges) {
            this(page,title,kind,source,window,note,status,points,edges,null,null);
        }
        public Panel(Panel p,List<String> rows,List<String> columns){this(p,rows,columns,p.lag);}
        public Panel(Panel p,List<String> rows,List<String> columns,com.ethk3.novaonepro.strategyv2.LagResearchR24.Window lag){this(p,rows,columns,lag,p.intersection);}
        public Panel(Panel p,List<String> rows,List<String> columns,com.ethk3.novaonepro.strategyv2.LagResearchR24.Window lag,
                     com.ethk3.novaonepro.strategyv2.IntersectionRowsR24 intersection){this.intersection=intersection;this.lag=lag;this.page=p.page;this.title=p.title;this.kind=p.kind;this.source=p.source;this.window=p.window;this.note=p.note;this.status=p.status;this.finitePointCount=p.finitePointCount;this.drawableNodes=p.drawableNodes;this.drawableEdges=p.drawableEdges;this.displayState=p.displayState;this.reasonCode=p.reasonCode;this.sourceScope=p.sourceScope;this.points=p.points;this.edges=p.edges;this.refs=p.refs;this.series=p.series;this.matrixRows=bounded(rows,120);this.matrixColumns=bounded(columns,120);if(!matrixRows.isEmpty()&&!matrixColumns.isEmpty()&&matrixRows.size()*matrixColumns.size()!=points.size())throw new IllegalArgumentException("MATRIX_AXIS_CELL_SHAPE");}

        public boolean canDraw() {
            return "HAS_DATA".equals(displayState) && !"STATUS".equals(kind);
        }

        private static boolean drawableSample(String kind, Point p) {
            switch(kind) {
                case "STATUS": return false;
                case "CANDLE": return Double.isFinite(p.value) && Double.isFinite(p.open)
                        && Double.isFinite(p.lower) && Double.isFinite(p.upper);
                case "LINE3":
                case "TRIPLE": return Double.isFinite(p.value) || Double.isFinite(p.open) || Double.isFinite(p.expected);
                case "STACK":
                case "LINES":
                    if(p.stack!=null) for(double v:p.stack)
                        if(Double.isFinite(v) && (!"STACK".equals(kind) || v>=0)) return true;
                    return false;
                case "RELIABILITY": return Double.isFinite(p.value) && Double.isFinite(reliabilityPrediction(p));
                default: return Double.isFinite(p.value);
            }
        }

        public static double reliabilityPrediction(Point p) {
            if(Double.isFinite(p.expected) && p.expected>=0 && p.expected<=1) return p.expected;
            try {
                double x=Double.parseDouble(p.label.substring(p.label.indexOf(':')+1));
                return x>=0 && x<=1 ? x : Double.NaN;
            } catch(NumberFormatException invalid) {
                return Double.NaN;
            }
        }
    }
    public static final class Dashboard {
        public final String page,status,asOfIssue,exactCandidate,candidateKey,dataVersion,sourceVersion,note,snapshotId;
        public final long generatedAt;
        public final List<Panel> panels;
        public Dashboard(String page,String status,String asOfIssue,String exactCandidate,String candidateKey,String dataVersion,String sourceVersion,String note,List<Panel> panels) {
            this(page,status,asOfIssue,exactCandidate,candidateKey,dataVersion,sourceVersion,note,"",System.currentTimeMillis(),panels);
        }
        public Dashboard(String page,String status,String asOfIssue,String exactCandidate,String candidateKey,String dataVersion,String sourceVersion,String note,String snapshotId,long generatedAt,List<Panel> panels) {
            this.page=safe(page);this.status=safe(status);this.asOfIssue=safe(asOfIssue);
            this.exactCandidate=safe(exactCandidate);this.candidateKey=safe(candidateKey);
            this.dataVersion=safe(dataVersion);this.sourceVersion=safe(sourceVersion);this.note=safe(note);
            this.snapshotId=safe(snapshotId);this.generatedAt=generatedAt;this.panels=bounded(panels,40);
        }
    }
    private static String safe(String value) { return value==null?"":value; }
    private static <T> List<T> bounded(List<T> source,int cap) {
        if(source==null||source.isEmpty())return Collections.emptyList();
        if(source.size()>cap)throw new IllegalArgumentException("chart transport exceeds "+cap);
        return Collections.unmodifiableList(new ArrayList<T>(source));
    }
}
