/**
 * Pinch zoom for the Marketplace photo viewer.
 *
 * Facebook forbids zooming in its viewport tag. This loosens it only while the
 * viewer is open, and restores it (snapping back to 1x) when it closes.
 */
window.__tbZoom = function (on) {
  var m = document.querySelector('meta[name=viewport]');
  if (!m) {
    m = document.createElement('meta');
    m.name = 'viewport';
    (document.head || document.documentElement).appendChild(m);
  }
  if (m.getAttribute('data-tb-orig') === null) {
    m.setAttribute('data-tb-orig', m.content || 'width=device-width, initial-scale=1');
  }
  var st = document.getElementById('tb-zoom');
  if (on) {
    m.content = 'width=device-width, initial-scale=1, minimum-scale=1, maximum-scale=5, user-scalable=yes';
    if (!st) {
      st = document.createElement('style');
      st.id = 'tb-zoom';
      (document.head || document.documentElement).appendChild(st);
    }
    window.__tbZoomOn = true;
    var upd = window.__tbZoomUpd = window.__tbZoomUpd || function () {
      var s = document.getElementById('tb-zoom');
      if (!s || !window.__tbZoomOn) return;
      var zoomed = window.visualViewport && visualViewport.scale > 1.02;
      s.textContent = '.hscroller, .hscroller * { touch-action: ' +
        (zoomed ? 'pan-x pan-y pinch-zoom' : 'pan-x pinch-zoom') + ' !important; }';
    };
    if (window.visualViewport && !window.__tbZoomListen) {
      window.__tbZoomListen = true;
      visualViewport.addEventListener('resize', upd);
    }
    upd();
  } else {
    window.__tbZoomOn = false;
    m.content = 'width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no';
    setTimeout(function () { m.content = m.getAttribute('data-tb-orig'); }, 300);
    if (st) st.textContent = '';
  }
};
