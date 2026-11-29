-- ============================================================================
-- V70: 남은 대학 이메일 도메인 오류 정리 — 죽은 도메인 교체, 누구나 살 수 있는 빈 도메인 비우기, 중복 2건
-- ----------------------------------------------------------------------------
-- 2026-11-29 감사: 보이는 해외 대학 9,843곳의 도메인을 공개 DNS(1.1.1.1·8.8.8.8)로 조회했더니
-- 1,188곳이 MX·A·www 모두 응답하지 않았다. 이 파일은 그중 근거 있게 고칠 수 있는 것만 다룬다.
--   1) 대표 도메인 교체 41건 — 새 도메인은 MX 가 응답하는 것만.
--      - 18건: 행의 웹사이트 주소가 이미 현재 도메인을 가리키고 있었다(벨라루스 대학 13곳의 *.unibel.by·*.gomel.by
--        등 옛 도메인, 오타 macauly.cuny.edu·bennet.edu, wvstate.edu, herzen.edu.ru 등). 웹사이트는 그대로 둔다.
--      - 23건: 리포트가 있는 대학(V69 대상 밖). 옛 FH 도메인 → 현재 Hochschule 도메인, 통합·개명 후 도메인 등.
--   2) 교명 변경 14곳 — 옛 이름은 별칭(V39)으로 남겨 검색이 이어진다.
--   3) 같은 학교 중복 2건 숨김(canonical_id):
--      - 7073 'Oradea University'(oradeauniversity.co — .co 는 누구나 등록 가능, 미등록) → 7106 University of Oradea.
--        숨긴 행의 도메인도 대표 행으로 역조회되므로 7073 의 도메인을 uoradea.ro 로 바꾼 뒤 숨긴다.
--      - 1110 'University of Puerto Rico'(US, upr.edu) → 7052 'Universidad de Puerto Rico'(PR, 리포트 보유).
--        1110 은 국가 코드가 US 로 잘못 들어간 같은 학교다. 7052 의 죽은 도메인 upr.clu.edu 는 upr.edu 로 바꾼다.
--   4) 보안: 아무나 등록할 수 있는 최상위 도메인(.com·.org·.net·.info·.eu·.co 등)인데 미등록(NXDOMAIN)인
--      대표 도메인 78건을 비운다(NULL). 누군가 그 도메인을 사서 메일을 받으면 그 대학 학생으로 인증할 수 있었다.
--      두 리졸버에서 2026-11-29 에 재확인했다. 해당 행은 회원·인증 0. 도메인이 없으면 학교 메일 인증 대상이 아닐 뿐
--      검색·카탈로그에는 그대로 나온다(University.domain 은 nullable).
--   5) 웹사이트 주소 교정 4건(다른 학교·오타): IIIT Guwahati, Bandirma, Purdue Fort Wayne, Adana.
-- 손대지 않은 것: 등록 제한 최상위 도메인(.edu·.ac.jp·.edu.cn 등)의 죽은 도메인 약 1,000건(대체 도메인 미조사),
--   Paris-Sorbonne(Paris IV)·Faculté des Sciences(Paris VI)는 Sorbonne Université 통합 정리가 따로 필요하다.
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름·웹사이트는 이 파일의 old 값으로, source='migration' 별칭 삭제, 1110·7073 canonical_id = NULL.
-- ============================================================================

