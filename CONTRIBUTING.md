# Contributing to Resala Charity System

## Docs must change with the code

**Rule: every change to source (`src/`) must be accompanied by an update to the project docs (`docs/`, `diagrams/`, or `README.md`).**

Before you open a PR (or commit to `main`), ask:

- Did I add, rename, or remove a class, method, table, column, or config key?
  → Update `docs/`, `diagrams/`, or `README.md` to match.
- Did I change behavior (e.g., validation rules, notification channels, event states)?
  → Update the relevant plan or requirements doc.
- Did I add or change a design pattern usage?
  → Update the class diagram (`diagrams/merged/class-diagram.mermaid`) and `docs/plans/plans.md`.

No doc update = no merge. The `pre-commit` hook enforces this locally; CI runs the build on every push.

### Branch workflow

1. Create one branch per person: `feature/<name>-<module>`
2. Keep Phase 1 working before touching Phase 2 patterns.
3. Merge to `main` through the Lead / Core person only.
4. Each design pattern used once, in the obvious place, drawn clearly in the class diagram.

### Commit style

```
<type>(<scope>): <short summary>

Docs: <what was updated and why>
```

Example:

```
feat(donations): add yearly statement query

Docs: updated docs/requirements/client-requirements.md (CR1 traceability)
      and diagrams/merged/class-diagram.mermaid (DonationService method)
```

### Bypassing the hook (emergency only)

If you must commit without updating docs, use `git commit --no-verify`, but open a follow-up issue/PR to fix the docs before merging.

## Build & test

```bash
mvn -B -q verify
```

CI runs this on every push and pull request.