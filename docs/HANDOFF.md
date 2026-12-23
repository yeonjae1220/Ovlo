# Ovlo 인수인계 (2026-12-24 기준)

다른 Claude 계정·새 세션에서 이 문서만 읽고 이어서 작업할 수 있도록 정리한 문서다.
아래 상태는 2026-12-24에 `git`·`gh`·운영 응답으로 직접 확인한 값이다. 이어받을 때는 맨 아래 "시작할 때 확인" 명령으로 다시 대조한다.

## 1. 한눈에 보기

- **지금 결정 대기 중인 것**: [PR #53](https://github.com/yeonjae1220/Ovlo/pull/53) 머지 여부. CI 통과, 충돌 없음. 머지하면 곧바로 운영에 배포된다.
- **전체 일정을 막고 있는 것**: Android 업로드 키 생성. 사용자가 직접 해야 하고, 그 뒤에야 Play 비공개 테스트 14일을 시작할 수 있다.
- **운영 상태**: `main` = `75ddb63`, 2026-12-21 배포 성공. Flyway V75까지 적용됨. `https://ovlo.mungji.com/account-deletion` 200.
- **이 문서**: `main`에서 딴 `docs/handoff-2026-12-24` 브랜치의 PR로 올렸다. 문서만 바뀐 머지는 운영 재배포를 일으키지 않는다(`deploy.yml`의 `paths-ignore`).
- **Mac 작업 폴더** (`~/Desktop/Project/Ovlo`): 브랜치 `claude/sweet-hellman-b187eb`(= PR #53)에 커밋 안 된 것이 세 개 있다(작성 시점 기준).
  - `docs/HANDOFF.md` — 이 문서의 사본(미추적). 위 PR이 머지된 뒤에는 지워도 된다.
  - `docs/development-handoff.md` — 같은 시각에 **다른 세션이** 만든 인수인계 문서(미추적, 이 PR에 포함 안 됨). 11~12월 변경 이력과 기능별 설계 문서 안내 중심이라 이 문서와 겹치지 않는다. 있으면 함께 읽는다.
  - `README.md` — 위 문서로 가는 링크 한 줄 추가(수정됨). 역시 다른 세션의 변경이다.
  - 셋 다 PR #53과 무관하므로 **PR #53 브랜치에 커밋하지 말 것**.

## 2. 최근 세션에서 끝낸 일 (2026-12-21 ~ 22)

| 작업 | PR | 상태 |
|---|---|---|
| 도메인 없는 대학 3차 조사 반영 (V75) | #158 | 머지·배포, 운영 `flyway_schema_history`에 75 success 확인 |
| Android 릴리스 서명 설정 | #160 | 머지·배포. 키가 없어 실제 `bundleRelease`는 돌려 보지 않음 |
| 공개 계정 삭제 안내 페이지 + 빌드 시 `versionCode` 덮어쓰기 | #161 | 머지·배포. `/account-deletion`, `/account-deletion/ko` 운영 200, 사이트맵 반영 |
| 대학 게시판 글·댓글 소속 인증 게이트 | #53 | 최신 `main` 위로 리베이스, CI 통과. **머지 안 함** |

#161에서 정해 둔 문구 두 가지는 사용자 확인이 아직 없다.

- 이메일 삭제 요청을 "받은 날부터 10일 이내 처리"로 적었다(운영자의 약속 문구).
- 개발자 이름을 "Ovlo"·"운영자"로만 적었다. Play 스토어 등록 이름이 정해지면 `frontend/src/views/legal/accountDeletion.ts`를 맞춰야 한다.

## 3. 열린 PR

### #53 — 대학 게시판 소속 게이트 (결정 대기)

- 브랜치 `claude/sweet-hellman-b187eb`, HEAD `df7a897`, `main`보다 2커밋 앞, MERGEABLE/CLEAN.
- 내용: `LocationScope.UNIVERSITY` 게시판의 글·댓글 작성에 그 대학의 **활성** `VerificationCredential`을 요구한다. 없으면 `403 POST_FORBIDDEN`. 근거는 `docs/adr/0015-university-board-membership-gate.md`.
- 지금 운영은 STUDENT 이상이면 어느 대학 게시판에나 쓸 수 있는 상태다(이 PR이 닫으려는 구멍).
- 리베이스 때 바꾼 것: 댓글은 차단 검사 → 소속 검사 순서(차단 관계면 404), ADR 번호 0005 → 0015, 댓글 테스트 2건을 `SaveCommentPort.insertComment` 경로에 맞춤, 여정 통합 테스트는 인증 자격 발급 뒤 글을 쓰도록 수정.
- 로컬 검증(JDK 21): 단위 1,131건 통과, 통합 334건 중 실패 0·건너뜀 10.
- **머지 전에 알아야 할 것**
  - 머지 = 운영 배포. 미인증 회원은 대학 게시판에서 403을 받는다.
  - 프론트가 이 403을 어떻게 보여주는지는 **확인하지 않았다**.
  - 미인증 회원도 대학 게시판을 만들 수는 있는데, 만든 뒤 자기 게시판에 글을 못 쓴다. 게시판 생성 게이트는 이 PR 범위 밖이라 손대지 않았다.
  - 머지 방식은 squash·rebase가 아니라 **merge commit** (위키가 해시를 인용함, GLOBAL-PIT-130).

### #28 — Renovate non-major 의존성

"Build and Test", "Frontend build", `renovate/artifacts` 전부 실패. 원인은 아직 보지 않았다.

### #15 — `/admin` ingress 라우팅

2026-06-25 이후 방치, `main`과 충돌(CONFLICTING). 리베이스할지 닫을지 정해야 한다.

## 4. 남은 일

### 사용자가 직접 해야 하는 일 (Android 출시 경로)

1. 업로드 키를 **레포 밖**에 만들고 `frontend/android/keystore.properties`를 채운다. 형식은 `keystore.properties.example`. 이 파일은 `.gitignore`에 걸려 있다(확인함).
2. AAB 빌드 후 Play Console 내부 테스트 트랙에 올린다.
   ```bash
   ./gradlew bundleRelease -PovloVersionCode=<이전보다 큰 정수> -PovloVersionName=<x.y.z>
   ```
3. Play App Signing 지문을 `assetlinks.json`에 추가한다. 지금은 지문이 1개뿐이라, 빠지면 스토어 빌드에서 앱 링크(OAuth 콜백)가 깨진다.
4. 비공개 테스트에 테스터 12명을 넣어 14일을 시작한다.
5. Play Console 계정 삭제 URL 칸에 `https://ovlo.mungji.com/account-deletion`을 넣는다.

### Claude가 이어서 할 수 있는 일 (우선순위 순)

1. **#53 머지** (사용자 승인 후) → 배포 확인 → 프론트 403 표시 점검.
2. **푸시 알림(B1)** — iOS "웹 래퍼" 리젝 대응에 가장 효과가 큰 2~3주 작업. 1차 출시에 넣을지 **결정이 먼저** 필요하다.
3. **작은 정리** — `ITSAppUsesNonExemptEncryption = NO`를 `frontend/ios/App/App/Info.plist`에 추가(아직 없음, 확인함), #15 처리, #28 실패 원인 확인.
4. **백엔드 P1 백로그** — 트랜잭션 경계(H-10·H-11), 무제한 로드·N+1.

### 사용자 결정이 필요한 것

- #53 머지 여부
- 푸시 알림을 1차 출시에 넣을지
- iPad 지원 여부, 스토어 표시 이름·카테고리 (`docs/mobile-store-release-plan.md` 5장)
- Apple 로그인은 코드가 배포돼 있지만 꺼져 있다. 켜는 순서는 같은 문서 3.1절. 버튼(`APPLE_SERVICES_ID`)을 켜기 **전에** `ovlo-secret`에 `APPLE_TEAM_ID`·`APPLE_KEY_ID`·`APPLE_PRIVATE_KEY`를 넣어야 한다. 안 그러면 Apple 회원의 탈퇴가 503으로 막힌다.

## 5. 주의할 것

- **`main`에 머지하면 자동으로 운영 배포된다** (CI/CD Deploy, 평소 8분쯤).
- **Gradle은 JDK 21로 돌린다.** JDK 25 launcher면 test 태스크가 깨진다.
  ```bash
  JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./gradlew test
  ```
- 통합 테스트는 `./gradlew integrationTest` (Testcontainers, Docker 필요). CI도 이 태스크를 돌린다. 위키 백로그의 "통합 테스트가 CI에서 안 돈다" 항목은 낡았고 아직 고치지 않았다.
- 스태시 `stash@{0}` ("codex-ui-domain-polish", 프론트 14개 파일 약 +1050/−345)이 남아 있다. 출처 브랜치 `fix/applink-launch-loop`는 로컬에 없다. 내용을 검토한 적이 없으니 지우지 말 것.
- 로컬 브랜치 `claude/reverent-kirch-81b3b5`는 원격 추적이 없다. 용도 미확인.
- 키스토어·`google-services.json`·APNs 키(.p8)는 커밋 금지.

## 6. 어디에 무엇이 있나

| 내용 | 위치 |
|---|---|
| 아키텍처·패키지 규칙·검증 명령 | `CLAUDE.md` (레포 루트) |
| 스토어 출시 계획 (심사 갭 B1~B6, 단계, 결정 사항) | `docs/mobile-store-release-plan.md` |
| ADR | `docs/adr/` (최신 0015) |
| 보안 구조 | `docs/backend-security.md`, `docs/frontend-security.md` |
| 축적 지식·백로그·변경 이력 | `~/Desktop/LLM-Wiki/Projects/Ovlo/` (`backlog.md`, `CHANGELOG.md`, `features/`, `adr/`) |
| Claude 메모리 (설계 결정·함정) | `~/.claude/projects/-Users-kim-yeonjae-Desktop-Project-Ovlo/memory/MEMORY.md` |

**계정을 바꿀 때**: 레포·위키·`~/.claude`(메모리·스킬·규칙)는 이 Mac의 파일이라 같은 기기에서는 그대로 남는다. 계정에 묶여 따라오지 않는 것은 데스크톱 앱의 **대화 기록**이다. 그래서 대화에만 있던 내용(위 2~5장)을 이 문서로 옮겼다. 다른 기기에서는 이 문서의 PR이 머지된 뒤 `main`을 pull하면 보인다.

새 세션에는 이렇게 시작하면 된다.

> `docs/HANDOFF.md`를(있으면 `docs/development-handoff.md`도) 읽고, 7장 명령으로 현재 상태를 다시 확인한 뒤 이어서 진행해 줘.

## 7. 시작할 때 확인

```bash
git fetch origin && git status -sb && git log --oneline origin/main..HEAD
```

```bash
gh pr list --state open
```

```bash
gh pr checks 53
```

```bash
gh run list --branch main --limit 3
```
