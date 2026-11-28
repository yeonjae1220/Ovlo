-- ============================================================================
-- V65: 국내 대학 19곳의 대표 도메인 교정
-- ----------------------------------------------------------------------------
-- 학교 메일 인증은 이메일 도메인이 대표 도메인과 정확히 같아야 한다. 2026-11-28 운영 실측과 DNS 조회 결과:
--   1. 도메인을 바꾼 학교 15곳이 옛 도메인으로 등록돼 있었다(예: 경북대 kyungpook.ac.kr → knu.ac.kr).
--      옛 도메인이 아직 메일(MX)을 받는 8곳은 옛 도메인을 추가 도메인(V64)으로 남긴다.
--      MX 가 없는 7곳(영남대·명지대·대구가톨릭대·진주교대·서울교대·대구예술대·광주가톨릭대)은 남기지 않는다.
--   2. 4곳은 도메인이 'www.' 로 시작했다. 학생 메일 주소에는 www. 가 붙지 않으므로 뗀다.
-- 새 대표 도메인은 모두 MX 와 웹(https://www.<도메인>)이 응답하는 것을 확인했고, 다른 행이 쓰고 있지 않다.
-- 학교 식별(id·name_en·country_code)과 바꾸기 전 값(domain)을 함께 맞추고, 새 도메인을 이미 다른 행이 쓰면
-- 건너뛴다. 다시 돌려도 결과가 같고, 빈 환경(테스트 DB)에서는 no-op.
-- 되돌리기: 각 행 domain·website 를 old_domain·옛 website 로, global_university_domains 의 source='migration' 행 삭제.
-- ============================================================================

WITH fix (id, name_en, old_domain, new_domain, new_website, keep_old) AS (
    VALUES
        (5647::bigint, 'Kyungpook National University',            'kyungpook.ac.kr',    'knu.ac.kr',      'https://www.knu.ac.kr',   true),
        (5743::bigint, 'Yeungnam University',                      'yeungnam.ac.kr',     'yu.ac.kr',       'https://www.yu.ac.kr',    false),
        (5625::bigint, 'Keimyung University',                      'keimyung.ac.kr',     'kmu.ac.kr',      'https://www.kmu.ac.kr',   true),
        (5673::bigint, 'Myongji University',                       'myongji.ac.kr',      'mju.ac.kr',      'https://www.mju.ac.kr',   false),
        (5549::bigint, 'Dongguk University',                       'dongguk.ac.kr',      'dongguk.edu',    'https://www.dongguk.edu', true),
        (5514::bigint, 'Catholic University of Taegu-Hyosung',     'cataegu.ac.kr',      'cu.ac.kr',       'https://www.cu.ac.kr',    false),
        (5521::bigint, 'Chinju National University of Education',  'chinju-e.ac.kr',     'cue.ac.kr',      'https://www.cue.ac.kr',   false),
        (5698::bigint, 'Seoul National University of Education',   'seoul-e.ac.kr',      'snue.ac.kr',     'https://www.snue.ac.kr',  false),
        (5554::bigint, 'Daegu Arts University',                    'tau.ac.kr',          'dgau.ac.kr',     'https://www.dgau.ac.kr',  false),
        (5575::bigint, 'Gwangju Catholic University',              'gjcatholic.ac.kr',   'gjcu.ac.kr',     'https://www.gjcu.ac.kr',  false),
        (5523::bigint, 'Chonbuk National University',              'chonbuk.ac.kr',      'jbnu.ac.kr',     'https://www.jbnu.ac.kr',  true),
        (5527::bigint, 'Chonnam National University',              'chonnam.ac.kr',      'jnu.ac.kr',      'https://www.jnu.ac.kr',   true),
        (5531::bigint, 'Chungnam National University',             'chungnam.ac.kr',     'cnu.ac.kr',      'https://www.cnu.ac.kr',   true),
        (5707::bigint, 'Soongsil University',                      'soongsil.ac.kr',     'ssu.ac.kr',      'https://www.ssu.ac.kr',   true),
        (5580::bigint, 'Gyeongsang National University',           'gsnu.ac.kr',         'gnu.ac.kr',      'https://www.gnu.ac.kr',   true),
        (5746::bigint, 'Yewon Arts University',                    'www.yewon.ac.kr',    'yewon.ac.kr',    NULL,                      false),
        (5747::bigint, 'Yong In University',                       'www.yongin.ac.kr',   'yongin.ac.kr',   NULL,                      false),
        (5748::bigint, 'Youngsan University',                      'www.ysu.ac.kr',      'ysu.ac.kr',      NULL,                      false),
        (5749::bigint, 'Youngsan University of Son Studies',       'www.youngsan.ac.kr', 'youngsan.ac.kr', NULL,                      false)
),
updated AS (
    UPDATE global_universities g
    SET domain = f.new_domain,
        website = COALESCE(f.new_website, g.website)
    FROM fix f
    WHERE g.id = f.id
      AND g.name_en = f.name_en
      AND g.country_code = 'KR'
      AND lower(g.domain) = f.old_domain
      AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = f.new_domain)
    RETURNING g.id, f.old_domain, f.keep_old
)
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT id, old_domain, 'migration'
FROM updated
WHERE keep_old
ON CONFLICT (global_univ_id, domain) DO NOTHING;
