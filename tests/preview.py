"""Run after node tools/build.mjs. Requires Python Playwright with Chromium."""
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from threading import Thread
from playwright.sync_api import sync_playwright
import shutil

ROOT = Path(__file__).resolve().parents[1]


def open_view(browser, url, width, height, mobile, errors):
    page = browser.new_page(viewport={"width": width, "height": height},
                            has_touch=mobile, is_mobile=mobile)
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    page.goto(url)
    page.evaluate("document.fonts.ready")
    page.locator("#swatches img").first.wait_for(state="attached")
    return page


def check(browser, url):
    errors = []
    page = open_view(browser, url, 1280, 840, False, errors)
    page.context.grant_permissions(["clipboard-write", "clipboard-read"])
    # Use the same crop for every preset. Do not upload a user's own file.
    page.set_input_files("#file", ROOT / "web/static/coast.jpg")
    page.locator("#upload.mine").wait_for()
    values = set()
    for family in range(4):
        page.locator("#banks button").nth(family).click()
        for index in range(family * 5, family * 5 + 5):
            page.click(f'#swatches [data-look="{index}"]')
            values.add(page.evaluate("""() => {
                const rgb = $('scene').getContext('2d').getImageData(300,240,40,40).data;
                return rgb.reduce((acc,x,i) => acc+x*(i+1),0)
            }"""))
    assert len(values) == 20
    page.fill("#amount", "75")
    page.click("#copy")
    assert "V05" in page.evaluate("navigator.clipboard.readText()")
    page.click("#reset")
    page.click("#shutter")
    page.click("#album")
    assert page.evaluate("saved.img.startsWith('data:image/jpeg;')")
    page.click("#shutpop")
    shutter = page.locator("#shutter").bounding_box()
    x = shutter["x"] + shutter["width"] / 2
    y = shutter["y"] + shutter["height"] / 2
    page.mouse.move(x, y)
    page.mouse.down()
    page.mouse.move(x, y + 42, steps=5)
    page.mouse.up()
    assert page.evaluate("mode==='gr' && s.id===5")
    page.click('[data-z="40"]')
    page.click("#shutter")
    assert page.evaluate("saved.desc.includes('40 mm')")
    page.close()
    for width, height in [(320, 568), (360, 720), (390, 844), (412, 915), (768, 1024)]:
        m = open_view(browser, url, width, height, True, errors)
        m.tap("#mobileSamples")
        m.tap('[data-n="2"]')
        m.tap("#close-editor")
        m.tap("#open-editor")
        m.tap("#banks button:nth-child(2)")
        m.tap('[data-look="6"]')
        assert m.evaluate("s.id===6 && sc===2 && document.body.scrollWidth<=innerWidth")
        m.tap("#close-editor")
        m.tap("#shutter")
        m.tap("#album")
        m.tap("#shutpop")
        m.tap('#modes [data-mode="gr"]')
        m.tap('[data-z="40"]')
        assert m.evaluate('zoom===40 && mode==="gr"')
        print("Touch OK", width, height)
        m.close()
    assert not errors, errors


if __name__ == "__main__":
    assert (ROOT / "dist/index.html").exists(), "Run node tools/build.mjs first"
    handler = partial(SimpleHTTPRequestHandler, directory=str(ROOT / "dist"))
    with ThreadingHTTPServer(("127.0.0.1", 0), handler) as server:
        Thread(target=server.serve_forever, daemon=True).start()
        try:
            with sync_playwright() as p:
                chromium = p.chromium.launch(executable_path=shutil.which("chromium"))
                check(chromium, f"http://127.0.0.1:{server.server_port}/")
                chromium.close()
        finally:
            server.shutdown()
