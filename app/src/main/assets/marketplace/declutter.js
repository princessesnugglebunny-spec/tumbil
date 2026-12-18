/**
 * Marketplace declutter: hides cards the operator does not want to see.
 *
 * The Kotlin side injects `window.__tbFilter` before this runs:
 * { blockedWords: string[], hideSponsored: boolean, hideShipping: boolean, hideAds: boolean }
 * Distance filtering is not done here; Sniper applies it when scanning.
 */
(function () {
  if (window.__tbDeclutter) return;
  window.__tbDeclutter = true;
  var FILTER = window.__tbFilter || {};
  var BLOCK = (FILTER.blockedWords || []).map(function (word) { return String(word).toLowerCase(); });

  function hide(el) {
    if (el && el.style.display !== 'none') el.style.setProperty('display', 'none', 'important');
  }

  function labelled(card, pattern) {
    var nodes = card.querySelectorAll('span, div');
    for (var i = 0; i < nodes.length; i++) {
      if (nodes[i].children.length === 0 && pattern.test((nodes[i].textContent || '').trim())) return true;
    }
    return false;
  }

  function shouldHide(card) {
    var lower = (card.innerText || '').toLowerCase();
    if (FILTER.hideSponsored &&
        (labelled(card, /^(sponsored|paid partnership|promoted)$/i) ||
         /sponsored|boosted|paid partnership|promoted/.test(lower))) return true;
    if (FILTER.hideShipping && lower.indexOf('ships to you') >= 0) return true;
    if (FILTER.hideAds &&
        (card.querySelector('a[href*="/ads/"], a[href*="ad_id="]') ||
         lower.indexOf('ad from seller') >= 0)) return true;
    for (var i = 0; i < BLOCK.length; i++) {
      if (BLOCK[i] && lower.indexOf(BLOCK[i]) >= 0) return true;
    }
    return false;
  }

  function cellOf(el) {
    var cell = el;
    for (var i = 0; i < 6 && cell.parentElement; i++) {
      cell = cell.parentElement;
      if (cell.getBoundingClientRect().width > innerWidth * 0.6) break;
    }
    return cell;
  }

  function scan(root) {
    if (!root || root.nodeType !== 1 || !root.querySelectorAll) return;
    var links = root.querySelectorAll('a[href*="/marketplace/item/"]');
    for (var i = 0; i < links.length; i++) {
      var anchor = links[i];
      if (anchor.getAttribute('data-tb-checked')) continue;
      anchor.setAttribute('data-tb-checked', '1');
      var card = anchor;
      for (var k = 0; k < 8 && card.parentElement; k++) {
        card = card.parentElement;
        if ((card.innerText || '').length > 40) break;
      }
      if (shouldHide(card)) hide(cellOf(card));
    }
  }

  scan(document.body);
  new MutationObserver(function () { scan(document.body); })
    .observe(document.documentElement, { childList: true, subtree: true });
})();
