Audit of 85b819a, reading only: nothing was built, run or edited. "Confirmed" means I traced the code path, not that I reproduced it.

Abbreviations:
- `LIB` = `common/src/app/common/logic/libraries.cljc`
- `CTN` = `common/src/app/common/types/container.cljc`
- `TOK` = `common/src/app/common/types/token.cljc`
- `APP`, `PROP` = `frontend/src/app/main/data/workspace/tokens/{application,propagation}.cljs`
- `WLIB` = `frontend/src/app/main/data/workspace/libraries.cljs`
- `PLG` = `frontend/src/app/plugins/`

## Mapping table

**Sync attrs that have a token mapping:** fills, strokes, r1-r4, x, y, width, height, rotation, opacity, shadow, font-family, font-size, font-weight, letter-spacing, line-height, layout-padding, layout-item-margin, layout-item-min/max-w/h.

**Sync attrs with no token mapping:**

| Attrs | Verdict |
|---|---|
| layout-gap | **Bug**: tokens exist (known #1) |
| content (text) | **Bug on variant switch** (#3) |
| layout-gap-type, layout-padding-type, layout-item-margin-type | No token; type can desync from sides |
| font-style | Written by font-weight tokens |
| name, hide-fill-on-export, position-data, hidden, blocked, grow-type, text-align, stroke-width/fill-color/fill-opacity (deprecated), type, selrect, points, locked, proportion, proportion-lock, transform, transform-inverse, blend-mode, blur, background-blur, masked-group, constraints-h/v, fixed-scroll, bool-type, bool-content, exports, grids, show-content, layout, layout-align-content/items, layout-flex-dir, layout-justify-content/items, layout-wrap-type, layout-grid-dir/rows/columns/cells, layout-item-h/v-sizing, -absolute, -z-index, -align-self | No token type exists |

**Token attrs with a broken direction:**

| Token attr | Main to copy | Marks override on a copy |
|---|---|---|
| row-gap, column-gap | no | no |
| text-case, text-decoration | **no** | **no** |
| p1-p4, m1-m4 | yes | **no** |
| typography | yes (via font attrs) | **no** |
| others | yes | yes |

**Not in `sync-attrs` at all:** flip-x/y, interactions, hide-in-viewer, image `metadata`, svg-attrs, plugin-data.

**Coarse groups** (`common/src/app/common/types/component.cljc:48-134`):
- geometry = position + size + rotation, so an x/y or width token on a copy blocks all three.
- radius = four corners.
- layer-effects = opacity + blend-mode.
- blur = blur + background-blur.
- All four paddings, all four margins, and both gaps.

## Confirmed by reading

1. **Padding, margin, gap, typography, text-case and text-decoration tokens on a copy are not recorded as overrides.**
   - Evidence: `CTN:611-640` maps through `TOK:427`, which returns `:p1`, `:typography` etc. These have no sync group. The value is then written with `ignore-touched`.
   - User sees: the override reverts on the next main edit.
   - Repro: apply a padding token to a copy, then change the main's fill.

2. **text-case and text-decoration token names never sync to copies.**
   - Evidence: `TOK:475-476` handles them, but `generate-update-tokens` (`LIB:1912`) only iterates `sync-attrs`, which lacks both.
   - Repro: apply a textCase token to a main label, inspect the copy's tokens, then change the token.

3. **Variant switch loses text colour/typography overrides.**
   - Evidence: `update-attrs-on-switch` (`LIB:2495-2678`) copies `:content`, but `:content` maps to no token attrs. The new shape keeps the main's token name, and `component-swap` propagates tokens immediately (`WLIB:1177`).
   - Repro: main label has a fill token; override the colour on a copy; switch variant.

4. **Tokenising a main later overwrites text overrides on copies.**
   - Evidence: a raw text override touches only `content-group`/`text-content-attribute`. Token sync checks `text-font-group`/`fill-group`, so the copy receives the token name.
   - Repro: override font size on a copy, apply a font-size token to the main, then edit that token.

5. **Tokens with equal resolved values on one shape: only one updates.**
   - Evidence: `PROP:64-93` groups attrs by value; `PROP:130` runs a single action per group, picked by `some`.
   - Repro: on a board, set radius and stroke-width tokens both to 4, then change both to 8.
   - `modify-token-all-types` uses different values for these, so it misses this.

6. **Margin tokens do not update on other pages.**
   - Evidence: `shape-ids-with-layout-parent` in `APP` looks up the current page's objects and ignores its `page-id`.
   - Repro: use a margin token on page 2, edit it from page 1.

7. **No layout reflow on other pages after token changes.**
   - Evidence: `frontend/src/app/main/data/workspace/shape_layout.cljs:432` and `:695` emit `:layout/update` without `:page-id`. The handler then drops ids not on the current page.
   - User sees: hug containers keep their old size.
   - Repro: put mains on page 2 and edit a padding token from page 1.
   - Off-page auto-size texts are also skipped, but WASM corrects those when the page opens.

8. **Children of grid layouts do not sync layout-item attrs.**
   - Evidence: `updatable-attrs` (`LIB:55`) excludes them, and the replacement sync runs only for `flex-layout?` (`LIB:1079`). Reset has the same gap.
   - Affected: fill/fix, min/max, margin, align-self, absolute, z-index.
   - Repro: change a grid child to Fill in the main.

9. **Raw min/max/margin on a component root never reaches instances.**
   - Evidence: `CTN:287-299` strips them on instantiation, and sync covers only auto/fix sizing (`LIB:2707`). The comment there says this is intentional.
   - However, `generate-update-tokens` does sync their token names. A copy root's own margin token is therefore removed on the next main sync, while its value stays.

10. **Variant switch drops layout-item overrides on inner children.**
    - Evidence: same `updatable-attrs` exclusion; only the root is preserved.
    - Repro: set an inner child of a copy to Fill, then switch.

11. **Overrides are matched across variants by layer name, ancestor types and order.**
    - Evidence: `common/src/app/common/logic/variants.cljc:83-111`. Renamed layers lose overrides, and a swapped child with no match is deleted (`:126-138`).
    - Repro: name the layer "icon" in A and "Icon" in B, swap it in a copy, then switch.

12. **Updating a library colour or typography marks copies as overridden.**
    - Evidence: `LIB:725-776` writes without `ignore-touched`.
    - User sees: later fill or text-style changes in the main do not cascade.
    - Repro: main uses a library colour; edit that colour; then change the main's fill.

13. **Typing a gap value leaves the gap token attached.**
    - Evidence: `common/src/app/common/logic/shapes.cljc:29` uses the same missing `:layout-gap` mapping as known #1. The next propagation reverts the manual value.

14. **Token rename gaps.**
    - Plugin `token.name = …` only calls `update-token`, with no remap, so shapes and aliases keep the old name.
    - UI remap (`tokens/remapping.cljs`) renames all references, but `update-token` renames only the selected set. A same-named token in a dark set stops matching.
    - Files consuming the library are not remapped.

15. **External token changes made while a file is closed are not applied on open.**
    - Evidence: `propagate-workspace-tokens` has no caller at workspace start. `notify-sync-file` checks only components, colours and typographies.

16. **Plugin differences from the UI:**
    - `applyToken`/`applyToShapes` toggle: repeating the call **removes** the token (`toggle-token` in `APP`).
    - They act only on the active page and give no error otherwise.
    - `swapComponent` keeps overrides (`PLG/shape.cljs:1600`); the UI swap does not (`WLIB:1217`).
    - `isVariantHead` looks in the current file, so library copies return false (`PLG/shape.cljs:1882`).
    - `resize` sets both axes to Fix, even if only one changes (`PLG/shape.cljs:1065-1082`).
    - `component.addVariant()` does nothing when the main is on another page.

## Suspected

17. **`transformInVariant()` off-page** may create a stray board: it has no page check and reads the open page's objects (`variants.cljs`, `transform-in-variant-stream`).
18. **Stale main size pushed to copies.** Following #7, an off-page main keeps its old hug size, and its sync could copy that size over a correctly laid-out copy.
19. **Junk keys in `layout-padding`.** Following #5, equal width, padding and gap values may send gap attrs to the padding function.
20. **Libraries nested across files** (A → B → C) appear to need B opened and updated before C sees A's change.

## Tests and comments

- Disabled: `copy-nested-3` (`frontend/test/frontend_tests/logic/copying_and_duplicating_test.cljs:390`). It is the only disabled test I found in the component/token test directories.
- `PROP:258` FIXME: propagation should be a single changes-builder commit.
- No test found for: grid-child sync, tokens on text during variant switch, padding/typography token overrides on copies, or library colour sync and touched marks.
- In `render-wasm` I only grepped the layout and text code for TODO/FIXME and ignored tests; nothing relevant turned up. I did not audit its layout maths.

**Fix first:** #1, #3, #5, #7 and #12. They silently break cascading in ordinary token-based work.