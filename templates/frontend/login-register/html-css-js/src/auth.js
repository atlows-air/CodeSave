/* Native browser code; change the HTML data attributes to select demo or same-origin API mode. */
"use strict";

(() => {
  const byId = (id) => document.getElementById(id);
  const elements = {
    form: byId("auth-form"), username: byId("username"), password: byId("password"),
    confirm: byId("confirm-password"), feedback: byId("feedback"),
    loginTab: byId("login-tab"), registerTab: byId("register-tab"),
    submit: byId("submit-button"), logout: byId("logout-button"), fill: byId("demo-fill"),
  };
  const settings = document.documentElement.dataset;
  const demoMode = settings.authMode === "demo";
  const demoCredentials = { username: "demo_user", password: "demo-only-passphrase" };
  const accounts = new Map(); // Page memory only: never localStorage, sessionStorage, or cookies.
  const encoder = new TextEncoder();
  let activeTab = "login";
  let busy = false;
  let demoSession = null;
  let apiBase = "";

  function feedback(message = "", tone = "success") {
    elements.feedback.textContent = message;
    elements.feedback.dataset.tone = tone;
    elements.feedback.hidden = !message;
  }

  function clearError(input) {
    input.removeAttribute("aria-invalid");
    const message = byId(`${input.id}-error`);
    message.textContent = "";
    message.hidden = true;
  }

  function setError(input, message) {
    input.setAttribute("aria-invalid", "true");
    const label = byId(`${input.id}-error`);
    label.textContent = message;
    label.hidden = false;
  }

  function setBusy(value) {
    busy = value;
    elements.form.setAttribute("aria-busy", String(value));
    for (const button of [elements.submit, elements.logout, elements.fill, elements.loginTab, elements.registerTab]) {
      button.disabled = value;
    }
    byId("submit-label").textContent = value ? "正在处理…" : activeTab === "login" ? "登录账号" : "创建账号";
  }

  function selectTab(tab) {
    activeTab = tab;
    const registering = tab === "register";
    for (const [button, selected] of [[elements.loginTab, !registering], [elements.registerTab, registering]]) {
      button.setAttribute("aria-selected", String(selected));
      button.tabIndex = selected ? 0 : -1;
    }
    byId("form-panel").setAttribute("aria-labelledby", registering ? "register-tab" : "login-tab");
    byId("form-title").replaceChildren(document.createTextNode(registering ? "开始新的故事" : "欢迎回来"));
    const dot = document.createElement("span");
    dot.className = "heading-dot";
    dot.textContent = "。";
    byId("form-title").append(dot);
    byId("form-subtitle").textContent = registering ? "用一个账号，为你的下一步做好准备。" : "登录你的账号，继续上一次的灵感。";
    document.title = `${registering ? "创建账号" : "欢迎回来"} · CodeSave`;
    byId("confirm-field").hidden = !registering;
    elements.confirm.disabled = !registering;
    elements.confirm.required = registering;
    byId("username-hint").hidden = !registering;
    byId("password-hint").hidden = !registering;
    elements.password.autocomplete = registering ? "new-password" : "current-password";
    elements.password.placeholder = registering ? "创建一段至少 15 字符的密码" : "输入你的密码";
    elements.password.value = "";
    elements.confirm.value = "";
    elements.password.type = "password";
    byId("password-toggle").setAttribute("aria-pressed", "false");
    byId("password-toggle").setAttribute("aria-label", "显示密码");
    elements.fill.hidden = !demoMode || registering;
    for (const input of [elements.username, elements.password, elements.confirm]) clearError(input);
    feedback();
    byId("submit-label").textContent = registering ? "创建账号" : "登录账号";
  }

  function validate() {
    const username = elements.username.value.trim();
    const password = elements.password.value;
    const length = Array.from(password).length;
    const invalid = [];
    for (const input of [elements.username, elements.password, elements.confirm]) clearError(input);
    if (!/^[a-zA-Z0-9_]{3,24}$/.test(username)) {
      setError(elements.username, "用户名需为 3–24 位字母、数字或下划线。");
      invalid.push(elements.username);
    }
    const minimum = activeTab === "register" ? 15 : 1;
    if (length < minimum || length > 128) {
      setError(elements.password, `密码长度需为 ${minimum}–128 个字符。`);
      invalid.push(elements.password);
    }
    if (activeTab === "register" && password !== elements.confirm.value) {
      setError(elements.confirm, "两次输入的密码不一致。");
      invalid.push(elements.confirm);
    }
    if (invalid.length) {
      invalid[0].focus();
      return null;
    }
    return { username, password };
  }

  async function digest(password, salt) {
    const key = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
    const result = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations: 120000, hash: "SHA-256" }, key, 256);
    return new Uint8Array(result);
  }

  const demo = {
    async register({ username, password }) {
      const name = username.toLowerCase();
      if (accounts.has(name)) throw new Error("这个用户名已被使用，请换一个或直接登录。");
      const salt = crypto.getRandomValues(new Uint8Array(16));
      const hash = await digest(password, salt);
      accounts.set(name, { salt, hash });
      return { username: name };
    },
    async login({ username, password }) {
      const name = username.toLowerCase();
      const account = accounts.get(name);
      const candidate = await digest(password, account ? account.salt : new Uint8Array(16));
      const expected = account ? account.hash : new Uint8Array(32);
      let difference = 0;
      for (let index = 0; index < candidate.length; index += 1) difference |= candidate[index] ^ expected[index];
      if (!account || difference) throw new Error("用户名或密码不正确，请重试。");
      demoSession = { username: name, expiresAt: Date.now() + 8 * 60 * 60 * 1000 };
      return { username: name };
    },
    async logout() { demoSession = null; return { ok: true }; },
    async me() { return demoSession && demoSession.expiresAt > Date.now() ? { username: demoSession.username } : null; },
  };

  async function request(action, body) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), 10000);
    try {
      const response = await fetch(`${apiBase}/${action}`, {
        method: action === "me" ? "GET" : "POST",
        credentials: "same-origin",
        cache: "no-store",
        headers: body ? { "Content-Type": "application/json" } : {},
        body: body ? JSON.stringify(body) : undefined,
        signal: controller.signal,
      });
      if (action === "me" && response.status === 401) return null;
      const json = await response.json().catch(() => null);
      if (!response.ok) {
        const message = json && typeof json.error === "string" ? json.error.slice(0, 180) : `请求失败（${response.status}），请稍后重试。`;
        throw new Error(message);
      }
      if (!json || (action !== "logout" && typeof json.username !== "string") || (action === "logout" && json.ok !== true)) {
        throw new Error("接口返回格式不正确，请检查接口路径和响应约定。");
      }
      return json;
    } catch (error) {
      if (error.name === "AbortError") throw new Error("请求超时，请检查服务是否可用后重试。");
      if (error instanceof TypeError) throw new Error("无法连接登录服务，请检查服务和同源接口地址。");
      throw error;
    } finally {
      clearTimeout(timer);
    }
  }

  function call(action, credentials) {
    return demoMode ? demo[action](credentials) : request(action, credentials);
  }

  function showSession(user, focus = true) {
    byId("session-username").textContent = user.username;
    byId("auth-view").hidden = true;
    byId("session-view").hidden = false;
    elements.password.value = "";
    elements.confirm.value = "";
    document.title = "登录成功 · CodeSave";
    feedback();
    if (focus) byId("session-title").focus();
  }

  elements.loginTab.addEventListener("click", () => { if (!busy) selectTab("login"); });
  elements.registerTab.addEventListener("click", () => { if (!busy) selectTab("register"); });
  for (const button of [elements.loginTab, elements.registerTab]) {
    button.addEventListener("keydown", (event) => {
      if (busy || !["ArrowLeft", "ArrowRight", "Home", "End"].includes(event.key)) return;
      event.preventDefault();
      const tab = event.key === "Home" ? "login" : event.key === "End" ? "register" : activeTab === "login" ? "register" : "login";
      selectTab(tab);
      (tab === "login" ? elements.loginTab : elements.registerTab).focus();
    });
  }
  for (const input of [elements.username, elements.password, elements.confirm]) {
    input.addEventListener("input", () => clearError(input));
  }
  byId("password-toggle").addEventListener("click", () => {
    const visible = elements.password.type === "password";
    elements.password.type = visible ? "text" : "password";
    byId("password-toggle").setAttribute("aria-pressed", String(visible));
    byId("password-toggle").setAttribute("aria-label", visible ? "隐藏密码" : "显示密码");
  });
  elements.fill.addEventListener("click", () => {
    if (busy) return;
    elements.username.value = demoCredentials.username;
    elements.password.value = demoCredentials.password;
    for (const input of [elements.username, elements.password]) clearError(input);
    feedback("已填入演示账号，点击「登录账号」即可体验。");
    elements.submit.focus();
  });

  elements.form.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (busy) return;
    feedback();
    const credentials = validate();
    if (!credentials) return;
    const action = activeTab;
    setBusy(true);
    try {
      const result = await call(action, credentials);
      if (action === "register") {
        selectTab("login");
        elements.username.value = result.username;
        feedback("注册成功，请使用刚才的密码登录。");
        elements.password.focus();
      } else {
        showSession(result);
      }
    } catch (error) {
      feedback(error.message, "error");
    } finally {
      setBusy(false);
    }
  });

  elements.logout.addEventListener("click", async () => {
    if (busy) return;
    setBusy(true);
    try {
      await call("logout", {});
      byId("session-view").hidden = true;
      byId("auth-view").hidden = false;
      byId("session-username").textContent = "";
      selectTab("login");
      feedback("已退出登录。");
      elements.username.focus();
    } catch (error) {
      feedback(error.message, "error");
    } finally {
      setBusy(false);
    }
  });

  const dialog = byId("about-dialog");
  byId("about-open").addEventListener("click", () => dialog.showModal());
  byId("about-close").addEventListener("click", () => dialog.close());
  byId("about-done").addEventListener("click", () => dialog.close());

  async function initialize() {
    setBusy(true);
    try {
      if (!["demo", "api"].includes(settings.authMode)) throw new Error("页面模式无效，请在 HTML 中选择 demo 或 api。");
      if (demoMode) {
        if (!globalThis.crypto || !crypto.subtle) throw new Error("本地演示需要浏览器 Web Crypto，请通过 localhost 或 HTTPS 打开页面。");
        await demo.register(demoCredentials);
      } else {
        const target = new URL(settings.authApiBase, location.href);
        if (!settings.authApiBase || target.origin !== location.origin || target.search || target.hash || target.username || target.password || !["http:", "https:"].includes(target.protocol)) {
          throw new Error("请设置同源的 HTTP 接口前缀，包含项目 context path，且不带查询参数。");
        }
        apiBase = target.pathname.replace(/\/+$/, "");
        byId("mode-label").textContent = "已启用后端接口模式";
        byId("mode-note").textContent = "账号由后端保存，会话由同源 Cookie 管理。请确认已配置后端服务。";
        byId("about-mode").textContent = "当前为接口模式，页面通过同源 Cookie 调用注册、登录、当前会话和退出接口。";
        byId("session-description").textContent = "后端登录会话已建立";
        elements.fill.hidden = true;
        const session = await call("me");
        if (session) showSession(session, false);
      }
    } catch (error) {
      feedback(error.message, "error");
      // API users may retry after the service recovers; invalid configuration stays disabled.
      if (demoMode || !apiBase) return;
    } finally {
      if ((demoMode && accounts.size) || (!demoMode && apiBase)) setBusy(false);
    }
  }
  initialize();
})();
