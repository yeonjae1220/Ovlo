'use client'

import { useEffect, useMemo, useState } from 'react'
import ReactMarkdown from 'react-markdown'
import { useParams, useSearchParams } from 'next/navigation'
import { useRouter } from 'next/navigation'
import { useUniversityReport, useUniversityReportLanguages } from '../../hooks/useUniversity'
import { useI18n } from '../../i18n/I18nProvider'
import { SHOW_OUTBOUND_EXCHANGE } from '../../config/pilotFocus'
import { QueryErrorNotice } from '../../components/ui'
import VideoLinkSection from './VideoLinkSection'
import ReportEvidencePanel from './ReportEvidencePanel'
import { reportContents, reportSectionId } from '../../utils/reportContents'

const C = {
  bg:          'var(--color-bg)',
  card:        'var(--color-surface)',
  cardHeader:  'var(--color-surface-soft)',
  border:      'var(--color-border)',
  borderLight: 'var(--color-border-strong)',
  textPrimary: 'var(--color-text)',
  textSec:     'var(--color-text-secondary)',
  textMuted:   'var(--color-text-muted)',
  textDim:     'var(--color-text-dim)',
  activeBg:    'var(--color-info-soft)',
  activeBorder:'var(--color-info)',
  activeText:  'var(--color-info)',
  disabled:    'var(--color-surface-disabled)',
  danger:      'var(--color-danger)',
  success:     'var(--color-success)',
}

const LANG_LABEL: Record<string, string> = {
  ko: '한국어', en: 'English', ja: '日本語', zh: '中文', de: 'Deutsch', fr: 'Français', vi: 'Tiếng Việt',
}

interface ReportContent {
  costs?: { monthly_total?: string; currency?: string; rent?: string; food?: string; transport?: string }
  housing?: { dorm_available?: boolean; dorm_price?: string; dorm_type?: string }
  visa?: { type?: string; cost?: string; duration?: string; processing_days?: string }
  academics?: { difficulty?: string; workload?: string; gpa_req?: string; language_req?: string; deadline?: string }
  /** 재생성 리포트만 가진다: 정보 기준 시점과 출처 목록(본문 끝 Sources 와 같은 순서) */
  as_of?: string
  sources?: unknown[]
}

