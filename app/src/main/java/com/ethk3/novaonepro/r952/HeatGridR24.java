package com.ethk3.novaonepro.r952;

/** Coordinates in pixels, global row-major indices, half-open rectangles including no gap. */
public final class HeatGridR24 {
    public final int columns, rows, page, pages, start, end, capacity, pitch, left, top, side;
    private final int count;
    public HeatGridR24(int width,int height,float density,int columns,int count,int requested) {
        if (columns<1 || columns>120 || count<1 || count>120 || columns>count ||
                !Float.isFinite(density) || density<=0) throw new IllegalArgumentException("heat geometry");
        this.columns=columns;
        this.count=count;
        rows=(count+columns-1)/columns;
        left=Math.round(64*density);
        top=Math.round(38*density);
        int available=width-left-Math.round(10*density);
        pitch=Math.max(1,Math.round(28*density));
        capacity=Math.min(columns,Math.max(0,available/pitch));
        pages=capacity==0 ? 0 : (columns+capacity-1)/capacity;
        page=Math.max(0,Math.min(requested,pages-1));
        start=page*capacity;
        end=Math.min(columns,start+capacity);
        side=capacity==0 || height<top+rows*pitch+Math.round(22*density) ?
                0 : Math.max(0,pitch-Math.max(1,Math.round(2*density)));
    }
    public int x(int index) { return left+(index%columns-start)*pitch; }
    public int y(int index) { return top+(index/columns)*pitch; }
    public int hit(float x,float y) {
        if(side<=0 || !Float.isFinite(x) || !Float.isFinite(y) || x<left || y<top ||
                x>=left+(end-start)*pitch || y>=top+rows*pitch) return -1;
        int i=(int)((y-top)/pitch)*columns+start+(int)((x-left)/pitch);
        return i<count && x>=x(i) && y>=y(i) && x<x(i)+side && y<y(i)+side ? i : -1;
    }
}
