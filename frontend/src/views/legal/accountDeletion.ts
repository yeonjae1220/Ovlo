/**
 * 계정 삭제 안내 — Google Play '계정 삭제' 정책이 요구하는, 앱 밖에서 열 수 있는 공개 페이지의 본문.
 * 삭제·보관 항목과 기간은 개인정보처리방침 5항과 같아야 한다. 방침을 바꾸면 여기도 같이 바꾼다.
 * 한국어가 정본이고, 번역이 없는 UI 언어는 영어를 보여 준다.
 */
import type { LegalDocuments } from './legalContent'
import { LEGAL_CONTACT } from './legalConstants'

export const ACCOUNT_DELETION: LegalDocuments = {
  ko: {
    version: 'v1',
    updatedAt: '2026-12-21',
    title: 'Ovlo 계정 삭제 안내',
    intro:
      'Ovlo(교환학생 커뮤니티) 계정과 그 계정에 딸린 데이터를 삭제하는 방법입니다. 앱이나 웹에서 직접 탈퇴할 수 있고, 로그인할 수 없으면 이메일로 요청할 수 있습니다.',
    sections: [
      {
        heading: '1. 앱·웹에서 직접 삭제',
        paragraphs: ['Ovlo 앱 또는 웹사이트(ovlo.mungji.com)에서 다음 순서로 탈퇴합니다. 탈퇴는 바로 처리되며 되돌릴 수 없습니다.'],
        bullets: [
          '삭제할 계정으로 로그인합니다.',
          '내 프로필 화면을 엽니다.',
          '화면 아래의 "회원 탈퇴"를 누르고 확인합니다.',
          'Apple로 로그인한 계정은 탈퇴할 때 Apple 인증을 한 번 더 거칩니다. 이 인증은 웹사이트와 iOS 앱에서만 할 수 있어, Android 앱에서는 웹사이트에서 탈퇴해 주세요.',
        ],
      },
      {
        heading: '2. 이메일로 삭제 요청',
        paragraphs: [
          `로그인할 수 없거나 앱을 이미 지웠다면 ${LEGAL_CONTACT} 으로 요청할 수 있습니다. 가입한 이메일 주소에서 보내고, 제목에 "계정 삭제 요청"이라고 적어 주세요.`,
          '운영자가 본인 확인을 거쳐 요청을 받은 날부터 10일 이내에 처리하고 결과를 회신합니다. 다른 주소에서 보낸 요청은 본인 확인을 위해 추가 정보를 여쭐 수 있습니다.',
        ],
      },
      {
        heading: '3. 삭제되는 데이터',
        paragraphs: ['탈퇴하면 다음 데이터를 즉시 삭제하거나 누구인지 알 수 없게 처리합니다.'],
        bullets: [
          '계정 정보(이메일, 닉네임, 이름, 소속 대학 등 프로필): 식별할 수 없게 처리',
          '올린 파일(프로필 사진, 첨부 파일): 삭제',
          '학교 이메일 인증 기록: 삭제',
          '대학 국제처 질문·답변과 상담 내용: 삭제',
          '캘린더 개인 일정과 학교 일정 관리자 신청: 삭제',
          '차단 기록: 삭제',
          'Apple로 로그인한 계정: Apple ID와 Ovlo의 연결 해제',
        ],
      },
      {
        heading: '4. 남는 데이터와 보관 기간',
        paragraphs: ['다음은 탈퇴한 뒤에도 정해진 기간 동안 남습니다.'],
        bullets: [
          '게시글·댓글·채팅 메시지·중고거래 글: 삭제하지 않고 다른 이용자에게 보이지 않게 숨깁니다. 작성자 계정은 식별할 수 없게 처리된 상태입니다. 글 자체를 지우려면 탈퇴하기 전에 직접 삭제해 주세요.',
          '신고 기록: 처리가 끝난 날(중고거래 신고는 접수한 날)부터 1년이 지나면 신고한 회원·신고 대상·사유를 지우고, 통계용으로 신고 유형·처리 결과·날짜만 남깁니다.',
          '국제처 안내 이용 시각과 처리 결과: 본문 없이 통계용으로 남습니다.',
          '접속 기록(IP 주소, 접속 시각, 요청 경로, 회원 번호): 3개월(「통신비밀보호법」)',
          '데이터베이스 백업: 삭제한 정보도 백업본이 순차 삭제될 때까지 백업 안에 남아 있을 수 있습니다. 백업본은 장애 복구에만 씁니다.',
        ],
      },
      {
        heading: '5. 계정을 유지하면서 일부만 삭제',
        paragraphs: [
          `프로필 화면에서 프로필 사진·자기소개 등을 직접 고치거나 지울 수 있고, 내가 쓴 게시글·댓글·중고거래 글은 각 화면에서 삭제할 수 있습니다. 그 밖의 삭제 요청은 ${LEGAL_CONTACT} 으로 보내 주세요.`,
        ],
      },
      {
        heading: '6. 문의',
        paragraphs: [`계정 삭제에 관한 문의: ${LEGAL_CONTACT}. 개인정보 처리 전반은 개인정보처리방침을 참고해 주세요.`],
      },
    ],
  },
  en: {
    version: 'v1',
    updatedAt: '2026-12-21',
    title: 'Delete your Ovlo account',
    intro:
      'This page explains how to delete your Ovlo (exchange student community) account and the data that belongs to it. You can delete it yourself in the app or on the web, or ask us by email if you cannot sign in.',
    sections: [
      {
        heading: '1. Delete it yourself in the app or on the web',
        paragraphs: ['In the Ovlo app or on the website (ovlo.mungji.com), follow these steps. Deletion takes effect immediately and cannot be undone.'],
        bullets: [
          'Sign in with the account you want to delete.',
          'Open your profile screen.',
          'Tap "Delete account" at the bottom of the screen and confirm.',
          'Accounts that use Sign in with Apple are asked to confirm with Apple once more. That step works only on the website and in the iOS app, so on the Android app please delete the account from the website.',
        ],
      },
      {
        heading: '2. Request deletion by email',
        paragraphs: [
          `If you cannot sign in or have already removed the app, write to ${LEGAL_CONTACT}. Send the message from the email address you signed up with and put "Account deletion request" in the subject.`,
          'We verify that the request comes from the account owner, delete the account within 10 days of receiving the request, and reply with the result. If the request comes from a different address we may ask for more information to verify your identity.',
        ],
      },
      {
        heading: '3. Data that is deleted',
        paragraphs: ['When you delete your account we immediately delete or de-identify the following.'],
        bullets: [
          'Account data (email, nickname, name, university and other profile details): de-identified',
          'Files you uploaded (profile photo, attachments): deleted',
          'School email verification records: deleted',
          'International office questions, answers and consultations: deleted',
          'Calendar personal events and applications to manage a university calendar: deleted',
          'Blocks: deleted',
          'Accounts that use Sign in with Apple: Ovlo is disconnected from your Apple ID',
        ],
      },
      {
        heading: '4. Data that is kept, and for how long',
        paragraphs: ['The following remains for a limited time after deletion.'],
        bullets: [
          'Posts, comments, chat messages and marketplace listings: not deleted, but hidden from other members. The author account is already de-identified. To remove the content itself, delete it yourself before deleting your account.',
          'Reports: one year after a report is resolved (for marketplace reports, one year after it is filed), we remove the reporting member, the reported target and the reason, keeping only the report type, outcome and dates for statistics.',
          'International office guidance: the time of use and the outcome remain for statistics, without the text.',
          'Access logs (IP address, time, request path, member number): 3 months (Protection of Communications Secrets Act of Korea)',
          'Database backups: deleted data may remain in a backup until that backup is deleted in turn. Backups are used only for disaster recovery.',
        ],
      },
      {
        heading: '5. Delete some data without deleting your account',
        paragraphs: [
          `On your profile screen you can edit or remove your profile photo, bio and other details, and you can delete your own posts, comments and marketplace listings on their screens. For any other deletion request, write to ${LEGAL_CONTACT}.`,
        ],
      },
      {
        heading: '6. Contact',
        paragraphs: [`Questions about account deletion: ${LEGAL_CONTACT}. For how we handle personal data in general, see the Privacy Policy.`],
      },
    ],
  },
}