-- ── 1. 대표 도메인 교체(새 도메인을 다른 행이 쓰지 않을 때만) ───────────────────
WITH domain_fix (id, country_code, old_domain, new_domain, new_website) AS (
    VALUES
    (1727::bigint, 'BY', 'bspu.unibel.by', 'bspu.by', NULL),
    (1738, 'BY', 'kii.gov.by', 'ucp.by', NULL),
    (1740, 'BY', 'mgpu.gomel.by', 'mspu.by', NULL),
    (1717, 'BY', 'academy.mia.by', 'amia.by', NULL),
    (1719, 'BY', 'batu.edu.by', 'bsatu.by', NULL),
    (1720, 'BY', 'belsut.gomel.by', 'bsut.by', NULL),
    (1721, 'BY', 'bgam.edu.by', 'bgam.by', NULL),
    (1729, 'BY', 'bstu.unibel.by', 'belstu.by', NULL),
    (1735, 'BY', 'gstu.gomel.by', 'gstu.by', NULL),
    (1736, 'BY', 'gsu.unibel.by', 'gsu.by', NULL),
    (1739, 'BY', 'meduniver.gomel.by', 'gsmu.by', NULL),
    (1747, 'BY', 'vgmu.vitebsk.by', 'vsmu.by', NULL),
    (1749, 'BY', 'vstu.vitebsk.by', 'vstu.by', NULL),
    (4006, 'IN', 'squareit.edu.in', 'isquareit.edu.in', NULL),
    (7181, 'RU', 'herzen.edu.ru', 'herzen.spb.ru', NULL),
    (9282, 'US', 'macauly.cuny.edu', 'macaulay.cuny.edu', NULL),
    (9780, 'US', 'bennet.edu', 'bennett.edu', NULL),
    (9829, 'US', 'wvstate.edu', 'wvstateu.edu', NULL),
    (2119, 'CA', 'capcollege.bc.ca', 'capilanou.ca', 'https://www.capilanou.ca'),
    (2145, 'CA', 'inrs.uquebec.ca', 'inrs.ca', 'https://www.inrs.ca'),
    (3232, 'FR', 'ensic.u-nancy.fr', 'ensic.univ-lorraine.fr', 'https://www.ensic.univ-lorraine.fr'),
    (3309, 'FR', 'mines.u-nancy.fr', 'mines-nancy.univ-lorraine.fr', 'https://www.mines-nancy.univ-lorraine.fr'),
    (3221, 'FR', 'enscp.jussieu.fr', 'chimieparistech.psl.eu', 'https://www.chimieparistech.psl.eu'),
    (4748, 'IT', 'iuav.unive.it', 'iuav.it', 'https://www.iuav.it'),
    (3467, 'DE', 'fh-aschaffenburg.de', 'th-ab.de', 'https://www.th-ab.de'),
    (3487, 'DE', 'fh-furtwangen.de', 'hs-furtwangen.de', 'https://www.hs-furtwangen.de'),
    (3494, 'DE', 'fh-heilbronn.de', 'hs-heilbronn.de', 'https://www.hs-heilbronn.de'),
    (3500, 'DE', 'fh-karlsruhe.de', 'h-ka.de', 'https://www.h-ka.de'),
    (3515, 'DE', 'fh-merseburg.de', 'hs-merseburg.de', 'https://www.hs-merseburg.de'),
    (3522, 'DE', 'fh-niederrhein.de', 'hs-niederrhein.de', 'https://www.hs-niederrhein.de'),
    (6462, 'NO', 'hia.no', 'uia.no', 'https://www.uia.no'),
    (6870, 'PL', 'ar.wroc.pl', 'upwr.edu.pl', 'https://www.upwr.edu.pl'),
    (6874, 'PL', 'asp.poznan.pl', 'uap.edu.pl', 'https://www.uap.edu.pl'),
    (7102, 'RO', 'univermed-cdgm.ro', 'umfcd.ro', 'https://www.umfcd.ro'),
    (8285, 'UA', 'uosa.uar.net', 'oa.edu.ua', 'https://www.oa.edu.ua'),
    (2052, 'BG', 'tu-varna.acad.bg', 'tu-varna.bg', 'https://www.tu-varna.bg'),
    (2063, 'BG', 'unwe.acad.bg', 'unwe.bg', 'https://www.unwe.bg'),
    (3184, 'FR', 'ec-lille.fr', 'centralelille.fr', 'https://centralelille.fr'),
    (5189, 'JP', 'oiu.oiu.ac.jp', 'oiu.ac.jp', 'https://www.oiu.ac.jp'),
    (6678, 'PE', 'ucsur.edu.pe', 'cientifica.edu.pe', 'https://www.cientifica.edu.pe'),
    (8161, 'TR', 'kou.edu.tr', 'kocaeli.edu.tr', 'https://www.kocaeli.edu.tr')
)
UPDATE global_universities g
SET domain = f.new_domain,
    website = COALESCE(f.new_website, g.website)
