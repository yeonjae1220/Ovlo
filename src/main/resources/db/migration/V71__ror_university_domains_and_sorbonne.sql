-- ============================================================================
-- V71: ROR 기준 대학 이메일 도메인 복구 306건 + 소르본 통합 + 남은 단건 오류
-- ----------------------------------------------------------------------------
-- 1) ROR 도메인 복구 306건
--    대상: V69·V70 감사(2026-11-29)에서 대표 도메인이 MX·A·www 모두 응답하지 않던 행 중 ror_id 가 있는 행,
--    그리고 V70 이 비운(NULL) 78행 중 ror_id 가 있는 행.
--    ROR v2 레코드(status=active)의 domains·website 링크에서 후보를 뽑고, 공개 DNS 두 곳(8.8.8.8·1.1.1.1)
--    모두에서 MX 가 응답하는 첫 후보를 골랐다. 후보를 다른 행이 이미 쓰는 6건은 빼고 따로 다뤘다(아래 3).
--    306건 중 276건은 죽은 도메인 교체, 30건은 V70 이 비운 도메인에 실제 도메인을 되돌린 것이다.
--    교명 변경으로 ROR 이름이 다른 행이 많지만 이름은 바꾸지 않는다(ROR 표시명은 현지어인 경우가 많다).
--    제외: ROR inactive 28건, ROR 후보에 MX 가 없는 195건, 이름이 맞지 않아 매핑을 확신할 수 없는 1건(7284).
-- 2) 소르본: Sorbonne Université(2018, Paris IV + Paris VI 통합)
--    리포트·교환대학('Sorbonne University', name_ko 파리 소르본대학교)이 붙은 3313(Paris IV)을 대표로 남기고,
--    나중에 들어온 20303('Sorbonne University', 참조 0)과 정체성(이름·도메인·웹사이트·ROR·좌표·다국어 이름)을
--    맞바꾼다(V67 과 같은 방식, name_en UNIQUE 때문에 임시 이름을 거친다). 그 뒤 20303(옛 Paris IV)과
--    3308(Paris VI 이학부, 참조는 교환대학 행 1개)을 3313 의 중복으로 숨긴다. 9997 은 이미 3313 아래다.
-- 3) 단건
--    - 6015 Universiti Tun Abdul Razak: 죽은 unitar.edu.my → 자기 숨김 중복 6012 가 쓰는 unirazak.edu.my.
--    - 1244 West Virginia University at Parkersburg 가 West Liberty 의 westliberty.edu 를 갖고 있었다(남의 학교).
--      1244 → wvup.edu, 1236 West Liberty State College → westliberty.edu + 'West Liberty University'.
--    - 6476 National Academy of Fine Arts(ska.khio.no, 죽음)는 6468 과 같은 학교(KHiO) → 6468 아래로 숨기고
--      6468 을 'Oslo National Academy of the Arts' 로.
--    - 9282 'CUNY Macauly Honors College' 오타 → 'CUNY Macaulay Honors College'.
--    - 교환대학 2398(칠레 Universidad de Las Américas)이 멕시코 6123 에 연결돼 있었다 → 칠레 2256.
--    옛 이름은 모두 별칭(V39)으로 남긴다.
-- 각 변경은 id 와 바꾸기 전 값이 맞을 때만 돈다. 다시 돌려도 결과가 같고, 빈 DB 에서는 no-op.
-- 되돌리기: 도메인·이름은 이 파일의 old 값으로, 소르본은 같은 맞바꿈을 반대로, 숨긴 행 canonical_id = NULL,
--   source='migration' 별칭 삭제, 교환대학 2398 global_univ_id = 6123.
-- ============================================================================

