# 작업 결과와 문제 기록

진행 상태는 [PROGRESS.md](./PROGRESS.md)에서 관리한다. 기기 검증 환경은 Galaxy_S24_API_34이며, 별도 표시가 없으면 물리 기기 검증은 후속 과제다.

## 01 — VS Code 개발 환경 조사

2026-12-22: VS Code CLI, JDK 25.0.3, SDK 37, adb 37, Gradle 9.5.0, AGP 9.3.3, Kotlin Compose 2.2.10, Compose BOM 2026.02.01 확인. 지원 범위 API 28+, 마이크·알림은 API 33·34+ 검증 필요.

## 02 — Kotlin·Compose 프로젝트 구성

2026-12-22: 디버그 빌드 및 에뮬레이터 첫 화면 실행 성공.

- 오류: VS Code 내장 JRE의 `jlink.exe` 누락으로 `JdkImageTransform` 실패.
- 해결: 전체 JDK 25를 `JAVA_HOME`에 지정하고 아래 10번 공통 빌드 명령 사용. 기본 JDK 자동 선택 설정은 별도 확인 필요.

## 03 — MVVM과 세션 상태 정의

2026-12-22: 단위 테스트·빌드 통과. 상태 전이, 중복 시작·중지 방지, 오류 후 재시도, 화면 회전 중 상태 유지 확인.

- 오류: PowerShell에서 따옴표 없는 Gradle `-D` 옵션이 분리됨. 옵션 전체를 따옴표로 묶어 해결(10번 명령 참고).

## 04 — 마이크·알림 권한 안내

2026-12-22: 단위 테스트·빌드·기기 검증 통과. 마이크 거부 시 시작 차단, 알림 거부 시 시작 허용, 권한 재요청 및 앱 설정 복귀 확인.

## 05 — PCM 캡처와 음량 계산

2026-12-22: 단위 테스트·빌드·`PcmCaptureTest` 통과. 16kHz 모노 PCM16, 100ms(1,600샘플) 단위 캡처 및 재시작 확인. 무음 −120, 반진폭 −6.02, 최대 진폭 0 dBFS 확인.

## 06 — 단계별 환경 측정 UI

2026-12-22: 단위 테스트·빌드·화면 및 PCM 기기 테스트 통과. 조용한 단계 10초 측정, 건너뛰기, 재측정, 무신호·읽기 오류 안내, 마이크 반응값의 기준 제외 확인.

2026-12-24: 마이크 입력 확인 안내 단계와 원형 녹음 시작 버튼 분리. 단위 테스트·디버그 빌드·기기 테스트 통과(대기·취소 시 수집 0회, 버튼 선택 후 30프레임). Galaxy_S24_API_34 실제 화면에서 4초 이상 대기 후 3초 측정과 최대 음량 결과 확인. 재현은 환경 측정 → 마이크 입력 확인 → 녹음 시작.

2026-12-24: 원형 마이크 아이콘을 측정 중 일시정지 아이콘으로 전환하고, 다시 누르면 측정 취소 및 마이크 해제 후 대기 상태로 복귀. 단위 테스트 21개·빌드·기기 테스트 2개 통과. 실제 에뮬레이터에서 아이콘 전환과 중간 취소·3초 재측정 확인.

## 07 — 보정값 계산과 설정 저장

2026-12-22: 단위 테스트·빌드·기기 테스트 2개 통과. 고정 표본 중앙값 −46.0, P90 −42.8, 진입 −36.8, 이탈 −39.8 dBFS 확인. 포화 1% 이상 또는 P90−P10 > 12dB를 품질 오류 기준으로 적용. 잘못된 기준은 기존 값을 유지하며, 정상 저장값은 앱 재실행 뒤 유지됨. 실제 취침 환경·입력 장치별 품질 확인 필요.

## 08 — 소음 후보 추출

2026-12-22: 단위 테스트 5개·빌드 통과. 진입 2프레임, 이탈 5프레임, 3초 창·1초 겹침 적용. 200초 입력에서 누락·중복 없이 처리, 최대 버퍼 44프레임, 입력 장치 변경·누락 시 후보 분리 확인. 실제 코골이의 짧은 구간 누락 여부는 11번 검증 대상.

## 09 — 분류 모델과 평가 자료 조사

