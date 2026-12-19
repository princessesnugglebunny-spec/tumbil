# Publishing on Google Play

Tumbil builds a Play flavour (`:app:bundlePlayRelease`): no accessibility service, no
overlay, billing enabled. CI puts `app-play-release.aab` in the `tumbil-apks` artifact.

## 1. Account

- Create a Play Console account (play.google.com/console) and pay the one-time US$25 fee.
- Complete identity verification (legal name, address, phone, ID) - this can take days.
- A personal (not organisation) account must run a **closed test with 12 testers for 14
  days** before applying for production.

## 2. Build and signing

- Upload the **AAB**, signed with the release key (it lives in the repository secrets).
  Back the keystore up: without it you cannot update the app.
- `versionCode` increases per CI run (already wired to the run number).
- Keep `targetSdk` on whatever API level Play currently requires.

## 3. Store listing

- Name, short and full description, category, contact email.
- Icon 512×512, feature graphic 1024×500, 2-8 screenshots (CI captures a Dashboard PNG).
- Privacy policy URL (required).
- Use "Tumbil" everywhere; do not use Meta logos or imply endorsement.

## 4. Compliance forms

- Content rating questionnaire.
- **Data safety**: the workspace stays on device, but page text and prompts go to the
  user's chosen LLM provider when configured, and Open-Meteo receives the centre-city
  coordinates. Declare that honestly.
- Ads: none. Target audience: adults. Account deletion: no accounts.

## 5. Policy risks for this app

| Feature | Policy | Mitigation |
|---|---|---|
| Accessibility automation | AccessibilityService API policy | Removed from the Play flavour |
| Floating overlay | Restricted permission | Removed from the Play flavour |
| Marketplace WebView | Minimum functionality / webview spam | Emphasise the native CRM, repair and invoicing |
| Facebook brand | Impersonation / trademark | Only descriptive references, no Meta assets |

## 6. Rollout

Internal testing → closed testing (12 testers, 14 days) → production review (1-7 days).

## 7. Subscription

- Play Billing product ids in the app: `tumbil_pro_monthly`, `tumbil_pro_yearly`.
- Create the subscription, base plans, prices and a free trial in the Play Console.
- Google keeps 15% of subscription revenue and handles GST and refunds.
- Suggested pricing: A$29/month, A$290/year (see the pricing notes in the session report).

## 8. Before charging money

Resolve the licensing and attribution question: the codebase derives from MIT-licensed
sources and the tree currently has no licence or notice files.
