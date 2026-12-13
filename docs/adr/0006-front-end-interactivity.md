# ADR-0006: Front-end interactivity and styling

Status: Accepted, 10 Dec 2026 (decided while building the Module 1 pages). The styling part is superseded by [ADR-0008](0008-theme-of-the-installation.md)

## Context

ADR-0001 settled on server-rendered pages with "no separate frontend build, no npm; interactivity, where needed, through small vendored scripts", without naming the scripts. Module 1 is the first module whose pages need behaviour that HTML forms cannot give:

- the stand-ins for Plh are an ordered list, and a multi-select loses the order;
- actions that cannot be undone (enacting a change set, correcting a name on every date) need a confirmation;
- the structure page changes its date often, and redrawing the whole page each time adds nothing.

Two sibling applications already made this choice, and code and habits move between them:

| | Tawqi | Balaka (`github.com/artivisi/balaka`) |
|---|---|---|
| Scripts | HTMX 2 and the CSP build of Alpine.js, vendored | HTMX 2.0.10 and the CSP build of Alpine.js 3.15.12, vendored |
| CSS | One plain stylesheet | Tailwind 4, built during the Maven build by `frontend-maven-plugin`, which installs Node and npm |
| Content Security Policy | Strict | Nonce-based, also allowing two script CDNs and Google Fonts |

## Options

| Option | For | Against |
|---|---|---|
| HTMX | Shared with both siblings; partial page updates without writing JavaScript | One more library; every endpoint it calls must also work without it |
| Alpine.js, CSP build | Shared with both siblings; works under a policy without `unsafe-eval`; one vendored file | No inline expressions: behaviour is registered in a JS file, one step from the template; tested only through the browser |
| Tailwind, as Balaka builds it | Markup and components copied from Balaka; ready design tokens | Installs Node and npm during the build, which ADR-0001 and the quality attributes exclude after the npm supply-chain incidents of 2024–2026 |
| Tailwind, standalone CLI | Same as above without npm | Still a build step: a per-platform binary downloaded with a pinned checksum, and a watch process while developing. Class-heavy templates (Balaka's carry about 12,500 `class` attributes) are hard to read in a repository meant for teaching |
| Plain stylesheet | No build step; templates show structure, not styling | Styles written by hand; no shared look with Balaka |

## Decision

- **HTMX 2.0.10 and the CSP build of Alpine.js 3.15.12**, vendored in `src/main/resources/static/vendor/`, the same versions as Balaka. Both files were checked byte for byte against the published packages (`htmx.org@2.0.10/dist/htmx.min.js`, `@alpinejs/csp@3.15.12/dist/cdn.min.js`):

  | File | SHA-256 |
  |---|---|
  | `htmx-2.0.10.min.js` | `71ea67185bfa8c98c39d31717c6fce5d852370fcdfd129db4543774d3145c0de` |
  | `alpine-csp-3.15.12.min.js` | `566167134bb2347110904e2ced6e816d2e8d837200c158f98b72372b3bb0b9a6` |

- **No Tailwind.** One plain stylesheet, `static/css/app.css`.
- **A strict Content Security Policy on every response:** scripts, styles and requests only from the application itself; no inline script, style or event handler; no `eval`; no framing. Until the Access module adds Spring Security, a servlet filter sets it (`KebijakanKeamananKonten`).
- **Rules for pages:**
  - Every Alpine component is registered in `static/js/komponen.js` and named in `x-data`; handlers name its methods. Values from the server reach a component through `data-*` attributes.
  - HTMX runs with `allowEval`, `allowScriptTags` and `includeIndicatorStyles` off, and only to the application's own URLs (`selfRequestsOnly`).
  - Every page works without JavaScript: HTMX replaces part of a page that a plain request would also return whole (`hx-select` on the full page, so no fragment endpoints are needed), and Alpine only adds to a form that still submits.
- **Browser tests fail on any page error or console error.** Under this policy a blocked inline handler fails silently, so the test base checks for it after every test.

## Consequences

- No build step and no Node, as ADR-0001 requires. Upgrading a library means replacing a file and recording its new checksum here, in a new ADR if the choice changes.
- Templates and components can move between this application and its siblings; Balaka's Tailwind markup cannot, and its CSP allows more than this one does.
- Styling stays hand-written. If the shared look with Balaka becomes a requirement, the standalone Tailwind CLI is the option that does not reopen the npm question; it would supersede the styling part of this record.
- The unit-type delete confirmation, written in Module 0 as an inline `onsubmit`, moved to the `konfirmasi` component, because the policy blocks inline handlers.
