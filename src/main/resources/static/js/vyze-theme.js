/* Vyze Desk — Visual state manager (Corbel / Graphite skins, Light / Dark themes, 4 palettes)
 * Includes View Transitions circular wipe, Popover progressive fallback, and SVG SLA Gauge animation.
 */
(function () {
    const STORAGE_SKIN = 'vyze-skin';
    const STORAGE_PALETTE = 'vyze-palette';
    const STORAGE_THEME_LEGACY = 'vyze-theme';
    const STORAGE_THEME_CORBEL = 'vyze-theme-corbel';
    const STORAGE_THEME_GRAPHITE = 'vyze-theme-graphite';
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
        } catch (e) {
            /* ignore storage quota/privacy errors */
        }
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
        if (meta) {
            meta.setAttribute('content', theme);
        }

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
            }).catch(() => { /* decoration only */ });
        } catch (e) {
            updateFn();
        }
    }

    window.setTheme = function (nextTheme, triggerEl) {
        if (!VALID_THEMES.includes(nextTheme)) return;
        if (nextTheme === getTheme()) return;
        runWithCircularTransition(triggerEl, () => {
            applyVisualState({ theme: nextTheme }, true);
        });
    };

    window.toggleTheme = function (triggerEl) {
        const next = getTheme() === 'dark' ? 'light' : 'dark';
        window.setTheme(next, triggerEl);
    };

    window.setPalette = function (palette) {
        if (!VALID_PALETTES.includes(palette)) return;
        applyVisualState({ palette: palette }, true);
    };

    window.setSkin = function (nextSkin, triggerEl) {
        if (!VALID_SKINS.includes(nextSkin)) return;
        if (nextSkin === getSkin()) return;
        const savedTheme = readStore(themeKeyForSkin(nextSkin), defaultThemeForSkin(nextSkin));
        runWithCircularTransition(triggerEl, () => {
            applyVisualState({ skin: nextSkin, theme: savedTheme }, true);
        });
    };

    window.toggleSkin = function (explicitSkin, triggerEl) {
        const next = explicitSkin && VALID_SKINS.includes(explicitSkin)
            ? explicitSkin
            : (getSkin() === 'corbel' ? 'graphite' : 'corbel');
        window.setSkin(next, triggerEl);
    };

    /* Popover progressive enhancement & exit animation fallback */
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

    window.closeStylePopover = async function () {
        const pop = document.getElementById('cb-style-popover');
        if (!pop) return;
        const hasNative = Object.hasOwn(HTMLElement.prototype, 'popover');
        if (!hasNative) {
            pop.classList.remove(':popover-open');
            return;
        }
        if (!pop.matches(':popover-open')) return;
        if (!supportsTopLayerExit()) {
            pop.setAttribute('data-closing', '');
            const animations = pop.getAnimations ? pop.getAnimations({ subtree: true }) : [];
            if (animations.length > 0) {
                await Promise.race([
                    Promise.allSettled(animations.map((a) => a.finished)),
                    new Promise((r) => setTimeout(r, 400))
                ]);
            }
            if (!pop.hasAttribute('data-closing')) return;
            pop.removeAttribute('data-closing');
        }
        pop.hidePopover();
    };

    function initPopoverFallback() {
        const pop = document.getElementById('cb-style-popover');
        if (!pop) return;
        if (Object.hasOwn(HTMLElement.prototype, 'popover')) return;

        document.querySelectorAll('[popovertarget="cb-style-popover"]').forEach((btn) => {
            btn.addEventListener('click', (e) => {
                e.preventDefault();
                pop.classList.toggle(':popover-open');
            });
        });
        document.addEventListener('keydown', (e) => {
            if (e.key === 'Escape') pop.classList.remove(':popover-open');
        });
        document.addEventListener('click', (e) => {
            if (!pop.classList.contains(':popover-open')) return;
            if (pop.contains(e.target)) return;
            if (e.target.closest && e.target.closest('[popovertarget="cb-style-popover"]')) return;
            pop.classList.remove(':popover-open');
        });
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
                    const r1 = 104;
                    const r2 = i % 5 === 0 ? 113 : 109;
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
            if (arc) {
                arc.style.strokeDasharray = String(arcLen);
            }

            function renderFrame(val) {
                const ratio = val / 100;
                if (arc) {
                    arc.style.strokeDashoffset = String(arcLen * (1 - ratio));
                }
                const angle = Math.PI - ratio * Math.PI;
                const kx = (120 + 90 * Math.cos(angle)).toFixed(2);
                const ky = (125 - 90 * Math.sin(angle)).toFixed(2);
                if (knobOuter) { knobOuter.setAttribute('cx', kx); knobOuter.setAttribute('cy', ky); }
                if (knobInner) { knobInner.setAttribute('cx', kx); knobInner.setAttribute('cy', ky); }
                if (numEl) { numEl.textContent = (Math.round(val * 10) / 10).toFixed(val % 1 === 0 ? 0 : 1) + '%'; }
                const lit = val > 0.5 ? Math.round(ratio * (TICKS - 1)) : -1;
                tickLines.forEach((line, idx) => {
                    line.style.opacity = idx <= lit ? '0.88' : '0.16';
                });
            }

            if (reduced) {
                renderFrame(score);
                return;
            }

            const start = performance.now();
            const duration = 1100;
            function step(now) {
                const t = Math.min(1, (now - start) / duration);
                const eased = 1 - Math.pow(1 - t, 3);
                renderFrame(score * eased);
                if (t < 1) {
                    requestAnimationFrame(step);
                } else {
                    renderFrame(score);
                }
            }
            requestAnimationFrame(step);
        });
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
        initCorbelGauges();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
