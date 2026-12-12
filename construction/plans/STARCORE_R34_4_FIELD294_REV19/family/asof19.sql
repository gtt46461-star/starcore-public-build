-- Reference only. Bind values to a verified append-only change feed in an isolated read snapshot.
-- Predicate on event availability and publication order, not a mutable row's last known state.
WITH visible AS (
  SELECT x.*
  FROM changes x
  WHERE x.scope=:scope AND x.kind=:kind
    AND x.source_issue BETWEEN :lower AND :upper
    AND x.available_issue<=:upper AND x.seq<=:cut
    AND NOT EXISTS (
      SELECT 1 FROM changes newer
      WHERE newer.scope=x.scope AND newer.kind=x.kind AND newer.subject=x.subject
        AND newer.seq>x.seq AND newer.seq<=:cut AND newer.available_issue<=:upper
    )
)
SELECT COUNT(*) FROM visible
WHERE family=:family
  AND ((kind='ACTION' AND state IN ('NO_OP','UNCONFIRMED'))
    OR (kind='CANDIDATE' AND state='AVAILABLE'));
