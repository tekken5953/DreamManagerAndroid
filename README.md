# 수면 매니저

취침 중 주변 소리를 기기에서 분석하고 코골이 의심 소음과 녹음 통계를 확인할 수 있는 Android 앱입니다. 사용자가 녹음을 시작하면 화면을 잠근 상태에서도 소리를 분석합니다.

## 주요 기능

- **최초 실행 권한 안내** — 필수 마이크 권한과 선택 알림 권한을 구분해 요청합니다. 마이크 권한을 허용하면 앱을 이용할 수 있습니다.
- **녹음 환경 설정** — 조용한 상태, 선풍기·공조기 작동 상태, 최종 취침 환경을 측정해 감지 기준을 설정합니다.
- **실시간 음량 확인** — 최근 12초의 dBFS 그래프와 녹음 경과 시간을 제공합니다.
- **백그라운드 녹음** — 마이크 포그라운드 서비스를 이용해 화면이 꺼져도 분석을 계속합니다. 앱에서 녹음을 종료할 수 있으며, 알림을 허용하면 알림에서도 종료할 수 있습니다.
- **온디바이스 소음 분류** — 내장 YAMNet 모델로 코골이 의심 소리를 감지하고 그 외 소리는 미분류 소음으로 처리합니다.
- **녹음 기록 및 통계** — 유효 녹음 시간, 누락 시간, 코골이 의심 횟수, 누적 지속 시간, 시간당 횟수, 평균 반복 간격을 확인하고 기록을 삭제할 수 있습니다. 시간당 횟수는 유효 녹음 1시간 이상부터 표시합니다.
- **수면 타임라인 및 시간대별 그래프** — 첫 감지 경과 시각(수면 타임라인) 및 시간대별 코골이 횟수 가로 그래프 제공 (상세 통계 펼치기/접기 지원)
- **다시 듣기 및 클립 관리** — 유형별 필터 탭, 재생/일시정지/종료 제어 및 세션별 클립 관리 지원
- **기기 내부 데이터 관리** — 실시간 분석에 사용한 PCM은 처리 후 폐기하고 감지 메타데이터와 환경 설정을 기기 내부에 저장합니다. 시스템 종료나 권한 회수로 녹음이 끊기면 저장된 기록을 중단 상태로 복구합니다.

## 사용 방법

1. 앱을 실행하고 **권한 요청**을 누릅니다. 마이크 권한은 필수이며, Android 13 이상에서 요청하는 알림 권한은 선택입니다.
2. 휴대폰을 실제 취침 위치에 두고 **녹음 환경 설정**에서 단계를 측정합니다. 사용하지 않는 팬·공조기 측정 단계는 건너뛸 수 있습니다.
3. 최종 환경 측정 결과와 감지 기준을 확인한 뒤 설정을 저장합니다.
4. **수면 녹음 시작**을 눌러 녹음 준비 화면으로 이동한 뒤 **녹음 시작**을 누릅니다. 환경 설정을 완료하기 전에 수면 녹음 시작을 누르면 안내 메시지가 표시됩니다. 실시간 그래프를 확인하고 필요하면 잠금 화면 제어를 위한 알림 권한을 허용합니다.
5. 앱 또는 알림에서 **녹음 종료**를 누르면 결과를 확인할 수 있습니다. **녹음 기록**에서 이전 결과를 다시 조회할 수 있습니다.

환경 설정, 녹음 준비 및 결과, 녹음 기록 화면은 제목 왼쪽의 뒤로 가기 버튼으로 이전 화면에 돌아갈 수 있습니다.

코골이 의심 통계의 시간 기준은 실제로 처리된 유효 녹음 시간입니다. 분류 성능은 주변 소음, 마이크 위치와 기기 특성에 영향을 받으며 영상·게임 소리도 오탐을 일으킬 수 있습니다.

## 기술 스택

| 영역 | 기술 |
|---|---|
| 언어 및 UI | Kotlin, Jetpack Compose, Material 3 |
| 아키텍처 | MVVM, StateFlow, Kotlin Coroutines |
| 오디오 처리 | Android AudioRecord, 16kHz 모노 PCM16 |
| 소음 분류 | MediaPipe Tasks Audio, YAMNet (TFLite) |
| 내부 저장 | Room, Preferences DataStore |
| 백그라운드 실행 | Android microphone 유형 Foreground Service |

### 프로젝트 구조

```text
app/src/main/java/app/sleepmanager/
├── audio/       # PCM 캡처, 음량 계산, 후보 추출 및 모델 추론
├── domain/      # 환경 보정, 분류 판정, 세션 상태 및 통계
├── data/        # Room Entity, DAO, Database, Repository 및 DataStore 설정
├── service/     # 녹음 서비스 및 알림 제어
└── ui/          # 화면 이동, 권한 관리, Compose 화면, ViewModel, 테마
```

## 소리 감지 방식

