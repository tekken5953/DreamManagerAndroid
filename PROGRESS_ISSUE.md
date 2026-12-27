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
& $adb shell am instrument -w -r -e class app.sleepmanager.audio.YamnetAudioClassifierTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner
~~~

## 11 — 코골이 분류 성능 검증

2026-12-24: 사용자 승인으로 비용 절감형 파일 단위 예비 평가로 변경. 기존 YAMNet과 Freesound 공개 CC 음원 23개 사용(코골이 8개, 비대상 15개). 16kHz 모노 PCM16 변환, 음량 정규화 없음. 고정 P90 −40 dBFS(진입 −34), 코골이 점수 0.5 기준으로 에뮬레이터의 실제 후보 추출·추론 경로 검증.

- 결과: 코골이 8/8개, 비대상 0/15개 감지. 파일 단위 정밀도 100%, 재현율 100%, 비대상 61분 35.9초에서 오탐 0건(0건/시간). 승인된 예비 기준 통과. 코골이 의심 점수 0.5 이상을 분류에 적용하고 낮은 점수·오류는 미분류 유지.
- 한계: 공개 파일의 설명 라벨로 검증했으며 이벤트별 정답 시각·실제 취침 환경 성능은 15번에서 사용자 검증. 코골이 음원 25분 5.2초 중 의심 후보 88건은 모델 출력값이다.
- 검증: 단위 테스트 21개, 디버그·기기 테스트 APK 빌드, 에뮬레이터 회귀 및 평가 테스트 3개, `git diff --check` 통과. 평가 음원·점수 파일은 PC의 `app/build/yd11-audio/`와 에뮬레이터의 평가 폴더에 저장. 유료 서비스 사용 없음.

