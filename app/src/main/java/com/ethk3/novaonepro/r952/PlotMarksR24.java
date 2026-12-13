package com.ethk3.novaonepro.r952;

import static com.ethk3.novaonepro.ResearchVisualDataR82.MAX_POINTS;

/** Coordinates of the actual data primitives. Axes, grids, explanatory icons and gaps never enter. */
final class PlotMarksR24 {
    private final float[] boxes;
    private final int[] identifiers;
    int size;
    PlotMarksR24(int maximum) {
        int limit=Math.min(MAX_POINTS*12,Math.max(1,maximum));
        boxes=new float[limit*4];
        identifiers=new int[limit];
    }
    void point(int i,int component,float x,float y,float radius) {
        box(i,component,x-radius,y-radius,x+radius,y+radius);
    }
    void box(int i,int component,float x0,float y0,float x1,float y1) {
        if(size>=identifiers.length || !(x1>x0 && y1>y0)) throw new IllegalArgumentException("mark bounds");
        identifiers[size]=i*16+component;
        int k=4*size++;
        boxes[k]=x0;boxes[k+1]=y0;boxes[k+2]=x1;boxes[k+3]=y1;
    }
    int countVisible(int l,int t,int r,int b) {
        if(r<=l||b<=t)return 0;
        int n=0;
        for(int k=0;k<size*4;k+=4)if(boxes[k]<r&&boxes[k+2]>l&&boxes[k+1]<b&&boxes[k+3]>t)n++;
        return n;
    }
    int closest(float x,float y,float radius) {
        int chosen=-1;
        float best=radius*radius;
        for(int k=0;k<size*4;k+=4) {
            float dx=x-(boxes[k]+boxes[k+2])*0.5f,dy=y-(boxes[k+1]+boxes[k+3])*0.5f;
            float d=dx*dx+dy*dy;
            if(d<=best){chosen=identifiers[k/4];best=d;}
        }
        return chosen;
    }
}
