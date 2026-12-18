/**
 * Marketplace extraction for Tumbil's import and Sniper scan.
 *
 * Returns raw text only; parsing and scoring happen in tested Kotlin code
 * (MarketplaceRules).
 */
(function () {
  window.__tbExtractCards = function () {
    var seen = {};
    var out = [];
    var links = document.querySelectorAll('a[href*="/marketplace/item/"]');
    for (var i = 0; i < links.length; i++) {
      var anchor = links[i];
      var href = anchor.getAttribute('href') || '';
      var match = href.match(/\/marketplace\/item\/(\d+)/);
      if (!match || seen[match[1]]) continue;
      seen[match[1]] = true;
      var card = anchor;
      for (var k = 0; k < 8 && card.parentElement; k++) {
        var parent = card.parentElement;
        // Never swallow a sibling listing: stop when the parent holds another item.
        var siblingLinks = parent.querySelectorAll('a[href*="/marketplace/item/"]');
        var otherIds = {};
        for (var j = 0; j < siblingLinks.length; j++) {
          var other = (siblingLinks[j].getAttribute('href') || '').match(/\/marketplace\/item\/(\d+)/);
          if (other && other[1] !== match[1]) otherIds[other[1]] = true;
        }
        if (Object.keys(otherIds).length > 0) break;
        card = parent;
        if ((card.innerText || '').length > 40) break;
      }
      out.push({
        itemId: match[1],
        url: new URL(href, location.href).href,
        text: ((card.innerText || '') + '\n' + (anchor.innerText || '')).slice(0, 2000)
      });
    }
    return out;
  };

  window.__tbExtractListing = function () {
    var heading = document.querySelector('h1');
    var text = document.body ? document.body.innerText : '';
    var og = document.querySelector('meta[property="og:title"]');
    return {
      title: heading && heading.innerText ? heading.innerText : (document.title || ''),
      ogTitle: og ? (og.getAttribute('content') || '') : '',
      documentTitle: document.title || '',
      text: text.slice(0, 6000),
      url: location.href
    };
  };
})();
