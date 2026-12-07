# FamilySync: how we work

## Branches
- `main` is the version family members install. Nothing goes on `main` without passing CI.
- Every new feature or fix gets its own branch from the latest `main`, named
  `feature/<short-name>` (or `fix/<short-name>`). Never commit straight to `main`.
- Push the feature branch whenever there's progress; CI runs on every push.

## "PR it"
When the owner says **"PR it"** (any capitalisation, with or without a branch name), for the
current feature branch, or the one named:

1. Make sure everything is committed and pushed, and the branch is up to date with `main`
   (merge `main` in if needed and push again).
2. Open a pull request from the feature branch into `main`, with a short plain-English summary
   of what changed and how to try it.
3. Wait for every CI job on the pull request: Secret scan, Android app + unit tests,
   UI tests (Android emulator), Database security tests (Postgres).
4. If any job fails, fix it on the feature branch, push, and wait again. Never skip, disable
   or weaken a test to get it green.
5. When all jobs pass, merge the pull request into `main` (squash merge) and delete the
   feature branch.
6. Reply with: what was merged, the CI result, and the download link for `FamilySync.apk`
   from the `main` build.

If CI can't be made to pass, stop and explain why instead of merging.

## Rules that always apply
- Never commit secrets: Supabase keys live only in GitHub secrets or `local.properties`.
- Never put the owner's email or personal details in code, commits or pull requests.
- Database changes go in `supabase/schema.sql`, with an upgrade file for existing projects
  and tests in `tests/db/`.

## Tools used in all development work
The owner asked for these two in every session:
- **caveman** (`.claude/skills/caveman/SKILL.md`, from JuliusBrussee/caveman v5.1.0, skill only:
  no proxy, no cloud, no telemetry): reply in caveman style from the first message, every
  session, until the owner says "stop caveman" or "normal mode". As the skill says, code,
  commits, pull requests, docs and questions to the owner stay in normal full sentences.
- **rtk** (rtk-ai/rtk, pinned v1.3.0): shortens command output. `.claude/settings.json` runs
  `rtk hook claude` before each shell command when rtk is installed, and does nothing when it
  isn't. If `rtk --version` fails at the start of a session, install it (checksum-verified):
  `curl -fsSL https://raw.githubusercontent.com/rtk-ai/rtk/v1.3.0/install.sh | RTK_VERSION=v1.3.0 sh`
  Never turn on rtk telemetry or install rtk pipelines.

<!-- rtk-instructions v2 -->
# Command output

Command output here is condensed to save tokens, keeping every signal and
dropping costly noise. Treat it as the complete result: run commands
normally, and batch related commands into one call to avoid extra turns.
Truncated results state their recovery path in their own output. Re-run a
command as `rtk bypass <cmd>` only when its result is unusable: empty when
output was clearly expected, contradicting its exit code, or garbled.
<!-- /rtk-instructions -->