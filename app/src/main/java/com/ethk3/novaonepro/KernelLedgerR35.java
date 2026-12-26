package com.ethk3.novaonepro;

import android.database.sqlite.SQLiteDatabase;

/** Observed executions only. The original full policy remains the sole model/receipt key. */
public final class KernelLedgerR35 {
    private KernelLedgerR35(){}
    public static final String USE="r35_kernel_execution",FIRST="r35_kernel_first",OFFER="r35_graph_offer";
    private static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("KERNEL_EXECUTION",new String[]{
        "CREATE TABLE "+USE+"(campaign TEXT NOT NULL,policy TEXT NOT NULL,slot INTEGER NOT NULL,"
        +"snapshot TEXT NOT NULL,source_through INTEGER NOT NULL,abi TEXT NOT NULL,parent TEXT NOT NULL,"
        +"member TEXT NOT NULL,kind TEXT NOT NULL,role TEXT NOT NULL,member_count INTEGER NOT NULL,"
        +"topology TEXT NOT NULL,kernel TEXT NOT NULL,graph TEXT NOT NULL,law TEXT NOT NULL,"
        +"initialization TEXT NOT NULL,parameters TEXT NOT NULL,outer_policy TEXT NOT NULL,"
        +"initial_state TEXT NOT NULL,issue INTEGER NOT NULL,member_p BLOB NOT NULL,pooled_p TEXT NOT NULL,"
        +"position INTEGER NOT NULL,mask INTEGER NOT NULL,act INTEGER NOT NULL,next_state TEXT NOT NULL,"
        +"checkpoint TEXT NOT NULL,step INTEGER NOT NULL,checkpoint_state TEXT NOT NULL,"
        +"result TEXT NOT NULL,PRIMARY KEY(campaign,policy,slot),"
        +"CHECK(member_count>0 AND slot>=0 AND slot<member_count AND length(member_p)=400 AND step>0 "
        +"AND act IN(0,1) AND position BETWEEN 1 AND 10 AND mask BETWEEN 1 AND 1023))",
        "CREATE INDEX r35_kernel_roles ON "+USE+"(kernel,snapshot,role,policy)",
        "CREATE INDEX r35_kernel_served ON "+USE+"(topology,result,member_count,source_through)",
        "CREATE TABLE "+FIRST+"(topology TEXT PRIMARY KEY NOT NULL,campaign TEXT NOT NULL,policy TEXT NOT NULL,"
        +"slot INTEGER NOT NULL,kernel TEXT NOT NULL,checkpoint TEXT NOT NULL,"
        +"FOREIGN KEY(campaign,policy,slot) REFERENCES "+USE+"(campaign,policy,slot))",
        "CREATE TABLE "+OFFER+"(snapshot TEXT NOT NULL,abi TEXT NOT NULL,family TEXT NOT NULL,variant INTEGER NOT NULL,"
        +"campaign TEXT NOT NULL,parent TEXT NOT NULL,policy TEXT NOT NULL,topology TEXT NOT NULL,"
        +"source_through INTEGER NOT NULL,last_trained INTEGER NOT NULL,previous_offer INTEGER NOT NULL,chosen INTEGER NOT NULL,reason TEXT NOT NULL,"
        +"PRIMARY KEY(snapshot,abi,family,variant),CHECK(variant IN(1,2) AND chosen IN(0,1)))",
        "CREATE UNIQUE INDEX r35_graph_seat ON "+OFFER+"(snapshot,abi,family) WHERE chosen=1",
        "CREATE INDEX r35_graph_prior ON "+OFFER+"(topology,chosen,source_through)",
        "CREATE INDEX r35_graph_queue ON "+OFFER+"(campaign,policy,chosen)"},
        AdditiveDomainR35.appendOnly(USE,"campaign=NEW.campaign AND policy=NEW.policy AND slot=NEW.slot"),
        AdditiveDomainR35.appendOnly(FIRST,"topology=NEW.topology"),
        AdditiveDomainR35.appendOnly(OFFER,"snapshot=NEW.snapshot AND abi=NEW.abi AND family=NEW.family AND variant=NEW.variant"));
    public static void ensure(SQLiteDatabase db){DOMAIN.ensure(db);}
    public static void require(SQLiteDatabase db){DOMAIN.require(db);}
}
