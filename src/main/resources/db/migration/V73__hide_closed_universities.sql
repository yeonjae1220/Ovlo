-- ============================================================================
-- V73: 문을 닫은 학교 25곳 숨김 (inactive_reason, V42) + 통합된 학교 1곳 연결 (canonical_id)
-- ----------------------------------------------------------------------------
-- 배경(2026-11-29): V72 에서 학교별로 죽은 도메인을 조사할 때, 문을 닫은 학교가
-- 26곳 나왔다. 2026-11-29 운영 실측 결과 26행 모두 canonical_id·inactive_reason 이 NULL 이었고,
-- 리포트·회원·학교 인증·국제처·일정·신청·마켓 참조도 0 이었다(교환대학 행만 1개씩).
--
--   CLOSED            미국 20곳, NYIT 바레인 캠퍼스(2013-14), 국제투르크멘터키대(2016, 후계 학교 도메인 미확인),
--                     Huron University USA in London, Houdegbe North American University Benin
--                     (D+C 보도로 운영 중단, 나이지리아 NUC 폐쇄 목록)
--   LICENSURE_REVOKED University of Jazeera (Dubai). 2021 교육부 정지 후 UAE CAA 인가 취소. V42 의 두바이 두 학교와 같은 사유.
--
--   canonical_id      Robert Morris University Illinois → Roosevelt University (2020 통합). 옛 도메인 메일은 Roosevelt 로 간다.
--
-- 행은 국가·영문명·도메인으로 찾는다(id 는 환경마다 다를 수 있음. 도메인이 없는 두 행은 NULL 로 맞춘다).
-- 중복 행(canonical_id)·이미 숨긴 행·리포트가 있는 행은 건드리지 않는다. 빈 환경(테스트 DB)에서는 no-op.
-- 행을 지우지 않으므로 옛 도메인 메일 역조회(졸업생 인증)는 그대로 된다.
-- 되돌리기: 1번 행 inactive_reason = NULL · robertmorris.edu 행 canonical_id = NULL.
-- ============================================================================

-- ── 1. 폐교·인가취소 25곳 ─────────────────────────────────────────────────────
UPDATE global_universities g
SET inactive_reason = c.reason
FROM (VALUES
    ('US', 'Career College of Northern Nevada',               'ccnn.edu',                'CLOSED'),            -- 2024-02 Chapter 7
    ('US', 'Globe University & Minnesota School of Business', 'msbcollege.edu',          'CLOSED'),            -- 2017
    ('US', 'Everest College',                                 'everest.edu',             'CLOSED'),            -- 2015 Corinthian
    ('US', 'Stratford University',                            'stratford.edu',           'CLOSED'),            -- 2022-09
    ('US', 'College of Saint Rose',                           'strose.edu',              'CLOSED'),            -- 2024
    ('US', 'Dana College',                                    'dana.edu',                'CLOSED'),            -- 2010
    ('US', 'Daniel Webster College',                          'dwc.edu',                 'CLOSED'),            -- 2017
    ('US', 'Dowling College',                                 'dowling.edu',             'CLOSED'),            -- 2016
    ('US', 'Fountainhead College of Technology',              'fountainheadcollege.edu', 'CLOSED'),            -- 2018-10
    ('US', 'Jones College',                                   'jones.edu',               'CLOSED'),            -- 2020
    ('US', 'Mount Senario College',                           'mscfs.edu',               'CLOSED'),            -- 2002
    ('US', 'St. Andrews Presbyterian College',                'sapc.edu',                'CLOSED'),            -- 2013 (St. Andrews Univ.)
    ('US', 'Union Institute',                                 'tui.edu',                 'CLOSED'),            -- 2024-06 Chapter 7
    ('US', 'Virginia Intermont College',                      'vic.edu',                 'CLOSED'),            -- 2014
    ('US', 'Northwestern College-Chicago Campus',             'northwesterncollege.edu', 'CLOSED'),            -- 2018-03
    ('US', 'Wentworth Military Academy & Junior College',     'wma.edu',                 'CLOSED'),            -- 2017
    ('US', 'ASA College',                                     'asa.edu',                 'CLOSED'),            -- 2024
    ('US', 'Technical Career Institutes',                     'tcicollege.edu',          'CLOSED'),            -- 2018
    ('US', 'Pittsburgh Technical Institute',                  'pti.edu',                 'CLOSED'),            -- 2024-08
    ('US', 'Kilian Community College',                        'kilian.edu',              'CLOSED'),            -- 2016-05
    ('BH', 'New York Instiute of Technology',                 'nyit.edu.bh',             'CLOSED'),            -- 바레인 캠퍼스 2013-14
    ('TM', 'International Turkmen Turkish University',        'ittu.edu.tm',             'CLOSED'),            -- 2016
    ('GB', 'Huron University USA in London',                  'huron.ac.uk',             'CLOSED'),
    ('BJ', 'Houdegbe North American University Benin',        NULL,                      'CLOSED'),
    ('AE', 'University of Jazeera',                           NULL,                      'LICENSURE_REVOKED')
) AS c(country_code, name_en, domain, reason)
WHERE g.country_code = c.country_code
  AND g.name_en = c.name_en
  AND lower(g.domain) IS NOT DISTINCT FROM c.domain
  AND g.inactive_reason IS NULL
  AND g.canonical_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM university_report r WHERE r.global_univ_id = g.id);

-- ── 2. Robert Morris University Illinois → Roosevelt University (2020 통합) ────────
-- canonical_id 는 한 단계만 따라가므로, 대표 행이 숨겨져 있지 않고 옛 행을 대표로 삼는 행이 없을 때만 잇는다.
UPDATE global_universities g
SET canonical_id = t.id
FROM global_universities t
WHERE g.country_code = 'US'
  AND g.name_en = 'Robert Morris University Illinois'
  AND lower(g.domain) = 'robertmorris.edu'
  AND g.canonical_id IS NULL
  AND g.inactive_reason IS NULL
  AND t.country_code = 'US'
  AND t.name_en = 'Roosevelt University'
  AND lower(t.domain) = 'roosevelt.edu'
  AND t.canonical_id IS NULL
  AND t.inactive_reason IS NULL
  AND NOT EXISTS (SELECT 1 FROM global_universities k WHERE k.canonical_id = g.id)
  AND NOT EXISTS (SELECT 1 FROM university_report r WHERE r.global_univ_id = g.id);
