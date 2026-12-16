/**
 * Pre-fills the Marketplace create-listing form. Never submits.
 *
 * payload: {title, priceText, description, photoPaths}
 * Returns {filled: string[], missing: string[]}.
 */
window.__tbFillListing = function (payload) {
  function visible(el) {
    return !!(el && el.offsetParent !== null);
  }

  function find(candidates) {
    for (var c = 0; c < candidates.length; c++) {
      var nodes = document.querySelectorAll(candidates[c]);
      for (var i = 0; i < nodes.length; i++) {
        if (visible(nodes[i])) return nodes[i];
      }
    }
    return null;
  }

  function setValue(el, value) {
    if (!el) return false;
    var proto = el.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
    var descriptor = Object.getOwnPropertyDescriptor(proto, 'value');
    if (descriptor && descriptor.set) descriptor.set.call(el, value); else el.value = value;
    el.dispatchEvent(new Event('input', { bubbles: true }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    return true;
  }

  var report = { filled: [], missing: [] };
  var fields = [
    ['title', payload.title, [
      'input[aria-label*="Title" i]', 'input[placeholder*="Title" i]',
      'input[name="title"]', 'textarea[aria-label*="Title" i]'
    ]],
    ['price', payload.priceText, [
      'input[aria-label*="Price" i]', 'input[placeholder*="Price" i]',
      'input[name="price"]', 'input[inputmode="decimal"]'
    ]],
    ['description', payload.description, [
      'textarea[aria-label*="Description" i]', 'textarea[placeholder*="Description" i]',
      'textarea[name="description"]'
    ]]
  ];
  for (var f = 0; f < fields.length; f++) {
    var name = fields[f][0];
    var value = fields[f][1];
    var element = find(fields[f][2]);
    if (setValue(element, String(value))) report.filled.push(name); else report.missing.push(name);
  }
  var photoInput = document.querySelector('input[type=file]');
  report.photoInput = !!photoInput;
  if (photoInput) {
    setTimeout(function () { photoInput.click(); }, 250);
  }
  return report;
};
