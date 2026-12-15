package com.ethk3.novaonepro.strategyv2;

/** The score is bound to the action actually frozen, not just to a row
 * with the same date. The early single-field encoding is handled explicitly. */
final class Su1LiveScoreR24 {
    private static final String RAW="RAW_K3_HEX=";
    private Su1LiveScoreR24(){}
    private static String key(int position,int mask){
        if(position<1||position>10||(mask&~1023)!=0||Integer.bitCount(mask)!=3)
            throw new IllegalArgumentException("SU1_LIVE_ACTION");
        return "POS="+position+"|MASK="+mask+'|'+RAW;
    }
    static String encode(int position,int mask,double p){
        if(!Double.isFinite(p)||p<0||p>1)throw new IllegalArgumentException("SU1_LIVE_MASS");
        return key(position,mask)+Double.toHexString(p);
    }
    static double read(String detail,int position,int mask){
        String exact=key(position,mask);
        if(detail==null||detail.length()>80)throw new IllegalArgumentException("SU1_LIVE_DETAIL");
        String mass;
        if(detail.startsWith(exact))mass=detail.substring(exact.length());
        else if(detail.startsWith(RAW))mass=detail.substring(RAW.length());
        else throw new IllegalArgumentException("SU1_LIVE_BINDING");
        double raw=Double.parseDouble(mass);
        if(!Double.isFinite(raw)||raw<0||raw>1||!Double.toHexString(raw).equals(mass))
            throw new IllegalArgumentException("SU1_LIVE_ENCODING");
        return raw;
    }
}
