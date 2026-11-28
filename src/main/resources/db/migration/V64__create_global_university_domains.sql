-- ============================================================================
-- V64: 대학 추가 이메일 도메인 테이블
-- ----------------------------------------------------------------------------
-- global_universities.domain 은 대학당 하나라, 도메인을 바꾼 학교(예: 경북대 kyungpook.ac.kr → knu.ac.kr)의
-- 옛 도메인 메일을 쓰는 학생은 학교 메일로 인증할 수 없었다. 이 테이블은 대표 도메인 외에 학교 메일로
-- 인정할 도메인을 담는다. 학교 메일 역조회(UniversityDomainLookupPort)만 이 테이블을 본다.
-- 도메인은 소문자·앞뒤 공백 없음·www. 없음으로 저장한다(학생 메일 주소에는 www. 가 붙지 않는다).
-- source: manual(사람이 넣음) | migration(마이그레이션이 넣음).
-- 되돌리기: DROP TABLE global_university_domains.
-- ============================================================================

CREATE TABLE IF NOT EXISTS global_university_domains (
    id             BIGSERIAL    PRIMARY KEY,
    global_univ_id BIGINT       NOT NULL REFERENCES global_universities(id) ON DELETE CASCADE,
    domain         VARCHAR(255) NOT NULL,
    source         VARCHAR(20)  NOT NULL DEFAULT 'manual',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_gud_univ_domain UNIQUE (global_univ_id, domain),
    CONSTRAINT chk_gud_domain_normalized CHECK (
        domain = lower(btrim(domain)) AND length(domain) > 0 AND domain NOT LIKE 'www.%'
    )
);

CREATE INDEX IF NOT EXISTS idx_gud_domain ON global_university_domains(domain);

COMMENT ON TABLE global_university_domains IS '대표 도메인 외에 학교 메일로 인정하는 추가 도메인(옛 도메인 등) — 학교 메일 역조회 전용';
