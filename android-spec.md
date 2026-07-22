# ClipBook - Android 구현 지시서 (android-spec)

당신은 숙련된 시니어 Android 개발자다.

**현재 작업 범위는 Android 네이티브 앱뿐이다. iOS 코드는 생성하지 않는다.**
아래 요구사항에 따라 **실제로 빌드되고 실행되는 프로덕션 수준의 Android 앱**을 단계적으로 개발하라. 단순한 예제 코드나 화면 목업만 만들지 말고, 각 단계가 완료될 때마다 빌드 오류와 핵심 동작을 검증하라.

제품 요구사항(화면 구성, 데이터 모델, 무료/PRO 정책, 내보내기 정책, 오류 처리 항목)은 product-spec.md를 기준으로 한다. 이 문서는 그 위에 Android 구현 방식만 정의한다.

---

## 1. 개발 환경

Kotlin / 최신 안정 AGP / Gradle Kotlin DSL / Version Catalog / Jetpack Compose / Material 3 / Compose Navigation / Coroutines / StateFlow / Lifecycle ViewModel / Media3 ExoPlayer / Media3 MediaSession / Media3 MediaSessionService / **Room 최신 안정 버전(2.x 계열)** / KSP / Hilt / DataStore / Google Play Billing Library 9 이상(현재 안정판 9.1.0) / JUnit / Coroutines Test / Compose UI Test

의존성 버전은 `libs.versions.toml`에서 관리한다. 실험/알파/RC 버전은 사용하지 않는다.

> **Room 버전 안내**: 2026년 7월 1일 Room 3.0(패키지 `androidx.room3`)이 정식 안정 버전으로 출시됐다. 다만 출시된 지 얼마 되지 않은 새 메이저 버전이고, Kotlin Multiplatform 중심의 대규모 API 변경(패키지 전면 교체, suspend 기반 마이그레이션 콜백 등)을 포함한다. 이 프로젝트는 KMP 대상이 아니므로 **당분간 성숙도가 검증된 Room 2.x(기존 `androidx.room`, 최신 안정판 2.8.x)를 사용한다.** Room 3로 전환은 별도 논의 후 진행한다. 라이브러리 버전을 정할 때 이 가정이 최신 상태인지 확인하고, 다르면 보고한다.

## 2. Android 설정

- compileSdk: 현재 설치 가능한 최신 안정 SDK
- targetSdk: Play 제출 요건을 충족하는 최신 안정 SDK
- minSdk: 26
- Java Toolchain 17 이상
- 단일 Activity, Edge-to-edge, 시스템 다크모드, 세로 화면 우선, 문자열 리소스 분리, 한국어/영어 로컬라이즈 구조

Android 버전 숫자를 임의로 추측해 하드코딩하지 말고, 현재 로컬 SDK와 공식 지원 범위를 확인해서 설정한다.

## 3. 프로젝트 구조

**1인 개발 MVP 기준으로 처음부터 과도하게 모듈을 쪼개지 않는다.** 다음 구조로 시작한다.

```text
:app
:core
:feature:player
:feature:segments
```

billing과 export는 기능이 실제로 구현되는 Phase(6, 7)에서 필요해질 때 모듈 분리 여부를 다시 판단한다. 처음부터 `:core:model`, `:core:data`, `:core:database`, `:core:player`, `:feature:billing`, `:feature:export` 같은 10개 가까운 모듈을 만들지 않는다. 첫 버전은 `:app` 단일 모듈 + 패키지 분리로도 충분하며, 기능이 안정된 뒤 모듈화해도 된다.

아키텍처 원칙:

```text
Compose UI
    ↓ events
ViewModel
    ↓
Repository
    ↓
Room / DataStore / Media3 / Billing
```

- **기본 구조는 UI → ViewModel → Repository다.** 여러 Repository를 조합하거나 복잡한 비즈니스 규칙이 있을 때만 UseCase를 추가한다. 단순 CRUD 하나를 그대로 전달하기 위한 형식적인 UseCase는 만들지 않는다.
- 단방향 데이터 흐름을 사용한다.
- 화면 상태는 immutable `UiState`로 표현한다.
- 일회성 이벤트를 무분별한 Boolean 상태로 처리하지 않는다.
- Composable에서 Room, DataStore, ExoPlayer 또는 BillingClient를 직접 호출하지 않는다.
- Repository 인터페이스와 구현체를 분리한다.
- 플레이어 상태는 단일 출처에서 관리한다.

