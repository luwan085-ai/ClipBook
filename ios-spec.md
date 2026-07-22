# ClipBook - iOS 구현 지시서 (ios-spec)

당신은 숙련된 시니어 iOS 개발자다.

**현재 작업 범위는 iOS 네이티브 앱뿐이다. Android/Kotlin 코드는 생성하지 않는다.**
아래 요구사항에 따라 **실제로 빌드되고 실행되는 프로덕션 수준의 iOS 앱**을 단계적으로 개발하라. 단순한 예제 코드나 화면 목업만 만들지 말고, 각 단계가 완료될 때마다 빌드 오류와 핵심 동작을 검증하라.

제품 요구사항(화면 구성, 데이터 모델, 무료/PRO 정책, 내보내기 정책, 오류 처리 항목)은 product-spec.md를 기준으로 한다. 이 문서는 그 위에 iOS 구현 방식만 정의한다.

**참고**: 이 스펙은 Android 버전(android-spec.md) 개발 완료 후 이식하는 것을 권장한다. Android에서 먼저 검증된 정책(20개 제한, 60초 제한, 반복 로직 등)을 그대로 가져오면 정책 버그를 두 번 잡지 않아도 된다.

---

## 1. 개발 환경

Swift (최신 안정 버전) / SwiftUI / Swift Concurrency (`async/await`, `Task`, `AsyncStream`) / Combine 또는 `@Observable` 매크로 / AVFoundation / AVAudioEngine 또는 AVPlayer / MPNowPlayingInfoCenter / MPRemoteCommandCenter / SwiftData(iOS 17+ 우선) 또는 Core Data / StoreKit 2 / XCTest / XCUITest

의존성은 Swift Package Manager로 관리하고, 버전은 `Package.resolved`에 고정한다. 베타/RC SDK는 특별한 이유 없이 사용하지 않는다.

## 2. iOS 설정

- Deployment Target: 현재 Xcode 기준 지원 가능한 최소~최신 안정 iOS 버전 확인 후 설정 (임의 추측 금지)
- 단일 Scene 구조 (SwiftUI App lifecycle)
- 다크모드 자동 대응(Asset Catalog color set)
- 세로 화면 우선, iPhone 우선 설계 (iPad 대응은 이후 단계)
- 문자열은 `String Catalog`(.xcstrings)로 분리, 한국어/영어 로컬라이즈 구조 준비
- `UIBackgroundModes`에 `audio` 추가 (백그라운드 재생 필수)

## 3. 프로젝트 구조

MVP 단계에서는 과도한 다중 타깃 분리를 피하되, 레이어는 폴더/모듈 단위로 분리한다.

```text
ClipBook (App)
├── Features/
│   ├── Player/
│   ├── SavedSegments/
│   ├── Settings/
│   └── Billing/
├── Core/
│   ├── Model/
│   ├── Data/           (Repository 구현)
│   ├── Persistence/    (SwiftData/Core Data)
│   ├── PlayerEngine/   (AVFoundation 래핑)
│   └── DesignSystem/
```

아키텍처: `SwiftUI View → ViewModel(@Observable) → Repository → SwiftData/AVFoundation/StoreKit`

- **기본 구조는 View → ViewModel → Repository다.** 여러 Repository를 조합하거나 복잡한 비즈니스 규칙이 있을 때만 별도 UseCase/Service 타입을 추가한다. 단순 CRUD 하나를 그대로 전달하기 위한 형식적인 계층은 만들지 않는다.
- 단방향 데이터 흐름, View는 상태를 소유하지 않고 관찰만 한다.
- View에서 `AVAudioEngine`, `ModelContext`, `Product`를 직접 다루지 않는다.
- Repository는 protocol로 정의하고 구현체를 주입한다(수동 DI 또는 Environment 기반).

## 4. 파일 선택 및 저장 (Bookmark)

- 파일 경로 문자열을 저장하지 않는다.
- 선택: `UIDocumentPickerViewController`(`.audio` UTType) 또는 SwiftUI `.fileImporter`
- 접근 시작/종료: `startAccessingSecurityScopedResource()` / `stopAccessingSecurityScopedResource()`를 반드시 쌍으로 호출한다.
- 지속 접근을 위해 bookmark(`URL.bookmarkData(...)`)를 생성해 저장하고, 이후 `URL(resolvingBookmarkData:)`로 복원한다.

