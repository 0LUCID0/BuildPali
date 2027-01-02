# Connecting an AI Model

> The AI features are still in preparation. Commands and settings may change.

There are two ways to connect an AI model.

| Way | Cost | Where your messages go | What you need |
|---|---|---|---|
| Local model (Ollama, LM Studio and others) | Free | They stay on the computer that runs the server | Memory to run the model. A graphics card makes it much faster |
| OpenAI API | Pay for what you use | OpenAI's servers | An API key and an internet connection |

## Choosing a model { #choose-model }

New models come out often, so this guide recommends none by name. Pick from the current official lists.

| Connection | List of models |
|---|---|
| Ollama | [Models that can use tools](https://ollama.com/search?c=tools) |
| LM Studio | [Models](https://lmstudio.ai/models) |
| OpenAI API | [Models](https://platform.openai.com/docs/models) |

For a local model:

1. Choose one that **can use tools** (marked `tools` or `tool use`).
2. Choose one whose **file size is smaller than your graphics memory**. A larger one may run, but slowly.
3. Within that, larger models are usually more accurate and smaller ones faster.

If you have only one local model, there is nothing to choose: BuildPali uses it. With several, the game finds the names for you. Type one of these and press ++tab++.

```bash
/bp ai configuration localmodel    # models on your local server
/bp ai configuration model         # OpenAI models your key can use
```

## Ollama

1. Install [Ollama](https://ollama.com/download). Its [own guide](https://docs.ollama.com/quickstart) covers installing and running it.
2. Download the model you chose. `<model name>` is the name on the model's page.

    ```bash
    ollama pull <model name>
    ```

3. Choose it in the game and check the connection.

    ```bash
    /bp ai configuration uselocal on
    /bp ai configuration localmodel <model name>
    /bp ai status
    ```

The address is `http://localhost:11434/api/chat` by default, so the settings file needs no change.

## LM Studio

1. Download a model in [LM Studio](https://lmstudio.ai/) and start its local server. See its [own guide](https://lmstudio.ai/docs/developer).
2. Change these values in `config/buildpali/ai/config.json`, then run `/bp ai reload`.

    ```json
    {
      "useLocalLlm": true,
      "localLlmUrl": "http://localhost:1234/v1/chat/completions"
    }
    ```

3. Choose the model in the game.

    ```bash
    /bp ai configuration localmodel <model name>
    ```

Any other server with the same kind of API as OpenAI works too: put its address in `localLlmUrl`.

## OpenAI API

1. Make a key on the [API key page](https://platform.openai.com/api-keys).
2. Put it in `openAiApiKey` in `config/buildpali/ai/config.json`, then run `/bp ai reload`.
3. Choose the model in the game.

    ```bash
    /bp ai configuration uselocal off
    /bp ai configuration model <model name>
    ```

To go through a proxy, change `baseUrl` in the settings file to its address.

## Settings file

`config/buildpali/ai/config.json` is made with default values the first time the mod runs. After editing it, run `/bp ai reload`.

| Setting | Meaning |
|---|---|
| `useLocalLlm` | `true` for a local model, `false` for the OpenAI API. One at a time |
| `localLlmUrl`, `localLlmModel` | Address of the local server and the model's name |
| `openAiApiKey`, `model`, `baseUrl` | OpenAI API key, model name and address |
| `temperature` | Lower gives steadier answers, higher more varied ones |
| `maxTokens` | Longest answer, in tokens |
| `autoExecute` | `true` runs without asking; `false` shows the plan and waits for your approval |

All `/bp ai` commands are in the [AI guide](AI_AGENT_GUIDE.md) and the [command guide](COMMAND_GUIDE.md).

## Troubleshooting

- **"Local LLM is not running"**: check that Ollama's or LM Studio's server is on and that `localLlmUrl` is right.
- **Tab shows no model names**: check that the server is on and that `localLlmUrl` is its address.
- **"OpenAI API key is required"**: fill in `openAiApiKey`, or switch to a local model with `/bp ai configuration uselocal on`.
- **Slow answers**: use a smaller model (see [Choosing a model](#choose-model)).
- **Wrong answers**: use a larger model, lower `temperature`, or describe sizes and materials in more detail.
