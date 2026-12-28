/* Vyze Desk — Corbel / Graphite UI state manager, View Transitions, Popovers,
 * Native <dialog> Ticket Side Sheet (HTMX), Notifications, Heatmap & SVG Donut.
 */
(function () {
    const STORAGE_SKIN = 'vyze-skin';
    const STORAGE_PALETTE = 'vyze-palette';
    const STORAGE_THEME_LEGACY = 'vyze-theme';
    const STORAGE_THEME_CORBEL = 'vyze-theme-corbel';
    const STORAGE_THEME_GRAPHITE = 'vyze-theme-graphite';
    const STORAGE_NOTIF_SEEN = 'vyze-notif-seen-id';
    const VALID_SKINS = ['corbel', 'graphite'];
    const VALID_PALETTES = ['pastel', 'mono', 'ocean', 'sage'];
    const VALID_THEMES = ['light', 'dark'];

    function readStore(key, fallback) {
        try {
            const v = localStorage.getItem(key);
            return v || fallback;
        } catch (e) {
            return fallback;
        }
    }

    function writeStore(key, value) {
        try {
            localStorage.setItem(key, value);
        } catch (e) { /* ignore privacy mode errors */ }
    }

    function getSkin() {
        const s = document.documentElement.getAttribute('data-skin') || readStore(STORAGE_SKIN, 'corbel');
        return VALID_SKINS.includes(s) ? s : 'corbel';
    }

    function getPalette() {
        const p = document.documentElement.getAttribute('data-palette') || readStore(STORAGE_PALETTE, 'pastel');
        return VALID_PALETTES.includes(p) ? p : 'pastel';
    }

    function defaultThemeForSkin(skin) {
        return skin === 'graphite' ? 'dark' : 'light';
    }

    function themeKeyForSkin(skin) {
        return skin === 'graphite' ? STORAGE_THEME_GRAPHITE : STORAGE_THEME_CORBEL;
    }

    function getTheme() {
        const t = document.documentElement.getAttribute('data-theme');
        if (VALID_THEMES.includes(t)) return t;
        const skin = getSkin();
        return readStore(themeKeyForSkin(skin), defaultThemeForSkin(skin));
    }

    function syncControls(skin, theme, palette) {
        document.querySelectorAll('.theme-label').forEach((el) => {
            el.textContent = theme === 'dark' ? 'Светлая' : 'Тёмная';
        });
        document.querySelectorAll('[data-set-palette]').forEach((btn) => {
            btn.setAttribute('aria-pressed', String(btn.getAttribute('data-set-palette') === palette));
        });
        document.querySelectorAll('[data-set-theme]').forEach((btn) => {
            btn.setAttribute('aria-pressed', String(btn.getAttribute('data-set-theme') === theme));
        });
        document.querySelectorAll('[data-set-skin]').forEach((btn) => {
            btn.setAttribute('aria-pressed', String(btn.getAttribute('data-set-skin') === skin));
        });
        document.querySelectorAll('.cb-skin-toggle-label').forEach((el) => {
            el.textContent = skin === 'corbel' ? 'Graphite' : 'Corbel';
        });
    }

    function applyVisualState(next, persist) {
        const skin = VALID_SKINS.includes(next.skin) ? next.skin : getSkin();
        const palette = VALID_PALETTES.includes(next.palette) ? next.palette : getPalette();
        const theme = VALID_THEMES.includes(next.theme) ? next.theme : getTheme();

        const root = document.documentElement;
        root.setAttribute('data-skin', skin);
        root.setAttribute('data-palette', palette);
        root.setAttribute('data-theme', theme);

        const meta = document.querySelector('meta[name="color-scheme"]');
        if (meta) meta.setAttribute('content', theme);

        if (persist) {
            writeStore(STORAGE_SKIN, skin);
            writeStore(STORAGE_PALETTE, palette);
            writeStore(themeKeyForSkin(skin), theme);
            writeStore(STORAGE_THEME_LEGACY, theme);
        }

        syncControls(skin, theme, palette);
        window.dispatchEvent(new CustomEvent('vyze-theme-changed', {
            detail: { skin: skin, theme: theme, palette: palette }
        }));
    }

    function prefersReducedMotion() {
        return window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    }

    function runWithCircularTransition(triggerEl, updateFn) {
        if (!document.startViewTransition || prefersReducedMotion() || !triggerEl || !triggerEl.getBoundingClientRect) {
            updateFn();
            return;
        }
        const rect = triggerEl.getBoundingClientRect();
        const x = rect.left + rect.width / 2;
        const y = rect.top + rect.height / 2;
        const end = Math.hypot(Math.max(x, window.innerWidth - x), Math.max(y, window.innerHeight - y));
        try {
            const transition = document.startViewTransition(updateFn);
            transition.ready.then(() => {
                document.documentElement.animate(
                    { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${end}px at ${x}px ${y}px)`] },
                    { duration: 560, easing: 'cubic-bezier(0.65, 0, 0.35, 1)', pseudoElement: '::view-transition-new(root)' }
                );
            }).catch(() => {});
        } catch (e) {
            updateFn();
        }
    }

    window.setTheme = function (nextTheme, triggerEl) {
        if (!VALID_THEMES.includes(nextTheme) || nextTheme === getTheme()) return;
        runWithCircularTransition(triggerEl, () => applyVisualState({ theme: nextTheme }, true));
    };

    window.toggleTheme = function (triggerEl) {
        window.setTheme(getTheme() === 'dark' ? 'light' : 'dark', triggerEl);
    };

    window.setPalette = function (palette) {
        if (!VALID_PALETTES.includes(palette)) return;
        applyVisualState({ palette: palette }, true);
    };

    window.setSkin = function (nextSkin, triggerEl) {
        if (!VALID_SKINS.includes(nextSkin) || nextSkin === getSkin()) return;
        const savedTheme = readStore(themeKeyForSkin(nextSkin), defaultThemeForSkin(nextSkin));
        runWithCircularTransition(triggerEl, () => applyVisualState({ skin: nextSkin, theme: savedTheme }, true));
    };

    window.toggleSkin = function (explicitSkin, triggerEl) {
        const next = explicitSkin && VALID_SKINS.includes(explicitSkin)
            ? explicitSkin
            : (getSkin() === 'corbel' ? 'graphite' : 'corbel');
        window.setSkin(next, triggerEl);
    };

    /* Top-layer exit animation detection */
    let supportsDisplayTransition;
    function canTransitionDisplay() {
        if (supportsDisplayTransition !== undefined) return supportsDisplayTransition;
        if (!window.CSS || !window.CSS.supports || !window.CSS.supports('transition-behavior', 'allow-discrete') || !document.body) {
            return false;
        }
        const probe = document.createElement('div');
        probe.style.cssText = 'transition: display 1s allow-discrete !important; display: block;';
        document.body.appendChild(probe);
        getComputedStyle(probe).display;
        probe.style.display = 'none';
        supportsDisplayTransition = getComputedStyle(probe).display === 'block';
        probe.remove();
        return supportsDisplayTransition;
    }

    function supportsTopLayerExit() {
        return Boolean(window.CSS && window.CSS.supports && window.CSS.supports('overlay', 'auto') && canTransitionDisplay());
    }

    async function waitExitAndClose(el, closeFn) {
        if (!supportsTopLayerExit()) {
            el.setAttribute('data-closing', '');
            const animations = el.getAnimations ? el.getAnimations({ subtree: true }) : [];
            if (animations.length > 0) {
                await Promise.race([
                    Promise.allSettled(animations.map((a) => a.finished)),
                    new Promise((r) => setTimeout(r, 420))
                ]);
            }
            if (!el.hasAttribute('data-closing')) return;
            el.removeAttribute('data-closing');
        }
        closeFn();
    }

    window.closePopoverById = function (id) {
        const pop = document.getElementById(id);
        if (!pop) return;
        const hasNative = Object.hasOwn(HTMLElement.prototype, 'popover');
        if (!hasNative) {
            pop.classList.remove(':popover-open');
            return;
        }
        if (!pop.matches(':popover-open')) return;
        waitExitAndClose(pop, () => pop.hidePopover());
    };
    window.closeStylePopover = () => window.closePopoverById('cb-style-popover');

    function initPopoverFallback() {
        if (Object.hasOwn(HTMLElement.prototype, 'popover')) return;
        document.querySelectorAll('[popovertarget]').forEach((btn) => {
            const id = btn.getAttribute('popovertarget');
            const pop = id ? document.getElementById(id) : null;
            if (!pop) return;
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                document.querySelectorAll('[popover].\\:popover-open').forEach((other) => {
                    if (other !== pop) other.classList.remove(':popover-open');
                });
                pop.classList.toggle(':popover-open');
            });
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') {
                document.querySelectorAll('[popover].\\:popover-open').forEach((p) => p.classList.remove(':popover-open'));
            }
        });
        document.addEventListener('click', (e) => {
            document.querySelectorAll('[popover].\\:popover-open').forEach((pop) => {
                if (pop.contains(e.target)) return;
                if (e.target.closest && e.target.closest('[popovertarget="' + pop.id + '"]')) return;
                pop.classList.remove(':popover-open');
            });
        });
    }

    /* Notifications read state */
    function initNotifications() {
        const dot = document.getElementById('cb-notif-dot');
        if (!dot) return;
        const latest = dot.getAttribute('data-latest') || '';
        const seen = readStore(STORAGE_NOTIF_SEEN, '');
        if (latest && seen === latest) {
            dot.hidden = true;
        }
    }

    window.markNotificationsRead = function () {
        const dot = document.getElementById('cb-notif-dot');
        if (dot) {
            const latest = dot.getAttribute('data-latest') || '';
            if (latest) writeStore(STORAGE_NOTIF_SEEN, latest);
            dot.hidden = true;
        }
    };

    /* Settings notification preference switches */
    function initNotifPrefs() {
        document.querySelectorAll('[data-notif-pref]').forEach((btn) => {
            const key = 'vyze-pref-' + btn.getAttribute('data-notif-pref');
            const stored = readStore(key, null);
            if (stored !== null) {
                btn.setAttribute('aria-checked', stored);
            }
        });
    }

    window.toggleNotifPref = function (btn) {
        const next = btn.getAttribute('aria-checked') !== 'true';
        btn.setAttribute('aria-checked', String(next));
        writeStore('vyze-pref-' + btn.getAttribute('data-notif-pref'), String(next));
    };

    /* Native <dialog> Ticket Side Sheet */
    function getSheet() {
        return document.getElementById('cb-ticket-sheet');
    }

    window.openTicketSheet = function (ticketId, returnTo) {
        const dialog = getSheet();
        const container = document.getElementById('cb-ticket-sheet-content');
        if (!dialog || !container) {
            window.location.href = '/tickets/' + ticketId;
            return;
        }
        container.innerHTML = '<div class="cb-sheet-loading"><h1 id="cb-sheet-title" style="font-size:18px;margin:0;">Загрузка заявки…</h1></div>';
        if (!dialog.open) {
            dialog.showModal();
        }
        const url = '/tickets/' + encodeURIComponent(ticketId) + '/drawer?returnTo=' + encodeURIComponent(returnTo || 'tickets');
        fetch(url, { headers: { 'X-Requested-With': 'fetch' } })
            .then((r) => {
                if (!r.ok) throw new Error('HTTP ' + r.status);
                return r.text();
            })
            .then((html) => {
                container.innerHTML = html;
                if (window.htmx && window.htmx.process) {
                    window.htmx.process(container);
                }
            })
            .catch(() => {
                window.location.href = '/tickets/' + ticketId;
            });
    };

    window.closeTicketSheet = function () {
        const dialog = getSheet();
        if (!dialog || !dialog.open) return;
        try {
            const u = new URL(window.location.href);
            if (u.searchParams.has('open')) {
                u.searchParams.delete('open');
                window.history.replaceState({}, '', u.pathname + u.search + u.hash);
            }
        } catch (e) {}
        waitExitAndClose(dialog, () => dialog.close());
    };

    window.switchSheetTab = function (tabName) {
        document.querySelectorAll('[data-sheet-tab]').forEach((b) => {
            b.classList.toggle('is-active', b.getAttribute('data-sheet-tab') === tabName);
        });
        document.querySelectorAll('[data-sheet-pane]').forEach((p) => {
            p.hidden = p.getAttribute('data-sheet-pane') !== tabName;
        });
    };

    window.insertDrawerMacro = function (text) {
        const input = document.getElementById('drawer-chat-input');
        if (!input) return;
        input.value = text;
        input.focus();
    };

    function initTicketSheetTriggers() {
        const dialog = getSheet();
        if (!dialog) return;

        // Route Escape/cancel through smooth exit helper
        dialog.addEventListener('cancel', (event) => {
            event.preventDefault();
            window.closeTicketSheet();
        });

        // closedby="any" fallback for Safari (guide: dialog)
        if (!('closedBy' in HTMLDialogElement.prototype)) {
            const outside = (e) => {
                const r = dialog.getBoundingClientRect();
                return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
            };
            let pressedOutside = false;
            dialog.addEventListener('pointerdown', (e) => { pressedOutside = outside(e); });
            dialog.addEventListener('pointerup', (e) => {
                if (pressedOutside && outside(e)) window.closeTicketSheet();
            });
        }

        // Intercept ticket row/card clicks in Corbel mode (keep normal navigation on Ctrl/Cmd/Graphite)
        document.addEventListener('click', (e) => {
            if (getSkin() !== 'corbel') return;
            if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return;

            const trigger = e.target.closest('[data-open-ticket]');
            if (trigger) {
                e.preventDefault();
                window.openTicketSheet(trigger.getAttribute('data-open-ticket'), trigger.getAttribute('data-return-to') || 'tickets');
                return;
            }
            const row = e.target.closest('tr.cb-ticket-row');
            if (row && !e.target.closest('a, button, input, form')) {
                window.openTicketSheet(row.getAttribute('data-ticket-id'), row.getAttribute('data-return-to') || 'tickets');
            }
        });

        // Auto-open drawer after redirect ?open=<id>
        try {
            const params = new URLSearchParams(window.location.search);
            const openId = params.get('open');
            if (openId) {
                const ret = window.location.pathname.startsWith('/workspace') ? 'workspace' : 'tickets';
                window.openTicketSheet(openId, ret);
            }
        } catch (e) {}
    }

    /* Animated 31-tick semicircular SLA gauge */
    function initCorbelGauges() {
        const TICKS = 31;
        const reduced = prefersReducedMotion();
        document.querySelectorAll('[data-cb-gauge]').forEach((root) => {
            const raw = parseFloat(root.getAttribute('data-score') || '0');
            const score = Math.max(0, Math.min(100, Number.isFinite(raw) ? raw : 0));
            const arc = root.querySelector('.cb-gauge-arc');
            const knobOuter = root.querySelector('.cb-gauge-knob-outer');
            const knobInner = root.querySelector('.cb-gauge-knob-inner');
            const numEl = root.querySelector('.cb-gauge-num');
            const ticksGroup = root.querySelector('.cb-gauge-ticks');

            const tickLines = [];
            if (ticksGroup && ticksGroup.children.length === 0) {
                for (let i = 0; i < TICKS; i++) {
                    const a = Math.PI - (i / (TICKS - 1)) * Math.PI;
                    const r1 = 104, r2 = i % 5 === 0 ? 113 : 109;
                    const line = document.createElementNS('http://www.w3.org/2000/svg', 'line');
                    line.setAttribute('x1', (120 + r1 * Math.cos(a)).toFixed(2));
                    line.setAttribute('y1', (125 - r1 * Math.sin(a)).toFixed(2));
                    line.setAttribute('x2', (120 + r2 * Math.cos(a)).toFixed(2));
                    line.setAttribute('y2', (125 - r2 * Math.sin(a)).toFixed(2));
                    line.setAttribute('stroke', 'var(--cb-primary)');
                    line.setAttribute('stroke-width', '2');
                    line.setAttribute('stroke-linecap', 'round');
                    line.style.opacity = '0.16';
                    line.style.transition = 'opacity 0.25s ease';
                    ticksGroup.appendChild(line);
                    tickLines.push(line);
                }
            } else if (ticksGroup) {
                Array.from(ticksGroup.children).forEach((el) => tickLines.push(el));
            }

            const arcLen = arc && arc.getTotalLength ? arc.getTotalLength() : 282.74;
            if (arc) arc.style.strokeDasharray = String(arcLen);

            function renderFrame(val) {
                const ratio = val / 100;
                if (arc) arc.style.strokeDashoffset = String(arcLen * (1 - ratio));
                const angle = Math.PI - ratio * Math.PI;
                const kx = (120 + 90 * Math.cos(angle)).toFixed(2);
                const ky = (125 - 90 * Math.sin(angle)).toFixed(2);
                if (knobOuter) { knobOuter.setAttribute('cx', kx); knobOuter.setAttribute('cy', ky); }
                if (knobInner) { knobInner.setAttribute('cx', kx); knobInner.setAttribute('cy', ky); }
                if (numEl) numEl.textContent = (Math.round(val * 10) / 10).toFixed(val % 1 === 0 ? 0 : 1) + '%';
                const lit = val > 0.5 ? Math.round(ratio * (TICKS - 1)) : -1;
                tickLines.forEach((line, idx) => { line.style.opacity = idx <= lit ? '0.88' : '0.16'; });
            }

            if (reduced) { renderFrame(score); return; }
            const start = performance.now();
            function step(now) {
                const t = Math.min(1, (now - start) / 1000);
                renderFrame(score * (1 - Math.pow(1 - t, 3)));
                if (t < 1) requestAnimationFrame(step);
                else renderFrame(score);
            }
            requestAnimationFrame(step);
        });
    }

    /* Analytics Heatmap Tooltip */
    function initHeatmap() {
        const card = document.querySelector('.cb-heat-card');
        const tip = document.getElementById('cb-heat-tip');
        const tipVal = document.getElementById('cb-heat-tip-val');
        const tipMeta = document.getElementById('cb-heat-tip-meta');
        if (!card || !tip) return;

        function show(el) {
            const c = el.getAttribute('data-count') || '0';
            const d = el.getAttribute('data-day') || '';
            const p = el.getAttribute('data-part') || '';
            const cardRect = card.getBoundingClientRect();
            const r = el.getBoundingClientRect();
            tipVal.textContent = c + ' заявок';
            tipMeta.textContent = d + ', ' + p;
            tip.style.left = (r.left - cardRect.left + r.width / 2) + 'px';
            tip.style.top = (r.top - cardRect.top) + 'px';
            tip.hidden = false;
        }
        function hide() { tip.hidden = true; }

        card.querySelectorAll('.cb-heat-cell').forEach((cell) => {
            cell.addEventListener('pointerenter', () => show(cell));
            cell.addEventListener('focus', () => show(cell));
            cell.addEventListener('pointerleave', hide);
            cell.addEventListener('blur', hide);
        });
    }

    /* Interactive SVG Donut Chart for Categories */
    function initCategoryDonut() {
        const svg = document.getElementById('cb-cat-donut');
        const pctEl = document.getElementById('cb-donut-pct');
        const lblEl = document.getElementById('cb-donut-label');
        const items = Array.from(document.querySelectorAll('.cb-donut-item'));
        if (!svg || !items.length) return;

        const total = items.reduce((s, el) => s + (parseFloat(el.getAttribute('data-donut-pct') || '0')), 0) || 100;
        const r = 60;
        const circ = 2 * Math.PI * r;
        const gap = 3;
        let offset = 0;
        const circles = [];

        items.forEach((btn, idx) => {
            const pct = parseFloat(btn.getAttribute('data-donut-pct') || '0');
            const segLen = Math.max(0, (pct / total) * circ - gap);
            const c = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
            c.setAttribute('cx', '80');
            c.setAttribute('cy', '80');
            c.setAttribute('r', String(r));
            c.setAttribute('fill', 'none');
            c.setAttribute('stroke', 'var(--cb-c' + ((idx % 5) + 1) + ')');
            c.setAttribute('stroke-width', '20');
            c.setAttribute('stroke-dasharray', segLen + ' ' + (circ - segLen));
            c.setAttribute('stroke-dashoffset', String(-offset));
            c.setAttribute('transform', 'rotate(-90 80 80)');
            c.style.cursor = 'pointer';
            c.style.transition = 'opacity 0.2s ease, stroke-width 0.2s ease';
            svg.appendChild(c);
            circles.push(c);
            offset += (pct / total) * circ;

            const focus = () => activate(idx);
            c.addEventListener('pointerenter', focus);
            btn.addEventListener('pointerenter', focus);
            btn.addEventListener('focus', focus);
            btn.addEventListener('click', focus);
        });

        function activate(activeIdx) {
            items.forEach((btn, i) => {
                btn.classList.toggle('is-active', i === activeIdx);
                btn.style.opacity = i === activeIdx ? '1' : '0.48';
            });
            circles.forEach((c, i) => {
                c.style.opacity = i === activeIdx ? '1' : '0.32';
                c.setAttribute('stroke-width', i === activeIdx ? '24' : '20');
            });
            const target = items[activeIdx];
            if (target && pctEl && lblEl) {
                pctEl.textContent = (target.getAttribute('data-donut-pct') || '0') + '%';
                lblEl.textContent = target.getAttribute('data-donut-label') || '';
            }
        }

        function reset() {
            items.forEach((b) => { b.classList.remove('is-active'); b.style.opacity = '1'; });
            circles.forEach((c) => { c.style.opacity = '1'; c.setAttribute('stroke-width', '20'); });
            if (items[0] && pctEl && lblEl) {
                pctEl.textContent = (items[0].getAttribute('data-donut-pct') || '0') + '%';
                lblEl.textContent = items[0].getAttribute('data-donut-label') || '';
            }
        }

        const card = svg.closest('.cb-donut-card');
        if (card) card.addEventListener('pointerleave', reset);
    }

    /* Cross-tab sync */
    window.addEventListener('storage', (e) => {
        if ([STORAGE_SKIN, STORAGE_PALETTE, STORAGE_THEME_CORBEL, STORAGE_THEME_GRAPHITE].includes(e.key)) {
            const skin = readStore(STORAGE_SKIN, 'corbel');
            const palette = readStore(STORAGE_PALETTE, 'pastel');
            const theme = readStore(themeKeyForSkin(skin), defaultThemeForSkin(skin));
            applyVisualState({ skin: skin, palette: palette, theme: theme }, false);
        }
    });

    function init() {
        syncControls(getSkin(), getTheme(), getPalette());
        initPopoverFallback();
        initNotifications();
        initNotifPrefs();
        initTicketSheetTriggers();
        initCorbelGauges();
        initHeatmap();
        initCategoryDonut();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
