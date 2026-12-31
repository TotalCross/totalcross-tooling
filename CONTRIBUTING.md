<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Contributing

Read `AGENTS.md` and the applicable project instructions before changing code.
Keep each plugin's build and release process independent during this migration.

Run focused project checks first, then run repository governance checks:

    python3 tools/check-license-headers.py
    python3 -m unittest discover -s tests/license_headers -p 'test_*.py'

Preserve historical authorship, third-party notices, and separately licensed
material. Do not add obsolete contact email addresses to current content.

The root `LICENSE` is Apache-2.0 by default. Before adding or changing a
project with its own `LICENSE`, follow that project license for its source,
documentation, distributions, headers, and notices; its declaration takes
precedence over the root default. Update `NOTICE` and
`tools/license-policy.json` when creating such an exception.

When changing migration metadata, also run:

    python3 tools/check-imported-history.py --source-root ../tooling-migration/source

## Testing SDK selection in Preview and Run

Treat every JAR or ZIP listed in the project model, `--classpath` or
`totalcross-preview.json` as required, including auxiliary libraries.
Keep optional dependencies out of these lists until they exist. A missing
archive must stop SDK selection even if another SDK is available under
`lib`. Restore the reported file or remove the stale reference, refresh the
project model and restart Preview or Run. Build output and resource directories
may be absent before compilation. With no explicit selection, automatic
discovery still works. Local SDKs are inspected by version and capabilities.

From `tooling-java`, run `./gradlew :tooling-cli:test`. For an offline smoke
test, remove the selected JAR, leave another SDK under `lib`, and start
Preview with `--offline --once`. Check that the error names the missing path
before any frame appears. Remove the alternate SDK and restore the original
to confirm recovery.

Use valid UTF-8 JSON for Preview configuration, project models and session
descriptors. Write paths as JSON strings. For example,
`{"dependencyPaths":["SDK [local]/S\u00e3o/totalcross-sdk.jar"]}`
selects a path containing São. Brackets inside strings are part of the path.
Use doubled backslashes for Windows separators. Do not repeat object keys or
mix non-string values into path arrays. Invalid configuration stops startup
before SDK discovery. The command line accepts ordinary file paths and does
not apply JSON decoding to `--classpath`.
