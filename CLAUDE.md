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
