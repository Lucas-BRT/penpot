Nothing was run or edited: test coverage comes from test names and greps, and the commands are untested. Paths are relative to `/home/lucasbrt/Projects/penpot` unless absolute.

**Main finding:** `plugins/apps/` already has two Plugin API suites. Extend them rather than starting from zero.
- **`composable-test-suite`** expands `OpSequence`, `OpOptional` and `OpOneOf` into every combination.
  - It has 7 cases (`src/composable-tests/cases.ts:17-23`): main edit syncs, override survives, nested precedence at depth 0–2, variant switch per level, sub-head delete, main reorder, and child moved out.
  - It has no swap, token, undo or detach operations.
  - Its headless mode is mocked only. For live use, open the plugin panel in a scratch file.
- **`plugin-api-test-suite`** has `components`, `variants`, `tokens`, `layout`, `library` and `management` tests in `src/tests/*.test.ts`. It runs live or mocked (`ci/run-ci.ts:12-32`).

## 1. Unit-test infrastructure

**Common helpers** (`common/src/app/common/test_helpers/`)
- **`compositions.cljc` (tho):**
  - Builders: `add-simple-component-with-copy` :120, `add-nested-component-with-copy` :211, `add-two-levels-nested-component-with-copy` :292.
  - Actions: `propagate-component-changes` :369, `swap-component-in-shape` :428 (`:keep-touched? true` mimics a variant switch), `update-bottom-color` :496, `reset-overrides` :515, `delete-shape` :541, `duplicate-shape` :558.
- **`components.cljc` (thc):** `make-component` :26, `instantiate-component` :87 (`:parent-label`, `:library`, `:children-labels`), `component-swap` :149.
- **`variants.cljc` (thv):** `add-variant` :15, `-two-properties` :35, `-with-child` :49, `-with-copy` :65 (nested instances), `-with-text` :79.
- **`tokens.cljc`:** `sample-file-with-tokens` :51, `apply-token-to-shape` :103.
- **`files.cljc` (thf):** `sample-file` :24, `validate-file!` :53, `apply-changes` :65 (validates by default), `apply-undo-changes` :72, `dump-file` :204.
- **`shapes.cljc` (ths):** `add-sample-shape` :35, `get-shape` :58.

```clojure
(t/use-fixtures :each thi/test-fixture)
(-> (thf/sample-file :file1)
    (thv/add-variant-with-child :v :c1 :r1 :c2 :r2 :ch1 :ch2)
    (thc/instantiate-component :c1 :copy)
    (tho/swap-component-in-shape :copy :c2 {:keep-touched? true}))
```

**Frontend helpers** (`frontend/test/frontend_tests/`)
- `helpers/state.cljs`: `setup-store` :35, `run-store` :53, `run-store-promise` :86.
- `tokens/helpers/state.cljs`: `run-store-async` :110.
- `helpers/wasm.cljs`: `setup-wasm-mocks!` :187. Layout is mocked, so real flex geometry needs live tests.
- `composable_tests/comp/nodes.cljs`: `make-nested-component` :515, `swap-component` :643, `make-variant-container` :791, `switch-variant` :864, `sync-from-library` :924, `undo` :955.
- Token and component template: `logic/components_and_tokens.cljs:141`.

**Playwright e2e:** `WorkspacePage` and `WasmWorkspacePage` (`frontend/playwright/ui/pages/`) use mocked RPC. `variants.spec.js` covers create, duplicate, cut/paste and drag. `components.spec.js` has one test. `tokens/*.spec.js` is broad.

**Already covered**

| Area | Where |
|---|---|
| Sync, touched, reset, detach with nesting, swap slots | `common/test/common_tests/logic/comp_*`, `swap_*` |
| Variant switch (73 tests): overrides, nested, text, sizing, undo | `variants_switch_test.cljc` |
| Variant properties, reparent, paste | `variants_test`, `variants_reparent_test`, `variants_paste_test` |
| Flex sync with swapped children | `comp_flex_interactions_test.cljc` |
| Hug/fill repair | frontend `data/workspace_hug_parents_test.cljs` |
| Token change, removal or edit in main, then copy; token values on instantiate and swap | `components_and_tokens.cljs` |
| Sweeps for precedence, swap and variant switch across 3 levels; single undo | `composable_tests/comp/sync_test.cljs:152-325` |

**Evident gaps**
- Tokens with variants: `variants_switch_test` never touches applied tokens, and I found no test name combining the two.
- Token propagation through nested components (depth 2 or more), and theme or set switches cascading to copies.
- Token override on a copy, followed by a swap, switch or reset.
- Spacing tokens on a flex main with nested hug/fill copies, checked with real geometry.
- Long mixed chains (override, switch, swap, main edit, undo, redo) that run `validate()` at each step.

## 2. Commands

**From `common/`** (`.serena/memories/common/testing.md`)
- JVM: `clojure -M:dev:test --focus common-tests.logic.variants-switch-test[/test-basic-switch]`
- JS: `pnpm run test:quiet -- --focus <ns>[/<var>]`

**From `frontend/`** (`.serena/memories/frontend/testing.md`)
- `pnpm run test:quiet -- --focus frontend-tests.logic.components-and-tokens/change-token-in-main`
- After one build: `node target/tests/test.js --focus …`
- The memory's example var `change-spacing-token-in-main-updates-copy-layout` does not exist in that file.