## 4. 파일 선택 및 저장 정책 (SAF)

기기 파일 경로나 절대 경로 문자열을 사용하지 않는다. Android Storage Access Framework를 사용한다.

- 오디오 선택: `ActivityResultContracts.OpenDocument()`, MIME `audio/*`
- 지속 URI 읽기 권한 획득: `contentResolver.takePersistableUriPermission(...)`
- DB 저장 필드: `contentUri`, 표시 이름, MIME type, 재생 길이, 파일 크기, 마지막 접근 시각
- URI 권한이 사라지거나 파일이 삭제된 경우 앱이 종료되지 않도록 처리하고, 해당 항목에 "원본 파일을 찾을 수 없습니다" 상태를 표시한다.
- 사용자가 동일 파일을 다시 연결할 수 있는 기능의 확장 가능성을 고려한다.

## 5. 데이터 모델 (Room 엔티티)

시간값은 `Long` 밀리초로 저장한다.

```kotlin
@Entity(tableName = "audio_sources")
data class AudioSourceEntity(
    @PrimaryKey val id: String,
    val contentUri: String,
    val displayName: String,
    val mimeType: String?,
    val durationMs: Long,
    val fileSizeBytes: Long?,
    val createdAtEpochMs: Long,
    val lastOpenedAtEpochMs: Long
)

@Entity(
    tableName = "saved_segments",
    foreignKeys = [ForeignKey(
        entity = AudioSourceEntity::class,
        parentColumns = ["id"], childColumns = ["audioSourceId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("audioSourceId"), Index("createdAtEpochMs")]
)
data class SavedSegmentEntity(
    @PrimaryKey val id: String,
    val audioSourceId: String,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val sortOrder: Long,
    val isFavorite: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)
```

검증 조건: `startMs >= 0`, `endMs > startMs`, `endMs <= audio duration`, 구간 길이 <= 60초.

## 6. 화면 (product-spec.md 3장 참조, Android UI 구현 시 유의사항)

- **앱 첫 화면은 홈(파일 목록)**. 하단 탭: 홈 / 저장 구간 / 설정. 플레이어는 push 상세 화면(`player/{audioSourceId}?segmentId=...`).
- 홈 → 최 recent 파일 선택 또는 SAF → 플레이어. 저장 구간 카드 탭 → `segmentId` 전달 → A/B 반복 자동 재생.
- 장식 파형 금지. **실제 오디오 peak 파형** + 캐시 파일 + 실패 시 SeekBar fallback(product-spec 3.1).
- A/B 핸들 드래그: `AbMarkerConstraints`(최소 100ms·권장 500ms·최대 60초), B 미리듣기 `max(A,B-700ms)`, 드래그 중 반복 일시 중지·재생 일시정지, 드래그 종료 시 반복 복원(product-spec 3.1).
- FFT·스펙트럼·시각화 효과는 MVP 제외.
- Free: `n/20` 프로그레스. PRO: `n개` + 무제한 표시(분모 20 금지).
- 20개 제한 도달 시 PRO 안내 다이얼로그 → 설정(구매) 화면.
- 재생 화면에서 핵심 버튼이 한눈에 보여야 한다.
- 시작점과 종료점 버튼을 쉽게 구분할 수 있어야 한다.
- 버튼 터치 영역은 충분히 크게 만든다.
- 긴 파일명은 말줄임 처리한다.
- 작은 화면에서도 레이아웃이 깨지지 않아야 한다.
- 다크 모드를 지원한다.
- 글자 크기를 키워도 주요 기능을 사용할 수 있어야 한다.
- 모든 아이콘 버튼에 TalkBack용 content description을 작성한다.

## 7. 재생 엔진 (Media3)

플레이어를 Activity 또는 ViewModel 안에 직접 생성하지 않는다.

```text
MediaSessionService
    ├── ExoPlayer
    └── MediaSession
UI
    └── MediaController
```

지원 기능: 재생/일시정지/탐색/재생 속도/시스템 미디어 알림/잠금 화면 컨트롤/이어폰 버튼/오디오 포커스/오디오 출력 변경/앱이 백그라운드로 이동해도 재생 유지/전화나 다른 앱의 오디오 포커스 요청 처리.

