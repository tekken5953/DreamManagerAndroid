# 작업 결과와 문제 기록

진행 상태는 [PROGRESS.md](./PROGRESS.md)에서 관리한다. 여기는 작업 ID별 검증 결과와 발생한 문제를 날짜와 함께 짧게 기록한다.

## 01 — VS Code 개발 환경 조사

2026-12-22: VS Code CLI, JDK 25.0.3, SDK 37.0, adb 37.0.0 확인. 조사 당시 연결 기기 0대, Git main 첫 커밋 전. Gradle 9.5.0·AGP 9.3.3·Kotlin Compose 2.2.10·Compose BOM 2026.02.01 설정 확인. 초기 지원 제안: Android 9(API 28)+, 알림·마이크는 API 33·34+에서도 검증.

## 02 — Kotlin·Compose 프로젝트 구성

2026-12-22: Wrapper 디버그 빌드 성공. Galaxy_S24_API_34에서 앱 실행 및 첫 화면의 Hello Android! 문구 확인. 앱 코드 변경 없음.

### VS Code 내장 JRE에 jlink가 없어 디버그 빌드 실패

- 발생일: 2026-12-22
- 상태: 해결 — 전체 JDK 25를 지정한 재빌드 성공. 기본 빌드 호출이 자동으로 해당 JDK를 선택하도록 설정을 변경하지는 않았다.
- 원인: Gradle이 VS Code Java 확장의 내장 JRE를 선택했다. 해당 JRE에 `jlink.exe`가 없어 Android SDK 37의 `JdkImageTransform`이 실패했다.
- 해결: `JAVA_HOME`이 `bin/jlink.exe`가 있는 전체 JDK 25를 가리키는지 확인한다. PowerShell에서 JDK 자동 탐색과 기존 Gradle 데몬 재사용을 끄고 빌드한다.

~~~powershell
$env:GRADLE_OPTS = "$env:GRADLE_OPTS -Dorg.gradle.java.installations.auto-detect=false"
.\gradlew.bat :app:assembleDebug --no-daemon -Dorg.gradle.java.installations.auto-detect=false "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"
~~~

## 03 — MVVM과 세션 상태 정의

2026-12-22: `:app:testDebugUnitTest` 및 `:app:assembleDebug` 통과. 세션 상태 전이, 중복 시작·중지 방지, 오류 후 재시도를 단위 테스트로 확인했다. Galaxy_S24_API_34에서 세션을 시작한 뒤 세로에서 가로로 회전해 진행 상태와 시작 버튼 비활성화가 유지됨을 확인했다. 실제 마이크 입력은 연결하지 않았다.

첫 빌드는 Windows PowerShell이 따옴표 없는 `-Dorg.gradle.java.installations.auto-detect=false`를 분리해 Gradle이 이를 작업 이름으로 해석하며 실패했다. `-D` 옵션 전체를 따옴표로 묶어 해결했다.

~~~powershell
$env:GRADLE_OPTS = "$env:GRADLE_OPTS -Dorg.gradle.java.installations.auto-detect=false"
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon "-Dorg.gradle.java.installations.auto-detect=false" "-Dorg.gradle.java.installations.paths=$env:JAVA_HOME"
~~~

## 04 — 마이크·알림 권한 안내

2026-12-22: `:app:testDebugUnitTest` 및 `:app:assembleDebug` 통과. Galaxy_S24_API_34에서 두 권한의 거부·재요청·허용을 확인했다. 마이크 거부는 세션 시작을 막고, 알림 거부는 시작을 막지 않는다. 마이크 재요청이 차단된 경우 앱 설정이 열리고, 권한을 허용한 뒤 복귀하면 시작 버튼이 활성화되는 것을 확인했다. 실제 녹음은 연결하지 않았다.
## 05 — PCM 캡처와 음량 계산

2026-12-22: 16kHz·16비트 모노 입력을 기본으로 사용하고 100ms마다 RMS 기반 dBFS를 계산한다. `:app:testDebugUnitTest`, `:app:assembleDebug`, `:app:assembleDebugAndroidTest` 통과. 무음 -120 dBFS, 반진폭 약 -6.02 dBFS, 음의 최대 진폭 0 dBFS를 확인했다. Galaxy_S24_API_34에서 `PcmCaptureTest`를 실행해 1,600샘플씩 읽고 수집 종료 후 다시 열리는 것을 확인했다. 물리 마이크 품질과 UI 연결은 이번 검증에 포함하지 않았다.

## 06 — 단계별 환경 측정 UI

2026-12-22: 단위 테스트, 디버그 빌드, 기기 테스트 APK 빌드 통과. Galaxy_S24_API_34에서 실제 앱의 조용한 단계 10초 측정 완료를 확인했다. Compose 화면 테스트에서 테스트 입력으로 무신호·읽기 오류 안내, 재측정 결과 반영, 장비 단계 건너뛰기, 최종 완료, 마이크 반응 확인값 제외를 검증했다. PCM 기기 테스트도 통과했다. 실제 취침 환경의 음향 품질과 측정 기준 계산·저장은 이번 범위에 포함하지 않았다.

## 07 — 보정값 계산과 설정 저장

2026-12-22: 단위 테스트, 디버그 빌드, 기기 테스트 APK 빌드 통과. 고정 표본에서 중앙값 −46.0·P90 −42.8·시작 −36.8·종료 −39.8 dBFS를 확인했다. 초기 품질 기준은 포화 샘플 1% 이상 또는 P90−P10 차이 12 dB 초과다. Galaxy_S24_API_34 검증에서 시작 기준이 0 dBFS 이상일 때 기존 보정값이 유지됐고, 정상 보정값을 확인 후 저장하자 앱 프로세스 재실행 뒤에도 시작 −34.0·종료 −37.0 dBFS가 표시됐다. 화면·PCM 기기 테스트 2개 통과. 검증용 입력을 사용했으며 물리 환경의 적절한 기준과 입력 장치별 품질은 별도 확인이 필요하다.
