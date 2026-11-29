-- ============================================================================
-- V69: 리포트가 있는 대학의 없는 이메일 도메인 교정 + 남의 학교 도메인을 쓰던 중복 행 정리
-- ----------------------------------------------------------------------------
-- 2026-11-29 운영 감사: 리포트가 붙은 대학 23곳의 대표 도메인이 DNS 에 아예 없었다(NXDOMAIN — 옛 도메인,
-- 오타, 폐지된 .yu 국가 도메인 등). 그 학교 학생은 학교 메일로 인증할 수 없었다.
-- 새 도메인은 공개 DNS(1.1.1.1·8.8.8.8)에서 MX 가 응답하는 것만 골랐다. 옛 도메인은 DNS 에 없으므로 남기지 않는다.
--   - 교명이 바뀐 곳은 영문명도 현재 이름으로 바꾸고 옛 이름은 별칭(V39)으로 남긴다.
--   - 볼리비아 가톨릭대 코차밤바 캠퍼스(1815)는 학교 공용 메일 ucb.edu.bo 를 라파스 캠퍼스(1816)와 함께 쓴다
--     (같은 도메인이 둘이면 인증 단계에서 본교를 고른다 — UniversityEmailResolutionService AMBIGUOUS).
--   - 쿠어 응용과학대: 리포트가 있는 7831 을 대표로 FH Graubünden(fhgr.ch)으로 바꾸고, 같은 학교의 7875
--     (fh-htwchur.ch, 아직 메일을 받는다)는 7831 의 중복으로 숨긴다.
-- 보안: 10132 'City St George''s, University of London (II)' 가 Staffordshire University 의 학생 메일
--   도메인(student.staffs.ac.uk)을 갖고 있어 Staffordshire 학생이 City St George's 로 인증될 수 있었다.
--   10132 는 City St George's(10131)의 옛 City 도메인(city.ac.uk, 메일 응답)으로 옮겨 10131 의 중복으로 숨기고,
--   student.staffs.ac.uk 는 Staffordshire(8455)의 추가 도메인으로 붙인다. 10132 는 회원·리포트·인증 0.
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름은 이 파일의 old 값으로, source='migration' 별칭과 이 파일의 추가 도메인 삭제,
--   7875·10132 canonical_id = NULL.
-- ============================================================================

-- ── 1. 대표 도메인 교정(새 도메인을 다른 행이 쓰지 않을 때만) ────────────────────
WITH domain_fix (id, country_code, old_domain, new_domain, new_website) AS (
    VALUES
    (1542::bigint, 'AU', 'unimelb.edu',           'unimelb.edu.au',        'https://www.unimelb.edu.au'),
    (1577,         'AT', 'kth-linz.ac.at',        'ku-linz.at',            'https://ku-linz.at'),
    (2379,         'CN', 'cun.edu.cn',            'muc.edu.cn',            'https://www.muc.edu.cn'),
    (2430,         'CN', 'hebnu.edu.cn',          'hebtu.edu.cn',          'https://www.hebtu.edu.cn'),
    (2589,         'CN', 'swnu.edu.cn',           'swu.edu.cn',            'https://www.swu.edu.cn'),
    (2989,         'EC', 'ucentral.edu.ec',       'uce.edu.ec',            'https://www.uce.edu.ec'),
    (3325,         'FR', 'supco-montpellier.fr',  'montpellier-bs.com',    'https://www.montpellier-bs.com'),
    (4040,         'IN', 'jadavpur.edu',          'jadavpuruniversity.in', 'https://jadavpuruniversity.in'),
    (4915,         'JP', 'fukui-u.ac.jp',         'u-fukui.ac.jp',         'https://www.u-fukui.ac.jp'),
    (5012,         'JP', 'kansai-gaidai-u.ac.jp', 'kansaigaidai.ac.jp',    'https://www.kansaigaidai.ac.jp'),
    (5110,         'JP', 'metro-u.ac.jp',         'tmu.ac.jp',             'https://www.tmu.ac.jp'),
    (6218,         'ME', 'ucg.cg.ac.yu',          'ucg.ac.me',             'https://www.ucg.ac.me'),
    (6975,         'PT', 'europeanuniversity.pt', 'europeia.pt',           'https://www.europeia.pt'),
    (6995,         'PT', 'isave.edu.pt',          'isave.pt',              'https://www.isave.pt'),
    (7828,         'CH', 'fc.edu',                'fus.edu',               'https://www.fus.edu'),
    (7831,         'CH', 'fh-htachur.ch',         'fhgr.ch',               'https://www.fhgr.ch'),
    (7914,         'TW', 'cju.edu.tw',            'cjcu.edu.tw',           'https://www.cjcu.edu.tw'),
    (7928,         'TW', 'kmc.edu.tw',            'kmu.edu.tw',            'https://www.kmu.edu.tw'),
    (7957,         'TW', 'ntcpe.edu.tw',          'ntus.edu.tw',           'https://www.ntus.edu.tw'),
    (7974,         'TW', 'scc.edu.tw',            'mail.usc.edu.tw',       'https://www.usc.edu.tw'),
    (8310,         'AE', 'hbmeu.ac.ae',           'hbmsu.ac.ae',           'https://www.hbmsu.ac.ae'),
    (10109,        'GB', 'mlsbu.ac.uk',           'lsbu.ac.uk',            NULL),
    (10132,        'GB', 'student.staffs.ac.uk',  'city.ac.uk',            NULL)
)
UPDATE global_universities g
SET domain = f.new_domain,
    website = COALESCE(f.new_website, g.website)