> **Bookmark 옵션은 코드에 확정해 넣지 말고 직접 검증한다.** Apple 공식 문서와 실제 관례가 엇갈리는 영역이다:
> - Apple 개발자 포럼에서 Apple 엔지니어(DTS)는 "엄밀히 말해 iOS는 security-scoped bookmark를 지원하지 않는다. `.withSecurityScope` 옵션은 macOS 전용"이라고 답변한 바 있다.
> - 반면 다수의 실무 튜토리얼과 커뮤니티 코드에서는 iOS에서도 `.withSecurityScope`를 사용하고 문제없이 컴파일·동작한다고 보고한다.
> - 즉 iOS/Xcode SDK 버전에 따라 실제 동작이 다를 수 있는 회색지대다.
>
> 구현 지시:
> ```text
> 1. 옵션 없이(기본값) 또는 .minimalBookmark로 bookmark를 생성하는 방식을 먼저 시도한다.
> 2. 앱 재실행 후에도 파일 접근이 유지되는지 실제로 검증한다.
> 3. 유지되지 않으면 .withSecurityScope를 시도하고 동일하게 검증한다.
> 4. 현재 Xcode SDK에서 실제로 동작하는 옵션과 근거(공식 문서 링크 또는 테스트 결과)를 보고서로 남긴다.
> 5. 컴파일되지 않는 옵션을 임의로 대체하거나 추측으로 결정하지 않는다.
> ```

- bookmark가 stale로 표시되면 재생성 시도, 실패 시 "원본 파일을 찾을 수 없습니다" 상태로 표시
- iCloud Drive 파일일 경우 다운로드되지 않은 상태(placeholder)일 수 있음 → `NSFileCoordinator` 또는 `startDownloadingUbiquitousItem` 처리, 다운로드 중 상태를 UI에 표시
- DB 저장 필드: bookmark(Data), 표시 이름, UTType, 재생 길이, 파일 크기, 마지막 접근 시각

## 5. SwiftData 모델

```swift
@Model
final class AudioSource {
    @Attribute(.unique) var id: String
    var bookmarkData: Data
    var displayName: String
    var utTypeIdentifier: String?
    var durationMs: Int64
    var fileSizeBytes: Int64?
    var createdAtEpochMs: Int64
    var lastOpenedAtEpochMs: Int64

    @Relationship(deleteRule: .cascade, inverse: \SavedSegment.audioSource)
    var segments: [SavedSegment] = []

    init(id: String, bookmarkData: Data, displayName: String,
         utTypeIdentifier: String?, durationMs: Int64,
         fileSizeBytes: Int64?, createdAtEpochMs: Int64,
         lastOpenedAtEpochMs: Int64) {
        self.id = id
        self.bookmarkData = bookmarkData
        self.displayName = displayName
        self.utTypeIdentifier = utTypeIdentifier
        self.durationMs = durationMs
        self.fileSizeBytes = fileSizeBytes
        self.createdAtEpochMs = createdAtEpochMs
        self.lastOpenedAtEpochMs = lastOpenedAtEpochMs
    }
}

@Model
final class SavedSegment {
    @Attribute(.unique) var id: String
    var title: String
    var startMs: Int64
    var endMs: Int64
    var sortOrder: Int64
    var isFavorite: Bool
    var createdAtEpochMs: Int64
    var updatedAtEpochMs: Int64
    var audioSource: AudioSource?

    init(id: String, title: String, startMs: Int64, endMs: Int64,
         sortOrder: Int64, isFavorite: Bool,
         createdAtEpochMs: Int64, updatedAtEpochMs: Int64,
         audioSource: AudioSource?) {
        self.id = id
        self.title = title
        self.startMs = startMs
        self.endMs = endMs
        self.sortOrder = sortOrder
        self.isFavorite = isFavorite
        self.createdAtEpochMs = createdAtEpochMs
        self.updatedAtEpochMs = updatedAtEpochMs
        self.audioSource = audioSource
    }
}
```
Core Data를 선택할 경우 위와 동일한 필드로 `.xcdatamodeld`를 구성하고 cascade delete rule을 동일하게 적용한다.

