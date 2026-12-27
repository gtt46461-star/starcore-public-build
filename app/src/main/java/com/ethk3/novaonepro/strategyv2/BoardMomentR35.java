package com.ethk3.novaonepro.strategyv2;

/** One weighted sample of the four movement axes, optionally extended by two
 * scale axes. The destination is the lower triangle. Preserve the original
 * multiply order (weight * xi) * xj and never combine cells or paid draws. */
final class BoardMomentR35 {
    private BoardMomentR35() {}

    static void add4(double[] g,double[] r,double w,double y,
                     double x0,double x1,double x2,double x3) {
        double a=w*x0, b=w*x1, c=w*x2, d=w*x3;
        r[0]+=a*y; g[0]+=a*x0;
        r[1]+=b*y; g[4]+=b*x0; g[5]+=b*x1;
        r[2]+=c*y; g[8]+=c*x0; g[9]+=c*x1; g[10]+=c*x2;
        r[3]+=d*y; g[12]+=d*x0; g[13]+=d*x1; g[14]+=d*x2; g[15]+=d*x3;
    }

    static void add6(double[] g,double[] r,double w,double y,double[] x,int at) {
        double x0=x[at], x1=x[at+1], x2=x[at+2], x3=x[at+3], x4=x[at+4], x5=x[at+5];
        double a=w*x0, b=w*x1, c=w*x2, d=w*x3, e=w*x4, f=w*x5;
        r[0]+=a*y; g[0]+=a*x0;
        r[1]+=b*y; g[6]+=b*x0; g[7]+=b*x1;
        r[2]+=c*y; g[12]+=c*x0; g[13]+=c*x1; g[14]+=c*x2;
        r[3]+=d*y; g[18]+=d*x0; g[19]+=d*x1; g[20]+=d*x2; g[21]+=d*x3;
        r[4]+=e*y; g[24]+=e*x0; g[25]+=e*x1; g[26]+=e*x2; g[27]+=e*x3; g[28]+=e*x4;
        r[5]+=f*y; g[30]+=f*x0; g[31]+=f*x1; g[32]+=f*x2; g[33]+=f*x3; g[34]+=f*x4; g[35]+=f*x5;
    }

    static double dot(double[] x,int at,double[] beta) {
        // The leading +0 also preserves the signed-zero behavior of the old reduction.
        double z=0.+x[at]*beta[0]+x[at+1]*beta[1]+x[at+2]*beta[2]+x[at+3]*beta[3];
        return beta.length==4?z:z+x[at+4]*beta[4]+x[at+5]*beta[5];
    }
}
