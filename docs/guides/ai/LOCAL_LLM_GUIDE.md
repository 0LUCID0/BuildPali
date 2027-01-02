# BuildPali AI - 로컬 LLM 설정 가이드

> AI 기능은 아직 준비 중입니다. 명령과 설정이 바뀔 수 있습니다.

BuildPali AI는 이제 **로컬 LLM (Ollama, LM Studio 등)** 과 **OpenAI API** 모두를 지원합니다.

## 빠른 시작

### 1. 로컬 LLM 사용 (권장 - 무료, 프라이빗)

#### 옵션 A: Ollama 사용 (가장 간단)

**Ollama 설치:**
1. [ollama.ai](https://ollama.ai)에서 다운로드
2. 설치 후 터미널에서:
   ```bash
   ollama pull llama2
   # 또는 다른 모델:
   # ollama pull mistral
   # ollama pull neural-chat
   # ollama pull orca-mini
   ```
3. Ollama 서버 시작 (자동으로 `http://localhost:11434`에서 실행)

**BuildPali 설정:**

마인크래프트 설정 디렉토리에서 `config/buildpali/ai/config.json` 파일을 만들고:

```json
{
  "useLocalLlm": true,
  "localLlmUrl": "http://localhost:11434/api/chat",
  "localLlmModel": "mistral",
  "temperature": 0.4,
  "maxTokens": 512,
  "autoExecute": false
}
```

#### 옵션 B: LM Studio 사용

1. [LM Studio](https://lmstudio.ai) 다운로드
2. 모델 로드 후 로컬 서버 시작 (기본 포트: `http://localhost:1234/v1/chat/completions`)

**BuildPali 설정:**

```json
{
  "useLocalLlm": true,
  "localLlmUrl": "http://localhost:1234/v1/chat/completions",
  "localLlmModel": "local-model",
  "temperature": 0.4,
  "maxTokens": 512,
  "autoExecute": false
}
```

---

### 2. OpenAI API 사용

**설정 방법:**

마인크래프트 설정 디렉토리에서 `config/buildpali/ai/config.json` 파일을 만들고:

```json
{
  "useLocalLlm": false,
  "model": "gpt-4o-mini",
  "baseUrl": "https://api.openai.com/v1/chat/completions",
  "openAiApiKey": "sk-...",
  "temperature": 0.4,
  "maxTokens": 512,
  "autoExecute": false
}
```

**API 키 얻기:**
1. [OpenAI API](https://platform.openai.com)에서 계정 생성
2. API 키 발급
3. 위 JSON 파일의 `openAiApiKey`에 붙여넣기

---

## 모델 추천

### 로컬 LLM 모델

| 모델 | 크기 | 속도 | 품질 | 설명 |
|------|------|------|------|------|
| `llama2` | 7B | 중간 | 좋음 | 가장 인기 있고 균형 잡힌 모델 |
| `mistral` | 7B | 빠름 | 좋음 | 더 빠르고 메모리 효율적 |
| `neural-chat` | 7B | 빠름 | 좋음 | 대화에 최적화 |
| `orca-mini` | 3B | 매우빠름 | 보통 | 제한된 GPU 메모리 시 좋음 |
| `openchat` | 3.5B | 매우빠름 | 보통 | 빠른 응답 필요 시 |

**Ollama에서 다운로드:**
```bash
ollama pull llama2
ollama pull mistral
ollama pull neural-chat
```

### OpenAI 모델

| 모델 | 비용 | 품질 | 속도 |
|------|------|------|------|
| `gpt-4o-mini` | 저 | 매우좋음 | 빠름 |
| `gpt-4` | 높음 | 최고 | 느림 |
| `gpt-3.5-turbo` | 저 | 좋음 | 매우빠름 |

---

## 설정 파일 상세 설명

```json
{
  // ===== 로컬 LLM 설정 =====
  "useLocalLlm": true,              // true: 로컬 LLM, false: OpenAI
  "localLlmUrl": "http://localhost:11434/api/chat",  // 로컬 LLM 엔드포인트
  "localLlmModel": "llama2",        // 로컬 LLM 모델 이름
  
  // ===== OpenAI 설정 =====
  "openAiApiKey": "",               // OpenAI API 키 (useLocalLlm=false일 때 필수)
  "model": "gpt-4o-mini",           // OpenAI 모델 (useLocalLlm=false일 때만 사용)
  "baseUrl": "https://api.openai.com/v1/chat/completions", // OpenAI 엔드포인트
  
  // ===== 일반 설정 =====
  "temperature": 0.4,               // 0.0~1.0 (낮을수록 일관성, 높을수록 창의성)
  "maxTokens": 512,                 // 최대 응답 토큰 수
  "autoExecute": false              // true: 자동 실행, false: 미리보기 후 승인
}
```

---

## 인게임 명령어

### AI 명령어 확인
```
/bp ai status
```
현재 설정 상태 확인:
- 모드: OpenAI 또는 로컬 LLM 모델명
- 자동실행: ON/OFF
- API 상태: 로컬 LLM URL 또는 OpenAI 상태

### 명령어 생성
```
/bp ai agent 디버그 월드를 펑펑 터지게 해줄 명령어

# 결과: 자동 실행
# 히스토리: /bp ai history list
# 되돌리기: /bp ai history undo
```

### 채팅 모드
```
/bp ai chat 월드 에딧 어떻게 하는지 설명해줘
```

### 설정 리로드
```
/bp ai reload
```
설정 파일 변경 후 반영

### 세션 초기화
```
/bp ai reset
```
대화 히스토리 삭제

---

## 문제 해결

### "로컬 LLM이 실행 중이 아닙니다"
- **Ollama 확인:** `ollama serve` 또는 앱이 백그라운드에서 실행 중인지 확인
- **LM Studio 확인:** 로컬 서버가 시작되었는지 확인
- **URL 확인:** `config.json`의 `localLlmUrl`이 올바른지 확인

### "OpenAI API 키가 필요합니다"
- OpenAI 설정 사용 중인데 API 키가 없음
- `useLocalLlm: false`로 설정했다면 `openAiApiKey` 입력 필수

### 느린 응답
- **로컬 LLM:** 모델 크기 줄이기 (3B > 7B > 13B)
- **OpenAI:** 모델 변경 (gpt-3.5-turbo > gpt-4o-mini)
- **timeout:** 대기 시간 초과 시 명령어 다시 실행

### 부정확한 응답
- `temperature` 값 조정 (0.0: 정확, 0.5: 균형, 1.0: 창의)
- 더 큰 모델 사용 (orca-mini → llama2 → mistral)
- 더 명확한 프롬프트 사용

---

## 성능 비교

### 로컬 LLM (Ollama)
 장점:
- 완전 무료
- 개인정보 보호 (모든 처리가 로컬)
- 오프라인 동작 가능
- 무제한 사용

 단점:
- 초기 응답 느림
- GPU 필요 (더 나은 성능)
- 정확도가 OpenAI보다 낮을 수 있음

### OpenAI API
 장점:
- 매우 높은 정확도
- 빠른 응답 (API 서버 사용)
- 최신 모델 자동 업데이트

 단점:
- 비용 발생 (모델별 가격 상이)
- 개인정보 OpenAI 서버로 전송
- 인터넷 필수

---

## 고급 설정

### 커스텀 로컬 LLM 서버
호환되는 OpenAI 형식 API를 제공하는 모든 서버 지원:
- Text Generation WebUI (oobabooga)
- GPT4All
- llama.cpp 서버
- 기타 호환 서버

```json
{
  "useLocalLlm": true,
  "localLlmUrl": "http://your-server:port/v1/chat/completions",
  "localLlmModel": "your-model-name"
}
```

### 프록시를 통한 OpenAI
```json
{
  "useLocalLlm": false,
  "baseUrl": "http://proxy-server:port/v1/chat/completions",
  "openAiApiKey": "sk-..."
}
```

---

## 자주 묻는 질문

**Q: 설정 파일이 없어도 되나요?**
A: 아니요. BuildPali AI는 처음 사용 시 기본 설정 파일을 자동으로 생성합니다. 위치는 `/config/buildpali/ai/config.json`입니다.

**Q: 로컬 LLM과 OpenAI를 동시에 사용할 수 있나요?**
A: 아니요. `useLocalLlm` 값으로 하나만 선택 가능합니다.

**Q: 더 좋은 품질을 원하면?**
A: OpenAI의 `gpt-4o-mini` 또는 로컬에서 더 큰 모델(13B, 70B) 사용 추천.

**Q: 하이엔드 그래픽 카드가 없어도 되나요?**
A: 가능합니다. CPU만으로도 로컬 LLM 실행 가능 (느리지만). GPU 있으면 훨씬 빨라집니다.

---

## 더 알아보기

- [Ollama 공식 사이트](https://ollama.ai)
- [LM Studio 공식 사이트](https://lmstudio.ai)
- [OpenAI API 문서](https://platform.openai.com/docs)
- [BuildPali GitHub](https://github.com/buildpali)
