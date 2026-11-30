package me.yeonjae.ovlo.adapter.out.persistence.repository;

import me.yeonjae.ovlo.adapter.out.persistence.entity.GlobalUniversityJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 콘텐츠(리포트/후기) 보유 대학 통합 검색용 네이티브 쿼리.
 *
 * <p>집합 = (global_universities ⋈ 리포트/후기) ∪ (글로벌 미연결 후기 대학).
 * LATERAL + LIMIT 1 로 글로벌 대학당 정확히 한 행을 보장 → 검색/카운트 정합성 유지.</p>
 *
 * <p>한 대학에 교환대학 행이 여러 개(직접 넣은 시드 + 마스터 유래)일 수 있다. 어느 행을 고르느냐가
 * 표시 한글명·도시와 후기 링크({@code exchange_univ_id})를 정하므로 순서를 고정한다:
 * 후기가 달린 행 → 한글명이 있는 행 → id 가 작은 행.</p>
 *
 * <p>엔티티 타입은 형식상 {@link GlobalUniversityJpaEntity} 를 지정하되 실제로는
 * {@code Object[]} 행으로 조회한다(컬럼 순서 고정, 어댑터에서 수동 매핑).</p>
 */
public interface UniversityCatalogJpaRepository extends JpaRepository<GlobalUniversityJpaEntity, Long> {

    // Restrict the lateral lookup to content-bearing universities before ranking exchange rows.
    String CONTENT_UNIVERSITY_IDS = """
            WITH reviewed_exchange AS MATERIALIZED (
                SELECT DISTINCT university_id
                FROM exchange_video_reviews
                WHERE unavailable_since IS NULL
            ), content_university_ids AS MATERIALIZED (
                SELECT global_univ_id
                FROM university_report
                WHERE status = 'PUBLISHED' AND global_univ_id IS NOT NULL
                UNION
                SELECT e.global_univ_id
                FROM reviewed_exchange v
                JOIN exchange_universities e ON e.id = v.university_id
                WHERE e.global_univ_id IS NOT NULL
            )
            """;

    String CONTENT_SET = """
            SELECT gu.id                                  AS global_univ_id,
                   eu.id                                  AS exchange_univ_id,
                   r.id                                   AS report_id,
                   gu.name_en                             AS name_en,
                   COALESCE(eu.name_ko, gu.local_name,
                            (SELECT gn.name FROM global_university_names gn
                             WHERE gn.global_univ_id = gu.id AND gn.lang = 'ko' LIMIT 1)) AS name_ko,
                   COALESCE(gu.country, eu.country)       AS country,
                   upper(btrim(COALESCE(gu.country_code, eu.country_code))) AS country_code,
                   COALESCE(gu.city, eu.city)             AS city
            FROM content_university_ids candidate
            JOIN global_universities gu ON gu.id = candidate.global_univ_id
            LEFT JOIN university_report r
                   ON r.global_univ_id = gu.id AND r.status = 'PUBLISHED'
            LEFT JOIN LATERAL (
                   SELECT e.id, e.name_ko, e.country, e.country_code, e.city
                   FROM exchange_universities e
                   WHERE e.global_univ_id = gu.id
                   ORDER BY EXISTS (SELECT 1 FROM exchange_video_reviews v
                                    WHERE v.university_id = e.id
                                      AND v.unavailable_since IS NULL) DESC,
                            (NULLIF(btrim(e.name_ko), '') IS NOT NULL) DESC,
                            e.id
                   LIMIT 1
            ) eu ON true
            WHERE gu.canonical_id IS NULL
              AND gu.inactive_reason IS NULL
            UNION ALL
            SELECT NULL              AS global_univ_id,
                   eu.id             AS exchange_univ_id,
                   NULL              AS report_id,
                   eu.name_en        AS name_en,
                   eu.name_ko        AS name_ko,
                   eu.country        AS country,
                   upper(btrim(eu.country_code)) AS country_code,
                   eu.city           AS city
            FROM reviewed_exchange v
            JOIN exchange_universities eu ON eu.id = v.university_id
            WHERE eu.global_univ_id IS NULL
            """;

