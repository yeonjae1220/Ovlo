-- ============================================================================
-- V66: 국내 대학 17곳의 영문명을 현재 공식 이름으로 교정
-- ----------------------------------------------------------------------------
-- 원본 데이터셋의 영문명이 교명 변경·통합 이전 이름이거나 오타·대문자 표기로 남아 있었다.
-- 2026-11-28 운영 실측 + ROR 공식명(ror_display) 대조. ROR 이 더 옛 이름인 경우(서울한영대 등)는 바꾸지 않았다.
--   - 교명 변경: Chonbuk → Jeonbuk National University, Korea Polytechnic → Tech University of Korea,
--     Andong National → Gyeongkuk National University(2025 통합), Catholic University of Taegu-Hyosung →
--     Daegu Catholic University, Seoul City University → University of Seoul 등
--   - 표기 정리: 'Seoul Teological'(오타), 'CHEONGJU UNIVERSITY'(대문자), 'Mokwon University Taejon'(지명 꼬리) 등
-- 옛 영문명은 global_university_aliases 에 남겨 옛 이름으로 검색해도 찾힌다(V39, 표시에는 안 씀).
-- 새 이름을 다른 행(숨긴 중복 포함)이 이미 쓰면 name_en UNIQUE(V62) 때문에 그 학교는 건너뛴다
-- (운영 실측: 'Dong-Eui University' 는 숨긴 중복 5565 가 쓰고 있어 5548 은 그대로 남는다).
-- 이름이 바뀐 두 학교는 새 도메인을 대표로 올리고 옛 도메인을 추가 도메인(V64)으로 남긴다.
-- 두 도메인 모두 MX·웹이 응답한다(2026-11-28): kpu.ac.kr·tukorea.ac.kr, andong.ac.kr·gknu.ac.kr.
-- 학교 식별(id·country_code)과 바꾸기 전 값(name_en·domain)을 함께 맞춘다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: name_en 을 old_name 으로, source='migration' 별칭·추가 도메인 삭제, 두 학교 domain 원복.
-- ============================================================================

WITH name_fix (id, old_name, new_name) AS (
    VALUES
    (5508::bigint, 'Andong National University',                               'Gyeongkuk National University'),
    (5514, 'Catholic University of Taegu-Hyosung',                     'Daegu Catholic University'),
    (5523, 'Chonbuk National University',                              'Jeonbuk National University'),
    (5536, 'CHEONGJU UNIVERSITY',                                      'Cheongju University'),
    (5548, 'Dong Eui University',                                      'Dong-Eui University'),
    (5587, 'Hansung University Seoul',                                 'Hansung University'),
    (5593, 'Chonbuk Sanup University of Technology (Howon University)', 'Howon University'),
    (5619, 'Korea Advanced Institute of Science & Technology',         'Korea Advanced Institute of Science and Technology'),
    (5636, 'Kumoh National University of Technology',                  'Kumoh National Institute of Technology'),
    (5639, 'Kwangju University',                                       'Gwangju University'),
    (5660, 'Korea Polytechnic University',                             'Tech University of Korea'),
    (5672, 'Mokwon University Taejon',                                 'Mokwon University'),
    (5692, 'Sang Ji University',                                       'Sangji University'),
    (5708, 'Seoul Teological University',                              'Seoul Theological University'),
    (5713, 'Suwon University',                                         'University of Suwon'),
    (5735, 'Seoul City University',                                    'University of Seoul'),
    (5747, 'Yong In University',                                       'Yongin University')
),
renamed AS (
    UPDATE global_universities g
    SET name_en = r.new_name
    FROM name_fix r
    WHERE g.id = r.id
      AND g.country_code = 'KR'
      AND g.name_en = r.old_name
      AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.name_en = r.new_name)
    RETURNING g.id, r.old_name
)
INSERT INTO global_university_aliases (global_univ_id, alias, source)
SELECT id, old_name, 'migration' FROM renamed
ON CONFLICT (global_univ_id, alias) DO NOTHING;

WITH domain_fix (id, new_name, old_domain, new_domain, new_website) AS (
    VALUES
    (5660::bigint, 'Tech University of Korea',      'kpu.ac.kr',    'tukorea.ac.kr', 'https://www.tukorea.ac.kr'),
    (5508, 'Gyeongkuk National University', 'andong.ac.kr', 'gknu.ac.kr',    'https://www.gknu.ac.kr')
),
moved AS (
    UPDATE global_universities g
    SET domain = d.new_domain, website = d.new_website
    FROM domain_fix d
    WHERE g.id = d.id
      AND g.country_code = 'KR'
      AND g.name_en = d.new_name
      AND lower(g.domain) = d.old_domain
      AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = d.new_domain)
    RETURNING g.id, d.old_domain
)
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT id, old_domain, 'migration' FROM moved
ON CONFLICT (global_univ_id, domain) DO NOTHING;
