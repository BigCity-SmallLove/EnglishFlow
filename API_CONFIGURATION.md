# AI 服务配置说明 (API_CONFIGURATION.md)

## 1. 抽象与能力拆分

AI 适配层位于 `:domain/ai` 与 `:data/ai`，拆分为三个独立接口：

- `LlmProvider`：兼容 OpenAI `/v1/models` 与 `/v1/chat/completions`
- `SttProvider`：兼容 OpenAI `/v1/audio/transcriptions`
- `TtsProvider`：兼容 OpenAI `/v1/audio/speech`

统一通过 `AiServiceRouter` 与 `AiAssistantPort` 对外服务，学习模块不直接依赖具体厂商。

## 2. 用户可配置项

- **Provider Name**：自定义名称
- **Capability**：`LLM` / `STT` / `TTS`
- **Base URL**：默认要求 `https://`；允许 `http://localhost`、`http://127.0.0.1`、`http://10.0.2.2` 用于本地自部署模型（如 Ollama / vLLM）
- **API Key**：仅保存在 Android Keystore 加密存储中，界面仅显示掩码预览（如 `sk-****1234`）
- **Model ID**：支持点击“获取模型列表”拉取并选择，也支持手动输入（适配不暴露 `/models` 的服务商）
- **Timeout / Max Tokens / Temperature / Custom Params JSON / Custom Headers JSON**
- **启用开关 / 默认服务商 / 按功能槽位分配**（`DEFAULT`, `READING_EXPLAIN`, `VOCABULARY_ASSISTANT`, `AI_TUTOR`, `PRONUNCIATION_FEEDBACK`, `TRANSLATION`）

## 3. 安全保护与客户端边界说明

1. 源码与 Git 仓库禁止写入真实 API Key。
2. AndroidManifest 禁止云端备份（`android:allowBackup="false"`）。
3. `SecretRedactor` 与 `RedactingHttpLogging` 自动脱敏所有日志和错误提示中的密钥与 `Bearer` 凭证。
4. **安全提示**：移动客户端本地保存的密钥无法实现绝对防逆向或 Root 内存提取保护，请勿在移动设备上放入无额度限制的高权限密钥，建议启用服务商侧额度上限与专用个人 Key。
