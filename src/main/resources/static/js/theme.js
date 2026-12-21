/**
 * Chuyển đổi giao diện Sáng / Tối (Light / Dark Mode) và lưu trong localStorage
 */
(function () {
    'use strict';
    const KEY = 'supportchat_theme';

    function applyTheme(mode) {
        document.body.classList.toggle('dark-mode', mode === 'dark');
        document.querySelectorAll('[data-theme-toggle]').forEach(btn => {
            const icon = btn.querySelector('i');
            if (icon) {
                icon.className = mode === 'dark' ? 'bi bi-sun-fill' : 'bi bi-moon-stars-fill';
            }
            btn.setAttribute('title', mode === 'dark' ? 'Chuyển sang giao diện Sáng' : 'Chuyển sang giao diện Tối');
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        const saved = localStorage.getItem(KEY) || 'light';
        applyTheme(saved);

        document.querySelectorAll('[data-theme-toggle]').forEach(btn => {
            btn.addEventListener('click', function () {
                const next = document.body.classList.contains('dark-mode') ? 'light' : 'dark';
                localStorage.setItem(KEY, next);
                applyTheme(next);
            });
        });
    });
})();
