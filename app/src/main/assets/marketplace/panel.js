/**
 * In-page Tumbil panel for Marketplace.
 *
 * Adds a small floating chip that expands into the actions Tumbil already has
 * for this page. Actions are forwarded to the app through TumbilBridge, where
 * anything that changes data is confirmed first.
 */
(function () {
  if (window.__tbPanelInstalled) return;
  window.__tbPanelInstalled = true;

  function send(name) {
    if (window.TumbilBridge && window.TumbilBridge.action) window.TumbilBridge.action(name);
  }

  function build() {
    if (!document.body || document.getElementById('tb-panel-chip')) return;
    var chip = document.createElement('div');
    chip.id = 'tb-panel-chip';
    chip.textContent = 'T';
    chip.setAttribute('aria-label', 'Tumbil actions');
    chip.style.cssText = [
      'position:fixed', 'right:12px', 'bottom:104px', 'z-index:2147483647',
      'width:44px', 'height:44px', 'border-radius:22px', 'background:#C2410C',
      'color:#ffffff', 'font:600 18px/44px Roboto,sans-serif', 'text-align:center',
      'box-shadow:0 2px 10px rgba(0,0,0,.28)', 'cursor:pointer', 'user-select:none'
    ].join(';');

    var menu = document.createElement('div');
    menu.id = 'tb-panel-menu';
    menu.style.cssText = [
      'position:fixed', 'right:64px', 'bottom:104px', 'z-index:2147483647',
      'background:#FAF7F2', 'border:1px solid #E7E2DA', 'border-radius:14px',
      'padding:6px', 'display:none', 'box-shadow:0 6px 20px rgba(0,0,0,.2)',
      'font:500 13px Roboto,sans-serif', 'color:#1C1917'
    ].join(';');

    [
      ['Import listing', 'import'],
      ['Scan with Sniper', 'scan'],
      ['Sync chats', 'sync']
    ].forEach(function (entry) {
      var button = document.createElement('div');
      button.textContent = entry[0];
      button.style.cssText = 'padding:9px 14px;border-radius:8px;cursor:pointer;white-space:nowrap;';
      button.addEventListener('mouseenter', function () { button.style.background = '#F1E9DC'; });
      button.addEventListener('mouseleave', function () { button.style.background = 'transparent'; });
      button.addEventListener('click', function () {
        menu.style.display = 'none';
        send(entry[1]);
      });
      menu.appendChild(button);
    });

    chip.addEventListener('click', function () {
      menu.style.display = menu.style.display === 'none' ? 'block' : 'none';
    });
    document.body.appendChild(chip);
    document.body.appendChild(menu);
  }

  if (document.body) build(); else document.addEventListener('DOMContentLoaded', build);
})();
