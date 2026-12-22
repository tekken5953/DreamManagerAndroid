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
