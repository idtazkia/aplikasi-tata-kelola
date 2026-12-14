# ADR-0008: The look of an installation is a theme outside this repository

Status: Accepted, 14 Dec 2026. Supersedes the styling part of ADR-0006 ("No Tailwind … One plain stylesheet").

## Context

This repository is public and serves any institution (ADR-0002); the look of one institution, with its logo and colours, belongs to its installation. ADR-0006 kept one plain stylesheet and named the standalone Tailwind CLI as the way out if styling by hand stopped being enough. After the first real data was loaded it was not enough: one 60rem column, filters above lists in a stack, no shared parts for tabs, pages and forms.

## Options

| Option | For | Against |
|---|---|---|
| Theme settings (colours, logo) in the application's database | Changed on a page | Only what was foreseen can change; a page and storage for something set once |
| Tailwind classes in the templates | Common practice | Templates hard to read in a teaching repository; every installation looks the same |
| Semantic names in the templates, a stylesheet per installation | Templates show structure; the look changes without touching them, as csszengarden.com showed; the tool that writes the stylesheet is the installation's choice | The names become a contract that has to be kept |

## Decision

- **Templates carry names for what a part is, never how it looks** (`docs/ux/07-redesign.md`). These names are the contract between this repository and the themes; `KontrakTemaTest` checks that the stylesheet has them and that no template styles itself.
- **`static/css/app.css` gives structure and a plain look**, entirely inside `@layer dasar`, with colours, font and radius as custom properties of `:root`. It is complete: the application is usable with a theme that changes nothing.
- **A theme is a directory with `tema.css`**, the files it names by relative `url()`, and `ikon.svg`, the icon of the browser tab. The installation sets it:

  | Setting | Meaning |
  |---|---|
  | `tatakelola.tampilan.tema` | Directory of the theme. Startup fails when it has no `tema.css` or no `ikon.svg` |
  | `tatakelola.tampilan.institusi` | Name of the institution in the header and on the sign-in page |
  | `tatakelola.tampilan.panduan` | Address of the user manual, linked from the header of every page |

  Both are required and have no default. `tema/contoh/` is a theme of one rule, for development and tests.
- `tema.css` is loaded after `app.css` and puts its rules in a layer of its own. A later layer wins over an earlier one whatever the selectors are, so a theme needs neither `!important` nor longer selectors.
- The theme is served from `/tema/`, to anyone, because the sign-in page needs it: nothing confidential goes into it. The Content Security Policy does not change; fonts and images come from the theme's directory, not from another host.
- `css/`, `js/`, `vendor/` and the theme are served at addresses that carry a hash of the content and may be kept by the browser for a year. A new build or theme has new addresses.
- **How a theme is written is not this repository's business.** STMIK Tazkia's is built with the standalone Tailwind CLI (pinned version and checksum, no Node) by `@apply` on these names, in its private deployment repository.

## Consequences

- No build step here, as ADR-0001 requires. Balaka's markup still cannot be copied.
- Renaming or removing a name breaks themes without an error. It is announced in the commit message and the table of `07-redesign.md`.
- A theme can break the layout. The installation's checks are its own; the browser tests here run with the example theme.
- A change of the theme needs a restart of the application: addresses are computed once.
