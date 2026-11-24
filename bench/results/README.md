# Results

Only the sessions behind the numbers on the site are kept here:

| Session | What it measured |
| --- | --- |
| `full-2` | The whole field: cold, warm and hot start, HOME, search, scroll, memory and footprint, n=30, animation scale 0 and 1 |
| `goal-final` | Cold, warm and hot start and HOME for the final build, n=30 |
| `goal-final-kbd` | Search with the soft keyboard, n=20 |
| `renderer-starts` | Cold, warm and hot start per renderer mode, n=30 |

Each session has the raw rows (`<session>.jsonl`) and summaries (`summary-<session>.{md,csv,html}`).
Local paths in the rows are replaced with `<repo>`, `<android>` and `<bench>`.

All numbers come from an x86_64 Android emulator (AVD `palma-api36`), not from phones.

Tachyon was measured as Palma Launcher 0.1.0, whose default config pinned seven apps on Home.
Since 0.2.0 a fresh install has no pins and shows four lines of help, so a new run measures
that Home. To repeat the old setup, push `android/fixtures/assets/default-config.json` as the
launcher's `config.json` first.