FROM domain_fix f
WHERE g.id = f.id
  AND g.country_code = f.country_code
  AND lower(g.domain) = f.old_domain
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = f.new_domain);

-- ── 2. 교명 변경 ─────────────────────────────────────────────────────────────
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (2119::bigint, 'CA', 'Capilano College',                                                 'Capilano University'),
    (3184,         'FR', 'Ecole Centrale de Lille',                                          'Centrale Lille'),
    (3221,         'FR', 'Ecole Nationale Supérieure de Chimie de Paris',                    'Chimie ParisTech - PSL'),
    (3467,         'DE', 'Fachhochschule Aschaffenburg',                                     'Technische Hochschule Aschaffenburg'),
    (3487,         'DE', 'Fachhochschule Furtwangen, Hochschule für Technik und Wirtschaft', 'Hochschule Furtwangen'),
    (3494,         'DE', 'Fachhochschule Heilbronn, Hochschule für Technik und Wirtschaft',  'Hochschule Heilbronn'),
    (3500,         'DE', 'Fachhochschule Karlsruhe, Hochschule für Technik',                 'Hochschule Karlsruhe'),
    (3515,         'DE', 'Fachhochschule Merseburg',                                         'Hochschule Merseburg'),
    (3522,         'DE', 'Fachhochschule Niederrhein',                                       'Hochschule Niederrhein'),
    (4748,         'IT', 'University Institute of Architecture Venice',                      'Università Iuav di Venezia'),
    (6462,         'NO', 'Agder University College',                                         'University of Agder'),
    (6870,         'PL', 'Agricultural University of Wroclaw',                               'Wrocław University of Environmental and Life Sciences'),
    (6874,         'PL', 'Fine Arts Academy in Poznan',                                      'University of the Arts in Poznań'),
    (7102,         'RO', 'University of Medicine and Pharmacy of Bucharest',                 'Carol Davila University of Medicine and Pharmacy')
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
-- 3-a. Oradea: 누구나 살 수 있는 빈 도메인을 대표 행 도메인으로 바꾼 뒤 숨긴다.
UPDATE global_universities h
SET domain = 'uoradea.ro', website = 'https://www.uoradea.ro', canonical_id = 7106
WHERE h.id = 7073 AND h.country_code = 'RO' AND lower(h.domain) = 'oradeauniversity.co' AND h.canonical_id IS NULL
  AND EXISTS (SELECT 1 FROM global_universities c WHERE c.id = 7106 AND lower(c.domain) = 'uoradea.ro'
              AND c.canonical_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = 7073);

-- 3-b. Puerto Rico: 국가 코드가 US 로 잘못 들어간 1110 을 리포트가 있는 7052 아래로 숨기고, 7052 가 upr.edu 를 쓴다.
UPDATE global_universities h
SET canonical_id = 7052
WHERE h.id = 1110 AND h.name_en = 'University of Puerto Rico' AND lower(h.domain) = 'upr.edu' AND h.canonical_id IS NULL
  AND EXISTS (SELECT 1 FROM global_universities c WHERE c.id = 7052 AND c.name_en = 'Universidad de Puerto Rico'
              AND c.country_code = 'PR' AND c.canonical_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = 1110);

UPDATE global_universities
SET domain = 'upr.edu', website = 'https://www.upr.edu'
WHERE id = 7052 AND country_code = 'PR' AND lower(domain) = 'upr.clu.edu'
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 1110 AND canonical_id = 7052);

