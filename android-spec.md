# ClipBook - Android 구현 지시서 (android-spec)

당신은 숙련된 시니어 Android 개발자다.

**현재 작업 범위는 Android 네이티브 앱뿐이다. iOS 코드는 생성하지 않는다.**

**이 저장소는 신규 생성 프로젝트가 아니다.** Phase 1~6 구현이 이미 존재한다. 기존 Gradle·Navigation·Room·Media3·Compose UI·실제 파형·A/B 핸들 코드를 유지하면서 필요한 부분만 수정한다. 프로젝트를 새로 만들거나 기존 구조를 템플릿으로 덮어쓰지 않는다.

제품 요구사항(화면 구성, 데이터 모델, 무료/PRO 정책, 내보내기 정책, 오류 처리 항목)은 `product-spec.md`를 기준으로 한다. 이 문서는 그 위에 Android 구현 방식과 **현재 저장소 상태**를 정의한다.

작업 시 각 단계마다 빌드 오류와 핵심 동작을 검증하라. 실행하지 못한 테스트는 통과했다고 표시하지 않는다.

---

## 1. 개발 환경

Kotlin / Gradle Kotlin DSL / Version Catalog / Jetpack Compose / Material 3 / Compose Navigation / Coroutines / StateFlow / Lifecycle ViewModel / Media3 ExoPlayer / Media3 MediaSession / Media3 MediaSessionService / Room 2.x / KSP / Hilt / DataStore / Google Play Billing Library 9.x / JUnit / Coroutines Test / Compose UI Test

의존성 버전은 **`gradle/libs.versions.toml`에 고정**되어 있다. 실험/알파/RC 버전은 사용하지 않는다.

> **버전 업그레이드 금지 (유지보수 원칙)**  
> Cursor 세션에서 "최신 안정 AGP", "최신 Room", "최신 Media3" 등으로 **임의 업그레이드하지 않는다.** 아래는 현재 저장소에서 검증된 고정 버전이다. 메이저 업그레이드(AGP·Kotlin·Media3·Room)는 별도 작업·별도 브랜치·별도 PR로 분리하고, 기능 작업과 섞지 않는다.

**현재 저장소 고정 버전 (`libs.versions.toml` 기준):**

| 항목 | 버전 |
|---|---|
| AGP | 8.6.1 |
| Gradle Wrapper | 8.10.2 |
| Kotlin | 1.9.25 |
| KSP | 1.9.25-1.0.20 |
| compileSdk / targetSdk | 35 |
| minSdk | 26 |
| Media3 | 1.9.4 |
| Room | 2.6.1 |
| Play Billing | 9.1.0 (`billing`, ktx 미사용) |
| Hilt | 2.52 |

> **Room**: Room 3.0은 KMP 중심 대규모 API 변경이 있어 **당분간 Room 2.6.1 유지**. Kotlin 1.9.25 + KSP에서 Room 2.8.x는 metadata 호환 문제가 있었음.  
> **Media3**: 1.10.x는 compileSdk/AGP 8.6.1 조합에서 호환 문제가 있어 **1.9.4 유지**.  
> **Billing**: `billing-ktx`는 Kotlin 2.x metadata를 끌어와 현재 Kotlin 1.9.25와 충돌 → Java `billing` 아티팩트 사용.

## 2. Android 설정

- compileSdk: **35** (고정)
- targetSdk: **35** (고정)
- minSdk: **26**
- Java Toolchain **17**
- 단일 Activity, Edge-to-edge, 시스템 다크모드, 세로 화면 우선, 문자열 리소스 분리, 한국어/영어 로컬라이즈 구조

SDK·AGP 숫자를 문서만 보고 추측해 바꾸지 않는다. 변경이 필요하면 `libs.versions.toml`과 README의 버전 목록을 먼저 확인한다.

## 3. 프로젝트 구조

**현재 저장소는 이미 아래 모듈 구조로 존재한다.** 새 프로젝트를 생성하거나 모듈을 임의로 재구성하지 않는다.

