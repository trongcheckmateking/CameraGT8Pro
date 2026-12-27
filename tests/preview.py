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


def swipe_left(page, selector, distance):
    session = page.context.new_cdp_session(page)
    box = page.locator(selector).bounding_box()
    cx, cy = box["x"] + box["width"] * 0.57, box["y"] + box["height"] * 0.4
    for step in range(11):
        session.send("Input.dispatchTouchEvent", {
            "type": "touchMove" if step else "touchStart",
            "touchPoints": [{"x": cx - step * distance / 10, "y": cy}],
        })
        page.wait_for_timeout(30)
    page.wait_for_timeout(130)
    session.send("Input.dispatchTouchEvent", {"type": "touchEnd", "touchPoints": []})
    session.detach()


def tap_photo(page, index):
    page.tap("#modes [data-mode=photo]")
    assert page.evaluate("!$('popup').hidden && $('ptitle').textContent==='Xử lý ảnh'")
    page.tap(f'[data-engine="{index}"]')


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
    assert page.locator("#engine").count() == 0
    for i in range(5):
        page.click("#modes [data-mode=photo]")
        page.click(f'[data-engine="{i}"]')
        assert page.evaluate("engine===%d && s.id===engine*5 && quickOpen() && mode==='photo'"%i)
        assert page.evaluate("all('#swatches button').map(b=>+b.dataset.look)") == list(range(i*5,i*5+5))
        for slot in range(5):
            page.click(f'#quick [data-look="{i*5+slot}"]')
            assert page.evaluate("s.id") == i*5+slot
            values.add(signature())
        page.keyboard.press("ArrowRight")
        assert page.evaluate("s.id===engine*5")
        page.keyboard.press("ArrowLeft")
        assert page.evaluate("s.id===engine*5+4")
    assert len(values)==25
    assert page.locator('#quick .band:visible').count()==5
    assert page.evaluate("$('quickContrast').textContent==='+9' && $('quickSat').textContent==='+4'")
    page.fill("#quickAmount", "75")
    page.click("#quickPad",position={"x":22,"y":18})
    assert page.evaluate("s.chroma<0 && s.tone>0")
    assert page.evaluate("+$('quickTone').textContent===s.tone && +$('quickChroma').textContent===s.chroma")
    page.click("#quickFrame")
    page.click("#framePaper button:nth-child(3)")
    page.click("#frameLayout button:nth-child(2)")
    page.click("#frameInk button:nth-child(3)")
    page.fill("#frameWidth","45")
    page.fill("#credit","Hà Nội")
    page.uncheck("#frameExposure")
    assert page.evaluate("printStyle().paper===0 && $('frameWidthLabel').value==='4.5%'")
    page.click("#saveFrame")
    assert page.evaluate("printStyle().paper===2 && printStyle().signature==='Hà Nội'")
    page.click("#quickFrame")
    page.click("#frameLayout button:nth-child(3)")
    assert page.evaluate("$('credit').disabled && $('captionZoom').style.visibility==='hidden'")
    page.keyboard.press("Escape")
    assert page.evaluate("printStyle().layout===1 && quickOpen()")
    page.click("#copy")
    assert "L05" in page.evaluate("navigator.clipboard.readText()")
    page.click("#modes [data-mode=photo]")
    page.click('[data-engine="3"]')
    assert page.evaluate("engine===3 && s.id===19 && s.amount===100 && printStyle().paper===0")
    page.click("#customFrame")
    page.click("#frameLayout button:nth-child(3)")
    page.fill("#frameWidth", "50")
    page.click("#saveFrame")
    assert page.evaluate("""() => {
        const src=cropScene(), out=matte(src), pad=Math.round(src.width*.05);
        return out.width===src.width+pad*2 && out.height===src.height+pad*2 &&
            out.getContext('2d').getImageData(0,0,1,1).data[0]===255;
    }""")
    page.click("#modes [data-mode=photo]")
    page.click('[data-engine="4"]')
    assert page.evaluate("s.id===24 && s.amount===75 && s.chroma<0 && s.tone>0")
    assert page.evaluate("printStyle().signature==='Hà Nội' && printStyle().margin===45 && !printStyle().exposure")
    page.click("#shutter")
    assert page.evaluate("saved.desc.includes('Leica') && saved.desc.includes('Đèn phố')")
    page.click("#quickOriginal")
    assert page.evaluate("s.id===-1 && engine===4")
    page.keyboard.press("Escape")
    assert page.evaluate("!quickOpen() && $('rail').clientWidth>0")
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
    assert page.evaluate('s.id===10 && engine===2')
    page.wait_for_timeout(510)
    rect=page.locator("#swatches").bounding_box()
    x,y=rect["x"]+rect["width"]/2,rect["y"]+rect["height"]/2
    page.mouse.move(x,y)
    page.mouse.down()
    page.mouse.move(x-104,y,steps=10)
    page.mouse.up()
    page.locator('[data-look="11"][aria-pressed="true"]').wait_for(timeout=3000)
    page.click('#previousLook')
    page.click('#papers button:nth-child(2)')
    assert page.inner_text('#signature').startswith("HASSELBLAD")
    page.click("#colorPad", position={"x": 20, "y": 20})
    assert page.evaluate("s.chroma<0 && s.tone>0")
    page.click("#shutter")
    page.wait_for_function("$('thumb').complete && $('thumb').naturalWidth>0")
    assert page.evaluate("$('thumb').naturalWidth*24<$('thumb').naturalHeight*65")
    page.click("#closePan")
    assert page.evaluate("mode==='photo' && s.id===-1")
    page.click("#panToggle")
    assert page.evaluate("mode==='xpan' && s.id===10 && printStyle().paper===1")
    page.dblclick('#colorPad', position={"x":25,"y":25})
    assert page.evaluate("s.chroma===0 && s.tone===0 && s.id===10")
    print("Desktop OK, 25 looks, GR, XPan, inline palette, engine, controls, frame")
    page.close()
    for width,height in [(844,390),(915,412)]:
        m=open_view(browser,url+"?mode=xpan",width,height,True,errors)
        assert m.evaluate("document.body.scrollHeight<=innerHeight && $('view').getBoundingClientRect().width>innerWidth*.65")
        m.tap("#stock")
        m.tap("#nextLook")
        m.tap("#close-editor")
        m.tap("#panFrame")
        assert m.evaluate("$('frameEditor').open && !$('captionZoom').hidden")
        m.tap("#saveFrame")
        m.tap("#shutter")
        assert m.evaluate("mode==='xpan' && s.id===11 && saved && printStyle().paper===1")
        m.tap("#closePan")
        assert m.evaluate("mode==='photo'")
        print("Landscape OK",width,height)
        m.close()
    for width, height in [(320, 568), (360, 720), (390, 844), (412, 915), (768, 1024)]:
        m = open_view(browser, url, width, height, True, errors)
        m.tap("#mobileSamples")
        m.tap('[data-n="2"]')
        m.tap("#close-editor")
        initial = m.locator("#view").bounding_box()
        m.tap("#looks")
        assert m.evaluate("""() => {
            const pos=id=>$(id).getBoundingClientRect();
            return quickOpen() && !$('engine') && !$('screen').inert &&
              pos('quickPad').width>90 && pos('zoomrow').bottom<=pos('quick').top+1 &&
              pos('quick').bottom<=pos('shutter').top && pos('zoom').right<=pos('looks').left;
        }""")
        assert m.locator("#view").bounding_box()==initial
        if width==390:
            m.wait_for_timeout(260)
            swipe_left(m, "#swatches", 84)
            m.locator('[data-look="0"][aria-pressed="true"]').wait_for(timeout=4000)
            tap_photo(m, 3)
            assert m.evaluate("engine===3 && s.id===15 && quickOpen() && mode==='photo'")
            assert m.evaluate("$('quickContrast').textContent==='+2' && $('quickSat').textContent==='-4'")
            m.tap("#quickFrame")
            m.tap("#discardFrame")
            assert m.evaluate("printStyle().paper===0 && quickOpen()")
            m.fill("#quickAmount", "57")
            assert m.evaluate("s.amount===57 && $('pct').textContent==='57%'")
            m.tap("#quickPad",position={"x":32,"y":20})
            assert m.evaluate("s.tone>0 && s.chroma<0 && s.id===15")
            swipe_left(m, "#view", 99)
            assert m.evaluate("mode==='photo' && s.id===16 && s.amount===100")
            assert m.evaluate("$('quickContrast').textContent==='+20' && $('quickSat').textContent==='+28'")
            m.tap("#shutter")
            assert m.evaluate("saved.desc.includes('vivo ZEISS') && saved.desc.includes('Sống động')")
            m.tap('#quick [data-look="19"]')
            swipe_left(m, "#swatches", 93)
            assert m.evaluate("s.id===15 && s.bank===3 && engine===3")
            m.tap("#quickOriginal")
        m.tap("#looks")
        assert m.evaluate("!quickOpen() && mode==='photo'")
        m.tap("#open-editor")
        m.tap("#quickEdit")
        assert m.evaluate("ed() && !quickOpen() && $('filmHome').contains($('swatches'))")
        if width==390:
            m.wait_for_timeout(220)
            swipe_left(m, "#swatches", 110)
            m.locator('[data-look="15"][aria-pressed="true"]').wait_for(timeout=4000)
            m.tap('#reset')
        for _ in range(7):
            m.tap("#nextLook")
        assert m.evaluate("s.id===engine*5+1 && sc===2 && document.body.scrollWidth<=innerWidth")
        assert m.locator('#swatches button').count()==5
        m.tap("#close-editor")
        m.tap("#shutter")
        m.tap("#album")
        m.tap("#shutpop")
        m.tap('#modes [data-mode="gr"]')
        m.tap('[data-z="40"]')
        assert m.evaluate('zoom===40 && mode==="gr"')
        print("Touch OK", width, height)
        m.close()
    demo = open_view(browser, url+"?mode=photo&palette=1&engine=3&look=V03",390,844,True,errors)
    assert demo.evaluate("quickOpen() && mode==='photo' && engine===3 && s.id===17")
    demo.tap("#looks")
    demo.tap('#modes [data-mode="video"]')
    assert not demo.locator("#engine").is_visible()
    assert not demo.locator("#looks").is_visible()
    demo.tap('#modes [data-mode="photo"]')
    assert demo.evaluate("mode==='photo' && engine===3 && s.id===17 && !$('engine')")
    assert demo.evaluate("$('popup').hidden && !quickOpen()")
    tap_photo(demo, 4)
    assert demo.evaluate("engine===4 && quickOpen()")
    demo.close()
    stale = open_view(browser,url+"?engine=3&look=H03&palette=1",390,844,True,errors)
    assert stale.evaluate("s.id===15 && engine===3 && s.bank===3")
    stale.close()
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