**Suites, from `plugins/`**
- `TEST_FILTER=… pnpm --filter composable-test-suite run test:ci`
- `pnpm --filter plugin-api-test-suite run test:ci:mocked`
- Live: `test:ci` with `PENPOT_BASE_URL`, `E2E_LOGIN_EMAIL` and `E2E_LOGIN_PASSWORD`. It creates and then deletes its own projects and teams.
- Headless runs use Chromium, but only Firefox is in `~/.cache/ms-playwright`. The mocked runs also need a built frontend, and `frontend/resources/public/index.html` is missing.

**Environment:** the host PATH has no `clojure` or `pnpm`. The `penpotapp/devenv:latest` image and `penpotdev_user_data` volume exist, but no devenv container is running. This one-shot form is adapted from `manage.sh:1467-1485`:

```bash
docker run -t --rm \
  --mount source=penpotdev_user_data,type=volume,target=/home/penpot/ \
  --mount source=/home/lucasbrt/Projects/penpot,type=bind,target=/home/penpot/penpot \
  -e EXTERNAL_UID=$(id -u) -w /home/penpot/penpot/common \
  penpotapp/devenv:latest sudo -EH -u penpot clojure -M:dev:test --focus <ns>
```

`common/node_modules` is missing, so JS tests there need an install first. `frontend/` already has `node_modules` and a compiled test bundle.

**Repo rules** (`AGENTS.md`, `.serena/memories/testing.md`)
- Never pipe test output to filters.
- Write tests in English.
- Use separate `deftest`s, not `doseq` over cases.
- Register new namespaces in `common_tests/runner.cljc` or `frontend_tests/runner.cljs`.
- Do not add or run `frontend/playwright` tests unless explicitly asked.

## 3. Plugin API (`plugins/libs/plugin-types/index.d.ts`)

- **Shape** :4354-4568
  - Predicates: `isComponentInstance`, `isComponentMainInstance`, `isComponentCopyInstance`, `isComponentRoot`, `isComponentHead`, `isVariantHead`.
  - Navigation: `componentRefShape`, `componentRoot`, `componentHead`, `component`.
  - Actions: `detach`, `swapComponent(component)`, `resetOverrides`, `updateMain`, `switchVariant(pos, value)`, `combineAsVariants(ids)`, `applyToken(token, props?)`, `clone`.
- **Library** :2987-3292: `createComponent(shapes)`, `instance`, `mainInstance`, `duplicate`, `remove`, `restore`, `isVariant`, `transformInVariant`, `connectLibrary(id)`, `tokensSource`.
- **Variants:** `penpot.createVariantFromComponents(boards)` :1633; `addVariant`, `setVariantProperty(pos, value)`, `variantProps`, `variantError` :3190; `properties`, `currentValues`, `addProperty`, `renameProperty`, `removeProperty`, `variantComponents` :6172.
- **Flex:** `addFlexLayout()` :324; `dir`, `wrap`, gaps, paddings, `horizontalSizing`/`verticalSizing` (`fix|fill|auto`) :659, :2176; `layoutChild` :2877.
- **Tokens** :5002-5932: `library.local.tokens.addSet`, `addTheme`; `set.addToken({type,name,value})`, `toggleActive`; `theme.addSet`, `removeSet`; `token.applyToShapes`, `applyToSelected`, `resolvedValue`.
- **Pages and files:** `createPage` :1570, `openPage` :1586, `project.createFile({name})` :886, `file.open()` :933, `penpotMgmt.openFile(id)` :1035.
- **Checks:** `file.validate()` :2043, `waitForLayoutUpdate` :1645, `waitForSave` :1663.
- **Undo:** only `history.undoBlockBegin` and `undoBlockFinish` :2734. There is no `undo()`, so press Ctrl+Z through `ui()`.

## 4. `/home/lucasbrt/Projects/penpot-local/agente`

**How scripts talk to the session**
- `agente.py:8-25` keeps headless Firefox open on the file in `file-id` and connects MCP. It polls for `cmd.py`, executes it with `g` (the page) and `say`, then writes `cmd.out`.
- `ferramentas/px.py`: `run(js)` :4 calls MCP `execute_code` and exits the process on error. `export(id, path)` :8 saves a PNG. `ui(code)` :12 uses the `cmd.py` channel. `page(name)` :20 returns a JS prefix that opens a page. `until(js)` :21 polls.
- `lib.py` execs `px.py` and adds JS build helpers specific to the user's design file.

**Isolated file: yes, per the source**
- `abrir.py:3` already switches between two known files, one of them `repro-padding-token`.
- `penpotMgmt` is available inside `execute_code` (`mcp/packages/plugin/src/task-handlers/ExecuteCodeTaskHandler.ts:27`). `createFile` needs only `content:write` (`frontend/src/app/plugins/management.cljs:412`). I did not confirm that `createProject`, which needs `manage:projects`, is granted.
- `touch.py` hardcodes the real file's ID and posts `update-file`. Do not reuse it for QA.

**Two parallel sessions: supported by the server, not by these scripts**
- The 2.20.2 MCP server keeps several sessions per user, even two tabs on one file (`mcp/packages/server/src/PluginBridge.sessions.test.ts`).
- With two connected, a call without `sessionId` fails. `run` and `export` never send one, so connecting a second session **breaks the existing scripts** until they do.
- A second browser needs its own profile, because `perfil` is locked by the running agent. It also needs its own `cmd.py`/`cmd.out` directory, since `AG` is hardcoded at `px.py:11`.
- A lighter option is a second tab via `g.context.new_page()`. It has the same `sessionId` requirement.