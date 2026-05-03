const { createApp } = Vue;

const app = createApp({
    data() {
        return {
            loading: true,
            isLoggedIn: false,
            user: { name: '', isAdmin: false },
            apps: [],
            zones: { header: 'Willkommen', main: '', sidebarLeft: '', sidebarRight: '', footer: '© 2026 Olympus' },
            widgets: [],
            toasts: [],
            modal: { show: false, title: '', content: '', type: 'alert', action: null },
            nextZIndex: 1000
        }
    },
    methods: {
        async init() {
            console.log("? HADES: Initialisiere System...");
            this.loading = true;
            try {
                const res = await fetch('/api/hades-init', { method: 'POST' });
                if (res.ok) {
                    const data = await res.json();
                    this.user = { name: data.username, isAdmin: data.isSiteadmin };
                    this.apps = data.apps || [];
                    this.isLoggedIn = true;
                    console.log("? HADES: Login erkannt für " + this.user.name);
                    if (this.apps.some(a => a.alias === 'minos')) {
                        this.callApp('minos');
                    }
                } else {
                    console.log("? HADES: Kein aktiver Login. Lade Public-Bereich.");
                    this.loadPublic();
                }
            } catch (e) {
                this.loadPublic();
            } finally {
                this.loading = false;
            }
        },
        loadPublic() {
            this.isLoggedIn = false;
            this.zones.header = "Willkommen im Portal";
            this.apps = [
                { name: '🏠 Startseite', alias: 'public_home' },
                { name: '🔑 Anmelden', alias: 'ui_login' },
                { name: '📝 Mitglied werden', alias: 'ui_register' }
            ];
            this.zones.main = '<h1>Herzlich Willkommen</h1><p>Bitte melden Sie sich an, um das System zu nutzen.</p>';
            this.zones.sidebarLeft = '';
        },
        async logout() {
            await fetch('/logout', { method: 'POST' });
            window.location.reload();
        },
        async callApp(alias, params = { action: "init" }) {
            console.log("? HADES: Aufruf App '" + alias + "' mit Aktion: " + (params.action || 'init'));

            if (alias === 'public_home') { this.loadPublic(); return; }

            const url = (alias === 'ui_login' || alias === 'ui_register')
                ? '/' + alias.replace('_', '/')
                : '/proxy/' + alias;

            try {
                const res = await fetch(url, {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(params)
                });
                if (res.ok) {
                    const data = await res.json();
                    this.processResponse(data);
                } else {
                    this.notify("Dienst " + alias + " antwortet nicht (Status " + res.status + ")", "error");
                }
            } catch (e) {
                console.error("?? HADES: Netzwerkfehler beim App-Call", e);
                this.notify("Netzwerkfehler", "error");
            }
        },
        async submitForm(url, formId) {
            console.log("? HADES: Sende Formular '" + formId + "' an " + url);
            const form = document.getElementById(formId);
            if (!form) { console.error("?? Formular nicht gefunden!"); return; }

            const formData = new FormData(form);
            try {
                const res = await fetch(url, {
                    method: 'POST',
                    body: new URLSearchParams(formData)
                });
                const data = await res.json();
                this.processResponse(data);
            } catch (e) {
                this.notify("Senden fehlgeschlagen", "error");
            }
        },
        closeWindow() {
            this.widgets = [];
        },
        initEditor(targetId, currentContent, toolbarConfig) {
            console.log("? HADES: Initialisiere Editor für " + targetId);
            this.$nextTick(() => {
                const container = document.getElementById(targetId);
                if (!container) return;
                window.activeEditor = new Quill(container, {
                    theme: 'snow',
                    modules: { toolbar: toolbarConfig }
                });
                if (currentContent) window.activeEditor.root.innerHTML = currentContent;
            });
        },
        processResponse(data) {
            if (!data) return;
            console.log("? HADES: Verarbeite Server-Antwort...");

            const staticZones = ['header', 'main', 'sidebarLeft', 'sidebarRight', 'footer'];
            Object.keys(data).forEach(key => {
                if (staticZones.includes(key) && data[key] !== null) {
                    this.zones[key] = data[key];
                }
            });
            if (data.window) { this.spawnWidget(data.window); }
            if (data.notify) { this.notify(data.notify.msg, data.notify.type); }
            if (data.modal) { this.modal = { ...this.modal, ...data.modal, show: true }; }
            if (data.script) {
                this.$nextTick(() => {
                    try {
                        const run = new Function('Hades', data.script);
                        run(this);
                    } catch (e) { console.error("?? Script Error:", e); }
                });
            }
        },
        spawnWidget(win) {
            const title = win.title.replace(/_/g, ' ');
            const existing = this.widgets.find(w => w.title === title);
            if (existing) {
                existing.content = win.content;
                existing.z = this.nextZIndex++;
                return;
            }
            const x = Math.max(50, (window.innerWidth / 2) - (win.width / 2 || 300));
            this.widgets.push({
                id: Date.now(), title, content: win.content || '',
                x, y: 100, z: this.nextZIndex++, width: win.width || 400
            });
        },
        startDrag(widget, event) {
            widget.z = this.nextZIndex++;
            const startX = event.clientX - widget.x;
            const startY = event.clientY - widget.y;
            const doDrag = (e) => { widget.x = e.clientX - startX; widget.y = e.clientY - startY; };
            const stopDrag = () => {
                document.removeEventListener('mousemove', doDrag);
                document.removeEventListener('mouseup', stopDrag);
            };
            document.addEventListener('mousemove', doDrag);
            document.addEventListener('mouseup', stopDrag);
        },
        notify(msg, type = 'success') {
            const id = Date.now();
            this.toasts.push({ id, msg, type });
            setTimeout(() => this.toasts = this.toasts.filter(t => t.id !== id), 3000);
        }
    },
    mounted() {
        // REALITÄTS-CHECK: Wir binden die Instanz fest an window.Hades
        window.Hades = this;
        console.log("? HADES: Vue-Instanz an window.Hades gebunden.");
        this.init();
    },
    template: `
        <div class="hades-grid">
            <div class="hades-toast-container">
                <div v-for="t in toasts" :key="t.id" :class="['hades-toast', t.type]">{{ t.msg }}</div>
            </div>
            <header class="zone-header">
                <div><strong>🏛️ <span v-html="zones.header"></span></strong></div>
                <div v-if="isLoggedIn" @click="callApp('minos', {action:'view_self'})" style="cursor:pointer">👤 {{user.name}}</div>
            </header>
            <aside class="zone-side">
                <!-- Interne Vue-Events (@click) -->
                <div v-for="a in apps" :key="a.alias" class="app-card" @click="callApp(a.alias)">{{a.name}}</div>
                <!-- Injected HTML (v-html) nutzt window.Hades.callApp via onclick -->
                <div v-html="zones.sidebarLeft" style="margin-top:20px; border-top:1px solid #ddd; padding-top:10px;"></div>
                <div v-if="isLoggedIn" class="app-card logout-card" @click="logout" style="margin-top:auto">🚪 Abmelden</div>
            </aside>
            <main class="zone-main" v-html="zones.main"></main>
            <aside class="zone-stats" v-html="zones.sidebarRight"></aside>
            <footer class="zone-footer" v-html="zones.footer"></footer>
            <div v-for="w in widgets" :key="w.id" class="floating-window" 
                 :style="{top: w.y+'px', left: w.x+'px', zIndex: w.z, width: w.width+'px'}">
                <div class="window-header" @mousedown.self="startDrag(w, $event)">
                    <span>{{w.title}}</span>
                    <button @click="widgets = widgets.filter(x=>x.id!==w.id)">✖</button>
                </div>
                <div class="window-body" v-html="w.content"></div>
            </div>
        </div>
    `
});
app.mount('#hades-app');