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

### 12 · 2026-12-24
저장한 환경 기준으로 마이크 포그라운드 서비스에서 PCM 입력과 YAMNet 추론을 실행한다. 32프레임 큐에서 넘친 구간은 다음 후보와 분리하고, 중지 시 마지막 후보까지 처리한다.

- 단위 테스트 22개와 디버그 빌드 통과. Galaxy S24 API 34 에뮬레이터에서 기기 테스트 3개 통과.
- 화면 꺼짐 10분 동안 매분 PCM 입력과 추론 횟수 증가, 처리 큐 누락 0개. 연속 추론을 검증하기 위해 테스트 전용 보정 기준을 사용했다. 앱 중지·알림 중지·입력 기기 불일치 후 서비스 및 알림 종료와 마이크 재사용 확인.
- 재검증은 앱·테스트 APK 설치 후 `adb shell am instrument -w -e screenOffTest true -e class app.yourdreamandroid.service.RecordingServiceTest app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner` 실행.

### 13 · 2026-12-24
Room 2.8.4와 KSP 2.3.4 사용. 세션·감지·누락 메타데이터 저장, 주기적 체크포인트, 프로세스 재시작 복구, 세션 삭제 및 DB 백업 제외 구현. 단위 테스트 22개와 디버그·기기 테스트 APK 빌드 통과. Galaxy S24 API 34 기기 테스트 3개 통과. DB 재개방·중복 저장 방지·연쇄 삭제·프로세스 ID 변경에 따른 중단 복구 및 실제 녹음 종료 시 유효 시간·완료 상태 저장, 입력 기기 불일치 후 마이크 해제를 확인했다. 테스트 후 에뮬레이터 종료.

### 14 · 2026-12-24

종료 결과와 기록 목록·상세 화면에 유효 녹음 시간, 코골이 의심 횟수, 구간 합집합 누적 시간, 시간당 횟수, 누락 구간을 제외한 평균 반복 간격 및 유효 간격 표본 수 표시. Room 상세 조회에 세션·이벤트·누락을 연결했다.

- 검증: 단위 테스트 25개, 디버그·기기 테스트 APK 빌드, Galaxy S24 API 34 기기 테스트 3개 통과. 실제 앱 재실행 후 기존 중단 세션 목록·상세와 0초·계산 불가 표시 확인. `git diff --check` 통과. 에뮬레이터 종료.
- 오류 및 해결: 샌드박스 사용자 Gradle 캐시 잠금 파일 접근 거부는 도구 승인 후 기존 캐시 사용으로 해결. 기존 서비스 테스트의 SessionScreen 호출부에 추가 인자가 없어 기기 테스트 APK 컴파일 실패했으며 호출부 수정 후 재빌드 통과.
- 재검증: 공통 빌드 절차 후 `adb shell am instrument -w -r -e class 'app.yourdreamandroid.data.RecordingRepositoryTest,app.yourdreamandroid.ui.session.RecordingHistoryScreenTest,app.yourdreamandroid.service.RecordingServiceTest#appStopReleasesMicrophone' app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner` 실행. 실제 휴대폰 및 8시간 수면 검증은 15번에서 수행.

### 15 · 2026-12-24

