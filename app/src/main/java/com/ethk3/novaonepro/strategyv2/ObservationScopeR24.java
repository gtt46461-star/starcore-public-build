package com.ethk3.novaonepro.strategyv2;

/**
 * Researchers may consume an original observation, never a confirmation
 * seat or either of its registered names. The first publication is made at
 * step six. An incumbent keeps that reason across later step-nine rosters.
 * A retired row stays eligible as a historical observation only.
 */
final class ObservationScopeR24 {
    private ObservationScopeR24(){}

    static final String FIRST="INITIAL_H_SELECT_G", NEXT="EXPLORATION_H_SELECT_G",
            LEFT="LEFT_EXPLORATION_G";

    private static String generated(String prefix){
        // Compare a round-tripped integer rather than accepting G1junk, a
        // sign, a leading zero or the saturated result of a huge cast.
        String suffix="substr(s.reason,"+(prefix.length()+1)+")";
        String gen="CAST("+suffix+" AS INTEGER)";
        return "(typeof(s.reason)='text' AND "+gen+" BETWEEN 0 AND 2147483647"+
                " AND s.reason=('"+prefix+"'||"+gen+") COLLATE BINARY)";
    }

    // Only stage identifiers are shared. Each reader checks content,
    // chronology, role-specific seals and its own input cursor afterwards.
    static final String ONLY=
            " AND ((s.status='OBSERVE_REPAIR1' AND ("+generated(FIRST)+" OR "+generated(NEXT)+"))"+
            " OR (s.status='OBSERVE_REPAIR1_RETIRED' AND "+generated(LEFT)+"))"+
            " AND NOT EXISTS(SELECT 1 FROM r27_eprocess e WHERE e.policy_hash IN (s.policy_hash,s.base_policy))";
}
