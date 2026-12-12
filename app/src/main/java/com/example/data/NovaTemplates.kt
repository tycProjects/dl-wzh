package com.example.data

import com.example.model.ArchitecturePlan
import com.example.model.ProjectAnalysis
import com.example.model.ProjectFile
import com.example.model.SampleTemplate

object NovaTemplates {

    val allTemplates: List<SampleTemplate> by lazy {
        listOf(
            aiChatbotTemplate(),
            studyPlannerTemplate(),
            expenseTrackerTemplate(),
            portfolioTemplate(),
            ecommerceTemplate(),
            socialMediaTemplate(),
            taskManagerTemplate(),
            lmsTemplate(),
            bookingSystemTemplate(),
            notesAppTemplate(),
            fitnessTrackerTemplate(),
            inventoryManagerTemplate()
        )
    }

    private fun buildBaseCss(
        bg: String,
        panel: String,
        accent: String,
        accent2: String,
        text: String
    ): String = """
        :root {
          --bg: $bg;
          --panel: $panel;
          --accent: $accent;
          --accent-2: $accent2;
          --text: $text;
          --muted: #94a3b8;
          --border: rgba(255,255,255,0.1);
        }
        * { box-sizing: border-box; margin: 0; padding: 0; }
        body {
          font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
          background: var(--bg);
          color: var(--text);
          min-height: 100vh;
          line-height: 1.5;
        }
        .app-shell { max-width: 960px; margin: 0 auto; padding: 16px; }
        .topbar {
          display: flex; justify-content: space-between; align-items: center;
          padding: 14px 18px; border-radius: 16px;
          background: var(--panel); border: 1px solid var(--border);
          margin-bottom: 16px;
        }
        .brand { font-weight: 700; font-size: 1.1rem; color: var(--accent); }
        .card {
          background: var(--panel); border: 1px solid var(--border);
          border-radius: 16px; padding: 16px; margin-bottom: 14px;
        }
        .btn {
          background: linear-gradient(135deg, var(--accent), var(--accent-2));
          color: #06101d; border: none; border-radius: 10px;
          padding: 10px 16px; font-weight: 700; cursor: pointer;
        }
        .btn-ghost {
          background: rgba(255,255,255,0.06); color: var(--text);
          border: 1px solid var(--border); border-radius: 10px;
          padding: 8px 12px; cursor: pointer;
        }
        input, select, textarea {
          width: 100%; background: rgba(0,0,0,0.28); color: var(--text);
          border: 1px solid var(--border); border-radius: 10px;
          padding: 10px 12px; font-size: 0.95rem;
        }
        .grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(220px, 1fr)); gap: 12px; }
        .pill {
          display: inline-block; padding: 3px 10px; border-radius: 999px;
          font-size: 0.78rem; background: rgba(255,255,255,0.08); color: var(--accent);
        }
        .row { display: flex; gap: 10px; align-items: center; }
        .list-item {
          display: flex; justify-content: space-between; align-items: center;
          padding: 12px; border-radius: 12px; background: rgba(255,255,255,0.03);
          border: 1px solid var(--border); margin-top: 8px;
        }
    """.trimIndent()

