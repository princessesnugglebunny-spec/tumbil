
        (function () {
          // INSPECT ONLY — changes nothing. Describes the photo viewer so the one-photo-per-swipe
          // fix can be built from its real structure. Read out via the ⏱ report.
          function R(e) { var r = e.getBoundingClientRect(); return Math.round(r.left) + ',' + Math.round(r.top) + ' ' + Math.round(r.width) + 'x' + Math.round(r.height); }
          function tag(e) {
            var c = (typeof e.className === 'string' && e.className) ? '.' + e.className.trim().split(/\s+/).slice(0, 2).join('.') : '';
            return e.tagName + (e.id ? '#' + e.id : '') + c + (e.getAttribute('role') ? '[' + e.getAttribute('role') + ']' : '') + (e.getAttribute('data-sigil') ? '{' + e.getAttribute('data-sigil').slice(0, 30) + '}' : '');
          }
          function sty(e) {
            var s = getComputedStyle(e);
            return 'd=' + s.display + ' pos=' + s.position + ' ovx=' + s.overflowX + ' ovy=' + s.overflowY + (s.transform !== 'none' ? ' tf=' + s.transform : '') +
              (s.touchAction !== 'auto' ? ' ta=' + s.touchAction : '') + (s.scrollSnapType !== 'none' ? ' snap=' + s.scrollSnapType : '') +
              (s.backgroundImage !== 'none' ? ' bgimg' : '') + ' sw=' + e.scrollWidth + ' sl=' + Math.round(e.scrollLeft);
          }
          var out = ['path=' + location.pathname + ' vw=' + innerWidth + 'x' + innerHeight];
          var imgs = Array.prototype.filter.call(document.querySelectorAll('img'), function (im) {
            var r = im.getBoundingClientRect(); return r.width > innerWidth * 0.4 && r.height > 100;
          });
          out.push('big images: ' + imgs.length);
          imgs.slice(0, 6).forEach(function (im, k) { out.push(' IMG' + k + ' ' + R(im) + ' nat=' + im.naturalWidth + 'x' + im.naturalHeight + ' src=' + (im.currentSrc || im.src).split('?')[0].slice(-30)); });
          if (imgs[0]) {
            out.push('chain from IMG0 up:');
            var e = imgs[0], n = 0;
            while (e && e !== document.body && n < 14) {
              out.push(' ' + tag(e) + ' ' + R(e) + ' kids=' + e.children.length + ' ' + sty(e));
              e = e.parentElement; n++;
            }
            // Siblings at the level where the images diverge (the track).
            if (imgs[1]) {
              var a = imgs[0], common = null;
              for (var x = a; x; x = x.parentElement) if (x.contains(imgs[1])) { common = x; break; }
              if (common) {
                out.push('common parent of IMG0/IMG1: ' + tag(common) + ' ' + R(common) + ' ' + sty(common));
                Array.prototype.slice.call(common.children, 0, 8).forEach(function (k, i) { out.push('  child' + i + ' ' + tag(k) + ' ' + R(k) + ' ' + sty(k)); });
              }
            }
          }
          window.__tbSnap = { found: imgs.length, done: 0, skipped: [], dump: out.join('\n') };

          // FIX (per the 0.6.4 report): the viewer/listing photo strip is a native horizontal
          // scroller (overflow-x:auto) whose slides are already exactly one strip wide. It just
          // has no snapping. Add snapping and NOTHING else — no size or image changes (those
          // broke the viewer last time). Only for scrollers where every slide is full width and
          // holds an image, so chip rows and other carousels are untouched.
          function snap(sc) {
            if (sc.getAttribute('data-tb-snap')) return;
            var w = sc.clientWidth, kids = sc.children;
            if (w < 200 || kids.length < 2) return;
            for (var i = 0; i < kids.length; i++) {
              var kw = kids[i].getBoundingClientRect().width;
              if (Math.abs(kw - w) > 3 || !kids[i].querySelector('img')) return;
            }
            sc.setAttribute('data-tb-snap', '1');
            sc.style.setProperty('scroll-snap-type', 'x mandatory', 'important');
            for (var j = 0; j < kids.length; j++) {
              kids[j].style.setProperty('scroll-snap-align', 'start', 'important');
              kids[j].style.setProperty('scroll-snap-stop', 'always', 'important');
            }
            window.__tbSnap.done++;
          }
          function snapAll() {
            var els = document.querySelectorAll('div');
            for (var i = 0; i < els.length; i++) {
              var el = els[i];
              if (el.scrollWidth <= el.clientWidth + 20) continue;
              var ox = getComputedStyle(el).overflowX;
              if (ox === 'auto' || ox === 'scroll') snap(el);
            }
          }
          snapAll();
          if (!window.__tbSnapObs) {
            var timer = 0;
            window.__tbSnapObs = new MutationObserver(function () {
              if (timer) return;
              timer = setTimeout(function () {
                timer = 0;
                // Listing and photo pages only (the viewer overlay sets the address to "/").
                if (/\/marketplace\/item|\/photo|\/media|^\/$/.test(location.pathname)) snapAll();
              }, 400);
            });
            window.__tbSnapObs.observe(document.documentElement, { childList: true, subtree: true });
          }
        })();
    
