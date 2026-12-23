# Android 출시와 출시 노트

릴리즈 PR에서 앱 버전과 출시 노트를 확정한다. 예를 들어 `[release] v1.4.7` PR에는 `BuildConst.VERSION_NAME = "1.4.7"`과 `release-notes/1.4.7/ko-KR.txt`를 포함한다. 한국어 노트는 사용자용 문구 1~500자로 쓰고, 다른 언어는 같은 디렉터리에 `en-US.txt`처럼 추가한다.

## 개발 테스트와 내부 QA

- 개발 테스트는 요청 시 `Deploy Firebase`에서 `develop` 또는 확인할 ref를 선택해 Debug APK를 배포한다.
- 일반 릴리즈는 `release` 라벨을 붙인 PR을 `main`에 merge commit으로 머지한다. `Deploy Play Store Internal Testing`이 머지 커밋을 CI로 검사하고 Release AAB를 내부 트랙에 배포한다. Summary의 versionCode로 QA 대상을 식별한다.
- QA 수정본도 릴리즈 PR로 머지한다. 프로덕션 제출 태그가 생성되기 전에는 같은 versionName으로 새 내부 빌드를 만들 수 있다. 새 빌드는 새 versionCode를 받는다. 이번 QA 수정이 `main`에만 들어갔다면 `develop`에도 반영한다.

## 프로덕션 제출과 상태

- `Deploy Play Store Production`을 수동 실행한다. 기본 `promote`에서 머지된 PR 번호와 QA 통과 versionCode를 지정한다. 지정한 빌드가 해당 릴리즈 소스와 일치하고 게시된 내부 후보이며 현재 프로덕션보다 높은 versionCode일 때 승격한다.
- 핫픽스처럼 내부 QA를 생략하는 경우에는 `direct`와 생략 사유를 입력한다. `release` 라벨을 붙이지 않은 릴리즈 PR은 이 경로로 직접 제출할 수 있다. 두 방식 모두 현재 `main` 릴리즈 커밋의 CI를 확인한 뒤 제출한다.
- Play API에서 심사 제출이 확인되면 배포 커밋에 태그를 붙이고 GitHub Release를 생성한다. GitHub Release에는 출시 노트·커밋 SHA·versionCode·Play 상태를 남긴다. 예약 워크플로는 검토·게시 상태를 약 15분마다 갱신한다. 추적 중인 릴리즈가 Play 응답에서 빠지면 마지막 확인 상태에 조회 불가를 표시한다.

머지 기준과 핫픽스 반영은 [PR 규칙](../.claude/skills/git-conventions/references/pull-request.md), Actions 실행 방법은 [배포 스킬](../.claude/skills/deploying-playstore-internal/SKILL.md)을 따른다.