검증 조건: `startMs >= 0`, `endMs > startMs`, `endMs <= audio duration`, 구간 길이 <= 60초.

## 6. 재생 엔진 (AVFoundation)

플레이어를 View나 ViewModel 안에서 직접 생성하지 않고, 별도 `PlayerEngine` 타입(protocol + 구현체)으로 감싼다.

```text
PlayerEngine (protocol)
  └── AVAudioEngine 또는 AVPlayer 기반 구현체
        ├── AVAudioSession (카테고리: .playback, 옵션: 백그라운드 허용)
        ├── MPNowPlayingInfoCenter (잠금화면/제어센터 표시)
        └── MPRemoteCommandCenter (재생/일시정지/탐색/이어폰 버튼)
UI
  └── PlayerEngine을 관찰하는 ViewModel
```

지원 기능: 재생/일시정지/탐색/속도 조절(`AVPlayer.rate` 또는 `AVAudioUnitTimePitch`) / 잠금화면·제어센터 표시 / 이어폰 버튼 / 오디오 세션 인터럽션(전화 등) 처리 / 출력 경로 변경 대응(`AVAudioSession.routeChangeNotification`) / 앱 백그라운드 전환 시 재생 유지 / 다른 앱 오디오 포커스 요청 시 정책 처리

```swift
struct PlaybackState: Equatable {
    var mediaId: String?
    var isPlaying: Bool = false
    var positionMs: Int64 = 0
    var durationMs: Int64 = 0
    var playbackSpeed: Float = 1.0
    var repeatSegment: RepeatSegment?
    var error: PlaybackError?
}
```
위치 갱신은 무한 polling 금지 — `CADisplayLink`나 저주기 `Timer` 대신 재생 중에만 적절한 주기로 갱신하고, 화면이 보이지 않거나 정지 상태면 중단한다.

## 7. 구간 반복

```swift
struct RepeatSegment: Equatable {
    let startMs: Int64
    let endMs: Int64
}
```
동작 방식: 시작 시 startMs로 seek → 재생 위치가 endMs 도달 시 startMs로 복귀 → 해제 전까지 반복 → 구간 밖 수동 탐색 시 정책 일관 처리. `AVPlayer`의 `addPeriodicTimeObserver`로 위치를 관찰하며 경계값을 체크한다. 완벽한 무음절 반복은 코덱/버퍼링 특성상 보장하지 않는다.

## 8. 결제 (StoreKit 2)

`Product.products(for:)`로 상품 조회 / `product.purchase()`로 구매 실행 / `Transaction.updates`로 구매·환불 이벤트 구독 / `Transaction.currentEntitlements`로 현재 보유 권한 확인 / `AppStore.sync()`로 구매 복원 / 대기 중(Ask to Buy 등) 트랜잭션 처리 / 취소·실패 처리 / 로딩 상태.

구매 여부를 메모리 Bool만으로 관리하지 않는다. 로컬 entitlement 캐시 + 앱 시작·복원 시 `currentEntitlements`와 동기화. 서버 검증 없는 MVP라면 그 사실을 명시하고, 추후 App Store Server API 연동을 붙일 수 있도록 PurchaseRepository를 분리한다. Sandbox 테스터 계정과 StoreKit Configuration 파일로 로컬 테스트 환경을 구성한다.

가격은 코드에 하드코딩하지 않고 `Product.displayPrice`가 제공하는 현지화 가격을 표시한다.

## 9. 내보내기 (AVAssetExportSession)

```text
오디오 코덱: AAC-LC
컨테이너: MPEG-4
사용자 파일 확장자: .m4a
```

`AVAssetExportSession`으로 위 형식에 맞는 preset/outputFileType을 명시적으로 지정해 내보낸다. `UIDocumentPickerViewController`(export mode) 또는 `.fileExporter`로 저장 위치를 선택하고, 진행률(진행 스트림 또는 `progress` 폴링) / 성공·실패 / 취소를 처리한다.

MP3가 반드시 필요하면 서드파티 인코더를 검토하되, Android와 동일하게 라이선스·App Store 정책·앱 크기·인코딩 속도·배터리·유지보수 상태를 먼저 보고서로 제시한 뒤 진행한다.