-- ── 1. ROR 도메인 복구 ────────────────────────────────────────────────────────
WITH ror_fix (id, country_code, old_domain, new_domain) AS (
    VALUES
    (164::bigint, 'US', 'acofi.edu', 'collegeofidaho.edu'),
    (167, 'US', 'alleg.edu', 'allegheny.edu'),
    (324, 'US', 'clinch.edu', 'uvawise.edu'),
    (364, 'US', 'cornell-iowa.edu', 'cornellcollege.edu'),
    (379, 'US', 'dne.wvnet.edu', 'dewv.edu'),
    (660, 'US', 'mssc.edu', 'mssu.edu'),
    (681, 'US', 'mursuky.edu', 'murraystate.edu'),
    (726, 'US', 'nnc.edu', 'nnu.edu'),
    (794, 'US', 'rmwc.edu', 'randolphcollege.edu'),
    (805, 'US', 'riv.edu', 'rivier.edu'),
    (831, 'US', 'smcks.edu', 'stmary.edu'),
    (884, 'US', 'sagu.edu', 'nelson.edu'),
    (889, 'US', 'auc.edu', 'spelman.edu'),
    (912, 'US', 'alfredtech.edu', 'alfredstate.edu'),
    (925, 'US', 'stlcop.edu', 'uhsp.edu'),
    (1015, 'US', 'uchaswv.edu', 'ucwv.edu'),
    (1032, 'US', 'ugf.edu', 'uprovidence.edu'),
    (1122, 'US', 'usouixfalls.edu', 'usiouxfalls.edu'),
    (1182, 'US', 'vcsu.nodak.edu', 'vcsu.edu'),
    (1196, 'US', 'vwc.edu', 'batten.edu'),
    (1204, 'US', 'wuacc.edu', 'washburn.edu'),
    (1234, 'US', 'westfield.mass.edu', 'westfield.ma.edu'),
    (1262, 'US', 'wmwoods.edu', 'williamwoods.edu'),
    (1295, 'AF', 'kan.edu.af', 'kdru.edu.af'),
    (1301, 'AF', 'kmu.edu.af', 'kums.edu.af'),
    (1317, 'AL', 'akademiaearteve.edu.al', 'uart.edu.al'),
    (1402, 'AR', 'ucongres.edu.ar', 'ucongreso.edu.ar'),
    (1526, 'AU', 'icthm.edu.au', 'icms.edu.au'),
    (1566, 'AT', 'fh-stpoelten.ac.at', 'ustp.at'),
    (1576, 'AT', 'khs-linz.ac.at', 'ufg.at'),
    (1581, 'AT', 'meduni-graz.at', 'medunigraz.at'),
    (1633, 'BH', 'amaiu.edu.bh', 'utb.edu.bh'),
    (1765, 'BE', 'fusl.ac.be', 'usaintlouis.be'),
    (1812, 'BO', 'uapnet.edu.bo', 'uap.edu.bo'),
    (1821, 'BO', 'umsanet.edu.bo', 'umsa.bo'),
    (1874, 'BR', 'furb.rct-sc.br', 'furb.br'),
    (1895, 'BR', 'technet.com.br', 'ufrr.br'),
    (1902, 'BR', 'ucs.tche.br', 'ucs.br'),
    (1941, 'BR', 'ufpel.tche.br', 'ufpel.edu.br'),
    (1962, 'BR', 'unesc.rct-sc.br', 'unesc.net'),
    (1974, 'BR', 'unicruz.tche.br', 'unicruz.edu.br'),
    (1976, 'BR', 'unidavi.rct-sc.br', 'unidavi.edu.br'),
    (1985, 'BR', 'unijui.tche.br', 'unijui.edu.br'),
    (2006, 'BR', 'univali.rct-sc.br', 'univali.br'),
    (2026, 'BN', 'itb.edu.bn', 'utb.edu.bn'),
    (2043, 'BG', 'nha-bg.org', 'nha.bg'),
    (2080, 'KH', 'ine.edu.kh', 'nie.edu.kh'),
    (2083, 'KH', 'norton.edu.kh', 'norton-u.com'),
    (2094, 'KH', 'zamanuniversity.edu.kh', 'paragoniu.edu.kh'),
    (2099, 'CM', 'unibda.net', 'uniba.cm'),
    (2140, 'CA', 'gbrownc.on.ca', 'georgebrown.ca'),
    (2187, 'CA', 'stclairc.on.ca', 'stclaircollege.ca'),
    (2200, 'CA', 'uccb.ns.ca', 'cbu.ca'),
    (2203, 'CA', 'ukings.ns.ca', 'ukings.ca'),
    (2212, 'CA', 'universitycanadawest.ca', 'ucanwest.ca'),
    (2219, 'CA', 'uqar.uquebec.ca', 'uqar.ca'),
    (2264, 'CL', 'ucervantes.cl', 'umcervantes.cl'),
    (2291, 'CL', 'unachile.cl', 'unach.cl'),
    (2313, 'CN', 'ahsdxy.ah.edu.cn', 'ahsdxy.edu.cn'),
    (2322, 'CN', 'biti.edu.cn', 'bistu.edu.cn'),
    (2337, 'CN', 'cauc.edu', 'cauc.edu.cn'),
    (2383, 'CN', 'dlmedu.edu.cn', 'dmu.edu.cn'),
    (2403, 'CN', 'gdin.edu.cn', 'gpnu.edu.cn'),
    (2414, 'CN', 'gxun.edu.cn', 'gxmzu.edu.cn'),
    (2422, 'CN', 'hainu.edu.cn', 'hainanu.edu.cn'),
    (2433, 'CN', 'henannu.edu.cn', 'htu.edu.cn'),
    (2456, 'CN', NULL, 'hunau.edu.cn'),
    (2473, 'CN', 'jsust.edu.cn', 'just.edu.cn'),
    (2474, 'CN', NULL, 'jxutcm.edu.cn'),
    (2492, 'CN', 'ncepubj.edu.cn', 'ncepu.edu.cn'),
    (2514, 'CN', 'nku.nankai.edu.cn', 'nankai.edu.cn'),
    (2519, 'CN', 'nwau.edu.cn', 'nwsuaf.edu.cn'),
    (2523, 'CN', 'nxmc.edu.cn', 'nxmu.edu.cn'),
    (2535, 'CN', 'qzu.edu.cn', 'hntou.edu.cn'),
    (2566, 'CN', 'shspu.edu.cn', 'sspu.edu.cn'),
    (2568, 'CN', 'shtu.edu.cn', 'shnu.edu.cn'),
    (2585, 'CN', 'sustc.edu.cn', 'sustech.edu.cn'),
    (2587, 'CN', 'swfc.edu.cn', 'swfu.edu.cn'),
    (2602, 'CN', 'sytu.edu.cn', 'jiangnan.edu.cn'),
    (2610, 'CN', 'tjpu.edu.cn', 'tiangong.edu.cn'),
    (2676, 'CN', 'ytnc.edu.cn', 'ldu.edu.cn'),
    (2698, 'CO', NULL, 'conservatoriodeltolima.edu.co'),
    (2701, 'CO', 'cuao.edu.co', 'uao.edu.co'),
    (2730, 'CO', NULL, 'uan.edu.co'),
    (2733, 'CO', NULL, 'ucm.edu.co'),
    (2739, 'CO', NULL, 'ucp.edu.co'),
    (2748, 'CO', NULL, 'ugc.edu.co'),
    (2785, 'CO', NULL, 'usc.edu.co'),
    (2798, 'CD', 'unikin.cd', 'unikin.ac.cd'),
    (2803, 'CD', 'upc-rdc.cd', 'upc.ac.cd'),
    (2836, 'CI', 'univ-cocody.ci', 'ufhb.edu.ci'),
    (2962, 'DO', 'unev-rd.edu.do', 'unev.edu.do'),
    (2993, 'EC', 'ueb.isfun.net', 'ueb.edu.ec'),
    (2996, 'EC', 'uisrael.ec', 'uisrael.edu.ec'),
    (3044, 'EG', 'nileu.edu.eg', 'nu.edu.eg'),
    (3071, 'SV', 'unico.edu.sv', 'catolica.edu.sv'),
    (3072, 'SV', NULL, 'pedagogica.edu.sv'),
    (3092, 'ET', NULL, 'aastu.edu.et'),
    (3101, 'ET', NULL, 'bhu.edu.et'),
    (3104, 'ET', 'dillauniversity.edu.et', 'du.edu.et'),
    (3106, 'ET', 'ecsc.edu.et', 'ecsu.edu.et'),
    (3121, 'ET', 'wuni.edu.et', 'wollegauniversity.edu.et'),
    (3189, 'FR', 'edu.edhec.com', 'edhec.edu'),
    (3219, 'FR', 'enscmu.univ-mulhouse.fr', 'enscmu.uha.fr'),
    (3277, 'FR', 'fupl.asso.fr', 'univ-catholille.fr'),
    (3285, 'FR', 'ict-toulouse.asso.fr', 'ict-toulouse.fr'),
    (3286, 'FR', 'iep.u-bordeaux.fr', 'sciencespobordeaux.fr'),
    (3728, 'GH', 'gtuc.edu.gh', 'gctu.edu.gh'),
    (3885, 'IN', 'aiims.ac.in', 'aiims.gov.in'),
    (3902, 'IN', 'assamuniversity.nic.in', 'aus.ac.in'),
    (3905, 'IN', 'bamu.nic.in', 'buodisha.edu.in'),
    (3907, 'IN', NULL, 'bankurauniv.ac.in'),
    (3908, 'IN', 'bau.nic.in', 'bauranchi.org'),
    (3911, 'IN', 'bdu.ernet.in', 'bdu.ac.in'),
    (3915, 'IN', 'bharathi.ernet.in', 'buc.edu.in'),
    (3918, 'IN', 'bhavuni.edu', 'mkbhavuni.edu.in'),
    (3933, 'IN', 'burdwanuniversity.ac.in', 'buruniv.ac.in'),
    (3943, 'IN', 'cmjuniversity.edu.in', 'cmjumeghalaya.edu.in'),
    (3953, 'IN', 'dbs.tn.nic.in', 'tnau.ac.in'),
    (3955, 'IN', 'ddugu.edu.in', 'ddugu.ac.in'),
    (3959, 'IN', 'dibru.ernet.in', 'dibru.ac.in'),
    (3968, 'IN', 'gipe.ernet.in', 'gipe.ac.in'),
    (3976, 'IN', 'gulbargauniversity.kar.nic.in', 'gug.ac.in'),
    (3977, 'IN', 'gu.nic.in', 'gauhati.ac.in'),
    (4032, 'IN', 'integraluniversity.ac.in', 'iul.ac.in'),
    (4043, 'IN', NULL, 'jammuuniversity.ac.in'),
    (4048, 'IN', 'jnkvv.nic.in', 'jnkvv.org'),
    (4053, 'IN', 'jpv.bih.nic.in', 'jpv.ac.in'),
    (4082, 'IN', 'lnmu.bih.nic.in', 'lnmuuniversity.in'),
    (4083, 'IN', NULL, 'lkouniv.ac.in'),
    (4098, 'IN', 'mkv2.mah.nic.in', 'vnmkv.ac.in'),
    (4102, 'IN', 'mpkv.mah.nic.in', 'mpkv.ac.in'),
    (4112, 'IN', 'nduat.nic.in', 'nduat.org'),
    (4119, 'IN', 'nitie.edu', 'iimmumbai.ac.in'),
    (4129, 'IN', NULL, 'nitkkr.ac.in'),
    (4144, 'IN', 'nitw.ernet.in', 'nitw.ac.in'),
    (4160, 'IN', NULL, 'jnvu.edu.in'),
    (4181, 'IN', 'sathyabamauniv.ac.in', 'sathyabama.ac.in'),
    (4186, 'IN', 'sgu.ernet.in', 'vnsgu.ac.in'),
    (4192, 'IN', 'skmu.edu.in', 'skmu.ac.in'),
    (4194, 'IN', 'skuniv.ap.nic.in', 'skuniversity.ac.in'),
    (4198, 'IN', 'sndt.edu', 'sndt.ac.in'),
    (4202, 'IN', NULL, 'periyaruniversity.ac.in'),
    (4210, 'IN', 'ssvv.up.nic.in', 'ssvv.ac.in'),
    (4215, 'IN', 'svuni.ap.nic.in', 'svumail.edu.in'),
    (4222, 'IN', 'tiet.ac.in', 'thapar.edu'),
    (4227, 'IN', 'tnmmu.ac.in', 'tnmgrmu.ac.in'),
    (4234, 'IN', 'tvuni.in', 'tvu.edu.in'),
    (4235, 'IN', 'uasbng.kar.nic.in', 'uasbangalore.edu.in'),
    (4239, 'IN', 'unical.ac.in', 'uoc.ac.in'),
    (4242, 'IN', 'unipune.ernet.in', 'unipune.ac.in'),
    (4251, 'IN', NULL, 'utkaluniversity.ac.in'),
    (4262, 'IN', 'vnitnagpur.ac.in', 'vnit.ac.in'),
    (4265, 'IN', 'wbuafs.nic.in', 'wbuafscl.ac.in'),
    (4291, 'ID', NULL, 'universitasmahendradatta.ac.id'),
    (4309, 'ID', 'polinpdg.ac.id', 'pnp.ac.id'),
    (4315, 'ID', 'sarjanawiyata.ac.id', 'ustjogja.ac.id'),
    (4340, 'ID', NULL, 'ukit.ac.id'),
    (4344, 'ID', 'umi-mdn.edu', 'methodist.ac.id'),
    (4401, 'ID', NULL, 'ummat.ac.id'),
    (4423, 'ID', 'untag.ac.id', 'untag-sby.ac.id'),
    (4426, 'ID', NULL, 'uta45jakarta.ac.id'),
    (4453, 'ID', 'wijayakusumasby.ac.id', 'uwks.ac.id'),
    (4509, 'IR', 'iaukb.ir', 'kiau.ac.ir'),
    (4512, 'IR', NULL, 'iaumehriz.ac.ir'),
    (4596, 'IR', 'sem-ums.ac.ir', 'semums.ac.ir'),
    (4611, 'IR', 'srttu.edu', 'sru.ac.ir'),
    (4626, 'IR', NULL, 'ucna.ac.ir'),
    (4644, 'IR', 'yazduni.ac.ir', 'yazd.ac.ir'),
    (4652, 'IQ', NULL, 'alrasheedcol.edu.iq'),
    (4664, 'IQ', 'iu.edu.iq', 'tiu.edu.iq'),
    (4671, 'IQ', 'qadissuni.edu.iq', 'qu.edu.iq'),
    (4677, 'IQ', NULL, 'uoturath.edu.iq'),
    (4681, 'IQ', 'uoalmuthana.edu.iq', 'mu.edu.iq'),
    (4880, 'JP', 'chujo-u.ac.jp', 'sgk.ac.jp'),
    (4927, 'JP', 'gifu-keizai.ac.jp', 'gku.ac.jp'),
    (5047, 'JP', 'kochi-wu.ac.jp', 'u-kochi.ac.jp'),
    (5071, 'JP', 'kure-u.ac.jp', 'hbg.ac.jp'),
    (5175, 'JP', 'nufs.nakanishi.ac.jp', 'nufs.ac.jp'),
    (5253, 'JP', 'shakaijigyo.ac.jp', 'jcsw.ac.jp'),
    (5292, 'JP', 'sut.ac.jp', 'tus.ac.jp'),
    (5329, 'JP', 'tohwa-u.ac.jp', 'junshin-u.ac.jp'),
    (5416, 'JO', 'isra.edu.jo', 'iu.edu.jo'),
    (5773, 'KG', 'manas.kg', 'manas.edu.kg'),
    (5807, 'LB', 'cut.edu.lb', 'ulf.edu.lb'),
    (5870, 'MG', 'univ-antsiranana.mg', 'test.univ-antsiranana.edu.mg'),
    (5877, 'MW', NULL, 'unilia.ac.mw'),
    (5940, 'MY', 'kliuc.edu.my', 'iukl.edu.my'),
    (5948, 'MY', 'kuin.edu.my', 'unishams.edu.my'),
    (6040, 'MX', 'bajio.delasalle.edu.mx', 'lasallebajio.edu.mx'),
    (6068, 'MX', 'itslp.edu.mx', 'slp.tecnm.mx'),
    (6077, 'MX', 'reduaeh.mx', 'uaeh.edu.mx'),
    (6118, 'MX', 'udeci.edu.mx', 'uci.edu.mx'),
    (6121, 'MX', 'udesanmiguel.edu.mx', 'usm.edu.mx'),
    (6146, 'MX', 'umontemorelos.edu.mx', 'um.edu.mx'),
    (6153, 'MX', 'unicach.edu.mx', 'unicach.mx'),
    (6161, 'MX', 'univchapultepec.edu.mx', 'uchapultepec.edu.mx'),
    (6185, 'MX', NULL, 'uvg.edu.mx'),
    (6190, 'MX', 'ver.ucc.mx', 'ucc.mx'),
    (6212, 'MN', 'msua.edu.mn', 'muls.edu.mn'),
    (6238, 'MA', 'suptelecom.net.ma', 'estem.ma'),
    (6262, 'NA', 'polytechnic.edu.na', 'nust.na'),
    (6317, 'NC', 'ufp.nc', 'unc.nc'),
    (6344, 'NE', 'uam.refer.ne', 'uam.edu.ne'),
    (6347, 'NG', 'abiapoly.edu.ng', 'abiastatepolytechnic.edu.ng'),
    (6348, 'NG', 'absu.edu.ng', 'abiastateuniversity.edu.ng'),
    (6363, 'NG', 'babcockuni.edu.ng', 'babcock.edu.ng'),
    (6364, 'NG', 'basug.edu.ng', 'sazu.edu.ng'),
    (6384, 'NG', 'fedpoffa.edu.ng', 'fedpoffaonline.edu.ng'),
    (6385, 'NG', 'fountainuniversity.edu.ng', 'fuo.edu.ng'),
    (6390, 'NG', 'futy.edu.ng', 'mau.edu.ng'),
    (6398, 'NG', 'ksuportal.edu.ng', 'ksu.edu.ng'),
    (6400, 'NG', 'kuk.edu.ng', 'auk.edu.ng'),
    (6403, 'NG', 'kwararafauniversity.edu.ng', 'kuw.edu.ng'),
    (6405, 'NG', NULL, 'lasustech.edu.ng'),
    (6418, 'NG', 'ntnu.edu.ng', 'nileuniversity.edu.ng'),
    (6423, 'NG', 'osustech.edu.ng', 'oaustech.edu.ng'),
    (6441, 'NG', 'unibuja.edu.ng', 'uniabuja.edu.ng'),
    (6447, 'NG', 'unimkar.edu.ng', 'umm.edu.ng'),
    (6457, 'NG', 'wustoportal.edu.ng', 'wesleyuni.edu.ng'),
    (6514, 'PK', 'ciit.edu.pk', 'comsats.edu.pk'),
    (6515, 'PK', 'ciitlahore.edu.pk', 'cuilahore.edu.pk'),
    (6519, 'PK', 'dcet.edu.pk', 'duet.edu.pk'),
    (6523, 'PK', 'fwu.edu.pk', 'sbbwu.edu.pk'),
    (6603, 'PK', 'uet.edu', 'uet.edu.pk'),
    (6613, 'PK', 'upesh.edu', 'uop.edu.pk'),
    (6618, 'PK', 'uw.edu.pk', 'uow.edu.pk'),
    (6721, 'PE', 'upnorte.edu.pe', 'upn.edu.pe'),
    (6744, 'PH', 'aupen.edu.ph', 'au.phinma.edu.ph'),
    (6750, 'PH', 'cpuic.edu', 'cpu.edu.ph'),
    (6752, 'PH', 'cu-cdo.edu.ph', 'cu.edu.ph'),
    (6765, 'PH', 'ldcu.edu.ph', 'liceo.edu.ph'),
    (6766, 'PH', 'letran.edu', 'letran.edu.ph'),
    (6769, 'PH', 'lsu-visca.edu.ph', 'vsu.edu.ph'),
    (6776, 'PH', 'mu.fapenet.org', 'mu.edu.ph'),
    (6784, 'PH', 'pma.ph', 'pma.edu.ph'),
    (6785, 'PH', 'pnumanila.com.ph', 'pnu.edu.ph'),
    (6789, 'PH', 'pwu.edu', 'pwu.edu.ph'),
    (6799, 'PH', 'uap.edu.ph', 'uap.asia'),
    (6813, 'PH', 'universityofcebu.edu.ph', 'uc.edu.ph'),
    (6817, 'PH', 'upang.edu.ph', 'up.phinma.edu.ph'),
    (6827, 'PH', 'urc.edu.ph', 'lcup.edu.ph'),
    (6841, 'PH', 'www2.mozcom.com', 'clsu.edu.ph'),
    (6910, 'PL', 'puls.edu.pl', 'up.poznan.pl'),
    (6960, 'PL', 'wsp.krakow.pl', 'uken.krakow.pl'),
    (7000, 'PT', 'isla.pt', 'islaleiria.pt'),
    (7187, 'RU', 'ieeu.udm.ru', 'mveu.ru'),
    (7228, 'RU', 'kstu.kursk.ru', 'swsu.ru'),
    (7234, 'RU', 'kuzstu.ac.ru', 'kuzstu.ru'),
    (7241, 'RU', 'medin.nsc.ru', 'ngmu.ru'),
    (7247, 'RU', 'mgsu.norna.ru', 'mgsu.ru'),
    (7276, 'RU', 'neic.nsk.su', 'sibsutis.ru'),
    (7279, 'RU', 'nilc.spb.ru', 'niyak.spb.ru'),
    (7281, 'RU', 'nntu.sci-nnov.ru', 'nntu.ru'),
    (7292, 'RU', 'omsk.edu', 'omgpu.ru'),
    (7302, 'RU', 'pspu.ac.ru', 'pspu.ru'),
    (7309, 'RU', 'rsmu.da.ru', 'rostgmu.ru'),
    (7315, 'RU', 'sakhgu.sakhalin.ru', 'sakhgu.ru'),
    (7324, 'RU', 'sibsiu.kemerovo.su', 'sibsiu.ru'),
    (7346, 'RU', 'sstu-edu.ru', 'sstu.ru'),
    (7347, 'RU', 'sstu.samara.ru', 'samgtu.ru'),
    (7348, 'RU', 'ssu.komi.com', 'syktsu.ru'),
    (7355, 'RU', 'surgu.wsnet.ru', 'surgu.ru'),
    (7359, 'RU', 'tgpi.ttn.ru', 'tgpi.ru'),
    (7386, 'RU', 'uii.sever.ru', 'ugtu.net'),
    (7393, 'RU', 'univer.omsk.su', 'omsu.ru'),
    (7417, 'RU', 'vorstu.ac.ru', 'cchgeu.ru'),
    (7430, 'RU', 'ystu.yar.ru', 'ystu.ru'),
    (7511, 'SA', 'yic.edu.sa', 'rcjy.edu.sa'),
    (7515, 'SN', 'bambey.univ.sn', 'uadb.edu.sn'),
    (7595, 'SO', 'benadiruniversity.net', 'bu.edu.so'),
    (7639, 'SS', 'juba.edu.sd', 'uoj.edu.ss'),
    (7752, 'SD', 'bayantech.edu', 'bayan.edu.sd'),
    (7775, 'SD', 'sinnaruniv.edu.sd', 'uofs.edu.sd'),
    (7922, 'TW', 'english.web.ncku.edu.tw', 'ncku.edu.tw'),
    (7956, 'TW', 'ntcn.edu.tw', 'ntunhs.edu.tw'),
    (7983, 'TW', 'tmc.edu.tw', 'tmu.edu.tw'),
    (7985, 'TW', 'tnca.edu.tw', 'tnnua.edu.tw'),
    (7993, 'TJ', 'tgnu.tarena.tj', 'tnu.tj'),
    (8066, 'TH', 'shinawatra.ac.th', 'siu.ac.th'),
    (8095, 'TN', 'ult.ens.tn', 'ult-tunisie.com'),
    (8160, 'TR', 'konya.edu.tr', 'erbakan.edu.tr'),
    (8265, 'UA', 'osaft.odessa.ua', 'ontu.edu.ua'),
    (8353, 'GB', 'buck.ac.uk', 'buckingham.ac.uk'),
    (8551, 'VE', 'universidad-monteavila.edu.ve', 'uma.edu.ve'),
    (8557, 'VE', 'yacambu.edu.ve', 'uny.edu.ve'),
    (8568, 'VN', 'hcmuarc.edu.vn', 'uah.edu.vn'),
    (8578, 'VN', 'hua.edu.vn', 'vnua.edu.vn'),
    (8593, 'VN', 'taynguyenuni.edu.vn', 'ttn.edu.vn'),
    (8605, 'YE', 'adenuniversity.edu.ye', 'aden-univ.net'),
    (8611, 'YE', 'hust.edu.ye', 'hu.edu.ye'),
    (8615, 'YE', NULL, 'tu.edu.ye'),
    (8645, 'TR', 'alanyaaku.edu.tr', 'alanya.edu.tr'),
    (8692, 'TR', 'ahap.edu.tr', 'alanyauniversity.edu.tr'),
    (8706, 'TR', 'iszu.edu.tr', 'izu.edu.tr'),
    (8761, 'US', 'pvc.maricopa.edu', 'paradisevalley.edu'),
    (8764, 'US', 'rio.maricopa.edu', 'riosalado.edu'),
    (9052, 'US', 'ncktc.edu', 'fhtechnc.edu'),
    (9053, 'US', 'nwktc.edu', 'fhnw.edu'),
    (9167, 'US', 'pinetech.edu', 'pine.edu'),
    (9196, 'US', 'linnstate.edu', 'statetechmo.edu'),
    (9257, 'US', 'nmsua.edu', 'alamogordo.nmsu.edu'),
    (9418, 'US', 'tbcc.cc.or.us', 'tillamookbaycc.edu'),
    (9543, 'US', 'jtcc.edu', 'brightpoint.edu'),
    (9577, 'US', 'spscc.ctc.edu', 'spscc.edu'),
    (9618, 'US', 'wwcc.wy.edu', 'westernwyoming.edu')
)
UPDATE global_universities g
SET domain = f.new_domain
FROM ror_fix f
WHERE g.id = f.id
  AND g.country_code = f.country_code
  AND g.canonical_id IS NULL
  AND ((f.old_domain IS NULL AND g.domain IS NULL) OR lower(g.domain) = f.old_domain)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = f.new_domain);

