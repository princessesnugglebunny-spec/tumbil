
        (function () {
          if (!document.getElementById('tb-unclip')) {
            var s = document.createElement('style');
            s.id = 'tb-unclip';
            s.textContent = 'html, #viewport, #root, #screen-root { height: auto !important; min-height: 100vh !important; overflow: visible !important; }' +
                            'body { height: auto !important; min-height: 100vh !important; overflow: visible !important; position: static !important; }';
            (document.head || document.documentElement).appendChild(s);
          }
          // Measure, don't guess: any clipping box under 60px tall that holds more than it
          // shows gets opened. Deepest first, so once a child is opened its parent measures
          // taller and opens too. Skips screen-reader-only boxes (clip: rect(...)).
          var SKIP = /^(IMG|SVG|CANVAS|IFRAME|INPUT|TEXTAREA|SELECT|BUTTON|VIDEO|PATH|USE|G)$/;
          var all = document.querySelectorAll('body *'), opened = 0;
          for (var i = all.length - 1; i >= 0; i--) {
            var el = all[i];
            if (SKIP.test(el.tagName)) continue;
            var cs = getComputedStyle(el);
            // ANY non-visible overflow clips: hidden, clip, scroll and auto alike. (The login
            // form sits in a 0px-tall overflow:scroll box — see the 0.5.6 diagnostic.)
            if (cs.overflow === 'visible' && cs.overflowY === 'visible' && cs.overflowX === 'visible') continue;
            if (cs.clip !== 'auto') continue;
            var h = el.getBoundingClientRect().height;
            if (h >= 60) continue;
            var holdsMore = el.scrollHeight > h + 8 || (h < 2 && (el.children.length > 0 || el.textContent.trim().length > 0));
            if (!holdsMore) continue;
            el.style.setProperty('overflow', 'visible', 'important');
            el.style.setProperty('height', 'auto', 'important');
            el.style.setProperty('min-height', '0', 'important');
            el.style.setProperty('max-height', 'none', 'important');
            opened++;
            // Zero-height wrappers above it would keep the document 18px tall (no scrolling),
            // so let them grow with their content too.
            for (var p = el.parentElement; p && p !== document.body; p = p.parentElement) {
              if (p.getBoundingClientRect().height < 2) {
                p.style.setProperty('height', 'auto', 'important');
                p.style.setProperty('min-height', '0', 'important');
                p.style.setProperty('overflow', 'visible', 'important');
              }
            }
          }
          // The form is laid out fine but painted over: Facebook's full-screen loading overlay
          // stays up when its script crashes. Anchor on the biggest form element (field, captcha
          // iframe, button), then hide every full-viewport fixed/absolute box that doesn't
          // contain it. Hit-testing can't find these (pointer-events: none), so measure instead.
          var anchor = null, best = 0;
          var cands = document.querySelectorAll('input:not([type=hidden]), iframe, button, [role=button]');
          for (var c = 0; c < cands.length; c++) {
            var cr = cands[c].getBoundingClientRect(), area = cr.width * cr.height;
            if (area > best) { best = area; anchor = cands[c]; }
          }
          var killed = [];
          if (anchor) {
            var boxes = document.querySelectorAll('body *');
            for (var b = 0; b < boxes.length; b++) {
              var box = boxes[b];
              if (box === anchor || box.contains(anchor) || anchor.contains(box)) continue;
              var bs = getComputedStyle(box);
              if (bs.position !== 'fixed' && bs.position !== 'absolute') continue;
              var br = box.getBoundingClientRect();
              if (br.width < innerWidth * 0.85 || br.height < innerHeight * 0.6) continue;
              killed.push(box.tagName + (box.id ? '#' + box.id : '') + ' ' + Math.round(br.width) + 'x' + Math.round(br.height) + ' bg=' + bs.backgroundColor + ' z=' + bs.zIndex + ' pe=' + bs.pointerEvents);
              box.style.setProperty('display', 'none', 'important');
            }
            // And make sure nothing on the anchor's own chain hides it.
            for (var e = anchor; e && e !== document.documentElement; e = e.parentElement) {
              var es = getComputedStyle(e);
              if (es.visibility !== 'visible') e.style.setProperty('visibility', 'visible', 'important');
              if (es.opacity === '0') e.style.setProperty('opacity', '1', 'important');
              if (es.display === 'none') e.style.setProperty('display', 'block', 'important');
            }
          }
          window.__tbUnclip = 'opened=' + opened + ' anchor=' + (anchor ? anchor.tagName + ' ' + Math.round(best) + 'px²' : 'none') + ' killed=[' + killed.join(' ; ') + ']';
          return opened;
        })()
    