화면 전환이나 백그라운드 전환에도 안정적이어야 하며, 장시간 작업은 `BGProcessingTask`(BackgroundTasks 프레임워크) 도입을 검토한다.

## 10. 로컬 설정 저장

작은 설정값(테마, 기본 재생 속도, 탐색 간격, 마지막 정렬, 최초 실행 여부)은 `UserDefaults`에 저장한다. 민감한 값이 생기면 Keychain을 별도로 검토한다. 저장 구간/오디오 정보는 SwiftData에만 저장한다. View에서 `UserDefaults`를 직접 읽고 쓰지 않고, Repository를 경유한다.

## 11. 무료/PRO 정책 (iOS 반영)

무료: 저장 구간 최대 20개 / 저장한 구간 재생·반복·편집·삭제 / 저장한 구간 M4A 내보내기
PRO: 저장 구간 무제한 / 내보내기 무제한 / 일회성 평생 이용권

**"광고 제거"는 혜택에 넣지 않는다.**

20개 제한 세부 정책은 product-spec.md 4.1절과 동일하게 구현한다 (앱 전체 합계 기준 / 삭제 시 즉시 복구 / 내보내기 횟수 무관 / PRO 상실 시 기존 데이터 자동 삭제 금지, 신규 추가만 제한).

## 12. 오류 처리 / 테스트

product-spec.md 6장, 7장 항목을 그대로 따른다. 개발자용 예외 메시지를 그대로 사용자에게 노출하지 않는다. 로그에 bookmark 원문이나 민감한 파일 경로를 불필요하게 기록하지 않는다.

## 13. 구현 순서

각 단계가 끝날 때마다 다음을 보고한다: ① 구현 내용 ② 변경된 파일 ③ 선택한 라이브러리/SDK 버전 ④ 빌드/테스트 결과 ⑤ 경고와 남은 문제 ⑥ 다음 단계.

- **Phase 1**: 프로젝트 기반 — Xcode 프로젝트 생성/SwiftUI App/Navigation(NavigationStack)/기본 화면(플레이어, 저장 구간 목록, 설정)/실제 빌드 실행. **AVFoundation 재생 엔진, SwiftData, StoreKit, 실제 내보내기는 이 단계에서 구현하지 않는다.**
- **Phase 2**: 파일 선택 및 재생 — fileImporter/bookmark(옵션 검증 포함)/AVAudioSession 설정/PlayerEngine/재생·일시정지·탐색/백그라운드 재생
- **Phase 3**: 구간 지정 및 반복 — 시작점/종료점/유효성 검사/60초 제한/A-B 반복
- **Phase 4**: SwiftData 저장 — 모델/Repository/목록/수정·삭제/cascade delete
- **Phase 5**: 무료 제한 — 20개 제한/안내 화면/PRO 정책 분기
- **Phase 6**: 내보내기 — AVAssetExportSession으로 AAC-LC/MPEG-4(.m4a) 내보내기/저장 위치 선택/진행률/실패·취소/MP3 도입 보고서
- **Phase 7**: 결제 — StoreKit 2/일회성 PRO/구매/복원/entitlement/Sandbox 테스트
- **Phase 8**: 품질 개선 — 다크모드/접근성(VoiceOver, Dynamic Type)/오류처리/테스트/성능/릴리스 빌드/App Store 심사 체크리스트

## 14. 첫 번째 작업 — Phase 1

다음 결과물을 제공하라.

- 전체 프로젝트 폴더 구조
- Xcode 프로젝트/타깃 설정
- App 진입점 (SwiftUI App)
- NavigationStack 기반 화면 전환 구조
- 플레이어 화면의 기본 UI
- 저장 구간 목록 화면의 기본 UI
- 설정 화면의 기본 UI
- 실행 가능한 최소 코드

코드를 생성한 뒤 임의로 완료했다고 선언하지 말고, **실제 Xcode 빌드(⌘B) 및 시뮬레이터 실행**으로 오류를 수정하라. 빌드를 실행하지 않은 상태에서 완료했다고 말하지 않는다. 완료 보고에는 생성/변경한 파일, 선택한 SDK/최소 배포 버전, 빌드 결과, 테스트 결과, 경고와 남은 문제, 다음 Phase에서 구현할 항목을 포함한다.