    // Resolve matching names and aliases once, including names from rows merged into the result.
    String SEARCH_UNIVERSITY_IDS = CONTENT_UNIVERSITY_IDS + """
            , matching_university_ids AS MATERIALIZED (
                SELECT DISTINCT COALESCE(gu.canonical_id, gu.id) AS global_univ_id
                FROM (
                    SELECT global_univ_id
                    FROM global_university_names
                    WHERE name ILIKE '%' || :keyword || '%'
                    UNION ALL
                    SELECT global_univ_id
                    FROM global_university_aliases
                    WHERE alias ILIKE '%' || :keyword || '%'
                    UNION ALL
                    SELECT id
                    FROM global_universities
                    WHERE canonical_id IS NOT NULL AND name_en ILIKE '%' || :keyword || '%'
                ) matched
                JOIN global_universities gu ON gu.id = matched.global_univ_id
                WHERE :keyword IS NOT NULL
            )
            """;

    String KEYWORD_MATCH = """
            (:keyword IS NULL
             OR t.name_en ILIKE '%' || :keyword || '%'
             OR t.name_ko ILIKE '%' || :keyword || '%'
             OR t.global_univ_id IN (SELECT global_univ_id FROM matching_university_ids))
            """;

    /**
     * 표시 언어 이름. ko 는 통합 한글명(name_ko), en 은 영문명, 그 외는 다국어 이름 테이블에서
     * 그 언어 라벨을 찾는다. 없으면 NULL — 호출자가 영문으로 폴백한다.
     */
    String NAME_LOCAL = """
            CASE WHEN :lang = 'ko' THEN t.name_ko
                 WHEN :lang = 'en' THEN t.name_en
                 ELSE (SELECT gn.name FROM global_university_names gn
                       WHERE gn.global_univ_id = t.global_univ_id AND gn.lang = :lang LIMIT 1)
            END
            """;

    @Query(value = SEARCH_UNIVERSITY_IDS + "SELECT t.global_univ_id, t.exchange_univ_id, t.report_id, "
            + "t.name_en, t.name_ko, " + NAME_LOCAL + " AS name_local, "
            + "t.country, t.country_code, t.city "
            + "FROM (" + CONTENT_SET + ") t "
            + "WHERE " + KEYWORD_MATCH
            + "  AND (:countryCode IS NULL OR t.country_code = :countryCode) "
            + "ORDER BY (t.report_id IS NOT NULL) DESC, "
            + "         (t.exchange_univ_id IS NOT NULL) DESC, "
            + "         t.name_en NULLS LAST, "
            + "         t.global_univ_id NULLS LAST, "  // 동명(name_en 중복) 대학 페이징 안정성 보장
            + "         t.exchange_univ_id NULLS LAST "
            + "LIMIT :limit OFFSET :offset",
            nativeQuery = true)
    List<Object[]> search(@Param("keyword") String keyword,
                          @Param("countryCode") String countryCode,
                          @Param("lang") String lang,
                          @Param("limit") int limit,
                          @Param("offset") int offset);

    @Query(value = SEARCH_UNIVERSITY_IDS + "SELECT COUNT(*) FROM (" + CONTENT_SET + ") t "
            + "WHERE " + KEYWORD_MATCH
            + "  AND (:countryCode IS NULL OR t.country_code = :countryCode)",
            nativeQuery = true)
    long countSearch(@Param("keyword") String keyword,
                     @Param("countryCode") String countryCode);

    /** 콘텐츠 보유 대학을 국가별 집계 — 컬럼 순서: country, country_code, university_count */
    @Query(value = CONTENT_UNIVERSITY_IDS + "SELECT MIN(t.country), t.country_code, COUNT(*) AS university_count "
            + "FROM (" + CONTENT_SET + ") t "
            + "WHERE t.country_code ~ '^[A-Z]{2}$' "
            + "GROUP BY t.country_code "
            + "ORDER BY t.country_code",
            nativeQuery = true)
    List<Object[]> findCountries();
}