```text
:app
:core
:feature:player
:feature:segments
```

billing과 export는 기능이 실제로 구현되는 Phase(6, 7)에서 필요해질 때 모듈 분리 여부를 다시 판단한다. **현재는 위 4모듈 구조를 유지한다.** `:app` 단일 모듈로 되돌리거나 10개 가까운 서브모듈로 쪼개지 않는다.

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

## 14. 구현 순서 (Phase 로드맵)

아래 Phase는 **과거부터 현재까지의 로드맵**이다. Phase 1~6은 **이미 구현되어 있다.** Cursor는 완료된 Phase를 처음부터 다시 만들지 않는다.

각 작업이 끝날 때마다 다음을 보고한다: ① 구현 내용 ② 변경된 파일 ③ 빌드/테스트 결과(실행한 것만) ④ 경고와 남은 문제 ⑤ 다음 작업.

| Phase | 내용 | 상태 |
|---|---|---|
| **Phase 1** | 프로젝트 기반 — Gradle/Compose/Navigation/Hilt/기본 화면 | **완료** |
| **Phase 2** | SAF/URI 권한/MediaSessionService/ExoPlayer/백그라운드 재생 | **완료** |
| **Phase 3** | 구간 지정·60초 제한·A-B 반복 | **완료** |
| **Phase 4** | Room 저장·목록·수정·삭제 | **완료** |
| **Phase 5** | 무료 20개 제한·PRO 분기 | **완료** |
| **Phase 6** | M4A/AAC-LC 내보내기 | **완료(코드)** / 실기기 검증 필요 |
| **Phase 7** | Play Billing 실제 연동·구매·복원 | **진행 중** |
| **Phase 8** | 품질·접근성·릴리스·ProGuard | **대기** |

**Phase 1~6 이후 추가된 MVP (코드 반영·빌드/실기기 미검증 가능):**

- 홈(최근 오디오) 첫 화면, 하단 탭(홈/저장 구간/설정)
- 테이프 마커 UI, 실제 오디오 peak 파형, A/B 핸들 드래그
- 목록 카드 탭 → `segmentId` 전달 → A-B 즉시 반복 재생

## 15. 현재 작업 원칙

**이 프로젝트는 신규 생성 프로젝트가 아니다.**

현재 저장소에 Phase 1부터 Phase 6까지의 구현이 존재하므로 **기존 파일과 구조를 먼저 분석**한다. 프로젝트를 새로 생성하거나 기존 Gradle 파일, Navigation, 테마, 데이터베이스, 플레이어 구조를 **임의로 교체하지 않는다.**

작업 전에 반드시 다음을 수행한다.

1. 현재 Git 상태와 브랜치를 확인한다.
2. `product-spec.md`, `android-spec.md`, `android-plan.md`를 읽는다.
3. 실제 코드와 문서의 구현 상태를 비교한다.
4. **기존 구현을 유지하면서** 필요한 부분만 수정한다.
5. 대규모 라이브러리 업그레이드나 모듈 재구성은 **별도 작업**으로 분리한다.
6. 변경 전 현재 빌드 상태를 확인한다.
7. 변경 후 빌드와 테스트를 다시 실행한다.

**현재 우선 작업:**

1. 현재 프로젝트의 Gradle 빌드 검증
2. 실제 파형과 A/B 핸들 드래그 컴파일 검증
3. 목록에서 저장 구간 선택 시 해당 A/B 구간 즉시 반복 재생
4. 실제 기기에서 재생·파형·반복·내보내기 검증
5. MP3 내보내기 도입 검토 및 구현
6. Google Play Billing 실제 연동
7. 광고와 동의 관리 연동
8. 출시용 서명 및 내부 테스트

**검증 명령:**

```bash
./gradlew clean
./gradlew :app:assembleDebug
./gradlew test
./gradlew lint
```

연결된 기기 또는 에뮬레이터가 있을 때:

```bash
./gradlew connectedDebugAndroidTest
```

**실행하지 못한 테스트는 통과했다고 표시하지 않는다.**
