-- ============================================================================
-- V68: 대학 카탈로그 잔여 오류 정리 — 죽은 도메인, 남의 도메인, 같은 학교 중복, www 접두, 국가 표기
-- ----------------------------------------------------------------------------
-- 2026-11-29 운영 실측 + 공개 DNS(1.1.1.1·8.8.8.8) MX 조회 + 학교 웹사이트 확인.
--   1) 대표 도메인 교정 16건
--      - 국내 5곳: 옛 도메인은 MX 가 없고(메일을 못 받음) 같은 웹 서버를 쓰는 새 도메인은 MX 가 있다.
--        초당대 chodang→cdu, 동신대 dongshinu→dsu, 동양미래대 dytc→dongyang(+dmu 추가 도메인),
--        한국전통문화대 nuch→knuh, 화성의과학대(옛 신경대) sgu→hsmu.
--        sgu.ac.kr 은 지금 신경주대학교 사이트라 그대로 두면 남의 학교 메일로 인증된다.
--      - 아르헨티나 1492(Fundación Cardenal Pironio): 다른 학교(1491)의 iucbc.edu.ar 을 쓰고 있었다 → 자기 웹사이트 eut.edu.ar.
--      - 미국 10곳: 도메인에 'www.' 접두가 붙어 학생 메일과 맞지 않았다. Otero 는 교명 변경(2021)으로 otero.edu.
--      옛 도메인은 메일을 받지 않으므로 추가 도메인으로 남기지 않는다(V65 와 같은 기준).
--   2) 교명 변경 3곳: 옛 영문명은 별칭(V39)으로 남겨 옛 이름 검색이 이어진다.
--   3) 같은 학교 중복 5쌍을 canonical_id 로 숨긴다(V40 과 같은 방식, 행·참조는 그대로).
--      부산여자대학교 → 신라대(1997 교명 변경), Antalya International → Antalya Bilim(2015 교명 변경),
--      'Institut privé d''enseignement supérieur' → INSEAD, Inteli 두 행, Ondokuz Mayıs 두 행.
--      숨기는 행은 운영 실측에서 회원·리포트·인증 0, 교환대학 행만 1개씩이다.
--   4) 국가 표기 통일: KR country '대한민국'→'한국'(246행 중 2행), country_en 'South Korea'→'Korea, Republic of',
--      VN country_en 'Vietnam'→'Viet Nam'(51행 중 2행).
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름은 이 파일의 old 값으로, source='migration' 별칭·추가 도메인(dmu.ac.kr) 삭제,
--   숨긴 5행 canonical_id = NULL.
-- ============================================================================

-- ── 1. 대표 도메인 교정 ───────────────────────────────────────────────────────
WITH domain_fix (id, country_code, old_domain, new_domain, new_website) AS (
    VALUES
    (5522::bigint, 'KR', 'chodang.ac.kr',      'cdu.ac.kr',       'https://www.cdu.ac.kr'),
    (5551,         'KR', 'dongshinu.ac.kr',    'dsu.ac.kr',       'https://www.dsu.ac.kr'),
    (5553,         'KR', 'dytc.ac.kr',         'dongyang.ac.kr',  'https://www.dongyang.ac.kr'),
    (5658,         'KR', 'nuch.ac.kr',         'knuh.ac.kr',      'https://www.knuh.ac.kr'),
    (5723,         'KR', 'sgu.ac.kr',          'hsmu.ac.kr',      'https://www.hsmu.ac.kr'),
    (1492,         'AR', 'iucbc.edu.ar',       'eut.edu.ar',      NULL),
    (8914,         'US', 'www.ojc.edu',        'otero.edu',       'https://www.otero.edu'),
    (8776,         'US', 'www.eacc.edu',       'eacc.edu',        NULL),
    (8822,         'US', 'www.cuesta.edu',     'cuesta.edu',      NULL),
    (8980,         'US', 'www.clcillinois.edu','clcillinois.edu', NULL),
    (9149,         'US', 'www.clcmn.edu',      'clcmn.edu',       NULL),
    (9263,         'US', 'www.sunyacc.edu',    'sunyacc.edu',     NULL),
    (9303,         'US', 'www.sunybroome.edu', 'sunybroome.edu',  NULL),
    (9307,         'US', 'www.sunyulster.edu', 'sunyulster.edu',  NULL),
    (9445,         'US', 'www.fdtc.edu',       'fdtc.edu',        NULL),
    (9529,         'US', 'www.tjc.edu',        'tjc.edu',         NULL)
)
UPDATE global_universities g
SET domain = f.new_domain,
    website = COALESCE(f.new_website, g.website)
FROM domain_fix f
WHERE g.id = f.id
  AND g.country_code = f.country_code
  AND lower(g.domain) = f.old_domain
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = f.new_domain);

-- 동양미래대는 dmu.ac.kr 도 같은 웹 서버·메일을 쓴다(학교 사이트가 /sites/dmu 로 이동).
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT id, 'dmu.ac.kr', 'migration' FROM global_universities
WHERE id = 5553 AND country_code = 'KR' AND lower(domain) = 'dongyang.ac.kr'
ON CONFLICT (global_univ_id, domain) DO NOTHING;

-- ── 2. 교명 변경 ─────────────────────────────────────────────────────────────
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (5553::bigint, 'KR', 'Dong Yang University of Technology', 'Dongyang Mirae University'),
    (5723,         'KR', 'Shingyeong University',              'Hwasung Medi-Science University'),
    (8914,         'US', 'Otero Junior College',               'Otero College')
),
renamed AS (
    UPDATE global_universities g
    SET name_en = r.new_name
    FROM name_fix r
    WHERE g.id = r.id
      AND g.country_code = r.country_code
      AND g.name_en = r.old_name
      AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.name_en = r.new_name)
    RETURNING g.id, r.old_name
)
INSERT INTO global_university_aliases (global_univ_id, alias, source)
SELECT id, old_name, 'migration' FROM renamed
ON CONFLICT (global_univ_id, alias) DO NOTHING;

-- ── 3. 같은 학교 중복 숨김 ────────────────────────────────────────────────────
WITH dup (hidden_id, hidden_name, canonical_id, canonical_name) AS (
    VALUES
    (5688::bigint, 'Pusan Women''s University',                 5700::bigint, 'Silla University'),
    (8720,         'Antalya International University',          8199,         'Antalya Bilim University'),
    (9921,         'Institut privé d''enseignement supérieur',  9839,         'INSEAD'),
    (10033,        'Inteli',                                    10126,        'Instituto de Tecnologia e Liderança - Inteli'),
    (8175,         'Ondokuz Mayis University Samsun',           9972,         'Ondokuz Mayıs University')
)
UPDATE global_universities h
SET canonical_id = c.id
FROM dup
JOIN global_universities c
  ON c.id = dup.canonical_id AND c.name_en = dup.canonical_name AND c.canonical_id IS NULL
WHERE h.id = dup.hidden_id
  AND h.name_en = dup.hidden_name
  AND h.canonical_id IS NULL
  AND h.country_code = c.country_code
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = h.id); -- 한 단계만

-- ── 4. 국가 표기 통일 ─────────────────────────────────────────────────────────
UPDATE global_universities SET country = '한국'
WHERE country_code = 'KR' AND country = '대한민국';

UPDATE global_universities SET country_en = 'Korea, Republic of'
WHERE country_code = 'KR' AND country_en = 'South Korea';

UPDATE global_universities SET country_en = 'Viet Nam'
WHERE country_code = 'VN' AND country_en = 'Vietnam';
