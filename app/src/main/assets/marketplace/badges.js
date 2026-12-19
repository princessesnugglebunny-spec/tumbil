/**
 * Marks Marketplace cards you already own or that match a buyer want.
 *
 * The Kotlin side sets window.__tbOwnedIds (listing ids in stock) and
 * window.__tbWanted (wanted category labels) before this runs.
 */
(function () {
  function label(card, text, colour) {
    if (card.querySelector('[data-tb-badge="' + text + '"]')) return;
    var badge = document.createElement('div');
    badge.setAttribute('data-tb-badge', text);
    badge.textContent = text;
    badge.style.cssText = 'position:absolute;top:8px;left:8px;z-index:50;padding:2px 6px;border-radius:4px;' +
      'font:600 10px Roboto,sans-serif;color:#fff;background:' + colour + ';pointer-events:none;';
    if (getComputedStyle(card).position === 'static') card.style.position = 'relative';
    card.appendChild(badge);
  }

  window.__tbMarkBadges = function () {
    var owned = window.__tbOwnedIds || [];
    var wanted = window.__tbWanted || [];
    var links = document.querySelectorAll('a[href*="/marketplace/item/"]');
    for (var i = 0; i < links.length; i++) {
      var match = (links[i].getAttribute('href') || '').match(/\/marketplace\/item\/(\d+)/);
      if (!match) continue;
      var card = links[i];
      for (var k = 0; k < 6 && card.parentElement; k++) {
        card = card.parentElement;
        if ((card.innerText || '').length > 40) break;
      }
      if (owned.indexOf(match[1]) >= 0) label(card, 'OWNED', '#0F766E');
      var text = (card.innerText || '').toLowerCase();
      for (var w = 0; w < wanted.length; w++) {
        if (wanted[w] && text.indexOf(String(wanted[w]).toLowerCase()) >= 0) {
          label(card, 'WANTED', '#C2410C');
          break;
        }
      }
    }
  };

  if (!window.__tbBadgeObserver) {
    window.__tbBadgeObserver = new MutationObserver(function () {
      window.__tbMarkBadges();
    });
    window.__tbBadgeObserver.observe(document.documentElement, { childList: true, subtree: true });
  }
  window.__tbMarkBadges();
})();
