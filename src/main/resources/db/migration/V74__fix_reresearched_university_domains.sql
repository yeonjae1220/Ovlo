-- ============================================================================
-- V74: V72 에서 도메인을 못 찾은 학교 263곳 재조사 결과 반영
-- ----------------------------------------------------------------------------
-- 2026-11-30: V72·V73 뒤에도 보이는 행 중 V72 조사에서 NOTFOUND 였던 263곳을 현지어 검색·ROR·인가 목록으로
-- 다시 조사했다. 새 도메인은 공식 사이트·연락처에서 메일 주소가 쓰이는 것을 보고, 공개 DNS(8.8.8.8·1.1.1.1)
-- 둘 다에서 MX 가 응답하는 것만 쓴다(다시 확인함). 263곳 모두 운영에서 리포트·회원 0.
--   1) 대표 도메인 교체 57건: 새 도메인을 다른 행이 쓰지 않을 때만(V72 와 같은 조건).
--   2) 교명 변경 30건: 옛 영문명은 별칭으로 남긴다. 같은 이름이 있으면 건너뛴다.
--   3) 이미 있는 후속 학교 아래로 숨김 7건(같은 나라·한 단계만·리포트 0).
--      학교 메일이 대표 도메인 밖에 있는 후속 학교는 그 도메인을 받는다:
--      사가대 5232 → 학생 edu.cc.saga-u.ac.jp(대표)·교직원 cc.saga-u.ac.jp(추가),
--      시마네대 5259 → 의학부 med.shimane-u.ac.jp(추가). 두 학교 모두 대표 도메인에 MX 가 없다.
--   4) 후계 학교 없이 문을 닫은 12곳 → inactive_reason = 'CLOSED'(V73 과 같은 조건).
--   0) 남의 도메인: 5446 Karaganda Buketov University 가 Kozybayev University(북카자흐스탄) 의 ku.edu.kz 를
--      갖고 있었다. 5446 은 자기 메일 서버가 있는 buketov.kz 로 옮기고, 5447 이 ku.edu.kz 를 받는다.
-- 뺀 것: 공용 도메인(RCJY rcjy.edu.sa 를 쓰는 주바일·얀부 대학), 근거가 약한 매칭(4276 ubs-ppni.ac.id,
--   6821 University of Perpetual Help → DALTA 는 다른 캠퍼스로 보임), 이름이 바뀐 뒤 운영 중일 수 있는 3963 EIILM,
--   정부에 몰수돼 다른 학교가 된 6329 UCA(니카라과), 지금 도메인을 그대로 둔 2856 Cienfuegos·2858 Granma.
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름은 이 파일의 old 값으로, 이 파일이 넣은 source='migration' 별칭·추가 도메인 삭제,
--   3) 행 canonical_id = NULL, 4) 행 inactive_reason = NULL.
-- ============================================================================

-- ── 0. 남의 도메인(먼저 비워야 1번에서 5447 이 ku.edu.kz 를 받는다) ───────────────
UPDATE global_universities SET domain = 'buketov.kz'
WHERE id = 5446 AND country_code = 'KZ' AND name_en = 'Karaganda Buketov University' AND lower(domain) = 'ku.edu.kz'
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = 'buketov.kz')
  AND NOT EXISTS (SELECT 1 FROM global_university_domains d WHERE d.domain = 'buketov.kz');

