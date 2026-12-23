---
name: deploying-playstore-internal
description: Use for Neki Play internal QA deployments, explicit production submissions, and Play release status checks.
---

# 네키 Play Store 배포

Firebase 개발 테스트는 [Firebase 배포 스킬](../deploying-firebase/SKILL.md)을 따른다. 릴리즈 PR의 제목과 브랜치, 머지 방식은 [PR 규칙](../git-conventions/references/pull-request.md)을 따른다.

## Play 내부테스트

- 같은 저장소의 `release` 라벨 PR을 `main`에 merge commit으로 머지하면 `deploy-playstore-internal.yml`이 머지 SHA로 CI를 실행하고 Release AAB를 내부 트랙에 올린다.
- QA팀에 Actions 실행 링크, 소스 SHA, Summary의 versionCode를 공유한다. 수정본으로 QA하려면 새 릴리즈 PR을 머지한 뒤 새 versionCode를 확인한다.
- 명시적으로 별도 커밋을 QA에 올려달라는 요청에는 수동 실행도 사용할 수 있다.

```bash
gh workflow run deploy-playstore-internal.yml -R Team-Neki/Team-Neki-Android -f ref=<branch-or-sha>
```

## 프로덕션 심사 제출

출시 요청에서 머지된 `main` 릴리즈 PR 번호와 QA를 통과한 versionCode를 확인한다. 기본 브랜치의 워크플로를 `promote`로 실행한다. 같은 앱 버전·Git 트리의 게시된 내부 빌드 중 지정한 versionCode만 승격한다. 프로덕션보다 낮거나 같은 신규 후보는 승격할 수 없다.

```bash
gh workflow run deploy-playstore.yml -R Team-Neki/Team-Neki-Android -f release_pr=<number> -f mode=promote -f version_code=<code>
```

내부 QA 생략을 명시한 요청은 `direct`와 생략 사유를 사용한다. 핫픽스는 Play에 실제 게시된 태그를 기준으로 준비한다. 수동 제출 액션은 CI를 통과한 최신 `main` 릴리즈 PR 머지 커밋에서 빌드한다. `main`에 미출시 변경이 이미 섞인 핫픽스는 별도 경로가 필요하므로 현재 `main`을 그대로 제출하지 않는다.

```bash
gh workflow run deploy-playstore.yml -R Team-Neki/Team-Neki-Android -f release_pr=<number> -f mode=direct -f skip_reason='<생략 사유>'
```

요청한 배포 실행을 찾아 결과까지 확인한다. 제출 확인 뒤 배포 SHA에 태그와 GitHub Release가 생성된다. Play 심사 제출, 승인 후 게시 대기, 게시 완료를 구분해 보고한다.

```bash
gh run list -R Team-Neki/Team-Neki-Android --workflow=deploy-playstore.yml --limit 5
gh run watch <run-id> -R Team-Neki/Team-Neki-Android --exit-status
```

실패는 `gh run view <run-id> --log-failed`로 확인한다. Play가 같은 소스의 제출을 이미 확인한 경우 재실행은 태그·릴리즈 생성부터 이어간다. 다른 심사 진행 중이거나 Play가 수동 검토 제출을 요구하면 Play Console에서 상태를 확인한다.

## 상태 조회와 연결 검증

`playstore-status.yml`은 약 15분마다 GitHub Release의 Play 상태를 갱신한다. 읽기 전용 연결 검증은 `verify-github-release.yml`을 수동 실행한다.
