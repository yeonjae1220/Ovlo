-- ============================================================================
-- V67: 동의대 대표 행(5548)과 숨김 중복 행(5565)의 이름·도메인 맞바꿈
-- ----------------------------------------------------------------------------
-- 원본 데이터셋에 동의대가 두 번 있었고 V40 이 5565 를 5548 의 중복으로 숨겼다(canonical_id = 5548).
-- 그런데 현재 공식 영문명('Dong-Eui University')과 주 도메인(deu.ac.kr)은 숨긴 5565 가, 옛 표기
-- ('Dong Eui University')와 옛 도메인(dongeui.ac.kr)은 보이는 5548 이 갖고 있었다. name_en UNIQUE(V62)
-- 때문에 V66 은 5548 의 이름을 바꾸지 못했다.
-- 5565 를 지우지 않는 이유: 교환대학 행 5697 이 5565 를 가리키고(FK 는 ON DELETE SET NULL), 지우면 5697 이
-- 고아가 되어 숨김이 풀린다. 그래서 두 행의 값만 맞바꾼다. 교환대학 5680(→5548)·5697(→5565)의 영문명도
-- 같은 방식으로 맞바꾼다. 행 id 와 참조(리포트 1건은 5680)는 그대로다.
-- 맞바꾼 뒤에도 두 도메인 모두 5548 로 역조회된다(5565 는 canonical_id 로 5548 을 가리킨다).
-- 두 도메인 모두 MX 가 응답한다(2026-11-28, dongeui.ac.kr 의 MX 는 deu.ac.kr 메일 서버).
-- 각 단계는 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 같은 맞바꿈을 반대로 한다.
-- ============================================================================

-- 1) 숨김 행의 이름을 임시값으로 비워 둔다(name_en UNIQUE).
UPDATE global_universities
SET name_en = 'Dong-Eui University [V67 swap]'
WHERE id = 5565 AND canonical_id = 5548 AND name_en = 'Dong-Eui University'
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 5548 AND name_en = 'Dong Eui University'
              AND canonical_id IS NULL AND lower(domain) = 'dongeui.ac.kr');

-- 2) 대표 행이 현재 이름·도메인을 갖는다.
UPDATE global_universities
SET name_en = 'Dong-Eui University', domain = 'deu.ac.kr', website = 'https://www.deu.ac.kr'
WHERE id = 5548 AND name_en = 'Dong Eui University'
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 5565 AND name_en = 'Dong-Eui University [V67 swap]');

-- 3) 숨김 행이 옛 이름·도메인을 갖는다(옛 표기 검색과 옛 도메인 역조회가 대표 행으로 이어진다).
UPDATE global_universities
SET name_en = 'Dong Eui University', domain = 'dongeui.ac.kr', website = 'http://www.dongeui.ac.kr'
WHERE id = 5565 AND name_en = 'Dong-Eui University [V67 swap]';

-- 4) 교환대학 행의 영문명도 같은 방식으로 맞바꾼다(exchange_universities.name_en UNIQUE).
UPDATE exchange_universities
SET name_en = 'Dong-Eui University [V67 swap]'
WHERE id = 5697 AND global_univ_id = 5565 AND name_en = 'Dong-Eui University'
  AND EXISTS (SELECT 1 FROM exchange_universities WHERE id = 5680 AND global_univ_id = 5548
              AND name_en = 'Dong Eui University');

UPDATE exchange_universities
SET name_en = 'Dong-Eui University'
WHERE id = 5680 AND name_en = 'Dong Eui University'
  AND EXISTS (SELECT 1 FROM exchange_universities WHERE id = 5697 AND name_en = 'Dong-Eui University [V67 swap]');

UPDATE exchange_universities
SET name_en = 'Dong Eui University'
WHERE id = 5697 AND name_en = 'Dong-Eui University [V67 swap]';