마이크 읽기 지연이 3초를 넘거나 Android의 동시 캡처 정책으로 입력이 차단되거나 통화 모드에 진입하면 녹음을 오류로 종료한다. 최종 DB 저장 실패 시 같은 프로세스에서도 활성 세션 보호를 해제하고 저장된 체크포인트를 중단 기록으로 복구한다. 상세 화면에 총 경과 시간·처리 누락·미분류 소음 수와 삭제 확인 기능을 제공한다. [AudioRecordingConfiguration](https://developer.android.com/reference/android/media/AudioRecordingConfiguration#isClientSilenced()) · [Android 오디오 입력 공유](https://developer.android.com/media/platform/sharing-audio-input)

- 검증: 단위 테스트 25개와 앱·기기 테스트 APK 빌드 통과. Galaxy S24 API 34 기본 기기 테스트 14개 통과. 별도 시나리오로 `am force-stop`, `pm revoke RECORD_AUDIO` 이후 체크포인트 복구·서비스 미재시작, 모의 통화 중 오류 종료, 알림 권한 거부 상태 앱 내 중지 검증 통과. SQLite 용량 제한 오류 및 최종 저장 오류 주입, 기존 기록 보존·자원 해제·삭제 확인도 통과했다.
- 오류 및 해결: SQLite 용량 제한 테스트는 WAL 연결마다 제한이 다르게 적용되어 격리 테스트 DB를 TRUNCATE 방식으로 구성했다. SQLite 용량 초과 시 자동 롤백 후 Room 종료 단계에서 롤백 오류가 전달되는 경우도 확인했다. 실제 저장 실패, 이벤트 미저장, 이전 체크포인트 보존을 모두 단언해 재시험 통과.
- 화면 꺼짐 10분 재검증 통과(604.631초). 매분 PCM 입력 540프레임 이상, YAMNet 추론 횟수 증가, 처리 누락 0개, 알림 중지 및 마이크 해제 확인. 실제 앱 재실행 후 완료 기록의 총 경과 10분 1초·유효 녹음 10분 1초·처리 누락 0.0초·미분류 소음 1건과 상세 조회 확인. `git diff --check` 통과. 실기기 테스트 결과가 남아 15번은 [진행 중]으로 유지한다.
- 화면 꺼짐 재현: `adb shell am instrument -w -r -e screenOffTest true -e class 'app.yourdreamandroid.service.RecordingServiceTest#screenOffForTenMinutesThenNotificationStop' app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner`.
- 재검증: 공통 빌드 절차 후 `adb shell am instrument -w -r app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner`. 별도 클래스 `app.yourdreamandroid.service.RecordingServiceTest`의 `waitForExternalInterruption`을 `-e externalInterruption true`로 실행하고 `interruptedSessionId`가 출력되면 호스트에서 `am force-stop app.yourdreamandroid` 또는 `pm revoke app.yourdreamandroid android.permission.RECORD_AUDIO`를 실행한다. 앱을 다시 시작하고 `verifyExternalInterruption`에 `-e interruptedSessionId <출력 ID>`를 지정한다. 모의 통화는 `externalCallStopsRecording`에 `-e externalCall true`를 지정하고 `callReady=true` 출력 후 `adb emu gsm call 5551234`, `adb emu gsm accept 5551234`를 실행한 뒤 `adb emu gsm cancel 5551234`로 종료한다. 알림 권한 거부는 `pm revoke app.yourdreamandroid android.permission.POST_NOTIFICATIONS` 후 `appStopWithoutNotificationPermission`에 `-e notificationDenied true`를 지정한다. 테스트 종료 후 권한을 복원한다.

#### 사용자 실기기 테스트 절차

앱 APK는 [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk)에 있다. USB 디버깅으로 휴대폰을 연결했다면 프로젝트 폴더에서 아래처럼 설치한다. 기존 기록을 유지하며 업데이트한다.

~~~powershell
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb devices
& $adb -d install -r app/build/outputs/apk/debug/app-debug.apk
~~~

1. 마이크와 알림 권한을 허용한다. 휴대폰을 실제 취침 위치에 놓고 입력 반응 확인, 조용한 상태, 평소 팬·공조기 사용 상태, 최종 취침 상태를 측정한다. 해당 없는 단계는 건너뛰고 보정 기준을 저장한다.
2. 취침 전에 1~2분 시험 녹음한다. 직접 재현한 코골이 의심 소리와 기침·말소리·침구 소리를 서로 충분히 떨어뜨려 발생시키고 종류·횟수를 메모한다. 중지 후 코골이 의심 횟수와 미분류 소음 수를 비교한다. 놓친 소리 또는 잘못 분류된 소리가 있었다면 발생 시각과 상황을 기록한다.
3. 실제 야간 시험에서는 시작 시각과 배터리 잔량을 기록하고 녹음을 시작한다. 화면을 잠근 상태로 8시간 유지한 뒤 앱이나 알림에서 중지한다. 종료 시각·배터리 잔량, 세션 상태, 총 경과 시간, 유효 녹음 시간, 처리 중 누락 시간, 코골이 의심 횟수·누적 지속 시간·시간당 횟수·평균 반복 간격·미분류 소음 수를 기록한다. 실제 수면 중 관찰 가능한 코골이·다른 소리의 감지 여부와 오탐·누락도 메모한다.
4. 앱을 종료 후 다시 열어 녹음 기록에서 해당 세션의 상세 수치가 유지되는지 확인한다. 중지 후 마이크 사용 표시와 진행 중 알림이 사라지는지 확인한다. 삭제 확인은 시험용 기록에서만 수행한다.
5. 별도의 짧은 녹음에서 수신 통화를 받고, 또 다른 녹음에서 시스템 설정의 마이크 권한을 회수한다. 세션이 오류 또는 중단됨으로 표시되고 앱·마이크·알림이 자동 재시작되지 않아야 한다. 권한을 다시 허용하고 시작 버튼을 눌렀을 때 재녹음이 가능해야 한다. 알림 권한 거부 상태에서는 앱 안에서 중지할 수 있는지 확인한다.

사용자 결과 기록 항목

| 항목 | 결과 |
|---|---|
| 기기 / Android 버전 | |
| 보정 P90 / 진입·이탈 기준 | |
| 짧은 시험의 실제 소리 종류·횟수 / 감지·누락·오탐 | |
| 야간 시작·종료 시각 / 배터리 시작·종료 | |
| 총 경과·유효 녹음·처리 누락 시간 / 종료 상태 | |
| 코골이 의심 횟수·누적 시간·시간당 횟수·평균 반복 간격 | |
| 미분류 소음 수 / 관찰 가능한 실제 수면 이벤트 | |
| 재실행 후 기록 유지 / 알림·마이크 해제 / 통화·권한 회수 | |
| 기타 문제 및 발생 시각 | |

### UI-02 · 2026-12-26

- 사용자 실기기 확인(2026-12-25): 권한 적용·환경 설정·녹음 시작·저장 확인. 깨어 있던 20분 46초 기록에서 코골이 의심 2건·미분류 98건·처리 누락 0.0초. 의도적 코골이 소리 시험(17초)에서 의심 5건·미분류 1건·처리 누락 0.0초. 깨어 있던 기록의 2건은 오탐 의심으로 기록하며 수면 여부와 실제 소리 종류는 추가 검증이 필요하다. 8시간 실기기 검증은 대기 중.
- 변경: 마이크 권한 미허용 시 전용 화면, 허용 후 홈, 시작 버튼에서 별도 수면 녹음 화면으로 이동. 100ms dBFS 음량의 최근 12초 그래프·단조 시계 경과 시간·종료 버튼, 알림 권한 안내와 영상·게임 소리 오탐 안내 표시. 종료 결과에서 홈으로 돌아가며 1시간 미만의 유효 녹음은 시간당 횟수에 데이터 부족 표시.
- 검증: 단위 테스트 27개, 디버그 및 기기 테스트 APK 빌드, `git diff --check` 통과. Galaxy S24 API 34 기본 기기 테스트 14개와 알림 권한 거부 별도 테스트 1개 통과. 실제 앱에서 마이크 권한 거부 전용 화면·허용 후 홈·환경 설정·보정 저장·별도 녹음 화면·그래프 및 시간 갱신·알림 안내·뒤로 가기 후 녹음 유지·복귀·종료·홈 복귀 확인. 30초 결과에서 누락 0.0초, 시간당 횟수 데이터 부족 표시 확인. 에뮬레이터 종료.

### UI-03 · 2026-12-26

- 최종 취침 환경 측정 중 같은 위치에서 외부 소음계로 확인한 대표 음압(dB SPL)을 선택적으로 입력하고 최종 단계 중앙값 dBFS와 함께 DataStore에 저장한다. 추정값 = 기준 음압 + 현재 dBFS − 기준 dBFS. 녹음 화면은 큰 dBFS 옆에 작은 괄호로 추정 dB SPL을 표시하며 기준이 없으면 음압 보정 필요, 무음·포화 입력은 음압 추정 불가로 표시한다. 기존 감지 기준은 유지한다.
- 검증: 단위 테스트 30개, 디버그·기기 테스트 APK 빌드, Galaxy S24 API 34 관련 기기 테스트 5개 통과. 미보정·보정·무음 표시와 DataStore 저장·미보정 재저장 확인. 실제 앱에서 에뮬레이터 시험용 기준값 35 dB SPL 입력 후 −76.5 dBFS (약 35.0 dB SPL) 표시 확인. 실제 스마트폰 음압 정확도는 외부 소음계 기준으로 확인해야 한다.
- 오류 및 해결: 서비스 종료 검증에서 전체 서비스 조회가 다른 앱의 이전 ANR 기록을 포함해 오판했다. 해당 녹음 서비스만 조회해 종료까지 확인하도록 수정 후 관련 테스트 5개 재실행 통과. 재검증은 공통 빌드 절차 이후 `adb shell am instrument -w -r -e class 'app.yourdreamandroid.ui.environment.EnvironmentScreenTest,app.yourdreamandroid.ui.session.RecordingSplScreenTest,app.yourdreamandroid.service.RecordingServiceTest#appStopReleasesMicrophone' app.yourdreamandroid.test/androidx.test.runner.AndroidJUnitRunner`. 에뮬레이터 종료.

### UI-04 · 2026-12-26

- 변경: 홈의 수면 녹음 시작 버튼은 녹음 준비 화면으로 이동한다. 준비 화면의 녹음 시작 버튼에서 마이크 권한과 보정값을 확인한 뒤 서비스를 시작한다. 시작 전에는 타이머가 00:00:00이며 뒤로 가기 또는 홈 버튼으로 돌아갈 수 있다. 이전 세션 종료 후 다시 진입해도 준비 화면을 표시한다.
- 검증: 공통 Gradle 명령으로 단위 테스트 30개 및 디버그·기기 테스트 APK 빌드 통과. 뒤로 가기 및 재진입 경로 정적 확인. 사용자 요청으로 에뮬레이터 미실행. 실기기에서 준비 화면 진입 후 마이크 미사용, 버튼 클릭 후 녹음 시작 및 종료 확인 필요.
- 오류 및 해결: 기본 샌드박스에서 `C:\.gradle` 잠금 경로 생성 실패. 사용자 Gradle 캐시를 지정하고 승인된 실행으로 재검증 통과.

### REVIEW-02 · 2026-12-26

- 보정: 기존 `mapNotNull`이 누락 경로를 제외해 일부 프레임의 경로가 확인되지 않아도 측정이 유효할 수 있었다. 모든 측정 단계에서 null·빈 문자열·공백 경로가 포함되면 `InputUnknown`으로 판정하고 재측정을 안내한다. 알려진 경로가 두 종류 이상이면 기존 `InputChanged` 우선 판정을 유지한다.
- 서비스 정적 검토: 정상 중지는 채널을 닫고 후보 분석을 마친 후 캡처를 취소·대기하고 DB를 확정한다. 입력 오류 및 DB 확정 실패에도 마이크 해제와 세션 복구 경로가 마련돼 있다. 기존 테스트는 중복 중지, 입력 경로 변경, 저장 실패, 통화, 권한 및 장시간 입력을 다룬다. 추가 검토 후보는 `RecordingService.stop()`의 `startService()` 호출 예외 처리와 `ClassifiedNoiseStream`에서 분류 실행 중 `LinkageError` 대응이다. 일시정지 상태 및 DB 조회 API는 기존 테스트에서 사용함을 확인했다. 서비스 수정은 이번 검토 범위에 포함하지 않았다.
- 검증: 부분 경로 누락 사례를 포함한 단위 테스트 31개 및 디버그 빌드 통과. `git diff --check` 통과. 기기 테스트 미실행. 실기기에서는 환경 측정과 녹음 시작·중지 경로 확인 필요.
- 오류 및 해결: 기본 실행에서 사용자 Gradle 캐시 잠금 파일 접근 거부. 승인된 실행으로 동일 명령 재검증 통과. `gradlew.bat :app:testDebugUnitTest :app:assembleDebug --offline --no-daemon`에 공통 JDK 설정을 적용했다.

### UI-05 · 2026-12-26

- 변경: 밤하늘 색상·글꼴·카드·버튼의 시각 계층을 통일했다. 홈에 달빛 일러스트, 권한·측정·녹음·기록 화면에 용도별 벡터 아이콘을 적용했다. Android Vector Drawable 12개를 추가했다. 녹음 제어 패널을 그래프 위로 이동하고 종료 버튼을 구분했다. 기록 상태 및 주요 통계는 색상과 글자 크기로 강조했다.
- UX: 페이지 및 기록 상세 진입에 220ms 페이드·이동 효과, 환경 측정 단계와 진행률 보간, 녹음 음량에 반응하는 신호 표시 및 그래프 강조를 추가했다. 기존 시작·중지·취소·저장·삭제 동작을 연결했고 아이콘 단독 조작의 접근성 설명을 유지했다.
- 검증: 단위 테스트 31개, 디버그 및 기기 테스트 APK 빌드, `git diff --check` 통과. 색상 대비 계산 결과 주 버튼 10.13:1, 종료 버튼 8.00:1, 카드 본문 13.70:1, 보조 텍스트 9.19:1. 승인된 범위에 따라 UI 코드 검토까지 완료했고 실제 화면 렌더링과 동작의 기기 확인은 미실행.

### REFACTOR-01~04 · 2026-12-26

- REFACTOR-01: PCM 표본율·프레임 주기·dBFS 범위·정규화 기준, 보정 임계값과 모델 라벨을 상수로 정리했다. 후보 진입, 유효 분석 창 점수, 구간 합집합 및 반복 간격 계산을 분리하고 프리롤·누락·종료·보정 등의 의도에 주석을 추가했다.
- REFACTOR-02: 기존 UI-05 디자인과 액션 연결을 유지하면서 환경 설정의 측정·입력 확인·결과, 녹음 제어·그래프, 기록 목록·상세·삭제 확인, 권한 안내를 개별 Composable로 분리했다. 시간 표시 형식을 재사용하고 테마 타이포그래피 이름을 명확하게 했다.
- REFACTOR-03: MainActivity에서 화면 경로와 권한 관리 책임을 분리했다. 권한 상태는 StateFlow로 관리하며 환경 ViewModel의 수집·판정·보정값 생성을 분리하고 기록 조회의 공통 로딩 상태 변환을 재사용한다.
- REFACTOR-04: 서비스에서 캡처·분석 및 저장·최종 저장 및 종료 책임을 함수로 분리했다. 처리 작업의 할당 전 완료 가능성을 정리하고 중지 명령 전달 실패 시 서비스 종료를 시도한다. 네이티브 추론 연결 오류는 해당 후보를 미분류로 처리한다. Room Entity·DAO·Database·Repository를 파일별로 분리했고 기존 DB 이름·버전·상태 문자열·조회 API는 보존했다.
- 검증: 기존 31개와 네이티브 추론 오류 및 환경 측정 경로 판정 회귀 테스트 2개를 포함한 단위 테스트 33개 통과. 디버그 앱 및 기기 테스트 APK 빌드와 `git diff --check` 통과. 생성된 Room SQL에서 기존 테이블 열, 외래 키 및 상태 조건을 확인했다. 기기 검증은 미실행이며 실제 화면 이동, 권한, 녹음 시작·종료 및 저장 경로에 대한 실기기 확인이 남아 있다.
- 오류 및 해결: 화면 분리 중 PowerShell 예약 변수명 충돌로 홈 파일이 임시로 잘못 작성됐다. 작업 전 확인한 홈 코드로 복원하고 권한 화면을 분리한 뒤 전체 빌드·단위 테스트로 재검증했다. 재검증은 기존 공통 Gradle 빌드 명령을 사용했다.

### FIX-01 · 2026-12-26

- 확인: `PermissionScreen.kt`의 `app.yourdreamandroid.R` 및 `DrawableRes` import, `painterResource(R.drawable.ic_shield)` 호출, `drawable/ic_shield.xml`이 정상적으로 연결돼 있다. 생성된 R 심볼 및 컴파일 R.jar에서 `ic_shield`와 `ic_bell`을 확인했다.
- 검증: 디버그 빌드 성공. `:app:generateDebugRFile --rerun :app:processDebugResources --rerun :app:compileDebugKotlin --rerun :app:assembleDebug --offline --no-daemon`에 공통 JDK 설정을 적용해 리소스 재생성·Kotlin 재컴파일·APK 재빌드 모두 통과했다. 오류가 재현되지 않아 소스 수정은 하지 않았다. 사용자 측 오류 메시지 확인 대기. 기기 실행 미검증.

### FIX-02 · 2026-12-26

- 변경: 최초 실행 권한 화면에 마이크(필수)와 알림(선택)을 구분해 표시한다. 권한 요청 버튼으로 Android 13 이상에서 요청 가능한 두 권한을 함께 요청하며, 마이크 허용 여부로 홈 진입을 결정한다. 알림 거부 시 녹음 화면에서 다시 요청할 수 있다.
- 검증: 단위 테스트 33개 및 디버그 빌드 통과, `git diff --check` 통과. 연결된 기기가 없어 최초 실행 권한 팝업과 홈 전환은 실기기 확인 필요.
- 오류 및 해결: 기본 Gradle 실행의 `C:\.gradle` 잠금 경로 생성 실패. 사용자 Gradle 캐시 및 공통 JDK 설정을 적용해 `:app:testDebugUnitTest :app:assembleDebug --offline --no-daemon` 재실행 성공.

### FIX-03 · 2026-12-26

- 변경: 환경 설정 미완료 상태에서도 수면 녹음 시작 버튼을 누르면 안내 대화상자를 표시한다. 환경 설정, 기록 목록·상세 및 녹음 준비·완료·오류 화면의 뒤로 가기 버튼을 제목 왼쪽으로 옮겼다. 저장·삭제 중 이탈 제한과 녹음 중 제어는 유지한다.
- 검증: 단위 테스트 33개, 디버그 빌드, `git diff --check` 통과. 화면 이동 경로 정적 확인. 사용자 요청에 따라 에뮬레이터 실행 생략.

### DOC-01 · 2026-12-26

- 변경: 최초 실행 권한, 환경 설정 안내 및 녹음 시작 순서, 뒤로 가기, 리팩터링 및 최신 검증 현황을 README에 반영했다. 앱 소스와 프로젝트 문서를 커밋 대상으로 정리했다. 로컬 Android Studio 설정 파일은 제외했다.
