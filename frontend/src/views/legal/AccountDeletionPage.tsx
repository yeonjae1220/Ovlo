'use client'

import LegalDocumentPage from './LegalDocumentPage'
import { ACCOUNT_DELETION } from './accountDeletion'

type Props = { original?: boolean }

/** 로그인 없이 열리는 계정 삭제 안내. Play Console 의 '계정 삭제 URL' 로 등록하는 페이지다. */
export default function AccountDeletionPage({ original = false }: Props) {
  return (
    <LegalDocumentPage
      documents={ACCOUNT_DELETION}
      related={{ href: '/privacy', labelKey: 'legal.viewPrivacy' }}
      path="/account-deletion"
      original={original}
    />
  )
}
