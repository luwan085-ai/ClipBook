# ClipBook

ClipBook은 스마트폰에 저장된 오디오 파일에서 원하는 구간을 저장하고 반복해서 들을 수 있는 Android/iOS 앱이다.

## 문서

- `product-spec.md`: Android/iOS 공통 제품 사양
- `android-spec.md`: Android 구현 전용 사양 (**Cursor에 넣을 Android 지시서 — 유지보수·검증용**)
- `ios-spec.md`: iOS 구현 전용 사양
- `android-plan.md`: Android Phase별 실행 계획·완료 기록

> **Cursor 주의:** 이 저장소는 Phase 1~6이 이미 구현된 **유지보수 프로젝트**다. `android-spec.md` §15(현재 작업 원칙)를 따르고, Phase 1 프로젝트 재생성·임의 AGP/Room/Media3 업그레이드를 하지 않는다.

## Android 개발 현황

현재 실제 개발 범위는 Android 앱이다.

Android Phase 1부터 Phase 6까지 주요 코드 구현을 완료했다.

현재는 Phase 7 Google Play Billing 구현과 Phase 2~6의 실기기 통합 검증을 진행하는 단계다.

### 구현 완료

- 앱 이름 `ClipBook`
- 패키지명 `com.clipbook.app`
- Gradle Wrapper와 Version Catalog
- 모듈 구조: `:app`, `:core`, `:feature:player`, `:feature:segments`
- 프로젝트 기반 구성 완료
- 오디오 파일 선택 및 재생 코드 구현 완료
- A-B 구간 지정과 반복 코드 구현 완료
- Room 기반 저장 구간 관리 코드 구현 완료
- 저장 구간 검색, 편집, 삭제 및 즐겨찾기 코드 구현 완료
- 무료 20개 제한 정책 코드 구현 완료
- 무료 광고 위치 표시 및 PRO 광고 제거 UI 분기 구현 완료
- M4A 구간 내보내기 코드 구현 완료
- 자동 빌드와 단위 테스트 통과
- Android test APK 조립 통과

### 구현되지 않았거나 완료되지 않은 항목

- DataStore 기반 설정 저장
- Google Play Billing 실제 결제 검증
- 실제 광고 SDK, 광고 단위 ID, 동의 관리 연결
- Play Console one-time product 설정
- Instrumented test 실제 실행 및 실기기 검증 미완료
- 출시용 upload keystore 및 release signing
- Google Play 내부 테스트
- 라이선스 테스터 구매 검증

## 로컬 실행

현재 작업 환경에는 Homebrew로 JDK 17, Gradle, Android command-line tools를 설치했다.

Android Studio에서 이 폴더를 열고 JDK를 설정한 뒤 다음 명령으로 확인한다.

```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew :core:assembleDebugAndroidTest
./gradlew lint
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

`assembleDebugAndroidTest`는 Android test APK를 조립하는 명령이며, 기기/에뮬레이터에서 테스트를 실제 실행하는 명령은 아니다.

기기 또는 에뮬레이터가 연결되어 있으면 다음 명령으로 instrumented test를 실행한다.

```bash
./gradlew connectedDebugAndroidTest
```

## 검증 결과

2026-07-22 기준 통과:

```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew :core:assembleDebugAndroidTest
./gradlew lint
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

검증 결과:

- debug APK 빌드 통과
- unit test 통과
- Android test APK 조립 통과
- lint 통과
- unsigned release APK 빌드 및 lint vital 통과
- 검증용 release AAB 생성 통과

아직 실행하지 않은 항목:

```bash
./gradlew connectedDebugAndroidTest
```

현재 생성된 release APK와 AAB는 출시용 upload key 서명이 확정되지 않은 검증용 산출물이다. Google Play 제출 전 upload keystore를 생성하고 release signing을 설정한 뒤 AAB를 다시 생성해야 한다.

사용 버전:

- AGP 8.6.1
- Gradle Wrapper 8.10.2
- Kotlin 1.9.25
- Compose BOM 2024.10.00
- Navigation Compose 2.8.3
- Hilt 2.52
- Media3 1.9.4
- Room 2.6.1
- Google Play Billing 9.1.0
- compileSdk 35
- minSdk 26
- targetSdk 35

참고:

