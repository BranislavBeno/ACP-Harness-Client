# ACP harness client

A small chat client for coding agents that speak the
[Agent Client Protocol](https://agentclientprotocol.com) (ACP), built on the Spring AI
Community ACP harness. It starts an agent runtime (by default [goose](https://block.github.io/goose/),
alternatively GitHub Copilot CLI) as a child process and lets you chat with it, either in a
**desktop window** (JavaFX, default) or in the **terminal**.

## Prerequisites

- Java 25 (the Maven wrapper downloads Maven itself).
- An API key for the model provider, in the environment variable `ACP_API_KEY`.
- The agent runtime you select:
  - `goose`: the `goose` executable installed and on the `PATH` (see
    [Installing the goose CLI](#installing-the-goose-cli)).
  - `github-copilot-cli`: Node.js with `npx` (the CLI is fetched with `npx`; on Windows the app
    wraps it in `cmd /c` automatically).

### Installing the goose CLI

Only the goose **CLI** is needed (not goose Desktop). The app configures goose's provider and
model itself from `application.yaml`, so goose's interactive setup (`goose configure`) can be
skipped with `CONFIGURE=false`. Full instructions:
[goose installation docs](https://goose-docs.ai/docs/getting-started/installation).

In PowerShell:

```powershell
Invoke-WebRequest -Uri "https://raw.githubusercontent.com/aaif-goose/goose/main/download_cli.ps1" -OutFile download_cli.ps1
$env:CONFIGURE = "false"
.\download_cli.ps1
```

This installs `goose.exe` into `%USERPROFILE%\.local\bin` (override with `$env:GOOSE_BIN_DIR`;
pin a version with `$env:GOOSE_VERSION`, e.g. `1.61.1`). If that folder is not on your `PATH`,
add it, e.g. in your PowerShell profile:

```powershell
Add-Content -Path $PROFILE -Value '$env:PATH = "$env:USERPROFILE\.local\bin;$env:PATH"'
```

Check the install with `goose --version`, and keep goose current with `goose update`.

## Configuration

Everything lives in `backend/src/main/resources/application.yaml`:

| Property | Meaning |
|---|---|
| `spring.ai.acp.harness.runtime` | Agent runtime id: `goose` (active) or `github-copilot-cli` (commented out) |
| `spring.ai.acp.harness.model` | Model the agent should use |
| `spring.ai.acp.harness.provider.*` | Model provider for goose (OpenAI-compatible endpoint, `api-key: ${ACP_API_KEY}`) |
| `spring.ai.acp.harness.permissions.policy` | `ask` (prompt you on every tool permission request), or e.g. `deny` |
| `spring.ai.acp.harness.workspace` | Agent's working directory (`./workspace`) |
| `app.ui.mode` | `fx` (desktop window, default) or `none` |
| `app.ui.session` | Base name of chat sessions (`desktop`, then `desktop-2`, … for new conversations) |
| `app.ui.show-thoughts` | Show the agent's reasoning in the desktop transcript |
| `app.ui.title` | Window title (defaults to `spring.application.name`) |

Any property can also be overridden on the command line, e.g. `--app.ui.show-thoughts=false`.
Never put the API key in the file; keep it in `ACP_API_KEY`.

### Harness profiles

The desktop window can hold several harness setups and switch between them without restarting
(**Agent → Harness settings…** and **Agent → Harness**). Profiles are stored in
`./harnesses.yaml` next to where you launch the app (`app.harnesses.file`; gitignored). The
active profile **replaces** all `spring.ai.acp.harness.*` settings from `application.yaml`;
choosing *application.yaml* in the menu goes back to them. A profile sets runtime, model, mode,
provider (id, API type, base URL), permission policy and workspace; the API key is only ever
referenced by the name of an environment variable (e.g. `ACP_API_KEY`), never stored.

```yaml
active: copilot
harnesses:
  - name: copilot
    runtime: github-copilot-cli
    model: claude-haiku-5.5
    permissions: ask
    workspace: ./workspace
```

## Running

```powershell
$env:ACP_API_KEY = "<your key>"

# Desktop window
.\mvnw.cmd spring-boot:run
```

Or build a jar once and run it:

```powershell
.\mvnw.cmd clean package
java -jar backend\target\acp-harness-client-0.0.1-SNAPSHOT.jar
```

The jar bundles the JavaFX libraries for the OS it was built on.

## Project layout

A Maven multi-module build (run the wrapper from the project root). Each module is a Java
(JPMS) module with its own `module-info.java`:

- `chat-api/`: a small plain-Java chat API (agent port, events, permission prompt, value types)
  with no dependencies besides `JSpecify`.
- `frontend/`: the JavaFX desktop chat, written against `chat-api` only (no Spring, no ACP
  harness, no Reactor).
- `backend/`: the Spring Boot application with the configuration, the harness profiles, the agent runtimes, the
  adapters from the ACP harness to `chat-api`, and the wiring that starts the desktop window. It
  builds the runnable jar.

Dependencies point one way: `chat-api` ← `frontend` ← `backend`.

## Using the desktop window

- **Sending**: type in the box at the bottom; **Enter** sends, **Shift+Enter** inserts a new line.
  Replies stream in and are rendered as Markdown (tables, code blocks, links; links open in your
  browser).
- **Stopping**: while the agent works, the *Send* button turns into **Stop**; **Esc** does the same.
- **Permissions**: when the agent wants to run a tool, a dialog asks you, showing the agent's
  description and the tool's full input (e.g. the whole shell command). Choose *Allow once*,
  *Always allow*, *Reject*, *Always reject* (whatever the agent offers) or *Cancel*. Enter picks
  *Allow once*. Your answer is noted in the transcript.
- **Transcript**: tool calls appear as collapsible blocks with a status badge
  (pending / running / done / failed) and their output or diffs; the agent's thoughts are
  collapsed one-liners you can expand (if a reply arrives only as a thought, it is shown
  expanded); the agent's plan is shown as a checklist that updates as
  it progresses.
- **Status bar**: the harness (agent runtime) and the model the agent actually uses.
- **Menu → Conversation**
  - **New conversation** (Ctrl+N): starts a fresh session with the agent.
  - **Sessions…** (Ctrl+O): lists the agent's stored sessions and resumes the selected one
    (only when the runtime supports listing/resuming sessions).
  - **Exit**: closes the window and stops the agent.
- **Menu → Agent → Harness**: switch to another harness profile (or back to `application.yaml`).
  This restarts the agent: after you confirm, the running turn is cancelled, the transcript is
  cleared and a new session starts. If the profile cannot start, the previous harness is restored.
- **Menu → Agent → Harness settings…**: create, duplicate, edit and delete harness profiles.
  Edits to the running profile apply the next time you switch to it.
- **Menu → Agent → Notices…**: messages the agent runtime reported (warnings, unsupported
  settings); new ones also appear in the transcript.

## Using the terminal chat

Type a message and press Enter. Commands:

| Command | Action |
|---|---|
| `/help` | List commands |
| `/new` | Start a new conversation |
| `/sessions` | List stored sessions |
| `/resume <id>` | Resume a stored session |
| `/notices` | Show agent notices |
| `/exit` | Quit |

Permission requests are asked inline in the terminal.

## The `workspace/` folder

`workspace/` is the agent's working directory (`spring.ai.acp.harness.workspace: ./workspace`,
relative to the directory you launch the app from, so start it from the project root). Files the
agent reads or writes land there, and `workspace/AGENTS.md` holds the instructions for that agent
(not for developing this project).

## Troubleshooting

- **`Could not resolve placeholder 'ACP_API_KEY'`**: set the environment variable before starting.
- **Copilot CLI won't start on Windows**: make sure `npx` works in a new terminal; the app runs it
  through `cmd /c` because Java cannot launch `npx.cmd` directly.
- **`Unsupported JavaFX configuration: classes were loaded from 'unnamed module'`** in the log:
  expected when JavaFX runs from the classpath; harmless.
- **No window appears**: check that `app.ui.mode` is `fx`.
