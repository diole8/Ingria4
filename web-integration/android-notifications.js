// Подключите этот модуль в index.html (перед sync.js и ui-settings.js)
(function () {
    const IngriaNotify = {
        isAndroidApp() {
            return typeof window.AndroidBridge !== 'undefined';
        },

        // Вызывать из sync.js при обнаружении новых или изменённых заявок
        send(title, body, options = {}) {
            const category = options.category || 'new'; // 'new' | 'status'
            const isUrgent = Boolean(options.isUrgent);

            if (this.isAndroidApp()) {
                window.AndroidBridge.notifyTicket(title, body, category, isUrgent);
                return;
            }

            // Fallback для обычного браузера (Web Notifications)
            const prefs = this.getWebPrefs();
            if (!prefs.enabled) return;
            if (category === 'new' && !prefs.newTickets) return;
            if (category === 'status' && !prefs.statusChange) return;
            if (prefs.urgentOnly && !isUrgent) return;

            if ('Notification' in window && Notification.permission === 'granted') {
                new Notification(title, { body });
            }
        },

        // Открыть окно выбора уведомлений (нативное в APK или модальное в браузере)
        openSettings() {
            if (this.isAndroidApp()) {
                window.AndroidBridge.openNotificationSettings();
                return;
            }
            this.openWebModal();
        },

        getWebPrefs() {
            if (this.isAndroidApp()) {
                try {
                    return JSON.parse(window.AndroidBridge.getNotificationSettings());
                } catch (e) {}
            }
            try {
                return Object.assign(
                    { enabled: true, newTickets: true, statusChange: true, urgentOnly: false, mode: 'sound_vibe' },
                    JSON.parse(localStorage.getItem('ingria_notify_prefs') || '{}')
                );
            } catch (e) {
                return { enabled: true, newTickets: true, statusChange: true, urgentOnly: false, mode: 'sound_vibe' };
            }
        },

        saveWebPrefs(prefs) {
            if (this.isAndroidApp()) {
                window.AndroidBridge.saveNotificationSettings(
                    Boolean(prefs.enabled),
                    Boolean(prefs.newTickets),
                    Boolean(prefs.statusChange),
                    Boolean(prefs.urgentOnly),
                    prefs.mode || 'sound_vibe'
                );
                return;
            }
            localStorage.setItem('ingria_notify_prefs', JSON.stringify(prefs));
        },

        openWebModal() {
            if ('Notification' in window && Notification.permission === 'default') {
                Notification.requestPermission();
            }
            const prefs = this.getWebPrefs();
            const old = document.getElementById('ingria-notify-modal');
            if (old) old.remove();

            const modal = document.createElement('div');
            modal.id = 'ingria-notify-modal';
            modal.style.cssText = 'position:fixed;inset:0;background:rgba(0,0,0,.5);display:flex;align-items:center;justify-content:center;z-index:99999;';
            modal.innerHTML = `
                <div style="background:#fff;padding:20px;border-radius:10px;max-width:340px;width:90%;font-family:sans-serif;">
                    <h3 style="margin:0 0 12px;">Настройка уведомлений</h3>
                    <label style="display:block;margin:6px 0;"><input type="checkbox" id="in_en" ${prefs.enabled ? 'checked' : ''}> Включить уведомления</label>
                    <label style="display:block;margin:6px 0;"><input type="checkbox" id="in_new" ${prefs.newTickets ? 'checked' : ''}> Новые заявки</label>
                    <label style="display:block;margin:6px 0;"><input type="checkbox" id="in_st" ${prefs.statusChange ? 'checked' : ''}> Изменение статуса</label>
                    <label style="display:block;margin:6px 0;"><input type="checkbox" id="in_urg" ${prefs.urgentOnly ? 'checked' : ''}> Только срочные</label>
                    <div style="margin-top:14px;display:flex;gap:8px;justify-content:flex-end;">
                        <button id="in_cancel" type="button">Отмена</button>
                        <button id="in_save" type="button" style="background:#1976d2;color:#fff;border:none;padding:6px 14px;border-radius:6px;">Сохранить</button>
                    </div>
                </div>
            `;
            document.body.appendChild(modal);
            modal.querySelector('#in_cancel').onclick = () => modal.remove();
            modal.querySelector('#in_save').onclick = () => {
                this.saveWebPrefs({
                    enabled: modal.querySelector('#in_en').checked,
                    newTickets: modal.querySelector('#in_new').checked,
                    statusChange: modal.querySelector('#in_st').checked,
                    urgentOnly: modal.querySelector('#in_urg').checked,
                    mode: prefs.mode || 'sound_vibe'
                });
                modal.remove();
            };
        }
    };

    window.IngriaNotify = IngriaNotify;
})();
