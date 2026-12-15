/**
 * Messenger thread extraction for Tumbil's chat sync.
 *
 * Returns the visible thread rows as raw text; parsing happens in tested
 * Kotlin (ThreadPreviewParser).
 */
(function () {
  window.__tbExtractThreads = function () {
    var seen = {};
    var out = [];
    var links = document.querySelectorAll('a[href*="/messages/t/"], a[href*="/messages/e2ee/t/"]');
    for (var i = 0; i < links.length; i++) {
      var anchor = links[i];
      var href = anchor.getAttribute('href') || '';
      var match = href.match(/\/messages\/(?:e2ee\/)?t\/([^\/?#]+)/);
      if (!match || seen[match[1]]) continue;
      seen[match[1]] = true;
      var row = anchor;
      for (var k = 0; k < 6 && row.parentElement; k++) {
        row = row.parentElement;
        if ((row.innerText || '').length > 20) break;
      }
      var text = (row.innerText || anchor.innerText || '').trim();
      if (text) out.push({ threadId: match[1], text: text.slice(0, 1500) });
    }
    return out;
  };
})();
