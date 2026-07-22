# ClipBook - 공통 제품 사양 (product-spec)

이 문서는 Android/iOS 양쪽 구현 스펙(android-spec.md, ios-spec.md)이 공통으로 참조하는 **단일 진실 공급원**이다.
정책이 바뀌면 이 문서를 먼저 고치고, 두 플랫폼 스펙에 동일하게 반영한다.

> 이 문서는 기획 확정용이다. **이 문서만으로는 어느 개발 도구에도 넣지 않는다.**
> Android 작업은 android-spec.md, iOS 작업은 ios-spec.md를 사용하고, 필요한 범위만 이 문서에서 발췌해 참조시킨다.

### 공통 상수 (단일 진실 공급원)

```text
앱 이름: ClipBook
Android 패키지명: com.clipbook.app
무료 저장 구간: 앱 전체 합계 20개
상품 ID: clipbook_pro_lifetime
하단 탭: 홈 / 저장 구간 / 설정
플레이어 라우트: player/{audioSourceId}?segmentId={segmentId}  (segmentId 선택)
```

### 사용자 흐름

```mermaid
flowchart TD
  Home[홈 · 최근 오디오] -->|최근 파일 선택| Player[플레이어]
  Home -->|내 파일에서 가져오기| FilePicker[시스템 파일 선택기]
  FilePicker -->|선택 완료| Player
  Player -->|20개 미만 저장| Saved[구간 저장 완료]
  Saved -->|목록 보기| Segments[저장 구간]
  Player -->|20개 도달| ProGate[PRO 안내]
  ProGate -->|PRO 보기| Paywall[PRO 구매 화면]
  Segments -->|구간 선택| Player
  Segments -->|편집| Edit[구간 편집]
```

---

## 1. 제품 개요

앱 이름: **ClipBook**

ClipBook은 사용자가 스마트폰에 있는 오디오 파일을 선택한 뒤, 원하는 재생 구간을 저장하고 반복해서 들을 수 있는 오디오 플레이어다.

오디오 원본은 절대 수정하지 않는다. 저장 구간은 실제 오디오 파일을 자르는 방식이 아니라 다음 정보만 저장하는 **비파괴 가상 구간 방식**으로 구현한다.

- 원본 오디오 참조(플랫폼별 방식은 각 스펙 문서 참조)
- 시작 위치
- 종료 위치
- 구간 제목
- 생성 날짜

핵심 흐름:

**홈(파일 목록) → 플레이어 → 시작점·종료점 지정 → 구간 저장 → 구간 반복 재생 → 필요 시 파일로 내보내기**

앱을 플래시카드나 복습 스케줄 앱으로 만들지 않는다. 망각곡선, 퀴즈, 단어장, AI 기능은 MVP에 포함하지 않는다.

문구에서 다음 표현을 사용한다: **저장 구간 / 구간 반복 / 구간 내보내기**
다음 표현은 사용하지 않는다: 대사 클립 / 문장장 / Audio Anki / 망각곡선 / 플래시카드

## 2. 공통 데이터 모델

시간값은 실수(초)가 아니라 **정수 밀리초**로 저장한다. (Android `Long`, iOS `Int64`)

**AudioSource**
- id
- 원본 참조 (Android: `contentUri` / iOS: `bookmarkData`)
- displayName
- mimeType / UTType
- durationMs: Long
- fileSizeBytes: Long?
- createdAtEpochMs: Long
- lastOpenedAtEpochMs: Long

**SavedSegment**
- id
- audioSourceId (FK, cascade delete)
- title
- startMs: Long
- endMs: Long
- sortOrder: Long
- isFavorite: Bool
- createdAtEpochMs / updatedAtEpochMs

검증 조건 (공통):
```
startMs >= 0
endMs > startMs
(endMs - startMs) >= 100ms   // 최소 구간 길이
endMs <= audio duration
segment duration <= 60 seconds
```

## 3. 화면 구성 (공통 UX)

디자인 컨셉: **테이프 마커** — 시작·종료점은 amber 브래킷으로, 핵심 CTA(재생·저장·구매)는 brand blue로 통일. 시간 숫자는 monospace.

하단 탭: **홈 / 저장 구간 / 설정**. 플레이어는 탭이 아니라 홈(또는 구간 재생)에서 push.

### 3.0 홈(파일 목록) — 앱 첫 화면
최근 열었던 오디오 목록(이름·길이·마지막 열람) / 항목 탭 시 플레이어로 이동 / 목록이 비어 있으면 "내 파일에서 가져오기"(SAF) CTA / Free일 때 저장 구간 사용량 `n/20` 힌트
(MVP: 내 파일(SAF)만. 클라우드 연동은 이후)

### 3.1 플레이어 화면
파일명 / monospace 시간 / **실제 오디오 기반 축약 파형**(MediaExtractor+MediaCodec peak, 캐시 `files/waveforms/`) / 탭·드래그 seek / A/B amber 마커 / 재생·속도·구간 저장 / 실패 시 SeekBar fallback / skeleton 로딩

