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


### SELF-08 소음 다시 듣기 기획 체크리스트

2026-12-27 후속 구현 보류. 기존 코골이 전용 선별·추출 결과를 재사용한다. 유형별 배분과 작업 순서는 [잠꼬대 감지와 클립 통합](#잠꼬대-감지와-클립-통합)을 우선한다.

2026-12-27 사용자와 논의한 초기 기획 기준. 세션당 최대 50개를 저장하기로 합의했다. 아래 초기 체크리스트의 설계 결정은 하단 기획 확정안에 반영했으며 구현 항목은 후속 작업에서 확인한다.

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

#### 재생 UI 및 개인정보

- [ ] 기록 상세에 전체 코골이 의심 횟수와 다시 듣기 가능 클립 개수를 함께 표시하고 유형·발생 시각·음량·지속 시간별로 확인할 수 있는 재생 UX를 기획한다.
- [ ] 음원 저장 활성화 여부, 녹음 목적 안내, 기기 내부 저장·백업 제외, 보관 기간·용량 상한·자동 삭제, 세션 및 개별 클립 삭제와 저장 실패 시 표시를 확정한다.
- [ ] 기존 PCM 폐기 정책을 변경하는 범위와 관련 개발 지침·문서 갱신 사항을 정리하고 구현 승인 범위 및 선별 알고리즘·저장·재생·삭제 검증 완료 기준을 확정한다.

#### SELF-08 기획 확정안 · 2026-12-27

**저장 목표와 선별 정책**

- 세션의 중복 제거된 코골이 의심 이벤트 누적 횟수 N으로 목표 T를 산정한다. 0회는 0개, 1~20회는 N개, 21~50회는 min(N, 30), 51~100회는 35개, 101~300회는 40개, 301회 이상은 50개로 정한다. 사용자에게는 실제 재생 가능한 개수를 표시한다.
- 20회까지는 코골이 의심 이벤트를 전부 저장한다. 21회부터 대표 코골이 30%, 큰 소음 20%, 긴 소음 10%, 불확실한 소음 20%, 시간대별 대표 20%의 비율을 목표 개수에 적용한다. 정수 배분은 내림 후 소수 부분이 큰 순서로 잔여 자리를 배분하고 동률은 표 순서로 결정한다. 최대 목표 50개에서 각각 15·10·5·10·10개가 된다.
- 대표 코골이는 코골이 점수 내림차순, 큰 소음은 최대 dBFS 내림차순, 긴 소음은 이벤트 길이 내림차순, 불확실한 소음은 유효 점수와 현행 분류 임계값 0.5의 절댓값 차이 오름차순으로 선별한다. 시간대별 대표는 세션 경과 1시간 구간별로 아직 포함되지 않은 시간대부터 우선 확보하고 같은 시간대에서는 점수가 높은 소리를 우선한다. 동률은 먼저 발생한 이벤트를 우선한다.
- 코골이 의심 이벤트를 기본 대상으로 삼되 21회 이후에는 불확실한 소음 자리에 임계값 직하의 미분류 소음(초기 후보 0.4 이상 0.5 미만)을 포함할 수 있다. 미분류는 불확실한 소음 할당량 이내로 제한한다. 추론 실패·점수 없음은 통계에 기록하고 오디오 선별에서 제외한다. 임계값 후보는 후속 평가에서 검토한다.
- 이벤트 키(sessionId, startMs, endMs) 기준 파일 하나만 유지한다. 유형별 우선순위를 적용해 중복 배정을 제거한 뒤 빈 자리는 다른 유형의 코골이 의심 이벤트로 채운다. 저장 목표가 커지면 이후 도착한 이벤트부터 빈 자리를 채운다. 폐기된 과거 PCM은 복구할 수 없으므로 목표는 온라인 선별의 상한 겸 지향 개수로 해석한다.
- 기존 보관 클립과 새 후보의 메타데이터를 비교해 신규 후보가 할당 부족을 채우거나 현재 보관 중인 하위 후보보다 우선할 때 저장한다. 안정적인 동률 정책으로 불필요한 교체를 막고, 세션당 성공한 교체 시도와 실패한 교체 시도 합계는 100회로 제한한다. 최초 빈자리 저장 시도와 실패는 별도 집계하고 실패 시 같은 이벤트를 반복 인코딩하지 않는다. 새 파일이 확정되기 전 기존 클립은 재생 가능해야 한다.

**실시간 오디오 확보와 처리**

- 현재 NoiseCandidateExtractor는 100ms 프레임과 약 1초 사전 버퍼, 3초 분석 창 및 1초 겹침을 사용한다. ClassifiedNoiseStream은 후보당 하나의 결과를 만들고 분석 창의 최대 점수를 집계한다. RecordingService는 최종 결과에서 메타데이터만 저장한다. 따라서 후보 완료 시점에 오디오 전체를 다시 얻을 수 없다.
- 기존 후보 구간 및 프레임 인덱스를 공유하는 별도 제한 버퍼에서 이벤트당 최대 10초 PCM을 확보한다. 짧은 이벤트는 시작 1초 전부터 실제 종료 1초 후까지를 기본으로 하고 가능하면 5초까지 주변의 연속 입력을 추가한다. 녹음 경계나 누락 구간에서는 확보 가능한 연속 입력까지만 사용한다. 긴 이벤트는 최대 코골이 점수의 분석 창을 포함하는 최대 10초 구간을 보관하며 점수가 같으면 먼저 확보한 창을 택한다. 겹친 분석 창은 동일 프레임을 한 번만 복사한다. 클립과 전체 이벤트의 시작·끝을 구분해 저장한다.
- 선택된 PCM만 AAC-LC 32kbps 모노 16kHz, M4A 컨테이너로 인코딩할 계획이다. API 28 이상 지원 여부와 실제 음질은 기기에서 확인한다. 실패 시 오디오 저장만 건너뛰고 분류와 통계는 계속한다. 기존 캡처 큐 및 추론 흐름은 인코더의 완료를 기다리지 않게 하고, 클립 전용 단일 작업자와 최대 2개 대기 작업을 둔다. 큐가 가득 차면 신규 클립을 폐기하고 클립 누락 사유를 집계한다.
- 클립 확보용 PCM 2개, 대기 2개, 인코딩 중 1개를 각각 최대 10초 분량으로 제한한다. 캡처 종료 후 대기 저장은 최대 5초까지 처리하며 초과 시 취소하고 불완전 파일을 정리한다.

**저장, 실패 복구 및 개인정보**

- 이후 구현에서 설정에 '감지 소리 저장'을 추가하며 기본값은 꺼짐이다. 활성화 시 주변 대화와 생활 소음이 함께 저장될 수 있음을 안내한다. 녹음 시작 시 설정값을 세션에 기록하고 녹음 중 변경은 다음 세션에 적용한다. 앱 내부 no-backup 전용 저장소에만 저장한다. 외부 전송·공유·전체 야간 PCM 저장은 초기 기능 범위에서 제외한다.
- 초기 보관 기간은 녹음 종료 후 30일, 앱 전체 클립 용량은 100MB(실제 파일 바이트), 세션당 50개로 제한한다. 용량 한도는 현재 작업 중인 임시 파일까지 고려하며 오래된 종료 세션 클립부터 삭제한다. 만료 정리는 앱 시작·녹음 시작·종료 및 기록 조회 시 수행한다. 삭제되어도 세션과 이벤트 통계는 유지한다.
- Room 별도 클립 테이블에 기존 이벤트 복합 키, 실제 클립 시작·끝, 상대 파일명, 바이트 수, 생성 시각을 둔다. 마이그레이션은 과거 기록에 빈 클립 목록을 제공한다. 내부 임시 파일에 기록·검증 후 최종 파일명으로 이동하고 트랜잭션으로 클립 연결 및 교체를 확정한 뒤 이전 파일을 삭제한다. 신규 저장 실패 시 기존 연결을 보존한다. 임시 파일과 교체용 파일은 저장 한도에 포함하고 교체 중 50개를 넘는 재생 가능 클립을 노출하지 않는다.
- 시작 및 기록 조회 시 임시·고아 파일 정리와 파일이 없는 DB 연결 복구를 수행한다. 파일 삭제 실패는 재정리 대상으로 기록한다. 사용자 세션 삭제는 관련 오디오까지 함께 삭제하고 개별 클립 삭제는 이벤트 및 통계를 유지한다. 저장 공간 부족, 압축·DB 실패, 프로세스 종료 및 재시작에도 녹음 메타데이터와 기존 정상 클립을 보존한다.

**재생 UX**

- 종료 결과 및 기록 상세에 전체 코골이 의심 횟수와 다시 듣기 가능 개수(코골이 의심·미분류 구분)를 표시한다. 기록 상세에서 발생 시각 순으로 목록을 제공하고 이벤트 유형, 시각, 최대 dBFS, 이벤트 지속시간 및 실제 클립 길이를 표시한다. 유형·음량·지속시간 정렬을 제공한다.
- 재생은 사용자 조작으로 한 클립씩 시작하고 재생·일시정지·위치 이동을 지원한다. 다른 클립 선택 또는 상세 화면 이탈 시 이전 재생을 중지하고 리소스를 해제한다. 현재 녹음 중에는 재생을 제한해 재생 음원의 재감지를 방지한다. 오디오 포커스 손실 및 파일 삭제 시 재생을 중지한다. ViewModel StateFlow를 통해 재생 상태와 오류를 전달한다.
- 저장 비활성·선별 제외·저장 실패·만료·삭제로 재생할 수 없는 경우를 안내한다. 기존 기록에는 '저장된 클립 없음'을 표시한다. 개별 클립과 세션 삭제 전에는 확인 UI를 제공한다.

**후속 구현 및 검증 완료 기준**

| 검증 사례 | 기대 결과 |
|---|---|
| 정상 코골이 의심 0·15·21·50·51·101·301·500·900회 | 저장 목표 0·15·21·30·35·40·50·50·50개, 충분한 연속 입력과 처리 여유 시 목표 충족 |
| 모든 유형 겹침·동률·미분류 혼합 | 파일 중복 0, 할당량과 상한 준수, 통계 전체 유지 |
| 짧은 이벤트·장시간 이벤트·녹음 경계·입력 누락 | 실제 구간과 일치, 클립 최대 10초, 누락 구간을 연결하지 않음 |
| 클립 교체 | 최대 50개 재생 가능, 교체 시도 최대 100회, 기존 클립 정상 유지 및 교체 확인 |
| 압축·저장 공간·DB 실패 및 강제 종료 | 재시작 후 누락 연결 및 고아 파일 제거, 기존 기록·정상 클립 유지 |
| 기존 DB 마이그레이션 및 재생·삭제 | 기존 통계 동일, 한 번에 하나만 재생, 개별·세션·만료·용량 정리 후 오디오 제거 확인 |

- 선별 도메인 단위 테스트, 저장 트랜잭션·마이그레이션 및 복구 기기 테스트, 관련 ViewModel·재생 UI 테스트, 디버그 APK 빌드를 후속 구현에 포함한다. main 대상 PR에서 전체 Android CI를 실행한다.
- 구현 승인 시 AGENTS.md의 메타데이터 전용 저장·PCM 폐기·후순위 재생 정책에 선택적 클립 예외를 반영하고 관련 권한 안내 및 개인정보 설명을 갱신한다. 구현은 선별 및 오디오 확보, 파일·DB 저장과 복구, 재생·설정 UI, 실기기 검증 단계로 분리하여 승인받는다.

기획 검증: 기존 후보 추출기, 분류 흐름, 이벤트 엔티티 및 서비스 저장 경로를 대조했다. 이 기획 문서에서 저장 목표와 기능 검증 시나리오의 기대값을 확정했다. 기존 체크리스트를 복원했으며 위 확정안이 후속 구현의 기준이다. 실제 코드 변경, 기능 테스트, 빌드 및 PR CI는 후속 구현 단계에서 수행한다.

#### SELF-08 선별 및 실시간 추출 · 2026-12-27

- 감지 순서대로 유형별 할당량과 교체 우선순위를 적용한다. 목표가 늘면 이후 후보로 채운다. 예를 들어 301회에 목표가 50개로 늘면 300회까지 40개를 보유한 경우 301회에는 41개, 이후 연속 수락 시 310회에 50개가 된다.
- 분류 스트림에 선택적 클립 수신 경로를 추가했다. 수신 측에서 거절하면 기존 선별 결과를 유지한다. 짧은 소리는 주변 입력을 포함하고 긴 소리는 최고 점수 창을 포함해 최대 10초까지 추출한다. 실제 녹음 서비스의 수신 경로 연결은 저장 단계에서 진행한다.
- 로컬 선별 단위 테스트 12개 통과. 저장 목표·중복·교체·거절·입력 누락·겹침과 기존 분류 동작을 확인했다. 전체 Android CI는 main 대상 PR에서 실행 예정이다.
- 재검증 명령은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.audio.NoiseCandidateStreamTest' --offline --no-daemon`이다.

### 잠꼬대 감지와 클립 통합

SELF-08~18 · 2026-12-27 · 개발 순서 재구성

#### SELF-09~10 조사와 평가

- SELF-09에서 앱에 포함된 YAMNet의 음성 라벨과 출력 점수, 기존 후보 추출 단계에서 작은 음성이 누락되는 조건을 확인한다. 지원 Android 버전별로 기기 미디어 재생 상태를 확인할 수 있는 범위와 권한을 조사한다. 구현 전 코골이 전용 분류 지침의 변경 범위와 평가 통과 기준을 정한다.
- SELF-10에서 사용 허가된 공개 음원으로 말소리·중얼거림, 코골이, 기침·침구 소리, 영상 대사만 있는 경우와 대사에 다른 목소리가 겹친 경우를 비교한다. 음성 검출 정밀도·재현율, 영상 대사에서 발생한 잠꼬대 의심 건수와 기존 코골이 감지 결과를 기록한다. 실제 수면 여부를 확인할 수 없는 음원은 음성 검출 평가에만 사용한다. 평가 결과로 후속 구현 여부를 결정한다.

#### SELF-11~12 녹음 시작과 판정

- 시작 화면에 “TV나 다른 기기에서 나오는 목소리도 잠꼬대로 감지될 수 있습니다.”를 표시한다. 녹음 시작 요청 시 현재 기기에서 미디어 재생이 확인되면 마이크 시작 전에 다음 안내를 한 번 표시한다.

> **잠꼬대 감지 정확도 안내**
>
> 영상이나 음악을 재생하면서 수면 녹음을 진행하면 재생되는 음성이 잠꼬대로 잘못 감지되어 분석 정확도가 크게 낮아질 수 있습니다.
>
> 그대로 녹음 / 취소

- ‘그대로 녹음’은 기존 보정값과 감지 기준으로 한 번만 시작한다. 취소나 팝업 닫기는 준비 화면으로 돌아가며 세션을 생성하지 않는다. 재생이 확인되지 않거나 확인할 수 없으면 일반 시작 흐름을 따른다. 재생 여부에 따른 자동 재보정, 점수 조정, 음성 차단은 적용하지 않는다.
- SELF-11에서 기존 PCM 후보에 대해 코골이와 음성 점수를 함께 얻는다. SELF-12에서 겹치는 분석 창을 합치고 두 점수가 모두 높은 경우의 판정 규칙을 평가 자료로 검증한다. 같은 소리의 중복 집계를 방지하고 불확실하거나 추론에 실패한 후보는 미분류 소음으로 처리한다.

#### SELF-13~14 저장과 결과 노출

- SELF-13에서 세션 시작 시 미디어 재생 상태를 재생 확인·미확인·확인 불가로 구분해 저장한다. 과거 세션의 음성 분석 여부와 재생 상태는 알 수 없음으로 처리한다. 중단 복구와 재조회 후에도 판정과 통계가 일치해야 한다.
- SELF-14에서 녹음 결과와 기록 상세에 코골이 의심과 잠꼬대 의심의 횟수·누적 지속시간·유효 녹음 시간당 횟수를 나란히 표시한다. 기존 코골이 간격과 미분류 소음 수는 별도로 제공한다. 유효 시간이 없으면 시간당 횟수는 ‘계산 불가’, 과거 기록의 잠꼬대는 ‘분석하지 않음’으로 표시한다.
- “잠꼬대 의심은 녹음 중 감지된 목소리를 기준으로 합니다.”를 안내한다. 시작 시 재생이 확인된 세션에는 “녹음 시작 시 미디어가 재생 중이었습니다. 재생된 음성이 잠꼬대로 감지됐을 수 있습니다.”를 추가한다.

#### SELF-15~18 클립 통합

- SELF-15에서 세션당 최대 50개 중 코골이 의심 15개와 잠꼬대 의심 10개를 우선 확보한다. 각 유형의 감지 건수가 최소치보다 적으면 전부 선택한다. 검토 대상 미분류 소음은 최대 5개까지 배정하고 남은 자리는 두 유형의 누적 감지 횟수 비율로 나눈다. 소수점 잔여는 나머지가 큰 쪽부터, 동률은 코골이부터 배정한다. 한 유형의 후보가 부족하면 다른 유형에 돌린다.
- 후보가 들어올 때마다 목표를 다시 계산한다. 코골이만 50개 보관 중 첫 잠꼬대가 감지되면 우선순위가 낮은 코골이 하나를 교체한다. 기존 교체 한도와 최소 보장이 충돌하면 최소 보장을 우선한다. 같은 유형에서는 코골이의 기존 선별 기준과 음성의 점수·지속시간·연속성을 각각 적용한다. 미분류가 없을 때 코골이 500회·잠꼬대 3회는 47개·3개, 5회·3회는 전부 보관하는지 확인한다.
- SELF-16에서 기본 꺼짐 설정과 주변 대화 저장 안내, 기존 압축·보관 정책, 파일 교체 및 복구를 연결한다. SELF-17에서 실제 재생 가능한 개수와 유형 필터를 제공하고 개별 클립 삭제 후 통계 보존을 확인한다.
- SELF-18에서 재생 경고 수락·취소, 일반 녹음, 혼합 이벤트, 저장 비활성화, 과거 기록, 재시작 후 재생·삭제를 검증한다. 통과 후 SELF-08을 함께 완료 처리한다.

문서 검증 범위는 작업 순서, 단계별 의존성, 기존 SELF-08과의 중복 및 진행표 링크다.

### SELF-09 음성 감지 조사 결과

2026-12-27 · 기존 모델로 음성 후보를 평가할 수 있다. 수면 여부와 발화자, 영상 속 목소리의 출처는 음성 점수만으로 판별할 수 없다. 결과 명칭은 ‘잠꼬대 의심(음성 감지)’으로 한다.

#### 모델과 후보 추출

- 앱의 `assets/yamnet/yamnet.tflite`에 포함된 `yamnet_label_list.txt` 521행을 직접 확인했다. 0부터 세면 Speech 0, Conversation 2, Whispering 12, Snoring 38이며 잠꼬대 전용 라벨은 없다. YAMNet은 클래스별 점수를 독립적으로 출력한다. [TensorFlow YAMNet 설명](https://www.tensorflow.org/tutorials/audio/transfer_learning_audio)
- 현재 `YamnetAudioClassifier`는 16kHz 모노 PCM을 정규화하고 MediaPipe AUDIO_CLIPS에서 Snoring만 허용한다. SELF-10 평가용 경로에서 Speech와 Snoring을 함께 허용하고 한 번의 분류 결과에서 이름·인덱스로 각각 조회한다. 기존 975ms 단위 결과의 시각과 두 점수의 범위·누락 여부를 기기에서 확인한다. Conversation과 Whispering은 누락 원인 분석용으로 검토한다.
- `Calibration`과 `NoiseCandidateExtractor`는 100ms 프레임이 최종 P90 + 6dB를 연속 2회 초과하면 시작하고 진입 기준보다 3dB 낮은 값 미만이 5회 이어지면 종료한다. 작은 중얼거림이나 한 프레임만 큰 소리는 후보에서 빠질 수 있다. 영상 소리가 이어지면 여러 발화가 한 후보로 묶일 수 있다. 기존 보정값과 진입·이탈 조건을 사용한다.
- `ClassifiedNoiseStream`의 새 구간과 겹치는 예측만 집계하는 방식을 두 점수에 각각 적용한다. 최대 점수의 시각도 남겨 서로 다른 시점의 코골이와 음성을 구별한다. 초기 판정안은 코골이 0.5 이상 우선, 그 외 음성 기준 충족 시 잠꼬대 의심, 둘 다 낮으면 미분류다. 음성 점수만 누락되면 유효한 코골이 판정을 보존한다. 전체 추론 실패는 미분류다. 두 기준을 함께 넘은 사례는 별도 집계해 SELF-12에서 검토한다.
- SELF-11 구현 승인 범위에 AGENTS.md 3절의 코골이 전용 분류 대상과 검증 기준 확장, `AudioClassifier` 예측 자료형 및 `NoiseType` 확장을 포함한다. SELF-15에서 클립 선별을 연결한다.

#### 기기 재생 확인과 경고

- 앱은 minSdk 28, targetSdk 37이다. API 1부터 제공되는 `AudioManager.isMusicActive()`를 시작 시 한 번 조회한다. 공식 문서에 별도 요구 권한이 없어 추가 권한 없이 평가한다. 이 값은 음악 트랙 활성 여부만 알려준다. 영상 앱 전부를 감지하거나 스피커 소리가 마이크에 들어갔는지 확인할 수는 없다. [Android AudioManager 문서](https://developer.android.com/reference/android/media/AudioManager#isMusicActive())
- `SleepManagerScreen`의 시작 요청을 `SessionViewModel`에서 처리한다. 기존 권한·보정 확인 후 `RecordingService.start` 호출 전에 조회한다. true면 위 SELF-11 경고를 StateFlow로 표시한다. ‘그대로 녹음’은 같은 보정값으로 한 번만 시작하고 취소·뒤로 가기는 시작 요청을 해제한다. false는 미확인, 조회 실패는 확인 불가로 구분해 일반 시작한다.
- 외부 TV와 다른 기기, 녹음 시작 후 재생은 시작 시 조회 범위 밖이다. 시작 화면에는 항상 일반 안내를 표시하고 시작 시 true인 기록에만 결과 주의를 표시한다. 재생 상태는 분류 점수와 보정에 사용하지 않는다.
- SELF-11에서 재생·정지·조회 실패를 주입해 경고, 취소, 연속 탭, 화면 회전과 시작 횟수를 검증한다. 기기에서는 같은 휴대폰의 영상·음악, 이어폰, 외부 TV를 구분해 실제 반환값과 안내를 확인한다. SELF-13~14에서 기록 재조회까지 확인한다.

#### SELF-10 평가 및 진행 기준

1. 이용 조건과 출처를 확인한 음원으로 조정용과 최종 평가용을 화자·원본별로 분리한다. 최종 평가에는 일반 말소리와 작은 중얼거림을 포함한 발화 30건 이상, 코골이·기침·침구·팬 등 비음성 유효 구간 합계 1시간 이상을 목표로 한다. 영상 대사 단독과 별도 발화가 겹치는 사례는 별도 묶음으로 준비한다.
2. 기존 `SnoringEvaluationTest`의 파일별 평가 흐름에 정답 발화 시작·끝과 두 점수를 연결한다. 조정용에서 Speech 0.3·0.5·0.7을 비교한다. 정답과 예측 구간의 교집합 길이가 합집합 길이의 30% 이상인 쌍을 비율이 높은 순으로 일대일 대응한다. 동률은 시작 시각이 빠른 순으로 처리한다. 대응 성공은 TP, 남은 예측은 FP, 남은 정답은 FN이다. 후보 자체가 없는 누락도 FN에 포함해 따로 센다.
3. 초기 내부 목표는 기존 코골이 예비 평가 수치를 참고해 음성 정밀도 TP/(TP+FP) 80% 이상, 재현율 TP/(TP+FN) 70% 이상, 비음성 시간당 오탐 5건 이하로 제안한다. 조정용에서 기준을 충족하는 후보 중 재현율이 가장 높은 값으로 고정하고 동률이면 정밀도가 높은 값을 택한다. 최종 평가에서 세 기준을 모두 충족하고 동일 입력의 기존 코골이 판정·구간이 일치해야 SELF-11 적용을 권고한다. 표본 부족이나 분모 0은 판정 보류, 미달은 원인 검토 후 새 평가 자료로 재검증한다.
4. 영상 대사는 실제 음성이므로 비음성 오탐률에서 제외한다. 영상만 있는 경우 잠꼬대 의심 표시 건수와 시간당 건수, 겹친 경우 별도 발화와 일치한 비율을 보고한다. 이 결과는 재생 환경의 오인 위험을 설명하는 자료로 사용한다. 실제 수면 중 잠꼬대 정확도는 별도의 관찰 자료가 필요하다.

조사 검증은 내장 라벨, 분류·보정·시작 호출 경로와 공식 문서 대조까지 완료했다. 두 점수 동시 출력과 정확도 실측은 SELF-10, 기기 재생 확인은 SELF-11에서 수행한다. 문서 작업으로 로컬 빌드·테스트와 PR CI는 생략했다.

### SELF-10 공개 음원 평가

2026-12-28 · API 34 Galaxy_S24_API_34에서 음성 검출 예비 기준을 통과했다. SELF-11은 Speech 0.5, 코골이 0.5 우선, 기존 보정값 유지 및 재생 경고를 조건으로 권고한다. 성능 수치는 공개 발화 검출에 한정한다. 수면 여부·화자·음성 출처 판별은 검증하지 않았다.

#### 평가 자료 및 판정

- [FSDD, Jakobovski 및 기여자, CC BY-SA 4.0](https://github.com/Jakobovski/free-spoken-digit-dataset)의 영어 숫자 0~9 각 녹음 번호 0을 사용했다. george·jackson 20건으로 조정하고 lucas·nicolas·theo·yweweler 40건으로 최종 평가했다. 8kHz를 선형 보간해 16kHz로 만들고 짝수는 RMS −20, 홀수는 −32dBFS로 맞췄다. 화자별 30초 트랙의 1초부터 3초마다 삽입하고 원본 파일 길이를 정답 구간으로 사용했다. 작은 음량은 모의 조건이다.
- 11번 Freesound 23개 전체로 회귀를 검사했다. 원본 설명상 [군중 음성](https://freesound.org/people/FillMat/sounds/384401/)과 [배경 대화](https://freesound.org/people/Breviceps/sounds/457043/)는 각각 12건·1건 감지됐다. 이 두 파일과 사람 소리가 섞일 수 있는 놀이터 592791을 제외한 20개(코골이·침구·기침·팬·빗소리 등)를 파일 설명 기준 비음성으로 집계했다.
- [frosthardr의 중얼거림·속삭임, CC0](https://freesound.org/people/frosthardr/sounds/346638/) 공개 미리듣기 44.5초에서 후보 16개 중 14개가 기준을 넘었다. 발화별 정답 구간이 없어 별도 관찰로 기록했다.
- [미 백악관 2011-07-02 연설 영상, 퍼블릭 도메인](https://commons.wikimedia.org/wiki/File:2011-07-02_President_Obama%27s_Weekly_Address.ogv) 20~200초를 모노 16kHz, RMS −25dBFS로 변환했다. 별도 사본에 최종 평가 발화 40개를 2초부터 4초 간격으로 더했다. 직접 합성한 입력이며 실제 스피커·마이크 경로는 후속 기기 확인 대상이다.

#### 결과

P90 −40dBFS, 기존 후보 추출 경로에서 새 구간과 겹치는 예측의 라벨별 최댓값을 사용했다. SELF-09의 구간 교집합/합집합 0.3 이상 일대일 대응 규칙을 적용했다. 조정 정밀도·재현율이 모두 같아 두 값 중 높은 0.5를 선택했다.

| 구분 | Speech 기준 | TP | FP | FN | 정밀도 | 재현율 |
|---|---:|---:|---:|---:|---:|---:|
| 조정 | 0.3 | 19 | 1 | 1 | 95.0% | 95.0% |
| 조정 | 0.5 | 19 | 1 | 1 | 95.0% | 95.0% |
| 조정 | 0.7 | 18 | 1 | 2 | 94.7% | 90.0% |
| 최종 | 0.5 | 37 | 1 | 3 | 97.4% | 92.5% |

- 작은 발화 18/20, 일반 발화 19/20 일치. 누락 3건 중 1건은 후보 자체가 없었다. 비음성 4,281.3초에서 음성 판정 0건(시간당 0건). 기존 scores.tsv의 후보 198개 시작·끝·코골이 점수 전부 일치, 코골이 의심 88건 유지.
- 영상 단독 180초에서 50건(단순 시간 환산 1,000건/시간)이 잠꼬대 의심으로 표시될 수 있다. 혼합 시 음성 후보 46건 중 추가 발화와 일치한 구간은 2/40(5%)이다. 긴 배경 발화와 합쳐질 수 있으며 일치 여부로 출처를 확정할 수 없다.

#### 재현 및 검증 기록

- 로컬 `app/build/self10/`에 준비 스크립트 prepare.cjs, 정답 truth.json, 입력 self10/ 및 결과 recheck.tsv를 보관했다. 빌드 정리 시 재생성이 필요하다. 원본 음원은 평가 전용이다.
- `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon` 후 앱·테스트 APK를 설치한다. 앱 전용 외부 파일 폴더 생성 후 `adb push app/build/self10/self10 /sdcard/Android/data/app.sleepmanager/files/`로 전송한다.
- `adb shell am instrument -w -e speechEvaluation true -e class app.sleepmanager.audio.SpeechEvaluationTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner` 실행 후 같은 기기 폴더의 speech.tsv를 정답과 비교한다. 파일 머리행은 프레임 수, 후보행의 시작·끝은 100ms 단위다.
- 첫 컴파일에서 timestampMs 접근을 기존 orElse 방식으로 수정했다. 전송 시 앱 폴더 미생성으로 실패해 테스트의 getExternalFilesDir 호출로 초기화한 후 재전송했다. 두 APK 빌드 성공, 31개 및 중얼거림 추가 32개 입력으로 각각 테스트 1개 통과, 공통 결과 일치. 에뮬레이터 종료. 전체 CI는 main 대상 PR 대기.

### SELF-11 실시간 음성 감지 및 시작 안내 · 2026-12-28

- 기존 녹음 흐름에서 YAMNet Snoring·Speech를 한 번에 읽고 후보별 최대 점수를 각각 집계한다. 코골이 0.5 이상을 우선하고 그 외 음성 0.5 이상은 잠꼬대 의심으로 분류한다. 기존 이벤트 유형·점수 필드에 판정 유형과 해당 점수를 기록한다. 통합 클립 선별은 SELF-15에서 연결한다.
- 준비 화면에 외부 기기 음성 안내를 추가했다. 시작 요청 시 기기 재생이 확인되면 ViewModel에서 보정값을 보관하고 경고를 표시한다. 취소·닫기는 요청을 해제하고 그대로 녹음은 마이크 권한을 다시 확인해 한 번만 시작한다. 재생 미감지·조회 실패 시 일반 시작한다.
- 선별 단위 테스트 17개 통과(분류 7, 클립 5, 시작 경고 3, 세션 2). 디버그 빌드 및 변경 코드 git diff --check 통과. 사용자 요청으로 에뮬레이터 검증 생략. 실제 미디어 재생과 경고 화면 동작은 기기 확인 대기, 전체 CI는 main 대상 PR 대기.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.ui.session.RecordingStartTest' --tests 'app.sleepmanager.domain.session.SessionControllerTest' :app:assembleDebug --offline --no-daemon`으로 수행한다.
- 기기 확인 시 음악이 계속 재생되는 상태에서 녹음 시작을 누른다. 경고에서 취소하면 준비 화면이 유지되고 다시 시작해 그대로 녹음을 누르면 녹음 한 건이 시작되어야 한다.

### SELF-12 중복 판정 및 오탐 처리 · 2026-12-28

- SELF-10의 recheck.tsv 369개 후보를 기존 기준으로 재집계했다. 코골이 88건, 음성 181건, 미분류 100건이다. 두 점수가 모두 0.5 이상인 유일한 후보는 458548.pcm의 22.8~25.8초였다. 최고점은 코골이 0.95703125, 음성 0.73828125로 975ms 차이가 났다. 발화별 정답이 없어 코골이 우선으로 한 건만 집계한다. 실제 환경의 오탐 감소량은 미측정이다.
- 시간순 입력에서 이미 분석한 창과 완료된 후보의 재전달을 건너뛴다. 뒤쪽 창의 새 구간에 예측이 없으면 앞선 점수만 남던 문제를 수정했다. 필수 점수가 유효하지 않거나 추론에 실패하면 해당 후보의 두 점수를 비우고 미분류로 처리한다. 다음 후보는 독립적으로 판정한다.
- 분류 10개, 후보 추출·흐름 6개, 클립 5개 총 21개 통과. 변경 코드 git diff --check 통과. 전체 CI는 main 대상 PR 대기.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.domain.detection.NoiseCandidateExtractorTest' --tests 'app.sleepmanager.audio.NoiseCandidateStreamTest' --offline --no-daemon`으로 수행한다.

### SELF-13 이벤트 저장 및 통계 · 2026-12-28

- Room 1→2에서 sessions에 음성 분석 활성화 여부와 시작 요청 시 재생 상태를 추가했다. 재생 확인·비활성·조회 불가를 구분한다. 구버전의 두 값은 미상(null)으로 두고 SELF-11에서 이미 저장한 잠꼬대 이벤트가 있으면 집계한다. 분석 여부가 불명확하고 음성 기록도 없는 경우 통계 미상과 새 세션의 0건을 구분한다.
- 기존 이벤트 저장·복구 경로를 재사용한다. 종료 결과와 상세 조회에서 코골이와 잠꼬대별로 중복을 제거하고 구간 합집합으로 지속시간을 계산한다. 두 유형 모두 유효 녹음 1시간부터 시간당 횟수를 제공한다. 화면 표시는 SELF-14에서 진행한다.
- 기존 Room 생성 스키마로 메모리 SQLite에서 실제 마이그레이션·복구 SQL을 실행해 과거 세션·이벤트·누락 구간 보존, 새 세션 중단 복구, 외래 키 무결성을 확인했다. 선별 단위 테스트 19개, 디버그·기기 테스트 APK 빌드 및 변경 코드 git diff --check 통과. Room 기기 테스트는 컴파일까지 완료했으며 실행과 전체 검증은 main 대상 PR CI 대기다.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.ui.session.RecordingStartTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon`으로 수행한다. 기기에서는 RecordingRepositoryTest의 migrationKeepsLegacyEventsAndUnknownPlayback과 persistenceRecoveryAndCascadeDeletion을 확인한다.

### SELF-14 결과 및 기록 상세 · 2026-12-28

- 녹음 종료와 기록 상세에서 같은 결과 화면을 사용한다. 코골이·잠꼬대 의심 횟수, 누적 지속시간과 시간당 횟수는 가용 폭과 글자 크기에 맞춰 두 열 또는 세로로 표시한다. 미분류 소음 수와 코골이 반복 간격은 별도로 표시한다.
- 잠꼬대 통계가 있는 기록에 음성 감지 안내를 표시하고 시작 시 재생이 확인된 경우에만 주의를 추가한다. 과거 음성 분석 정보와 이벤트가 모두 없으면 ‘분석하지 않음’으로 표시한다. 시간당 횟수는 새 기록의 유효 시간이 0이면 ‘계산 불가’, 1시간 미만이면 데이터 부족으로 안내한다. 과거 미분석 기록의 0초 표시는 기존 데이터 부족 문구를 사용한다.
- SessionResultTest 4개와 RecordingStatisticsTest 4개, 디버그 빌드 및 변경 코드 git diff --check 통과. 기기 화면 확인과 main 대상 PR 전체 CI는 대기한다.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' :app:assembleDebug --offline --no-daemon`으로 수행한다. 음악 재생 경고에서 그대로 녹음한 뒤 종료하고 기록 상세를 다시 열어 통계와 주의 문구가 일치하는지 확인한다.

### SELF-15 클립 유동 배분 및 추출 · 2026-12-28

- SELF-08의 단계별 저장 목표를 세션당 50개 유동 배분으로 갱신했다. 코골이 15개·잠꼬대 10개는 확보 가능한 만큼 우선 보호한다. 두 점수 중 높은 값이 0.4 이상 0.5 미만인 미분류 후보는 최대 5개까지 배정한다. 나머지는 누적 감지 비율로 나누며 반올림 동률은 코골이를 우선한다. 부족한 유형의 자리는 즉시 다른 유형에 배분한다.
- 코골이는 기존 유형별 기준으로 선별한다. 잠꼬대는 음성 점수, 겹침과 패딩을 뺀 최장 연속 음성 시간, 후보 길이 순으로 평가한다. 긴 소리는 최종 판정 유형의 최고점 창을 포함해 최대 10초를 추출한다. 교체 거절 시 기존 클립을 유지하며 100회 교체 시도 이후에는 최소 보장 부족분만 교체한다.
- 수신 성공 조건에서 한 유형 500회 감지 시 50개, 뒤늦게 다른 유형 3회 추가 시 47개·3개를 양방향으로 확인했다. 각각 100회 감지 시 코골이 28개·잠꼬대 22개, 미분류 5개 추가 시 25개·20개·5개를 확인했다.
- 단위 테스트 25개 및 변경 코드 공백 검사 통과. 전체 CI는 main 대상 PR 대기. 실제 서비스 연결과 파일 저장은 SELF-16, 화면 확인은 사용자 일괄 검증 대기다.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.domain.detection.ClipSelectorTest' --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.domain.detection.NoiseCandidateExtractorTest' --tests 'app.sleepmanager.audio.NoiseCandidateStreamTest' --offline --no-daemon`으로 수행한다.

### SELF-16 클립 저장 및 복구 · 2026-12-28

- 신규·기존 사용자 모두 선택 기록이 없으면 첫 녹음 전에 저장 여부를 묻는다. 닫으면 시작을 취소한다. 선택은 백업 제외 DataStore에 보관하고 홈에서 변경한다. 거부해도 감지와 통계를 제공한다.
- 저장을 켠 세션만 이벤트 반영 후 최대 2개 대기열을 통해 단일 작업자에서 클립을 선별·압축한다. AAC-LC 32kbps 모노 16kHz M4A, 각 10초·세션당 최대 50개다. 저장 실패·큐 초과는 누락 건수에 반영한다. 종료 시 5초 뒤 남은 작업을 취소한다.
- Room 2→3에서 설정·누락 수와 클립 테이블을 추가했다. 내부 noBackupFilesDir에서 임시 파일을 검증하고 DB 교체 성공 후 기존 파일을 제거한다. 세션 삭제 시 연결 파일도 정리한다. 개별 삭제는 저장소에 구현하고 SELF-17에서 화면에 연결한다.
- 종료 후 30일 경과 파일과 임시·고아 파일, 누락 연결은 앱 실행·기록 조회·녹음 시작 및 종료 시 정리한다. 전체 100MB에 임시 파일 여유 128KB를 포함하고 오래된 종료 세션의 클립부터 정리한다.
- 단위 테스트 20개와 디버그·기기 테스트 APK 빌드, 변경 코드 git diff --check 통과. 메모리 SQLite에서 실제 이전 SQL로 1→2→3, 기존 기록 보존, 중단 복구, 교체 실패 롤백, 세션 연쇄 삭제를 확인했다. Gradle 필터를 APK 작업 뒤에 둬 첫 실행이 실패했고 단위 테스트 작업 바로 뒤로 옮겨 통과했다.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.ui.session.RecordingStartTest' --tests 'app.sleepmanager.domain.detection.ClipSelectorTest' --tests 'app.sleepmanager.ui.session.ClipConsentTest' --tests 'app.sleepmanager.data.ClipStorageTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon`으로 수행한다. 첫 녹음에서 저장하지 않음을 선택하고 다음 시작 시 안내가 반복되지 않는지 확인한다. 홈에서 저장을 켜면 다음 녹음부터 적용된다. 화면은 사용자 일괄 확인 대기, 실제 AAC 인코딩 및 Room 기기 검증은 main 대상 PR CI 대기다.

### SELF-17 다시 듣기 · 2026-12-28

- 종료 결과와 기록 상세에 공통 클립 패널을 연결했다. 파일 존재 및 저장 크기를 확인한 클립을 발생 순서대로 표시하고 전체·코골이·잠꼬대·미분류 필터를 제공한다. 발생 경과 시각, 최대 dBFS, 이벤트 및 클립 길이를 표시한다.
- ViewModel의 재생 상태에서 단일 MediaPlayer의 재생·일시정지·위치 이동·오류를 관리한다. 오디오 포커스 손실, 화면 이탈·백그라운드 전환, 녹음 시작 및 파일 삭제 시 재생을 해제한다. 개별 삭제는 확인 후 파일과 연결 정보를 제거하며 이벤트 통계를 보존한다.
- 단위 테스트 11개 통과(통계 4, 결과·필터 5, 재생 상태 2). 디버그 및 기기 테스트 APK 빌드와 변경 코드 공백 검사 통과. 실제 재생·탐색·삭제·오류 화면의 기기 검증은 SELF-18에서 일괄 확인한다.
- 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' --tests 'app.sleepmanager.ui.session.ClipPlaybackStateTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon`으로 수행한다. 저장을 켜고 짧게 녹음한 뒤 결과와 기록 상세에서 필터, 재생·일시정지·탐색 및 개별 삭제 후 통계 유지 여부를 확인한다.

### SELF-18 통합 검증 및 SELF-08 완료 · 2026-12-28

- 사용자 요청에 따라 SELF-08 및 SELF-18을 완료 처리한다. 유동 배분, 저장 동의와 압축, 결과와 기록 상세, 필터·재생·삭제를 통합했다.
- 전체 단위 테스트 64개 실패 0, 디버그 및 기기 테스트 APK 빌드, git diff --check 통과. API 34 기존 기기 테스트 묶음 25개 보고 실패 0(별도 실행 인자가 필요한 시나리오는 가정 조건으로 건너뜀). 신규 ClipPlaybackIntegrationTest 1개 통과. AAC 저장 작업자, 필터, 재생·일시정지·위치 이동, 개별 삭제 후 통계 보존 및 파일 누락 오류를 확인했다.
- 최초 동의·미디어 경고 수락·취소를 검증할 RecordingStartIntegrationTest와 실제 분류 흐름 비교를 SpeechEvaluationTest에 추가했다. 최종 APK 빌드 성공 후 에뮬레이터 연결이 종료되어 추가 기기 테스트는 실행하지 못했다. 사용자 세션 종료 요청에 따라 재기동은 보류한다. 실제 야간 수면 검증과 main 대상 PR CI도 대기한다.
- 재검증은 .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon 실행 후 API 34 에뮬레이터에서 전체 기기 테스트 및 RecordingStartIntegrationTest를 실행한다. SpeechEvaluationTest는 기존 공개 평가 음원을 전송하고 speechEvaluation=true로 별도 실행한다.

### 15-01 코골이 의심 간격 표시 개선 · 2026-12-28

- 사용자 야간 테스트 기록: 유효 녹음 5시간 22분 31초, 처리 누락 0.0초 표시, 코골이 의심 151건, 잠꼬대 의심 28건, 미분류 소음 799건, 클립 50개. 시작 후 약 10분간 재생한 유튜브 영상 음성이 잠꼬대로 감지됐다는 피드백에 따라 15-01~07을 등록했다. 15번의 8시간 실기기 검증은 대기한다.
- 공통 결과 화면에서 평균 발생 간격, 평균 계산에 사용한 간격 수, 시작 시점 간 차이 및 누락 구간 제외 기준을 설명한다. 기존 통계 계산 경로와 XML 리소스, 기기 테스트의 문구 기대값을 확인했다. 단순 UI 문구 변경이므로 로컬 빌드·기기 테스트는 생략했으며 전체 검증은 main 대상 PR CI 대기다.

### 15-02 다시 듣기 2열 그리드 · 2026-12-28

- 기록 상세와 녹음 결과의 공통 클립 패널을 카드형 2열로 변경했다. 가용 폭과 글꼴 배율에 따라 1열로 전환하고, 발생 경과 시각을 HH:MM:SS로 축약했다. 기존 상위 스크롤과 필터·재생·탐색·삭제 확인 로직을 사용하며 삭제 아이콘에 접근성 설명을 적용했다.
- 앱 및 기기 테스트 Kotlin 컴파일 통과. 기존 Gradle 잠금 경로 C:\.gradle 접근 실패는 사용자 Gradle 캐시를 지정한 뒤 도구 승인으로 해결했다. 재검증: `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정). 기기에서 2열 배치와 필터·재생·삭제 확인 및 전체 PR CI는 대기한다.

### 15-03 소음 감지 및 클립 우선순위 개선 · 2026-12-28

- 조사 결과, P90 + 6dB를 넘겨 추출된 후보는 코골이·음성 점수 0.5 미만이면 모두 미분류 이벤트로 집계된다. 클립은 미분류 중 모델 점수 0.4 이상인 후보에 최대 5개를 할당하며 점수순으로 선별한다. 미분류 이벤트 및 저장 클립의 선별 기준에 추가 음량 조건이 없다.
- 사용자 의견에 따라 미분류 소음의 최대 음량이 보정 P90 + 20dB(최대 0dBFS) 이상이고 후보 길이가 500ms 이상인 경우에만 신규 이벤트와 클립 후보를 생성한다. 미분류 클립은 최대 5개까지 최대 음량순으로 선별하며 코골이·잠꼬대의 기존 0.5 모델 판정 기준과 세션당 50개 상한, 유형별 최소 보장·유동 배분을 유지했다.
- ClassifiedNoiseStreamTest 10개, ClipCaptureTest 7개, ClipSelectorTest 3개 모두 통과. 약한 소음·짧은 소음 제외, 경계값 포함, 코골이·음성 보존, 이벤트와 클립 일치, 큰 미분류 우선 선별·50개 상한을 검증했다. 디버그 APK 빌드 및 변경된 추적 코드 git diff --check 통과. 전체 PR CI 및 베개 옆 배치 실측은 대기한다.
- 재검증: `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.domain.detection.ClipSelectorTest' :app:assembleDebug --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정).

### 15-04 클립 번호 표시 · 2026-12-28

- Room 3→4 이전으로 클립 번호 열을 추가했다. 세션 종료·중단 복구 및 기존 DB 이전 시 최종 저장된 클립만 유형별 발생 순서대로 한 번 번호를 부여한다. 이후 필터·개별 삭제·기록 재조회에서 번호를 유지한다. 카드 제목과 삭제 확인창에 유형과 번호를 표시하며 기존 파일명·이벤트 연결을 유지한다.
- SQLite 메모리 DB에 실제 이전·번호 부여 SQL을 실행해 유형별 순서, 저장되지 않은 이벤트 제외, 삭제 후 번호 유지, 중단 세션 번호 부여를 확인했다. SessionResultTest 5개, ClipStorageTest 2개 및 디버그·기기 테스트 APK 빌드, 변경 추적 코드 git diff --check 통과. Room 기기 검증과 전체 PR CI는 대기한다.
- 재검증: `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.data.ClipStorageTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정). 기기에서 같은 유형의 첫 번째 클립을 삭제한 뒤 필터를 바꾸거나 기록을 다시 열어 남은 클립 번호가 유지되는지 확인한다.

### 15-05 기록 삭제 버튼 위치 개선 · 2026-12-28

- 기록 상세 제목을 상단에 고정하고 우측에 휴지통 아이콘과 삭제 텍스트 버튼을 배치했다. 기록 로딩·삭제 처리 중에는 버튼을 비활성화하고 삭제 실패 안내도 상단에 표시한다. 기존 삭제 확인·취소 흐름 및 목록 화면의 스크롤 구조를 사용한다.
- 앱과 기기 테스트 Kotlin 컴파일 및 변경 추적 코드 git diff --check 통과. 기존 기록 상세 기기 테스트를 상단 버튼의 스크롤 후 접근, 확인·취소 검증에 맞게 갱신했다. 기기 실행 및 전체 PR CI는 대기한다. 재검증: `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정).

### 15-06 세션 클립 총 용량 표시 · 2026-12-28

- 실제 재생 가능한 클립 목록의 저장 바이트를 결과 상태에서 합산하고 다시 듣기 제목 우측 상단에 총 용량을 작은 글씨로 표시한다. Android 표준 파일 크기 포맷으로 단위를 자동 결정하며, 유형 필터와 관계없이 모든 클립을 합산한다. 개별 삭제 후 결과 Flow 갱신 시 용량도 갱신한다.
- SessionResultTest 5개 통과(합산·삭제 후 잔여 용량·빈 목록 포함), 앱·기기 테스트 Kotlin 컴파일 및 변경 추적 코드 git diff --check 통과. ClipPlaybackIntegrationTest에 필터 변경 전후와 개별 삭제 후 표시 검증을 추가했다. 실제 KB·MB 화면 표시와 기기 테스트 실행 및 전체 PR CI는 대기한다. 재검증: `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' :app:compileDebugAndroidTestKotlin --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정).

### 15-07 장시간 연속 음성 제외 · 2026-12-28

- 조사 결과, 현재 기기 미디어 재생 상태는 녹음 시작 시에만 확인한다. 음성 점수와 연속 음성 길이는 소음 후보가 종료되면 초기화되고 이벤트 및 클립 후보가 즉시 저장 경로에 전달된다. 사용자 화면의 다시 듣기에는 6분 49초와 7분 55초 사이 약 66초 간격이 있어 연속 후보 길이만으로 영상 음성을 구분하기 어렵다.
- 사용자 합의 기준에 따라 녹음 중 기기 미디어 재생을 1초마다 확인하고, 재생 중 감지된 음성을 잠꼬대 집계·클립 저장에서 제외한다. 미디어 상태를 확인할 수 없는 음성은 짧은 공백을 이어 모델 음성 누적 10초 이상이면 최초 감지분부터 제외한다. 실제 입력에서 음성이 10초 미감지되면 초기화하고 이후 재생·음성에도 동일 기준을 적용한다. 입력 누락 시간은 무음으로 간주하지 않는다.
- 음성 후보는 판정 전 임시 보류한다. 최대 32개 클립을 메모리에 보류하며 순서대로 저장 작업자에 전달한다. 저장 작업자 대기열은 최대 34개, 세션 저장 상한은 기존 50개다. 보류 상한 때문에 정상 클립을 전달하지 못하면 기존 누락 수에 반영한다. 코골이 우선 판정 및 미분류 음량 기준을 유지한다. 신규 세션에 적용하며 마이크 입력으로 외부 영상과 실제 대화를 확정적으로 구분하기는 어렵다. 장시간 음성이 포함된 단일 소음 후보는 후보 단위로 보수적으로 제외한다.
- SpeechGroupGateTest 6개, ClassifiedNoiseStreamTest 10개, ClipCaptureTest 7개, NoiseCandidateStreamTest 2개, NoiseCandidateExtractorTest 4개, ClipSelectorTest 3개 통과. 미디어 재생 30분 후 재개, 누적 10초 경계, 10초 무음 초기화, 짧은 음성·코골이 보존, 누락 입력, 클립 순서 및 버퍼 상한을 합성 입력으로 검증했다. 디버그 APK 빌드·기기 테스트 Kotlin 컴파일 및 변경 추적 코드 git diff --check 통과. 실제 기기 미디어 재생·외부 영상 및 전체 PR CI, 15번 8시간 야간 검증은 대기한다.
- 재검증: `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.audio.SpeechGroupGateTest' --tests 'app.sleepmanager.audio.ClassifiedNoiseStreamTest' --tests 'app.sleepmanager.audio.ClipCaptureTest' --tests 'app.sleepmanager.audio.NoiseCandidateStreamTest' --tests 'app.sleepmanager.domain.detection.NoiseCandidateExtractorTest' --tests 'app.sleepmanager.domain.detection.ClipSelectorTest' :app:assembleDebug :app:compileDebugAndroidTestKotlin --offline --no-daemon` (사용자 Gradle 캐시 및 JDK 경로 지정).

### CI-FIX-01 계측 테스트 실패 수정 · 2026-12-28

- CI 스택에서 RecordingService.kt:150의 IO 모니터 발행 직후 Compose UI Test 1.10.4 기본 UnconfinedTestDispatcher가 작업 스레드에서 Recomposer까지 재개했다. 두 테스트 규칙에 StandardTestDispatcher를 지정해 Compose 메인 테스트 시계로 처리한다. 서비스 종료는 Main에서 캡처 종료를 기다린다. 버전 충돌이나 테스트 간 상태 간섭 근거는 발견되지 않았다.
- ClipPlaybackIntegrationTest.kt 기존 89행에서 playing이 true였다. 재생 시 슬라이더가 추가돼 버튼이 화면 아래로 이동했다. 앱 상태 대입을 바꿔도 단독 실패했고 일시정지 시 오디오 포커스 해제 로그가 없었다. 앱 변경을 되돌리고 버튼을 스크롤한 뒤 클릭해 통과했다. 삭제 후에는 목록과 삭제 작업 완료를 함께 확인한다.
- API 34에서 두 메서드 각각 통과. 재현은 아래 전체 계측 명령에 -Pandroid.testInstrumentationRunnerArguments.class=app.sleepmanager.service.RecordingServiceTest#appStopReleasesMicrophone 또는 app.sleepmanager.ui.session.ClipPlaybackIntegrationTest#storedClipsCanBeFilteredPlayedAndDeletedWithoutChangingStatistics 값을 지정한다.

### 15-08 기록 상세 다시 듣기 · 2026-12-28

- 기록 상세에 1열 목록과 원형 재생·일시정지 아이콘, 발생 시각·클립 길이, 회색 휴지통과 삭제 확인창을 적용했다. 녹음 결과는 기존 카드와 탐색 기능을 사용한다.
- 재검증 명령은 .\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.ClipPlaybackStateTest' --tests 'app.sleepmanager.ui.session.SessionResultTest' :app:assembleDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest --offline --no-daemon 이다.
- 두 작업 공통 결과는 단위 7개 및 APK 빌드 통과, API 34 XML 기준 계측 21개 통과·별도 인자 7개 건너뜀·실패 0개다. 필터·재개·종료 후 아이콘 복귀·삭제 취소와 확정·통계 보존을 검증했다. 실제 음질 청취는 대기하며 원격 CI 결과는 GIT-05에 기록한다.

### GIT-05 다시 듣기 개선 및 CI 수정 PR 병합 · 2026-12-28

- develop 커밋 a72d709 푸시 및 사용자 PR #2 병합 확인. main 병합 커밋은 7c9cfaa다.
- [PR Android CI #10](https://github.com/tekken5953/DreamManagerAndroid/actions/runs/52242824459) 및 [main Android CI #11](https://github.com/tekken5953/DreamManagerAndroid/actions/runs/52242841627) 모두 성공. 두 실행의 단위 테스트·디버그 및 계측 APK 빌드·API 34 기기 테스트·리포트 업로드 성공을 GitHub API로 확인했다.
- CI-FIX-01 및 15-08의 전체 CI 검증을 완료했다. 실기기 야간 검증과 15-09 이후 디자인 개선은 대기한다.

### 15-09 기록 상세 핵심 통계 중심 재배치 · 2026-12-28

- 기록 상세의 유효 녹음 시간을 크게 표시하고 코골이·잠꼬대 의심 횟수를 나란히 배치했다. 좁은 화면이나 큰 글자 설정에서는 세로 배치로 전환한다. 기존 음성 미분석 표시, 미디어 재생 경고 및 클립 저장 실패 안내를 제공한다.
- 총 경과 시간·누락 시간·누적 지속 시간·시간당 횟수·미분류 소음·평균 발생 간격을 기본 접힘 상태인 상세 통계에 배치했다. 펼치기 버튼은 요약 카드에 있어 클립 목록을 스크롤하기 전에 접근할 수 있다. 녹음 종료 결과는 기존 표시 흐름을 사용한다.
- RecordingStatisticsTest 4개, SessionResultTest 5개 통과. 앱 및 계측 테스트 Kotlin 컴파일 성공. 기존 기록 상세 테스트에 펼치기·접기 확인을 추가하고 다시 듣기 통합 테스트를 변경된 요약 화면과 연결했다. 기기 실행 및 main 대상 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-10 녹음 시작 전 화면 개선 · 2026-12-28

- 준비 화면에 휴대폰 배치 안내, 녹음 시작 버튼, 저장된 환경 기준 및 감지 소리 저장 상태를 표시한다. 최초 동의 전에는 시작 시 선택, 설정 처리 중에는 확인 중으로 표시하고 녹음 알림 권한 안내를 제공한다.
- 녹음 시작 후 타이머와 실시간 그래프를 표시한다. 기존 시작·권한·저장 동의·미디어 경고 처리 경로를 사용한다.
- 앱 및 계측 테스트 Kotlin 컴파일과 변경 코드 공백 검사 통과. RecordingStartIntegrationTest에 준비 화면의 안내, 그래프·타이머 미표시 및 저장 선택 후 상태 확인을 추가했다. 기기 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-11 녹음 중 화면 개선 · 2026-12-28

- 상단 조작 카드에 녹음 상태와 큰 경과 시간, 종료 버튼을 배치했다. 고정 폭 숫자를 사용하고 녹음 결과 정리 중에는 상태를 변경하면서 종료 버튼을 비활성화한다.
- 실시간 소리 크기 그래프는 조작 카드 아래에 배치하고 dBFS 설명을 제공한다. 미디어 재생 및 백그라운드 녹음 안내를 간소화했다.
- RecordingLevelScreenTest에 녹음 상태·타이머 갱신·종료 요청 및 정리 중 버튼 비활성화 검증을 추가했다. 앱 및 계측 테스트 Kotlin 컴파일·변경 코드 공백 검사 통과. 기기 실행 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-12 환경 설정 준비 화면 개선 · 2026-12-28

- 전체 설정 순서와 현재 단계를 상단에 표시했다. 마이크 확인은 선택임을 명시하고 3초 안에 손뼉을 치는 행동을 강조하며 측정에서 제외한다는 안내를 별도로 표시한다.
- 조용한 상태·선풍기 및 공조기·최종 취침 상태의 측정 방법을 간소화했다. 기기 사용 단계에 선택 표시를 붙이고 건너뛰기 버튼을 '사용하는 기기가 없어요'로 변경했다.
- 기존 ViewModel 측정·건너뛰기 경로 검토 및 앱·계측 테스트 Kotlin 컴파일과 변경 코드 공백 검사 통과. EnvironmentScreenTest에 순서 표시 및 선택 단계 안내 검증을 추가했다. 기기 실행 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-13 환경 측정 중 화면 개선 · 2026-12-28

- 수집한 PCM 프레임 수와 초당 프레임 수에 따라 남은 시간을 초 단위 올림으로 표시하고 진행 바를 유지한다. 마이크 확인 3초와 환경 측정 10초에 동일한 표시 방식을 적용했다.
- 각 단계에서 준비·측정 중·완료·오류 상태를 하나의 안내 카드에 배치한다. 시작 및 다음 단계 버튼과 진행 바는 같은 영역을 사용하고 취소·재측정은 보조 버튼으로 표시한다. 기존 오류·선택 단계·저장 경로를 검토했다.
- EnvironmentScreenTest에 3초·10초·1초 남음 및 취소 후 준비 상태 복귀 검증을 추가했다. 앱·계측 테스트 Kotlin 컴파일 및 변경 코드 공백 검사 통과. 기기 실행 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-14 환경 설정 완료 화면 개선 · 2026-12-28

- 상단에 측정 완료 메시지와 기준 저장 버튼을 배치했다. 저장 중에는 버튼을 비활성화하고 저장 성공 후 완료 메시지와 홈 이동 버튼을 표시한다. 저장 실패 시 오류 안내와 다시 저장하는 경로를 제공한다.
- 조용한 상태·선풍기 및 공조기·최종 취침 상태의 결과를 측정 완료 또는 건너뜀으로 요약한다. 중앙값·P90·감지 시작 및 종료 기준·dBFS 안내는 상세 측정값 펼침 영역에 표시한다.
- EnvironmentScreenTest의 기존 저장 실패·재시도·홈 이동 검증에 건너뜀과 상세 값 펼치기·접기, 저장 완료 메시지 확인을 추가했다. 앱·계측 테스트 Kotlin 컴파일 및 변경 코드 공백 검사 통과. 기기 실행 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-15 감지 소리 저장 안내 개선 · 2026-12-28

- 최초 녹음 및 홈의 저장 설정 창에서 미저장 시에도 감지·통계를 이용할 수 있다는 안내를 강조한다. 다시 듣기 기능, 주변 대화 포함 가능성, 기기 내부 보관·백업 제외, 최대 10초·50개·30일·100MB 조건, 홈에서 설정 변경 가능 안내를 짧게 배치했다. 작은 화면과 큰 글자 설정에서는 안내 내용을 스크롤할 수 있다.
- ClipConsentTest 2개, RecordingStartTest 3개 통과. 앱·계측 테스트 Kotlin 컴파일 및 변경 코드 공백 검사 통과. 기존 녹음 시작 통합 테스트에 안내 문구 확인을 추가했다. 기기 실행 및 전체 PR CI는 대기한다.
- 재검증 명령은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.ClipConsentTest' --tests 'app.sleepmanager.ui.session.RecordingStartTest' :app:compileDebugAndroidTestKotlin --offline --no-daemon` 이다.

### 15-16 디자인 통합 검증 · 2026-12-28

- API 34 Galaxy_S24 에뮬레이터에서 저장 안내, 환경 준비·실제 측정·선택 단계 건너뜀·저장·상세 값 확인, 녹음 준비·클립 미저장 녹음·종료·기록 상세·통계 펼치기를 직접 확인했다.
- 화면 검토에서 마이크 확인 단계의 선택 문구가 중간에서 줄바꿈되고 알림 권한 버튼이 주 조작 버튼과 같은 스타일로 표시되는 점을 확인했다. 선택 문구 줄바꿈을 명시하고 휴대폰 위치 안내를 간결하게 수정했으며, 녹음 화면의 알림 권한 버튼은 보조 버튼 스타일로 변경했다.
- 전체 단위 테스트 71개 통과, 디버그 및 계측 테스트 APK 빌드 성공, API 34 전체 계측 29개 중 22개 통과·조건부 7개 건너뜀·실패 0개. 화면 점검 수정 후에도 동일하게 통과했다. 기존 재생·일시정지·삭제·통계 보존 및 보정·녹음 시작·종료 경로를 검증했다.
- 재검증 명령은 `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:connectedDebugAndroidTest --offline --no-daemon` 이다. 에뮬레이터 종료 및 변경 코드 공백 확인 완료. main 대상 PR CI와 실기기 8시간 야간 검증은 대기한다.

### GIT-06 디자인 개선 develop 반영 · 2026-12-28

- 15-09~15-16 디자인 개선 및 검증 결과를 develop에 반영한다. 사용자 요청에 따라 main 대상 PR 생성·CI 검증·병합은 사용자가 진행한다.

### UI-01-01 녹음 종료 클립 목록 통합 · 2026-12-29

- 기록 상세에서만 1열 목록을 선택하던 분기를 제거해 녹음 직후에도 원형 재생·일시정지 버튼, 발생 시각·클립 길이, 회색 삭제 아이콘 및 삭제 확인창을 동일하게 표시한다. 결과 통계는 기존 구성을 유지한다.
- 기존 ClipPlaybackIntegrationTest의 결과 화면 경로를 RecordingScreen 완료 상태로 연결하고 양쪽의 아이콘 조작·재생 완료·삭제 취소 및 확인·통계 보존 검증을 통합했다.
- 사용자 Gradle 캐시 잠금 파일 접근 거부는 도구 승인으로 해결했다. `.\gradlew.bat :app:assembleDebug :app:compileDebugAndroidTestKotlin --offline --no-daemon` 성공 및 코드 공백 검사 통과. 기기 실행과 main 대상 PR CI는 대기한다.

### UI-01-02 결과 UI 공통 컴포넌트 재사용 · 2026-12-29

- 두 화면이 공유하는 ResultContent에서 통계 카드와 ClipPanel을 연결하도록 통합했다. 날짜·상태 표시, 클립 누락 안내, 코골이·잠꼬대의 화면 너비별 배치도 공통 컴포넌트를 사용한다. 녹음 직후 상세 통계 표시, 기록 상세 통계 접힘 상태, 삭제 중 클립 숨김, 다른 세션 로딩 처리를 유지한다.
- 기존 ClipPlaybackIntegrationTest가 두 실제 화면(RecordingScreen, RecordingHistoryScreen)을 사용하도록 변경했다. 앱·계측 테스트 Kotlin 컴파일 및 변경 코드 공백 검사 통과. 기기 실행과 main 대상 PR CI는 대기한다.
- 재검증: `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon`.

### UI-01-03 앱 내부 아이콘과 이미지 개선 · 2026-12-29

- 내부 아이콘 14종과 홈 일러스트, 녹음 화면의 음파와 그래프를 점검했다. 클립·기록 삭제 공용 휴지통을 둥근 윤곽선으로 바꾸고 기록·설정·음파·화살표 등 아이콘 총 10종과 홈 일러스트를 수정했다.
- 벡터 경로 미리보기와 사용 위치를 확인했다. `.\gradlew.bat :app:processDebugResources :app:compileDebugKotlin --offline --no-daemon` 및 리소스 공백 검사 통과. 기기 화면 확인과 main 대상 PR CI는 대기한다.

### UI-01-04 앱 로고 교체 및 미사용 이미지 정리 · 2026-12-29

- 네이비 배경에 초승달·별·음파를 배치했다. 일반·라운드·단색 아이콘이 전경 벡터를 공유한다. API 28 이상에서 anydpi XML이 우선하는 해상도별 PNG 10개와 미참조 시안 4개를 삭제했다. C 시안은 작업 전부터 삭제 상태였다.
- 원형·둥근 사각형 및 48px 단색 미리보기 확인. `.\gradlew.bat :app:assembleDebug --offline --no-daemon` 성공. aapt2로 APK 매니페스트와 두 아이콘 XML의 리소스 ID 일치 확인. 기기 런처 확인과 main 대상 PR CI는 대기한다.

### UI-01-05 홈·측정 아이콘과 녹음 기록 목록 개선 · 2026-12-29

- 환경 설정에 슬라이더, 감지 소리 저장에 북마크, 입력 확인·측정 취소에 X를 적용했다. 녹음 기록은 현지 시작 날짜로 묶고 카드에 시작 시각과 유효 녹음 시간을 표시한다. 1분 미만은 초로 표시하고 중단·오류 상태도 안내한다.
- RecordingHistoryScreenTest에 날짜 묶음·시작 시각·시간 표기 확인을 추가했다. `.\gradlew.bat :app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 및 변경 코드 공백 검사 통과. 기기 실행과 main 대상 PR CI는 대기한다.

### GIT-07 UI 개선 사항 develop 반영 · 2026-12-29

- UI-01-01~05 변경 45개 파일을 커밋(3c3b979)하고 origin/develop에 푸시했다. git diff --cached --check 통과 및 git ls-remote로 원격 커밋 일치를 확인했다. GitHub의 저장소 이전 안내에 따라 실제 원격 저장소는 DreamManagerAndroid다. main 대상 PR CI와 기기 검증은 대기한다.

### PLAN-16-1 수면 타임라인 카드 기획 · 2026-12-29

- UI 시안 — 녹음 결과와 기록 상세에서 통계 아래, 클립 목록 위에 공통 카드를 둔다. 기록 상세의 통계를 접어도 보인다. 기존 카드 여백과 본문 크기를 따르고, 왼쪽 점과 항목명에 맞춰 오른쪽 시각을 정렬한다. 점 색상은 녹음 primary, 코골이 tertiary, 음성 secondary를 쓴다.

~~~text
타임라인
● 녹음 시작             23:00
● 첫 코골이 의심        23:42
● 첫 음성 감지     다음 날 01:15
~~~

- 시각이 있는 행은 발생 순으로 배치한다. 분석했지만 감지가 없으면 아래에 ‘미감지’로 표시한다. 음성 분석을 끈 경우 ‘분석 꺼짐’, 분석 여부를 알 수 없고 음성 기록도 없는 경우 ‘기록 없음’으로 표시한다.
- 기능 개발 — RecordingDetail.result()에서 세션 시작 시각에 종류별 최초 이벤트의 시작 오프셋을 더해 화면 상태에 전달한다. 클립 저장 여부와 무관하다.
- 검토 — RecordingResultContent의 공통 배치와 색상, RecordingEntities 및 SessionUiState의 데이터 경로 확인. 기획 문서만 변경해 빌드·테스트 생략.

### PLAN-16-2 시간대별 코골이 그래프 기획 · 2026-12-29

녹음 결과와 기록 상세에서 타임라인 아래, 클립 목록 위에 같은 NightPanel을 둔다. 기록 상세의 통계를 접어도 그래프는 보인다.

~~~text
시간대별 코골이 의심

23시   ███           3회
       23:30부터
──── 다음 날 ───────────
00시   ███████       7회
01시   ███████████  11회
02시                 0회
03시   ██            2회
       일부 누락
04시                누락
       04:15까지
~~~

#### 뷰 구현 · UI-16-4

- 기존 카드의 안쪽 여백 18dp, 행 간격 10dp, 화면별 카드 간격 16dp(결과)·12dp(상세)를 유지한다. 제목은 titleMedium, 시각과 횟수는 bodyMedium, 보조 문구는 bodySmall을 쓴다.
- 왼쪽 시각과 오른쪽 횟수 열의 폭은 각 열에서 가장 긴 값에 맞춘다. 가운데 둥근 민트색(tertiary) 막대는 높이 8dp로, 최댓값에 비례해 그린다. 1회 이상인 최다 행은 동률까지 횟수를 굵게 강조한다. 큰 글씨로 공간이 좁으면 막대를 시각·횟수 아래로 옮긴다.
- 날짜가 바뀌면 첫 행 위에 ‘다음 날’ 구분선을 넣는다. 첫날 이후 두 번째 자정부터는 월·일을 쓴다. 정각을 벗어난 시작·종료 시각만 보조 문구로 표시한다. 한 시간대 안에서 끝나면 ‘23:10–23:45’처럼 합친다.
- 유효 녹음이 있고 감지가 없으면 막대 없이 ‘0회’를 표시한다. 전부 0회여도 시간 행을 유지하고 강조를 생략한다. 일부 누락은 관측 횟수 아래 ‘일부 누락’을 붙이고, 구간 전체가 빠졌다면 횟수 자리에 ‘누락’을 쓴다. 세션 전체에 유효 시간이 없으면 카드 본문에 ‘계산 불가’만 표시한다.

#### 집계 개발 · DOMAIN-16-8

- 세션 시작 시각과 경과 시간으로 녹음 범위를 정하고 현지 시각의 매 정각에서 나눈다. 각 구간은 시작을 포함하고 끝을 제외한다. 첫 구간과 마지막 구간은 실제 녹음 범위로 제한한다.
- RecordingStatistics의 유효 구간 선별과 중복 제거를 재사용한다. 코골이 의심 이벤트는 시작한 구간에 한 번만 센다. 기존 시간당 평균과 별도로 1시간 미만 녹음도 실제 횟수를 제공한다.
- 각 구간과 겹치는 누락 시간의 합집합으로 누락 여부를 판정한다. ViewModel은 시간 범위·횟수·누락 상태를 화면 상태로 전달한다. 뷰는 예시 데이터로 독립 구현할 수 있다.

검토 결과 — RecordingResultContent, NightPanel, Theme와 기존 집계 코드를 대조했다. 시안의 23:30~다음 날 04:15는 6개 행, 관측 합계 23회다. 23:59에 시작해 00:01에 끝난 이벤트는 23시 행에만, 00:00에 시작한 이벤트는 00시 행에만 포함한다. 문서 기획으로 빌드·테스트는 생략했다.

### UI-16-3 수면 타임라인 Compose 뷰 구현 · 2026-12-29

- RecordingTimelineCard에서 NightPanel과 테마 색상을 재사용하고, 항목별 점·왼쪽 제목·오른쪽 시각 및 상태를 표시한다. 정렬된 행을 입력받으며 예시 데이터는 Preview에서만 사용한다.
- 정상 감지, 미감지, 음성 분석 꺼짐, 이전 기록·큰 글씨 Preview 4종 구성. 결과·기록 상세에 실제 데이터 연결 및 Preview 렌더링 확인은 대기한다.
- 최초 Gradle 실행은 샌드박스의 C:\.gradle 잠금 폴더 생성 실패로 중단됐다. 사용자 Gradle 캐시를 사용해 재실행하고 StringRes 대상 경고 수정 후 `.\gradlew.bat :app:compileDebugKotlin --offline --no-daemon` 통과. 전체 CI 및 기기 검증은 대기한다.

### UI-16-4 시간대별 코골이 가로 그래프 구현 · 2026-12-29

- HourlySnoringCard에서 NightPanel, 민트색 8dp 막대, 가장 넓은 시각·횟수 열의 폭 측정 및 최다 횟수 강조를 적용했다. 좁은 화면에서 막대를 아래로 배치한다.
- 자정 경과와 부분·전체 누락, 전부 0회, 계산 불가, 큰 글씨 Preview 4종을 구성했다. 실제 집계 및 결과·기록 상세 연동은 후속 작업으로 대기한다.
- 사용자 Gradle 캐시를 사용한 `.\gradlew.bat :app:compileDebugKotlin --offline --no-daemon` 통과. Preview 실제 렌더링, 기기 확인 및 전체 CI는 미실행.

### DOMAIN-16-5 최초 감지 시각 계산 · 2026-12-29

- RecordingStatistics에서 기존 유효 이벤트 정렬·중복 제거 결과의 최초 코골이·음성 시작 오프셋을 산출한다. RecordingTimeline이 세션 시작 시각에 오프셋을 더하고 SessionResult가 화면 상태에 제공한다. 클립 저장 여부와 무관하다.
- 감지 기록이 있으면 이전 설정과 관계없이 표시하고, 미감지·분석 꺼짐·기록 없음 상태를 구분한다. 유효 녹음 시간이 없고 감지 기록도 없으면 기록 없음으로 처리한다.
- `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' --offline --no-daemon` 통과(11개). 자정 통과·정렬·중복·잘못된 길이·분석 설정·이전 기록 호환 확인. 실제 화면 연동 및 전체 CI는 대기한다.

### FIX-16-6 타임라인 항목 정리 · 2026-12-29

- 사용자 요청에 따라 타임라인 표시 항목을 녹음 시작, 첫 코골이 의심, 첫 음성 감지로 확정하고 기존 기획과 문자열 리소스 및 항목 정의를 정리했다.
- Kotlin 컴파일 및 SessionResultTest·RecordingStatisticsTest 11개 통과. 실제 화면 연동은 대기한다.

### DOMAIN-16-8 시간대별 코골이 횟수 집계 · 2026-12-29

- 기록 조회 시 기기 시간대의 정각과 오프셋 전환을 기준으로 나누고, 중복 제거한 코골이 시작 건수를 구간별로 집계한다. 누락 시간은 구간별 합집합으로 계산하며 경과 시간이 없으면 유효 시간과 누락 시간을 합산한다.
- 23:30~00:30 예시에서 자정을 걸친 이벤트는 23시, 정각 시작은 00시로 집계해 2회와 1회의 합계 3회를 확인했다. 부분 녹음·전체 누락·서머타임·과거 기록도 검증했다.
- `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' --tests 'app.sleepmanager.ui.session.SessionResultTest' --offline --no-daemon` 16개 통과. 그래프 연동과 main 대상 PR 전체 CI는 대기한다.

### UI-16-9 첫 감지 경과 시간 표시 · 2026-12-29

- 첫 감지 카드에서 코골이·잠꼬대 의심의 최초 이벤트 시작 오프셋을 경과 시간으로 강조하고, 실제 감지 시각을 보조 표시한다. 녹음 시작 행은 제거했다. 감지 순서대로 표시하며 미감지·분석 꺼짐·기록 없음 상태를 유지한다.
- 공통 ResultContent에 실제 SessionResult.timeline을 연결해 녹음 종료 결과와 기록 상세에서 표시한다. 기존 시간 표시 형식을 재사용해 1분 미만은 초, 1시간 이상은 시간·분으로 표시한다.
- Kotlin 컴파일 및 SessionResultTest·RecordingStatisticsTest 17개 통과. 자정 경과·1분 미만·1시간 이상·분석 설정 확인. 실제 화면 렌더링과 가로 그래프 연동은 대기한다.

### UI-16-10 시간대별 코골이 그래프 연동 · 2026-12-29

- ResultContent의 첫 감지 카드 아래에 snoringByHour를 연결했다. 정각·자정·이후 날짜·부분 녹음과 누락 상태를 집계값에 따라 표시하고, 반복되는 현지 시각에는 UTC 오프셋을 표시한다.
- Preview도 실제 집계 경로를 사용하도록 변경했다. 23:30~04:15 예시에는 3·7·11·0·2회 및 전체 누락 행이 포함된다.
- Kotlin 컴파일 및 SessionResultTest·RecordingStatisticsTest 17개 통과. 실제 화면 렌더링과 main 대상 PR 전체 CI는 대기한다.

### REVIEW-16-11 첫 감지·시간대별 그래프 통합 검증 · 2026-12-29

- 상세 통계와 그래프에서 겹친 누락 시간을 같은 합집합으로 계산하고, 정렬된 누락 구간을 순서대로 처리했다. 녹음 범위를 벗어난 음성 이벤트도 제외했다. 1초 미만 최초 감지는 ‘시작 직후’, 1분 미만 구간은 초 단위로 표시하고 양수 막대에 최소 폭을 적용했다.
- 단위 테스트 18개와 앱·기기 테스트 APK 빌드 통과. 재검증은 `.\gradlew.bat :app:testDebugUnitTest --tests 'app.sleepmanager.ui.session.SessionResultTest' --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon`으로 진행한다.
- API 34 에뮬레이터의 예시 기록에서 녹음 결과의 42초 후·1시간 15분 후, 자정 구분, 1회·2회 막대와 일부·전체 누락을 확인했다. 글씨 200%의 기록 상세에서 미감지·분석 꺼짐·0회·20초 구간 표시를 확인했다.
- 클립 테스트 2건이 필터 선택과 삭제 확인에서 실패했다. 클립 행으로 스크롤한 뒤 클릭 가능한 필터를 선택하고 대화상자 안의 삭제 버튼을 지정했다. 필터 적용 후 다른 유형이 사라지는 검증도 추가했다.
- 기기 테스트 APK 재빌드·설치 후 `adb shell am instrument -w -e class app.sleepmanager.ui.session.RecordingResultCardsTest,app.sleepmanager.ui.session.RecordingHistoryScreenTest,app.sleepmanager.ui.session.ClipPlaybackIntegrationTest app.sleepmanager.test/androidx.test.runner.AndroidJUnitRunner` 5개 통과. 에뮬레이터 종료 확인. main 대상 PR 전체 CI 대기.
### UI-16-12 첫 감지·시간대별 그래프 상세 통계 배치 · 2026-12-29

- 녹음 결과와 기록 상세 모두 요약 통계를 먼저 표시하고, 상세 통계 보기·접기에 기존 상세 통계와 첫 감지·시간대별 코골이 의심 카드를 연결했다. 세션별 기본 접힘 상태를 적용했다.
- 두 화면의 기존 기기 테스트에 초기 숨김·펼치기·접기 검증을 추가했다. `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 기본 Gradle 캐시 경로의 잠금 파일 생성 실패는 사용자 Gradle 캐시로 지정해 해결했다. 실제 기기 테스트 및 main 대상 PR CI는 대기한다.

### UI-16-13 다시 듣기 필터 탭 개선 · 2026-12-29

- 전체·미분류·코골이·잠꼬대 필터를 가로 스크롤 없이 배치하고 좁은 화면과 큰 글씨에서는 자동 줄바꿈을 적용했다. 클립 제목과 삭제 확인에는 기존 유형 이름을 유지한다.
- 기존 클립 통합 테스트의 필터 선택 문구를 변경하고 전체 필터 표시 검증을 추가했다. `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 실제 기기 화면과 main 대상 PR CI 검증은 대기한다.

### UI-16-14 시간대별 그래프 헤더 개선 · 2026-12-29

- 녹음 시작·종료 시각을 제목 우측에 HH:mm~HH:mm 형식으로 표시하고 첫·마지막 구간의 중복 시각 안내를 제거했다. 1분 미만은 초 단위 표시를 유지하고 공간이 부족하면 시간 범위를 제목 아래 우측에 표시한다.
- 기존 화면 테스트의 자정 경과·짧은 녹음 예상 문구를 갱신했다. `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 실제 기기 화면 검증 대기.

### UI-16-15 앱 다이얼로그 및 다시 듣기 목록 개선 · 2026-12-29

- 감지 소리 저장 선택·미디어 재생 경고·환경 설정 안내·기록 삭제·클립 삭제에 공통 NightDialog를 적용했다. 기존 테마 색상·아이콘·버튼을 재사용하고 삭제 강조, 긴 본문 스크롤, 기존 확인·취소 콜백을 유지했다.
- 다시 듣기 제목의 개수를 현재 필터의 표시 목록에서 계산한다. 통합 테스트에 전체·미분류·잠꼬대 선택과 삭제 이후 개수 확인을 추가했다. `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 실제 화면 및 main 대상 PR CI 검증 대기.

### UI-16-16 앱 런처 아이콘 여백 개선 · 2026-12-29

- [Android 적응형 아이콘 가이드](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive)의 크기 기준을 참고해 108dp 배경·뷰포트를 유지하고 내부 로고 벡터를 중심 기준 82% 크기로 축소했다. 일반·원형·단색 아이콘에 공통 적용한다.
- 원본 벡터 경로 동일 여부와 약 49dp 로고 크기를 확인했다. `:app:processDebugResources --offline --no-daemon` 통과. 실제 휴대폰 런처의 원형 마스크 적용 결과는 확인 대기.

### UI-16-17 메인 화면 제목 변경 · 2026-12-29

- 홈 화면 제목에 기존 `app_name` 리소스(수면 매니저)를 연결했다. 녹음 준비·진행 화면의 제목은 기존 `session_ready`를 사용한다. 관련 문자열과 호출 경로 확인 완료. 단순 문구 변경으로 빌드·테스트 실행 생략.

### ANALYSIS-17-01 상세 분석 통계 개선 · 2026-12-30

- 녹음 결과와 기록 상세 공통 화면에 코골이·잠꼬대의 유효 녹음 대비 시간 비율, 누적·평균·최장 지속 시간, 시간당 횟수, 평균 발생 간격을 표시한다. 누적 시간은 겹친 구간을 제외하고 평균 지속 시간은 개별 이벤트 길이의 평균을 사용한다. 기존 기록의 이벤트로 계산하며 분석 미실행과 미감지를 구분한다. 누락 시간은 발생 시 표시하고 간격 표본 개수는 숨긴다.
- 기본 Gradle 실행은 캐시 잠금 경로 권한 오류로 중단됐다. 사용자 Gradle 캐시와 JDK 경로를 지정하여 `:app:testDebugUnitTest --tests 'app.sleepmanager.domain.session.RecordingStatisticsTest' --tests 'app.sleepmanager.ui.session.SessionResultTest' :app:compileDebugAndroidTestKotlin --offline --no-daemon` 재실행 결과 단위 테스트 20개와 앱·기기 테스트 Kotlin 컴파일 통과. 실제 화면 및 main 대상 PR 전체 CI 검증 대기.

### UI-17-04 상세 분석 카드 디자인 적용 · 2026-12-30

- 첨부된 HTML 두 개와 시안을 참고해 공통 결과·기록 상세 화면에 총 경과 시간 및 요약 타일, 코골이·잠꼬대 개별 펼치기 카드, 비율 막대, 2열 통계, 미분류 소음과 간격 안내 카드를 적용했다. 전체 상세 통계 버튼은 첫 감지 및 시간대별 그래프를 포함한 하위 통계를 제어하며 두 기존 카드에는 제목 아이콘만 추가했다. 유효 시간 차이와 미감지·분석 미실행, 기존 횟수 정보를 유지하고 큰 글씨에서 타일을 세로 배치한다.
- 기존 화면 테스트의 접근성 조회와 개별 펼치기·접기 검증을 갱신했다. 사용자 Gradle 캐시/JDK 경로를 사용한 `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 최종 재실행 및 `git diff --check` 통과. 실제 화면과 기기 테스트 실행 및 main 대상 PR CI 확인 대기.

### UI-17-05 상세 통계 조작 및 안내 개선 · 2026-12-30

- 기존 셰브론 아이콘으로 전체·개별 상세 통계 버튼을 통일했다. 하단의 평균 발생 간격 안내 카드를 제거하고 개별 카드를 펼쳤을 때 16dp 정보 아이콘(48dp 터치 영역)과 공통 NightDialog로 설명을 제공한다. 화면 테스트에는 접힘 상태에서 버튼·설명이 숨겨지고 안내를 열고 닫는 동작을 확인하는 항목을 반영했다.
- 사용자 Gradle 캐시/JDK 경로를 사용한 `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 및 `git diff --check` 통과. 실제 화면 및 기기 테스트 실행은 대기.

### UI-17-06 다시 듣기 제목 아이콘 추가 · 2026-12-30

- 공통 ClipPanel 제목 왼쪽에 기존 재생 아이콘(20dp, 민트 강조색)을 추가했다. `:app:compileDebugKotlin --offline --no-daemon` 통과. 실제 화면 확인 대기.

### NOTI-01 접힌 녹음 알림 종료 버튼 · 2026-12-30

- 접힌 알림의 48dp 커스텀 레이아웃에 녹음 상태와 종료 버튼을 표시하며 기존 중지 PendingIntent를 연결했다. 펼친 알림은 시스템 종료 액션을 사용한다. `:app:assembleDebug :app:compileDebugAndroidTestKotlin` 및 `:app:assembleDebugAndroidTest` 통과(사용자 Gradle 캐시·JDK 경로, `--offline --no-daemon`).
- Galaxy S24(API 37)에 APK를 설치하고 `RecordingServiceTest#notificationStopAndDuplicateStop` 실행을 시도했다. 기기가 잠긴 상태여서 Compose 화면을 찾지 못하고 녹음 시작 전 실패했다. 사용자 요청으로 기기 재검증은 추후 진행하며 main 대상 PR CI도 대기 중이다.

### NOTI-02 녹음 종료 아이콘 버튼 · 2026-12-30

- 접힌 알림의 종료 텍스트 버튼을 연한 분홍색 원형 배경(40dp)과 기존 정지 아이콘(빨간색)으로 변경했다. 48dp 터치 영역, 녹음 종료 접근성 라벨 및 기존 PendingIntent를 유지하고 계측 테스트의 버튼 조회를 갱신했다. `:app:processDebugResources :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 실제 알림창 표시 확인 대기.

### RESULT-01 녹음 결과 삭제 및 알림 종료 이동 · 2026-12-30

- 결과 화면의 고정 제목 우측에 기록 삭제 버튼 및 확인창을 연결했다. 기존 저장소로 해당 세션과 연관 감지 정보 및 클립을 삭제하고 완료 상태를 초기화해 이전 화면으로 이동한다.
- 접힌 알림과 펼친 알림의 종료 버튼을 MainActivity를 직접 여는 PendingIntent로 변경했다. 세션별 일회용 토큰을 확인한 후 기존 서비스 종료 명령을 전달하고 저장된 결과 화면을 표시한다. 중복 종료도 검증 대상에 포함했다.
- `:app:testDebugUnitTest --tests app.sleepmanager.domain.session.SessionControllerTest :app:assembleDebug :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과(단위 테스트 3개). `git diff --check` 통과. 기기 테스트에서 결과 세션 삭제·취소·DB 확인과 알림 종료 후 MainActivity 결과 화면 확인을 추가했다. 실제 기기 실행 및 main 대상 PR 전체 CI 대기.

### UI-18-01 녹음 준비 화면 및 공통 타이틀 개선 · 2026-12-30

- 첨부 HTML과 화면 시안을 기준으로 휴대폰 배치 안내, 녹음 시작 버튼, 감지 시작·종료 보정값 두 칸, 감지 소리 저장 상태 배지, 미디어 감지 안내 카드를 Compose로 구현했다. 실제 보정값과 저장 설정을 연결했다.
- 공통 NightHeading을 20sp 제목, 원형 뒤로가기 버튼(40dp 표시·48dp 터치 영역), 상단 인디고 배경과 하단 구분선으로 변경했다. 홈·권한·환경 설정·녹음·결과·기록 목록 및 상세·앱 정보에서 스크롤 영역 위에 고정했다.
- `:app:compileDebugKotlin :app:compileDebugAndroidTestKotlin --offline --no-daemon` 통과. 녹음 시작 통합 테스트의 보정값·저장 상태 확인 항목을 갱신했다. 실제 기기 화면 확인 대기.

### CI-FIX Android CI 실패 수정 · 2026-12-30

- `EnvironmentScreenTest#recoversFromInputErrorsAndCompletesWithOptionalStageSkipped`에서 고정 제목 뒤로가기 버튼의 스크롤 부모가 없어 실패했다. 스크롤 호출을 제거하고 버튼 클릭 및 닫기 횟수 검증을 유지했다.
- `RecordingServiceTest#notificationStopAndDuplicateStop`은 서비스 종료 확인 후 결과 화면 조회에서 10초 타임아웃이 발생했다. MainActivity 복귀와 Compose 결과 제목 표시를 개별 검증하도록 수정했다. 종료·저장·중복 종료 검증을 유지했다. 실제 타임아웃 원인 및 해결 여부는 기기 실행에서 확인해야 한다.
- 사용자 Gradle 캐시 잠금 파일 접근 오류는 정식 도구 승인으로 해결했다. `:app:testDebugUnitTest --tests app.sleepmanager.domain.session.SessionControllerTest :app:assembleDebug :app:assembleDebugAndroidTest --offline --no-daemon` 통과(단위 테스트 3개). 사용자 요청에 따라 로컬 기기 실행은 생략했으며 main 대상 PR CI에서 두 테스트의 통과 여부를 확인한다.

### GIT-08 CI 실패 수정 develop 반영 · 2026-12-30

- CI-FIX 계측 테스트 2개 및 진행 기록을 develop에 반영한다. 기존 로컬 IDE 설정은 커밋 대상에서 제외한다. main 대상 PR CI에서 기기 테스트를 재검증한다.

### PLAN-19-01 주간·월간 통계 개발 기획 · 2026-12-31

- [통계 기획안](./STATISTICS_PLAN.md)에 주간·월간 시안, 날짜 선택 시 기간 누적 시간 유지, 세션별 1시간 기준, 비교·제외·이전 기록 처리와 검증 예시를 정리했다. 개발 및 검증 작업 8개를 미착수로 등록했다.
- 기존 Room·통계·화면 이동 경로와 대조하고 표 5개, 진행표 작업 ID 9개 및 문서 링크를 확인했다. 문서 검토 완료. 빌드·단위 테스트·기기 검증은 구현 단계에서 진행한다.

### DOMAIN-19-02 통계 기간 및 대상 선정 · 2026-12-31

- STATISTICS_PLAN.md 기준 주·월 기간, 진행 중 동일 요일·일자까지의 비교 기간, 현지 자정 조회 범위와 시작일 귀속, 완료 세션별 유효 1시간 기준 및 날짜 상태를 구현했다. 저장 상태는 후속 데이터 연결 시 COMPLETED 여부로 전달하며 짧은 완료 기록과 기타 제외 기록을 각각 유지한다.
- StatisticsPeriodTest 5건 통과. 연말·윤년·월말·전월 말일 제한·현지 자정·서머타임·59분 59.9초·60분·다중 세션·제외 상태 검증. 기본 Gradle 캐시 잠금 경로 오류는 사용자 Gradle 캐시를 지정해 해결했다. Kotlin copy 가시성 경고 수정 후 재검증 통과. `:app:testDebugUnitTest --tests 'app.sleepmanager.domain.session.StatisticsPeriodTest' --offline --no-daemon --max-workers=2` 실행. 전체 CI는 main 대상 PR에서 검증 대기.

### DOMAIN-19-03 일별·기간별 통계 및 증감 · 2026-12-31

- [통계 기획안](./STATISTICS_PLAN.md)에 따라 세션·유형별 중복 제거와 구간 합집합을 적용하고 일별·기간별 합계, 유효 시간 기준 비율·시간당 횟수 및 이전 기간 대비 증감을 계산했다. 잠꼬대는 음성 분석을 켰거나 음성 이벤트가 있는 세션만 집계한다. 경과 시간이 없는 이전 기록은 유효 시간과 누락 구간 합집합으로 종료 경계를 복원한다.
- 로컬 `:app:testDebugUnitTest`에서 PeriodStatisticsTest 8건, StatisticsPeriodTest 5건, RecordingStatisticsTest 12건, SessionResultTest 8건 모두 통과. 기획 예시 8시간·20건·누적 18분·시간당 2.5건·3.75%, 0건과 분석 미확인, 연도 경계의 월간 증감을 확인했다. 전체 CI는 main 대상 PR에서 검증 대기.

### DATA-19-04 통계용 기간 조회 · 2026-12-31

- STATISTICS_PLAN.md 기준 현재·비교 기간의 현지 자정 경계를 적용한 Room 트랜잭션 Flow를 추가했다. 세션·이벤트·누락 구간 변경을 함께 관찰하고 도메인 집계 입력으로 변환한다. 기존 DB 스키마 사용.
- StatisticsRecordsTest 1건, PeriodStatisticsTest 8건, StatisticsPeriodTest 5건 통과. `:app:assembleDebug :app:assembleDebugAndroidTest` 통과. API 34 에뮬레이터 StatisticsRepositoryTest 1건 통과(빈 기간, 기간 경계, 이벤트 0건, 이전 기록, 삭제 후 재조회). 전체 CI는 main 대상 PR에서 검증 대기.

### VM-19-05 통계 화면 상태 관리 · 2026-12-31

- [통계 기획안](./STATISTICS_PLAN.md)에 따라 StatisticsViewModel에서 조회와 백그라운드 집계를 연결했다. StateFlow로 기간·지표·선택일과 조회 결과를 제공하며 SavedStateHandle로 선택 상태를 복원한다. 자정에 현재 주·월은 오늘을 따라가고 과거 기간은 유지한다.
- 로컬 `:app:testDebugUnitTest`에서 StatisticsViewModelTest 9건, StatisticsPeriodTest 5건, PeriodStatisticsTest 8건, StatisticsRecordsTest 1건 통과. 빠른 전환과 취소, 재시도, 삭제·빈 상태, 복원, 자정과 재구독 시 시간대 변경을 확인했다. 전체 CI는 main 대상 PR에서 검증 대기.

### UI-19-06 통계 화면 및 안내 · 2026-12-31

- STATISTICS_PLAN.md와 사용자 제공 v2.html(월간), stitch_ui_2.zip의 화면 4개를 대조해 Compose 상단 탐색, 네 카드, 선택 날짜 카드, 중립 증감, 범례, 빈 상태 및 집계 안내를 구현했다. 기존 다크 테마를 적용하고 큰 글꼴에서 요약 열을 세로로 배치한다.
- 주간·월간·빈 화면·짧은 기록·이전 기록·큰 글꼴 Preview 6개를 추가하고 `:app:compileDebugKotlin --offline --no-daemon --max-workers=2` 통과. 시안과 코드 구조 대조 완료. 실제 Preview 렌더링 및 기기 화면 대조는 미실행이며 그래프와 화면 이동 연결은 UI-19-07, NAV-19-08에서 진행한다.

### UI-19-07 주간·월간 그래프 및 날짜 선택 · 2026-12-31

- STATISTICS_PLAN.md와 제공 시안에 맞춰 네 그래프의 공통 축·날짜 위치, 단위별 최대 눈금, 결측 상태·0건·미래 날짜, 코골이 지표 전환을 구현했다. 탭과 가로 드래그로 선택하고 드래그 중에는 강조와 일별 값만 갱신한다. 접근성 날짜 이동 및 취소, 선택 카드 추가·해제 시 목록 위치 유지도 적용했다.
- 로컬 `:app:testDebugUnitTest`에서 StatisticsGraphTest 4건, StatisticsViewModelTest 9건 모두 통과. 기기 테스트의 CustomActions 호출 컴파일 오류는 SemanticsActions 속성을 직접 조회하도록 수정해 해결했다. `:app:assembleDebug :app:assembleDebugAndroidTest` 통과. API 34 에뮬레이터 StatisticsGraphInteractionTest 3건 통과(탭·드래그·취소·접근성, 세로 스크롤, 전체 화면 위치·기간 합계 유지). 전체 CI 및 시안과 실제 화면의 시각적 대조는 후속 통합 검증에서 진행한다.

### NAV-19-08 통계 진입 및 기록 연동 · 2026-12-31

- STATISTICS_PLAN.md 기준 홈의 녹음 기록 아래 통계 버튼을 추가하고 Activity 범위 StatisticsViewModel을 연결했다. 유효 단건은 기존 상세, 복수는 선택일 목록, 짧은 세션은 제외 목록으로 이동한다. 목록·상세 뒤로 가기와 삭제 후 복귀, 보정 확인 및 수면 녹음 준비 진입을 연결했으며 재조회 동안 통계 스크롤 상태를 유지한다.
- 로컬 `:app:testDebugUnitTest`에서 StatisticsViewModelTest 9건, StatisticsGraphTest 4건, RecordingStartTest 3건, SessionResultTest 8건 통과. `:app:assembleDebug :app:assembleDebugAndroidTest` 통과. API 34 에뮬레이터 StatisticsNavigationTest 2건, RecordingHistoryScreenTest 1건, StatisticsGraphInteractionTest 3건, RecordingStartIntegrationTest 1건 통과. 전체 CI와 시안별 실제 화면 대조는 REVIEW-19-09에서 검증 대기.

### REVIEW-19-09 주간·월간 통계 통합 검증 · 2026-12-31

- 제공된 v2.html 및 stitch_ui_2.zip 화면 4종과 API 34의 주간·월간·선택·빈 화면·짧은 기록·320dp/글꼴 1.8배 렌더링을 대조했다. 좁은 화면의 기간 탐색 줄바꿈, 요약 및 누적 시간 문구, 그래프 안내 공간과 범례를 수정했다. 최종 캡처 12개는 빌드 폴더에 보관했다.
- 로컬 `:app:assembleDebug :app:assembleDebugAndroidTest` 통과. StatisticsReviewTest 4건, StatisticsNavigationTest 2건, StatisticsGraphInteractionTest 3건 모두 통과. 실제 가로·세로 회전 후 선택일과 기록 이동 복원도 재검증 통과. 테스트의 Offset import 누락은 추가 후 해결했다. 에뮬레이터 종료. main 대상 PR Android CI 검증 대기.
- PR #5 Android CI [첫 실행 52959738522](https://github.com/tekken5953/DreamManagerAndroid/actions/runs/52959738522)는 전체 단위 테스트·APK 빌드 통과 후 기존 PcmCaptureTest에서 OS의 마이크 입력 차단 오류로 실패했다. 테스트가 전경 Activity 없이 마이크를 열던 조건을 MainActivity 전경 상태로 수정했다. 프레임 크기·dBFS·동일 객체 재수집 검증과 제품 코드의 입력 차단 검사는 유지했다. `:app:compileDebugAndroidTestKotlin` 통과, PR CI 재검증 예정.