자료: Freesound 음원 ID 기준(모두 CC0, 761638만 CC BY 4.0). 코골이 739758, 851240, 414556, 768329, 490902, 458548, 512982, [761638 — Breathing and Snoring, naturenotesuk](https://freesound.org/people/naturenotesuk/sounds/761638/) (공개 재생용 음원을 16kHz 모노로 변환). 비대상 195969, 328175, 384401, 457043, 513954, 553844, 561013, 579571, 584879, 592791, 698061, 806703, 843484, 876328, [408806 — 빗소리 앞부분 22분](https://freesound.org/people/arczi19/sounds/408806/). [DreamCatcher](https://huggingface.co/datasets/THU-PI-Sensing/DreamCatcher)는 로그인·접근 약관이 필요한 보조 후보로 보류.

재현: 공개 음원을 변환한 `.pcm` 파일을 에뮬레이터 `/sdcard/Android/data/app.sleepmanager/files/yd11/`에 넣고, 10번 공통 빌드 후 다음 명령 실행. 결과는 같은 기기 폴더의 `scores.tsv`에 저장한다.

~~~powershell
& $adb shell am instrument -w -r -e yd11Evaluation true -e class app.sleepmanager.audio.SnoringEvaluationTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner
~~~

15번 8시간 야간 테스트는 사용자 직접 수행으로 변경했다. Codex는 절차를 제공하고 보고된 결과를 기록한다.

### UI · 2026-12-24
밤하늘 테마와 Pretendard 적용. 디버그 빌드 및 Galaxy S24 API 34 에뮬레이터 실행 성공. UI 테스트는 사용자 직접 수행.

### 12 · 2026-12-24
저장한 환경 기준으로 마이크 포그라운드 서비스에서 PCM 입력과 YAMNet 추론을 실행한다. 32프레임 큐에서 넘친 구간은 다음 후보와 분리하고, 중지 시 마지막 후보까지 처리한다.

- 단위 테스트 22개와 디버그 빌드 통과. Galaxy S24 API 34 에뮬레이터에서 기기 테스트 3개 통과.
- 화면 꺼짐 10분 동안 매분 PCM 입력과 추론 횟수 증가, 처리 큐 누락 0개. 연속 추론을 검증하기 위해 테스트 전용 보정 기준을 사용했다. 앱 중지·알림 중지·입력 기기 불일치 후 서비스 및 알림 종료와 마이크 재사용 확인.
- 재검증은 앱·테스트 APK 설치 후 `adb shell am instrument -w -e screenOffTest true -e class app.sleepmanager.service.RecordingServiceTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner` 실행.

### 13 · 2026-12-24
Room 2.8.4와 KSP 2.3.4 사용. 세션·감지·누락 메타데이터 저장, 주기적 체크포인트, 프로세스 재시작 복구, 세션 삭제 및 DB 백업 제외 구현. 단위 테스트 22개와 디버그·기기 테스트 APK 빌드 통과. Galaxy S24 API 34 기기 테스트 3개 통과. DB 재개방·중복 저장 방지·연쇄 삭제·프로세스 ID 변경에 따른 중단 복구 및 실제 녹음 종료 시 유효 시간·완료 상태 저장, 입력 기기 불일치 후 마이크 해제를 확인했다. 테스트 후 에뮬레이터 종료.

### 14 · 2026-12-24

종료 결과와 기록 목록·상세 화면에 유효 녹음 시간, 코골이 의심 횟수, 구간 합집합 누적 시간, 시간당 횟수, 누락 구간을 제외한 평균 반복 간격 및 유효 간격 표본 수 표시. Room 상세 조회에 세션·이벤트·누락을 연결했다.

- 검증: 단위 테스트 25개, 디버그·기기 테스트 APK 빌드, Galaxy S24 API 34 기기 테스트 3개 통과. 실제 앱 재실행 후 기존 중단 세션 목록·상세와 0초·계산 불가 표시 확인. `git diff --check` 통과. 에뮬레이터 종료.
- 오류 및 해결: 샌드박스 사용자 Gradle 캐시 잠금 파일 접근 거부는 도구 승인 후 기존 캐시 사용으로 해결. 기존 서비스 테스트의 SessionScreen 호출부에 추가 인자가 없어 기기 테스트 APK 컴파일 실패했으며 호출부 수정 후 재빌드 통과.
- 재검증: 공통 빌드 절차 후 `adb shell am instrument -w -r -e class 'app.sleepmanager.data.RecordingRepositoryTest,app.sleepmanager.ui.session.RecordingHistoryScreenTest,app.sleepmanager.service.RecordingServiceTest#appStopReleasesMicrophone' app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner` 실행. 실제 휴대폰 및 8시간 수면 검증은 15번에서 수행.

### 15 · 2026-12-24

마이크 읽기 지연이 3초를 넘거나 Android의 동시 캡처 정책으로 입력이 차단되거나 통화 모드에 진입하면 녹음을 오류로 종료한다. 최종 DB 저장 실패 시 같은 프로세스에서도 활성 세션 보호를 해제하고 저장된 체크포인트를 중단 기록으로 복구한다. 상세 화면에 총 경과 시간·처리 누락·미분류 소음 수와 삭제 확인 기능을 제공한다. [AudioRecordingConfiguration](https://developer.android.com/reference/android/media/AudioRecordingConfiguration#isClientSilenced()) · [Android 오디오 입력 공유](https://developer.android.com/media/platform/sharing-audio-input)

- 검증: 단위 테스트 25개와 앱·기기 테스트 APK 빌드 통과. Galaxy S24 API 34 기본 기기 테스트 14개 통과. 별도 시나리오로 `am force-stop`, `pm revoke RECORD_AUDIO` 이후 체크포인트 복구·서비스 미재시작, 모의 통화 중 오류 종료, 알림 권한 거부 상태 앱 내 중지 검증 통과. SQLite 용량 제한 오류 및 최종 저장 오류 주입, 기존 기록 보존·자원 해제·삭제 확인도 통과했다.
- 오류 및 해결: SQLite 용량 제한 테스트는 WAL 연결마다 제한이 다르게 적용되어 격리 테스트 DB를 TRUNCATE 방식으로 구성했다. SQLite 용량 초과 시 자동 롤백 후 Room 종료 단계에서 롤백 오류가 전달되는 경우도 확인했다. 실제 저장 실패, 이벤트 미저장, 이전 체크포인트 보존을 모두 단언해 재시험 통과.
- 화면 꺼짐 10분 재검증 통과(604.631초). 매분 PCM 입력 540프레임 이상, YAMNet 추론 횟수 증가, 처리 누락 0개, 알림 중지 및 마이크 해제 확인. 실제 앱 재실행 후 완료 기록의 총 경과 10분 1초·유효 녹음 10분 1초·처리 누락 0.0초·미분류 소음 1건과 상세 조회 확인. `git diff --check` 통과. 실기기 테스트 결과가 남아 15번은 [진행 중]으로 유지한다.
- 화면 꺼짐 재현: `adb shell am instrument -w -r -e screenOffTest true -e class 'app.sleepmanager.service.RecordingServiceTest#screenOffForTenMinutesThenNotificationStop' app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner`.
- 재검증: 공통 빌드 절차 후 `adb shell am instrument -w -r app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner`. 별도 클래스 `app.sleepmanager.service.RecordingServiceTest`의 `waitForExternalInterruption`을 `-e externalInterruption true`로 실행하고 `interruptedSessionId`가 출력되면 호스트에서 `am force-stop app.sleepmanager` 또는 `pm revoke app.sleepmanager android.permission.RECORD_AUDIO`를 실행한다. 앱을 다시 시작하고 `verifyExternalInterruption`에 `-e interruptedSessionId <출력 ID>`를 지정한다. 모의 통화는 `externalCallStopsRecording`에 `-e externalCall true`를 지정하고 `callReady=true` 출력 후 `adb emu gsm call 5551234`, `adb emu gsm accept 5551234`를 실행한 뒤 `adb emu gsm cancel 5551234`로 종료한다. 알림 권한 거부는 `pm revoke app.sleepmanager android.permission.POST_NOTIFICATIONS` 후 `appStopWithoutNotificationPermission`에 `-e notificationDenied true`를 지정한다. 테스트 종료 후 권한을 복원한다.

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
- 오류 및 해결: 서비스 종료 검증에서 전체 서비스 조회가 다른 앱의 이전 ANR 기록을 포함해 오판했다. 해당 녹음 서비스만 조회해 종료까지 확인하도록 수정 후 관련 테스트 5개 재실행 통과. 재검증은 공통 빌드 절차 이후 `adb shell am instrument -w -r -e class 'app.sleepmanager.ui.environment.EnvironmentScreenTest,app.sleepmanager.ui.session.RecordingLevelScreenTest,app.sleepmanager.service.RecordingServiceTest#appStopReleasesMicrophone' app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner`. 에뮬레이터 종료.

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

- 확인: `PermissionScreen.kt`의 `app.sleepmanager.R` 및 `DrawableRes` import, `painterResource(R.drawable.ic_shield)` 호출, `drawable/ic_shield.xml`이 정상적으로 연결돼 있다. 생성된 R 심볼 및 컴파일 R.jar에서 `ic_shield`와 `ic_bell`을 확인했다.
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

### DOC-02 · 2026-12-26

- 변경: Commercialize.md에 현재 개발 현황, 상용화 기능 및 우선순위, 차별화 기능, 수익화 모델 초안, 단계별 로드맵과 품질 기준을 정리했다.
- 검증: 문서의 제목 및 표 구성 확인. Markdown 문서 변경으로 빌드와 테스트는 생략했다.

### CI-01 · 2026-12-26

- 변경: `.github/workflows/android-ci.yml`에 main push·pull request 및 수동 실행, JDK 25·SDK 37 설치, Gradle 캐시, 단위 테스트·디버그 및 기기 테스트 APK 빌드, API 34 에뮬레이터 `connectedDebugAndroidTest`, 테스트 보고서 7일 보관을 구성했다. 동일 변경의 CI 통과 시 로컬 중복 검증을 생략하도록 AGENTS.md와 README.md를 갱신했다.
- 검증: 공통 Gradle 빌드 명령 성공(단위 테스트 UP-TO-DATE, 기존 XML 결과 33개 실패 0개, 디버그·기기 테스트 APK 빌드 성공). 워크플로의 입력 및 실행 명령 검토와 `git diff --check`를 통과했다.
- 오류·해결: 기본 실행에서 사용자 Gradle 캐시 잠금 파일 접근 거부. 도구 승인 후 동일 명령으로 재검증 성공.
- 남은 검증: 연결 기기가 없어 UI 테스트 실행은 미검증. 원격 반영과 최초 GitHub Actions 실행은 별도 승인 후 무료 할당량을 확인하고 수행한다. `Android CI`의 모든 단계 및 테스트 보고서 확인 후 완료 처리한다.
- 원격 반영 준비: CI 관련 파일 3개를 로컬 커밋 `48366c5`로 정리했다. 저장소가 비공개임을 확인했으나 기존 인증의 GitHub 결제 사용량 조회가 HTTP 404로 거부되었다. 무료 잔여량 또는 추가 과금 차단 여부 확인 대기 중이며 푸시와 최초 실행은 미실행이다.
- 원격 검증: 사용자 화면에서 GitHub Free 월 2,000분, 이번 달 사용 기록 없음, Actions 예산 $0 및 추가 사용 차단 확인 후 main에 푸시했다. 최초 두 실행에서 SDK 명령 경로 및 패키지 ID 오류 발생. 로컬 SDK의 정확한 패키지 ID `platforms;android-37.0`을 확인하고 setup-android v4의 CLI 22.0으로 해결했다.
- 에뮬레이터 검증: 실행 51864785758에서 단위 테스트·APK 빌드 통과, 에뮬레이터 사용자 데이터 공간 부족으로 부팅 실패(가용 5,148MB, 필요 7,372MB). `disk-size: 2048M` 적용 후 실행 51866724640에서 부팅 성공, 기기 테스트에서 조건부 건너뜀 6개와 실패 1개를 확인했다. 기록 상세의 뒤로 가기가 아이콘으로 변경된 UI와 기존 텍스트 선택자가 불일치해 접근성 설명으로 선택하고 상단 스크롤을 명시했다.
- 재발: 실행 51867917767에서도 2GB 파티션 설정을 추가했지만 가용 5,146MB에서 7,372MB를 요구해 부팅 실패했다. 불필요한 무료 실행 시간 소모를 막기 위해 해당 실행을 취소했다. CI 임시 서버의 미사용 .NET·Haskell 도구 공간을 확보하고 AVD 설정의 기존 파티션 항목을 제거한 뒤 2GB를 단일 값 및 실행 옵션으로 지정했다.
- 최종 검증: 커밋 `a8c464e`의 [Android CI 실행 51869370090](https://github.com/tekken5953/YourDreamAndroid/actions/runs/51869370090) 성공. 에뮬레이터 시작 직전 가용 공간 12GB와 2GB 파티션 확인, 부팅 약 51초. 테스트 보고서 XML에서 단위 테스트 33개 성공, 기기 테스트 21개 중 15개 성공·6개 조건부 건너뜀·실패 0개 및 기록 상세 테스트 포함 확인. 디버그·기기 테스트 APK 빌드와 보고서 업로드 성공. 조건부 테스트와 실기기 장시간 녹음은 기존 절차로 수행한다.

### GIT-01 · 2026-12-26

- 변경: AGENTS.md에 develop 기반 개발·푸시, main 대상 PR 생성·CI 확인·성공 후 병합 절차와 사용자 요청 문구를 기록했다.
- 확인: 현재 워크플로의 main push 및 main 대상 pull_request 트리거와 일치한다. 문서 수정으로 빌드·테스트를 생략했고 브랜치 생성 및 원격 작업은 최초 해당 요청 시 진행한다.

### GIT-02 · 2026-12-26

- 변경: AGENTS.md의 Build Rules 및 작업 종료 조건에 UI·로직·주요 기능 변경별 최소 로컬 검증, 선별 단위 테스트 실행 예시, main 대상 PR의 전체 CI 검증 및 결과 기록 기준을 명시했다. 실제 기기·장시간 검증 절차는 유지한다.
- 확인: 기존 브랜치 운영과 CI 트리거 및 검증 범위에 일치한다. 문서 수정으로 빌드와 테스트를 생략했다.

### GIT-03 · 2026-12-26

- 변경: 작업 종료 시 전체 CI 검증이 필요하다고 판단하면 완료 보고에 이유와 함께 develop 푸시 및 main 대상 PR·병합을 추천하도록 AGENTS.md에 명시했다.
- 확인: 사용자 승인 후 PR 생성 및 CI 통과 후 병합하는 기존 절차와 일치한다. 문서 수정으로 빌드와 테스트를 생략했다.

### SELF-01~08 · 2026-12-27

- 사용자 자체 테스트 후속 항목을 요청 순서대로 등록했다. 기존 15번 실기기 야간 검증과 FIX-01 오류 확인은 별개로 계속 대기한다. 각 항목은 개별 승인 후 진행한다.
- SELF-01 — 현재 조용한 환경 측정 화면에 입력 확인과 측정 시작 버튼이 함께 표시된다. 입력 확인을 별도 준비 단계로 배치하고 3초 손뼉 확인 이후 10초 환경 측정으로 안내하는 흐름을 우선 검토한다. 입력 확인을 건너뛸 수 있는 경로와 측정 취소·재측정도 확인한다.
- SELF-02 — 현재 InputChecked 상태에는 최대 음량 값만 표시한다. 측정 완료, 입력 감지 성공 또는 입력 없음·오류를 구별하는 상태와 문구 및 다음 단계 버튼을 검토한다. 기존 입력 판정의 근거를 확인하고 성공·실패·취소·재시도와 환경 측정 데이터 분리를 선별 테스트한다.
- SELF-03 — Saved 상태에서 상단 뒤로 가기 버튼을 숨기고 저장 완료 버튼을 누르면 홈으로 이동하도록 연결한다. 저장 중 중복 동작 방지 및 실패 시 재시도 경로를 확인한다.
- SELF-04 — 수면 소음 감지 목적에 맞는 앱 이름과 달·수면·소리 계열 아이콘 후보를 제시하고 사용자 선택 후 런처 리소스와 표시 이름을 적용한다. 관련 리소스와 디버그 빌드 및 런처 표시를 검증한다.
- SELF-05 — dB SPL 음압 추정 기능을 제거한다. 환경 화면 및 녹음 화면, 도메인 SplReference, DataStore, 관련 테스트·문자열·README·개발 지침을 점검한다. 기존 저장 보정값은 계속 읽을 수 있도록 설계하고 dBFS 계산·임계값·감지 통계의 회귀를 검증한다. 부가 정보 영역에는 dBFS가 마이크 디지털 입력의 상대 크기이며 0에 가까울수록 강하다는 설명을 간결하게 표시한다. 선별 단위 테스트 및 디버그 빌드를 진행한다.
- SELF-06 — 홈의 앱 정보 기능에서 모델·글꼴 등 사용 자료의 이름, 제작자, 원본 링크, 라이선스 및 필요한 고지문을 확인할 수 있는 방식과 README 병행 게시를 제안한다. 현재 YAMNet Apache 2.0 및 Pretendard OFL 라이선스 파일이 포함되어 있으므로 기존 자료와 평가 음원의 이용 조건을 점검한다. 필요 시 별도 승인 후 UI를 구현한다.
- SELF-07 — 현재 그래프는 100ms 단위 dBFS의 최근 12초(최대 120개)를 표시하며 화면 상태는 생명주기 기반으로 수집한다. 그래프 자체의 기록 크기는 일정하나 UI 갱신·경로 생성·애니메이션·목록 복사로 CPU/GPU 사용량과 배터리 영향이 발생할 수 있다. 화면 켜짐·꺼짐과 그래프 활성 여부에 따른 CPU·메모리·배터리·누락 구간을 비교하는 검증 계획을 수립한다. 11번 공개 음원 예비 평가는 코골이 8/8개, 비대상 0/15개였으나 2026-12-25 사용자 실기기 시험에서는 깨어 있던 20분 46초 중 코골이 의심 2건이 기록됐다. 오탐 의심 사례이며 실제 소리 확인이 필요하다. 팬·침구·기침·말소리·영상 소리 등을 고려해 후보 추출과 분류 점수 0.5의 영향 및 누락·오탐 개선 검증 방법을 정리한다.
- SELF-08 — 현재 정책은 PCM 처리 후 폐기이므로 재생 기능은 저장 정책 변경을 포함한다. 전체 야간 녹음보다 감지 이벤트 주변의 짧은 클립을 우선 후보로 검토한다. 코골이 의심 및 미분류 클립 저장 선택, 사전 안내, 내부 저장·백업 제외, 용량 상한·자동 삭제·세션 삭제 연계, 기록 상세 재생, 프로세스 중단 및 저장 실패 처리를 기획한다. PCM 저장 여부와 기간·형식·길이·대상은 사용자 승인 이후 결정하며, 장시간 처리 안정성과 재생·삭제 검증을 계획한다.
- 검증: 진행표에 8개 항목 및 완료 기준을 기록하고 관련 구현과 기존 검증 결과를 대조한다. 계획 문서 갱신으로 빌드·테스트는 생략한다.

### SELF-08 소음 다시 듣기 기획 체크리스트

2026-12-27 사용자와 논의한 기획 기준. 세션당 최대 50개를 저장하기로 합의했다. 아래 세부 목표와 유형별 배분은 SELF-08 착수 시 검토·확정하며 구현은 해당 범위 승인 후 진행한다.

#### 감지 횟수별 저장 목표

| 코골이 의심 감지 횟수 | 클립 저장 목표 |
|---|---:|
| 0회 | 0개 |
| 1~20회 | 전체 |
| 21~50회 | 25~30개 |
| 51~100회 | 30~35개 |
| 101~300회 | 35~40개 |
| 301회 이상 | 40~50개 |

실제 저장 개수는 감지된 저장 대상 이벤트 수와 세션당 50개를 초과하지 않는다. 예를 들어 15회 감지 시 최대 15개, 500회 감지 시 목표 40~50개, 900회 감지 시에도 최대 50개를 보관한다. 감지 이벤트 메타데이터와 통계는 전체를 기록한다. 세부 구간 내 목표 산식과 예외 기준, 미분류 소음 포함 시 한도 배분을 SELF-08에서 확정한다.

#### 저장 가치 판단 및 유형별 배분 초안

| 유형 | 목표 개수 | 판단 기준 |
|---|---:|---|
| 대표 코골이 | 15 | 높은 YAMNet 코골이 분류 점수 |
| 큰 소음 | 10 | 높은 최대 dBFS |
| 긴 소음 | 5 | 긴 이벤트 지속 시간 |
| 불확실한 소음 | 10 | 코골이 분류 임계값에 가까운 점수 |
| 시간대별 대표 소음 | 10 | 시간대 분포와 대표성 |
| 합계 | 50 | 세션당 전체 상한 |

- [ ] 이벤트 분류 점수, 최대 dBFS, 지속 시간, 발생 시각 등 기존 메타데이터를 우선 사용하고 유형별 정렬·동점 처리·다양성 판단·중복 방지 기준을 설계한다.
- [ ] 저장 목표가 50개 미만인 세션은 유형별 목표를 조정하고 빈 할당량은 다른 유형에 유연하게 배분한다. 여러 유형에 해당하는 이벤트의 파일은 한 번만 보관한다.
- [ ] 낮은 분류 점수의 코골이 의심 및 미분류 소음 중 검토할 가치가 있는 이벤트의 포함 여부와 구분 표시를 정한다.

#### 실시간 선별·저장·교체

- [ ] 전체 야간 녹음 파일을 보관하는 방식 대신 감지 시 실시간으로 해당 구간을 추출하는 흐름을 설계한다. 기존 약 1초 순환 버퍼와 소음 후보 추출·중복 제거 로직의 재사용 가능성을 확인한다.
- [ ] 감지 직전부터 종료 주변까지 5~10초 클립으로 확보하는 방안을 검토한다. 짧은 이벤트, 겹치는 후보, 긴 이벤트의 클립 길이 제한과 앞뒤 구간 확보 기준을 정한다.
- [ ] 코골이 의심 발생 횟수에 따라 저장 목표를 증가시키고 한도에 도달하면 대표성이 낮은 기존 클립을 교체하는 기준을 설계한다. 이전에 폐기한 PCM은 복구할 수 없으므로 온라인 선별과 증가하는 목표의 관계를 고려한다.
- [ ] 저장 판정 이후에만 압축하고 클립의 캡처·추론과 압축·파일 쓰기 작업을 분리한다. 제한된 대기열 및 버퍼, 과부하 시 클립 처리 방침과 누락 기록을 정한다.
- [ ] 파일 및 이벤트 메타데이터의 연결, 교체 시 파일·DB 일관성, 저장 공간 부족·압축 실패·프로세스 종료 시 복구 기준을 정한다.

#### 리소스 예상 및 검증

16kHz 모노, 최대 10초 클립 50개를 모두 보관할 경우의 음원 데이터 예상량이다. 실제 파일은 컨테이너 및 메타데이터 크기에 따라 달라진다.

| 저장 형식 | 클립 1개 | 세션 50개 | 30일간 매일 최대 저장 |
|---|---:|---:|---:|
| PCM 16비트 | 320KB | 16MB | 480MB |
| AAC 32kbps | 약 40KB | 약 2MB | 약 60MB |
| AAC 64kbps | 약 80KB | 약 4MB | 약 120MB |

- [ ] AAC 32kbps를 우선 검토하고 지원 기기, 코골이·주변 소음 재생 품질, 압축 시간 및 파일 크기를 확인한다.
- [ ] PCM 10초 버퍼당 320KB, 버퍼 2개 기준 640KB를 참고하되 인코더·대기열·기존 추론 메모리까지 포함한 최대 메모리 사용량을 산정한다.
- [ ] 클립 15·500·900회 감지 상황에서 저장 개수, 중복, 교체 횟수와 실제 압축 및 파일 쓰기 횟수를 확인한다. 보관 상한 50개와 최종 파일 크기만으로 총 압축 부하나 저장 쓰기량을 판단하지 않는다.
- [ ] 실기기 장시간 녹음에서 기능 사용 전후 CPU·메모리·배터리·발열·추론 지연·대기열·처리 누락 구간 및 유효 녹음 시간을 비교하고 허용 기준을 정한다.

#### 재생 UI 및 개인정보

- [ ] 기록 상세에 전체 코골이 의심 횟수와 다시 듣기 가능 클립 개수를 함께 표시하고 유형·발생 시각·음량·지속 시간별로 확인할 수 있는 재생 UX를 기획한다.
- [ ] 음원 저장 활성화 여부, 녹음 목적 안내, 기기 내부 저장·백업 제외, 보관 기간·용량 상한·자동 삭제, 세션 및 개별 클립 삭제와 저장 실패 시 표시를 확정한다.
- [ ] 기존 PCM 폐기 정책을 변경하는 범위와 관련 개발 지침·문서 갱신 사항을 정리하고 구현 승인 범위 및 선별 알고리즘·저장·재생·삭제·장시간 검증 완료 기준을 확정한다.

문서 보완만 진행했으며 구현 및 실기기 성능 측정은 대기한다.

### SELF-01 · 2026-12-27

- 변경: 환경 설정 진입 및 초기화 시 준비 단계에서 3초 입력 확인 시작과 입력 확인 건너뛰기만 표시한다. 10초 측정 화면은 입력 확인 성공 또는 건너뛰기 후 표시하며 별도 시작 버튼을 눌러 수집한다. 입력 확인 취소·실패 시 준비 단계에서 재시도 가능하다. StateFlow에 준비 상태를 두고 ViewModel에서 잘못된 단계의 측정·진행 요청 및 마이크 해제 전 재시작을 방지한다. 입력 확인 표본과 환경 측정 표본은 기존처럼 분리한다.
- 검증: EnvironmentMeasurementTest 선별 단위 테스트 4개 성공(실패 0, 오류 0), 디버그 및 기기 테스트 APK 빌드 성공, `git diff --check` 통과. 기존 기기 테스트를 준비 화면 진입·건너뛰기·취소·재시도·다음 단계 전환에 맞게 갱신하고 컴파일했다. 기기 테스트 실행 및 실기기 UI 확인은 별도 승인 또는 main 대상 PR CI에서 수행한다. 단일 사용 Gradle 데몬 종료 및 유휴 Gradle 데몬 없음 확인.
- 오류 및 해결: 기본 샌드박스에서 사용자 Gradle Wrapper 잠금 파일 접근이 거부되어 기존 캐시 사용에 대한 도구 승인 후 아래 명령으로 재검증했다.
- 재검증 명령: `$env:GRADLE_USER_HOME = Join-Path $env:USERPROFILE '.gradle'` 적용 후 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.environment.EnvironmentMeasurementTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"`.
- 사용자 확인: 환경 설정을 열고 3초 입력 확인 시작을 누른 뒤 손뼉을 친다. 조용한 상태의 10초 측정 시작 화면으로 이동하는지 확인한다. 다시 들어가 입력 확인 건너뛰기 또는 입력 확인 취소 후 재시작도 확인한다. SELF-02는 완료 성공·실패 피드백 개선 단계로 대기한다.
- 에뮬레이터 확인(2026-12-27): Galaxy_S24_API_34 기동, 최신 디버그 APK 덮어쓰기 설치 및 MainActivity 실행 성공. UI 계층에서 녹음 환경 설정, 준비 단계, 마이크 입력 확인, 3초 입력 확인 시작 및 입력 확인 건너뛰기 표시를 확인했다. 실제 손뼉 입력 및 환경 측정은 사용자 직접 확인을 위해 에뮬레이터를 실행 상태로 유지했다.

### SELF-02 · 2026-12-27

- 변경: 3초 입력 확인 성공 시 준비 단계에 체크 아이콘과 완료 문구, 입력 신호 확인 안내, 최대 dBFS를 표시한다. 환경 측정으로 이동 버튼 또는 입력 확인 다시 시도 버튼을 제공한다. 무음이나 마이크 읽기 오류 시 실패 제목과 오류별 안내·재시도·건너뛰기를 표시한다. 입력 확인은 기존 디지털 신호 유무 판정을 사용하며 손뼉 자체를 분류하는 기능은 아니다.
- 상태: StateFlow에서 입력 확인 결과를 유지하고 사용자가 이동 또는 건너뛰기 버튼을 누른 후 10초 측정 단계로 진입한다. 결과 화면에서 재시도할 수 있으며 입력 확인 표본은 환경 측정에 포함되지 않는다.
- 검증: EnvironmentMeasurementTest 선별 단위 테스트 5개 성공(실패 0, 오류 0), 디버그 및 기기 테스트 APK 빌드 성공, `git diff --check` 통과. 기존 Compose 기기 테스트에 결과 표시·성공 후 재시도·무음 및 마이크 오류·명시적 단계 이동 확인을 추가하고 컴파일했다. 에뮬레이터 기기 테스트는 사용자 직접 확인 요청에 따라 미실행이며 main 대상 PR CI 전체 검증은 대기 중이다. 단일 사용 Gradle 데몬 종료 및 유휴 Gradle 데몬 없음 확인.
- 재검증 명령: SELF-01과 동일한 선별 Gradle 명령 사용. Galaxy_S24_API_34 에뮬레이터 연결이 종료돼 재기동했으며 APK 덮어쓰기 설치 및 MainActivity 실행에 성공했다. 사용자가 확인할 수 있도록 앱을 실행 상태로 유지한다.
- 사용자 확인: 환경 설정에서 3초 입력 확인을 완료하면 완료 문구와 체크 표시가 유지되는지, 다시 시도 또는 환경 측정으로 이동 버튼을 누르면 각각 해당 단계로 전환되는지 확인한다. SELF-03은 별도 승인 후 진행한다.

### SELF-02 보완 · 2026-12-27

- 문제: 사용자 테스트에서 3초 동안 의도적인 소리 입력 없이도 입력 확인이 성공했다. 기존 판정은 디지털 무음이 아닌 신호가 하나라도 존재하면 성공했으므로 일정한 주변 소음도 성공 처리됐다.
- 변경: 3초(30개 100ms 프레임) 입력에서 최대 dBFS와 중앙값의 차이가 10dB 이상일 때 성공한다. 중앙값 계산은 도메인 보정에 사용하던 백분위수 보간 함수를 재사용하고 초기 차이 기준을 교체 가능한 상수·인자로 정의했다. 무음과 마이크 읽기 실패의 기존 안내를 유지하고 변화 부족은 별도 상태에서 손뼉을 치고 재시도하도록 안내한다. 성공 메시지는 상대적인 음량 변화 확인을 알린다. 입력 확인 표본은 10초 환경 측정에서 제외한다.
- 검증: EnvironmentMeasurementTest 6개와 CalibrationTest 3개, 총 단위 테스트 9개 성공(실패 0, 오류 0). 무음, 일정한 배경 소음, 순간적인 증가, 9.9dB 실패·10dB 성공 및 짝수 표본 중앙값을 검증했다. 디버그·기기 테스트 APK 빌드 및 `git diff --check` 통과. Compose 기기 테스트에 일정한 배경 소음 실패와 재시도를 추가하여 컴파일했으며 기기 테스트 실행은 사용자 확인 및 main 대상 PR CI에 대기한다.
- 재검증 명령: 공통 JDK·Gradle 캐시 환경에서 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.environment.EnvironmentMeasurementTest' --tests 'app.sleepmanager.domain.calibration.CalibrationTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"`.
- 사용자 확인: 에뮬레이터에 최신 APK를 덮어 설치하고 앱 실행에 성공했다. 3초간 일정한 배경 소음만 있는 경우 실패 및 재시도 안내를 확인한 후 손뼉을 쳐서 성공 표시를 확인한다. 갑작스러운 다른 소리도 상대 음량 기준을 충족할 수 있으며 실제 기기 반응에 따라 초기 10dB 기준을 조정할 수 있다.
- 사용자 확인(2026-12-27): 박수 여부 구분에 성공했다고 보고했으며 SELF-02 통과로 확인했다. 외부 헤드셋 마이크 분리 상태에서 입력 변화가 감지된 현상은 다른 호스트 입력 장치가 사용됐을 가능성이 있고 실제 입력 경로는 미확인이다.

### SELF-03 · 2026-12-27

- 변경: 보정 저장 성공 상태에서 상단 뒤로 가기 아이콘을 숨긴다. 기존 저장 완료 문구를 저장 완료 · 홈으로 이동 버튼으로 바꾸고 기존 환경 설정 종료 콜백을 연결한다. 종료 콜백은 환경 설정 상태를 초기화하고 홈 화면으로 전환한다. 저장 중 뒤로 가기는 비활성화하고 실패 시 기존 저장 버튼으로 재시도할 수 있다.
- 검증: 디버그·기기 테스트 APK 빌드와 `git diff --check` 통과. 기존 Compose 기기 테스트에 저장 실패 후 재시도, 성공 상태의 상단 뒤로 가기 숨김, 완료 버튼의 종료 콜백 호출 검증을 추가하고 컴파일했다. 단순 UI 변경으로 단위 테스트를 생략했다. 실제 기기 테스트 실행은 사용자 확인 및 main 대상 PR CI 대기 중.
- 재검증 명령: 공통 JDK·Gradle 캐시 환경에서 `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"`.
- 사용자 확인: 최신 APK를 에뮬레이터에 덮어 설치하고 앱 실행 성공. 환경 설정 측정을 완료하여 기준을 저장한 뒤 상단 뒤로 가기가 숨겨지고 저장 완료 · 홈으로 이동 버튼을 누르면 홈이 표시되는지 확인한다. SELF-04는 별도 승인 후 진행한다.

### SELF-03 보완 · 2026-12-27

- 변경: 사용자 요청에 따라 저장 성공 후에도 상단 뒤로 가기 버튼을 표시한다. 상단 버튼과 저장 완료 · 홈으로 이동 버튼은 동일한 환경 설정 종료 콜백을 호출한다. 저장 중 뒤로 가기 비활성화와 실패 후 재시도는 유지한다.
- 검증: 두 버튼 및 기존 홈 이동 콜백 연결을 코드에서 확인하고 Compose 테스트의 저장 성공 상태 기대값과 두 버튼 호출 확인을 갱신했다. 사용자 승인 범위에 따라 빌드·테스트 실행·에뮬레이터 APK 갱신은 생략했다.

### SELF-04 · 2026-12-27

- 조사: 현재 런처 표시 이름은 strings.xml의 YourDreamAndroid이며 Manifest에서 앱과 MainActivity가 공통으로 참조한다. 일반·원형 런처 리소스 및 108dp 적응형·단색 아이콘이 존재한다. 앱의 밤하늘 색상 테마를 활용한 아이콘 개선을 검토한다.
- 제안: 이름 후보는 잠소리, 밤소리, SleepEcho. 아이콘 후보는 초승달과 짧은 소리 파형, 초승달 속 마이크, 원형 공명 파형과 작은 달. 이름과 아이콘 사용자 선택 대기.
- 변경: 사용자 승인에 따라 표시 이름을 수면 매니저, applicationId와 namespace를 app.sleepmanager, Gradle 프로젝트 이름을 SleepManager로 변경했다. main·test·androidTest의 Kotlin 파일 66개 패키지와 import·서비스 액션·테스트 앱 ID, 물리적 경로 및 앱 테마·화면 명칭을 새 이름에 맞췄다. README와 개발 지침·재검증 명령을 새 패키지에 맞췄으며 기존 GitHub 저장소 경로 및 과거 검증 결과는 보존한다.
- 영향: 새 applicationId는 Android에서 별도 앱으로 취급한다. 이전 앱의 환경 설정 및 녹음 기록은 자동 이전되지 않으며 기존 앱은 삭제하지 않았다.
- 아이콘 시안(이미지 생성 도구): [A 초승달과 파형](./design/launcher-icon-previews/A-moon-wave.png), [B 초승달과 마이크](./design/launcher-icon-previews/B-moon-microphone.png), [C 원형 소음 분석 파형과 달](./design/launcher-icon-previews/C-moon-monitor.png). 각각 1254×1254 PNG이며 앱의 밤하늘 배경·라벤더·민트 계열과 적응형 아이콘 중앙 안전 영역을 고려한 디자인을 요청했다. 사용자 선택 후 최종 아이콘을 적용한다.
- 검증: 패키지 전체 변경으로 단위 테스트 36개(실패 0, 오류 0), 디버그·기기 테스트 APK 빌드, git diff --check 통과. APK 메타데이터에서 app.sleepmanager 및 app.sleepmanager.test, 병합 Manifest에서 새 Activity·서비스 경로, Room 생성 코드에서 새 패키지를 확인했다. 실제 런처 표시 및 기기 테스트는 아이콘 적용 후 확인 예정이며 main 대상 PR CI 전체 검증이 필요하다.
- 재검증 명령: 공통 JDK·Gradle 캐시 환경에서 `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"`.
- 수정 시안: 사용자 요청에 따라 B안의 짙은 보라색 배경과 C안의 보라색 원형 파형·민트색 초승달 조합을 이미지 생성 도구로 보정했다. [D안](./design/launcher-icon-previews/D-purple-moon-monitor.png) 확인 및 적용 승인 대기.
- 추가 시안: B안의 짙은 보라색 배경과 A안의 라벤더 초승달·민트색 파형을 조합한 [E안](./design/launcher-icon-previews/E-purple-moon-wave.png)을 이미지 생성 도구로 제작했다. 적용 승인 대기.
- 최종 적용: 사용자 선택 E안의 일반·원형 PNG를 mdpi~xxxhdpi 48/72/96/144/192px로 생성했다. 적응형 및 테마 단색 아이콘은 원본의 초승달과 다섯 개 소리 파형을 투명 배경의 Android Vector Drawable로 구현하고 별도 짙은 보라색 배경을 연결했다. 기존 Manifest의 앱·원형 아이콘 참조와 적응형 아이콘의 단색 전경 참조를 재사용했다.
- 오류 및 해결: 일반 아이콘을 축소할 때 가장자리 알파가 부분 투명해지는 현상을 확인하여 불투명 RGB 배경으로 재생성했다. 10개 PNG의 크기 및 일반 아이콘 모서리 알파 255, 원형 아이콘 모서리 알파 0을 확인했다.
- 검증: 최종 디버그 빌드 및 git diff --check 통과. APK 압축 항목에서 10개 밀도별 PNG, 일반·원형 적응형 XML 및 배경·전경 Drawable XML 패키징을 확인했다. 이번 리소스 변경은 기존 이름·패키지 변경의 단위 테스트 36개 결과를 활용하고 추가 단위 테스트는 생략했다. 에뮬레이터 설치·기기 런처 표시 및 main 대상 PR CI 전체 검증은 대기 중이다.
- 사용자 확인: 새 패키지 APK 설치 후 앱 목록에서 수면 매니저의 보라색 배경·라벤더 초승달·민트색 파형을 확인한다. Android 테마 아이콘을 지원하는 런처에서는 단색 아이콘 표시를 확인한다. SELF-05는 별도 승인 후 진행한다.

### SELF-05 · 2026-12-27

- 변경: dB SPL 입력란·선택 안내·측정 문구·환산 계산 클래스·저장 설정·녹음 화면 보조 표시를 제거했다. 보정 결과의 기준값 하단과 녹음 그래프 하단에 작은 보조 텍스트로 dBFS의 상대적인 디지털 입력 크기 및 기기별 차이를 설명한다. 보정 저장 완료·실패·재시도 및 홈 이동 경로를 유지했다.
- 호환: 같은 패키지에서 기존 DataStore 이름과 p90_dbfs·input_route 키를 유지한다. 이전 음압 참조 키는 읽거나 갱신하지 않고 기존 보정값 복원 시 무시한다. 기존 데이터 삭제는 수행하지 않았다. dBFS 계산, 감지 임계값 P90+6dB 및 이탈 기준 -3dB, 세션·이벤트 통계 로직은 유지했다.
- 검증: CalibrationStoreTest(기존 음압 참조 포함·참조 없는 데이터 및 잘못된 데이터 호환 3개), CalibrationTest, EnvironmentMeasurementTest, PcmLevelTest, NoiseCandidateStreamTest, NoiseCandidateExtractorTest, RecordingMonitorTest, RecordingStatisticsTest의 선별 단위 테스트 총 26개 통과(실패 0, 오류 0). 디버그·기기 테스트 APK 빌드와 git diff --check 통과. 삭제된 환산 기능의 전용 테스트를 제거하고 호환 테스트로 대체했으며 기존 녹음 화면 테스트는 RecordingLevelScreenTest로 변경하여 dBFS 출력·설명·무음 표시를 확인한다. 환경 화면 기기 테스트는 입력란 제거·설명·저장 실패와 재시도·완료 후 홈 이동 검증을 유지한다. 기기 테스트는 컴파일만 완료했고 실행은 사용자 확인 및 main 대상 PR CI 대기 중이다.
- 관련 문서: README·AGENTS의 음압 환산 관련 내용을 dBFS 안내로 변경하고 현재 재검증 명령의 녹음 화면 테스트 클래스명을 갱신했다. 과거 UI-03 결과는 보존했다.
- 재검증 명령: 공통 JDK·Gradle 캐시 환경에서 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.data.CalibrationStoreTest' --tests 'app.sleepmanager.domain.calibration.CalibrationTest' --tests 'app.sleepmanager.ui.environment.EnvironmentMeasurementTest' --tests 'app.sleepmanager.audio.PcmLevelTest' --tests 'app.sleepmanager.audio.NoiseCandidateStreamTest' --tests 'app.sleepmanager.domain.detection.NoiseCandidateExtractorTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' --tests 'app.sleepmanager.domain.session.RecordingMonitorTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"`.
- 사용자 확인: 환경 설정의 최종 보정 화면에서 외부 기준 입력란 없이 기준을 저장하고, 녹음 시작 후 실시간 dBFS와 그래프 하단 작은 설명이 나타나는지 확인한다. SELF-06은 별도 승인 후 진행한다.

### SELF-01~05 최신 APK 확인 · 2026-12-27

- 최신 디버그 APK 빌드 성공(모든 작업 최신 상태). Galaxy_S24_API_34에 app.sleepmanager 설치 및 MainActivity 실행 성공. APK badging 결과 표시 이름 수면 매니저와 적응형 아이콘 경로를 확인했고 에뮬레이터 앱 목록에서 수면 매니저의 보라색 원형 배경·라벤더 초승달·민트색 파형이 잘림 없이 표시되는 것을 확인했다. 기존 app.yourdreamandroid 앱이 함께 설치된 상태에서 신설 패키지 앱을 다시 열어 유지했다. 테마 단색 런처 및 SELF-05 환경 측정·녹음 화면의 실제 동작은 사용자 확인 대기.

### SELF-06 · 2026-12-27

#### 배포 자료 및 사용 목적

| 자료 | 제작자 또는 제공자·버전 | 라이선스 및 원본 |
|---|---|---|
| YAMNet 모델 | Google MediaPipe, classification:1 | Apache-2.0 · [공식 모델 안내](https://developers.google.com/edge/mediapipe/solutions/audio/audio_classifier) · [배포 모델 카드](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet) · [앱 내 라이선스 파일](./app/src/main/assets/yamnet/LICENSE.txt) |
| 학습 자료 출처 | Google AudioSet, YAMNet의 학습 자료 | [AudioSet](https://research.google.com/audioset/) · 앱은 학습 자료를 직접 포함하거나 추가 학습시키지 않고 사전 학습 모델을 사용 |
| Pretendard Regular | 길형진(Kil Hyung-jin), 1.3.9 | SIL OFL 1.1 · [해당 버전 원본](https://github.com/orioncactus/pretendard/releases/tag/v1.3.9) · [해당 버전 LICENSE](https://github.com/orioncactus/pretendard/blob/v1.3.9/LICENSE) · [앱 내 라이선스 파일](./app/src/main/assets/licenses/Pretendard-OFL.txt) |
| MediaPipe Tasks Audio·Core | Google, 1.5.0 | Apache-2.0 및 포함된 제3자 고지 · [공식 LICENSE](https://github.com/google-ai-edge/mediapipe/blob/master/LICENSE) |
| LiteRT | Google, 2.4.2 (전이 의존성) | POM Apache-2.0 · [공식 LICENSE](https://github.com/google-ai-edge/LiteRT/blob/main/LICENSE) |
| AndroidX (Compose/Material3, Room, DataStore, Activity, Lifecycle 등) | Android Open Source Project, Gradle 버전 카탈로그 및 실제 해결 버전 기준 | Apache-2.0 · [AndroidX LICENSE](https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt) |
| Kotlin·Coroutines | JetBrains 및 프로젝트 기여자, Kotlin 2.2.10 및 Coroutines 1.9.0 | Apache-2.0 등 포함 고지 · [Kotlin LICENSE](https://github.com/JetBrains/kotlin/blob/master/license/LICENSE.txt) · [Coroutines LICENSE](https://github.com/Kotlin/kotlinx.coroutines/blob/master/LICENSE.txt) |
| 런처 아이콘 E안 | 사용자 지시에 따른 이미지 생성 및 앱용 벡터·PNG 구현 | 프로젝트 제작 리소스. 외부 음원·기존 아이콘을 가져오지 않았으며 공개 오픈소스 라이선스가 별도로 지정된 자료는 아님 |

- YAMNet 파일의 SHA-256은 4d8b4a53282dc83ef04e3e7dbc4fbc98082e34e44ed798e16c3a0cdd4c584faf로 [배포 파일 메타데이터](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet/blob/main/yamnet.tflite)와 일치한다. 모델 원본과 Apache 라이선스 전문이 APK에 있음을 확인했다. 글꼴 name 테이블의 버전 1.309, 저자 길형진, OFL 1.1과 v1.3.9 원본 라이선스를 대조했다. 실제 사용 버전의 폰트 저작권·라이선스 고지문을 사용한다.
- APK에는 YAMNet, Pretendard, 두 라이선스 파일 및 일부 AndroidX 라이선스 파일이 포함되어 있다. 평가 음원 PCM/MP3는 APK에 포함되어 있지 않다.
- 오픈소스 표시에는 라이선스 전문·저작권과 해당 시 NOTICE, 변경 고지를 보존한다. Apache-2.0은 배포 시 원본 고지와 라이선스 조건을 확인한다. OFL 글꼴은 번들 배포 시 저작권과 라이선스 전문을 포함한다. 원문 근거는 [Apache-2.0 제4절](https://www.apache.org/licenses/LICENSE-2.0), [OFL FAQ 1.20](https://openfontlicense.org/ofl-faq/)이다.

#### 11번 평가 음원 출처 및 게시안

Freesound의 23개 파일은 기존 개발 단계의 파일 단위 예비 평가에 사용했다. 기록상 CC0 22개, CC BY 4.0 1개이며 당시 16kHz 모노 PCM16으로 변환했고 408806은 앞부분 약 22분만 사용했다. 전체 평가 음원은 개발용이며 모델 훈련 및 앱 재생 자료로 사용하지 않았다.

| ID | 원본·제작자 | 재확인 라이선스 |
|---|---|---|
| 761638 | [Breathing and Snoring — naturenotesuk](https://freesound.org/people/naturenotesuk/sounds/761638/) | CC BY 4.0 |
| 739758 | [Man snoring — dmsoler](https://freesound.org/people/dmsoler/sounds/739758/) | CC0 |
| 458548 | [SNORING.m4a — jshine7](https://freesound.org/people/jshine7/sounds/458548/?page=1) | CC0 |
| 328175 | [Electric machine engine, rumble, large air-conditioner — kentspublicdomain](https://freesound.org/people/kentspublicdomain/sounds/328175/) | CC0 |
| 384401 | [Crowd/Mob/Riot Noise (Voices Only) — FillMat](https://freesound.org/people/FillMat/sounds/384401/) | CC0 |
| 457043 | [Busy Room Ambience — Breviceps](https://freesound.org/people/Breviceps/sounds/457043/) | CC0 |
| 408806 | [Rain sounds — arczi19](https://freesound.org/people/arczi19/sounds/408806/) | CC0 |

- 나머지 16개는 11번 검증 당시 기록상 CC0이며 이번 조사에서는 짧은 원본 링크의 접근 실패 또는 검색 결과 불일치로 개별 제작자·현재 라이선스를 재확인하지 못했다.
- 코골이 음원 — [851240](https://freesound.org/s/851240/), [414556](https://freesound.org/s/414556/), [768329](https://freesound.org/s/768329/), [490902](https://freesound.org/s/490902/), [512982](https://freesound.org/s/512982/).
- 비대상 음원 — [195969](https://freesound.org/s/195969/), [513954](https://freesound.org/s/513954/), [553844](https://freesound.org/s/553844/), [561013](https://freesound.org/s/561013/), [579571](https://freesound.org/s/579571/), [584879](https://freesound.org/s/584879/), [592791](https://freesound.org/s/592791/), [698061](https://freesound.org/s/698061/), [806703](https://freesound.org/s/806703/), [843484](https://freesound.org/s/843484/), [876328](https://freesound.org/s/876328/).
- 확인된 CC BY 고지 예시: "[Breathing and Snoring](https://freesound.org/people/naturenotesuk/sounds/761638/), naturenotesuk (Freesound), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). 코골이 분류 평가를 위해 16kHz 모노 PCM16으로 변환." CC BY 4.0은 공유 시 적절한 저작자 표시·라이선스 링크·변경 표시를 요구한다. [CC0](https://creativecommons.org/publicdomain/zero/1.0/)은 저작자 표시 의무가 없으나 평가 재현성 확보를 위해 출처 기록을 권장한다. 원칙은 [Creative Commons FAQ](https://creativecommons.org/faq/) 및 [Freesound FAQ](https://freesound.org/help/faq/) 참고. 검증용 음원을 앱에 넣지 않고 출처 및 평가 방법만 표시한다.

#### 전이 의존성 고지 준비

- debugRuntimeClasspath 조회에서 AndroidX 외 MediaPipe 1.5.0, LiteRT 2.4.2, Kotlin 2.2.10, Coroutines 1.9.0, Serialization 1.7.3, Guava 33.5.0-android, Protobuf-javalite 4.26.1, Okio 3.4.0 및 Google Play·Firebase·DataTransport 관련 전이 의존성을 확인했다. 캐시된 POM의 라이선스 선언을 확인했다.
- Apache-2.0 선언을 가진 MediaPipe, LiteRT, AndroidX, Kotlin 보조 런타임, Coroutines, Serialization, Okio, Firebase encoder, DataTransport, Error Prone annotations, Flogger, J2ObjC annotations, javax.inject, JetBrains annotations, JSpecify 등은 아티팩트별 라이선스·NOTICE·네이티브 코드 포함 고지를 최종 배포 구성에서 확인한다.
- Protobuf-javalite는 [Protobuf v26.1 원본 라이선스](https://github.com/protocolbuffers/protobuf/blob/v26.1/LICENSE)의 BSD 계열 고지를 확인한다. Guava·failureaccess 및 일부 POM은 상속된 라이선스나 로컬 POM 미확인으로 원본 배포 버전의 조건과 고지문 최종 대조가 필요하다. checker-compat-qual 2.5.3 POM에는 MIT 및 GPL2 classpath exception가 기재되어 있어 해당 파일의 실제 배포 고지를 확인한다.
- Play services basement/tasks의 POM은 [Android SDK 약관](https://developer.android.com/studio/terms.html), Play asset-delivery·ai-delivery·core-common은 Play Core SDK 약관을 표시한다. 해당 약관 링크는 [Play Core 공식 안내](https://developer.android.com/guide/playcore)로 리디렉션됨을 확인했다. 이러한 항목은 Apache-2.0으로 일괄 표시하지 않고 각 아티팩트의 적용 약관과 재배포 조건을 확인한다.
- 최종 공개 배포 전 releaseRuntimeClasspath와 릴리스 APK로 실제 포함 항목·버전·저작권·LICENSE·NOTICE를 대조한다. Google의 [오픈소스 고지 도구 안내](https://developers.google.com/android/guides/opensource)도 후보로 검토할 수 있으나 현재 의존성 추가 없이 기존 Compose 화면과 APK 내 고지 파일을 활용하는 수동 관리 방식을 우선 제안한다.

#### 앱 내 게시 구조 제안

- 홈 화면 하단에 강조되지 않는 '앱 정보' 텍스트 버튼을 배치하고, 정보 화면에서 앱 이름·버전 및 아래 두 항목을 표시한다.
  1. **자료 출처** — YAMNet, AudioSet, Pretendard의 이름·제공자·버전·역할·원본 링크, 평가 음원 및 변환 사실.
  2. **오픈소스 라이선스** — 배포된 라이브러리의 이름·버전·라이선스 및 저작권·NOTICE 전문을 앱 내부 파일에서 열 수 있도록 구성.
- 인터넷 연결 없이 라이선스 원문을 읽을 수 있게 하고 원본 사이트 링크는 사용자 선택 시 외부 브라우저로 연다. README의 포함 리소스 절에도 동일한 핵심 출처와 평가 자료 고지 및 라이선스 파일 링크를 기재한다.
- 구현 단계에서 기존 화면 이동 패턴과 StateFlow를 재사용하고 출처 페이지 접근·뒤로 가기·스크롤·원문 표시·링크 동작 및 APK 배포 리소스를 검증한다. 이번 작업은 자료 조사와 게시안 작성까지 완료했으며 실제 UI 구현은 사용자 별도 승인 후 진행한다.
- 검증: 공식 모델·폰트 버전 및 라이선스, CC BY 원본과 CC0 6개 원본 페이지, 기존 평가 기록, APK 항목, Gradle 의존성 및 캐시 POM 메타데이터 확인. 나머지 16개 평가 음원 원본과 최종 릴리스 의존성별 고지 전문은 확인 대기. 문서 작성으로 앱 빌드·테스트는 실행하지 않았다.

### SELF-06 앱 정보 구현 · 2026-12-27

- 변경: 홈 하단에 앱 정보 텍스트 버튼을 추가하고 앱 이름·설치된 버전, 자료 출처 및 오픈소스 라이선스 화면으로 연결했다. YAMNet·AudioSet·Pretendard 및 평가 음원 정보와 확인된 원본 링크, 외부 브라우저 열기, 오프라인 문서 보기 및 각 화면의 뒤로 가기를 제공한다. ViewModel의 StateFlow에서 문서 로딩·오류 상태를 관리하고 IO 스레드에서 문서를 열어 문단별로 표시한다. 문서 화면을 닫을 때 로딩을 취소하고 메모리를 해제한다. 기존 의존성은 그대로 사용했다.
- 고지: EvaluationSources.txt에 23개 평가 음원 및 CC BY 4.0 저작자·변환 정보, 16개 원본 재확인 상태를 표시한다. ThirdPartyNotices.txt는 releaseRuntimeClasspath에서 해결한 좌표의 캐시 POM 및 Android AAR/JAR 내 LICENSE·NOTICE를 검색하여 생성했다. 중복 고지 전문은 통합했고 12개 고지 원문과 Apache-2.0 공통 원문을 포함하며 메타데이터 또는 로컬 배포 파일 미확인 항목 37개를 표시했다. Google SDK 약관은 별도 링크로 제공한다. YAMNet·Pretendard 기존 라이선스 전문을 재사용하고 README 출처 목록을 갱신했다. 최종 공개 릴리스 실제 네이티브 의존성 및 별도 고지 전문은 추가 대조해야 한다.
- 검증: 디버그·기기 테스트 APK 빌드 및 git diff --check 통과. APK 내 EvaluationSources.txt, ThirdPartyNotices.txt, Pretendard-OFL.txt, YAMNet LICENSE.txt 포함 확인(라이브러리 고지 파일 압축 약 705KB). 실행 중인 Galaxy_S24_API_34에서 AppInfoScreenTest 1개 성공, 홈 버튼·자료 출처·원본 링크 콜백·평가 자료 및 라이선스 원문 로딩·뒤로 가기 경로를 확인했다. 실제 MainActivity 홈의 앱 정보 버튼을 눌러 수면 매니저·버전 1.0·자료 출처·오픈소스 라이선스 표시도 확인했다. 외부 링크의 실제 브라우저 페이지 로딩은 사용자 확인 대기. 단순 문서 UI 추가로 전체 단위 테스트는 생략했다.
- 재검증 명령: 공통 JDK·Gradle 캐시 환경에서 `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"` 후 앱·기기 테스트 APK 설치 및 `adb shell am instrument -w -r -e class app.sleepmanager.ui.info.AppInfoScreenTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner`.
- 사용자 확인: 에뮬레이터에 최신 APK를 설치하고 앱 정보 화면을 열어두었다. 자료 출처와 오픈소스 라이선스를 차례로 눌러 원본 링크 및 오프라인 원문을 확인한다. SELF-07은 별도 승인 후 진행한다.

### SELF-03 홈 문구 보완 · 2026-12-27

- 변경: 홈에서 저장된 보정 기준이 있을 때 '저장된 보정 기준이 있습니다.'를 표시하도록 홈 전용 문자열을 적용했다. 보정 저장 완료 버튼 문구 및 기능은 유지한다.
- 검증: 홈 화면의 문자열 참조와 저장 완료 버튼 리소스의 별도 연결 확인. 승인 범위에 따라 빌드·테스트·APK 갱신 생략.

### SELF-07 · 2026-12-27

#### 실시간 그래프의 현재 구조와 성능

실시간 그래프는 원시 PCM 파형을 그리지 않고 100ms 프레임별 dBFS 값만 표시한다. PCM 수집·후보 분석과 UI 표시 경로는 분리되어 있다.

| 확인 항목 | 현재 동작 및 예상 영향 |
|---|---|
| 그래프 데이터 | RecordingMonitor는 12초×10개/초로 최대 120개(Double 값의 순수 데이터 크기 960바이트)를 유지한다. Kotlin List의 객체·참조 오버헤드는 별도이며 실제 힙 사용량은 미측정. |
| 화면 갱신 | RecordingService가 매 프레임마다 경과 시간과 최근 레벨 목록을 StateFlow에 발행한다. 녹음 화면은 collectAsStateWithLifecycle로 수집하며 최대 약 10Hz의 상태 갱신이 발생한다. |
| 그리기 | DecibelGraph는 갱신 시 120점 이하의 Path, 채움 경로·그라데이션·격자·최신값 표시를 구성한다. LiveSignal은 100ms 애니메이션으로 화면 주사율에 따른 추가 그리기가 발생할 수 있다. |
| 백그라운드 | 녹음 화면이 사라지거나 Activity 수명주기가 비활성 상태이면 UI 수집·화면 그리기가 줄어든다. 서비스의 Graph 데이터 append 및 StateFlow 발행은 계속된다. 화면 꺼짐·잠금 시 실제 수명주기 및 GPU 동작은 기기에서 확인한다. |
| 반복 할당 | 최근 119개 참조를 복사하고 새 값을 더해 120개 목록을 만들므로 8시간은 약 288,000회 갱신 및 총 약 6,883만 개 참조 복사에 해당할 수 있다. 순수 데이터가 누적되는 현상과 구별하고 GC·CPU·배터리 영향을 실측한다. |
| PCM 캡처·분석 | 16kHz PCM16 모노에서 100ms 프레임은 1,600샘플/3,200바이트이다. 캡처 큐 32프레임은 최대 약 3.2초/100KiB의 PCM 데이터, 후보 추출기의 44프레임 상한은 최대 약 137.5KiB의 참조된 샘플 데이터에 해당한다. 중복 참조·객체·네이티브 메모리 제외 추정치이며 앱 전체 RAM은 이 값으로 판단할 수 없다. 3초 분석 창은 PCM 96KB와 정규화 FloatArray 192KB 등이 순간적으로 필요하다. |
| 처리량 | 캡처는 IO, 후보·YAMNet 분석은 Default 디스패처로 처리한다. 32개 큐에서 오래된 프레임이 제거되면 인덱스 차이로 누락 구간을 기록한다. 긴 후보는 3초 창·1초 겹침으로 약 2초마다 새 창을 추론한다. 서비스의 frames, missing, inferences 카운터를 재사용할 수 있다. |

- 예상 판단: 그래프 데이터의 보관량 자체는 일정하며 TFLite 추론·캡처보다 작은 처리량으로 예상한다. 화면이 켜져 있을 때 10Hz 화면 갱신·애니메이션과 화면이 꺼진 동안 계속 발생하는 목록 할당을 우선 실측한다. CPU%, 전체 PSS, 배터리·발열 수치는 아직 측정하지 않았다.
- 기존 검증 근거: RecordingMonitorTest는 150개 입력 후 최근 120개만 남음을 검증하며 NoiseCandidateExtractorTest는 200초 연속 입력과 44프레임 버퍼 상한·중복 제거를 검증한다. 12·15번의 에뮬레이터 화면 꺼짐 10분 시험은 PCM 입력·추론 연속성과 큐 누락 0개를 확인했다. 그래프에 한정된 CPU·GPU 비교 및 실기기 8시간 안정성에 대한 측정은 미실행이다.

#### 올바른 성능 비교 및 개선 제안

| 비교 조건 | 측정 목적 |
|---|---|
| A. 현재 그래프 화면 켜짐 | 기준 CPU/PSS·렌더링·프레임 수·추론·누락·전력 사용 |
| B. 화면 켜짐, 그래프 갱신만 비활성인 시험 빌드 | 화면 밝기·마이크·추론·같은 입력을 유지해 그래프 자체 추가 부담 산정 |
| C. 현재 앱으로 화면 잠금 또는 백그라운드 | UI 미표시 상태에서 서비스의 목록 갱신·발행과 녹음 안정성 확인 |
| D. 개선안의 화면 잠금 및 화면 켜짐 | 동일한 녹음 조건에서 A·C와 비교하고 최종 장시간 검증 |

- 같은 실기기·OS·앱 버전·보정 기준·음량·입력·화면 밝기·배터리 및 발열 조건에서 준비 시간을 제외하고 조건마다 10~30분씩 최소 3회 반복한다. 화면 켜짐과 꺼짐의 단순 배터리 차이는 디스플레이 전력도 포함하므로 A와 B를 통제 비교한다. 배터리 사용량은 가능한 경우 1시간 이상 비교 후 15번 8시간 야간 시험으로 확인한다.
- 실측 도구 예시: adb shell dumpsys cpuinfo, adb shell dumpsys meminfo app.sleepmanager, adb shell dumpsys gfxinfo app.sleepmanager framestats, adb shell dumpsys activity service app.sleepmanager/.service.RecordingService, adb shell dumpsys battery. UI·CPU 스케줄링·전력 비교가 필요하면 Android Studio System Trace 또는 Perfetto를 이용한다. 실제 측정 명령 실행과 시험 빌드는 별도 승인 후 진행한다. [Android dumpsys](https://developer.android.com/tools/dumpsys) · [렌더링 검증](https://developer.android.com/topic/performance/rendering/inspect-gpu-rendering) · [시스템 트레이스](https://developer.android.com/studio/profile/cpu-profiler).
- 검증 지표와 초기 완료 기준안: 정상 입력·저장 상태에서 큐 처리 누락 0개, 유효 녹음 시간과 이벤트 결과에 회귀 없음, 화면 전환 및 잠금 복귀 시 최근 12초 데이터 복원, 안정화 후 PSS가 시간에 따라 계속 증가하지 않아야 한다. 긴 후보의 3초 창 추론·전체 처리 지연 p50/p95와 대기열 최고치를 계측하고 지속 입력 시 p95 처리 시간이 새 창 주기(2초)보다 짧으며 큐가 포화되지 않는지 확인한다. 렌더링은 기기의 주사율에 맞는 프레임 시간(p95, 지연 프레임 비율)을 기준 빌드와 비교하고 CPU·배터리 사용량은 반복 측정 편차를 넘는 변화가 있는지 확인한다.
- 개선 우선순위 1: 120개 프리미티브 DoubleArray 순환 버퍼를 캡처와 분리된 단일 생산자에서 갱신하고 실제 화면이 관찰 중일 때 불변 스냅샷을 발행한다. 백그라운드에서도 최신 12초 버퍼만 유지하고 UI가 돌아오면 새 스냅샷을 발행하는 방식을 검토한다. 화면 발행 주기를 200ms(5Hz)부터 비교하되 100ms 감지 표본과 최근 12초 그래프 데이터의 해상도는 유지한다.
- 개선 우선순위 2: 실제 화면 지연이 확인되면 경과 시간 문자열은 초가 변경될 때만 갱신하도록 분리하고 Canvas에서 고정 격자·그라데이션 캐시, LiveSignal 애니메이션 단순화 등을 비교한다. 사용자 편의 및 그래프 가독성을 확인한다. 추론 생명주기, PCM 수집·후보 구분 및 녹음 통계는 그래프 최적화로 변경할 이유가 없다.

#### 코골이 오인식과 횟수의 의미

- YAMNet은 AudioSet의 521종 소리 종류를 처리하는 모델이다. 현재 앱은 Snoring 라벨(38번)의 점수만 받고 0.5 이상이면 코골이 의심으로 표시한다. 점수의 임계값은 실제 코골이 확률을 직접 보장하지 않는다. [YAMNet 모델 카드](https://huggingface.co/litert-community/MediaPipe-AudioClassifier-YAMNet) · [MediaPipe Audio Classifier](https://developers.google.com/edge/mediapipe/solutions/audio/audio_classifier).
- 음량 후보는 최종 환경 P90+6dB를 2프레임 연속 초과할 때 시작하고, 3dB 낮은 이탈 기준을 5프레임 연속 하회하면 종료한다. 기침·말소리·침구 마찰·팬 변화·영상 소리 등도 후보가 될 수 있으며 작은 코골이·짧은 소리는 후보 단계에서 놓칠 수 있다.
- 3초 분석 창과 1초 겹침에서 새 구간과 겹치는 975ms 모델 예측만 고려하되 후보 전체의 최대 점수를 사용한다. 한 구간이 높은 점수를 얻으면 전체 후보가 코골이 의심으로 분류되고 후보 시작·끝·전체 최대 음량과 점수가 기록된다. 다른 소리가 연속된 긴 혼합 후보의 오탐 또는 지속시간 과대 산정 가능성이 있다. 0.5초 미만의 조용한 공백은 후보에 합칠 수 있어 코골이 의심 횟수는 현재 감지된 후보 구간 개수의 의미를 가진다.
- 이전 사용자 실기기 시험(2026-12-25)은 깨어 있던 20분 46초에 코골이 의심 2건·미분류 98건·처리 누락 0초를 기록했다. 코골이 여부를 판정할 수 있는 해당 두 소리의 정답 기록이 없어 확정 오탐률은 계산할 수 없다. 두 건은 오탐 의심으로 추가 확인이 필요하다.

#### 기존 평가 점수의 임계값 재집계

기존 11번 app/build/yd11-audio/scores.tsv의 숫자 메타데이터만 읽어 23개 파일을 재집계했다. 같은 평가 PCM·후보를 사용한 점수 후처리이며 새 추론은 실행하지 않았다. 코골이 8개 파일에서 117개 후보, 비대상 15개 파일(61.6분)에서 81개 후보를 확인했다.

| 점수 임계값 | 코골이 감지 파일 | 비대상 오탐 파일 | 코골이 파일의 의심 후보 | 비대상 오탐 후보 |
|---:|---:|---:|---:|---:|
| 0.4 | 8/8 | 0/15 | 88 | 0 |
| 0.5 (현재) | 8/8 | 0/15 | 88 | 0 |
| 0.6 | 8/8 | 0/15 | 85 | 0 |
| 0.7 | 7/8 | 0/15 | 78 | 0 |
| 0.8 | 7/8 | 0/15 | 77 | 0 |

비대상 후보 최대 점수 0.015625, 코골이 파일 중 가장 낮은 파일별 최고점 0.66796875(851240)를 확인했다. 이 표본에서는 임계값을 올려도 비대상 오탐 개선량이 0이며 0.7부터 한 코골이 파일을 놓친다. 파일 라벨 기준 평가에서 후보별 88건의 실제 정답 시각·개수는 제공되지 않으므로 후보 감소를 이벤트 수준 재현율 감소량으로 단정할 수 없다. 현재 0.5를 유지하고 실제 생활 소리를 포함한 추가 평가를 우선한다.

#### 오탐 개선 후보와 검증 기준

1. 오탐 의심 사례의 실제 소리 종류·발생 시각·최대 점수·후보 길이를 확인한다. 말소리·기침·침구·팬·공조기·영상 소리·의도적 코골이·조용하거나 짧은 코골이 및 섞인 소리를 제공된 평가 자료 또는 사용자 직접 시험으로 검증한다. SELF-08 감지 소리 다시 듣기는 사용자가 직접 오탐을 확인할 수 있는 근거로 활용한다.
2. 실제 추가 평가 데이터를 사람·환경·세션 단위로 기준 조정용과 최종 검증용으로 분리한다. 기존 0.5를 기준으로 0.6·0.65·0.7 등의 후보를 비교하며 다른 사운드 라벨과의 점수 차이·연속적인 코골이 점수·호흡 반복 패턴 등의 후처리는 실제 사례 기반으로 비교한다. 음량·점수 하나를 올리거나 긴 지속시간을 일률적으로 요구하면 짧거나 조용한 코골이의 누락이 늘어날 수 있으므로 적용 전 검증한다. 복합 후보에서는 검증된 코골이 구간 중심 집계 개선을 별도 기획한다.
3. 파일 평가와 실제 시간 구간 주석이 있는 이벤트 평가를 구분한다. 이벤트 매칭 오차 기준을 사전에 정해 정밀도 TP/(TP+FP), 재현율 TP/(TP+FN), 비대상 유효 시간당 오탐 및 후보 단계 재현율을 계산한다. 기존 목표인 정밀도 80% 이상, 재현율 70% 이상, 비대상 시간당 오탐 5건 이하를 초기 기준으로 삼으며 짧고 작은 코골이 검출·지속시간 및 카운트 정확성을 별도로 확인한다. 개인정보를 포함할 수 있는 실제 수면 소리는 사용자가 확인한 정보만 활용하고 승인 전 원본 PCM 저장 정책을 변경하지 않는다.

- 결론: 그래프는 현재 크기가 제한되어 장시간 누적 메모리 증가의 직접 원인으로 보이지 않는다. 서비스의 백그라운드 목록 복사 및 UI 갱신 비용은 실기기 비교 후 최적화할지 결정한다. 코골이 점수는 유지하고 실제 오탐 사례를 수집한 후 후처리 후보를 검증하는 것이 적절하다. 사용자에게 감지 횟수와 다시 듣기 가능 클립을 제공하는 SELF-08은 별도 계획·승인으로 진행한다.
- 검증: 관련 코드, 기존 단위·기기 시험 결과와 11번 평가 점수 메타데이터 재집계 완료. Markdown 분석 문서 갱신만 수행했으며 실제 앱 코드 변경, 신규 빌드·테스트 및 기기 성능 계측은 미실행.

### GIT-04 · 2026-12-27

- 사용자 확인: “배포해줘”는 승인된 작업을 develop에 커밋 및 origin/develop에 푸시하는 범위로 정의한다. main 대상 PR 생성·Android CI 확인·병합은 별도 요청 시 수행한다.
- 변경: AGENTS.md의 Git 브랜치 및 PR 운영에 배포 요청 의미를 추가했다. SELF-01~07 및 승인된 개발 문서·아이콘 시안을 반영할 최초 develop 작업의 기준은 원격 main과 동일한 a8c464e이다. 그래프 및 코골이 판정 설정은 기존 값을 유지한다. 로컬 IDE 설정과 빌드 산출물은 커밋 대상에서 제외한다. main 대상 PR CI는 대기한다.
- 커밋 전 검증: 수집한 제3자 고지 파일에서 발생한 줄 끝 공백만 정리했다. 라이선스 내용 및 고지 문구를 보존하고 스테이징된 전체 변경을 git diff --check로 점검한다.