**A/B 핸들 (파형 위 직접 조정)**
- A(시작)·B(종료) 핸들을 파형 위에 표시하고 좌우 드래그로 조정한다.
- 드래그 중 현재 시간값을 실시간 표시한다.
- A는 B보다 뒤로, B는 A보다 앞으로 이동할 수 없다.
- 최소 구간 100ms, 최대 구간 60초를 적용한다.
- 핸들 위치는 전체 오디오 시간과 정확히 매핑한다.
- 드래그 중에는 DB/Room 저장을 하지 않고, 드래그 종료 시에만 상태를 반영한다.
- 드래그 종료 후 해당 지점 근처로 미리듣기(seek)한다.
  - A 핸들: `A` 위치
  - B 핸들: `max(A, B - 700ms)` 위치
- ±100ms·±500ms 미세 조정 버튼은 드래그와 함께 유지한다(빠른 조정=드래그, 정밀 조정=버튼).
- TalkBack: 핸들별 접근성 라벨과 ±100ms·±500ms 조정 액션을 제공한다.

**파형 MVP에서 제외**
- 실시간 FFT / 주파수 스펙트럼 / 음악 시각화 효과 / 스테레오 채널 분리 / 파형 직접 삭제·변형

파형 캐시 무효화: contentUri·durationMs·fileSizeBytes 변경 시 재생성

### 3.2 저장 구간 목록
Free: `n/20개 저장` + `무료 플랜` + 프로그레스 바 / PRO: `n개` + `ClipBook PRO · 무제한`(분모·바 없음) / 카드 탭 = 즉시 A-B 반복 재생 / 수정·삭제·내보내기는 별도 버튼
(드래그 정렬은 MVP 이후)

### 3.2.1 PRO 안내(20개 제한)
저장 시도 시 20개 도달하면 표시 / 혜택(무제한·광고 없음) / 스토어 현지화 가격(하드코딩 금지) / 구매·복원 CTA

### 3.3 구간 편집 화면
플레이어와 동일한 **실제 오디오 peak 파형** + A/B 핸들 드래그(3.1과 동일 제약) / 시작점·종료점 미세 조정(100ms / 500ms 단위 이동) / 편집 중 미리듣기 / 반복 미리듣기 / 취소 / 저장

### 3.4 설정 화면
테마(시스템/라이트/다크) / 기본 재생 속도 / 앞뒤 이동 간격 / PRO 상태 / 구매 복원 / 개인정보 처리방침 / 오픈소스 라이선스 / 앱 버전

## 4. 무료 / PRO 정책

무료 사용자는 ClipBook의 핵심 재생·반복·편집·내보내기 기능을 모두 사용할 수 있다. 다만 앱 전체 저장 구간은 20개까지이며, 무료 버전에는 사용 흐름을 방해하지 않는 광고를 표시한다.

| 무료 | PRO |
|---|---|
| 저장 구간 최대 20개 | 저장 구간 무제한 |
| 저장한 구간 재생·반복·편집·삭제 | 저장한 구간 재생·반복·편집·삭제 |
| 저장한 구간 M4A 내보내기 | 저장 제한 없는 내보내기 |
| 광고 표시 | 모든 광고 제거 |
| 무료 이용 | 일회성 평생 이용권 |

상품 ID 예: `clipbook_pro_lifetime`

국내 기준 가격은 4,900원으로 계획하되, 가격 문자열을 코드에 하드코딩하지 않는다. **Android**는 Play `ProductDetails`, **iOS**는 `Product.displayPrice`에서 스토어가 제공하는 국가별 현지화 가격을 그대로 표시한다.

### 4.1 20개 제한 상세 정책

```
- 제한 기준은 앱 전체에서 "현재 저장된 구간 합계" 20개다. 오디오 파일별 20개가 아니다.
- 구간을 삭제하면 즉시 저장 가능한 슬롯이 복구된다.
- 내보내기는 별도 횟수로 계산하지 않는다. 저장된 구간은 몇 번이든 반복 내보내기 가능하다.
- PRO를 구매한 뒤에도 기존 데이터는 그대로 유지된다.
- 환불되거나 PRO 권한을 잃어도, 20개를 초과해 저장돼 있던 기존 구간을 자동 삭제하지 않는다.
  다만 PRO 권한이 없고 저장 구간이 이미 20개 이상이면 "새 구간 추가"만 제한한다.
```
마지막 두 항목이 특히 중요하다. 구매 권한 변화를 이유로 사용자 데이터를 임의로 삭제해서는 안 된다.

### 4.2 광고 정책

무료 버전 광고는 오디오 학습 흐름을 끊지 않는 위치에만 표시한다.

권장 위치:
- 저장 구간 목록 하단 배너
- 설정 화면 하단 배너
- 내보내기 완료 후 낮은 빈도의 전면 광고

광고를 표시하지 않는 상황:
- 오디오 재생 중
- A-B 반복 재생 중
- 시작점 또는 종료점 지정 직후
- 구간 저장 직전
- 앱 실행 직후마다
- 오디오 파일 선택 직후
- 20개 제한 안내 직전
- 내보내기 시작 직전
- 오류 발생 직후

