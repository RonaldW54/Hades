package com.dynamicgateway.views

import kotlinx.html.*

data class ThemeConfig(
    val primaryColor: String = "#2a5298",
    val bgColor: String = "#f4f7f6"
)

fun HTML.hadesShell(pageTitle: String, theme: ThemeConfig = ThemeConfig()) {
    head {
        title(pageTitle)
        meta { charset = "UTF-8" }
        meta { name = "viewport"; content = "width=device-width, initial-scale=1.0" }
        script { src = "/static/js/vue.global.js" }
        style {
            unsafe {
                +"""
                :root { --primary: ${theme.primaryColor}; --bg: ${theme.bgColor}; }
                body { margin: 0; padding: 0; background: var(--bg) !important; display: block !important; height: 100vh; width: 100vw; overflow: hidden; font-family: 'Segoe UI', sans-serif; }
                .hades-grid { display: grid; grid-template-areas: "nav nav" "side main"; grid-template-columns: 260px 1fr; grid-template-rows: 60px 1fr; height: 100vh; }
                .zone-nav { grid-area: nav; background: var(--primary); color: white; display: flex; align-items: center; justify-content: space-between; padding: 0 20px; z-index: 100; box-shadow: 0 2px 10px rgba(0,0,0,0.2); }
                .zone-side { grid-area: side; background: white; border-right: 1px solid #ddd; padding: 20px; overflow-y: auto; }
                .zone-main { grid-area: main; padding: 30px; overflow-y: auto; background: var(--bg); }
                .app-card { background: white; border: 1px solid #eee; padding: 15px; border-radius: 8px; margin-bottom: 12px; cursor: pointer; border-left: 4px solid var(--primary); }
                .app-card:hover { transform: translateX(5px); box-shadow: 0 2px 5px rgba(0,0,0,0.1); }
                table { width: 100%; border-collapse: collapse; margin-top: 10px; background: white; }
                th, td { padding: 10px; border-bottom: 1px solid #eee; text-align: left; }
                th { background: #f8f9fa; }
                """.trimIndent()
            }
        }
    }
    body {
        div { id = "hades-app" }
        script {
            unsafe {
                +"""
                const { createApp } = Vue
                createApp({
                    data() {
                        return {
                            loading: true,
                            user: { name: '', isAdmin: false },
                            stats: {},
                            apps: [],
                            currentView: 'home',
                            adminTab: 'users',
                            adminData: []
                        }
                    },
                    async mounted() {
                        try {
                            const res = await fetch('/api/hades-init');
                            if (res.ok) {
                                const data = await res.json();
                                this.user = { name: data.username, isAdmin: data.isSiteadmin };
                                this.stats = data.globalStats;
                                this.apps = data.apps;
                                this.loading = false;
                            } else { window.location.href = '/login'; }
                        } catch (e) { console.error("Hades Init Error", e); }
                    },
                    methods: {
                        async openApp(app) {
                            this.currentView = 'app';
                            // Wir warten kurz, bis Vue das div#app-content gerendert hat
                            this.${'$'}nextTick(async () => {
                                const viewport = document.getElementById('app-content');
                                if(viewport) {
                                    viewport.innerHTML = '<i>Lade ' + app.name + '...</i>';
                                    const res = await fetch('/proxy/' + app.alias);
                                    viewport.innerHTML = await res.text();
                                }
                            });
                        },
                        async openAdmin() {
                            this.currentView = 'admin';
                            await this.loadAdminUsers();
                        },
                        async loadAdminUsers() {
                            this.adminTab = 'users';
                            const res = await fetch('/api/admin/users');
                            this.adminData = await res.json();
                        },
                        async loadAdminAudit() {
                            this.adminTab = 'audit';
                            const res = await fetch('/api/admin/audit');
                            this.adminData = await res.json();
                        },
                        async confirmUser(id) {
                            if(confirm('Benutzer wirklich freischalten?')) {
                                const res = await fetch('/api/admin/users/' + id + '/confirm', { method: 'POST' });
                                if(res.ok) await this.loadAdminUsers();
                            }
                        }
                    },
                    template: `
                        <div v-if="loading" style="display:flex; height:100vh; align-items:center; justify-content:center;">
                            <h2>Lade Hades...</h2>
                        </div>
                        <div v-else class="hades-grid">
                            <nav class="zone-nav">
                                <div><strong>🏛️ HADES</strong></div>
                                <div>👤 {{user.name}} <a href="/logout" style="color:white; margin-left:15px; text-decoration:none;">🚪</a></div>
                            </nav>

                            <aside class="zone-side">
                                <div style="font-size:0.7em; color:#999; text-transform:uppercase; margin-bottom:15px;">Anwendungen</div>
                                <div v-for="app in apps" :key="app.alias" class="app-card" @click="openApp(app)">
                                    <div style="font-weight:bold">{{app.name}}</div>
                                    <div style="font-size:0.7em; color:#999">Rolle: {{app.role}}</div>
                                </div>
                                
                                <div v-if="user.isAdmin" style="margin-top:30px; border-top:1px solid #eee; padding-top:20px;">
                                    <button @click="openAdmin" style="width:100%; padding:10px; background:#333; color:white; border:none; border-radius:4px; cursor:pointer;">⚙️ Site Admin</button>
                                </div>
                            </aside>

                            <main class="zone-main">
                                <div v-if="currentView === 'home'">
                                    <h1>Willkommen, {{user.name}}</h1>
                                    <p>Bitte wähle eine App aus dem Menü links.</p>
                                </div>

                                <div v-if="currentView === 'admin'">
                                    <h2>System Administration</h2>
                                    <div style="margin-bottom:20px;">
                                        <button @click="loadAdminUsers" :style="adminTab === 'users' ? 'font-weight:bold' : ''">Benutzer</button>
                                        <button @click="loadAdminAudit" :style="adminTab === 'audit' ? 'font-weight:bold' : ''" style="margin-left:10px;">Protokoll</button>
                                    </div>

                                    <table v-if="adminTab === 'users'">
                                        <thead>
                                            <tr><th>Username</th><th>Status</th><th>Aktion</th></tr>
                                        </thead>
                                        <tbody>
                                            <tr v-for="u in adminData" :key="u.id">
                                                <td>{{u.username}}</td>
                                                <td>{{u.isConfirmed ? '✅ Aktiv' : '⏳ Wartet'}}</td>
                                                <td>
                                                    <button v-if="!u.isConfirmed" @click="confirmUser(u.id)">Freischalten</button>
                                                </td>
                                            </tr>
                                        </tbody>
                                    </table>

                                    <table v-if="adminTab === 'audit'" style="font-size:0.8em;">
                                        <thead>
                                            <tr><th>Zeit</th><th>User</th><th>Aktion</th><th>Details</th></tr>
                                        </thead>
                                        <tbody>
                                            <tr v-for="log in adminData">
                                                <td>{{log.time}}</td>
                                                <td>{{log.user}}</td>
                                                <td>{{log.action}}</td>
                                                <td>{{log.details}}</td>
                                            </tr>
                                        </tbody>
                                    </table>
                                </div>

                                <div v-if="currentView === 'app'" id="app-content"></div>
                            </main>
                        </div>
                    `
                }).mount('#hades-app')
                """.trimIndent()
            }
        }
    }
}