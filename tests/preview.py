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
    page.set_default_timeout(8000)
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
    def signature():
        return page.evaluate("""() => {
           const rgb = $('scene').getContext('2d').getImageData(300,240,40,40).data;
           return rgb.reduce((acc,x,i) => acc+x*(i+1),0)
        }""")
    assert page.locator("#banks").count()==0
    # Follow the carousel through each entry, including the wrap at the end.
    for i in range(25):
        page.click("#nextLook")
        assert page.evaluate("s.id")==i
        values.add(signature())
    assert page.evaluate("s.id===24")
    rendered=set()
    for i in range(5):
        page.click("#engine")
        page.click(f'[data-engine="{i}"]')
        assert page.evaluate("engine===%d && s.id===24"%i)
        rendered.add(signature())
    assert len(rendered)==5
    page.click("#engine")
    page.click('[data-engine="0"]')
    assert len(values) == 25
    page.fill("#amount", "75")
    page.click("#copy")
    assert "L05" in page.evaluate("navigator.clipboard.readText()")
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
    page.dblclick('[data-z="28"]', delay=35)
    assert page.evaluate("zoom===35")
    page.click('[data-z="28"]')
    assert page.evaluate("zoom===28")
    page.dblclick('[data-z="40"]', delay=40)
    assert page.evaluate("zoom===50")
    page.click("#panToggle")
    assert page.evaluate("mode==='xpan' && s.id===10 && $('phone').clientWidth>$('phone').clientHeight")
    page.click("#shutter")
    page.wait_for_function("$('thumb').complete && $('thumb').naturalWidth>0")
    assert page.evaluate("$('thumb').naturalWidth*24===$('thumb').naturalHeight*65")
    for _ in range(5):
        page.click('#nextLook')
    assert page.evaluate('s.id===15')
    page.wait_for_timeout(510)
    rect=page.locator("#swatches").bounding_box()
    x,y=rect["x"]+rect["width"]/2,rect["y"]+rect["height"]/2
    page.mouse.move(x,y)
    page.mouse.down()
    page.mouse.move(x-104,y,steps=10)
    page.mouse.up()
    page.locator('[data-look="16"][aria-pressed="true"]').wait_for(timeout=3000)
    page.click('#previousLook')
    page.click('#papers button:nth-child(2)')
    assert page.inner_text('#signature').startswith("ZEISS")
    page.click("#colorPad", position={"x": 20, "y": 20})
    assert page.evaluate("s.chroma<0 && s.tone>0")
    page.click("#shutter")
    page.wait_for_function("$('thumb').complete && $('thumb').naturalWidth>0")
    assert page.evaluate("$('thumb').naturalWidth*24<$('thumb').naturalHeight*65")
    page.click("#closePan")
    assert page.evaluate("mode==='photo' && s.id===-1")
    page.click("#panToggle")
    assert page.evaluate("mode==='xpan' && s.id===15 && paper===1")
    print("Desktop OK, 25 looks, GR, XPan, controls, frame")
    page.close()
    for width,height in [(844,390),(915,412)]:
        m=open_view(browser,url+"?mode=xpan",width,height,True,errors)
        assert m.evaluate("document.body.scrollHeight<=innerHeight && $('view').getBoundingClientRect().width>innerWidth*.65")
        m.tap("#stock")
        m.tap("#nextLook")
        m.tap("#close-editor")
        m.tap("#panFrame")
        m.tap("#shutter")
        assert m.evaluate("mode==='xpan' && s.id===11 && saved && paper===1")
        m.tap("#closePan")
        assert m.evaluate("mode==='photo'")
        print("Landscape OK",width,height)
        m.close()
    for width, height in [(320, 568), (360, 720), (390, 844), (412, 915), (768, 1024)]:
        m = open_view(browser, url, width, height, True, errors)
        m.tap("#mobileSamples")
        m.tap('[data-n="2"]')
        m.tap("#close-editor")
        m.tap("#open-editor")
        if width==390:
            # Send a genuine touch drag through Chromium's input system.
            m.wait_for_timeout(220)
            session=m.context.new_cdp_session(m)
            box=m.locator("#swatches").bounding_box()
            cx=box["x"]+box["width"]/2
            cy=box["y"]+box["height"]/2
            for step in range(11):
                session.send("Input.dispatchTouchEvent",{"type":"touchMove" if step else "touchStart","touchPoints":[{"x":cx-step*11,"y":cy}]})
                m.wait_for_timeout(30)
            m.wait_for_timeout(130)
            session.send("Input.dispatchTouchEvent",{"type":"touchEnd","touchPoints":[]})
            m.locator('[data-look="0"][aria-pressed="true"]').wait_for(timeout=4000)
            session.detach()
            m.tap('#reset')
        for _ in range(7):
            m.tap("#nextLook")
        m.wait_for_timeout(500)
        assert abs(m.evaluate("""() => {
            const el=$('swatches'), card=el.querySelector('[aria-pressed=true]');
            return card.offsetLeft+card.clientWidth/2-el.scrollLeft-el.clientWidth/2;
        }""")) < 2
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
