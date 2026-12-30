---
name: "EduPath AI"
description: "Crisp, high-clarity academic study workspace and spaced-repetition learning system with tactile 3D skill nodes and focused study stages."
---

## Overview

EduPath AI is a modern academic study workspace built for university learners. It pairs a calm, structured light-mode shell with tactile learning moments: a winding skill tree with 3D-extruded nodes, dimensional flashcard stacks, formula-ready assessments, and Feynman-style AI feedback. The visual language balances scholarly precision (clean 1px borders, tabular numbers, clear typographic hierarchy) with motivating progress cues (streaks, XP, mastery bars, and heart health).

## Colors

The palette anchors on a vibrant **Indigo (`#4F46E5`)** primary for active lessons, primary actions, and focus states, set against a cool slate canvas (**`#F8FAFC`**) and crisp white cards (**`#FFFFFF`**). A deep midnight indigo (**`#141B2E`**) serves both as high-contrast primary ink and as the spotlight banner surface on the dashboard. Semantic hues are reserved strictly for learning states: emerald for mastery and SM-2 Good, amber for streaks and cracked/review-due skills, and crimson for heart health and SM-2 Again.

```yaml
colors:
  primary: "#4F46E5"
  on-primary: "#FFFFFF"
  primary-container: "#EEF0FF"
  on-primary-container: "#30267A"
  primary-border: "#C9C4FF"
  primary-glow: "#8175ED"
  primary-deep: "#373176"
  spotlight: "#141B2E"
  on-spotlight: "#FFFFFF"
  surface: "#F8FAFC"
  on-surface: "#141B2E"
  surface-container-lowest: "#FFFFFF"
  surface-container-low: "#EFF3F7"
  surface-container: "#E4E8F3"
  on-surface-variant: "#51617A"
  outline: "#78879E"
  outline-variant: "#E2E8F0"
  outline-strong: "#CBD5E1"
  success: "#06664D"
  on-success: "#FFFFFF"
  success-bright: "#10B981"
  success-container: "#E8FAF3"
  on-success-container: "#06664D"
  warning: "#92400E"
  on-warning: "#FFFFFF"
  warning-container: "#FFF3D8"
  on-warning-container: "#92400E"
  error: "#A52435"
  on-error: "#FFFFFF"
  error-bright: "#EF4444"
  error-container: "#FFF5F5"
  on-error-container: "#A52435"
```

## Typography

All interface copy uses **Inter** for clean legibility across dense course metadata, Vietnamese diacritics, and mathematical statements, paired with **JetBrains Mono** for rendered formulas, model identifiers, and keyboard shortcut badges.

```yaml
typography:
  display-lg:
    fontFamily: "Inter"
    fontSize: 34px
    fontWeight: 700
    lineHeight: 40px
    letterSpacing: -0.6px
  display-lg-mobile:
    fontFamily: "Inter"
    fontSize: 28px
    fontWeight: 700
    lineHeight: 34px
    letterSpacing: -0.4px
  headline-lg:
    fontFamily: "Inter"
    fontSize: 25px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: -0.4px
  headline-md:
    fontFamily: "Inter"
    fontSize: 19px
    fontWeight: 700
    lineHeight: 24px
    letterSpacing: -0.2px
  title-lg:
    fontFamily: "Inter"
    fontSize: 16px
    fontWeight: 700
    lineHeight: 21px
  title-md:
    fontFamily: "Inter"
    fontSize: 15px
    fontWeight: 600
    lineHeight: 20px
  title-sm:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 700
    lineHeight: 19px
  body-lg:
    fontFamily: "Inter"
    fontSize: 15px
    fontWeight: 400
    lineHeight: 22px
  body-md:
    fontFamily: "Inter"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 21px
  body-sm:
    fontFamily: "Inter"
    fontSize: 13px
    fontWeight: 400
    lineHeight: 20px
  label-lg:
    fontFamily: "Inter"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 16px
  label-md:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 600
    lineHeight: 14px
  label-sm:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 700
    lineHeight: 13px
    letterSpacing: 0.6px
  label-xs:
    fontFamily: "Inter"
    fontSize: 12px
    fontWeight: 700
    lineHeight: 12px
    letterSpacing: 0.8px
  mono-md:
    fontFamily: "JetBrains Mono"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
```

## Layout & Spacing

Desktop workspace screens (`1440px` target) use a persistent `232px` left sidebar (`Workspace navigation`), a `73px` top status bar (`Workspace status bar`), and a `32px`-padded main content area. Focused study sessions (`05`–`10`) remove the sidebar and replace it with an `88px` full-width `Study header` containing a close button, segmented lesson progress bar, and 5-heart health indicator, centering the question stage below.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  page-margin: 32px
  section: 32px
```

## Elevation & Depth

Hierarchy relies on **crisp 1px `outline-variant` (`#E2E8F0`) borders** and tonal surface steps (`#F8FAFC` canvas → `#FFFFFF` cards → `#EFF3F7` nested formula/input wells) rather than heavy drop shadows. Exceptions are tactile 3D-extruded skill tree nodes (solid bottom lip offset), the layered flashcard stack (two offset rear card edges), and modal dialogs (`02`, `10`) over a dimmed backdrop.

## Shapes

Cards, panels, and dialogs use generous `12px`–`16px` corners (`lg` / `xl`). Buttons, inputs, and option rows use `10px` (`md`), while status pills, progress tracks, and skill nodes use `full` (`9999px`).

```yaml
rounded:
  sm: 6px
  DEFAULT: 8px
  md: 10px
  lg: 14px
  xl: 18px
  full: 9999px
```

## Motion & Micro-interaction

Interactive controls respond immediately (`120ms ease-out`) on hover and press. Skill-tree active nodes feature a subtle concentric ring pulse, and flashcard flips / dialog appearances use a crisp `200ms` decelerating curve. All animations honor `prefers-reduced-motion`.

```yaml
motion:
  state-change:
    duration: 120ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 200ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 150ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

Copy is direct, encouraging, and academic without fluff. Workspace labels use sentence case (`My courses`, `Learning path`, `Review queue`, `AI settings`), while section eyebrows use tracked uppercase (`YOUR STUDY WORKSPACE`, `DAILY REVIEW / SPACED REPETITION`). Course titles and unit names preserve Vietnamese academic naming (`Hệ điều hành - 841040`, `Giải tích 2`, `Kinh tế lượng`, `Tiến trình & Luồng`) alongside English UI chrome, matching the source specification.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Modal** → `@components/modal.html` — `modal-standard`, `modal-alert`, `modal-drawer`
