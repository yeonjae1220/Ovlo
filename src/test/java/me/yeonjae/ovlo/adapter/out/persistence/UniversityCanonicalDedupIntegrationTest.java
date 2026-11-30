package me.yeonjae.ovlo.adapter.out.persistence;

import me.yeonjae.ovlo.application.dto.command.SearchUniversityCatalogCommand;
import me.yeonjae.ovlo.application.dto.result.UniversityCatalogResult;
import me.yeonjae.ovlo.application.dto.result.UniversityReportSummaryResult;
import me.yeonjae.ovlo.application.port.in.university.SearchUniversityCatalogQuery;
import me.yeonjae.ovlo.application.port.out.university.LoadExchangeUniversityPort;
import me.yeonjae.ovlo.application.port.out.university.LoadUniversityReportPort;
import me.yeonjae.ovlo.application.port.out.university.SearchUniversityPort;
import me.yeonjae.ovlo.application.port.out.university.UniversityDomainLookupPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 중복 대학 행을 canonical_id 로 숨기는 동작을 실 PostgreSQL(Testcontainers) + Flyway(V32)로 검증.
 *
 * <p>같은 학교가 카탈로그에 두 줄로 있으면(옛 이름·학생 메일 도메인 행 등) 패배 행에
 * canonical_id 를 채운다. 패배 행은 지우지 않는다 — 그 행의 domain 이 학교 이메일 인증에
 * 쓰이기 때문이다. 검증 대상:
 * <ul>
 *   <li>본교 검색·통합 카탈로그·리포트 목록에서 패배 행이 빠진다</li>
 *   <li>패배 행 도메인으로 이메일 역조회하면 대표 행이 나온다</li>
 *   <li>패배 행의 옛 이름으로 검색해도 대표 행이 나온다</li>
 *   <li>교환대학 목록 검색·건수·국가 집계에서도 숨김 행에 붙은 교환대학이 빠진다</li>
 *   <li>자기 자신을 가리키는 canonical_id 는 거부된다</li>
 * </ul>
 */