100ms PCM 프레임마다 RMS를 계산하고 dBFS로 변환합니다. 최종 취침 환경의 90백분위수(P90)에 6dB를 더한 값을 감지 시작 기준으로 사용하며, 시작 기준보다 3dB 낮은 값을 감지 종료 기준으로 사용합니다. 소음 후보를 추출한 후 YAMNet의 코골이 점수가 0.5 이상일 때 코골이 의심으로 분류합니다.

dBFS는 마이크의 디지털 입력 크기를 나타냅니다. 0에 가까울수록 입력이 강하며 기기별 마이크 감도에 따라 측정값이 달라질 수 있습니다.

## 개발 및 실행

### 개발 환경

- Windows PowerShell, VS Code 또는 Android Studio
- JDK 25 (검증 환경 25.0.3)
- Android SDK 37 및 Platform Tools
- Android API 28 이상을 대상으로 개발
- Gradle Wrapper 9.5.0, AGP 9.3.3

### 빌드와 단위 테스트

저장소를 복제한 후 프로젝트 루트에서 실행합니다. JDK와 Android SDK 경로는 개발 환경에 설정합니다.

```powershell
git clone https://github.com/tekken5953/YourDreamAndroid.git
cd YourDreamAndroid
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

디버그 APK 생성 경로는 `app/build/outputs/apk/debug/app-debug.apk`입니다. USB 디버깅을 허용하고 ADB를 사용할 수 있다면 연결된 휴대폰에 설치합니다.

```powershell
adb devices
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
```

기기 테스트는 연결된 Android 기기 또는 에뮬레이터에서 실행합니다. 상세 빌드 환경 설정과 ADB를 이용한 재검증 절차는 [PROGRESS_ISSUE.md](PROGRESS_ISSUE.md)를 참고하세요.

### CI 자동 검증

[Android CI](.github/workflows/android-ci.yml)는 main 브랜치에 대한 push, pull request 및 GitHub Actions의 수동 실행에서 단위 테스트, 디버그 앱·기기 테스트 APK 빌드, API 34 에뮬레이터 기기 테스트를 수행합니다. Actions의 `Android CI` 실행 상세에서 결과를 확인하고 `android-test-reports` 아티팩트를 내려받을 수 있습니다.

동일한 변경 사항의 CI가 통과하면 해당 검증의 로컬 중복 실행을 생략할 수 있습니다. 최초 CI 실행 전에는 GitHub Actions 사용 가능 여부와 무료 실행 할당량을 확인합니다. 실제 휴대폰의 마이크, 장시간 녹음 및 별도 인자가 필요한 테스트 시나리오는 기존 기기 검증 절차를 따릅니다.

## 개발 현황

2026년 12월 27일 기준으로 기본 감지·기록·통계 기능과 UI/UX 개선을 구현했습니다. 권한 요청과 화면 이동을 개선하고 오디오 처리, Compose 화면, ViewModel, 녹음 서비스 및 저장 계층의 책임을 분리했습니다. 환경 측정 입력 경로 검증과 추론 오류 처리도 보완했으며 음량 표시는 dBFS로 통일했습니다.

- SELF-05 관련 선별 단위 테스트 26개와 최신 디버그·기기 테스트 APK 빌드 통과
- Galaxy S24 API 34 에뮬레이터의 화면 꺼짐 10분 연속 녹음, 권한 회수, 통화, 저장 오류 및 중단 복구 검증 통과
- dBFS 표시 및 보정 저장 화면의 기기 확인 필요
- 최근 권한 안내, 화면 이동 및 리팩터링 변경 사항의 기기 확인 필요
- 실제 휴대폰 8시간 야간 녹음 및 감지·누락·오탐 검증 진행 중

작업별 현황은 [PROGRESS.md](PROGRESS.md), 검증 결과와 사용자 실기기 테스트 절차는 [PROGRESS_ISSUE.md](PROGRESS_ISSUE.md)에 기록합니다.

## 포함 리소스

- YAMNet (classification:1, Google MediaPipe) — [모델 원본](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet), [AudioSet 학습 자료](https://research.google.com/audioset/), [Apache License 2.0 원문](app/src/main/assets/yamnet/LICENSE.txt).
- Pretendard Regular 1.3.9 (길형진) — [원본 배포](https://github.com/orioncactus/pretendard/releases/tag/v1.3.9), [SIL OFL 1.1 원문](app/src/main/assets/licenses/Pretendard-OFL.txt).
- 배포 라이브러리 — [사용 라이브러리·라이선스 및 저작권 고지](app/src/main/assets/licenses/ThirdPartyNotices.txt).
- 개발 단계 평가 자료 — [Freesound 음원 23개 출처](app/src/main/assets/licenses/EvaluationSources.txt). [Breathing and Snoring — naturenotesuk](https://freesound.org/people/naturenotesuk/sounds/761638/) ([CC BY 4.0](https://creativecommons.org/licenses/by/4.0/))은 평가용 16kHz 모노 PCM16으로 변환했습니다.

앱의 홈 하단 **앱 정보**에서 자료 출처와 오프라인 라이선스 원문을 확인할 수 있습니다.