-- ── 1. 대표 도메인 교체 ────────────────────────────────────────────────────────
WITH domain_fix (id, country_code, old_domain, new_domain) AS (
    VALUES
    (5907::bigint, 'MY', 'ipbmm.edu.my', 'ipgkbm.edu.my'),
    (5912, 'MY', 'ipgmkdri.edu.my', 'ipgkdri.edu.my'),
    (5916, 'MY', 'ipik.edu.my', 'ipgkik.edu.my'),
    (5921, 'MY', 'ippm.edu.my', 'ipgkpm.edu.my'),
    (5929, 'MY', 'iptips.edu.my', 'kuips.edu.my'),
    (5937, 'MY', 'kipsas.edu.my', 'unipsas.edu.my'),
    (5970, 'MY', 'pkksabah.edu.my', 'polikk.mypolycc.edu.my'),
    (5971, 'MY', 'pkkt.edu.my', 'pkt.mypolycc.edu.my'),
    (5973, 'MY', 'polijb.edu.my', 'pis.mypolycc.edu.my'),
    (5977, 'MY', 'polimuadzam.edu.my', 'polimas.mypolycc.edu.my'),
    (2532, 'CN', 'qhrtvu.edu.cn', 'qhou.edu.cn'),
    (4848, 'JP', 'akeihou-u.ac.jp', 'nau.ac.jp'),
    (4889, 'JP', 'daiichi-ue.ac.jp', 'fc.jue.ac.jp'),
    (4895, 'JP', 'dohto.ac.jp', 'seisa.dohto.ac.jp'),
    (4937, 'JP', 'hamamatsu-u.ac.jp', 'hamagaku.ac.jp'),
    (4946, 'JP', 'hirogaku-u.ac.jp', 'hirogaku.ac.jp'),
    (5138, 'JP', 'nagoya-wu.ac.jp', 'nagoya-aoi.ac.jp'),
    (5293, 'JP', 'suzuka-iu.ac.jp', 'suzuka.ac.jp'),
    (5317, 'JP', 't-komazawa.ac.jp', 'hokuyo.ac.jp'),
    (5331, 'JP', 'tojo.ac.jp', 'shibata.ac.jp'),
    (5389, 'JP', 'wakhok.ac.jp', 'ikueikan.ac.jp'),
    (5398, 'JP', 'yama.sut.ac.jp', 'rs.socu.ac.jp'),
    (6739, 'PH', 'aquinas-university.edu', 'ust-legazpi.edu.ph'),
    (1645, 'BD', 'atishdipankaruniversity.edu.bd', 'adust.edu.bd'),
    (1673, 'BD', 'ibaisuniv.edu.bd', 'ibais.org'),
    (3881, 'IN', 'ntruhs.ap.nic.in', 'uhsap.in'),
    (3986, 'IN', NULL, 'iaseuniversity.org.in'),
    (7723, 'LK', 'bbu.ac.lk', 'busl.ac.lk'),
    (6592, 'PK', 'ssms.edu.pk', 'case.edu.pk'),
    (5815, 'LB', 'matnu.edu.lb', 'muc.edu.lb'),
    (5816, 'LB', 'mut.edu.lb', 'cityu.edu.lb'),
    (6225, 'MA', 'esca.ac.ma', 'esca.ma'),
    (7751, 'SD', 'bakhtalruda.edu.sd', 'uofb.edu.sd'),
    (7753, 'SD', 'bnu.edu.sd', 'uobn.edu.sd'),
    (7777, 'SD', NULL, 'umst.org'),
    (7778, 'SD', 'unu.edu.sd', 'unu.edu.ss'),
    (7596, 'SO', NULL, 'uob.edu.so'),
    (7603, 'SO', NULL, 'hiiraanuniversity.edu.so'),
    (7901, 'SY', 'must.edu.sy', 'cpu.edu.sy'),
    (2259, 'CL', 'uas.cl', 'uautonoma.cl'),
    (2309, 'CL', 'uvipro.cl', 'inacap.cl'),
    (2703, 'CO', NULL, 'unibague.edu.co'),
    (2827, 'CR', NULL, 'ubcarrillo.ac.cr'),
    (2991, 'EC', 'uct.edu.ec', 'udet.edu.ec'),
    (6071, 'MX', 'lef.upn.mx', 'upn113leon.edu.mx'),
    (1742, 'BY', 'mslu.by', 'bsufl.by'),
    (2925, 'DK', NULL, 'ibss.edu.eu'),
    (3117, 'ET', 'uuc.edu.et', 'uu.edu.et'),
    (3725, 'GH', NULL, 'ghanacu.edu.gh'),
    (3846, 'HU', 'ehf.hu', 'eszhf.hu'),
    (4723, 'IL', 'ash-college.ac.il', 'aac.ac.il'),
    (6272, 'NL', 'eustatiusmed.edu', 'auis.edu'),
    (7227, 'RU', 'kstu.edu.ru', 'kosgos.ru'),
    (7521, 'SN', 'unis.sn', 'sahel.education'),
    (8217, 'UG', 'saiu.ac.ug', 'kcu.ac.ug'),
    (7633, 'ZA', 'msa.ac.za', 'emeris.ac.za'),
    (5447, 'KZ', 'nkzu.kz', 'ku.edu.kz')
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

-- ── 2. 교명 변경(옛 이름은 별칭으로) ───────────────────────────────────────────
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (5937::bigint, 'MY', 'Sultan Ahmad Shah Islamic College', 'Universiti Islam Pahang Sultan Ahmad Shah'),
    (5973, 'MY', 'Johore Bharu Primeir Polytechnic', 'Politeknik Ibrahim Sultan'),
    (2532, 'CN', 'Qinghai Radio & Television University', 'Qinghai Open University'),
    (4848, 'JP', 'Akita University of Economics and Law', 'North Asia University'),
    (4889, 'JP', 'Daiichi University of Economics', 'Japan University of Economics'),
    (4895, 'JP', 'Dohto University', 'Seisa Dohto University'),
    (4937, 'JP', 'Hamamatsu University', 'Hamamatsu Gakuin University'),
    (5138, 'JP', 'Nagoya Women''s University', 'Nagoya Aoi University'),
    (5293, 'JP', 'Suzuka International University', 'Suzuka University'),
    (5317, 'JP', 'Tomakomai Komazawa University', 'Hokuyo University'),
    (5331, 'JP', 'Tohoku Women''s College', 'Shibata Gakuen University'),
    (5389, 'JP', 'Wakkanai Hokusei Gakuen University', 'Ikueikan University'),
    (5398, 'JP', 'Science University of Tokyo in Yamaguchi', 'Sanyo-Onoda City University'),
    (6739, 'PH', 'Aquinas University', 'University of Santo Tomas-Legazpi'),
    (1645, 'BD', 'Atish Dipankar University', 'Atish Dipankar University of Science and Technology'),
    (3881, 'IN', 'University of Health Sciences Andhra Pradesh', 'Dr. NTR University of Health Sciences'),
    (7723, 'LK', 'Buddhasravaka Bhikshu University', 'Bhiksu University of Sri Lanka'),
    (6592, 'PK', 'Sir Syed Institute Of Technology Islamabad', 'Sir Syed CASE Institute of Technology'),
    (7596, 'SO', 'Bosaso College', 'University of Bosaso'),
    (7901, 'SY', 'Mamoun Private University for Science and Technology', 'Cordoba Private University'),
    (2259, 'CL', 'Universidad Autonoma del Sur', 'Universidad Autónoma de Chile'),
    (2309, 'CL', 'Universidad Tecnologica "Vicente Perez Rosales"', 'Universidad Tecnológica de Chile INACAP'),
    (2703, 'CO', 'Corporación Universitaria de Ibagué (CORUNIVERSITARIA)', 'Universidad de Ibagué'),
    (2853, 'CU', 'Instituto Superior Minero Metalúrgico "Dr. Antonio Núñez Jiménez"', 'Universidad de Moa'),
    (1742, 'BY', 'Minsk State Linguistic University', 'Belarusian State University of Foreign Languages'),
    (6272, 'NL', 'University of Sint Eustatius School of Medicine', 'American University of Integrative Sciences'),
    (7227, 'RU', 'Kostroma State Technological University', 'Kostroma State University'),
    (8217, 'UG', 'St. Augustine International University', 'King Ceasor University'),
    (7633, 'ZA', 'Monash Univerisity South Africa', 'Emeris'),
    (5447, 'KZ', 'North Kazakhstan State University', 'Manash Kozybayev North Kazakhstan University')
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
    (4579::bigint, 'IR', 'Power and Water Institute of Technology', 4592),
    (4928, 'JP', 'Gifu University for Education and Languages', 5269),
    (5044, 'JP', 'Kochi Medical School', 5046),
    (5186, 'JP', 'Oita Medical University', 5188),
    (5190, 'JP', 'Osaka International University for Women', 5189),
    (5230, 'JP', 'Saga Medical School', 5232),
    (5258, 'JP', 'Shimane University, Faculty of Medicine', 5259)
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

-- 3-a. 사가대: 대표 도메인 saga-u.ac.jp 에 MX 가 없다. 학생 메일을 대표로, 교직원 메일을 추가 도메인으로.
UPDATE global_universities SET domain = 'edu.cc.saga-u.ac.jp'
WHERE id = 5232 AND country_code = 'JP' AND name_en = 'Saga University' AND lower(domain) = 'saga-u.ac.jp'
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = 'edu.cc.saga-u.ac.jp')
  AND NOT EXISTS (SELECT 1 FROM global_university_domains d WHERE d.domain = 'edu.cc.saga-u.ac.jp');

