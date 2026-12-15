
        (function () {
          // Incremental: the whole page is scanned once, then only the nodes Facebook adds
          // afterwards (infinite scroll). Text is checked before anything is measured.
          if (window.__tbScan) { window.__tbScan(document.body); return; }

          var NAV = /^\/(\?|home\.php|friends|notifications|watch|reel|video|groups|gaming|bookmarks|menu)?(\/|\?|$)/;
          var UPSELL = /^(Open app|Open in app|Use app|Get app)$/i;
          function pathOf(a) { try { var u = new URL(a.getAttribute('href'), location.href); return u.pathname + u.search; } catch (e) { return ''; } }
          function hide(el) { if (el && el.style.display !== 'none') el.style.setProperty('display', 'none', 'important'); }
          function isNavLink(el) { var h = el.getAttribute('href'); if (!h) return false; var p = pathOf(el); return p === '/' || NAV.test(p); }

          // Facebook's top nav bar is a role="tablist" whose role="tab" children are labelled
          // "feed, 1,800 new, 1 of 6", "friends, 2 of 6", "notifications, ..." and so on.
          function hideTabBar(root) {
            var lists = root.querySelectorAll('[role="tablist"]');
            if (root.getAttribute && root.getAttribute('role') === 'tablist') lists = [root].concat(Array.prototype.slice.call(lists));
            for (var i = 0; i < lists.length; i++) {
              var tabs = lists[i].querySelectorAll('[role="tab"]');
              if (tabs.length < 4) continue;
              var labels = Array.prototype.map.call(tabs, function (t) { return (t.getAttribute('aria-label') || '').toLowerCase(); }).join('|');
              if (!/\b(feed|friends|notifications|video|watch|reels|menu)\b/.test(labels)) continue;
              var tl = lists[i];
              // Facebook re-renders individual tabs (badge updates), so hiding must re-apply
              // every time; the container resize happens once.
              if (tl.getAttribute('data-tb-done')) {
                for (var t0 = 0; t0 < tabs.length; t0++) hide(tabs[t0]);
                continue;
              }
              // The container holds two rows: the icon tabs on top and the page header
              // ("< Marketplace", search) below. Measure the icon row, hide the tabs, and take
              // the icon row's height off the container; the header then flows to the top.
              var tr = tl.getBoundingClientRect(), rowBottom = tr.top;
              for (var t = 0; t < tabs.length; t++) {
                var b = tabs[t].getBoundingClientRect().bottom;
                if (b > rowBottom) rowBottom = b;
              }
              var rowH = Math.round(rowBottom - tr.top);
              tl.setAttribute('data-tb-done', '1');
              for (var t2 = 0; t2 < tabs.length; t2++) hide(tabs[t2]);
              if (rowH > 0 && rowH < tr.height - 10) {
                // With the tabs gone the header row flows to the top on its own; just take the
                // icon row's height off the container so nothing below is pushed down.
                tl.style.setProperty('height', Math.round(tr.height - rowH) + 'px', 'important');
                // The header's back arrow (first button in the row) leads out of Marketplace.
                // Blank it but keep its space (the title overlaps the row with a negative margin),
                // then slide the title left over the empty slot. Transform doesn't touch layout.
                Array.prototype.forEach.call(tl.children, function (row) {
                  if (row.getAttribute('role') === 'tab') return;
                  var back = row.querySelector('[role="button"]');
                  if (!back || back.getBoundingClientRect().left >= 60) return;
                  back.style.setProperty('visibility', 'hidden', 'important');
                  back.style.setProperty('pointer-events', 'none', 'important');
                  var h1 = row.querySelector('h1');
                  if (!h1) return;
                  // The title's own column: the child of the row that contains the H1.
                  var col = h1;
                  while (col.parentElement && col.parentElement !== row) col = col.parentElement;
                  // Place the title so the gap left of the "M" matches the gap above it (blue bar
                  // to the top of the letter, ~10px; the letter itself sits ~2.5px inside its
                  // box), then enlarge it 20%. Both are transforms, so the header's layout
                  // doesn't move.
                  var target = 7;
                  var shift = Math.round(h1.getBoundingClientRect().left - target);
                  if (shift > 0 && shift < 100) col.style.setProperty('transform', 'translateX(-' + shift + 'px)', 'important');
                  h1.style.setProperty('transform-origin', 'left center', 'important');
                  h1.style.setProperty('transform', 'scale(1.2)', 'important');
                  // Tapping the title reloads the Marketplace home page.
                  if (!h1.getAttribute('data-tb-home')) {
                    h1.setAttribute('data-tb-home', '1');
                    h1.style.setProperty('cursor', 'pointer', 'important');
                    h1.addEventListener('click', function (e) {
                      e.preventDefault(); e.stopPropagation();
                      location.assign('https://m.facebook.com/marketplace/');
                    }, true);
                  }
                });
              } else {
                hide(tl); // nothing but tabs in it
              }
            }
          }
          // Ad card: climb to the grid cell (last ancestor narrower than the page), hide it,
          // then collapse any wrapper left with nothing visible so there is no gap.
          function hideAdCell(label) {
            var cell = label, p = label.parentElement;
            while (p && p !== document.body && p.getBoundingClientRect().width < innerWidth * 0.9) { cell = p; p = p.parentElement; }
            if (cell === label || cell.getBoundingClientRect().height < 80) return;
            hide(cell);
            var c = cell.parentElement;
            while (c && c !== document.body) {
              var visible = Array.prototype.some.call(c.children, function (k) {
                return k.style.display !== 'none' && k.getBoundingClientRect().height > 0;
              });
              if (visible) break;
              hide(c); c = c.parentElement;
            }
          }
          // Whole sections headed "Suggested buy and sell groups" / "Suggested for you" (ads):
          // from the heading, climb and hide the biggest full-width block that (a) starts at the
          // heading, so nothing above it (the listing itself) goes, and (b) holds no links to
          // real Marketplace listings, so the listings grid never goes. (Ads can show prices
          // like "Save $50", so prices can't tell ads from listings; listing links can.)
          // "New for you" (notifications block at the top of Marketplace) goes too. Its card can
          // link to a listing, so for it only the CA$ check guards the listings grid below.
          var SECTION = /^(Suggested buy and sell groups|Suggested for you|Sponsored|Ads|New for you)$/i;
          function hideSection(heading) {
            var top = heading.getBoundingClientRect().top, el = heading, best = null;
            var notif = /^New for you$/i.test(heading.textContent.trim());
            while (el && el !== document.body) {
              var r = el.getBoundingClientRect();
              if (r.top < top - 30) break;
              if (!notif && el.querySelector('a[href*="/marketplace/item/"]')) break;
              if (/CA\$/.test(el.innerText)) break; // listing prices read "CA$…"; ads say "$50"
              if (r.width >= innerWidth * 0.9 && r.height > 40) best = el;
              el = el.parentElement;
            }
            if (best) hide(best);
          }
          // "Open app" upsell: hide the fixed/sticky strip it sits in.
          function hideUpsell(el) {
            var box = el, p = el.parentElement;
            while (p && p !== document.body) {
              var pos = getComputedStyle(p).position;
              if (pos === 'fixed' || pos === 'sticky') { box = p; break; }
              p = p.parentElement;
            }
            hide(box);
          }
          function scan(root) {
            if (!root || root.nodeType !== 1) return;
            hideTabBar(root);
            // A single re-rendered tab arrives on its own; re-check the bar it belongs to.
            var bar = root.closest ? root.closest('[role="tablist"]') : null;
            if (bar && bar !== root) hideTabBar(bar);
            var all = root.querySelectorAll('a[href], span, div, button, [role=button]');
            for (var i = 0; i < all.length; i++) {
              var el = all[i];
              if (el.hasAttribute('href') && isNavLink(el)) { hide(el); continue; }
              if (el.children.length === 0) {
                var t = el.textContent.trim();
                if (t === 'Ad' || t === 'Sponsored') hideAdCell(el);
                else if (UPSELL.test(t)) hideUpsell(el);
                else if (t.length < 40 && SECTION.test(t)) hideSection(el);
              }
            }
          }
          // Timing: how long each scan takes, and how long between reaching the bottom of the
          // page and new listings appearing. Read out via the clipboard report.
          var stats = window.__tbStats = { scans: 0, scanMs: 0, maxScanMs: 0, batches: [], lastBottomAt: 0, nodesSeen: 0 };
          var scanRaw = scan;
          scan = function (root) {
            var t0 = performance.now(); scanRaw(root); var dt = performance.now() - t0;
            stats.scans++; stats.scanMs += dt; if (dt > stats.maxScanMs) stats.maxScanMs = dt;
          };
          window.__tbScan = scan;
          scan(document.body);

          // Never compete with scrolling: queue added nodes, and process them only once the
          // user has paused for a moment, in idle time where the browser offers it.
          var pending = [], lastScroll = 0;
          addEventListener('scroll', function () {
            lastScroll = Date.now();
            // Near the bottom → Facebook should start fetching more. Note the time so the gap
            // until new listings arrive can be measured.
            var se = document.scrollingElement || document.documentElement;
            if (se.scrollTop + innerHeight > se.scrollHeight - 600 && !stats.lastBottomAt) stats.lastBottomAt = Date.now();
          }, { passive: true, capture: true });
          function drain() {
            window.__tbTimer = 0;
            if (!pending.length) return;
            if (Date.now() - lastScroll < 300) { window.__tbTimer = setTimeout(drain, 300); return; }
            var batch = pending; pending = [];
            var run = function () { for (var i = 0; i < batch.length; i++) if (batch[i].isConnected) scan(batch[i]); };
            if (window.requestIdleCallback) requestIdleCallback(run, { timeout: 1500 }); else run();
          }
          new MutationObserver(function (records) {
            var big = 0;
            for (var r = 0; r < records.length; r++) {
              var added = records[r].addedNodes;
              for (var n = 0; n < added.length; n++) if (added[n].nodeType === 1) { pending.push(added[n]); stats.nodesSeen++; if (added[n].querySelectorAll('*').length > 30) big++; }
            }
            // A sizeable addition after we hit the bottom = a batch of listings arriving.
            if (big && stats.lastBottomAt) {
              stats.batches.push(Date.now() - stats.lastBottomAt);
              if (stats.batches.length > 20) stats.batches.shift();
              stats.lastBottomAt = 0;
            }
            if (pending.length && !window.__tbTimer) window.__tbTimer = setTimeout(drain, 150);
          }).observe(document.documentElement, { childList: true, subtree: true });
        })();
    
