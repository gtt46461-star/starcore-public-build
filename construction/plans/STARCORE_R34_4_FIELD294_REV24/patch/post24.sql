-- Read-only scheduling projection. Run under a pinned read snapshot.
-- Bind :now to the validated scheduling clock. wake_after is a retry time, never an open time.
-- The application must revalidate every selected obligation in its original fenced transaction.
WITH ready AS (
 SELECT p.target_issue AS target,p.candidate_id AS candidate,t.settlement_hash AS terminal,
        CASE WHEN d.issue IS NULL OR d.dirty<>0 OR d.open_time<=0 THEN 'WAIT_SOURCE'
             WHEN p.captured_at<=0 OR p.captured_at>=d.open_time OR p.captured_at>=t.completed_at
                THEN 'RECHECK_REJECTION'
             WHEN d.open_time-p.captured_at<5000 THEN 'RESEARCH_ONLY_RECHECK'
             ELSE 'RECHECK_ORIGINAL_PROOF' END AS reason
 FROM r952_candidate_predraw p
 JOIN v57_settlement_task_r36 t ON t.target_issue=p.target_issue
 LEFT JOIN draw_dependency_source_cp12 d ON d.issue=p.target_issue
 LEFT JOIN r24_post_retry r ON r.target=p.target_issue AND r.candidate=p.candidate_id
     AND r.terminal=t.settlement_hash
 WHERE p.settled=0 AND p.proof_error='' AND t.status='COMPLETED' AND t.completed_at>0
   AND length(t.settlement_hash)=64
   AND (r.target IS NULL OR (r.state='RETRY' AND r.wake_after<=:now))
)
SELECT target,candidate,terminal,reason FROM ready
ORDER BY CASE reason WHEN 'WAIT_SOURCE' THEN 1 ELSE 0 END,target,candidate LIMIT 1;
