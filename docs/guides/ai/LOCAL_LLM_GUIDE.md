# AI 모델 연결하기

> AI 기능은 아직 준비 중입니다. 명령과 설정이 바뀔 수 있습니다.

AI 모델은 두 가지 방법으로 연결합니다.

| 방법 | 비용 | 대화 내용이 가는 곳 | 필요한 것 |
|---|---|---|---|
| 로컬 LLM (Ollama, LM Studio 등) | 무료 | 서버를 돌리는 컴퓨터 안 | 모델을 돌릴 메모리. 그래픽 카드가 있으면 훨씬 빠름 |
| OpenAI API | 쓴 만큼 | OpenAI 서버 | API 키와 인터넷 |

## 모델 고르기 { #choose-model }

새 모델이 자주 나오므로 이 안내서는 모델 이름을 추천하지 않습니다. 아래 공식 목록에서 지금 나와 있는 것을 고릅니다.

| 연결 방법 | 모델 목록 |
|---|---|
| Ollama | [도구를 쓸 수 있는 모델](https://ollama.com/search?c=tools) |
| LM Studio | [모델 목록](https://lmstudio.ai/models) |
| OpenAI API | [모델 안내](https://platform.openai.com/docs/models) |

로컬 모델은 이렇게 고릅니다.

1. **도구를 쓸 수 있는 모델**을 고릅니다. `tools` 또는 `tool use` 표시가 있습니다.
2. 모델 페이지에 적힌 **파일 크기가 그래픽 메모리보다 작은 것**을 고릅니다. 더 크면 돌아가더라도 느립니다.
3. 그 안에서는 큰 모델이 대체로 더 정확하고, 작은 모델이 더 빠릅니다.

로컬 모델을 하나만 받았다면 따로 고르지 않아도 그 모델을 씁니다. 여러 개면 게임이 이름을 찾아 줍니다. 아래 명령을 치고 ++tab++ 키를 누르면 됩니다.

```bash
/bp ai configuration localmodel    # 로컬 서버에 받아 둔 모델
/bp ai configuration model         # API 키로 쓸 수 있는 OpenAI 모델
```

## Ollama 연결

1. [Ollama](https://ollama.com/download)를 설치합니다. 설치와 실행은 [공식 안내](https://docs.ollama.com/quickstart)에 있습니다.
2. 고른 모델을 터미널에서 받습니다. `<모델 이름>`은 모델 페이지에 적힌 이름입니다.

    ```bash
    ollama pull <모델 이름>
    ```

3. 게임에서 모델을 정하고 연결을 확인합니다.

    ```bash
    /bp ai configuration uselocal on
    /bp ai configuration localmodel <모델 이름>
    /bp ai status
    ```

Ollama 주소는 기본값이 `http://localhost:11434/api/chat`이라 설정 파일을 고치지 않아도 됩니다.

## LM Studio 연결

1. [LM Studio](https://lmstudio.ai/)에서 모델을 받고 로컬 서버를 켭니다. 방법은 [공식 안내](https://lmstudio.ai/docs/developer)에 있습니다.
2. `config/buildpali/ai/config.json`에서 아래 값을 바꾸고 `/bp ai reload`를 실행합니다.

    ```json
    {
      "useLocalLlm": true,
      "localLlmUrl": "http://localhost:1234/v1/chat/completions"
    }
    ```

3. 게임에서 모델을 고릅니다.

    ```bash
    /bp ai configuration localmodel <모델 이름>
    ```

OpenAI와 같은 형식의 API를 여는 다른 서버도 `localLlmUrl`에 그 주소를 적어 연결합니다.

## OpenAI API 연결

1. [API 키 페이지](https://platform.openai.com/api-keys)에서 키를 만듭니다.
2. `config/buildpali/ai/config.json`의 `openAiApiKey`에 키를 적고 `/bp ai reload`를 실행합니다.
3. 게임에서 모델을 정합니다.

    ```bash
    /bp ai configuration uselocal off
    /bp ai configuration model <모델 이름>
    ```

프록시를 거치려면 설정 파일의 `baseUrl`을 프록시 주소로 바꿉니다.

## 설정 파일

`config/buildpali/ai/config.json`은 처음 실행할 때 기본값으로 만들어집니다. 직접 고친 뒤에는 `/bp ai reload`로 반영합니다.

| 항목 | 뜻 |
|---|---|
| `useLocalLlm` | `true`면 로컬 LLM, `false`면 OpenAI API. 한 번에 하나만 씁니다 |
| `localLlmUrl`, `localLlmModel` | 로컬 서버 주소와 모델 이름 |
| `openAiApiKey`, `model`, `baseUrl` | OpenAI API 키, 모델 이름, 주소 |
| `temperature` | 낮을수록 답이 일정하고, 높을수록 다양합니다 |
| `maxTokens` | 답의 최대 길이(토큰) |
| `autoExecute` | `true`면 승인 없이 실행, `false`면 보여 준 뒤 승인을 받음 |

`/bp ai` 명령 전체는 [명령 안내](../user-guides/COMMAND_GUIDE.md)에 있습니다.

## 문제 해결

- **"로컬 LLM이 실행 중이 아닙니다"**: Ollama나 LM Studio의 서버가 켜져 있는지, `localLlmUrl`이 맞는지 봅니다.
- **모델 이름이 자동 완성에 안 나옴**: Ollama나 LM Studio가 켜져 있는지, `localLlmUrl`이 그 서버의 주소인지 봅니다.
- **"OpenAI API 키가 필요합니다"**: `openAiApiKey`를 적거나 `/bp ai configuration uselocal on`으로 로컬 LLM을 씁니다.
- **답이 느림**: 더 작은 모델로 바꿉니다([모델 고르기](#choose-model)).
- **답이 틀림**: 더 큰 모델로 바꾸거나, `temperature`를 낮추거나, 크기와 재료를 더 자세히 적습니다.
