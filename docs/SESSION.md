# Keeping your Facebook session trusted

Facebook challenges a login when it looks like a new device or a new browser. In a WebView that happens more often than in Chrome, and it is worth knowing why.

## Why it challenges you

- **A fresh install looks like a new device.** Until Tumbil builds shared one signing key (December 2026), every APK update had to be uninstalled and reinstalled, which wiped the WebView cookies. Facebook saw a brand-new browser each time.
- **WebView storage is easy to lose.** Clearing app data, "free up space", or a reinstall deletes the cookies.
- **Changing the user agent mid-session.** Switching between the mobile and desktop sites changes how the browser identifies itself.
- **New network or location.** Mobile data, a VPN, or a different Wi-Fi address can trigger a checkpoint.
- **No trusted recovery method.** A checkpoint is much harder when the phone number on the account is gone.

## What Tumbil already does

- Keeps WebView cookies between launches (`CookieManager` is flushed when the app stops).
- Has no log-out button, so a session is only lost if the app data is cleared.
- Uses the same signing key for every build now, so updates install over the old app and keep your session.
- Stays inside Facebook's own pages; it never sees or stores your password.

## What you can do

1. **Keep one install.** Update from https://github.com/princessesnugglebunny-spec/tumbil/releases/tag/latest - never uninstall between versions.
2. **Never clear Tumbil's app data** unless you mean to log out.
3. **Stay on one network** while logging in, and avoid VPNs for that moment.
4. **Tick "save this device" / "remember me"** when Facebook offers it.
5. **Use an authenticator app for 2FA**, not SMS, so a lost number doesn't lock you out.
6. **Set a recovery email and trusted contacts** on your account now.
7. **Keep one user agent.** If Marketplace works on the mobile site, leave it; only switch with Tools when a page demands it.

## Why not import Chrome's cookies?

Android sandboxes app data: Tumbil cannot read Chrome's cookies, and Chrome cannot share a session with another app. (On a desktop, an MCP server can read a Chrome profile; on Android that is not possible.) The practical route is to keep Tumbil's own WebView session alive.

## The two verifications at login

A checkpoint (confirm it's you) followed by a 2FA prompt is normal Facebook behaviour for an untrusted browser. It becomes a single prompt once the browser is trusted: saved cookies, a stable install and a remembered device. It is not caused by JavaScript being off - the WebView runs Facebook's pages normally.

## If you are locked out now

1. Open facebook.com/login/identify in Tumbil and enter the email or username you still control.
2. Choose **Try another way** - email, a trusted device, trusted contacts, or ID upload are the alternatives to the old phone number.
3. If you have Instagram or WhatsApp linked to the account, use them from the same device.
4. Do not create a new account: Marketplace access depends on the account's age and trust.
