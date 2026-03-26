const { createApp } = Vue

createApp({
    data() {
        return {
            loading: true,
            isLoggedIn: false,
            user: { name: '', isAdmin: false },
            apps: [],
            // Die Zonen für das 3-Spalten-Layout
            zones: {
                header: 'Willkommen im Familienportal',
                main: '<h1>Lade...</h1>',
                sidebarLeft: '',
                sidebarRight: '<h4>Statistiken</h4><p>Hier stehen bald Infos.</p>',
                footer: '© 2025 Familienportal - Ronald Wernecke'
            }
        }
    },
    methods: {
        async initHades() {
            try {
                const res = await fetch('/api/hades-init');
                if (res.ok) {
                    // FALL: EINGELOGGT
                    const data = await res.json();
                    this.user = { name: data.username, isAdmin: data.isSiteadmin };
                    this.apps = data.apps;
                    this.isLoggedIn = true;
                    this.zones.main = '<h1>Willkommen zurück, ' + this.user.name + '</h1><p>Wähle eine App links.</p>';
                } else {
                    // FALL: GAST (Public Mode)
                    this.isLoggedIn = false;
                    this.loadPublicContent();
                }
            } catch (e) {
                this.zones.main = '<h1>System offline</h1><p>Zerberus schläft gerade.</p>';
            } finally {
                this.loading = false;
            }
        },
        loadPublicContent() {
            this.zones.header = 'Willkommen im Familienportal';
            this.zones.main = `
                <div class="article-card">
                    <h3>Willkommen</h3>
                    <p>Der sichere Ort für deine Erinnerungen. Bitte melde dich an, um deine privaten Inhalte zu sehen.</p>
                </div>
            `;
            // Hier das öffentliche Menü definieren
            this.apps = [
                { name: '🏠 Startseite', alias: 'home' },
                { name: '📝 Mitglied werden', alias: 'register' },
                { name: '🔑 Anmelden', alias: 'login_trigger' }
            ];
        },
        async handleMenuClick(app) {
            if (app.alias === 'login_trigger') {
                window.location.href = '/login'; // Zum Login-Fenster springen
                return;
            }
            if (!this.isLoggedIn && app.alias === 'register') {
                this.zones.main = '<h1>Registrierung</h1><p>Hier kommt das Antragsformular hin.</p>';
                return;
            }
            // Normaler App-Aufruf via Proxy
            const res = await fetch('/proxy/' + app.alias);
            const data = await res.json();
            this.zones.main = data.main || this.zones.main;
        }
    },
    async mounted() {
        await this.initHades();
    },
    template: `
        <div class="hades-grid">
            <header class="zone-header">
                <div v-html="zones.header"></div>
                <div v-if="isLoggedIn">👤 {{user.name}}</div>
            </header>

            <aside class="zone-side">
                <div style="font-size:0.7em; color:#999; margin-bottom:15px;">MENÜ</div>
                <div v-for="app in apps" :key="app.alias" class="app-card" @click="handleMenuClick(app)">
                    {{ app.name }}
                </div>
                <div v-if="isLoggedIn && user.isAdmin" style="margin-top:20px;">
                    <button class="btn-primary" style="background:#333">⚙️ Admin</button>
                </div>
            </aside>

            <main class="zone-main">
                <div v-html="zones.main"></div>
            </main>

            <aside class="zone-stats">
                <div v-html="zones.sidebarRight"></div>
            </aside>

            <footer class="zone-footer">
                <div v-html="zones.footer"></div>
            </footer>
        </div>
    `
}).mount('#hades-app')