# scripts

Helper scripts used by the Bob skills and by hand. Run them from anywhere (they find the repo root). PowerShell scripts
are for Windows (`powershell -NoProfile -ExecutionPolicy Bypass -File scripts/<name>.ps1`); `check-spec.py` needs
Python 3 with PyYAML (`pip install pyyaml`).

| Script | What it does | Used by skill |
|---|---|---|
| `check-spec.py <spec> [<exported-spec>]` | Checks `docs/openapi.yaml` for unresolved `$ref`s and duplicate operation ids. With a second file (the export from `/v3/api-docs.yaml`) it also lists operations, schemas and properties that differ. | `spec-first-change` |
| `verify.ps1` | `mvnw -B verify` (all tests, with `local.properties` moved aside like in CI) and `npm run build`. | `verify-bookworm` |
| `run-local.ps1 [-MockCarrier] [-AdminEmail x] [-Frontend]` | Starts the backend (and optionally the Vite UI) with the mock carrier and/or an admin account for a demo. | `run-bookworm-demo` |
| `prepush-check.ps1` | Audits the repo before publishing: `.gitignore` coverage, no unwanted tracked files, no token-like strings in any commit, no credentials in the remote, deliverables present. Exit code 1 on failure. | `publish-to-github` |
| `push-to-github.ps1 [-Branch x]` | Reads `GITHUB_USERNAME`, `GITHUB_PAT` and `GITHUB_REPO_URL` from the git-ignored `.env`, runs the pre-push check, sets `origin` to the clean URL and pushes using a one-off header, so the token is never stored or printed. | `publish-to-github` |
| `open-pr.ps1 [-Base main] [-Title x] [-BodyFile f.md] [-CreateBase]` | Opens a pull request into the base branch through the GitHub API using the same `.env`; `-CreateBase` creates the base branch at the first commit if GitHub has none. | `publish-to-github` |

`.env` is git-ignored and listed in `.bobignore`; it never leaves your machine. Example (values are yours):

```
GITHUB_USERNAME=<your github user>
GITHUB_PAT=<fine-grained token, Contents: read and write on this repo only>
GITHUB_REPO_URL=https://github.com/<your user>/<repo>.git
```