FROM domain_fix f
WHERE g.id = f.id
  AND g.country_code = f.country_code
  AND lower(g.domain) = f.old_domain
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = f.new_domain);

-- 같은 대학 다른 캠퍼스: 학교 공용 메일 도메인을 함께 쓴다.
UPDATE global_universities
SET domain = 'ucb.edu.bo', website = 'https://www.ucb.edu.bo'
WHERE id = 1815 AND country_code = 'BO' AND lower(domain) = 'ucbcba.edu.bo'
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 1816 AND lower(domain) = 'ucb.edu.bo');

-- ── 2. 추가 도메인(학생 메일 서브도메인) ──────────────────────────────────────
WITH extra (id, expected_domain, domain) AS (
    VALUES
    (1542::bigint, 'unimelb.edu.au', 'student.unimelb.edu.au'),
    (8455,         'staffs.ac.uk',   'student.staffs.ac.uk')
)
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT g.id, e.domain, 'migration'
FROM extra e JOIN global_universities g ON g.id = e.id AND lower(g.domain) = e.expected_domain
WHERE NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = e.domain)
ON CONFLICT (global_univ_id, domain) DO NOTHING;

-- ── 3. 교명 변경 ─────────────────────────────────────────────────────────────
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (1577::bigint, 'AT', 'Katholisch-Theologische Privatuniversität Linz',          'Katholische Privat-Universität Linz'),
    (2379,         'CN', 'Central University for Nationalities',                    'Minzu University of China'),
    (3325,         'FR', 'Groupe Sup de Co Montpellier',                            'Montpellier Business School'),
    (4915,         'JP', 'Fukui University',                                        'University of Fukui'),
    (6975,         'PT', 'European University Portugal',                            'Universidade Europeia'),
    (7828,         'CH', 'Franklin College Switzerland',                            'Franklin University Switzerland'),
    (7831,         'CH', 'University of Applied Sciences Chur',                     'University of Applied Sciences of the Grisons'),
    (7928,         'TW', 'Kaohsiung Medical College',                               'Kaohsiung Medical University'),
    (7957,         'TW', 'National Taiwan College of Physical Education and Sports', 'National Taiwan University of Sport'),
    (8310,         'AE', 'Hamdan Bin Mohammed e-University',                        'Hamdan Bin Mohammed Smart University')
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

-- ── 4. 같은 학교 중복 숨김 ────────────────────────────────────────────────────
WITH dup (hidden_id, hidden_domain, canonical_id, canonical_domain) AS (
    VALUES
    (7875::bigint, 'fh-htwchur.ch', 7831::bigint, 'fhgr.ch'),
    (10132,        'city.ac.uk',    10131,        'citystgeorges.ac.uk')
)
UPDATE global_universities h
SET canonical_id = c.id
FROM dup
JOIN global_universities c
  ON c.id = dup.canonical_id AND lower(c.domain) = dup.canonical_domain AND c.canonical_id IS NULL
WHERE h.id = dup.hidden_id
  AND lower(h.domain) = dup.hidden_domain
  AND h.canonical_id IS NULL
  AND h.country_code = c.country_code
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = h.id); -- 한 단계만
