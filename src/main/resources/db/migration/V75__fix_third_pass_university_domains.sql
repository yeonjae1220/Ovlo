-- ============================================================================
-- V75: V74 뒤에도 도메인을 못 찾은 학교 재조사(3차) 결과 반영
-- ----------------------------------------------------------------------------
-- 2026-11-30: V74 재조사에서 NOTFOUND 로 남은 178곳 중 공용 도메인(말레이시아 IPG moe.edu.my,
-- 사우디 tvtc.gov.sa·rcjy.edu.sa) 35곳을 뺀 143곳을 공식 사이트·ROR·위키백과로 다시 조사했다.
-- 새 도메인은 학교 것임을 확인하고(공식 사이트·ROR 공식 링크·사이트에 적힌 메일 주소),
-- 공개 DNS(8.8.8.8·1.1.1.1) 둘 다에서 MX 가 응답하는 것만 쓴다(다시 확인함). 대상 행은 운영에서 리포트 0.
--   1) 대표 도메인 교체 9건: 새 도메인을 다른 행이 쓰지 않을 때만(V72·V74 와 같은 조건).
--      티에스대 7522 는 옛 도메인 univ-thies.sn 에도 MX 가 있어 추가 도메인으로 남긴다.
--   2) 교명 변경 7건: 옛 영문명은 별칭으로 남긴다. 같은 이름이 있으면 건너뛴다.
--      대만 아시아대는 일본 Asia University(4861)와 이름이 겹쳐 'Asia University (Taiwan)'.
--   3) 이미 있는 후속 학교 아래로 숨김 1건: Johnson C Smith Theological Seminary → ITC(9795).
--   4) 문을 닫은 1곳: 연변과학기술대학(2021년 운영 중단) → inactive_reason = 'CLOSED'.
-- 뺀 것: 인수 근거가 검색 요약뿐인 2563 상하이 오우화, 이름 변경을 확인하지 못한 5146 Nara University of Commerce,
--   MX 는 있지만 학교 것임을 확인하지 못한 도메인(bcuc.com·unum.mx·iufs.ru·eu.rs·nairobitti.ac.ke).
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름은 이 파일의 old 값으로, 이 파일이 넣은 source='migration' 별칭·추가 도메인 삭제,
--   3) 행 canonical_id = NULL, 4) 행 inactive_reason = NULL.
-- ============================================================================

-- ── 1. 대표 도메인 교체 ────────────────────────────────────────────────────────
WITH domain_fix (id, country_code, old_domain, new_domain) AS (
    VALUES
    (1311::bigint, 'AF', 'rihs.edu.af', 'ru.edu.af'),
    (2796, 'CD', NULL, 'um.ac.cd'),
    (2591, 'CN', 'swsm.cn', 'ccibe.edu.cn'),
    (5941, 'MY', 'klmu.edu.my', 'klmuc.edu.my'),
    (7522, 'SN', 'univ-thies.sn', 'uidt.sn'),
    (7902, 'SY', 'siust.edu.sy', 'spu.edu.sy'),
    (7980, 'TW', 'thmu.edu.tw', 'asia.edu.tw'),
    (9562, 'US', 'btc.ctc.edu', 'btc.edu'),
    (8587, 'VN', 'ktkt-haiduong.edu.vn', 'uhd.edu.vn')
)
UPDATE global_universities g
SET domain = f.new_domain
FROM domain_fix f
WHERE g.id = f.id
  AND g.country_code = f.country_code
  AND g.canonical_id IS NULL
  AND g.inactive_reason IS NULL
  AND ((f.old_domain IS NULL AND g.domain IS NULL) OR lower(g.domain) = f.old_domain)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.id <> g.id AND lower(x.domain) = f.new_domain)
  AND NOT EXISTS (SELECT 1 FROM global_university_domains d WHERE d.global_univ_id <> g.id AND d.domain = f.new_domain);

-- 1-a. 티에스대: 옛 도메인 univ-thies.sn 도 메일을 받는다(Google MX) → 추가 도메인
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT g.id, 'univ-thies.sn', 'migration'
FROM global_universities g
WHERE g.id = 7522 AND g.country_code = 'SN' AND lower(g.domain) = 'uidt.sn' AND g.canonical_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = 'univ-thies.sn')
  AND NOT EXISTS (SELECT 1 FROM global_university_domains d WHERE d.domain = 'univ-thies.sn' AND d.global_univ_id <> g.id)
ON CONFLICT (global_univ_id, domain) DO NOTHING;

-- ── 2. 교명 변경(옛 이름은 별칭으로) ───────────────────────────────────────────
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (1311::bigint, 'AF', 'Rana Institute of Higher Education', 'Rana University'),
    (2591, 'CN', 'Chongqing Normal University Foreign Trade and Business College', 'Chongqing College of International Business and Economics'),
    (5941, 'MY', 'Kuala Lumpur Metropolitan University', 'Kuala Lumpur Metropolitan University College'),
    (7522, 'SN', 'Université de Thiès', 'Université Iba Der Thiam de Thiès'),
    (7902, 'SY', 'Syrian International Private University for Science & Technology', 'Syrian Private University'),
    (7980, 'TW', 'TaiChung Healthcare and Management University', 'Asia University (Taiwan)'),
    (8587, 'VN', 'Hai Duong University of Economics and Technology', 'University of Hai Duong')
), renamed AS (
    UPDATE global_universities g
    SET name_en = r.new_name
    FROM name_fix r
    WHERE g.id = r.id
      AND g.country_code = r.country_code
      AND g.name_en = r.old_name
      AND g.canonical_id IS NULL
      AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.name_en = r.new_name)
    RETURNING g.id, r.old_name
)
INSERT INTO global_university_aliases (global_univ_id, alias, source)
SELECT id, old_name, 'migration' FROM renamed
ON CONFLICT (global_univ_id, alias) DO NOTHING;

-- ── 3. 이미 있는 후속 학교 아래로 숨김 ─────────────────────────────────────────
WITH dup (hidden_id, country_code, hidden_name, canonical_id) AS (
    VALUES
    (9797::bigint, 'US', 'Johnson C Smith Theological Seminary *', 9795::bigint)
)
UPDATE global_universities h
SET canonical_id = c.id
FROM dup
JOIN global_universities c ON c.id = dup.canonical_id AND c.canonical_id IS NULL AND c.inactive_reason IS NULL
WHERE h.id = dup.hidden_id
  AND h.country_code = dup.country_code
  AND c.country_code = dup.country_code
  AND h.name_en = dup.hidden_name
  AND h.canonical_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = h.id)   -- 한 단계만
  AND NOT EXISTS (SELECT 1 FROM university_report r WHERE r.global_univ_id = h.id);  -- 리포트가 있으면 숨기지 않는다

-- ── 4. 문을 닫은 학교 ──────────────────────────────────────────────────────────
WITH closed (id, country_code, name_en, domain) AS (
    VALUES
    (2669::bigint, 'CN', 'Yanbian University of Science and Technology', 'ybust.edu.cn')
)
UPDATE global_universities g
SET inactive_reason = 'CLOSED'
FROM closed c
WHERE g.id = c.id
  AND g.country_code = c.country_code
  AND g.name_en = c.name_en
  AND lower(g.domain) IS NOT DISTINCT FROM c.domain
  AND g.inactive_reason IS NULL
  AND g.canonical_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM global_universities k WHERE k.canonical_id = g.id)
  AND NOT EXISTS (SELECT 1 FROM university_report r WHERE r.global_univ_id = g.id);