전면 광고는 내보내기 완료 3~5회당 최대 1회 수준으로 제한한다. 같은 앱 실행 세션에서 연속 노출하지 않고, 광고 로딩 실패 시 사용 흐름을 그대로 진행한다. 광고 시청을 저장이나 내보내기의 필수 조건으로 만들지 않는다.

## 5. 내보내기 정책

1단계 MVP: **M4A/AAC-LC**로 내보낸다.

```
오디오 코덱: AAC-LC
컨테이너: MPEG-4
사용자 파일 확장자: .m4a
MIME type: audio/mp4
```

두 플랫폼 모두 사용하는 인코더/프레임워크의 현재 버전에 맞는 출력 설정(Android: Media3 Transformer의 Muxer 설정 / iOS: AVAssetExportSession의 preset·outputFileType)을 **명시적으로 지정**한다. 단순히 파일 확장자만 `.m4a`로 바꾸는 방식은 사용하지 않는다.

2단계: MP3가 반드시 필요하면 별도 인코더를 검토한다. **결론을 먼저 문서로 보고한 뒤** 구현에 들어간다. 검토 기준은 라이선스, 스토어 정책, 앱 크기, 인코딩 속도/배터리, 유지보수 상태.

> Android는 Media3 Transformer가 AAC 출력을 우선 지원하고, iOS는 AVFoundation이 특허 이슈로 MP3 인코더를 기본 제공하지 않는다. 두 플랫폼 모두 같은 이유로 M4A 우선 전략이 맞다.

## 6. 오류 처리 (공통 항목)

지원하지 않는 형식 / 손상된 파일 / 원본 접근 권한 상실 / 원본 파일 삭제 / 재생 준비 실패 / 알 수 없는 길이 / 시작·종료점 오류 / 60초 초과 / 내보내기 저장 공간 부족 / 인코딩 실패 / 결제 연결 실패 / 상품 조회 실패 / 구매 취소·보류·중복 / 로컬 DB 마이그레이션 오류

- 개발자용 예외 메시지를 그대로 노출하지 않는다.
- 로그에 원본 참조 전체나 민감한 파일 경로를 불필요하게 남기지 않는다.

## 7. 테스트 항목 (공통 기준, 프레임워크만 플랫폼별)

- 구간 시작·종료 검증 / 60초 제한 / 무료 20개 제한 / PRO 무제한 분기
- 재생 시간 포맷 / 구간 정렬 / Repository 동작 / entitlement 상태 변환
- 로컬 DB: 저장·수정·삭제·cascade 삭제·마이그레이션
- UI: 오디오 미선택 상태, 재생 화면, 시작·종료점 지정, 구간 저장, 20개 제한 안내, PRO 화면, 광고 표시/제거, 오류 메시지
- 재생 엔진은 인터페이스/프로토콜로 감싸 테스트 더블 주입 가능하게 만든다.

## 8. 플랫폼 차이 요약표

| 영역 | Android | iOS |
|---|---|---|
| 언어/UI | Kotlin + Jetpack Compose | Swift + SwiftUI |
| 파일 접근 지속성 | `content:// Uri` + `takePersistableUriPermission` | Bookmark 기반 (옵션은 ios-spec 참조 — 실제 검증 필요) |
| 로컬 DB | Room 2.x (안정) | SwiftData (또는 Core Data) |
| 재생 엔진 | Media3 ExoPlayer | AVAudioEngine / AVPlayer |
| 백그라운드 재생/잠금화면 | MediaSessionService + MediaSession | `UIBackgroundModes: audio` + MPNowPlayingInfoCenter/MPRemoteCommandCenter |
| 설정 저장 | DataStore | UserDefaults |
| 결제 | Google Play Billing 9.x | StoreKit 2 |
| 내보내기 | Media3 Transformer (AAC-LC / MPEG-4 / .m4a) | AVAssetExportSession (AAC-LC / MPEG-4 / .m4a) |
| DI | Hilt | 수동 DI / Environment 기반 |
| 접근성 | TalkBack, content description | VoiceOver, Dynamic Type |

## 9. 진행 방식

**Android Phase 1~6 코드는 현재 저장소에 이미 존재한다.** 신규 생성이 아니라 유지보수·검증·Phase 7~8 완료가 목표다. Cursor/Android 작업 시 `android-spec.md` §15(현재 작업 원칙)를 따른다.

이후 iOS 이식 시 검증된 정책을 그대로 옮기는 순차 진행을 기본으로 한다.

동시 진행이 꼭 필요하면 이 문서(product-spec.md)를 단일 기준으로 유지하고, 정책이 바뀔 때마다 android-spec.md와 ios-spec.md 양쪽에 동일하게 반영한다.

**중요**: 개발 도구(Cursor, Claude Code 등)에는 이 문서 대신 android-spec.md 또는 ios-spec.md를 넣는다. 한 세션에 두 플랫폼 스펙을 동시에 넣지 않는다 — 파일이 섞이거나 검증 없이 대량 코드만 생성될 위험이 있다.
