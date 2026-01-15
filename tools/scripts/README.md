# 🔧 BuildPali 스크립트

프로젝트 관리를 위한 유틸리티 스크립트 모음입니다.

## 📋 사용 가능한 스크립트

### 테스트 및 실행

#### `test_minecraft.bat` / `test_minecraft.sh`
마인크래프트 개발 환경에서 모드를 빌드하고 실행합니다.

**사용법:**
```bash
# Windows
scripts\test_minecraft.bat

# 또는 루트에서
test.bat

# Linux/Mac
./scripts/test_minecraft.sh

# 또는 루트에서
./test.sh
```

**동작:**
1. 프로젝트 빌드 (`:core:mod-fabric-1_21_1:runClient`)
2. Minecraft 1.21.1 + Fabric 실행
3. 모드 자동 로드

**요구사항:**
- Java 21
- Gradle 8.8+
- Minecraft 1.21.1
- Fabric Loader

### 설치

#### `install_mod.bat` / `install_mod.sh`
빌드된 모드를 로컬 마인크래프트 설치에 복사합니다.

**사용법:**
```bash
# Windows
scripts\install_mod.bat

# 또는 루트에서
install.bat

# Linux/Mac
./scripts/install_mod.sh

# 또는 루트에서
./install.sh
```

**동작:**
1. 모드 빌드 (`:core:mod-fabric-1_21_1:build`)
2. JAR 파일 찾기
3. `%APPDATA%\.minecraft\mods` (Windows) 또는 `~/.minecraft/mods` (Linux/Mac)에 복사

**설치 위치:**
- **Windows**: `%APPDATA%\.minecraft\mods`
- **Linux**: `~/.minecraft/mods`
- **macOS**: `~/Library/Application Support/minecraft/mods`

### 테스트

#### `run_tests.bat` / `run_tests.sh`
프로젝트의 모든 단위 테스트를 실행합니다.

**사용법:**
**사용법:**
```bash
# Windows
tools\scripts\run_tests.bat

# Linux/Mac
./tools/scripts/run_tests.sh
```

**동작:**
1. `:api:test` - API 모듈 테스트
2. `:core:logic:test` - Logic 모듈 테스트
3. 테스트 결과 리포트 생성

## 🚀 빠른 사용 가이드

### 처음 시작하기

1. **프로젝트 클론**
   ```bash
   git clone https://github.com/your-repo/buildpali.git
   cd buildpali
   ```

2. **첫 빌드 및 테스트**
   ```bash
   # Windows
   test.bat
   
   # Linux/Mac
   ./test.sh
   ```

3. **게임에서 테스트**
   - 마인크래프트 실행 대기
   - `/bp info` 명령어로 모드 확인

### 개발 워크플로우

1. **코드 수정**
   ```bash
   # 원하는 파일 편집
   vim core/mod-fabric-1_21_1/src/main/java/...
   ```

2. **빠른 테스트**
   ```bash
   # 자동 빌드 + 실행
   test.bat  # 또는 ./test.sh
   ```

3. **단위 테스트**
   ```bash
   # 로직 테스트만
   ./gradlew :core:logic:test
   
   # 또는 모든 테스트
   tools/scripts/run_tests.bat
   ```

4. **프로덕션 빌드**
   ```bash
   ./gradlew build
   ```

5. **설치 및 배포**
   ```bash
   install.bat  # 또는 ./install.sh
   ```

## 🛠️ 고급 사용법

### 특정 모듈만 빌드

```bash
# API 모듈만
./gradlew :api:build

# Logic 모듈만
./gradlew :core:logic:build

# Fabric 모듈만
./gradlew :core:mod-fabric-1_21_1:build
```

### 캐시 정리 후 빌드

```bash
./gradlew clean build
```

### 디버그 모드 실행

```bash
# Windows
tools\scripts\test_minecraft.bat --debug-jvm

# Linux/Mac
./tools/scripts/test_minecraft.sh --debug-jvm
```

### 오프라인 모드

```bash
./gradlew --offline :core:mod-fabric-1_21_1:build
```

## 📝 스크립트 수정

### Windows (.bat 파일)

```batch
@echo off
REM 주석
echo 메시지
call other_script.bat
```

### Linux/Mac (.sh 파일)

```bash
#!/bin/bash
# 주석
echo "메시지"
./other_script.sh
```

**주의사항:**
- `.sh` 파일은 실행 권한 필요: `chmod +x script.sh`
- 줄바꿈은 LF (Unix) 스타일 사용

## 🐛 문제 해결

### "Java not found"
```bash
# Java 21 설치 확인
java -version

# JAVA_HOME 설정 (Windows)
setx JAVA_HOME "C:\Program Files\Java\jdk-21"

# JAVA_HOME 설정 (Linux/Mac)
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk
```

### "Permission denied" (Linux/Mac)
```bash
# 실행 권한 부여
chmod +x scripts/*.sh
chmod +x test.sh install.sh
```

### "Minecraft not launching"
1. Java 21 설치 확인
2. Gradle 캐시 정리: `./gradlew clean`
3. 로그 확인: `%APPDATA%\.minecraft\logs\latest.log`

### "Module not found"
```bash
# Gradle 동기화
./gradlew --refresh-dependencies

# 캐시 정리
./gradlew clean build
```

## 🔗 관련 문서

- [README.md](../README.md) - 프로젝트 개요
- [테스트 가이드](../docs/guides/TESTING.md) - 게임 내 테스트
- [기술 문서](../docs/architecture/TECHNICAL_DETAILS.md) - 아키텍처

## 📞 지원

문제가 발생하면:
1. 로그 확인
2. [이슈 등록](https://github.com/your-repo/buildpali/issues)
3. [디스코드](https://discord.gg/your-server) 질문

---

Happy Building! 🏗️

