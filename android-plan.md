# ClipBook Android 기획 및 실행 계획

이 문서는 Android 구현을 실제 작업 단위로 쪼갠 실행 계획이다. 구현 중 정책 충돌이 생기면 `product-spec.md`를 먼저 수정하고 `android-spec.md`에 반영한다.

> **유지보수 프로젝트:** 이 저장소는 Phase 1~6 코드가 이미 존재한다. 아래 Phase 설명은 로드맵·완료 기록이며, **새 프로젝트 생성이나 Phase 1부터의 재구현 지시가 아니다.** Cursor 작업 원칙은 `android-spec.md` §15를 따른다.

## 현재 구현 상태 (2026-07)

| Phase | 상태 |
|---|---|
| Phase 1~5 | 코드 완료 |
| Phase 6 | 내보내기 코드 완료, 실기기 검증 필요 |
| Phase 7 | Billing 골격 코드 있음, 스토어 실연동·검증 필요 |
| Phase 8 | 대기 |
| 추가 MVP | 홈·테이프 마커 UI·실제 파형·A/B 핸들 드래그 코드 반영, 빌드/실기기 미검증 가능 |

## 현재 결정

- 앱 이름: ClipBook
- Android 우선 진행
- 저장 구간은 비파괴 가상 구간 방식
- 저장 시간 단위는 정수 밀리초
- 무료 제한은 앱 전체 저장 구간 20개
- PRO 권한 상실 시 기존 데이터 삭제 금지
- MVP 내보내기는 M4A/AAC-LC
- 무료 버전에는 비방해 광고 표시, PRO는 광고 제거

## Phase 1 - 프로젝트 기반 ✅ 완료

> **재구현 금지.** 아래는 완료 기록이다.

작업:

- Android 프로젝트 생성
- 패키지명 확정: `com.clipbook.app`
- Kotlin + Compose + Material 3 설정
- 앱 이름 `ClipBook` 적용
- Navigation 기본 구조 생성
- 기본 화면 생성: 플레이어, 저장 구간 목록, 설정
- 실제 debug 빌드 실행
- 이 단계에서는 Media3 재생 엔진, Room DB, Billing, 실제 내보내기를 구현하지 않는다.

산출물:

- 실행 가능한 빈 앱
- `PlayerScreen`, `SegmentListScreen`, `SettingsScreen` 진입 구조

완료 기준:

- 앱 실행 시 Player 화면이 보인다.
- 주요 화면 이동이 가능하다.
- `./gradlew :app:assembleDebug`가 통과한다.

## Phase 2 - 파일 선택 및 재생 ✅ 완료

> **재구현 금지.** 아래는 완료 기록이다.

목표: 사용자가 오디오를 선택하고 재생할 수 있다.

작업:

- SAF `OpenDocument` 연동
- `takePersistableUriPermission`
- 메타데이터 추출
- MediaSessionService
- ExoPlayer
- MediaController
- 재생/일시정지/탐색
- 백그라운드 재생

완료 기준:

- 오디오 선택 후 파일명과 길이가 표시된다.
- 앱 재시작 후에도 기존 원본을 다시 열 수 있다.
- 백그라운드에서도 재생이 유지된다.

## Phase 3 - 구간 지정 및 반복 ✅ 완료

> **재구현 금지.** A/B 핸들 드래그·실제 파형은 Phase 3 이후 추가 MVP다.

목표: 재생 중 시작점/종료점을 지정하고 구간 반복을 수행한다.

작업:

- 시작점/종료점 지정
- 구간 유효성 검사
- 60초 제한
- A-B 반복
- 반복 정책 테스트

완료 기준:

- 60초 초과 구간이 거부된다.
- 종료점 도달 시 시작점으로 돌아가 반복된다.

## Phase 4 - Room 저장 ✅ 완료

> **재구현 금지.**

목표: 저장 구간을 로컬 DB에 저장하고 관리한다.

작업:

- Room entity/dao/database
- Repository
- 구간 저장
- 목록 표시
- 검색
- 생성순 정렬
- 즐겨찾기
- 삭제
- 수정

완료 기준:

- 저장한 구간이 목록에 표시된다.
- 검색/삭제/즐겨찾기가 동작한다.
- AudioSource 삭제 시 관련 저장 구간이 cascade delete 된다.

## Phase 5 - 무료 제한 ✅ 완료

> **재구현 금지.**

목표: 무료 20개 제한과 PRO 분기 정책을 반영한다.

작업:

- 앱 전체 저장 구간 20개 제한
- 제한 안내 화면
- PRO 상태별 정책 분기
- PRO 권한 상실 시 기존 데이터 유지

완료 기준:

- 무료 사용자가 20개 이상이면 새 구간 추가가 막힌다.
- 삭제 시 즉시 슬롯이 복구된다.
- PRO 사용자는 제한을 받지 않는다.

## Phase 6 - 내보내기 ✅ 코드 완료 / 실기기 검증 필요

목표: 저장 구간을 M4A/AAC-LC로 내보낸다.

작업:

- Media3 Transformer
- AAC-LC / MPEG-4 / `.m4a` 명시
- 저장 위치 선택
- 진행률
- 실패 및 취소 처리
- MP3 인코더 도입 가능성 보고서

완료 기준:

- 저장 구간이 M4A 파일로 생성된다.
- 오류 상황에서 사용자 친화 메시지가 표시된다.

## Phase 7 - 결제 🔄 진행 중

목표: Play Billing 기반 PRO 권한을 연결한다.

작업:

- 상품 ID `clipbook_pro_lifetime`
- 상품 조회
- 구매
- 구매 복원
- entitlement 캐시
- 가격 현지화 표시

완료 기준:

- 스토어가 제공한 가격 문자열이 표시된다.
- 구매 후 20개 제한이 해제된다.
- 환불/권한 상실 시 기존 데이터가 삭제되지 않는다.

## Phase 8 - 품질 개선 ⏳ 대기

목표: 출시 전 품질을 정리한다.

작업:

- 다크 모드
- 오류 처리
- 접근성 라벨
- UI 테스트
- 성능 점검
- 릴리스 빌드
- R8 및 ProGuard 점검
- 릴리스 체크리스트

완료 기준:

- 핵심 테스트가 통과한다.
- 릴리스 빌드가 생성된다.

## 현재 우선 작업 (Phase 1 재시작 아님)

`android-spec.md` §15와 동일. 요약:

1. Gradle 빌드 검증 (`assembleDebug`, `test`, `lint`)
2. 실제 파형·A/B 핸들 드래그 컴파일·실기기 검증
3. 목록 → 저장 구간 선택 → A-B 즉시 반복 재생
4. 재생·파형·반복·내보내기 실기기 검증
5. MP3 내보내기 도입 검토
6. Play Billing 실제 연동
7. 광고·동의 관리 연동
8. 출시용 서명·내부 테스트

```bash
./gradlew clean
./gradlew :app:assembleDebug
./gradlew test
./gradlew lint
```

실행하지 못한 테스트는 통과했다고 표시하지 않는다.

권장 패키지명 (이미 적용됨):

```text
com.clipbook.app
```
