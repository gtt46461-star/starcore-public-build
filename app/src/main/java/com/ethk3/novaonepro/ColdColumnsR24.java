package com.ethk3.novaonepro;

import java.util.*;
import java.util.regex.*;

/** Fold the original column declarations into CREATE only on a pristine db.
 * Unknown syntax falls through to the ordinary migration. First declaration
 * wins, in insertion order, exactly like the legacy case-insensitive check. */
final class ColdColumnsR24 {
    private static final Pattern NAME=Pattern.compile("[a-zA-Z_][a-zA-Z_0-9]*");
    private static final Pattern SIMPLE=Pattern.compile(
            "(?i)[a-z_][a-z_0-9]* +(TEXT|REAL|BLOB|INTEGER|NUMERIC)(?: +DEFAULT +(?:-?[0-9]+(?:\\.[0-9]+)?|'[^',()]*'|NULL))?");
    private static final Pattern UNIQUE=Pattern.compile("(?i),\\s*UNIQUE\\s*\\([a-z_0-9, ]+\\)\\s*$");
    private final Map<String,LinkedHashMap<String,String>> plans=new HashMap<>();
    private final Set<String> fallback=new HashSet<>();
    boolean collecting=true;

    void add(String table,String column,String definition){
        if(column==null||!NAME.matcher(column).matches()||!SIMPLE.matcher(definition).matches()){
            fallback.add(table);return;
        }
        LinkedHashMap<String,String> plan=plans.get(table);
        if(plan==null){plan=new LinkedHashMap<>();plans.put(table,plan);}
        String key=column.toLowerCase(Locale.ROOT);
        if(!plan.containsKey(key))plan.put(key,definition);
    }
    String expand(String table,String base){
        Map<String,String> plan=plans.get(table);
        if(collecting||plan==null||fallback.contains(table)||!NAME.matcher(table).matches())return base;
        Matcher unique=UNIQUE.matcher(base);int at=unique.find()?unique.start():base.length();
        String fields=base.substring(0,at);
        if(fields.indexOf('(')>=0||fields.indexOf(')')>=0||fields.indexOf('\'')>=0)return base;
        Set<String> names=new HashSet<>();
        for(String item:fields.split(",",-1)){
            String column=item.trim();int split=column.indexOf(' ');
            if(split<=0||!NAME.matcher(column.substring(0,split)).matches())return base;
            if(!names.add(column.substring(0,split).toLowerCase(Locale.ROOT)))return base;
        }
        StringBuilder result=new StringBuilder(fields);
        for(Map.Entry<String,String> e:plan.entrySet()){
            if(names.add(e.getKey()))result.append(", ").append(e.getValue());
        }
        return result.append(base.substring(at)).toString();
    }
}