-- ── 2. 소르본 통합 ────────────────────────────────────────────────────────────
-- 2-a. 다국어 이름을 맞바꾼다(한 문장이라 바꾸기 전 값끼리 교환된다). 3313 이 아직 Paris IV 일 때만.
UPDATE global_university_names a
SET name = b.name, source = b.source
FROM global_university_names b
WHERE a.lang = b.lang
  AND ((a.global_univ_id = 3313 AND b.global_univ_id = 20303)
    OR (a.global_univ_id = 20303 AND b.global_univ_id = 3313))
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 3313 AND name_en = 'Université Paris-Sorbonne (Paris IV)')
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 20303 AND name_en = 'Sorbonne University');

-- 2-b. 20303 의 이름을 임시값으로 비운다(name_en UNIQUE).
UPDATE global_universities
SET name_en = 'Sorbonne University [V71 swap]'
WHERE id = 20303 AND name_en = 'Sorbonne University' AND canonical_id IS NULL
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 3313 AND name_en = 'Université Paris-Sorbonne (Paris IV)'
              AND canonical_id IS NULL);

-- 2-c. 두 행의 나머지 정체성을 한 문장으로 맞바꾸고 3313 이 새 이름을 갖는다.
UPDATE global_universities g
SET name_en      = CASE g.id WHEN 3313 THEN 'Sorbonne University' ELSE g.name_en END,
    domain       = o.domain,
    website      = o.website,
    ror_id       = o.ror_id,
    wikidata_qid = o.wikidata_qid,
    city         = o.city,
    latitude     = o.latitude,
    longitude    = o.longitude,
    local_name   = o.local_name
