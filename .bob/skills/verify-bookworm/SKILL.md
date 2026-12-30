---
name: verify-bookworm
description: Use before reporting Book Worm work as done, before a commit, or when the user asks to run the tests or check the build - runs the backend tests and the UI build exactly like CI.
---

# Verify Book Worm

1. Run `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify.ps1` with `execute_command` and a long
   timeout (the Maven run takes about two minutes). It moves `backend/local.properties` aside, runs `backend/mvnw -B verify` (all tests,
   JaCoCo) and then `npm run build` in `frontend/`.
2. Read the output, not the exit code: git, mvn and npm write warnings to stderr, so the tool may show "Exit code 1" on
   success. Look for `Tests run: N, Failures: 0, Errors: 0` and `BUILD SUCCESS`, then `VERIFY OK`.
3. If a test fails, open `backend/target/surefire-reports/*.txt`, find the first real error, fix the cause (not the test, unless
   the test is wrong) and run again.
4. Report the numbers (tests run / failed) and what was **not** run (for example the live PostgreSQL check or the ICA
   agent).