-- ── 4. 누구나 등록할 수 있는데 미등록인 대표 도메인 비우기(보안) ──────────────────
WITH unregistered (id, old_domain) AS (
    VALUES
    (1365::bigint, 'ulangola.net'),
    (1499, 'haybusak.org'),
    (1610, 'az-npu.org'),
    (1752, 'carolus-magnus-university.eu'),
    (1759, 'europeaniu.org'),
    (1801, 'espam-formationuc.org'),
    (1802, 'hnaubenin.org'),
    (2456, 'hunau.net'),
    (2474, 'jutcm.com'),
    (2698, 'bundenet.com'),
    (2703, 'cui.edu.co'),
    (2704, 'cutb.edu.co'),
    (2711, 'escueladepolicia.edu.co'),
    (2714, 'funandi.edu.co'),
    (2717, 'iceit.edu.co'),
    (2725, 'politecjic.edu.co'),
    (2730, 'uanarino.edu.co'),
    (2733, 'ucatolicamz.edu.co'),
    (2739, 'ucpr.edu.co'),
    (2748, 'ugrancolombia.edu.co'),
    (2785, 'usaca.edu.co'),
    (2796, 'um-rdc.org'),
    (2797, 'uniband.org'),
    (2827, 'universidadbrauliocarrillo.com'),
    (2925, 'ibss.eu'),
    (2931, 'knightsbridgeuniversity.com'),
    (3072, 'universidadpedagogica.com'),
    (3092, 'aastu.org'),
    (3101, 'bulehorauniversity.com'),
    (3725, 'ghanacu.org'),
    (3797, 'utad-petel-edu.org'),
    (3798, 'gemsvilleuniversity.com'),
    (3806, 'uneph.org'),
    (3907, 'bankurauniv.com'),
    (3978, 'gurukuluniversity.org'),
    (3982, 'hnluraipur.com'),
    (3986, 'iaseduniv.org'),
    (4043, 'jammuvarsity.org'),
    (4083, 'lucknowuniv.org'),
    (4101, 'mpbou.org'),
    (4129, 'nitkkr.net'),
    (4160, 'ptetjnvu.org'),
    (4202, 'spuniv.org'),
    (4212, 'svbpuctm.org'),
    (4232, 'tshmc.org'),
    (4251, 'utkaluniv.org'),
    (4268, 'ysparmaruniversity.org'),
    (4291, 'mahendradatta.org'),
    (4340, 'ukit-tomohon.org'),
    (4401, 'unmuhmataram.com'),
    (4426, 'untag-jkt.org'),
    (4512, 'iaumehriz.com'),
    (4626, 'ucna.info'),
    (4651, 'almamonuc.org'),
    (4652, 'alrasheed-uc.com'),
    (4653, 'alsadrain.org'),
    (4677, 'turathun.com'),
    (5875, 'cunima.net'),
    (5877, 'ulivingstonia.com'),
    (6185, 'uvg1.net'),
    (6351, 'aceondo-ng.com'),
    (6375, 'coeoju.com'),
    (6405, 'laspotech.net'),
    (6576, 'pakistanhomoeopathy.com'),
    (6780, 'nulaoag.com'),
    (7504, 'tnmeyah.net'),
    (7539, 'liccsalsl.org'),
    (7596, 'bosasocollege.com'),
    (7603, 'hiiraanuniversity.info'),
    (7777, 'umst-edu.com'),
    (8009, 'sekuco.org'),
    (8010, 'stjosephtanzania.com'),
    (8205, 'cbu2000.com'),
    (8221, 'arosmu.org'),
    (8227, 'donmeduni.com'),
    (8278, 'uamsa.net'),
    (8326, 'uojazeera.com'),
    (8615, 'thuniv.net')
)
UPDATE global_universities g
SET domain = NULL
FROM unregistered u
WHERE g.id = u.id
  AND lower(g.domain) = u.old_domain;

-- ── 5. 웹사이트 주소 교정(다른 학교를 가리키거나 오타) ───────────────────────────
WITH site_fix (id, domain, old_website, new_website) AS (
    VALUES
    (4010::bigint, 'iiitg.ac.in',     'http://www.iimtrichy.ac.in',  'https://www.iiitg.ac.in'),
    (8650,         'bandirma.edu.tr', 'http://www.bamdirma.edu.tr',  'https://www.bandirma.edu.tr'),
    (766,          'pfw.edu',         'https://www.pdfw.edu',        'https://www.pfw.edu'),
    (8641,         'adanabtu.edu.tr', 'http://www.agu.edu.tr',       'https://www.atu.edu.tr')
)
UPDATE global_universities g
SET website = s.new_website
FROM site_fix s
WHERE g.id = s.id
  AND lower(g.domain) = s.domain
  AND g.website = s.old_website;
