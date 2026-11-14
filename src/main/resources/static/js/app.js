/* =========================================================
   Склад — общий JavaScript: тема, меню, уведомления,
   подтверждение удаления, сканер QR-кодов, загрузка фото
   ========================================================= */
(function () {
    'use strict';

    const $ = (sel, root) => (root || document).querySelector(sel);
    const $$ = (sel, root) => Array.from((root || document).querySelectorAll(sel));
    const base = (window.APP_BASE || '/').replace(/\/?$/, '/');

    document.addEventListener('DOMContentLoaded', () => {
        // Всплывающие окна лежат в верхней панели; переносим их в <body>,
        // иначе position: fixed будет считаться от панели (у неё backdrop-filter)
        $$('.topbar .modal, .topbar .toast-stack').forEach(el => document.body.appendChild(el));

        initTheme();
        initNav();
        initToasts();
        initConfirm();
        initScanner();
        initUpload();
        initHotkeys();
        initBell();
    });

    /* ---------- FR-13: колокольчик с уведомлениями об остатке ---------- */
    function initBell() {
        $$('.bell').forEach(bell => {
            const btn = $('[data-bell-toggle]', bell);
            btn.addEventListener('click', e => {
                e.stopPropagation();
                bell.classList.toggle('open');
            });
        });
        document.addEventListener('click', e => {
            $$('.bell.open').forEach(bell => {
                if (!bell.contains(e.target)) bell.classList.remove('open');
            });
        });
        document.addEventListener('keydown', e => {
            if (e.key === 'Escape') $$('.bell.open').forEach(b => b.classList.remove('open'));
        });
    }

    /* ---------- Тёмная / светлая тема ---------- */
    function initTheme() {
        $$('[data-theme-toggle]').forEach(btn => btn.addEventListener('click', () => {
            const next = document.documentElement.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
            document.documentElement.setAttribute('data-theme', next);
            try { localStorage.setItem('theme', next); } catch (e) { /* хранилище недоступно — тема просто не запомнится */ }
        }));
    }

    /* ---------- Мобильное меню ---------- */
    function initNav() {
        $$('[data-nav-toggle]').forEach(btn => btn.addEventListener('click', e => {
            e.stopPropagation();
            document.body.classList.toggle('nav-open');
        }));
        document.addEventListener('click', e => {
            if (document.body.classList.contains('nav-open') && !e.target.closest('.sidebar')) {
                document.body.classList.remove('nav-open');
            }
        });
    }

    /* ---------- Уведомления ---------- */
    function initToasts() {
        $$('.toast[data-autohide]').forEach(hideLater);
    }

    function hideLater(toast) {
        setTimeout(() => {
            toast.classList.add('hide');
            setTimeout(() => toast.remove(), 350);
        }, 5000);
    }

    // Показать уведомление из JS (например, после сканирования)
    window.showToast = function (text, tone) {
        let stack = $('.toast-stack');
        if (!stack) {
            stack = document.createElement('div');
            stack.className = 'toast-stack';
            document.body.appendChild(stack);
        }
        const toast = document.createElement('div');
        toast.className = 'toast';
        const icon = document.createElement('span');
        icon.className = 'stat-icon tone-' + (tone || 'green');
        icon.innerHTML = tone === 'red'
            ? '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M12 3 2 21h20L12 3z"/><path d="M12 10v5"/><path d="M12 18h.01"/></svg>'
            : '<svg class="icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="m5 12 5 5L20 7"/></svg>';
        const span = document.createElement('span');
        span.className = 'toast-text';
        span.textContent = text;
        toast.append(icon, span);
        stack.appendChild(toast);
        hideLater(toast);
    };

    /* ---------- Модальные окна ---------- */
    function openModal(modal) {
        modal.classList.add('open');
    }

    function closeModal(modal) {
        modal.classList.remove('open');
        modal.dispatchEvent(new Event('modal:close'));
    }

    document.addEventListener('click', e => {
        const closer = e.target.closest('[data-modal-close]');
        if (closer) closeModal(closer.closest('.modal'));
        else if (e.target.classList && e.target.classList.contains('modal')) closeModal(e.target);
    });
    document.addEventListener('keydown', e => {
        if (e.key === 'Escape') $$('.modal.open').forEach(closeModal);
    });

    /* ---------- Подтверждение удаления: <form data-confirm="Текст"> ---------- */
    function initConfirm() {
        const modal = $('#confirmModal');
        if (!modal) return;
        let pendingForm = null;

        $$('form[data-confirm]').forEach(form => form.addEventListener('submit', e => {
            if (form.dataset.confirmed === 'yes') return;
            e.preventDefault();
            pendingForm = form;
            $('#confirmTitle').textContent = form.dataset.confirmTitle || 'Удалить?';
            $('#confirmText').textContent = form.dataset.confirm;
            $('#confirmOk').textContent = form.dataset.confirmOk || 'Удалить';
            openModal(modal);
            setTimeout(() => $('#confirmOk').focus(), 50);
        }));

        $('#confirmOk').addEventListener('click', () => {
            if (!pendingForm) return;
            pendingForm.dataset.confirmed = 'yes';
            closeModal(modal);
            pendingForm.submit();
        });
    }

    /* ---------- Сканер QR-кодов ----------
       Кнопка [data-scan] открывает окно сканера.
       Если у кнопки есть data-scan-target="#select", найденный товар выбирается в этом списке,
       иначе — открывается карточка товара. */
    function initScanner() {
        const modal = $('#scanModal');
        if (!modal) return;
        const status = $('#scanStatus');
        let scanner = null;
        let targetSelect = null;
        let handled = false;

        const setStatus = (text, isError) => {
            status.textContent = text || '';
            status.classList.toggle('error', !!isError);
        };

        const lib = () => window.__Html5QrcodeLibrary__ && window.__Html5QrcodeLibrary__.Html5Qrcode;

        const stop = () => {
            if (scanner) {
                const s = scanner;
                scanner = null;
                s.stop().catch(() => {}).finally(() => { try { s.clear(); } catch (e) { /* уже очищен */ } });
            }
        };

        const onCode = code => {
            if (handled) return;
            handled = true;
            const sku = String(code).trim();
            stop();
            closeModal(modal);

            if (targetSelect) {
                const option = Array.from(targetSelect.options)
                    .find(o => (o.dataset.sku || '').toLowerCase() === sku.toLowerCase());
                if (option) {
                    targetSelect.value = option.value;
                    targetSelect.dispatchEvent(new Event('change', { bubbles: true }));
                    window.showToast('Найден товар: ' + option.dataset.name);
                    const qty = $('#quantity');
                    if (qty) qty.focus();
                } else {
                    window.showToast('Товар с артикулом «' + sku + '» не найден', 'red');
                }
            } else {
                window.location.href = base + 'products/by-sku?sku=' + encodeURIComponent(sku);
            }
        };

        $$('[data-scan]').forEach(btn => btn.addEventListener('click', () => {
            targetSelect = btn.dataset.scanTarget ? $(btn.dataset.scanTarget) : null;
            handled = false;
            openModal(modal);

            const Html5Qrcode = lib();
            if (!Html5Qrcode) {
                setStatus('Сканер не загрузился. Обновите страницу.', true);
                return;
            }
            setStatus('Запускаем камеру…');
            scanner = new Html5Qrcode('qr-reader', { verbose: false });
            scanner.start({ facingMode: 'environment' }, { fps: 12, aspectRatio: 1.3333 }, onCode, () => {})
                .then(() => setStatus('Наведите камеру на QR-код'))
                .catch(() => {
                    scanner = null;
                    setStatus('Камера недоступна. Разрешите доступ к камере или распознайте код с фото.', true);
                });
        }));

        modal.addEventListener('modal:close', stop);

        // Распознавание QR-кода с фотографии (если нет камеры)
        $('#scanFile').addEventListener('change', e => {
            const file = e.target.files && e.target.files[0];
            const Html5Qrcode = lib();
            if (!file || !Html5Qrcode) return;
            const decode = () => {
                const reader = new Html5Qrcode('qr-reader', { verbose: false });
                reader.scanFile(file, false)
                    .then(onCode)
                    .catch(() => setStatus('На фото не найден QR-код. Попробуйте другое фото.', true))
                    .finally(() => { e.target.value = ''; });
            };
            if (scanner) {
                const s = scanner;
                scanner = null;
                s.stop().catch(() => {}).finally(() => { try { s.clear(); } catch (err) { /* ok */ } decode(); });
            } else {
                decode();
            }
        });
    }

    /* ---------- Загрузка фото товара с предпросмотром ---------- */
    function initUpload() {
        $$('[data-upload]').forEach(zone => {
            const input = $('input[type=file]', zone);
            const preview = $('.upload-preview', zone);
            const remove = $('input[name=removeImage]', zone.parentElement);
            const maxBytes = 5 * 1024 * 1024;

            const show = file => {
                if (!file) return;
                if (!file.type.startsWith('image/')) {
                    window.showToast('Можно загрузить только изображение', 'red');
                    input.value = '';
                    return;
                }
                if (file.size > maxBytes) {
                    window.showToast('Файл больше 5 МБ — выберите фото поменьше', 'red');
                    input.value = '';
                    return;
                }
                const img = document.createElement('img');
                img.alt = 'Предпросмотр';
                img.src = URL.createObjectURL(file);
                preview.replaceChildren(img);
                if (remove) remove.checked = false;
            };

            input.addEventListener('change', () => show(input.files[0]));
            ['dragenter', 'dragover'].forEach(t => zone.addEventListener(t, e => { e.preventDefault(); zone.classList.add('drag'); }));
            ['dragleave', 'drop'].forEach(t => zone.addEventListener(t, e => { e.preventDefault(); zone.classList.remove('drag'); }));
            zone.addEventListener('drop', e => {
                const file = e.dataTransfer.files[0];
                if (!file) return;
                const dt = new DataTransfer();
                dt.items.add(file);
                input.files = dt.files;
                show(file);
            });
        });
    }

    /* ---------- Горячая клавиша «/» — поиск ---------- */
    function initHotkeys() {
        document.addEventListener('keydown', e => {
            const tag = (e.target.tagName || '').toLowerCase();
            if (e.key === '/' && !['input', 'textarea', 'select'].includes(tag)) {
                const search = $('#globalSearch');
                if (search) { e.preventDefault(); search.focus(); }
            }
        });
    }
})();
