package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.util.*;

/** QF02. Inputs can vary by program. Decision opportunities, measurement
 * scope, positions, budgets and outcome labels must be identical. This
 * module never registers a new route to a real decision. */
final class OpportunityPlanR24 {
    enum Role { DEVELOPMENT, TUNING, CONFIRMATION }
    static final int N=120;
    static final String UNKNOWN="NO_FROZEN_CALIBRATOR";
    static final String CONTRACT="R24_PAIRED_FACTOR_1";
    final String group,first,last,domain,calibration,selection,version,digest;
    final List<String> roster;
    final int position;
    final long registered,budget,begin,end;
    final Role role;
    static void check(boolean ok,String code){
        if(!ok)throw new IllegalArgumentException("R24_OPPORTUNITY_"+code);
    }
    static boolean valid(String id){return id!=null&&!id.isEmpty()&&id.length()<=240;}
    static boolean sha(String s){return Batch2ContractCoreR926.isSha256(s);}
    OpportunityPlanR24(String group,List<String> members,Role role,String first,String last,int position,
                       String domain,String calibration,String selection,String version,long budget,long registered){
        check(valid(group)&&valid(domain)&&valid(calibration)&&valid(selection)&&valid(version)&&role!=null,"SCOPE");
        check(position>=1&&position<=10&&TargetIssueResolver.isValid(first)&&TargetIssueResolver.isValid(last),"KEY");
        check(members!=null&&members.size()==2&&valid(members.get(0))&&valid(members.get(1))&&
                !members.get(0).equals(members.get(1)),"ROSTER");
        check(budget>0&&registered>0,"REGISTRATION");
        this.group=group;this.first=first;this.last=last;this.role=role;
        this.position=position;this.domain=domain;this.calibration=calibration;this.selection=selection;
        this.version=version;this.budget=budget;this.registered=registered;
        roster=Collections.unmodifiableList(new ArrayList<>(members));
        begin=TargetIssueResolver.sequenceOrdinalSU1(first);end=TargetIssueResolver.sequenceOrdinalSU1(last);
        check(begin>0&&end-begin+1==N,"DENOMINATOR");
        digest=HashingSU1.fields(CONTRACT,group,role.name(),first,last,""+position,domain,calibration,selection,
                version,""+budget,""+registered,roster.get(0),roster.get(1));
    }
    static final class Window {
        final long start,through;
        final String owner;
        final Role role;
        Window(long start,long through,Role role,String owner){
            check(start>0&&through>=start&&role!=null&&sha(owner),"EXPOSURE");
            this.start=start;this.through=through;this.role=role;this.owner=owner;
        }
    }
    static final class Cell {
        final String issue,input;
        final long frozen;
        final int actual,mask;
        final boolean selected;
        Cell(String issue,String input,int actual,int mask,boolean selected,long frozen){
            this.issue=issue;this.input=input;this.actual=actual;this.mask=mask;this.selected=selected;this.frozen=frozen;
        }
        boolean hit(){return (mask&(1<<actual))!=0;}
    }
    static final class Audit {
        final String contract,member,calendar,identity,reason;
        final int opportunities,selected,hits,missing;
        final boolean independent=false,canGrant=false;
        Audit(String contract,String member,String calendar,String identity,String reason,int selected,int hits,int missing){
            this.contract=contract;this.member=member;this.calendar=calendar;this.identity=identity;this.reason=reason;
            this.selected=selected;this.hits=hits;this.missing=missing;opportunities=N;
        }
    }
    Audit audit(String member,String program,String ownership,Role claimed,List<Cell> rows,Collection<Window> seen){
        check(roster.contains(member)&&sha(program)&&digest.equals(ownership)&&claimed==role,"OWNERSHIP");
        check(rows!=null&&rows.size()==N&&seen!=null,"CALENDAR");
        int used=0,hits=0,missing=0;
        boolean late=false;
        StringBuilder tape=new StringBuilder(),dates=new StringBuilder(digest);
        for(int i=0;i<N;i++){
            String expected=TargetIssueResolver.fromSequenceOrdinalSU1(begin+i);
            Cell row=rows.get(i);
            if(row==null){missing++;tape.append('|').append(expected).append("/MISSING");continue;}
            check(expected.equals(row.issue)&&sha(row.input)&&row.actual>=0&&row.actual<10&&
                    row.mask>0&&row.mask<1024&&Integer.bitCount(row.mask)==3,"ROW");
            dates.append('|').append(expected).append('/').append(row.actual);
            tape.append('|').append(expected).append('/').append(row.input).append('/').append(row.mask)
                    .append('/').append(row.selected).append('/').append(row.frozen);
            if(row.selected){used++;if(row.hit())hits++;}
            late|=row.frozen<=registered;
        }
        String calendar=HashingSU1.text(dates.toString());
        String id=HashingSU1.fields(member,program,digest,calendar,tape.toString());
        String reason=missing>0?"INCOMPLETE_CALENDAR":"DEVELOPMENT_ONLY";
        if(missing==0&&role==Role.CONFIRMATION){
            reason=late?"REGISTRATION_NOT_BEFORE_FREEZE":UNKNOWN.equals(calibration)?"CALIBRATION_UNPROVEN":
                    used<FrequencyQualityFrontierR930.MINIMUM_FUTURE_ISSUES?"ACTUAL_SUPPORT_TOO_SMALL":
                    "REQUIRES_ORIGINAL_QUALIFICATION_OWNER";
            for(Window w:seen){
                if(w.start>end||w.through<begin)continue;
                if(w.role==Role.CONFIRMATION&&id.equals(w.owner)&&w.start==begin&&w.through==end)continue;
                reason="EXPOSED_OPPORTUNITY";break;
            }
        }
        return new Audit(digest,member,calendar,id,reason,used,hits,missing);
    }
    String together(Collection<Audit> results){
        Map<String,Audit> members=new TreeMap<>();
        for(Audit a:results)check(a!=null&&digest.equals(a.contract)&&a.missing==0&&members.put(a.member,a)==null,"POINT_OR_COVERAGE");
        check(members.keySet().equals(new HashSet<>(roster)),"FROZEN_ROSTER");
        Audit a=members.get(roster.get(0)),b=members.get(roster.get(1));
        check(a.calendar.equals(b.calendar),"OPPORTUNITIES_OR_VERSION");
        check(role==Role.DEVELOPMENT&&a.reason.equals("DEVELOPMENT_ONLY")&&b.reason.equals(a.reason),"ROLE");
        return HashingSU1.fields(digest,a.calendar,a.identity,b.identity);
    }
}
