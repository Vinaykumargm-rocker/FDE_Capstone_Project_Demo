---
name: publish-to-github
description: Pre-push audit and publishing of Book Worm to GitHub - checks .gitignore, tracked files and secrets, then pushes only when the user asks.
metadata:
  disable-model-invocation: true
---

# Publish to GitHub

Only run this when the user explicitly invokes it. Never push on your own initiative.

1. **Audit.** `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/prepush-check.ps1`. Every line must be PASS
   (WARN lines: explain them to the user). A FAIL stops the process; fix it (usually `.gitignore` or a tracked file) and
   re-run.
2. **Commit** any intended changes locally first (`git add -A`, `git commit`), after checking `git status` shows no
   secret file.
3. **Confirm with the user** which branch goes to which repository (`ask_followup_question`). The repository URL comes
   from the git-ignored `.env`; do not open `.env` yourself (the hook and `.bobignore` block it).
4. **Push.** `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/push-to-github.ps1`. It reads `.env`, runs the
   audit again, sets `origin` to the clean URL and pushes with a one-off header, so the token is not stored or printed.
5. **Report** the remote URL and branch. Remind the user of what is theirs to do: open the pull request, give the manager
   access to the repo, record the video.
6. If the push is rejected (token scope, repository not empty), show the error text but never echo the token.