2026-12-22: 이갈이를 제품 범위에서 제외하고 코골이만 분류 대상으로 확정. Apache-2.0 YAMNet을 연결 후보로 선정. 16kHz 모노 Float32 15,600샘플(975ms) 입력. 검증 전 모든 후보는 미분류 소음으로 유지. [모델 카드](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet) · [Android API](https://developers.google.com/edge/mediapipe/solutions/audio/audio_classifier)

### 11번 평가 자료 후보

- [수동 라벨 코골이 자료](https://www.mdpi.com/2673-4591/11/1/8): 코골이·비코골이 각 2,500클립. 저자 요청 및 이용 조건·참여자 ID 확인 필요.
- [PSG-Audio](https://pmc.ncbi.nlm.nih.gov/articles/PMC8333307/): 212명 연속 녹음. 코골이 구간 별도 주석과 재사용 조건 확인 필요.
- [FSD50K](https://zenodo.org/records/4060432): 말소리·기침 등 비대상 예시. 개별 라이선스 확인 필요. 침구·팬·공조기 소음도 포함할 것.

평가 기준: 사람·방·세션 단위로 학습·기준 조정·최종 평가 분리. 평가 전 임계값·이벤트 매칭 오차·통과 기준 고정. 후보 추출 재현율, 전체 정밀도·재현율·유효 녹음 시간당 오탐을 별도 집계. 저사양 기기에서 p50/p95 추론 지연, 메모리, 대기열·입력 누락 실측.

## 10 — 온디바이스 코골이 분류기 연결

2026-12-24: MediaPipe Tasks Audio 1.5.0 및 YAMNet classification:1 연동(내장 Snoring 라벨 38번). 모델 SHA-256 `4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf` 확인. 후보당 단일 결과, 겹친 창 최대 점수 집계, 모델 실패 시 미분류 유지. 단위 테스트 20개·디버그 APK 및 기기 테스트 APK 빌드·에뮬레이터 테스트 2개 통과(마이크 PCM, 무음, 합성 비대상 입력의 후보 추출 및 추론). 11번 성능 검증과 후속 녹음 서비스·화면 연결 필요.

- 오류: 샌드박스 Gradle 잠금 경로 접근 실패. 사용자 Gradle 캐시 및 전체 JDK 지정으로 해결.
- 오류: `connectedDebugAndroidTest --offline`의 UTP additional-test-output 32.3.3 캐시 누락. APK 설치 및 adb Instrumentation으로 검증 완료.

### 공통 빌드 및 10번 기기 테스트 재현

~~~powershell
$env:GRADLE_USER_HOME = Join-Path $env:USERPROFILE '.gradle'
$env:GRADLE_OPTS = "$env:GRADLE_OPTS -Dorg.gradle.java.installations.auto-detect=false"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb install -r app/build/outputs/apk/debug/app-debug.apk
& $adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
& $adb shell am instrument -w -r -e class app.yourdreamandroid.audio.YamnetAudioClassifierTest app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner
~~~

## 11 — 코골이 분류 성능 검증

2026-12-24: 사용자 승인으로 비용 절감형 파일 단위 예비 평가로 변경. 기존 YAMNet과 Freesound 공개 CC 음원 23개 사용(코골이 8개, 비대상 15개). 16kHz 모노 PCM16 변환, 음량 정규화 없음. 고정 P90 −40 dBFS(진입 −34), 코골이 점수 0.5 기준으로 에뮬레이터의 실제 후보 추출·추론 경로 검증.

- 결과: 코골이 8/8개, 비대상 0/15개 감지. 파일 단위 정밀도 100%, 재현율 100%, 비대상 61분 35.9초에서 오탐 0건(0건/시간). 승인된 예비 기준 통과. 코골이 의심 점수 0.5 이상을 분류에 적용하고 낮은 점수·오류는 미분류 유지.
- 한계: 공개 파일의 설명 라벨로 검증했으며 이벤트별 정답 시각·실제 취침 환경 성능은 15번에서 사용자 검증. 코골이 음원 25분 5.2초 중 의심 후보 88건은 모델 출력값이다.
- 검증: 단위 테스트 21개, 디버그·기기 테스트 APK 빌드, 에뮬레이터 회귀 및 평가 테스트 3개, `git diff --check` 통과. 평가 음원·점수 파일은 PC의 `app/build/yd11-audio/`와 에뮬레이터의 평가 폴더에 저장. 유료 서비스 사용 없음.

자료: Freesound 음원 ID 기준(모두 CC0, 761638만 CC BY 4.0). 코골이 739758, 851240, 414556, 768329, 490902, 458548, 512982, [761638 — Breathing and Snoring, naturenotesuk](https://freesound.org/people/naturenotesuk/sounds/761638/) (공개 재생용 음원을 16kHz 모노로 변환). 비대상 195969, 328175, 384401, 457043, 513954, 553844, 561013, 579571, 584879, 592791, 698061, 806703, 843484, 876328, [408806 — 빗소리 앞부분 22분](https://freesound.org/people/arczi19/sounds/408806/). [DreamCatcher](https://huggingface.co/datasets/THU-PI-Sensing/DreamCatcher)는 로그인·접근 약관이 필요한 보조 후보로 보류.

재현: 공개 음원을 변환한 `.pcm` 파일을 에뮬레이터 `/sdcard/Android/data/app.yourdreamandroid/files/yd11/`에 넣고, 10번 공통 빌드 후 다음 명령 실행. 결과는 같은 기기 폴더의 `scores.tsv`에 저장한다.

~~~powershell
& $adb shell am instrument -w -r -e yd11Evaluation true -e class app.yourdreamandroid.audio.SnoringEvaluationTest app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner
~~~

15번 8시간 야간 테스트는 사용자 직접 수행으로 변경했다. Codex는 절차를 제공하고 보고된 결과를 기록한다.

### UI · 2026-12-24
밤하늘 테마와 Pretendard 적용. 디버그 빌드 및 Galaxy S24 API 34 에뮬레이터 실행 성공. UI 테스트는 사용자 직접 수행.
