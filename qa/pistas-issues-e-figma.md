# Penpot 2.20.2 for modular design: known bugs and Figma gaps

**Main finding:** the refactor that fixes most sync and override bugs is not in 2.20.2. Epic [#12294](https://github.com/penpot/penpot/issues/12294) landed as PR [#13997](https://github.com/penpot/penpot/pull/13997), merged to `develop` on 2026-12-24 for milestone 2.21.0. I found no 2.21.0 release date. The [2.20.2 changelog](https://github.com/penpot/penpot/blob/2.20.2/CHANGES.md) lists only security fixes.

**How I checked:** I read issues and docs but reproduced nothing. Milestones are targets, not promises. "–" means no milestone.

## A) Known bugs

### Open: sync and overrides

| Issue | Milestone | Impact |
|---|---|---|
| [#13036](https://github.com/penpot/penpot/issues/13036) Copy text/icons revert to main | – | Edits on copies are silently lost |
| [#13910](https://github.com/penpot/penpot/issues/13910) Library update with a color change skips text and font size | 2.21.0 | Copy is wrongly marked overridden and stops following the main's text (seen on 2.20.1-RC1) |
| [#13912](https://github.com/penpot/penpot/issues/13912) Recoloring one word blocks main changes | 2.21.0 | On 2.20.1-RC1 that text gets no main changes at all |
| [#8826](https://github.com/penpot/penpot/issues/8826) API-made copies render the main's text | – | Override is stored but not shown on canvas or in export |
| [#5923](https://github.com/penpot/penpot/issues/5923) Reset overrides also resets 100% sizing | – | Fill must be reapplied |
| [#13931](https://github.com/penpot/penpot/issues/13931) Flipping a main skips rotated copies | 2.21.0 | Copies diverge |
| [#13174](https://github.com/penpot/penpot/issues/13174) Drawing a board pulls hidden children out of copies | – | Breaks copies |
| [#8266](https://github.com/penpot/penpot/issues/8266) Library update changes variant overrides | – | No reliable repro yet |

### Open: variants and swap

| Issue | Milestone | Impact |
|---|---|---|
| [#12284](https://github.com/penpot/penpot/issues/12284) Nested text override lost on variant switch | 2.21.0 | Labels return to default |
| [#13909](https://github.com/penpot/penpot/issues/13909) Font size lost on switch | 2.21.0 | Text and color survive |
| [#13911](https://github.com/penpot/penpot/issues/13911) Flip lost on switch | 2.21.0 | Affects directional icons |
| [#13933](https://github.com/penpot/penpot/issues/13933) Nested variant switch keeps the old swap and fill | 2.21.0 | Shows the wrong variant content |
| [#7474](https://github.com/penpot/penpot/issues/7474) Proportional scale lost on switch | – | Strokes reset |
| [#13884](https://github.com/penpot/penpot/issues/13884) Swap drops tokens and hidden state | – | Icon colors must be redone |
| [#13885](https://github.com/penpot/penpot/issues/13885) Swapping a hidden nested copy does nothing | – | Seen on 2.20.1; swap first, then hide |
| [#13930](https://github.com/penpot/penpot/issues/13930) Swap resets constraints | 2.21.0 | Resize behavior breaks |
| [#13003](https://github.com/penpot/penpot/issues/13003) Swapped nested copy lands outside its parent | – | Misplaced icons |
| [#13917](https://github.com/penpot/penpot/issues/13917) Moving a nested piece in the main undoes swaps | 2.21.0 | Restructuring a main loses work |
| [#13640](https://github.com/penpot/penpot/issues/13640) Duplicate variant name leaves an invalid variant | 2.21.0 | Keep names unique |
| [#14097](https://github.com/penpot/penpot/issues/14097) Multi-select can reset variant properties | – | Reported 2026-12-29 |

### Open: rejected saves (most serious)

| Issue | Milestone | Impact |
|---|---|---|
| [#13246](https://github.com/penpot/penpot/issues/13246) Copy points to a shape its main lacks | 2.20.3 | Save rejected |
| [#13245](https://github.com/penpot/penpot/issues/13245) Invalid variant after library sync or rename | 2.20.3 | Save rejected |
| [#11417](https://github.com/penpot/penpot/issues/11417) Main changed from flex to grid | – | Copy children reversed, then integrity error |
| [#10611](https://github.com/penpot/penpot/issues/10611) Plugin API can delete or move shapes inside copies | – | Corrupts copies |

### Open: layout and text

| Issue | Milestone | Impact |
|---|---|---|
| [#13403](https://github.com/penpot/penpot/issues/13403) Fit parent with a single fill child | – | Both collapse to 0.01 px |
| [#13039](https://github.com/penpot/penpot/issues/13039) Fit copy keeps old label width | – | Wrong button and tab widths |
| [#7598](https://github.com/penpot/penpot/issues/7598), [#8013](https://github.com/penpot/penpot/issues/8013) Flex 100% inside grid does not resize | – | Avoid this nesting |
| [#7589](https://github.com/penpot/penpot/issues/7589) Auto-width text reverts in a flex variant | – | Hug labels unreliable |
| [#7372](https://github.com/penpot/penpot/issues/7372) Resize-to-fit displaces other variants | – | Scrambles the set |
| [#12206](https://github.com/penpot/penpot/issues/12206), [#10806](https://github.com/penpot/penpot/issues/10806) Offsets in complex nested components | – | Dashboards affected |

### Open: tokens and libraries

| Issue | Milestone | Impact |
|---|---|---|
| [#13517](https://github.com/penpot/penpot/issues/13517), [#13454](https://github.com/penpot/penpot/issues/13454) Token value set by API does not reach shapes | 2.21.0 | Edit in the UI |
| [#13736](https://github.com/penpot/penpot/issues/13736) `applyToken` toggles | – | A second call removes the token |
| [#13081](https://github.com/penpot/penpot/issues/13081), [#13082](https://github.com/penpot/penpot/issues/13082) Fast theme switching leaves stale values | – | Switch one theme at a time |
| [#12061](https://github.com/penpot/penpot/issues/12061) Deleting a theme or set freezes large files | – | Change never saved |
| [#13121](https://github.com/penpot/penpot/issues/13121) Proportional scaling drops tokens | – | Bindings lost |
| [#13907](https://github.com/penpot/penpot/issues/13907) Update notice disappears | 2.21.0 | Check Assets > Updates |
| [#9830](https://github.com/penpot/penpot/issues/9830) Dismissing an update does not prevent it | – | No safe deferral |
| [#14031](https://github.com/penpot/penpot/issues/14031) Restoring an old library version detaches copies | – | Permanent detach in consumer files |

### Open: performance, plugins and MCP

| Issue | Impact |
|---|---|
| [#9344](https://github.com/penpot/penpot/issues/9344), [#12855](https://github.com/penpot/penpot/issues/12855), [#12802](https://github.com/penpot/penpot/issues/12802) | Main-to-copy propagation freezes the UI |
| [#13049](https://github.com/penpot/penpot/issues/13049), [#13468](https://github.com/penpot/penpot/issues/13468) | Variant switch freezes; creating one took about 2.5 minutes in a large set |
| [#12060](https://github.com/penpot/penpot/issues/12060) | Plugin tasks take 90–120 s on huge files |
| [#13639](https://github.com/penpot/penpot/issues/13639) | API allows a component to contain itself, which freezes the file |
| [#13409](https://github.com/penpot/penpot/issues/13409) | `switchVariant` silently does nothing when given a property value; seen on self-hosted 2.18.7 |
| [#13213](https://github.com/penpot/penpot/issues/13213) | `Library.components` returns only the first variant |
| [#13412](https://github.com/penpot/penpot/issues/13412) | No cross-page move; deleting a main deletes the component |
| [#13420](https://github.com/penpot/penpot/issues/13420) | Agents block on the library-update dialog |
| [#12003](https://github.com/penpot/penpot/issues/12003), [#12885](https://github.com/penpot/penpot/issues/12885) | Self-hosted MCP connection failures |

### Closed, but fixed only for 2.21.0 (assume still present in 2.20.2)
- [#13536](https://github.com/penpot/penpot/issues/13536): copies on other pages keep stale layout.
- [#13698](https://github.com/penpot/penpot/issues/13698): grouping or moving shapes inside a main fails to save.
- [#13700](https://github.com/penpot/penpot/issues/13700): pasting a broken copy fails to save.
- [#13727](https://github.com/penpot/penpot/issues/13727): invalid-variant save rejection on 2.20.
- [#13020](https://github.com/penpot/penpot/issues/13020): theme switching freezes large files.
- [#13083](https://github.com/penpot/penpot/issues/13083): deleting a token does not update shapes.
- [#13886](https://github.com/penpot/penpot/issues/13886): closed files keep old library token values.
- [#12968](https://github.com/penpot/penpot/issues/12968): slow variant switch with WebGL.
- [#12913](https://github.com/penpot/penpot/issues/12913): undo freezes with many components.

### Already fixed by 2.20.2
- **2.17.1:** overrides lost after a variant switch, [#10588](https://github.com/penpot/penpot/issues/10588).
- **2.20.0:** fill copies using the main's width, [#13015](https://github.com/penpot/penpot/issues/13015).
- **2.20.0:** auto-height text reset on sync, [#13065](https://github.com/penpot/penpot/issues/13065).
- **2.20.0:** crash on library update, [#12576](https://github.com/penpot/penpot/issues/12576).

**Forum:** Penpot's [FAQ](https://community.penpot.app/t/how-do-components-variants-and-libraries-work-together/11319) says overrides "aren't guaranteed to carry over cleanly" when switching variants.

## B) Figma features compared with Penpot 2.20.2

Penpot docs were read at the 2.20.2 tag: [components](https://github.com/penpot/penpot/blob/2.20.2/docs/user-guide/design-systems/components.njk), [variants](https://github.com/penpot/penpot/blob/2.20.2/docs/user-guide/design-systems/variants.njk), [libraries](https://github.com/penpot/penpot/blob/2.20.2/docs/user-guide/design-systems/libraries.njk), [tokens](https://github.com/penpot/penpot/blob/2.20.2/docs/user-guide/design-systems/design-tokens.njk), [layouts](https://github.com/penpot/penpot/blob/2.20.2/docs/user-guide/designing/flexible-layouts.njk). "Defined", "Planned" and "Coming soon" are statuses on the [roadmap](https://penpot.app/roadmap).

| Figma feature | Penpot 2.20.2 | Workaround | Impact |
|---|---|---|---|
| [Variant property / component sets](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | Yes, since 2.10 | – | High |
| [Boolean property](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | **No.** The toggle (2.12) only switches true/false variants. Defined, [#11963](https://github.com/penpot/penpot/issues/11963) | Hide the layer, or a small show/hide sub-component | High |
| [Text property](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | **No.** Defined | Edit text on the canvas | Medium |
| [Instance swap + preferred values](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | **Partial.** Swap menu only; same-level library items come first | Group swappable pieces in one folder | High |
| [Slots](https://help.figma.com/hc/en-us/articles/38231200344599-Create-and-use-slots-to-build-flexible-components-in-Figma-Design) | **No.** Defined, [#11710](https://github.com/penpot/penpot/issues/11710). Copies cannot take new children, [#4631](https://github.com/penpot/penpot/issues/4631) | Placeholder component, swapped per screen | High |
| [Expose nested instances](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | **No.** Planned, [#11738](https://github.com/penpot/penpot/issues/11738) | Deep-select (Ctrl+click) | High |
| [Simplified instances](https://help.figma.com/hc/en-us/articles/5579474826519-Explore-component-properties) | No, but Figma is deprecating it from 2026-03-23 | – | Low |
| [Modes per frame/layer](https://help.figma.com/hc/en-us/articles/15343816063383-Modes-for-variables) | **Partial.** Themes apply to the whole file, [#11278](https://github.com/penpot/penpot/issues/11278) | One file per theme, sharing a token library | High |
| [Variables](https://help.figma.com/hc/en-us/articles/14506821864087-Overview-of-variables-collections-and-modes) | **Partial.** Aliases, math, themes; shared by library since 2.19 | – | Medium |
| [Variable scoping](https://help.figma.com/hc/en-us/articles/15145852043927-Create-and-manage-variables-and-collections) | **Partial.** Token type limits use; no custom scope found | Naming convention | Low |
| [Visibility bound to a variable](https://help.figma.com/hc/en-us/articles/15343107263511-Apply-variables-to-designs) | **No.** [Source](https://github.com/penpot/penpot/blob/2.20.2/common/src/app/common/types/token.cljc) has no visibility attribute for tokens | Variants | Medium |
| [Multi-edit variants](https://help.figma.com/hc/en-us/articles/21635177948567-Edit-objects-on-the-canvas-in-bulk) | **Partial.** Bulk property values only; no matching-layer edit documented | Build variants from a shared base component | High |
| [Interactive components](https://help.figma.com/hc/en-us/articles/360061175334-Create-interactive-components-with-variants) | **No.** Defined, [#11723](https://github.com/penpot/penpot/issues/11723) | Overlays or duplicate boards | Medium |
| [Reset / push to main](https://help.figma.com/hc/en-us/articles/360039150733-Apply-changes-to-instances) | **Yes.** Push also reaches connected libraries; Figma's is same-file only. No per-property reset documented | – | High |
| [Min/max size](https://help.figma.com/hc/en-us/articles/360040451373-Guide-to-auto-layout) | **Partial.** Only when sizing is Fill, [#13053](https://github.com/penpot/penpot/issues/13053) | Wrap in a fill child | Medium |
| [Wrap](https://help.figma.com/hc/en-us/articles/31289464393751-Use-the-horizontal-and-vertical-flows-in-auto-layout) | Yes | – | – |
| [Grid](https://help.figma.com/hc/en-us/articles/31289469907863-Use-the-grid-auto-layout-flow) | Yes, since 2.0, with named areas and fr units | – | – |
| [Absolute position](https://help.figma.com/hc/en-us/articles/360040451373-Guide-to-auto-layout) | Yes, since 1.18 | – | – |
| [Truncation / max lines](https://help.figma.com/hc/en-us/articles/360039956634-Explore-text-properties) | **No**, [#4426](https://github.com/penpot/penpot/issues/4426) | Clipped board, or a typed "…" | Medium |
| [Sections](https://help.figma.com/hc/en-us/articles/9771500257687-Organize-your-canvas-with-sections) | No equivalent found in docs or issues | Pages and boards | Low |
| [Branching](https://help.figma.com/hc/en-us/articles/360063144053-Guide-to-branching) (not on Starter or Professional) | **No.** Coming soon, 2.22.0, [#12208](https://github.com/penpot/penpot/issues/12208) | Saved versions or a duplicate file | High for shared libraries |
| [Library publishing](https://help.figma.com/hc/en-us/articles/360041051154-Guide-to-libraries-in-Figma) | **Partial.** Whole file, same team only ([#10822](https://github.com/penpot/penpot/issues/10822)); cannot hide internal pieces ([#13335](https://github.com/penpot/penpot/issues/13335)) | Prefix internals with `_` | Medium |
| [Library analytics](https://help.figma.com/hc/en-us/articles/360039238353-View-and-explore-library-analytics) (paid plans) | None found in docs | Plugin script | Low |
| [Code Connect](https://developers.figma.com/docs/code-connect/) | **No**, [#11360](https://github.com/penpot/penpot/issues/11360). Inspect gives CSS/HTML/SVG | Component annotations with the code name | Medium |
| [Styles](https://help.figma.com/hc/en-us/articles/360039820134-Manage-and-share-styles) | **Partial.** Color and typography assets; no effect styles documented | Shadow tokens | Low |

## Not verified
- Figma rows other than component properties, push/reset and the variables overview come from help-center search extracts, not full pages.
- "None found" means absent from the docs and issues I searched, not proven absent.
- Some older issues (#7372, #7474, #7589, #7598, #8013) may no longer reproduce on 2.20.2.
- GitHub search returned nothing for several terms (e.g. "hug text", "layout wrap"), so the bug list may be incomplete.