- 현재 프로젝트에서 Media3 1.10.1 적용 시 compileSdk 관련 호환 문제가 발생해, AGP 8.6.1 및 compileSdk 35 구성을 유지하기 위해 Media3 1.9.4를 사용한다.
- 현재 프로젝트의 Kotlin 1.9.25 및 KSP 구성에서 Room 2.8.4 적용 시 Kotlin metadata 호환 오류가 발생했다.
- MVP 개발 중 빌드 안정성을 유지하기 위해 Room 2.6.1을 사용하며, Kotlin과 KSP 업그레이드 시 Room 업그레이드를 다시 검토한다.
- Billing 9.1.0은 `billing-ktx`가 Kotlin 2.x metadata를 끌고 와 현재 Kotlin 1.9.25와 충돌하므로 Java 기반 `com.android.billingclient:billing` 아티팩트를 사용한다.

## Phase 2 현재 상태

완료된 Phase 2 항목:

- SAF `OpenDocument` 기반 오디오 선택
- `takePersistableUriPermission` 읽기 권한 저장
- 파일명, MIME type, 파일 크기, 재생 길이 메타데이터 추출
- MediaSessionService 기반 ExoPlayer 소유 구조
- MediaController 기반 UI 재생 제어
- 재생/일시정지
- 5초 앞뒤 이동
- 슬라이더 탐색
- 백그라운드 재생 기반 manifest/foreground service 권한 선언
- 오디오 포커스 요청 설정
- 오디오 출력 변경 시 자동 정지 설정
- 미디어 알림/잠금화면용 파일명 metadata 설정
- Android 13+ 알림 권한 요청

남은 Phase 2 항목:

- 실제 기기/에뮬레이터에서 백그라운드 재생과 미디어 알림 확인
- 잠금화면/이어폰 버튼 동작 확인

## Phase 3 현재 상태

Phase 3 완료 항목:

- 시작점 지정
- 종료점 지정
- 현재 지정 구간 표시
- 60초 제한 및 구간 유효성 검사 연결
- A-B 구간 반복 토글
- 반복 중 종료점 도달 시 시작점으로 seek
- 구간 밖 수동 탐색 시 반복 자동 해제
- 반복 정책 단위 테스트

실제 기기에서 반복 경계 정확도는 추가 확인이 필요하다.

## Phase 4 현재 상태

완료된 Phase 4 항목:

- Room entity: `AudioSourceEntity`, `SavedSegmentEntity`
- DAO: 저장, 조회, 수정, 삭제, 검색, count
- `SavedSegmentEntity.audioSourceId` foreign key 및 cascade delete
- `ClipBookDatabase`
- Repository interface 및 Room 구현체
- domain/entity mapper
- DAO instrumented test 작성
- 앱 시작점에서 Room DB/Repository 생성
- 플레이어의 `구간 저장` 버튼을 Repository와 연결
- 저장 구간 목록 화면을 Repository Flow와 연결
- 저장 구간 제목 검색 UI를 Repository 검색과 연결
- 저장 구간 목록의 즐겨찾기 토글을 Repository와 연결
- 저장 구간 목록의 삭제 버튼을 Repository와 연결
- 저장 구간 편집 화면 연결
- 편집 화면에서 제목 수정 및 시작점/종료점 100ms, 500ms 단위 조정
- 편집 저장 전 공통 구간 검증 정책 적용

검증:

```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew :core:assembleDebugAndroidTest
```

남은 Phase 4 항목:

- 실제 기기/에뮬레이터에서 `connectedDebugAndroidTest` 실행

## Phase 5 현재 상태

완료된 Phase 5 항목:

- 앱 전체 저장 구간 20개 제한을 저장 직전에 적용
- `Entitlement.Pro` 사용자는 저장 구간 수 제한 제외
- `Entitlement.Free` / `Entitlement.Unknown`은 20개 이상일 때 새 구간 추가 차단
- PRO 권한 상실 시 기존 데이터 삭제 없이 새 구간 추가만 제한되는 정책을 use case로 유지
- 설정 화면에서 PRO 상태, 저장 구간 사용량, 현지화 가격, 구매/복원 버튼 표시
- 무료 사용자는 저장 구간 목록과 설정 화면에 광고 영역 표시, PRO 사용자는 광고 영역 숨김

## Phase 6 현재 상태

완료된 Phase 6 항목:

- Media3 Transformer 의존성 추가
- 구간 내보내기 저장 위치 선택: `ActivityResultContracts.CreateDocument("audio/mp4")`
- 저장 구간 목록의 `내보내기` 버튼 연결
- `MediaItem.ClippingConfiguration`으로 시작/종료 위치 지정
- `Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC)`로 AAC-LC 계열 출력 명시
- 임시 `.m4a` 파일 생성 후 사용자가 선택한 문서 Uri로 복사
- 성공/실패 사용자 메시지 표시

남은 Phase 6 항목:

- 실제 기기에서 생성된 M4A 파일 재생 검증
- 내보낸 파일의 실제 코덱과 컨테이너 확인
- 시작점과 종료점 오차 측정
- 저장 공간 부족 처리 확인
- 내보내기 도중 화면 이동 및 앱 백그라운드 전환 확인
- 내보내기 연속 실행 방지
- 임시 파일 성공/실패 후 정리 확인
- 최대 60초 내보내기 처리 시간 측정
- 측정 결과가 길 때만 foreground 작업 적용 검토

## Phase 7 현재 상태: Billing 코드 구현 완료, Play 검증 대기

코드 구현 완료 항목:

- 상품 ID 정책 확정: `clipbook_pro_lifetime`
- Phase 5의 `Entitlement` 분기와 저장 제한 해제 흐름 연결
- Play Billing Library 9.1.0 의존성 추가
- `BillingRepository` interface
- Google Play 기반 `PlayBillingRepository`
- BillingClient 연결 및 자동 재연결 설정
- one-time product 상품 조회
- `ProductDetails`의 현지화 가격 문자열 표시
- 구매 화면 실행
- `onPurchasesUpdated` 결과 처리
- 구매 완료 후 acknowledge 처리
- 기존 구매 조회 및 구매 복원
- 구매 없음/보류/완료/조회 실패에 따른 entitlement 변환
- 사용자 구매 취소를 오류와 분리
- Play Console 상품 미설정 또는 Play Store 미설치 환경의 실패 메시지 처리
- 설정 화면에서 현재 PRO 상태 표시
- 설정 화면에서 PRO 가격, 구매, 구매 복원 표시
- 개발 검증용 PRO 전환 UI를 debug 빌드에서만 노출
- 구매 권한 상실 시 기존 저장 구간을 삭제하지 않는 정책 유지
- 보류 중 구매에서는 PRO 권한을 부여하지 않음
- `Entitlement.Pending`은 신규 저장 제한에서 무료 사용자처럼 처리

외부 준비 및 실검증이 필요한 항목:

- Google Play Console에 one-time product `clipbook_pro_lifetime` 생성
- 라이선스 테스트 계정으로 구매, 취소, 보류, 복원, 환불 상태 검증
- Play Store 설치본에서 상품 조회와 구매 화면 실행 확인
- 환불 또는 구매 권한 상실 시 Free 전환 확인

Phase 7은 코드 구현과 자동 빌드는 통과했지만, Play Console 상품 및 라이선스 테스터가 없어 실제 결제 성공 경로는 아직 완료로 표시하지 않는다.

## Phase 8 현재 상태

완료된 Phase 8 항목:

- debug 빌드 검증
- 전체 unit test 검증
- Android test APK 조립 검증
- release 빌드 및 lint vital 검증
- unsigned release AAB 생성 검증

검증:

```bash
./gradlew :app:assembleDebug
./gradlew test
./gradlew :core:assembleDebugAndroidTest
./gradlew lint
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

출력 APK:

- debug: `app/build/outputs/apk/debug/app-debug.apk`
- release: `app/build/outputs/apk/release/app-release-unsigned.apk`
- release bundle: `app/build/outputs/bundle/release/app-release.aab`

현재 생성된 release APK와 AAB는 출시용 upload key 서명이 확정되지 않은 검증용 산출물이다. Google Play 제출 전 upload keystore를 생성하고 release signing을 설정한 뒤 AAB를 다시 생성해야 한다.

출시 전 실기기 체크:

- 오디오 선택 후 권한 유지 확인
- 백그라운드 재생/잠금화면/이어폰 버튼 확인
- 구간 반복 경계 정확도 확인
- 저장 구간 편집/삭제/검색/즐겨찾기 확인
- M4A 구간 내보내기 파일 재생 확인
- Play Billing 상품 조회/구매/복원 확인