@Tag("integration")
@SpringBootTest
@Testcontainers
@ActiveProfiles("test")
class UniversityCanonicalDedupIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        registry.add("spring.jpa.properties.hibernate.dialect",
                () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Autowired
    private SearchUniversityPort searchPort;

    @Autowired
    private UniversityDomainLookupPort domainLookupPort;

    @Autowired
    private SearchUniversityCatalogQuery catalogQuery;

    @Autowired
    private LoadUniversityReportPort reportPort;

    @Autowired
    private LoadExchangeUniversityPort exchangePort;

    @Autowired
    private JdbcTemplate jdbc;

    private Long canonicalId;   // KU Leuven (대표)
    private Long hiddenId;      // Katholieke Universiteit Leuven (숨김, 학생 메일 도메인 보유)
    private Long canonicalReportId;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM university_report_translation");
        jdbc.update("DELETE FROM university_report");
        jdbc.update("DELETE FROM exchange_universities");
        jdbc.update("DELETE FROM global_university_names");
        jdbc.update("DELETE FROM global_university_aliases");
        jdbc.update("UPDATE global_universities SET canonical_id = NULL");
        jdbc.update("DELETE FROM global_universities");

        canonicalId = insertGlobal("KU Leuven", "kuleuven.be");
        hiddenId = insertGlobal("Katholieke Universiteit Leuven", "student.kuleuven.be");
        jdbc.update("UPDATE global_universities SET canonical_id = ? WHERE id = ?", canonicalId, hiddenId);

        insertExchange(canonicalId, "KU Leuven");
        insertExchange(hiddenId, "Katholieke Universiteit Leuven");
        canonicalReportId = insertPublishedReport(canonicalId);
        insertPublishedReport(hiddenId);
    }

    @Test
    @DisplayName("본교 검색에서 숨김 행이 빠지고 건수도 대표 행만 센다")
    void universitySearchExcludesHidden() {
        assertThat(searchPort.search("Leuven", null, 0, 20))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
        assertThat(searchPort.count("Leuven", null)).isEqualTo(1L);
    }

    @Test
    @DisplayName("숨김 행의 도메인으로 이메일 역조회하면 대표 행이 나온다")
    void emailDomainResolvesToCanonical() {
        assertThat(domainLookupPort.findByEmailDomain("student.kuleuven.be"))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
        assertThat(domainLookupPort.findByEmailDomain("kuleuven.be"))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
    }

    @Test
    @DisplayName("통합 카탈로그에서 숨김 행이 빠진다")
    void catalogExcludesHidden() {
        var page = catalogQuery.search(new SearchUniversityCatalogCommand("Leuven", null, null, 0, 20));
        assertThat(page.content())
                .extracting(UniversityCatalogResult::globalUnivId)
                .containsExactly(canonicalId);
        assertThat(page.totalElements()).isEqualTo(1L);
    }

    @Test
    @DisplayName("국가별 집계도 숨김 행을 세지 않는다")
    void countryCountExcludesHidden() {
        assertThat(catalogQuery.getCountries())
                .singleElement()
                .satisfies(c -> {
                    assertThat(c.countryCode()).isEqualTo("BE");
                    assertThat(c.universityCount()).isEqualTo(1L);
                });
    }

    @Test
    @DisplayName("숨김 행과 대표 행이 같은 도메인이어도 대표 행 하나만 나온다")
    void sharedDomainYieldsSingleCanonical() {
        jdbc.update("UPDATE global_universities SET domain = 'kuleuven.be' WHERE id = ?", hiddenId);
        assertThat(domainLookupPort.findByEmailDomain("kuleuven.be"))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
    }

    @Test
    @DisplayName("리포트 목록 키워드 검색에서도 숨김 행의 리포트가 빠진다")
    void reportKeywordSearchExcludesHidden() {
        var page = reportPort.findPageByLang("ko", "Leuven", 0, 20);
        assertThat(page.content())
                .extracting(UniversityReportSummaryResult::id)
                .containsExactly(canonicalReportId);
        assertThat(page.totalElements()).isEqualTo(1L);
    }

    @Test
    @DisplayName("리포트 목록에서 숨김 행의 리포트가 빠지고, 대학 미연결 리포트는 남는다")
    void reportListExcludesHidden() {
        Long unlinkedReportId = insertPublishedReport(null);

        var page = reportPort.findPageByLang("ko", null, 0, 20);
        assertThat(page.content())
                .extracting(UniversityReportSummaryResult::id)
                .containsExactlyInAnyOrder(canonicalReportId, unlinkedReportId);
        assertThat(page.totalElements()).isEqualTo(2L);
    }

    @Test
    @DisplayName("숨긴 행의 옛 이름으로 본교 검색하면 대표 행이 나온다")
    void universitySearchByHiddenNameFindsCanonical() {
        assertThat(searchPort.search("Katholieke", null, 0, 20))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
        assertThat(searchPort.count("Katholieke", null)).isEqualTo(1L);
    }

    @Test
    @DisplayName("숨긴 행의 옛 이름·다국어 이름으로 카탈로그 검색하면 대표 행이 나온다")
    void catalogSearchByHiddenNameFindsCanonical() {
        jdbc.update("INSERT INTO global_university_names (global_univ_id, lang, name) VALUES (?, 'nl', ?)",
                hiddenId, "Katholieke Hogeschool Leuven-oud");
        jdbc.update("INSERT INTO global_university_aliases (global_univ_id, alias) VALUES (?, ?)",
                hiddenId, "루벤가톨릭대");

        for (String keyword : new String[] {"Katholieke", "Hogeschool Leuven-oud", "루벤가톨릭대"}) {
            var page = catalogQuery.search(new SearchUniversityCatalogCommand(keyword, null, null, 0, 20));
            assertThat(page.content())
                    .as(keyword)
                    .extracting(UniversityCatalogResult::globalUnivId)
                    .containsExactly(canonicalId);
            assertThat(page.totalElements()).as(keyword).isEqualTo(1L);
        }
    }

    @Test
    @DisplayName("숨긴 행의 옛 이름으로 리포트 목록을 검색하면 대표 행의 리포트가 나온다")
    void reportSearchByHiddenNameFindsCanonical() {
        var page = reportPort.findPageByLang("ko", "Katholieke", 0, 20);
        assertThat(page.content())
                .extracting(UniversityReportSummaryResult::id)
                .containsExactly(canonicalReportId);
        assertThat(page.totalElements()).isEqualTo(1L);
    }

    @Test
    @DisplayName("교환대학 목록 검색·건수에서 숨김 행에 붙은 교환대학이 빠지고, 대학 미연결 교환대학은 남는다")
    void exchangeUniversitySearchExcludesHidden() {
        insertExchange(null, "Leuven Summer School");

        assertThat(exchangePort.search("Leuven", null, 0, 20))
                .extracting(u -> u.getNameEn())
                .containsExactlyInAnyOrder("KU Leuven", "Leuven Summer School");
        assertThat(exchangePort.count("Leuven", null)).isEqualTo(2L);
    }

    @Test
    @DisplayName("교환대학 국가별 집계도 숨김 행에 붙은 교환대학을 세지 않는다")
    void exchangeCountryCountExcludesHidden() {
        jdbc.update("UPDATE exchange_universities SET country = '벨기에'");

        assertThat(exchangePort.findCountries())
                .singleElement()
                .satisfies(c -> assertThat(c.universityCount()).isEqualTo(1L));
    }

    @Test
    @DisplayName("자기 자신을 가리키는 canonical_id 는 거부된다")
    void selfReferenceRejected() {
        assertThatThrownBy(() ->
                jdbc.update("UPDATE global_universities SET canonical_id = id WHERE id = ?", canonicalId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("추가 도메인으로 이메일 역조회하면 그 대학이 나온다(대소문자 무시)")
    void additionalDomainResolvesToUniversity() {
        jdbc.update("INSERT INTO global_university_domains (global_univ_id, domain) VALUES (?, 'kuleuven.ac.be')",
                canonicalId);
        assertThat(domainLookupPort.findByEmailDomain("KULeuven.ac.be"))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
    }

    @Test
    @DisplayName("숨김 행의 추가 도메인으로 이메일 역조회하면 대표 행이 나온다")
    void additionalDomainOfHiddenRowResolvesToCanonical() {
        jdbc.update("INSERT INTO global_university_domains (global_univ_id, domain) VALUES (?, 'old.kuleuven.be')",
                hiddenId);
        assertThat(domainLookupPort.findByEmailDomain("old.kuleuven.be"))
                .extracting(u -> u.getId().value())
                .containsExactly(canonicalId);
    }

    @Test
    @DisplayName("V65 는 대상 국내 대학의 대표 도메인을 바꾸고, 아직 메일을 받는 옛 도메인만 추가 도메인으로 남긴다")
    void koreanDomainRepairKeepsOnlyLiveOldDomains() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_code, domain, website) VALUES "
                + "(5647, 'Kyungpook National University', '한국', 'KR', 'kyungpook.ac.kr', 'http://www.kyungpook.ac.kr'), "
                + "(5743, 'Yeungnam University', '한국', 'KR', 'yeungnam.ac.kr', 'http://www.yeungnam.ac.kr'), "
                + "(5746, 'Yewon Arts University', '한국', 'KR', 'www.yewon.ac.kr', 'http://www.yewon.ac.kr')");
        Long unrelated = insertGlobal("Yeungnam Decoy College", "yeungnam.ac.kr"); // 같은 옛 도메인, 다른 학교 → 그대로

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V65__fix_kr_university_email_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        assertThat(domainOf(5647L)).isEqualTo("knu.ac.kr");
        assertThat(domainOf(5743L)).isEqualTo("yu.ac.kr");
        assertThat(domainOf(5746L)).isEqualTo("yewon.ac.kr");
        assertThat(domainOf(unrelated)).isEqualTo("yeungnam.ac.kr");
        assertThat(jdbc.queryForList(
                "SELECT domain FROM global_university_domains WHERE global_univ_id = 5647", String.class))
                .containsExactly("kyungpook.ac.kr");
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM global_university_domains WHERE global_univ_id IN (5743, 5746)", Long.class))
                .isZero();
        assertThat(domainLookupPort.findByEmailDomain("kyungpook.ac.kr"))
                .extracting(u -> u.getId().value()).containsExactly(5647L);
        assertThat(domainLookupPort.findByEmailDomain("knu.ac.kr"))
                .extracting(u -> u.getId().value()).containsExactly(5647L);
    }

    @Test
    @DisplayName("V66 은 국내 대학의 옛 영문명을 현재 이름으로 바꾸고 옛 이름은 검색 별칭으로 남긴다")
    void koreanNameRepairKeepsOldNameSearchable() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_code, domain) VALUES "
                + "(5523, 'Chonbuk National University', '한국', 'KR', 'jbnu.ac.kr'), "
                + "(5660, 'Korea Polytechnic University', '한국', 'KR', 'kpu.ac.kr'), "
                + "(5548, 'Dong Eui University', '한국', 'KR', 'deu.ac.kr')");
        // 새 이름을 이미 숨긴 중복 행이 쓰고 있으면(name_en UNIQUE) 그 학교는 건너뛴다.
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_code, domain, canonical_id) "
                + "VALUES (5565, 'Dong-Eui University', '한국', 'KR', 'dongeui.ac.kr', 5548)");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V66__kr_university_current_names.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        assertThat(nameOf(5523L)).isEqualTo("Jeonbuk National University");
        assertThat(nameOf(5660L)).isEqualTo("Tech University of Korea");
        assertThat(nameOf(5548L)).isEqualTo("Dong Eui University");
        assertThat(jdbc.queryForList(
                "SELECT alias FROM global_university_aliases WHERE global_univ_id = 5523", String.class))
                .containsExactly("Chonbuk National University");
        assertThat(searchPort.search("Chonbuk", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(5523L);
        assertThat(domainOf(5660L)).isEqualTo("tukorea.ac.kr");
        assertThat(domainLookupPort.findByEmailDomain("kpu.ac.kr"))
                .extracting(u -> u.getId().value()).containsExactly(5660L);
    }

    @Test
    @DisplayName("V67 은 동의대 대표 행과 숨김 중복 행의 이름·도메인을 맞바꿔 대표 행이 현재 이름·도메인을 갖게 한다")
    void dongEuiSwapGivesCanonicalTheCurrentNameAndDomain() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_code, domain, website) VALUES "
                + "(5548, 'Dong Eui University', '한국', 'KR', 'dongeui.ac.kr', 'http://www.dongeui.ac.kr')");
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_code, domain, website, canonical_id) "
                + "VALUES (5565, 'Dong-Eui University', '한국', 'KR', 'deu.ac.kr', 'http://www.deu.ac.kr', 5548)");
        jdbc.update("INSERT INTO exchange_universities (id, name_en, name_ko, global_univ_id, country, country_code) VALUES "
                + "(5680, 'Dong Eui University', '동의대학교', 5548, '한국', 'KR'), "
                + "(5697, 'Dong-Eui University', '동의대학교', 5565, '한국', 'KR')");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V67__swap_dong_eui_duplicate.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        assertThat(nameOf(5548L)).isEqualTo("Dong-Eui University");
        assertThat(domainOf(5548L)).isEqualTo("deu.ac.kr");
        assertThat(nameOf(5565L)).isEqualTo("Dong Eui University");
        assertThat(domainOf(5565L)).isEqualTo("dongeui.ac.kr");
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 5565", Long.class))
                .isEqualTo(5548L);
        assertThat(jdbc.queryForObject("SELECT name_en FROM exchange_universities WHERE id = 5680", String.class))
                .isEqualTo("Dong-Eui University");
        assertThat(jdbc.queryForObject("SELECT name_en FROM exchange_universities WHERE id = 5697", String.class))
                .isEqualTo("Dong Eui University");
        for (String domain : new String[] {"deu.ac.kr", "dongeui.ac.kr"}) {
            assertThat(domainLookupPort.findByEmailDomain(domain))
                    .extracting(u -> u.getId().value()).containsExactly(5548L);
        }
        assertThat(searchPort.search("Dong Eui", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(5548L);
    }

    @Test
    @DisplayName("V68 은 죽은 도메인을 현재 도메인으로 옮기고, 같은 학교의 중복 행을 숨기고, 국가 표기를 통일한다")
    void remainingCatalogRepairsMoveDomainsHideDuplicatesAndUnifyLabels() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain, website) VALUES "
                + "(5522, 'Chodang University', '한국', 'Korea, Republic of', 'KR', 'chodang.ac.kr', 'http://www.chodang.ac.kr'), "
                + "(5553, 'Dong Yang University of Technology', '한국', 'Korea, Republic of', 'KR', 'dytc.ac.kr', 'http://www.dytc.ac.kr'), "
                + "(5723, 'Shingyeong University', '한국', 'Korea, Republic of', 'KR', 'sgu.ac.kr', 'http://www.sgu.ac.kr'), "
                + "(5700, 'Silla University', '한국', 'Korea, Republic of', 'KR', 'silla.ac.kr', NULL), "
                + "(5688, 'Pusan Women''s University', '한국', 'Korea, Republic of', 'KR', 'pwc.ac.kr', NULL), "
                + "(5056, 'Korea University', '대한민국', 'Korea, Republic of', 'KR', 'korea.ac.kr', NULL), "
                + "(9839, 'INSEAD', '프랑스', 'France', 'FR', 'insead.edu', NULL), "
                + "(9921, 'Institut privé d''enseignement supérieur', '프랑스', 'France', 'FR', 'insead.edu', NULL), "
                + "(1492, 'Escuela Universitaria de Teología \"Fundación Cardenal Pironio\"', '아르헨티나', 'Argentina', 'AR', "
                + "  'iucbc.edu.ar', 'https://eut.edu.ar'), "
                + "(8914, 'Otero Junior College', '미국', 'United States', 'US', 'www.ojc.edu', 'http://WWW.OJC.EDU'), "
                + "(9529, 'Tyler Junior College', '미국', 'United States', 'US', 'www.tjc.edu', NULL), "
                + "(7001, 'Hanoi Test University', '베트남', 'Vietnam', 'VN', 'hanoi-test.edu.vn', NULL)");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V68__fix_remaining_university_catalog_errors.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 죽은 도메인 → 현재 도메인(옛 도메인은 메일을 안 받아 남기지 않는다)
        assertThat(domainOf(5522L)).isEqualTo("cdu.ac.kr");
        assertThat(domainLookupPort.findByEmailDomain("chodang.ac.kr")).isEmpty();
        // 교명 변경 + 도메인 이동, 옛 이름은 별칭, 살아 있는 두 번째 도메인은 추가 도메인
        assertThat(nameOf(5553L)).isEqualTo("Dongyang Mirae University");
        assertThat(domainOf(5553L)).isEqualTo("dongyang.ac.kr");
        assertThat(domainLookupPort.findByEmailDomain("dmu.ac.kr"))
                .extracting(u -> u.getId().value()).containsExactly(5553L);
        assertThat(searchPort.search("Dong Yang University of Technology", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(5553L);
        // 남의 학교(신경주대)가 쓰는 도메인을 떼어 낸다
        assertThat(nameOf(5723L)).isEqualTo("Hwasung Medi-Science University");
        assertThat(domainOf(5723L)).isEqualTo("hsmu.ac.kr");
        assertThat(domainLookupPort.findByEmailDomain("sgu.ac.kr")).isEmpty();
        // 같은 학교의 옛 이름 행은 대표 행으로 숨긴다
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 5688", Long.class))
                .isEqualTo(5700L);
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 9921", Long.class))
                .isEqualTo(9839L);
        assertThat(domainLookupPort.findByEmailDomain("insead.edu"))
                .extracting(u -> u.getId().value()).containsExactly(9839L);
        // 다른 학교의 도메인을 쓰던 행은 자기 웹사이트 도메인으로
        assertThat(domainOf(1492L)).isEqualTo("eut.edu.ar");
        // www. 접두 제거, 교명이 바뀐 학교는 현재 도메인
        assertThat(domainOf(9529L)).isEqualTo("tjc.edu");
        assertThat(nameOf(8914L)).isEqualTo("Otero College");
        assertThat(domainOf(8914L)).isEqualTo("otero.edu");
        // 국가 표기 통일
        assertThat(jdbc.queryForObject("SELECT country FROM global_universities WHERE id = 5056", String.class))
                .isEqualTo("한국");
        assertThat(jdbc.queryForObject("SELECT country_en FROM global_universities WHERE id = 7001", String.class))
                .isEqualTo("Viet Nam");
    }

    @Test
    @DisplayName("V69 는 리포트가 있는 대학의 없는 도메인을 현재 도메인으로 옮기고, 남의 학교 도메인을 쓰던 중복 행을 바로잡는다")
    void reportUniversityDomainRepairsAndForeignDomainDuplicate() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain, website) VALUES "
                + "(1542, 'University of Melbourne', '호주', 'Australia', 'AU', 'unimelb.edu', 'http://www.unimelb.edu.au'), "
                + "(7928, 'Kaohsiung Medical College', '대만', 'Taiwan', 'TW', 'kmc.edu.tw', 'http://www.kmc.edu.tw'), "
                + "(1816, 'Universidad Católica Boliviana, La Paz', '볼리비아', 'Bolivia', 'BO', 'ucb.edu.bo', NULL), "
                + "(1815, 'Universidad Católica Boliviana, Cochabamba', '볼리비아', 'Bolivia', 'BO', 'ucbcba.edu.bo', NULL), "
                + "(7831, 'University of Applied Sciences Chur', '스위스', 'Switzerland', 'CH', 'fh-htachur.ch', NULL), "
                + "(7875, 'HTW Chur - University of Applied Sciences HTW Chur', '스위스', 'Switzerland', 'CH', 'fh-htwchur.ch', NULL), "
                + "(8455, 'Staffordshire University', '영국', 'United Kingdom', 'GB', 'staffs.ac.uk', NULL), "
                + "(10131, 'City St George''s, University of London', '영국', 'United Kingdom', 'GB', 'citystgeorges.ac.uk', NULL), "
                + "(10132, 'City St George''s, University of London (II)', '영국', 'United Kingdom', 'GB', 'student.staffs.ac.uk', NULL)");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V69__fix_report_university_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 없는 도메인 → 현재 도메인, 학생 메일 서브도메인은 추가 도메인
        assertThat(domainOf(1542L)).isEqualTo("unimelb.edu.au");
        assertThat(domainLookupPort.findByEmailDomain("student.unimelb.edu.au"))
                .extracting(u -> u.getId().value()).containsExactly(1542L);
        // 교명 변경, 옛 이름은 별칭
        assertThat(nameOf(7928L)).isEqualTo("Kaohsiung Medical University");
        assertThat(domainOf(7928L)).isEqualTo("kmu.edu.tw");
        assertThat(searchPort.search("Kaohsiung Medical College", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(7928L);
        // 같은 대학의 다른 캠퍼스는 메일 도메인을 함께 쓴다(본교에서 고른다)
        assertThat(domainOf(1815L)).isEqualTo("ucb.edu.bo");
        assertThat(domainLookupPort.findByEmailDomain("ucb.edu.bo"))
                .extracting(u -> u.getId().value()).containsExactlyInAnyOrder(1815L, 1816L);
        // 리포트가 있는 행이 대표, 같은 학교의 다른 행은 숨긴다
        assertThat(nameOf(7831L)).isEqualTo("University of Applied Sciences of the Grisons");
        assertThat(domainOf(7831L)).isEqualTo("fhgr.ch");
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 7875", Long.class))
                .isEqualTo(7831L);
        assertThat(domainLookupPort.findByEmailDomain("fh-htwchur.ch"))
                .extracting(u -> u.getId().value()).containsExactly(7831L);
        // Staffordshire 학생 도메인을 쓰던 City St George's 중복 행: 자기 학교 옛 도메인으로 옮기고 숨긴다
        assertThat(domainOf(10132L)).isEqualTo("city.ac.uk");
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 10132", Long.class))
                .isEqualTo(10131L);
        assertThat(domainLookupPort.findByEmailDomain("student.staffs.ac.uk"))
                .extracting(u -> u.getId().value()).containsExactly(8455L);
        assertThat(domainLookupPort.findByEmailDomain("city.ac.uk"))
                .extracting(u -> u.getId().value()).containsExactly(10131L);
    }

    @Test
    @DisplayName("V70 은 죽은 도메인을 교체하고, 누구나 살 수 있는 빈 도메인은 비우고, 같은 학교 중복을 숨긴다")
    void remainingDomainRepairsReplaceClearAndHide() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain, website) VALUES "
                + "(9282, 'CUNY Macauly Honors College', '미국', 'United States', 'US', 'macauly.cuny.edu', 'https://macaulay.cuny.edu'), "
                + "(3494, 'Fachhochschule Heilbronn, Hochschule für Technik und Wirtschaft', '독일', 'Germany', 'DE', "
                + "  'fh-heilbronn.de', 'http://www.fh-heilbronn.de'), "
                + "(7106, 'University of Oradea', '루마니아', 'Romania', 'RO', 'uoradea.ro', NULL), "
                + "(7073, 'Oradea University', '루마니아', 'Romania', 'RO', 'oradeauniversity.co', NULL), "
                + "(7052, 'Universidad de Puerto Rico', '푸에르토리코', 'Puerto Rico', 'PR', 'upr.clu.edu', NULL), "
                + "(1110, 'University of Puerto Rico', '미국', 'United States', 'US', 'upr.edu', NULL), "
                + "(4083, 'University of Lucknow', '인도', 'India', 'IN', 'lucknowuniv.org', NULL), "
                + "(4010, 'Indian Institute of Information Technology, Guwahati', '인도', 'India', 'IN', 'iiitg.ac.in', "
                + "  'http://www.iimtrichy.ac.in')");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V70__fix_remaining_university_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 웹사이트가 가리키던 현재 도메인으로
        assertThat(domainOf(9282L)).isEqualTo("macaulay.cuny.edu");
        // 옛 FH → 현재 Hochschule, 옛 이름은 별칭
        assertThat(domainOf(3494L)).isEqualTo("hs-heilbronn.de");
        assertThat(nameOf(3494L)).isEqualTo("Hochschule Heilbronn");
        assertThat(searchPort.search("Fachhochschule Heilbronn", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(3494L);
        // 같은 학교 중복: 누구나 살 수 있던 도메인은 대표 행 도메인으로 바꾼 뒤 숨긴다
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 7073", Long.class))
                .isEqualTo(7106L);
        assertThat(domainLookupPort.findByEmailDomain("oradeauniversity.co")).isEmpty();
        // 국가 코드가 잘못 들어간 중복은 리포트가 있는 행 아래로
        assertThat(jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = 1110", Long.class))
                .isEqualTo(7052L);
        assertThat(domainLookupPort.findByEmailDomain("upr.edu"))
                .extracting(u -> u.getId().value()).containsExactly(7052L);
        // 누구나 등록할 수 있는 미등록 도메인은 비운다(검색에는 그대로)
        assertThat(domainOf(4083L)).isNull();
        assertThat(domainLookupPort.findByEmailDomain("lucknowuniv.org")).isEmpty();
        assertThat(searchPort.search("University of Lucknow", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(4083L);
        // 다른 학교를 가리키던 웹사이트
        assertThat(jdbc.queryForObject("SELECT website FROM global_universities WHERE id = 4010", String.class))
                .isEqualTo("https://www.iiitg.ac.in");
    }

    @Test
    @DisplayName("V71 은 ROR 도메인으로 죽은·비운 도메인을 복구하고, 소르본 두 행을 맞바꿔 통합하고, 단건 오류를 고친다")
    void rorDomainRepairsSorbonneMergeAndSingleFixes() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain, website, ror_id) VALUES "
                + "(167, 'Allegheny College', '미국', 'United States', 'US', 'alleg.edu', NULL, NULL), "
                + "(2456, 'Hunan Agricultural University', '중국', 'China', 'CN', NULL, NULL, NULL), "
                + "(3313, 'Université Paris-Sorbonne (Paris IV)', '프랑스', 'France', 'FR', 'paris4.sorbonne.fr', "
                + "  'http://www.paris4.sorbonne.fr', '025xed883'), "
                + "(20303, 'Sorbonne University', '프랑스', 'France', 'FR', 'sorbonne-universite.fr', "
                + "  'https://www.sorbonne-universite.fr', '02en5vm52'), "
                + "(3308, 'Sorbonne Université - Faculté des Sciences (Paris VI)', '프랑스', 'France', 'FR', 'jussieu.fr', NULL, NULL), "
                + "(1244, 'West Virginia University at Parkersburg', '미국', 'United States', 'US', 'westliberty.edu', NULL, NULL), "
                + "(1236, 'West Liberty State College', '미국', 'United States', 'US', 'wlsc.wvnet.edu', NULL, NULL), "
                + "(2256, 'Universidad de Las Américas', '칠레', 'Chile', 'CL', 'uamericas.cl', NULL, NULL), "
                + "(6123, 'Universidad de las Américas', '멕시코', 'Mexico', 'MX', 'udla.mx', NULL, NULL)");
        jdbc.update("INSERT INTO global_university_names (global_univ_id, lang, name, source) VALUES "
                + "(3313, 'ko', '파리 소르본대학교', 'exchange'), (20303, 'ko', '소르본 대학교', 'wikidata_ror')");
        jdbc.update("INSERT INTO exchange_universities (id, name_en, global_univ_id, country, country_code) VALUES "
                + "(2398, 'Universidad de Las Américas', 6123, '칠레', 'CL')");
        Long sorbonneReport = insertPublishedReport(3313L);

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V71__ror_university_domains_and_sorbonne.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // ROR 도메인: 죽은 도메인 교체, 비운 도메인 복구
        assertThat(domainOf(167L)).isEqualTo("allegheny.edu");
        assertThat(domainOf(2456L)).isEqualTo("hunau.edu.cn");
        // 소르본: 리포트가 붙은 3313 이 현재 정체성을 갖고, 옛 Paris IV·VI 행은 그 아래로 숨는다
        assertThat(nameOf(3313L)).isEqualTo("Sorbonne University");
        assertThat(domainOf(3313L)).isEqualTo("sorbonne-universite.fr");
        assertThat(jdbc.queryForObject("SELECT ror_id FROM global_universities WHERE id = 3313", String.class))
                .isEqualTo("02en5vm52");
        assertThat(jdbc.queryForObject(
                "SELECT name FROM global_university_names WHERE global_univ_id = 3313 AND lang = 'ko'", String.class))
                .isEqualTo("소르본 대학교");
        assertThat(nameOf(20303L)).isEqualTo("Université Paris-Sorbonne (Paris IV)");
        assertThat(jdbc.queryForList("SELECT canonical_id FROM global_universities WHERE id IN (20303, 3308)", Long.class))
                .containsOnly(3313L);
        for (String domain : new String[] {"sorbonne-universite.fr", "jussieu.fr", "paris4.sorbonne.fr"}) {
            assertThat(domainLookupPort.findByEmailDomain(domain))
                    .extracting(u -> u.getId().value()).containsExactly(3313L);
        }
        assertThat(searchPort.search("Paris IV", null, 0, 20))
                .extracting(u -> u.getId().value()).containsExactly(3313L);
        assertThat(jdbc.queryForObject("SELECT global_univ_id FROM university_report WHERE id = ?", Long.class, sorbonneReport))
                .isEqualTo(3313L);
        // 남의 학교 도메인을 갖던 행과 제 도메인을 잃었던 행
        assertThat(domainOf(1244L)).isEqualTo("wvup.edu");
        assertThat(domainOf(1236L)).isEqualTo("westliberty.edu");
        assertThat(nameOf(1236L)).isEqualTo("West Liberty University");
        // 칠레 교환대학 행이 칠레 대학을 가리킨다
        assertThat(jdbc.queryForObject("SELECT global_univ_id FROM exchange_universities WHERE id = 2398", Long.class))
                .isEqualTo(2256L);
    }

    @Test
    void researchedDomainRepairsMergersAndForeignDomains() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain) VALUES "
                + "(244, 'Briar Cliff College', '미국', 'United States', 'US', 'briar-cliff.edu'), "
                + "(434, 'Fitchburg State College', '미국', 'United States', 'US', 'fsc.edu'), "
                + "(99434, 'Fitchburg Squatter', '미국', 'United States', 'US', 'fitchburgstate.edu'), "
                + "(10146, 'Dallas College', '미국', 'United States', 'US', 'dallascollege.edu'), "
                + "(9482, 'Brookhaven College', '미국', 'United States', 'US', 'brookhavencollege.edu'), "
                + "(9483, 'Cedar Valley College', '미국', 'United States', 'US', 'cedarvalleycollege.edu'), "
                + "(7435, 'Higher Institute of Agriculture and Animal Husbandry', '르완다', 'Rwanda', 'RW', 'isae.ac.rw'), "
                + "(7439, 'National University of Rwanda', '르완다', 'Rwanda', 'RW', 'nur.ac.rw'), "
                + "(921, 'St. John''s College - Santa Fe', '미국', 'United States', 'US', 'sjcsf.edu'), "
                + "(922, 'St. Joseph College (CT)', '미국', 'United States', 'US', 'sjc.edu'), "
                + "(8169, 'Mimar Sinan University', '튀르키예', 'Turkey', 'TR', 'msu.edu.tr'), "
                + "(8679, 'Mimar Sinan Fine Arts University', '튀르키예', 'Turkey', 'TR', 'msgsu.edu.tr'), "
                + "(8666, 'Air Force Academy', '튀르키예', 'Turkey', 'TR', 'hho.edu.tr'), "
                + "(7936, 'National Chung Hsing University, Taipei', '대만', 'Taiwan', 'TW', 'nchulc.edu.tw'), "
                + "(7964, 'National Taipei University', '대만', 'Taiwan', 'TW', 'ntpu.edu.tw'), "
                + "(3809, 'Pontifcia Università Gregoriana', '바티칸', 'Holy See', 'VA', 'unigre.urbe.it'), "
                + "(4792, 'Pontifica Università Gregoriana', '이탈리아', 'Italy', 'IT', 'unigre.it'), "
                + "(1816, 'Universidad Católica Boliviana, La Paz', '볼리비아', 'Bolivia', 'BO', 'ucb.edu.bo'), "
                + "(1817, 'Universidad Católica Boliviana, Santa Cruz', '볼리비아', 'Bolivia', 'BO', 'ucbscz.edu.bo')");
        insertPublishedReport(9483L);
        insertPublishedReport(8169L);

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V72__fix_researched_university_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 교명 변경: 새 도메인·새 이름, 옛 이름은 별칭으로 검색된다
        assertThat(domainOf(244L)).isEqualTo("briarcliff.edu");
        assertThat(nameOf(244L)).isEqualTo("Briar Cliff University");
        assertThat(searchPort.search("Briar Cliff College", null, 0, 20))
                .extracting(u -> u.getId().value()).contains(244L);
        // 새 도메인을 다른 행이 이미 쓰면 건드리지 않는다
        assertThat(domainOf(434L)).isEqualTo("fsc.edu");
        // 통합된 학교: 후속 학교 아래로 숨는다. 리포트가 있는 행은 숨기지 않는다.
        assertThat(canonicalOf(9482L)).isEqualTo(10146L);
        assertThat(canonicalOf(9483L)).isNull();
        // 같은 후속 학교로 합쳐진 행끼리: 대표 행이 새 도메인·이름을 받고 나머지는 그 아래로
        assertThat(domainOf(7435L)).isEqualTo("ur.ac.rw");
        assertThat(nameOf(7435L)).isEqualTo("University of Rwanda");
        assertThat(canonicalOf(7439L)).isEqualTo(7435L);
        assertThat(domainLookupPort.findByEmailDomain("nur.ac.rw"))
                .extracting(u -> u.getId().value()).containsExactly(7435L);
        // 남의 학교 도메인을 갖던 행
        assertThat(domainOf(922L)).isEqualTo("usj.edu");
        assertThat(domainOf(921L)).isEqualTo("sjc.edu");
        assertThat(domainOf(8169L)).isEqualTo("msgsu.edu.tr");
        assertThat(canonicalOf(8679L)).isEqualTo(8169L);
        assertThat(domainLookupPort.findByEmailDomain("msgsu.edu.tr"))
                .extracting(u -> u.getId().value()).containsExactly(8169L);
        assertThat(domainOf(8666L)).isEqualTo("msu.edu.tr");
        assertThat(nameOf(8666L)).isEqualTo("National Defence University");
        assertThat(domainLookupPort.findByEmailDomain("msu.edu.tr"))
                .extracting(u -> u.getId().value()).containsExactly(8666L);
        // 옛 캠퍼스·나라가 다른 중복
        assertThat(canonicalOf(7936L)).isEqualTo(7964L);
        assertThat(canonicalOf(3809L)).isEqualTo(4792L);
        // 같은 대학 다른 캠퍼스는 학교 공용 메일을 함께 쓴다
        assertThat(domainOf(1817L)).isEqualTo("ucb.edu.bo");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    @Test
    void reresearchedDomainsRenamesMergersClosuresAndForeignDomain() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain) VALUES "
                + "(4848, 'Akita University of Economics and Law', '일본', 'Japan', 'JP', 'akeihou-u.ac.jp'), "
                + "(5446, 'Karaganda Buketov University', '카자흐스탄', 'Kazakhstan', 'KZ', 'ku.edu.kz'), "
                + "(5447, 'North Kazakhstan State University', '카자흐스탄', 'Kazakhstan', 'KZ', 'nkzu.kz'), "
                + "(5232, 'Saga University', '일본', 'Japan', 'JP', 'saga-u.ac.jp'), "
                + "(5230, 'Saga Medical School', '일본', 'Japan', 'JP', 'saga-med.ac.jp'), "
                + "(5259, 'Shimane University', '일본', 'Japan', 'JP', 'shimane-u.ac.jp'), "
                + "(5258, 'Shimane University, Faculty of Medicine', '일본', 'Japan', 'JP', 'shimane-med.ac.jp'), "
                + "(5046, 'Kochi University', '일본', 'Japan', 'JP', 'kochi-u.ac.jp'), "
                + "(5044, 'Kochi Medical School', '일본', 'Japan', 'JP', 'kochi-ms.ac.jp'), "
                + "(4903, 'Eichi University', '일본', 'Japan', 'JP', 'eichi-u.ac.jp'), "
                + "(5112, 'Matsusaka University', '일본', 'Japan', 'JP', 'mie-chukyo-u.ac.jp'), "
                + "(1742, 'Minsk State Linguistic University', '벨라루스', 'Belarus', 'BY', 'mslu.by'), "
                + "(99999, 'Belarusian State University of Foreign Languages', '벨라루스', 'Belarus', 'BY', 'bsufl-other.by')");
        insertPublishedReport(5044L);   // 리포트가 있으면 숨기지 않는다
        insertPublishedReport(5112L);   // 리포트가 있으면 폐교 표시도 하지 않는다

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V74__fix_reresearched_university_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 교명 변경 + 새 도메인, 옛 이름은 별칭으로 검색된다
        assertThat(domainOf(4848L)).isEqualTo("nau.ac.jp");
        assertThat(nameOf(4848L)).isEqualTo("North Asia University");
        assertThat(searchPort.search("Akita University of Economics", null, 0, 20))
                .extracting(u -> u.getId().value()).contains(4848L);
        // 같은 이름이 이미 있으면 이름은 그대로, 도메인만 바뀐다
        assertThat(nameOf(1742L)).isEqualTo("Minsk State Linguistic University");
        assertThat(domainOf(1742L)).isEqualTo("bsufl.by");
        // 남의 도메인: 5446 이 먼저 비켜야 5447 이 ku.edu.kz 를 받는다
        assertThat(domainOf(5446L)).isEqualTo("buketov.kz");
        assertThat(domainOf(5447L)).isEqualTo("ku.edu.kz");
        assertThat(domainLookupPort.findByEmailDomain("ku.edu.kz"))
                .extracting(u -> u.getId().value()).containsExactly(5447L);
        // 후속 학교 아래로 숨김 + 후속 학교가 메일 도메인을 받는다
        assertThat(canonicalOf(5230L)).isEqualTo(5232L);
        assertThat(domainOf(5232L)).isEqualTo("edu.cc.saga-u.ac.jp");
        assertThat(domainLookupPort.findByEmailDomain("cc.saga-u.ac.jp"))
                .extracting(u -> u.getId().value()).containsExactly(5232L);
        assertThat(domainLookupPort.findByEmailDomain("saga-med.ac.jp"))
                .extracting(u -> u.getId().value()).containsExactly(5232L);
        assertThat(canonicalOf(5258L)).isEqualTo(5259L);
        assertThat(domainLookupPort.findByEmailDomain("med.shimane-u.ac.jp"))
                .extracting(u -> u.getId().value()).containsExactly(5259L);
        assertThat(canonicalOf(5044L)).isNull();
        // 폐교
        assertThat(jdbc.queryForObject("SELECT inactive_reason FROM global_universities WHERE id = 4903", String.class))
                .isEqualTo("CLOSED");
        assertThat(jdbc.queryForObject("SELECT inactive_reason FROM global_universities WHERE id = 5112", String.class))
                .isNull();
    }

    @Test
    void thirdPassDomainsRenamesSeminaryMergeAndClosure() {
        jdbc.update("INSERT INTO global_universities (id, name_en, country, country_en, country_code, domain) VALUES "
                + "(1311, 'Rana Institute of Higher Education', '아프가니스탄', 'Afghanistan', 'AF', 'rihs.edu.af'), "
                + "(2796, 'Université de Mbuji Mayi', '콩고민주공화국', 'DR Congo', 'CD', NULL), "
                + "(7522, 'Université de Thiès', '세네갈', 'Senegal', 'SN', 'univ-thies.sn'), "
                + "(7980, 'TaiChung Healthcare and Management University', '대만', 'Taiwan', 'TW', 'thmu.edu.tw'), "
                + "(4861, 'Asia University', '일본', 'Japan', 'JP', 'asia-u.ac.jp'), "
                + "(5941, 'Kuala Lumpur Metropolitan University', '말레이시아', 'Malaysia', 'MY', 'klmu.edu.my'), "
                + "(99998, 'Some Other College', '말레이시아', 'Malaysia', 'MY', 'klmuc.edu.my'), "
                + "(9795, 'Interdenominational Theological Center', '미국', 'United States', 'US', 'itc.edu'), "
                + "(9797, 'Johnson C Smith Theological Seminary *', '미국', 'United States', 'US', 'smithseminary.org'), "
                + "(2669, 'Yanbian University of Science and Technology', '중국', 'China', 'CN', 'ybust.edu.cn')");

        var script = new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                new org.springframework.core.io.ClassPathResource("db/migration/V75__fix_third_pass_university_domains.sql"));
        script.execute(jdbc.getDataSource());
        script.execute(jdbc.getDataSource()); // 다시 돌려도 결과가 같다

        // 교명 변경 + 새 도메인, 옛 이름은 별칭으로 검색된다
        assertThat(domainOf(1311L)).isEqualTo("ru.edu.af");
        assertThat(nameOf(1311L)).isEqualTo("Rana University");
        assertThat(searchPort.search("Rana Institute of Higher", null, 0, 20))
                .extracting(u -> u.getId().value()).contains(1311L);
        // 도메인이 비어 있던 행도 채운다
        assertThat(domainOf(2796L)).isEqualTo("um.ac.cd");
        // 옛 도메인도 메일을 받으면 추가 도메인으로 남는다
        assertThat(domainOf(7522L)).isEqualTo("uidt.sn");
        assertThat(domainLookupPort.findByEmailDomain("univ-thies.sn"))
                .extracting(u -> u.getId().value()).containsExactly(7522L);
        // 다른 나라 같은 이름과 겹치지 않게 나라를 붙인다
        assertThat(nameOf(7980L)).isEqualTo("Asia University (Taiwan)");
        assertThat(nameOf(4861L)).isEqualTo("Asia University");
        // 새 도메인을 다른 행이 이미 쓰면 도메인은 그대로(이름은 바뀐다)
        assertThat(domainOf(5941L)).isEqualTo("klmu.edu.my");
        assertThat(nameOf(5941L)).isEqualTo("Kuala Lumpur Metropolitan University College");
        // 후속 학교 아래로 숨김
        assertThat(canonicalOf(9797L)).isEqualTo(9795L);
        assertThat(domainLookupPort.findByEmailDomain("smithseminary.org"))
                .extracting(u -> u.getId().value()).containsExactly(9795L);
        // 폐교
        assertThat(jdbc.queryForObject("SELECT inactive_reason FROM global_universities WHERE id = 2669", String.class))
                .isEqualTo("CLOSED");
    }

    private Long canonicalOf(Long id) {
        return jdbc.queryForObject("SELECT canonical_id FROM global_universities WHERE id = ?", Long.class, id);
    }

    private String nameOf(Long id) {
        return jdbc.queryForObject("SELECT name_en FROM global_universities WHERE id = ?", String.class, id);
    }

    private String domainOf(Long id) {
        return jdbc.queryForObject("SELECT domain FROM global_universities WHERE id = ?", String.class, id);
    }

    private Long insertGlobal(String nameEn, String domain) {
        return jdbc.queryForObject(
                "INSERT INTO global_universities (name_en, country, country_code, domain) "
                        + "VALUES (?, '벨기에', 'BE', ?) RETURNING id",
                Long.class, nameEn, domain);
    }

    private void insertExchange(Long globalId, String nameEn) {
        jdbc.update("INSERT INTO exchange_universities (global_univ_id, name_en, country_code) VALUES (?,?, 'BE')",
                globalId, nameEn);
    }

    private Long insertPublishedReport(Long globalId) {
        return jdbc.queryForObject(
                "INSERT INTO university_report (global_univ_id, status) VALUES (?, 'PUBLISHED') RETURNING id",
                Long.class, globalId);
    }
}