/** "스트라스클라이드 대학교 교환학생 가이드" → "스트라스클라이드 대학교" */
function stripReportSuffix(title: string) {
  return title
    .replace(/\s*[—–-]?\s*(교환학생\s*가이드|Exchange\s*(Student\s*)?Guide|Austauschführer|Leitfaden für Austauschstudierende|Guide d'échange|Guía de intercambio|Trao đổi sinh viên|交换生指南|交換学生ガイド|交換留学ガイド)\s*$/i, '')
    .replace(/^\s*(Guide d'échange|Hướng dẫn trao đổi sinh viên)\s*[–:-]?\s*/i, '')
    .replace(/:\s*$/, '')
    .trim()
}

function InfoCard({ icon, title, children }: { icon: string; title: string; children: React.ReactNode }) {
  return (
    <div style={{
      flex: 1, minWidth: 160, background: C.bg, borderRadius: 8,
      padding: '12px 14px', border: `1px solid ${C.border}`,
    }}>
      <div style={{ fontSize: 11, fontWeight: 700, color: C.textDim, textTransform: 'uppercase', marginBottom: 6 }}>
        {icon} {title}
      </div>
      {children}
    </div>
  )
}

export default function UniversityReportDetailPage() {
  const { t } = useI18n()
  const params = useParams()
  const id = params?.id as string | undefined
  const searchParams = useSearchParams()
  const router = useRouter()
  const reportId = Number(id)
  const [lang, setLang] = useState(searchParams?.get('lang') ?? 'en')

  const { data: report, isLoading, isError, refetch } = useUniversityReport(reportId, lang)
  const { data: langs = [] } = useUniversityReportLanguages(reportId)

  const body = report?.body ?? ''
  const contents = useMemo(() => reportContents(body), [body])

  useEffect(() => {
    // A direct fragment link may be loaded before the report body arrives.
    const fragment = window.location.hash.slice(1)
    if (contents.some((section) => section.id === fragment)) {
      document.getElementById(fragment)?.scrollIntoView()
    }
  }, [contents])

  const handleLang = (l: string) => {
    setLang(l)
    router.replace(`/university-reports/${reportId}?lang=${l}`)
  }

  if (isLoading) return <div style={{ padding: 40, color: C.textMuted }}>{t('univ.detail.loading')}</div>
  // 🔴 조회 실패를 아래 not-found 분기가 삼키면 '없다'는 **사실이 아닌 문장**이 뜬다 (GLOBAL-PIT-108).
  if (isError)   return <QueryErrorNotice onRetry={() => void refetch()} />
  if (!report)   return <div style={{ padding: 40, color: C.danger }}>{t('univ.detail.notFound')}</div>

  let parsed: ReportContent | null = null
  if (report.content) {
    try { parsed = typeof report.content === 'string' ? JSON.parse(report.content) : report.content }
    catch { /* ignore */ }
  }

  const availableLangs = langs.length ? langs : [report.lang]


  return (
    <div style={{ padding: '32px 20px', fontFamily: 'system-ui, sans-serif' }}>
      <button
        onClick={() => router.push(SHOW_OUTBOUND_EXCHANGE ? '/university-reports' : '/exchange-universities')}
        style={{ background: 'none', border: 'none', cursor: 'pointer', color: C.textMuted, fontSize: 14, marginBottom: 20, padding: 0 }}
      >
        {t('univ.detail.back')}
      </button>

      {/* 헤더 */}
      <div style={{ background: C.card, borderRadius: 12, padding: '20px 24px', marginBottom: 24, border: `1px solid ${C.border}` }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', flexWrap: 'wrap', gap: 12 }}>
          <h1 style={{ margin: 0, fontSize: 22, fontWeight: 800, color: C.textPrimary }}>{stripReportSuffix(report.title)}</h1>
          {availableLangs.length > 1 && (
            <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {availableLangs.map((l) => (
                <button
                  key={l}
                  onClick={() => handleLang(l)}
                  style={{
                    padding: '4px 12px', borderRadius: 16, fontSize: 12, cursor: 'pointer',
                    border: report.lang === l ? `2px solid ${C.activeBorder}` : `1px solid ${C.borderLight}`,
                    background: report.lang === l ? C.activeBg : 'transparent',
                    color: report.lang === l ? C.activeText : C.textMuted,
                    fontWeight: report.lang === l ? 700 : 400,
                  }}
                >
                  {LANG_LABEL[l] ?? l.toUpperCase()}
                </button>
              ))}
            </div>
          )}
        </div>
        {report.lang !== lang && <p role="status">{t('univ.detail.languageFallback', { language: LANG_LABEL[report.lang] ?? report.lang })}</p>}
      </div>

      {contents.length > 0 && (
        <nav className="report-contents" aria-label={t('univ.detail.contents')}>
          <details key={lang}>
            <summary>{t('univ.detail.contents')}</summary>
            <ul>
              {contents.map(({ id, title, depth }) => (
                <li key={id} className={depth === 3 ? 'report-contents__subsection' : undefined}>
                  <a href={`#${id}`}>{title}</a>
                </li>
              ))}
            </ul>
          </details>
        </nav>
      )}

      <ReportEvidencePanel content={parsed} />

      {/* AI 면책 고지 */}
      <div style={{
        padding: '10px 14px', marginBottom: 20, borderRadius: 6,
        background: C.disabled, border: `1px solid ${C.border}`,
        fontSize: 12, color: C.textDim,
      }}>
        {t('univ.detail.aiDisclaimer')}
      </div>

      {/* 요약 */}
      {report.summary && (
        <p style={{ margin: '0 0 20px', fontSize: 15, color: C.textSec, lineHeight: 1.8 }}>
          {report.summary}
        </p>
      )}

      {/* 구조화 정보 카드 */}
      {parsed && (
        <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', marginBottom: 24 }}>
          {parsed.costs && (parsed.costs.monthly_total || parsed.costs.rent) && (
            <InfoCard icon="💰" title={t('univ.detail.cost')}>
              {parsed.costs.monthly_total && (
                <div style={{ fontSize: 13, color: C.textSec, fontWeight: 600 }}>
                  {parsed.costs.monthly_total}
                </div>
              )}
              {parsed.costs.currency && (
                <div style={{ fontSize: 11, color: C.textMuted, marginTop: 2 }}>{parsed.costs.currency}</div>
              )}
              {parsed.costs.rent && (
                <div style={{ fontSize: 12, color: C.textMuted, marginTop: 4 }}>{t('univ.detail.rent')} {parsed.costs.rent}</div>
              )}
            </InfoCard>
          )}
          {parsed.housing && (
            <InfoCard icon="🏠" title={t('univ.detail.dorm')}>
              <div style={{ fontSize: 13, fontWeight: 600, color: parsed.housing.dorm_available === true ? C.success : C.textSec }}>
                {parsed.housing.dorm_available === true ? t('univ.detail.dormAvailable') : parsed.housing.dorm_available === false ? t('univ.detail.dormNotAvailable') : t('univ.detail.dormUnknown')}
              </div>
              {parsed.housing.dorm_price && (
                <div style={{ fontSize: 11, color: C.textMuted, marginTop: 2 }}>{parsed.housing.dorm_price}</div>
              )}
              {parsed.housing.dorm_type && (
                <div style={{ fontSize: 11, color: C.textMuted }}>{parsed.housing.dorm_type}</div>
              )}
            </InfoCard>
          )}
          {parsed.visa && (
            <InfoCard icon="🛂" title={t('univ.detail.visa')}>
              <div style={{ fontSize: 13, color: C.textSec, fontWeight: 600 }}>{parsed.visa.type ?? '-'}</div>
              {parsed.visa.cost && (
                <div style={{ fontSize: 11, color: C.textMuted, marginTop: 2 }}>{t('univ.detail.visaCost')} {parsed.visa.cost}</div>
              )}
              {parsed.visa.processing_days && (
                <div style={{ fontSize: 11, color: C.textMuted }}>{t('univ.detail.processing')} {parsed.visa.processing_days}</div>
              )}
            </InfoCard>
          )}
          {parsed.academics && (
            <InfoCard icon="📚" title={t('univ.detail.academics')}>
              {parsed.academics.difficulty && (
                <div style={{ fontSize: 12, color: C.textSec }}>{t('univ.detail.difficulty')} {parsed.academics.difficulty}</div>
              )}
              {parsed.academics.gpa_req && (
                <div style={{ fontSize: 12, color: C.textSec }}>GPA {parsed.academics.gpa_req}</div>
              )}
              {parsed.academics.language_req && (
                <div style={{ fontSize: 12, color: C.textSec }}>{t('univ.detail.languageReq')} {parsed.academics.language_req}</div>
              )}
              {parsed.academics.deadline && (
                <div style={{ fontSize: 12, color: C.textMuted, marginTop: 2 }}>{t('univ.detail.deadline')} {parsed.academics.deadline}</div>
              )}
            </InfoCard>
          )}
        </div>
      )}

      {/* 본문 */}
      {body && (
        <div style={{
          background: C.card, borderRadius: 10, padding: '20px 24px',
          border: `1px solid ${C.border}`, fontSize: 14, lineHeight: 1.9,
        }}>
          <ReactMarkdown
            components={{
              h2: ({ children, node }) => (
                <h2
                  id={node?.position ? reportSectionId(node.position.start.line) : undefined}
                  className="report-section"
                  tabIndex={-1}
                  style={{ fontSize: 16, fontWeight: 700, marginTop: 24, marginBottom: 8, color: C.textPrimary, borderBottom: `1px solid ${C.border}`, paddingBottom: 4 }}>
                  {children}
                </h2>
              ),
              h3: ({ children, node }) => (
                <h3
                  id={node?.position ? reportSectionId(node.position.start.line) : undefined}
                  className="report-section"
                  tabIndex={-1}
                  style={{ fontSize: 15, fontWeight: 600, marginTop: 18, marginBottom: 6, color: C.textPrimary }}>
                  {children}
                </h3>
              ),
              p: ({ children }) => (
                <p style={{ margin: '8px 0', color: C.textSec, lineHeight: 1.9 }}>
                  {children}
                </p>
              ),
              strong: ({ children }) => (
                <strong style={{ fontWeight: 700, color: C.textPrimary }}>
                  {children}
                </strong>
              ),
              em: ({ children }) => (
                <em style={{ fontStyle: 'italic', color: C.textSec }}>
                  {children}
                </em>
              ),
              ul: ({ children }) => (
                <ul style={{ paddingLeft: 22, margin: '8px 0' }}>
                  {children}
                </ul>
              ),
              ol: ({ children }) => (
                <ol style={{ paddingLeft: 22, margin: '8px 0' }}>
                  {children}
                </ol>
              ),
              li: ({ children }) => (
                <li style={{ margin: '4px 0', color: C.textSec }}>
                  {children}
                </li>
              ),
              hr: () => (
                <hr style={{ border: 'none', borderTop: `1px solid ${C.border}`, margin: '18px 0' }} />
              ),
            }}
          >
            {body}
          </ReactMarkdown>
        </div>
      )}

      <div style={{ marginTop: 24 }}>
        <VideoLinkSection globalUnivId={report.globalUnivId} locale={lang} />
      </div>
    </div>
  )
}
