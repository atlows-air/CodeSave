"""Browser checks for the static template. Requires Playwright and a Chromium browser."""

import json
import os
from pathlib import Path
import threading
import unittest
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer

from playwright.sync_api import expect, sync_playwright


SOURCE = Path(__file__).resolve().parents[1] / "src"
PASSWORD = "test-only-long-passphrase"


class QuietHandler(SimpleHTTPRequestHandler):
    def log_message(self, *_):
        pass


class AuthPageTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.server = ThreadingHTTPServer(("127.0.0.1", 0), partial(QuietHandler, directory=str(SOURCE)))
        cls.thread = threading.Thread(target=cls.server.serve_forever, daemon=True)
        cls.thread.start()
        cls.url = f"http://127.0.0.1:{cls.server.server_port}"
        cls.runtime = sync_playwright().start()
        executable = os.environ.get("CODESAVE_BROWSER_PATH", r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe")
        try:
            cls.browser = cls.runtime.chromium.launch(executable_path=executable, headless=True)
        except Exception:
            cls.runtime.stop()
            cls.server.shutdown()
            cls.server.server_close()
            raise

    @classmethod
    def tearDownClass(cls):
        cls.browser.close()
        cls.runtime.stop()
        cls.server.shutdown()
        cls.thread.join(timeout=2)
        cls.server.server_close()

    def setUp(self):
        self.context = self.browser.new_context(viewport={"width": 1440, "height": 960})
        self.page = self.context.new_page()
        self.errors = []
        self.page.on("pageerror", lambda error: self.errors.append(str(error)))

    def tearDown(self):
        self.context.close()
        self.assertEqual(self.errors, [])

    def open(self):
        self.page.goto(self.url + "/index.html")
        expect(self.page.locator("#submit-button")).to_be_enabled()

    def fill(self, name="new_user", password=PASSWORD):
        self.page.locator("#username").fill(name)
        self.page.locator("#password").fill(password)

    def register(self, name="new_user"):
        self.page.get_by_role("tab", name="创建账号").click()
        self.fill(name)
        self.page.locator("#confirm-password").fill(PASSWORD)
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#feedback")).to_have_text("注册成功，请使用刚才的密码登录。")

    def test_demo_login_logout_and_no_persistent_storage(self):
        api_requests = []
        self.page.on("request", lambda request: api_requests.append(request.url) if "/api/" in request.url else None)
        self.open()
        destination = os.environ.get("CODESAVE_SCREENSHOT_DIR")
        if destination:
            Path(destination).mkdir(parents=True, exist_ok=True)
            self.page.screenshot(path=str(Path(destination) / "login-register-desktop.png"), full_page=True)
        self.page.locator("#demo-fill").click()
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#session-username")).to_have_text("demo_user")
        expect(self.page.locator("#auth-view")).to_be_hidden()
        self.page.locator("#logout-button").click()
        expect(self.page.locator("#feedback")).to_have_text("已退出登录。")
        expect(self.page.locator("#auth-view")).to_be_visible()
        self.assertEqual(self.page.evaluate("[localStorage.length, sessionStorage.length]"), [0, 0])
        self.assertEqual(self.context.cookies(), [])
        self.assertEqual(api_requests, [])

    def test_register_login_duplicate_and_refresh(self):
        self.open()
        self.register("Mixed_Case")
        expect(self.page.locator("#username")).to_have_value("mixed_case")
        expect(self.page.locator("#password")).to_have_value("")
        self.fill("MIXED_CASE")
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#session-username")).to_have_text("mixed_case")
        self.page.locator("#logout-button").click()
        self.page.get_by_role("tab", name="创建账号").click()
        self.fill("mixed_case")
        self.page.locator("#confirm-password").fill(PASSWORD)
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#feedback")).to_contain_text("已被使用")
        self.page.reload()
        expect(self.page.locator("#submit-button")).to_be_enabled()
        self.fill("mixed_case")
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#feedback")).to_contain_text("用户名或密码不正确")

    def test_validation_password_visibility_and_keyboard_tabs(self):
        self.open()
        self.page.locator("#login-tab").focus()
        self.page.keyboard.press("ArrowRight")
        expect(self.page.locator("#register-tab")).to_have_attribute("aria-selected", "true")
        self.fill("ab", "short")
        self.page.locator("#confirm-password").fill("different")
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#username")).to_be_focused()
        for name in ("username", "password", "confirm-password"):
            expect(self.page.locator(f"#{name}")).to_have_attribute("aria-invalid", "true")
        self.page.locator("#password-toggle").click()
        expect(self.page.locator("#password")).to_have_attribute("type", "text")
        self.page.locator("#login-tab").click()
        expect(self.page.locator("#confirm-field")).to_be_hidden()
        expect(self.page.locator("#confirm-password")).to_be_disabled()
        expect(self.page.locator("#password")).to_have_attribute("type", "password")

    def test_mobile_layout_and_dialog(self):
        self.page.set_viewport_size({"width": 390, "height": 844})
        self.open()
        expect(self.page.locator(".showcase")).to_be_hidden()
        self.assertTrue(self.page.evaluate("document.documentElement.scrollWidth <= innerWidth"))
        self.page.get_by_role("tab", name="创建账号").click()
        destination = os.environ.get("CODESAVE_SCREENSHOT_DIR")
        if destination:
            self.page.screenshot(path=str(Path(destination) / "login-register-mobile.png"), full_page=True)
        self.page.locator("#about-open").click()
        expect(self.page.locator("#about-dialog")).to_be_visible()
        self.page.keyboard.press("Escape")
        expect(self.page.locator("#about-dialog")).not_to_be_visible()
        self.page.set_viewport_size({"width": 320, "height": 640})
        self.assertTrue(self.page.evaluate("document.documentElement.scrollWidth <= innerWidth"))

    def api(self, *, logged_in=False, failure=None):
        html = (SOURCE / "index.html").read_text(encoding="utf-8").replace('data-auth-mode="demo"', 'data-auth-mode="api"').replace(
            'data-auth-api-base="/api/codesave/auth"', 'data-auth-api-base="/backend/api/codesave/auth"')
        self.page.route(self.url + "/index.html", lambda route: route.fulfill(status=200, content_type="text/html; charset=utf-8", body=html))
        state = {"logged": logged_in}
        calls = []

        def handle(route):
            request = route.request
            action = request.url.rsplit("/", 1)[-1]
            calls.append((action, request.method, request.post_data_json if request.method == "POST" else None))
            if failure and action == "login":
                if failure == "network":
                    route.abort()
                elif failure == "invalid":
                    route.fulfill(status=200, content_type="text/html", body="<html>wrong endpoint</html>")
                else:
                    route.fulfill(status=401, json={"error": "后端：用户名或密码不正确。"})
                return
            status = 200
            result = {"username": "api_user"}
            if action == "me" and not state["logged"]:
                status, result = 401, {"error": "请先登录。"}
            elif action == "register":
                status = 201
            elif action == "login":
                state["logged"] = True
            elif action == "logout":
                state["logged"] = False
                result = {"ok": True}
            route.fulfill(status=status, json=result)

        self.page.route(self.url + "/backend/api/codesave/auth/*", handle)
        return calls

    def test_api_register_login_logout_with_context_path(self):
        calls = self.api()
        self.open()
        expect(self.page.locator("#demo-fill")).to_be_hidden()
        self.register("api_user")
        self.fill("api_user")
        self.page.locator("#submit-button").click()
        expect(self.page.locator("#session-username")).to_have_text("api_user")
        self.page.locator("#logout-button").click()
        expect(self.page.locator("#feedback")).to_have_text("已退出登录。")
        self.assertEqual([action for action, _, _ in calls], ["me", "register", "login", "logout"])
        self.assertEqual(calls[1][1:], ("POST", {"username": "api_user", "password": PASSWORD}))
        self.assertEqual(calls[-1][2], {})
        self.assertFalse(self.context.cookies())  # Mock uses route state, not a real backend session.

    def test_api_restores_session(self):
        self.api(logged_in=True)
        self.open()
        expect(self.page.locator("#session-username")).to_have_text("api_user")
        expect(self.page.locator("#auth-view")).to_be_hidden()

    def test_api_failures_allow_retry_and_never_show_success(self):
        for failure, message in [("network", "无法连接登录服务"), ("invalid", "接口返回格式不正确"), ("credentials", "后端：用户名或密码不正确")]:
            with self.subTest(failure=failure):
                self.page.unroute_all()
                self.api(failure=failure)
                self.open()
                self.fill("api_user")
                self.page.locator("#submit-button").click()
                expect(self.page.locator("#feedback")).to_contain_text(message)
                expect(self.page.locator("#submit-button")).to_be_enabled()
                expect(self.page.locator("#session-view")).to_be_hidden()

    def test_cross_origin_base_is_rejected_without_sending_credentials(self):
        html = (SOURCE / "index.html").read_text(encoding="utf-8").replace('data-auth-mode="demo"', 'data-auth-mode="api"').replace(
            'data-auth-api-base="/api/codesave/auth"', 'data-auth-api-base="https://example.invalid/api"')
        self.page.route(self.url + "/index.html", lambda route: route.fulfill(status=200, content_type="text/html; charset=utf-8", body=html))
        outbound = []
        self.page.on("request", lambda request: outbound.append(request.url) if "example.invalid" in request.url else None)
        self.page.goto(self.url + "/index.html")
        expect(self.page.locator("#feedback")).to_contain_text("请设置同源的 HTTP 接口前缀")
        expect(self.page.locator("#submit-button")).to_be_disabled()
        self.assertEqual(outbound, [])


if __name__ == "__main__":
    unittest.main(verbosity=2)
