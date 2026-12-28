/* Vyze Desk — theme/palette state, View Transitions, Popovers, Side Sheet (HTMX), Gauge, Heatmap & Donut. */
(function () {
    const KEY_PAL = 'vyze-palette-v2', KEY_THEME = 'vyze-theme-v2', KEY_NOTIF = 'vyze-notif-seen-id';
    const PALETTES = ['mono', 'pastel', 'ocean', 'sage'], THEMES = ['light', 'dark'];
    const read = (k, d) => { try { return localStorage.getItem(k) || d; } catch { return d; } };
    const write = (k, v) => { try { localStorage.setItem(k, v); } catch {} };
    const root = document.documentElement;
    const getPal = () => PALETTES.includes(root.dataset.palette) ? root.dataset.palette : (PALETTES.includes(read(KEY_PAL, 'mono')) ? read(KEY_PAL, 'mono') : 'mono');
    const getTheme = () => THEMES.includes(root.dataset.theme) ? root.dataset.theme : (THEMES.includes(read(KEY_THEME, 'dark')) ? read(KEY_THEME, 'dark') : 'dark');
    const reducedMotion = () => Boolean(window.matchMedia && matchMedia('(prefers-reduced-motion: reduce)').matches);

    function sync(theme, pal) {
        document.querySelectorAll('.theme-label').forEach((el) => el.textContent = theme === 'dark' ? 'Светлая' : 'Тёмная');
        document.querySelectorAll('[data-set-palette]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.setPalette === pal)));
        document.querySelectorAll('[data-set-theme]').forEach((b) => b.setAttribute('aria-pressed', String(b.dataset.setTheme === theme)));
    }

    function apply(next, persist) {
        const pal = PALETTES.includes(next.palette) ? next.palette : getPal();
        const theme = THEMES.includes(next.theme) ? next.theme : getTheme();
        root.dataset.palette = pal;
        root.dataset.theme = theme;
        const meta = document.querySelector('meta[name="color-scheme"]');
        if (meta) meta.content = theme;
        if (persist) { write(KEY_PAL, pal); write(KEY_THEME, theme); }
        sync(theme, pal);
        window.dispatchEvent(new CustomEvent('vyze-theme-changed', { detail: { theme, palette: pal } }));
    }

    function withCircleTransition(el, fn) {
        if (!document.startViewTransition || reducedMotion() || !el?.getBoundingClientRect) { fn(); return; }
        const r = el.getBoundingClientRect(), x = r.left + r.width / 2, y = r.top + r.height / 2;
        const end = Math.hypot(Math.max(x, innerWidth - x), Math.max(y, innerHeight - y));
        try {
            document.startViewTransition(fn).ready.then(() => root.animate(
                { clipPath: [`circle(0px at ${x}px ${y}px)`, `circle(${end}px at ${x}px ${y}px)`] },
                { duration: 560, easing: 'cubic-bezier(0.65,0,0.35,1)', pseudoElement: '::view-transition-new(root)' }
            )).catch(() => {});
        } catch { fn(); }
    }

    window.setTheme = (t, el) => { if (THEMES.includes(t) && t !== getTheme()) withCircleTransition(el, () => apply({ theme: t }, true)); };
    window.toggleTheme = (el) => window.setTheme(getTheme() === 'dark' ? 'light' : 'dark', el);
    window.setPalette = (p) => { if (PALETTES.includes(p)) apply({ palette: p }, true); };

    let canDisplayTrans;
    function supportsTopLayerExit() {
        if (canDisplayTrans === undefined) {
            if (!window.CSS?.supports?.('transition-behavior', 'allow-discrete') || !document.body) return false;
            const d = document.createElement('div');
            d.style.cssText = 'transition:display 1s allow-discrete!important;display:block';
            document.body.appendChild(d); getComputedStyle(d).display; d.style.display = 'none';
            canDisplayTrans = getComputedStyle(d).display === 'block'; d.remove();
        }
        return Boolean(window.CSS?.supports?.('overlay', 'auto') && canDisplayTrans);
    }

    async function closeWithExit(el, done) {
        if (!supportsTopLayerExit()) {
            el.setAttribute('data-closing', '');
            const anims = el.getAnimations ? el.getAnimations({ subtree: true }) : [];
            if (anims.length) await Promise.race([Promise.allSettled(anims.map((a) => a.finished)), new Promise((r) => setTimeout(r, 420))]);
            if (!el.hasAttribute('data-closing')) return;
            el.removeAttribute('data-closing');
        }
        done();
    }

    window.closePopoverById = (id) => {
        const pop = document.getElementById(id);
        if (!pop) return;
        if (!Object.hasOwn(HTMLElement.prototype, 'popover')) pop.classList.remove(':popover-open');
        else if (pop.matches(':popover-open')) closeWithExit(pop, () => pop.hidePopover());
    };

    function initPopoverFallback() {
        if (Object.hasOwn(HTMLElement.prototype, 'popover')) return;
        document.querySelectorAll('[popovertarget]').forEach((btn) => {
            const pop = document.getElementById(btn.getAttribute('popovertarget'));
            if (pop) btn.addEventListener('click', (e) => {
                e.preventDefault();
                document.querySelectorAll('[popover].\\:popover-open').forEach((o) => { if (o !== pop) o.classList.remove(':popover-open'); });
                pop.classList.toggle(':popover-open');
            });
        });
        document.addEventListener('keydown', (e) => { if (e.key === 'Escape') document.querySelectorAll('[popover].\\:popover-open').forEach((p) => p.classList.remove(':popover-open')); });
        document.addEventListener('click', (e) => document.querySelectorAll('[popover].\\:popover-open').forEach((p) => {
            if (!p.contains(e.target) && !e.target.closest?.(`[popovertarget="${p.id}"]`)) p.classList.remove(':popover-open');
        }));
    }

    const sheet = () => document.getElementById('cb-ticket-sheet');
    window.openTicketSheet = (id, returnTo) => {
        const dialog = sheet(), box = document.getElementById('cb-ticket-sheet-content');
        if (!dialog || !box) { location.href = '/tickets/' + id; return; }
        box.innerHTML = '<div class="cb-sheet-loading"><h1 id="cb-sheet-title" style="font-size:18px;margin:0">Загрузка заявки…</h1></div>';
        if (!dialog.open) dialog.showModal();
        fetch(`/tickets/${encodeURIComponent(id)}/drawer?returnTo=${encodeURIComponent(returnTo || 'tickets')}`, { headers: { 'X-Requested-With': 'fetch' } })
            .then((r) => { if (!r.ok) throw new Error(r.status); return r.text(); })
            .then((html) => {
                box.innerHTML = html;
                window.htmx?.process?.(box);
                box.querySelectorAll('.chat-box').forEach((cb) => { cb.scrollTop = cb.scrollHeight; });
            })
            .catch(() => { location.href = '/tickets/' + id; });
    };

    window.closeTicketSheet = () => {
        const dialog = sheet();
        if (!dialog?.open) return;
        try {
            const u = new URL(location.href);
            if (u.searchParams.has('open')) { u.searchParams.delete('open'); history.replaceState({}, '', u.pathname + u.search + u.hash); }
        } catch {}
        closeWithExit(dialog, () => dialog.close());
    };

    window.switchSheetTab = (tab) => {
        document.querySelectorAll('[data-sheet-tab]').forEach((b) => b.classList.toggle('is-active', b.dataset.sheetTab === tab));
        document.querySelectorAll('[data-sheet-pane]').forEach((p) => p.hidden = p.dataset.sheetPane !== tab);
    };
    window.insertChatMacro = (inputId, text) => {
        const input = document.getElementById(inputId);
        if (!input) return;
        input.value = text;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        input.focus();
    };
    window.insertDrawerMacro = (text) => window.insertChatMacro('drawer-chat-input', text);
    window.markNotificationsRead = () => {
        const dot = document.getElementById('cb-notif-dot');
        if (dot) { if (dot.dataset.latest) write(KEY_NOTIF, dot.dataset.latest); dot.hidden = true; }
    };
    window.toggleNotifPref = (btn) => {
        const next = String(btn.getAttribute('aria-checked') !== 'true');
        btn.setAttribute('aria-checked', next);
        write('vyze-pref-' + btn.dataset.notifPref, next);
    };

    function initSheet() {
        const dialog = sheet();
        if (!dialog) return;
        dialog.addEventListener('cancel', (e) => { e.preventDefault(); window.closeTicketSheet(); });
        // Clear drawer DOM on close so HTMX polling (every 4s) stops immediately
        dialog.addEventListener('close', () => {
            const c = document.getElementById('cb-ticket-sheet-content');
            if (c) c.innerHTML = '';
        });
        if (!('closedBy' in HTMLDialogElement.prototype)) {
            const outside = (e) => { const r = dialog.getBoundingClientRect(); return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom; };
            let down = false;
            dialog.addEventListener('pointerdown', (e) => down = outside(e));
            dialog.addEventListener('pointerup', (e) => { if (down && outside(e)) window.closeTicketSheet(); });
        }
        document.addEventListener('click', (e) => {
            if (e.metaKey || e.ctrlKey || e.shiftKey || e.altKey || e.button !== 0) return;
            const trig = e.target.closest('[data-open-ticket]');
            if (trig) { e.preventDefault(); window.openTicketSheet(trig.dataset.openTicket, trig.dataset.returnTo || 'tickets'); return; }
            const row = e.target.closest('tr.cb-ticket-row');
            if (row && !e.target.closest('a,button,input,form')) window.openTicketSheet(row.dataset.ticketId, row.dataset.returnTo || 'tickets');
        });
        try {
            const openId = new URLSearchParams(location.search).get('open');
            if (openId) window.openTicketSheet(openId, location.pathname.startsWith('/workspace') ? 'workspace' : 'tickets');
        } catch {}
    }

    function initGauges() {
        const TICKS = 31, reduce = reducedMotion();
        document.querySelectorAll('[data-cb-gauge]').forEach((el) => {
            const score = Math.max(0, Math.min(100, parseFloat(el.dataset.score || '0') || 0));
            const arc = el.querySelector('.cb-gauge-arc'), ko = el.querySelector('.cb-gauge-knob-outer'),
                  ki = el.querySelector('.cb-gauge-knob-inner'), num = el.querySelector('.cb-gauge-num'), tg = el.querySelector('.cb-gauge-ticks');
            const lines = tg && tg.children.length ? Array.from(tg.children) : Array.from({ length: tg ? TICKS : 0 }, (_, i) => {
                const a = Math.PI - (i / (TICKS - 1)) * Math.PI, r2 = i % 5 === 0 ? 113 : 109;
                const l = document.createElementNS('http://www.w3.org/2000/svg', 'line');
                Object.entries({ x1: (120 + 104 * Math.cos(a)).toFixed(2), y1: (125 - 104 * Math.sin(a)).toFixed(2),
                    x2: (120 + r2 * Math.cos(a)).toFixed(2), y2: (125 - r2 * Math.sin(a)).toFixed(2),
                    stroke: 'var(--cb-primary)', 'stroke-width': 2, 'stroke-linecap': 'round' }).forEach(([k, v]) => l.setAttribute(k, v));
                l.style.cssText = 'opacity:.16;transition:opacity .25s ease';
                return tg.appendChild(l);
            });
            const len = arc?.getTotalLength?.() || 282.74;
            if (arc) arc.style.strokeDasharray = String(len);
            const draw = (v) => {
                const r = v / 100, a = Math.PI - r * Math.PI, kx = (120 + 90 * Math.cos(a)).toFixed(2), ky = (125 - 90 * Math.sin(a)).toFixed(2);
                if (arc) arc.style.strokeDashoffset = String(len * (1 - r));
                [ko, ki].forEach((k) => { if (k) { k.setAttribute('cx', kx); k.setAttribute('cy', ky); } });
                if (num) num.textContent = (Math.round(v * 10) / 10).toFixed(v % 1 === 0 ? 0 : 1) + '%';
                const lit = v > 0.5 ? Math.round(r * (TICKS - 1)) : -1;
                lines.forEach((l, i) => l.style.opacity = i <= lit ? '0.88' : '0.16');
            };
            if (reduce) { draw(score); return; }
            const t0 = performance.now();
            const tick = (now) => { const p = Math.min(1, (now - t0) / 1000); draw(score * (1 - (1 - p) ** 3)); if (p < 1) requestAnimationFrame(tick); };
            requestAnimationFrame(tick);
        });
    }

    function initHeatmap() {
        const card = document.querySelector('.cb-heat-card'), tip = document.getElementById('cb-heat-tip');
        if (!card || !tip) return;
        const val = document.getElementById('cb-heat-tip-val'), meta = document.getElementById('cb-heat-tip-meta');
        const show = (c) => {
            const cr = card.getBoundingClientRect(), r = c.getBoundingClientRect();
            val.textContent = (c.dataset.count || '0') + ' заявок';
            meta.textContent = `${c.dataset.day || ''}, ${c.dataset.part || ''}`;
            tip.style.left = (r.left - cr.left + r.width / 2) + 'px';
            tip.style.top = (r.top - cr.top) + 'px';
            tip.hidden = false;
        };
        card.querySelectorAll('.cb-heat-cell').forEach((c) => {
            ['pointerenter', 'focus'].forEach((ev) => c.addEventListener(ev, () => show(c)));
            ['pointerleave', 'blur'].forEach((ev) => c.addEventListener(ev, () => tip.hidden = true));
        });
    }

    function initDonut() {
        const svg = document.getElementById('cb-cat-donut'), items = Array.from(document.querySelectorAll('.cb-donut-item'));
        if (!svg || !items.length) return;
        const pctEl = document.getElementById('cb-donut-pct'), lblEl = document.getElementById('cb-donut-label');
        const total = items.reduce((s, el) => s + (parseFloat(el.dataset.donutPct) || 0), 0) || 100, circ = 2 * Math.PI * 60;
        let offset = 0;
        const setLabel = (el) => { if (el && pctEl && lblEl) { pctEl.textContent = (el.dataset.donutPct || '0') + '%'; lblEl.textContent = el.dataset.donutLabel || ''; } };
        const circles = items.map((btn, i) => {
            const share = ((parseFloat(btn.dataset.donutPct) || 0) / total) * circ, len = Math.max(0, share - 3);
            const c = document.createElementNS('http://www.w3.org/2000/svg', 'circle');
            Object.entries({ cx: 80, cy: 80, r: 60, fill: 'none', stroke: `var(--cb-c${(i % 5) + 1})`, 'stroke-width': 20,
                'stroke-dasharray': `${len} ${circ - len}`, 'stroke-dashoffset': -offset, transform: 'rotate(-90 80 80)' }).forEach(([k, v]) => c.setAttribute(k, v));
            c.style.cssText = 'cursor:pointer;transition:opacity .2s ease,stroke-width .2s ease';
            offset += share;
            const on = () => {
                items.forEach((b, j) => { b.classList.toggle('is-active', j === i); b.style.opacity = j === i ? '1' : '0.48'; });
                circles.forEach((x, j) => { x.style.opacity = j === i ? '1' : '0.32'; x.setAttribute('stroke-width', j === i ? '24' : '20'); });
                setLabel(btn);
            };
            c.addEventListener('pointerenter', on);
            ['pointerenter', 'focus', 'click'].forEach((ev) => btn.addEventListener(ev, on));
            return svg.appendChild(c);
        });
        svg.closest('.cb-donut-card')?.addEventListener('pointerleave', () => {
            items.forEach((b) => { b.classList.remove('is-active'); b.style.opacity = '1'; });
            circles.forEach((c) => { c.style.opacity = '1'; c.setAttribute('stroke-width', '20'); });
            setLabel(items[0]);
        });
    }

    window.addEventListener('storage', (e) => {
        if (e.key === KEY_PAL || e.key === KEY_THEME) apply({ palette: read(KEY_PAL, 'mono'), theme: read(KEY_THEME, 'dark') }, false);
    });

    // ── Chat Composer (CSP-safe: no inline hx-on::* handlers) ────────────────
    const MAX_FILE_BYTES = 5 * 1024 * 1024;
    const MIME_TO_EXT = {
        'image/png': '.png',
        'image/jpeg': '.jpg',
        'image/webp': '.webp',
        'image/gif': '.gif'
    };
    const ALLOWED_EXT = ['.png', '.jpg', '.jpeg', '.webp', '.gif', '.pdf', '.txt', '.log'];
    const fmtSize = (b) => b < 1024 * 1024
        ? `${Math.max(1, Math.round(b / 1024))} KB`
        : `${(b / (1024 * 1024)).toFixed(1)} MB`;

    function closeAllEmojiPops(except) {
        document.querySelectorAll('.cb-emoji-pop:not([hidden])').forEach((pop) => {
            if (pop === except) return;
            pop.hidden = true;
            const btn = pop.parentElement?.querySelector('[data-emoji-toggle]');
            if (btn) btn.setAttribute('aria-expanded', 'false');
        });
    }

    function setComposerError(form, msg) {
        const err = form?.querySelector('.cb-composer-err');
        if (!err) return;
        err.textContent = msg || '';
        err.hidden = !msg;
    }

    function syncComposerState(form) {
        if (!form) return;
        const input = form.querySelector('.cb-composer-input');
        const fileInput = form.querySelector('.cb-composer-file-input');
        const count = form.querySelector('.cb-composer-count');
        const send = form.querySelector('.cb-composer-send');
        const val = input ? input.value : '';
        const maxLen = input ? (parseInt(input.getAttribute('maxlength') || '2000', 10) || 2000) : 2000;
        const hasFile = Boolean(fileInput?.files?.length);
        if (count) {
            count.textContent = `${val.length}/${maxLen}`;
            count.classList.toggle('is-near', val.length > maxLen * 0.9);
        }
        if (send) send.disabled = !(val.trim().length > 0 || hasFile);
    }

    function clearComposerAttachment(form) {
        if (!form) return;
        const fileInput = form.querySelector('.cb-composer-file-input');
        const filesBox = form.querySelector('.cb-composer-files');
        if (filesBox) {
            if (filesBox.dataset.blobUrl) {
                URL.revokeObjectURL(filesBox.dataset.blobUrl);
                delete filesBox.dataset.blobUrl;
            }
            filesBox.innerHTML = '';
            filesBox.hidden = true;
        }
        if (fileInput) fileInput.value = '';
        syncComposerState(form);
    }

    function renderComposerFilePreview(form, file) {
        const filesBox = form?.querySelector('.cb-composer-files');
        if (!filesBox || !file) return;
        if (filesBox.dataset.blobUrl) {
            URL.revokeObjectURL(filesBox.dataset.blobUrl);
            delete filesBox.dataset.blobUrl;
        }
        filesBox.innerHTML = '';
        const chip = document.createElement('span');
        chip.className = 'cb-composer-chip';

        if (file.type?.startsWith('image/')) {
            const url = URL.createObjectURL(file);
            filesBox.dataset.blobUrl = url;
            const img = document.createElement('img');
            img.className = 'cb-composer-thumb';
            img.src = url;
            img.alt = file.name;
            chip.appendChild(img);
        } else {
            const ico = document.createElement('span');
            ico.className = 'cb-composer-file-ico';
            ico.setAttribute('aria-hidden', 'true');
            ico.innerHTML = '<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>';
            chip.appendChild(ico);
        }

        const meta = document.createElement('span');
        meta.className = 'cb-composer-file-meta';
        const nameEl = document.createElement('span');
        nameEl.className = 'cb-composer-file-name';
        nameEl.textContent = file.name;
        const sizeEl = document.createElement('span');
        sizeEl.className = 'cb-composer-file-size';
        sizeEl.textContent = fmtSize(file.size);
        meta.append(nameEl, sizeEl);
        chip.appendChild(meta);

        const rm = document.createElement('button');
        rm.type = 'button';
        rm.className = 'cb-composer-file-rm';
        rm.setAttribute('data-file-remove', '');
        rm.setAttribute('aria-label', `Удалить ${file.name}`);
        rm.innerHTML = '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M18 6 6 18M6 6l12 12"/></svg>';
        chip.appendChild(rm);

        filesBox.appendChild(chip);
        filesBox.hidden = false;
    }

    function attachFileToComposer(form, file) {
        if (!form || !file) return false;
        const fileInput = form.querySelector('.cb-composer-file-input');
        if (!fileInput) return false;
        const name = (file.name || '').toLowerCase();
        const dot = name.lastIndexOf('.');
        const ext = dot >= 0 ? name.slice(dot) : '';
        if (!ALLOWED_EXT.includes(ext)) {
            clearComposerAttachment(form);
            setComposerError(form, 'Недопустимый формат. Разрешены: PNG, JPG, WEBP, GIF, PDF, TXT, LOG.');
            return false;
        }
        if (file.size > MAX_FILE_BYTES) {
            clearComposerAttachment(form);
            setComposerError(form, `Файл слишком большой (${fmtSize(file.size)}). Максимум — 5 МБ.`);
            return false;
        }
        try {
            const dt = new DataTransfer();
            dt.items.add(file);
            fileInput.files = dt.files;
        } catch {
            // Fallback for environments where DataTransfer isn't assignable: keep native fileInput selection
            if (!fileInput.files?.length) {
                setComposerError(form, 'Браузер не поддерживает вставку из буфера. Нажмите на скрепку.');
                return false;
            }
        }
        setComposerError(form, '');
        renderComposerFilePreview(form, file);
        syncComposerState(form);
        return true;
    }

    function resetComposerForm(form) {
        if (!form) return;
        form.reset();
        const input = form.querySelector('.cb-composer-input, input[name="content"]');
        if (input) input.value = '';
        setComposerError(form, '');
        clearComposerAttachment(form);
        syncComposerState(form);
        closeAllEmojiPops();
    }

    document.addEventListener('input', (e) => {
        const input = e.target.closest?.('.cb-composer-input');
        if (!input) return;
        syncComposerState(input.closest('.cb-composer-form'));
    });

    // IME-safe Enter-to-submit (handles Safari out-of-order compositionend via keyCode === 229)
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeAllEmojiPops();
            return;
        }
        const input = e.target.closest?.('.cb-composer-input');
        if (!input || e.key !== 'Enter' || e.shiftKey) return;
        e.preventDefault();
        if (e.isComposing || e.keyCode === 229) return;
        const form = input.closest('.cb-composer-form');
        const send = form?.querySelector('.cb-composer-send');
        if (form && (!send || !send.disabled)) form.requestSubmit();
    });

    document.addEventListener('change', (e) => {
        const fileInput = e.target.closest?.('.cb-composer-file-input');
        if (!fileInput) return;
        const form = fileInput.closest('.cb-composer-form');
        const file = fileInput.files?.[0];
        if (!file) { clearComposerAttachment(form); return; }
        attachFileToComposer(form, file);
        form?.querySelector('.cb-composer-input')?.focus();
    });

    // Ctrl+V screenshot paste (images up to 5 MB) inside chat card or composer
    document.addEventListener('paste', (e) => {
        const card = e.target.closest?.('.cb-chat-card, .cb-composer-form');
        if (!card) return;
        const form = card.matches?.('.cb-composer-form') ? card : card.querySelector('.cb-composer-form');
        if (!form) return;
        const items = Array.from(e.clipboardData?.items || []);
        const imgItem = items.find((it) => it.kind === 'file' && it.type?.startsWith('image/'));
        if (!imgItem) return;
        const raw = imgItem.getAsFile();
        if (!raw) return;
        e.preventDefault();
        const mime = raw.type in MIME_TO_EXT ? raw.type : 'image/png';
        const ext = MIME_TO_EXT[mime];
        if (raw.size > MAX_FILE_BYTES) {
            setComposerError(form, `Скриншот слишком большой (${fmtSize(raw.size)}). Максимум — 5 МБ.`);
            return;
        }
        const file = new File([raw], `screenshot-${Date.now()}${ext}`, { type: mime });
        attachFileToComposer(form, file);
    });

    document.addEventListener('click', (e) => {
        const macroBtn = e.target.closest?.('[data-macro-target]');
        if (macroBtn) {
            window.insertChatMacro(macroBtn.dataset.macroTarget, macroBtn.dataset.macroText || '');
            return;
        }
        const fileTrig = e.target.closest?.('[data-file-trigger]');
        if (fileTrig) {
            fileTrig.closest('.cb-composer-form')?.querySelector('.cb-composer-file-input')?.click();
            return;
        }
        const rmBtn = e.target.closest?.('[data-file-remove]');
        if (rmBtn) {
            const form = rmBtn.closest('.cb-composer-form');
            clearComposerAttachment(form);
            setComposerError(form, '');
            form?.querySelector('.cb-composer-input')?.focus();
            return;
        }
        const emojiTog = e.target.closest?.('[data-emoji-toggle]');
        if (emojiTog) {
            const pop = emojiTog.parentElement?.querySelector('.cb-emoji-pop');
            if (!pop) return;
            const willOpen = pop.hidden;
            closeAllEmojiPops(pop);
            pop.hidden = !willOpen;
            emojiTog.setAttribute('aria-expanded', String(willOpen));
            return;
        }
        const emojiBtn = e.target.closest?.('[data-emoji]');
        if (emojiBtn) {
            const form = emojiBtn.closest('.cb-composer-form');
            const input = form?.querySelector('.cb-composer-input');
            const em = emojiBtn.dataset.emoji || '';
            if (input && em) {
                const maxLen = parseInt(input.getAttribute('maxlength') || '2000', 10) || 2000;
                const start = input.selectionStart ?? input.value.length;
                const end = input.selectionEnd ?? input.value.length;
                const next = (input.value.slice(0, start) + em + input.value.slice(end)).slice(0, maxLen);
                const pos = Math.min(start + em.length, next.length);
                input.value = next;
                input.focus();
                try { input.setSelectionRange(pos, pos); } catch {}
                syncComposerState(form);
            }
            closeAllEmojiPops();
            return;
        }
        if (!e.target.closest?.('.cb-emoji-wrap')) closeAllEmojiPops();
        const box = e.target.closest?.('.cb-composer');
        if (box && !e.target.closest('button, input, textarea, label, a, .cb-emoji-pop')) {
            box.querySelector('.cb-composer-input')?.focus();
        }
    });

    // Skip unchanged HTMX polling swaps so images & messages never flicker; animate only newly added messages
    const chatSwapState = new WeakMap();
    const domParser = new DOMParser();
    document.addEventListener('htmx:beforeSwap', (e) => {
        const target = e.detail?.target;
        if (!target?.classList?.contains('chat-box')) return;
        const curThread = target.querySelector('.chat-thread');
        const curSig = curThread?.getAttribute('data-chat-sig');
        const raw = e.detail?.serverResponse;
        if (curSig && typeof raw === 'string') {
            const nextThread = domParser.parseFromString(raw, 'text/html').querySelector('.chat-thread');
            const nextSig = nextThread?.getAttribute('data-chat-sig');
            if (nextSig && curSig === nextSig) {
                e.detail.shouldSwap = false;
                return;
            }
        }
        const knownIds = new Set();
        target.querySelectorAll('.chat-msg[data-msg-id]').forEach((el) => knownIds.add(el.dataset.msgId));
        chatSwapState.set(target, {
            nearBottom: target.scrollHeight - target.scrollTop - target.clientHeight < 64,
            knownIds
        });
    });
    document.addEventListener('htmx:afterSwap', (e) => {
        const target = e.detail?.target;
        if (!target?.classList?.contains('chat-box')) return;
        const state = chatSwapState.get(target);
        if (state?.knownIds) {
            target.querySelectorAll('.chat-msg[data-msg-id]').forEach((el) => {
                if (!state.knownIds.has(el.dataset.msgId)) el.classList.add('is-fresh');
            });
        }
        if (state?.nearBottom !== false) {
            target.scrollTop = target.scrollHeight;
        }
    });

    // Clear chat composer after HTMX send without relying on hx-on::after-request (blocked by strict CSP without unsafe-eval)
    document.addEventListener('htmx:afterRequest', (e) => {
        const form = e.detail?.elt?.closest?.('form.chat-form');
        if (!form || !e.detail?.successful) return;
        resetComposerForm(form);
        const targetSel = form.getAttribute('hx-target');
        const box = targetSel ? document.querySelector(targetSel) : null;
        if (box) requestAnimationFrame(() => { box.scrollTop = box.scrollHeight; });
    });

    const init = () => {
        sync(getTheme(), getPal());
        initPopoverFallback();
        const dot = document.getElementById('cb-notif-dot');
        if (dot?.dataset.latest && read(KEY_NOTIF, '') === dot.dataset.latest) dot.hidden = true;
        document.querySelectorAll('[data-notif-pref]').forEach((b) => { const v = read('vyze-pref-' + b.dataset.notifPref, null); if (v !== null) b.setAttribute('aria-checked', v); });
        document.querySelectorAll('.chat-box').forEach((cb) => { cb.scrollTop = cb.scrollHeight; });
        document.querySelectorAll('.cb-composer-form').forEach(syncComposerState);
        initSheet(); initGauges(); initHeatmap(); initDonut();
    };
    document.readyState === 'loading' ? document.addEventListener('DOMContentLoaded', init) : init();
})();
