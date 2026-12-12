package com.ethk3.novaonepro.r952;
public class PostSqlR24 {
    public static void main(String[] args){
        System.out.println(PostQueueR24.DDL);
        for(int i=0;i<8;i++)System.out.println(PostQueueR24.query(i,false));
    }
}