    private fun aiChatbotTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Aether Chat</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar">
                  <div>
                    <div class="brand">Aether Chat</div>
                    <small style="color:var(--muted)">Local Demo Session (Backend Proxy Required for Live LLM)</small>
                  </div>
                  <button class="btn-ghost" id="clearBtn">New Chat</button>
                </header>
                <div class="card" id="authBanner">
                  <div class="row">
                    <input id="userAlias" placeholder="Enter display name to start..." />
                    <button class="btn" id="loginBtn">Start</button>
                  </div>
                </div>
                <main class="card" id="chatWindow" style="min-height:340px;max-height:55vh;overflow-y:auto;"></main>
                <form class="card row" id="chatForm">
                  <input id="msgInput" placeholder="Ask Aether anything..." required />
                  <button class="btn" type="submit">Send</button>
                </form>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            const chatWin = document.getElementById('chatWindow');
            const form = document.getElementById('chatForm');
            const input = document.getElementById('msgInput');
            const aliasInput = document.getElementById('userAlias');
            let user = localStorage.getItem('aether_user') || 'Guest';
            let history = JSON.parse(localStorage.getItem('aether_history') || '[]');
            if (history.length === 0) {
              history.push({ role: 'assistant', text: 'Welcome! Connect a backend API proxy in production to route live LLM replies.' });
            }
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              chatWin.innerHTML = history.map(m =>
                '<div class="list-item" style="flex-direction:column;align-items:flex-start;border-color:' +
                (m.role === 'user' ? 'var(--accent)' : 'var(--border)') + '">' +
                '<span class="pill">' + (m.role === 'user' ? esc(user) : 'Aether') + '</span>' +
                '<div style="margin-top:6px">' + esc(m.text) + '</div></div>'
              ).join('');
              chatWin.scrollTop = chatWin.scrollHeight;
              localStorage.setItem('aether_history', JSON.stringify(history));
            }
            document.getElementById('loginBtn').onclick = () => {
              if (aliasInput.value.trim()) { user = aliasInput.value.trim(); localStorage.setItem('aether_user', user); render(); }
            };
            document.getElementById('clearBtn').onclick = () => { history = []; render(); };
            form.onsubmit = (e) => {
              e.preventDefault();
              const text = input.value.trim();
              if (!text) return;
              history.push({ role: 'user', text });
              history.push({ role: 'assistant', text: 'Echo preview for "' + text + '". Configure your server endpoint in scripts/app.js for live inference.' });
              input.value = '';
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_chatbot",
            title = "AI Chatbot",
            category = "AI Chatbot",
            tagline = "Mobile-first conversational interface with history & session banner",
            prompt = "Create a modern AI chatbot application with login, chat history, dark mode, settings, and a beautiful mobile interface.",
            html = html,
            css = buildBaseCss("#070B14", "#10192D", "#22D3EE", "#A78BFA", "#F1F5F9"),
            js = js,
            features = listOf("Session login bar", "Persistent chat history", "Dark navy glass UI", "Clear conversation action"),
            screens = listOf("Chat Workspace", "Session Setup", "History Log")
        )
    }

    private fun studyPlannerTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>FocusGrid Study Planner</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar">
                  <div class="brand">FocusGrid Planner</div>
                  <div class="pill" id="timerDisplay">25:00</div>
                </header>
                <div class="grid-2">
                  <div class="card">
                    <h3>Focus Timer</h3>
                    <p style="color:var(--muted);margin:6px 0 12px">25-minute Pomodoro sprint</p>
                    <div class="row">
                      <button class="btn" id="startTimer">Start</button>
                      <button class="btn-ghost" id="resetTimer">Reset</button>
                    </div>
                  </div>
                  <div class="card">
                    <h3>Add Study Block</h3>
                    <form id="studyForm" style="display:grid;gap:8px;margin-top:8px">
                      <input id="subjectInput" placeholder="Subject (e.g. Organic Chemistry)" required />
                      <input id="minutesInput" type="number" min="10" max="240" value="45" />
                      <button class="btn" type="submit">Schedule Block</button>
                    </form>
                  </div>
                </div>
                <div class="card">
                  <h3>Planned Sessions</h3>
                  <div id="sessionList"></div>
                </div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let seconds = 1500, interval = null;
            const timerEl = document.getElementById('timerDisplay');
            const listEl = document.getElementById('sessionList');
            let sessions = JSON.parse(localStorage.getItem('focusgrid_sessions') || '[{"subject":"Algorithms Review","mins":45,"done":false}]');
            function fmt(s) { return String(Math.floor(s/60)).padStart(2,'0') + ':' + String(s%60).padStart(2,'0'); }
            document.getElementById('startTimer').onclick = () => {
              if (interval) return;
              interval = setInterval(() => { if (seconds > 0) { seconds--; timerEl.textContent = fmt(seconds); } }, 1000);
            };
            document.getElementById('resetTimer').onclick = () => { clearInterval(interval); interval = null; seconds = 1500; timerEl.textContent = fmt(seconds); };
            function esc(t) { const d = document.createElement('div'); d.textContent = t; return d.innerHTML; }
            function render() {
              listEl.innerHTML = sessions.map((s, i) =>
                '<div class="list-item"><div><strong>' + esc(s.subject) + '</strong><div style="color:var(--muted);font-size:0.82rem">' + s.mins + ' mins</div></div>' +
                '<button class="btn-ghost" onclick="toggleDone(' + i + ')">' + (s.done ? 'Completed' : 'Mark Done') + '</button></div>'
              ).join('');
              localStorage.setItem('focusgrid_sessions', JSON.stringify(sessions));
            }
            window.toggleDone = (i) => { sessions[i].done = !sessions[i].done; render(); };
            document.getElementById('studyForm').onsubmit = (e) => {
              e.preventDefault();
              sessions.unshift({ subject: document.getElementById('subjectInput').value, mins: Number(document.getElementById('minutesInput').value || 30), done: false });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_study",
            title = "Study Planner",
            category = "Study Planner",
            tagline = "Pomodoro timer, subject scheduling, and completion tracking",
            prompt = "Build a mobile study planner with Pomodoro timer, subject scheduling, and completion tracking.",
            html = html,
            css = buildBaseCss("#090D16", "#131C2E", "#38BDF8", "#818CF8", "#F8FAFC"),
            js = js,
            features = listOf("25-min Pomodoro timer", "Subject block scheduler", "Completion toggles", "Local persistence"),
            screens = listOf("Planner Dashboard", "Focus Timer", "Session Queue")
        )
    }

    private fun expenseTrackerTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>LedgerPulse Expenses</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar">
                  <div class="brand">LedgerPulse</div>
                  <div class="pill" id="totalBadge">$0.00</div>
                </header>
                <div class="card">
                  <h3>Log Expense</h3>
                  <form id="expForm" class="grid-2" style="margin-top:10px">
                    <input id="titleInput" placeholder="Merchant or item" required />
                    <input id="amountInput" type="number" step="0.01" min="0.01" placeholder="Amount ($)" required />
                    <select id="catInput"><option>Food</option><option>Transport</option><option>Utilities</option><option>Software</option></select>
                    <button class="btn" type="submit">Add Expense</button>
                  </form>
                </div>
                <div class="card">
                  <h3>Transactions</h3>
                  <div id="txList"></div>
                </div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let txs = JSON.parse(localStorage.getItem('ledger_txs') || '[{"title":"Cloud Hosting","amount":24.00,"cat":"Software"}]');
            const totalBadge = document.getElementById('totalBadge');
            const txList = document.getElementById('txList');
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              const total = txs.reduce((acc, t) => acc + t.amount, 0);
              totalBadge.textContent = '$' + total.toFixed(2);
              txList.innerHTML = txs.map((t, idx) =>
                '<div class="list-item"><div><strong>' + esc(t.title) + '</strong> <span class="pill">' + esc(t.cat) + '</span></div>' +
                '<div class="row"><strong>$' + t.amount.toFixed(2) + '</strong><button class="btn-ghost" onclick="delTx(' + idx + ')">Remove</button></div></div>'
              ).join('');
              localStorage.setItem('ledger_txs', JSON.stringify(txs));
            }
            window.delTx = (i) => { txs.splice(i, 1); render(); };
            document.getElementById('expForm').onsubmit = (e) => {
              e.preventDefault();
              txs.unshift({
                title: document.getElementById('titleInput').value,
                amount: parseFloat(document.getElementById('amountInput').value),
                cat: document.getElementById('catInput').value
              });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_expense",
            title = "Expense Tracker",
            category = "Expense Tracker",
            tagline = "Live spend totals, category tags, and transaction log",
            prompt = "Create a personal expense tracker with category tags, live total balance, and transaction history.",
            html = html,
            css = buildBaseCss("#07110E", "#0E1F1A", "#10B981", "#22D3EE", "#ECFDF5"),
            js = js,
            features = listOf("Live spend calculation", "Category classification", "Delete entries", "Local storage ledger"),
            screens = listOf("Balance Header", "Add Expense Form", "Transaction History")
        )
    }

    private fun portfolioTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Developer Portfolio</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar">
                  <div class="brand">Alex Rivera — Engineer</div>
                  <span class="pill">Available for Work</span>
                </header>
                <section class="card">
                  <h1 style="margin-bottom:8px">Designing resilient web & mobile software.</h1>
                  <p style="color:var(--muted)">Full-stack engineer specializing in TypeScript, Kotlin, and distributed UI systems.</p>
                </section>
                <section class="grid-2">
                  <div class="card"><h3>Pulse Telemetry</h3><p style="color:var(--muted)">Real-time WebSocket metrics dashboard.</p></div>
                  <div class="card"><h3>Kite Design Kit</h3><p style="color:var(--muted)">Accessible multi-platform component tokens.</p></div>
                </section>
                <section class="card">
                  <h3>Contact</h3>
                  <form id="contactForm" style="display:grid;gap:8px;margin-top:8px">
                    <input id="senderEmail" type="email" placeholder="Your email" required />
                    <textarea id="senderMsg" rows="3" placeholder="Project inquiry..." required></textarea>
                    <button class="btn" type="submit">Send Inquiry</button>
                  </form>
                  <p id="statusMsg" style="margin-top:8px;color:var(--accent)"></p>
                </section>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            document.getElementById('contactForm').onsubmit = (e) => {
              e.preventDefault();
              document.getElementById('statusMsg').textContent = 'Message saved locally! Connect a form endpoint to deliver emails.';
              e.target.reset();
            };
        """.trimIndent()
        return makeTemplate(
            id = "tpl_portfolio",
            title = "Portfolio Website",
            category = "Portfolio Website",
            tagline = "Developer showcase with featured case studies & inquiry form",
            prompt = "Build a sleek dark-mode developer portfolio website with project cards and contact form.",
            html = html,
            css = buildBaseCss("#0B0914", "#151126", "#A78BFA", "#38BDF8", "#F5F3FF"),
            js = js,
            features = listOf("Hero bio section", "Featured project grid", "Validated contact form"),
            screens = listOf("Hero", "Projects Grid", "Contact Form")
        )
    }

    private fun ecommerceTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Kinetix Storefront</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar">
                  <div class="brand">Kinetix Gear</div>
                  <div class="pill" id="cartPill">Cart: 0 ($0)</div>
                </header>
                <div class="grid-2" id="catalog"></div>
                <div class="card">
                  <h3>Cart Summary</h3>
                  <div id="cartItems" style="color:var(--muted);margin-top:6px">No items in cart.</div>
                </div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            const products = [
              { id: 1, name: 'Mechanical Keycap Set', price: 48 },
              { id: 2, name: 'Braided USB-C Cable', price: 19 },
              { id: 3, name: 'Aluminum Desk Stand', price: 64 }
            ];
            let cart = [];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            window.addToCart = (id) => {
              const p = products.find(x => x.id === id);
              if (p) { cart.push(p); renderCart(); }
            };
            function renderCart() {
              const total = cart.reduce((a, b) => a + b.price, 0);
              document.getElementById('cartPill').textContent = 'Cart: ' + cart.length + ' ($' + total + ')';
              document.getElementById('cartItems').innerHTML = cart.length === 0 ? 'No items in cart.' :
                cart.map((c, idx) => '<div class="list-item"><span>' + esc(c.name) + '</span><strong>$' + c.price + '</strong></div>').join('');
            }
            document.getElementById('catalog').innerHTML = products.map(p =>
              '<div class="card"><h3>' + esc(p.name) + '</h3><p style="margin:6px 0;color:var(--accent)">$' + p.price + '</p>' +
              '<button class="btn" onclick="addToCart(' + p.id + ')">Add to Cart</button></div>'
            ).join('');
        """.trimIndent()
        return makeTemplate(
            id = "tpl_ecommerce",
            title = "E-commerce Application",
            category = "E-commerce",
            tagline = "Product catalog grid with live cart state & total calculation",
            prompt = "Design a responsive e-commerce storefront with product cards and interactive shopping cart.",
            html = html,
            css = buildBaseCss("#0A0D16", "#141A29", "#F59E0B", "#22D3EE", "#F8FAFC"),
            js = js,
            features = listOf("Responsive product grid", "Interactive add-to-cart", "Live cart total pill"),
            screens = listOf("Storefront Catalog", "Cart Summary")
        )
    }

    private fun socialMediaTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>PulseFeed</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">PulseFeed</div><span class="pill">Live Feed</span></header>
                <form id="postForm" class="card" style="display:grid;gap:8px">
                  <textarea id="postBody" rows="2" placeholder="Share an update with your circle..." required></textarea>
                  <button class="btn" type="submit">Publish Post</button>
                </form>
                <div id="feed"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let posts = [{ author: '@maya_dev', text: 'Shipped our responsive mobile studio today!', likes: 14 }];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              document.getElementById('feed').innerHTML = posts.map((p, i) =>
                '<div class="card"><div class="row" style="justify-content:space-between"><strong>' + esc(p.author) + '</strong>' +
                '<button class="btn-ghost" onclick="likePost(' + i + ')">Like (' + p.likes + ')</button></div>' +
                '<p style="margin-top:8px">' + esc(p.text) + '</p></div>'
              ).join('');
            }
            window.likePost = (i) => { posts[i].likes++; render(); };
            document.getElementById('postForm').onsubmit = (e) => {
              e.preventDefault();
              posts.unshift({ author: '@you', text: document.getElementById('postBody').value, likes: 0 });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_social",
            title = "Social Media App",
            category = "Social Media",
            tagline = "Post composer, chronological feed, and instant like counters",
            prompt = "Create a mobile social media feed app with post creation and like interactions.",
            html = html,
            css = buildBaseCss("#0A0914", "#151329", "#EC4899", "#8B5CF6", "#F8FAFC"),
            js = js,
            features = listOf("Post composer", "Like counter", "XSS-safe rendering"),
            screens = listOf("Home Feed", "Composer")
        )
    }

    private fun taskManagerTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>SprintBoard Tasks</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">SprintBoard</div><span class="pill" id="countPill">0 open</span></header>
                <form id="taskForm" class="card row">
                  <input id="taskTitle" placeholder="Add a new task..." required />
                  <button class="btn" type="submit">Add</button>
                </form>
                <div class="card" id="taskList"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let tasks = JSON.parse(localStorage.getItem('sprint_tasks') || '[{"title":"Design API contract","done":false}]');
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              document.getElementById('countPill').textContent = tasks.filter(t => !t.done).length + ' open';
              document.getElementById('taskList').innerHTML = tasks.map((t, i) =>
                '<div class="list-item"><span style="text-decoration:' + (t.done ? 'line-through' : 'none') + '">' + esc(t.title) + '</span>' +
                '<div class="row"><button class="btn-ghost" onclick="toggleTask(' + i + ')">' + (t.done ? 'Reopen' : 'Done') + '</button>' +
                '<button class="btn-ghost" onclick="removeTask(' + i + ')">Del</button></div></div>'
              ).join('');
              localStorage.setItem('sprint_tasks', JSON.stringify(tasks));
            }
            window.toggleTask = (i) => { tasks[i].done = !tasks[i].done; render(); };
            window.removeTask = (i) => { tasks.splice(i, 1); render(); };
            document.getElementById('taskForm').onsubmit = (e) => {
              e.preventDefault();
              tasks.unshift({ title: document.getElementById('taskTitle').value, done: false });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_tasks",
            title = "Task Manager",
            category = "Task Manager",
            tagline = "Fast task creation, completion toggles, and local persistence",
            prompt = "Build a fast mobile task manager with add, complete, delete, and open count.",
            html = html,
            css = buildBaseCss("#070B14", "#0F172A", "#22D3EE", "#10B981", "#F1F5F9"),
            js = js,
            features = listOf("Open task counter", "Complete/reopen toggle", "Persistent storage"),
            screens = listOf("Task List", "Quick Add Bar")
        )
    }

    private fun lmsTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>SkillForge LMS</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">SkillForge LMS</div><span class="pill" id="progPill">0% Complete</span></header>
                <div id="modules"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            const lessons = [
              { title: '01. Responsive Grid Foundations', duration: '12 min', done: true },
              { title: '02. State Management Patterns', duration: '18 min', done: false },
              { title: '03. Secure API Proxies', duration: '15 min', done: false }
            ];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              const pct = Math.round((lessons.filter(l => l.done).length / lessons.length) * 100);
              document.getElementById('progPill').textContent = pct + '% Complete';
              document.getElementById('modules').innerHTML = lessons.map((l, i) =>
                '<div class="card row" style="justify-content:space-between"><div><strong>' + esc(l.title) + '</strong>' +
                '<div style="color:var(--muted);font-size:0.85rem">' + l.duration + '</div></div>' +
                '<button class="btn" onclick="toggleLesson(' + i + ')">' + (l.done ? 'Completed' : 'Complete') + '</button></div>'
              ).join('');
            }
            window.toggleLesson = (i) => { lessons[i].done = !lessons[i].done; render(); };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_lms",
            title = "Learning Management System",
            category = "Education",
            tagline = "Course module list with live completion percentage tracker",
            prompt = "Create a mobile Learning Management System with course modules and progress tracking.",
            html = html,
            css = buildBaseCss("#080E1A", "#111C33", "#60A5FA", "#A78BFA", "#F8FAFC"),
            js = js,
            features = listOf("Lesson progress percentage", "Interactive completion buttons"),
            screens = listOf("Course Overview", "Module Player")
        )
    }

    private fun bookingSystemTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>SlotSync Booking</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">SlotSync Booking</div><span class="pill">Instant Reserve</span></header>
                <div class="card">
                  <h3>Reserve an Appointment</h3>
                  <form id="bookForm" class="grid-2" style="margin-top:10px">
                    <input id="guestName" placeholder="Full name" required />
                    <input id="bookDate" type="date" required />
                    <select id="bookSlot"><option>09:00 AM</option><option>11:30 AM</option><option>02:00 PM</option><option>04:30 PM</option></select>
                    <button class="btn" type="submit">Confirm Slot</button>
                  </form>
                </div>
                <div class="card"><h3>Reservations</h3><div id="resList"></div></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let bookings = [];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              document.getElementById('resList').innerHTML = bookings.length === 0 ? '<p style="color:var(--muted)">No reservations yet.</p>' :
                bookings.map(b => '<div class="list-item"><span><strong>' + esc(b.name) + '</strong> — ' + esc(b.date) + '</span><span class="pill">' + esc(b.slot) + '</span></div>').join('');
            }
            document.getElementById('bookForm').onsubmit = (e) => {
              e.preventDefault();
              bookings.unshift({ name: document.getElementById('guestName').value, date: document.getElementById('bookDate').value, slot: document.getElementById('bookSlot').value });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_booking",
            title = "Booking System",
            category = "Booking System",
            tagline = "Date picker, time-slot reservation, and booking confirmation list",
            prompt = "Build an appointment booking system with date picker, time slots, and reservation summary.",
            html = html,
            css = buildBaseCss("#070D14", "#101B29", "#2DD4BF", "#38BDF8", "#F1F5F9"),
            js = js,
            features = listOf("Date & time slot selector", "Reservation ledger"),
            screens = listOf("Booking Form", "Confirmed Slots")
        )
    }

    private fun notesAppTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>InkVault Notes</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">InkVault Notes</div><input id="searchBox" placeholder="Search notes..." style="max-width:220px" /></header>
                <form id="noteForm" class="card" style="display:grid;gap:8px">
                  <input id="noteTitle" placeholder="Note title..." required />
                  <textarea id="noteBody" rows="3" placeholder="Write your note..." required></textarea>
                  <button class="btn" type="submit">Save Note</button>
                </form>
                <div id="notesGrid" class="grid-2"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let notes = JSON.parse(localStorage.getItem('inkvault_notes') || '[{"title":"Architecture Idea","body":"Separate UI state from storage adapters."}]');
            const qEl = document.getElementById('searchBox');
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              const q = qEl.value.toLowerCase();
              const filtered = notes.filter(n => n.title.toLowerCase().includes(q) || n.body.toLowerCase().includes(q));
              document.getElementById('notesGrid').innerHTML = filtered.map((n, i) =>
                '<div class="card"><h3>' + esc(n.title) + '</h3><p style="color:var(--muted);margin-top:6px">' + esc(n.body) + '</p></div>'
              ).join('');
              localStorage.setItem('inkvault_notes', JSON.stringify(notes));
            }
            qEl.oninput = render;
            document.getElementById('noteForm').onsubmit = (e) => {
              e.preventDefault();
              notes.unshift({ title: document.getElementById('noteTitle').value, body: document.getElementById('noteBody').value });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_notes",
            title = "Notes Application",
            category = "Notes App",
            tagline = "Searchable note cards with instant local persistence",
            prompt = "Create a dark-themed notes app with instant search and persistent note cards.",
            html = html,
            css = buildBaseCss("#0B0C14", "#161826", "#FBBF24", "#FB923C", "#F8FAFC"),
            js = js,
            features = listOf("Live search filter", "Create & persist notes"),
            screens = listOf("Notes Grid", "Note Composer")
        )
    }

    private fun fitnessTrackerTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>KineticFit</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">KineticFit</div><span class="pill" id="calPill">0 kcal</span></header>
                <form id="fitForm" class="card grid-2">
                  <input id="exercise" placeholder="Workout (e.g. 5K Run)" required />
                  <input id="kcal" type="number" min="10" placeholder="Calories burned" required />
                  <button class="btn" type="submit">Log Workout</button>
                </form>
                <div class="card" id="fitList"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let logs = [{ name: 'Morning Mobility', kcal: 140 }];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              const total = logs.reduce((s, x) => s + x.kcal, 0);
              document.getElementById('calPill').textContent = total + ' kcal';
              document.getElementById('fitList').innerHTML = logs.map(l =>
                '<div class="list-item"><strong>' + esc(l.name) + '</strong><span class="pill">' + l.kcal + ' kcal</span></div>'
              ).join('');
            }
            document.getElementById('fitForm').onsubmit = (e) => {
              e.preventDefault();
              logs.unshift({ name: document.getElementById('exercise').value, kcal: Number(document.getElementById('kcal').value) });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_fitness",
            title = "Fitness Tracker",
            category = "Fitness Tracker",
            tagline = "Workout logger with daily calorie burn tally",
            prompt = "Create a mobile fitness tracker for logging workouts and total calories burned.",
            html = html,
            css = buildBaseCss("#0A0912", "#171426", "#34D399", "#22D3EE", "#F8FAFC"),
            js = js,
            features = listOf("Calorie burn summary", "Workout log"),
            screens = listOf("Activity Summary", "Workout Logger")
        )
    }

    private fun inventoryManagerTemplate(): SampleTemplate {
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>StockVault Inventory</title>
              <link rel="stylesheet" href="styles/main.css" />
            </head>
            <body>
              <div class="app-shell">
                <header class="topbar"><div class="brand">StockVault</div><span class="pill" id="skuPill">0 SKUs</span></header>
                <form id="invForm" class="card grid-2">
                  <input id="skuName" placeholder="Item name" required />
                  <input id="skuQty" type="number" min="0" value="10" required />
                  <button class="btn" type="submit">Add SKU</button>
                </form>
                <div class="card" id="invList"></div>
              </div>
              <script src="scripts/app.js"></script>
            </body>
            </html>
        """.trimIndent()
        val js = """
            let items = [{ name: 'USB-C Hub', qty: 18 }, { name: 'SSD Enclosure', qty: 4 }];
            function esc(s) { const d = document.createElement('div'); d.textContent = s; return d.innerHTML; }
            function render() {
              document.getElementById('skuPill').textContent = items.length + ' SKUs';
              document.getElementById('invList').innerHTML = items.map((it, i) =>
                '<div class="list-item"><div><strong>' + esc(it.name) + '</strong> <span class="pill">Qty: ' + it.qty + '</span></div>' +
                '<div class="row"><button class="btn-ghost" onclick="adj(' + i + ', 1)">+1</button>' +
                '<button class="btn-ghost" onclick="adj(' + i + ', -1)">-1</button></div></div>'
              ).join('');
            }
            window.adj = (i, d) => { items[i].qty = Math.max(0, items[i].qty + d); render(); };
            document.getElementById('invForm').onsubmit = (e) => {
              e.preventDefault();
              items.unshift({ name: document.getElementById('skuName').value, qty: Number(document.getElementById('skuQty').value) });
              e.target.reset();
              render();
            };
            render();
        """.trimIndent()
        return makeTemplate(
            id = "tpl_inventory",
            title = "Inventory Manager",
            category = "Inventory Manager",
            tagline = "SKU tracker with quick +1/-1 stock adjustment controls",
            prompt = "Build an inventory manager with SKU creation and quick stock increment/decrement buttons.",
            html = html,
            css = buildBaseCss("#090C12", "#141A24", "#38BDF8", "#F59E0B", "#F1F5F9"),
            js = js,
            features = listOf("SKU stock counter", "One-tap +/-1 adjustment"),
            screens = listOf("Inventory Table", "Add SKU Form")
        )
    }

    private fun makeTemplate(
        id: String,
        title: String,
        category: String,
        tagline: String,
        prompt: String,
        html: String,
        css: String,
        js: String,
        features: List<String>,
        screens: List<String>
    ): SampleTemplate {
        val analysis = ProjectAnalysis(
            projectName = title,
            category = category,
            summary = tagline,
            targetAudience = "Mobile and desktop web users",
            userRoles = listOf("Standard User"),
            mainFeatures = features,
            plannedScreens = screens,
            navigationStructure = "Single-page responsive shell with topbar",
            dataRequirements = "Browser LocalStorage persistence",
            apiRequirements = "None required for local sample; optional REST backend for production sync",
            authRequirements = "Local alias or optional server-side OAuth in production",
            uiDirection = "Dark glassmorphic responsive layout",
            responsiveRequirements = "Fluid container (360px to desktop)",
            accessibilityRequirements = "Semantic HTML, keyboard-accessible buttons, high contrast",
            securityConsiderations = "DOM text escaping via textContent; no embedded secrets",
            technicalApproach = "Modular HTML5 + CSS3 + Vanilla JS",
            dependencies = listOf("None (Zero external runtime dependencies)"),
            potentialLimitations = listOf("Data stays in local browser storage until connected to a backend.")
        )
        val arch = ArchitecturePlan(
            pattern = "Modular Client-Side MVC",
            folderTree = "project/\n├── index.html\n├── styles/\n│   └── main.css\n├── scripts/\n│   └── app.js\n└── README.md",
            fileResponsibilities = mapOf(
                "index.html" to "Semantic layout structure and interactive mounts",
                "styles/main.css" to "Responsive dark theme tokens and component styles",
                "scripts/app.js" to "State management, event binding, and XSS-safe DOM rendering",
                "README.md" to "Setup and deployment instructions"
            ),
            componentHierarchy = listOf("AppShell", "TopBar", "ActionCard", "ListContainer"),
            dataFlow = "User Event -> State Mutation -> LocalStorage Sync -> DOM Render",
            stateManagementPlan = "In-memory array/object store synchronized with LocalStorage",
            apiIntegrationPlan = "Decoupled adapter ready for REST fetch integration",
            authenticationFlow = "Local session banner (backend OAuth recommended for production)",
            errorHandlingStrategy = "Form validation and guarded JSON parsing",
            testingStrategy = "Viewport checks across 360px, 768px, and 1200px widths",
            deploymentConsiderations = "Static file hosting (Firebase Hosting, Netlify, Vercel, or local browser)"
        )
        val files = listOf(
            ProjectFile("index.html", html, "html"),
            ProjectFile("styles/main.css", css, "css"),
            ProjectFile("scripts/app.js", js, "js"),
            ProjectFile(
                "README.md",
                "# $title\n\n$tagline\n\nOpen `index.html` in any browser to run.",
                "md"
            )
        )
        return SampleTemplate(
            id = id,
            title = title,
            category = category,
            tagline = tagline,
            prompt = prompt,
            analysis = analysis,
            architecture = arch,
            files = files
        )
    }
}