```kotlin
data class PlaybackState(
    val mediaUri: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val repeatSegment: RepeatSegment? = null,
    val error: PlaybackError? = null
)
```

UI에서 재생 위치 업데이트를 위해 무한정 빠른 polling을 하지 않는다. 재생 중에는 적절한 주기로 위치를 갱신하고, 화면이 보이지 않거나 재생이 멈추면 불필요한 갱신을 중단한다.

## 8. 구간 반복

```kotlin
data class RepeatSegment(val startMs: Long, val endMs: Long)
```

1. 구간 재생 시작 시 `startMs`로 이동한다.
2. 재생 위치가 `endMs`에 도달하면 `startMs`로 되돌아간다.
3. 사용자가 반복을 해제할 때까지 계속한다.
4. 사용자가 직접 구간 밖으로 탐색하면 반복 정책을 일관되게 처리한다.

단순히 UI 타이머만 믿지 말고 Media3 플레이어 이벤트와 재생 위치를 함께 사용한다. 밀리초 단위의 완벽한 무음절 반복은 기기 코덱과 파일 특성상 보장하지 않는다.

## 9. Google Play Billing

Google Play Billing Library **9.x(현재 안정판 9.1.0)** 를 사용한다.

구현 항목: BillingClient 연결 / 상품 조회 / 구매 화면 실행 / 구매 완료 처리 / 구매 acknowledge / 기존 구매 조회 / 앱 재설치 후 구매 복원 / 연결 끊김 및 재연결 / 보류 중 구매 처리 / 취소 및 오류 처리 / 로딩 상태 처리.

구매 여부를 단순히 메모리 Boolean 하나로만 관리하지 않는다. 로컬 entitlement 캐시를 둘 수 있지만, 앱 시작과 구매 복원 시 Google Play 구매 상태와 동기화한다. MVP가 서버 없는 구조라면 이를 명시하고, 추후 서버 검증을 추가할 수 있도록 BillingRepository를 분리한다. 테스트 구매, 라이선스 테스터, 내부 테스트 트랙을 고려한다.

가격은 코드에 하드코딩하지 않고 `ProductDetails`가 제공하는 현지화 가격을 표시한다.

## 10. 오디오 파일 내보내기

Android 내보내기는 Media3 Transformer를 사용한다.

```text
오디오 코덱: AAC-LC
컨테이너: MPEG-4
사용자 파일 확장자: .m4a
MIME type: audio/mp4
```

현재 사용 중인 Media3 버전에 맞는 Muxer 설정을 명시적으로 사용한다. 파일 확장자만 `.m4a`로 바꾸는 방식은 사용하지 않는다.

- 저장 위치 선택: `ActivityResultContracts.CreateDocument(...)`
- 진행률 표시, 성공·실패 처리, 취소 처리

MP3가 반드시 필요하면 FFmpeg/LAME 계열을 무조건 추가하지 말고, 라이선스·Google Play 정책·APK 크기·ABI 지원·인코딩 속도·배터리 사용량·유지보수 상태를 먼저 보고서로 제시한 뒤 진행한다.

내보내기 작업은 화면 회전이나 앱 백그라운드 이동에도 안정적이어야 한다. 장시간 작업에는 WorkManager 또는 적절한 foreground 작업 방식을 검토한다.

## 11. DataStore

작은 설정값만 저장한다 (테마, 기본 재생 속도, 탐색 간격, 마지막 정렬 방식, 최초 실행 여부). 저장 구간이나 오디오 정보는 DataStore에 저장하지 않고 Room에 저장한다. Composable에서 DataStore를 직접 읽거나 쓰지 않는다.

## 12. 무료/PRO 정책 (Android 반영)

무료: 저장 구간 최대 20개 / 저장한 구간 재생·반복·편집·삭제 / 저장한 구간 M4A 내보내기 / 비방해 광고 표시
PRO: 저장 구간 무제한 / 저장 제한 없는 내보내기 / 모든 광고 제거 / 일회성 평생 이용권

국내 기준 가격은 4,900원으로 계획하되, 앱 화면에는 가격 문자열을 하드코딩하지 않고 Play `ProductDetails`가 제공하는 현지화 가격을 표시한다.

