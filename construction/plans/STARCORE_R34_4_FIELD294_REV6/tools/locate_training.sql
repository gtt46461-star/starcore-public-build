-- Run read-only on a verified copy. Original task identities and successor states are separate.
SELECT f.task_id AS failed_task, f.candidate_id, f.target_issue, f.last_error,
       c.state AS candidate_state, f.input_hash, i.row_count AS declared_input_rows,
       i.byte_count AS declared_input_bytes, i.relative_path, r.recovery_id,
       r.successor_task_id, s.status AS successor_state, s.attempt_count AS successor_attempts
FROM v57_research_task_r967 AS f
LEFT JOIN r952_candidate AS c ON c.candidate_id = f.candidate_id
LEFT JOIN research_training_input_v2 AS i ON i.input_hash = f.input_hash
LEFT JOIN research_training_recovery_r343 AS r ON r.failed_task_id = f.task_id
LEFT JOIN v57_research_task_r967 AS s ON s.task_id = r.successor_task_id
WHERE f.kind = 'TRAIN_CANDIDATE' AND f.status = 'FAILED_TERMINAL'
ORDER BY f.target_issue, f.task_id;