FROM global_universities o
WHERE ((g.id = 3313 AND o.id = 20303) OR (g.id = 20303 AND o.id = 3313))
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 20303 AND name_en = 'Sorbonne University [V71 swap]')
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 3313 AND name_en = 'Université Paris-Sorbonne (Paris IV)');

-- 2-c'. 임시 이름을 옛 Paris IV 이름으로 확정한다(3313 이 이미 새 이름을 가진 뒤라 충돌하지 않는다).
UPDATE global_universities
SET name_en = 'Université Paris-Sorbonne (Paris IV)'
WHERE id = 20303 AND name_en = 'Sorbonne University [V71 swap]'
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 3313 AND name_en = 'Sorbonne University');

-- 2-d. 옛 Paris IV(20303)·Paris VI 이학부(3308)를 대표 3313 아래로 숨긴다.
UPDATE global_universities h
SET canonical_id = 3313
WHERE h.canonical_id IS NULL
  AND ((h.id = 20303 AND h.name_en = 'Université Paris-Sorbonne (Paris IV)')
    OR (h.id = 3308 AND h.name_en = 'Sorbonne Université - Faculté des Sciences (Paris VI)'))
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 3313 AND name_en = 'Sorbonne University'
              AND canonical_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = h.id);

-- ── 3. 단건 ──────────────────────────────────────────────────────────────────
-- 3-a. UniTAR: 자기 숨김 중복이 쓰는 살아 있는 도메인으로.
UPDATE global_universities
SET domain = 'unirazak.edu.my', website = 'https://www.unirazak.edu.my'
WHERE id = 6015 AND country_code = 'MY' AND lower(domain) = 'unitar.edu.my' AND canonical_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM global_universities x
                  WHERE lower(x.domain) = 'unirazak.edu.my' AND x.id <> 6015 AND x.canonical_id IS DISTINCT FROM 6015);