-- 3-b. 추가 도메인: 사가대 교직원·시마네대 의학부(옛 시마네의대 행을 숨겼으므로 그 메일을 대표 행이 받는다)
INSERT INTO global_university_domains (global_univ_id, domain, source)
SELECT g.id, v.domain, 'migration'
FROM (VALUES (5232::bigint, 'Saga University', 'cc.saga-u.ac.jp'),
             (5259, 'Shimane University', 'med.shimane-u.ac.jp')) AS v(id, name_en, domain)
JOIN global_universities g ON g.id = v.id AND g.name_en = v.name_en AND g.country_code = 'JP' AND g.canonical_id IS NULL
WHERE NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = v.domain)
  AND NOT EXISTS (SELECT 1 FROM global_university_domains d WHERE d.domain = v.domain AND d.global_univ_id <> g.id)
ON CONFLICT (global_univ_id, domain) DO NOTHING;

-- ── 4. 문을 닫은 학교 ──────────────────────────────────────────────────────────
WITH closed (id, country_code, name_en, domain) AS (
    VALUES
    (5883::bigint, 'MY', 'Allianze College of Medical Sciences (ACMS)', 'acms.edu.my'),
    (4903, 'JP', 'Eichi University', 'eichi-u.ac.jp'),
    (5112, 'JP', 'Matsusaka University', 'mie-chukyo-u.ac.jp'),
    (5761, 'KW', 'Kuwait Maastricht Business School', 'kmbs.edu.kw'),
    (2282, 'CL', 'Universidad José Santos Ossa', 'ujso.cl'),
    (2293, 'CL', 'Universidad Francisco de Aguirre', 'unfa.cl'),
    (2300, 'CL', 'Universidad de San Andres', 'usanandres.cl'),
    (3000, 'EC', 'Universidad Tecnológica América', 'unita.edu.ec'),
    (3016, 'EC', 'Universidad Tecnológica San Antonio de Machala', 'utsam.edu.ec'),
    (6340, 'NI', 'Universidad Internacional de Integración de América Latina', 'unival.edu.ni'),
    (1323, 'AL', 'University “Pavaresia” Vlore', 'unipavaresia.edu.al'),
    (5791, 'LV', 'Police Academy of Latvia', 'polak.edu.lv')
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