20개 제한 세부 정책(product-spec.md 4.1절과 동일하게 구현):
```
- 앱 전체 저장 구간 합계 20개 (오디오 파일별 아님)
- 삭제 시 즉시 슬롯 복구
- 내보내기 횟수는 제한과 무관
- PRO 구매 후 기존 데이터 유지
- PRO 권한 상실 시 기존 20개 초과 구간을 자동 삭제하지 않음, 신규 추가만 제한
```

광고 정책(product-spec.md 4.2절과 동일하게 구현):
```
- 저장 구간 목록 하단 배너와 설정 화면 하단 배너를 우선 적용
- 내보내기 완료 후 낮은 빈도의 전면 광고는 SDK·동의 관리·빈도 제어가 준비된 뒤 적용
- 오디오 재생/A-B 반복/구간 지정/저장 직전/파일 선택 직후/20개 제한 안내 직전/내보내기 시작 직전/오류 직후에는 광고를 노출하지 않음
- 광고 로딩 실패가 저장, 재생, 내보내기 흐름을 막지 않음
- PRO 사용자는 모든 광고 영역을 숨김
```

## 13. 오류 처리 / 테스트

product-spec.md 6장, 7장 항목을 그대로 따른다. 개발자용 예외 메시지를 그대로 사용자에게 노출하지 않는다. 로그에 URI 전체나 민감한 파일 정보를 불필요하게 기록하지 않는다.

## 14. 구현 순서

각 단계가 끝날 때마다 다음을 보고한다: ① 구현 내용 ② 변경된 파일 ③ 선택한 라이브러리 버전 ④ 빌드/테스트 결과 ⑤ 경고와 남은 문제 ⑥ 다음 단계.

- **Phase 1**: 프로젝트 기반 — 생성/Gradle/Compose/Material3/Navigation/Hilt/기본 화면(플레이어, 저장 구간 목록, 설정)/실제 debug 빌드 실행. **Media3 재생 엔진, Room DB, Billing, 실제 내보내기는 이 단계에서 구현하지 않는다.**
- **Phase 2**: 파일 선택 및 재생 — SAF/URI 권한/MediaSessionService/ExoPlayer/MediaController/재생·일시정지·탐색/백그라운드 재생
- **Phase 3**: 구간 지정 및 반복 — 시작점/종료점/유효성 검사/60초 제한/A-B 반복
- **Phase 4**: Room 저장 — 엔티티/DAO/Repository/저장 구간 목록/수정 및 삭제
- **Phase 5**: 무료 제한 — 20개 제한/제한 안내 화면/PRO 상태에 따른 정책 분기
- **Phase 6**: 내보내기 — AAC-LC/MPEG-4(.m4a) 내보내기/저장 위치 선택/진행률/실패 및 취소 처리/MP3 인코더 도입 가능성 보고서
- **Phase 7**: 결제 — Play Billing/일회성 PRO 상품/구매/복원/entitlement 관리/테스트 구매
- **Phase 8**: 품질 개선 — 다크 모드/접근성/오류 처리/테스트/성능/릴리스 빌드/R8 및 ProGuard 점검

## 15. 첫 번째 작업 — Phase 1

다음 결과물을 제공하라.

- 전체 프로젝트 폴더 구조 (`:app`, `:core`, `:feature:player`, `:feature:segments`)
- `settings.gradle.kts`
- 루트 `build.gradle.kts`
- `gradle/libs.versions.toml`
- 각 모듈의 `build.gradle.kts`
- Application 클래스
- MainActivity
- Navigation 구조
- Material 3 테마
- 플레이어 화면의 기본 UI
- 저장 구간 목록 화면의 기본 UI
- 설정 화면의 기본 UI
- 실행 가능한 최소 코드

코드를 생성한 뒤 임의로 완료했다고 선언하지 말고, 다음 명령을 **실제로 실행**해 오류를 수정하라.

```bash
./gradlew :app:assembleDebug
./gradlew test
```

빌드를 실행하지 않은 상태에서 완료했다고 말하지 않는다. 완료 보고에는 생성/변경한 파일, 선택한 라이브러리 버전, 빌드 결과, 테스트 결과, 경고와 남은 문제, 다음 Phase에서 구현할 항목을 포함한다.