-- 3-b. West Liberty 도메인을 갖고 있던 WVU Parkersburg 를 자기 도메인으로, 그다음 West Liberty 가 제 도메인을.
UPDATE global_universities
SET domain = 'wvup.edu', website = 'https://www.wvup.edu'
WHERE id = 1244 AND country_code = 'US' AND name_en = 'West Virginia University at Parkersburg'
  AND lower(domain) = 'westliberty.edu'
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = 'wvup.edu');

UPDATE global_universities
SET domain = 'westliberty.edu', website = 'https://westliberty.edu'
WHERE id = 1236 AND country_code = 'US' AND lower(domain) = 'wlsc.wvnet.edu'
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE lower(x.domain) = 'westliberty.edu');

-- 3-c. KHiO: 같은 학교 두 행 중 6476 을 숨긴다.
UPDATE global_universities h
SET canonical_id = 6468
WHERE h.id = 6476 AND h.name_en = 'National Academy of Fine Arts' AND h.canonical_id IS NULL
  AND EXISTS (SELECT 1 FROM global_universities c WHERE c.id = 6468 AND lower(c.domain) = 'khio.no'
              AND c.canonical_id IS NULL)
  AND NOT EXISTS (SELECT 1 FROM global_universities x WHERE x.canonical_id = 6476);

-- 3-d. 교명 변경·오타.
WITH name_fix (id, country_code, old_name, new_name) AS (
    VALUES
    (1236::bigint, 'US', 'West Liberty State College',          'West Liberty University'),
    (6468,         'NO', 'National College of Art and Design',  'Oslo National Academy of the Arts'),
    (9282,         'US', 'CUNY Macauly Honors College',         'CUNY Macaulay Honors College')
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

-- 3-e. 칠레 교환대학 행을 칠레 대학에 연결한다.
UPDATE exchange_universities
SET global_univ_id = 2256
WHERE id = 2398 AND country_code = 'CL' AND global_univ_id = 6123
  AND EXISTS (SELECT 1 FROM global_universities WHERE id = 2256 AND country_code = 'CL'
              AND name_en = 'Universidad de Las Américas');
