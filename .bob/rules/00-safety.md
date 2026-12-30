# Safety rules (apply to every mode)

1. Do not read, print, copy or ask for secrets: `.env`, `local.properties`, personal access tokens, `JWT_SECRET`,
   passwords. If a command needs one, let the script read it from the environment or the git-ignored file.
2. Do not run `git push`, `git push --force`, `git remote add/set-url` with credentials, or open a pull request unless the
   user asks for it in the current conversation. Local commits are fine when asked.
3. Never edit an applied Flyway migration (`backend/src/main/resources/db/migration/V*.sql` that already exists). Add a new
   version instead.
4. Never put a token or password in a URL, a remote, a committed file, a log line or a screenshot.
5. Before saying work is done, run a real check (`scripts/verify.ps1`) and report what was and was not run.
6. Do not claim the ICA agent, a real carrier or a real payment provider was used. They are not part of this repo.
