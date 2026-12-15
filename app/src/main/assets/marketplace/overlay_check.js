/**
 * Tells whether a disallowed in-page URL is really the feed or just an overlay.
 *
 * Facebook pushes "/" for overlays (search, photo viewer) without loading a new
 * page; only the feed should be bounced. Returns "feed" or "overlay".
 */
(function () {
  if (document.querySelector('[placeholder*="on your mind" i],[aria-label*="on your mind" i]')) return 'feed';
  var text = (document.body.innerText || '').slice(0, 3000);
  return /What's on your mind/i.test(text) ? 'feed' : 'overlay';
})()
