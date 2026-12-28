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


def wait_state(page, expression):
    # Avoid eval in the page so the preview keeps its restrictive CSP.
    for attempt in range(180):
        if page.evaluate(expression):
            return
        page.wait_for_timeout(24)
    raise AssertionError(expression)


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
        page.click("#quickLabel" if page.evaluate("quickOpen()") else "#modes [data-mode=photo]")
        page.click(f'[data-engine="{i}"]')
        assert page.evaluate("engine===%d && s.id===engine*5 && quickOpen() && mode==='photo'"%i)
        assert page.evaluate("all('#swatches button').map(b=>+b.dataset.look)") == list(range(i*5,i*5+5))
        for slot in range(5):
            page.click(f'#indicators [data-look="{i*5+slot}"]')
            assert page.evaluate("s.id") == i*5+slot
            values.add(signature())
        page.keyboard.press("ArrowRight")
        assert page.evaluate("s.id===engine*5")
        page.keyboard.press("ArrowLeft")
        assert page.evaluate("s.id===engine*5+4")
    assert len(values)==25
    assert page.locator('#indicators button:visible').count()==6
    assert page.evaluate("$('quickValue').textContent==='100' && $('lightValue').textContent==='Không có'")
    page.fill("#quickAmount", "75")
    page.click("#quickPad",position={"x":22,"y":18})
    assert page.evaluate("s.chroma<0 && s.tone>0")
    assert page.evaluate("+$('quickTone').textContent===s.tone && +$('quickChroma').textContent===s.chroma")
    page.click("#customFrame")
    page.click("#framePaper button:nth-child(3)")
    page.click("#frameLayout button:nth-child(2)")
    page.click("#frameInk button:nth-child(3)")
    page.fill("#frameWidth","45")
    page.fill("#credit","Hà Nội")
    page.uncheck("#frameExposure")
    assert page.evaluate("printStyle().paper===0 && $('frameWidthLabel').value==='4.5%'")
    page.click("#saveFrame")
    assert page.evaluate("printStyle().paper===2 && printStyle().signature==='Hà Nội'")
    page.click("#customFrame")
    page.click("#frameLayout button:nth-child(3)")
    assert page.evaluate("$('credit').disabled && $('captionZoom').style.visibility==='hidden'")
    page.keyboard.press("Escape")
    assert page.evaluate("printStyle().layout===1 && quickOpen()")
    page.click("#copy")
    assert "L05" in page.evaluate("navigator.clipboard.readText()")
    page.click("#quickLabel" if page.evaluate("quickOpen()") else "#modes [data-mode=photo]")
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
    page.click("#quickLabel" if page.evaluate("quickOpen()") else "#modes [data-mode=photo]")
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
    page.locator('#swatches [data-look="11"][aria-pressed="true"]').wait_for(timeout=3000)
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
        m.tap("#quickFrame")
        m.tap("#discardFrame")
        assert m.evaluate("printStyle().paper===0 && !quickOpen()")
        m.tap("#looks")
        assert m.evaluate("""() => {
            const pos=id=>$(id).getBoundingClientRect();
            return quickOpen() && !$('engine') && !$('screen').inert &&
              pos('quickPad').width>=55 && !pos('zoomrow').height && !pos('rail').height &&
              pos('shutter').bottom<=pos('quick').top+1 && pos('quickPad').top>=pos('shutter').bottom-1 &&
              pos('quickPad').bottom<=pos('screen').bottom+1;
        }""")
        assert m.locator("#view").bounding_box()==initial
        if width==390:
            m.wait_for_timeout(260)
            m.tap("#softToggle")
            m.tap("#softList button:nth-child(2)")
            m.wait_for_timeout(520)
            assert m.evaluate("s.light===1 && s.id===-1 && $('lightValue').textContent==='Rực rỡ'")
            m.tap("#colorBack")
            assert m.evaluate("quickOpen() && $('softPanel').hidden")
            m.tap("#softToggle")
            m.tap("#softList button:first-child")
            m.tap("#softTitle")
            assert m.evaluate("s.light===0")
            swipe_left(m, "#view", 84)
            m.locator('#indicators [data-look="0"][aria-pressed="true"]').wait_for(timeout=4000)
            m.tap("#colorBack")
            tap_photo(m, 3)
            assert m.evaluate("engine===3 && s.id===15 && quickOpen() && mode==='photo'")
            assert m.evaluate("$('quickLabel').textContent===styles[15][1] && $('quickValue').textContent==='100'")
            m.fill("#quickAmount", "57")
            assert m.evaluate("s.amount===57 && $('pct').textContent==='57%'")
            m.tap("#quickPad",position={"x":32,"y":20})
            assert m.evaluate("s.tone>0 && s.chroma<0 && s.id===15")
            swipe_left(m, "#view", 99)
            assert m.evaluate("mode==='photo' && s.id===16 && s.amount===100")
            assert m.evaluate("$('quickLabel').textContent==='Sống động' && $('quickChroma').textContent==='00'")
            m.tap("#shutter")
            assert m.evaluate("saved.desc.includes('vivo ZEISS') && saved.desc.includes('Sống động')")
            m.tap('#indicators [data-look="19"]')
            swipe_left(m, "#view", 93)
            assert m.evaluate("s.id===15 && s.bank===3 && engine===3")
            m.tap("#quickOriginal")
        m.tap("#colorBack")
        assert m.evaluate("!quickOpen() && mode==='photo'")
        m.tap("#open-editor")
        m.tap("#quickEdit")
        assert m.evaluate("ed() && !quickOpen() && $('filmHome').contains($('swatches'))")
        if width==390:
            m.wait_for_timeout(220)
            swipe_left(m, "#swatches", 110)
            m.locator('#swatches [data-look="15"][aria-pressed="true"]').wait_for(timeout=4000)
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
    cam = open_view(browser, url+"?camera=1",447,968,True,errors)
    view = cam.locator("#view").bounding_box()
    assert abs(view["y"]-211)<2 and view["height"]==447
    cam.tap('[data-z="0.67"]')
    assert cam.evaluate("zoom===0.67 && !$('zoomDial').hidden")
    cam.tap('[data-z="3"]')
    swipe_left(cam,"#zoom",94)
    assert 1.3<=cam.evaluate("zoom")<=1.7
    assert cam.evaluate("mode==='photo'")
    swipe_left(cam,"#zoomDial",70)
    assert .67<=cam.evaluate("zoom")<1.3
    cam.tap('[data-z="1"]')
    assert cam.evaluate("zoom===1")
    for stop in (20,60,120):
        cam.tap(f'[data-far="{stop}"]')
        assert cam.evaluate("zoom") == stop
    assert cam.evaluate("!$('cropInfo').hidden && !teleSample")
    cam.tap("#cropInfo")
    assert cam.evaluate("teleSample && zoomScale()===6")
    cam.tap("#shutter")
    assert cam.evaluate("saved.desc.includes('120×') && saved.img.startsWith('data:image/jpeg;')")
    cam.tap('[data-z="1"]')
    cam.tap("#shutter")
    cam.tap("#album")
    assert cam.locator("#recentStrip button").count()==2
    cam.tap("#recentStrip button:first-child")
    assert cam.evaluate("reviewAt===0 && $('reviewImage').src===captures[0].img")
    swipe_left(cam, "#reviewImage", 98)
    assert cam.evaluate("reviewAt===1")
    cam.tap('#shutpop')
    assert cam.evaluate("zoom===1 && !teleSample && $('cropInfo').hidden")
    cam.tap("#compose")
    assert cam.evaluate("grid && guideTimer && !$('composition').hidden && $('scanText').textContent.includes('%')")
    cam.locator("#composition.result").wait_for(state="visible", timeout=4000)
    assert cam.evaluate("grid && $('composition').classList.contains('suggestion')")
    cam.tap("#compose")
    assert cam.evaluate("grid && $('composition').hidden && !document.querySelector('.guides').hidden")
    cam.tap("#menu")
    assert cam.locator("#cameraSheet [data-control]").count()==7
    assert cam.locator('[data-control="protect"]').is_visible()
    cam.tap('[data-control="prefs"]')
    cam.tap('[data-option="guides"]')
    cam.tap('[data-option="grid"]')
    assert cam.evaluate("!grid")
    cam.tap('#prefBack')
    cam.tap('[data-tab="1"]')
    cam.tap('[data-option="smart"]')
    assert cam.evaluate("!options9.smart")
    cam.tap('[data-option="smart"]')
    cam.tap('[data-tab="2"]')
    cam.tap('[data-option="lock"]')
    assert cam.evaluate("options9.lock")
    cam.tap("#prefBack")
    cam.tap("#compose")
    cam.tap("#menu")
    assert cam.evaluate("!guideTimer && !grid && document.querySelector('.guides').hidden")
    cam.tap('[data-control="timer"]')
    assert cam.evaluate('delay===3 && !activeSheet')
    cam.tap('#menu')
    cam.tap('[data-control="timer"]')
    cam.tap('#menu')
    cam.tap('[data-control="timer"]')
    assert cam.evaluate('delay===0')
    cam.tap("#looks")
    assert cam.locator("#view").bounding_box()==view
    assert not cam.locator("#quickAmount").is_visible()
    cam.tap("#quickPad",position={"x":12,"y":7})
    assert cam.evaluate("s.id===-1 && s.tone===100 && s.chroma<0 && !$('quickOriginal').disabled")
    assert not cam.locator("#quickAmount").is_visible()
    cam.tap("#quickOriginal")
    assert cam.evaluate("s.tone===0 && s.chroma===0")
    cam.tap("#indicators button:last-child")
    assert cam.locator("#quickAmount").is_visible()
    cam.tap("#quickPad",position={"x":114,"y":7})
    assert cam.evaluate("s.tone===100 && s.chroma===100 && $('quickLabel').textContent==='Ngọc trai'")
    cam.tap("#softToggle")
    cam.tap("#shutter")
    assert cam.evaluate("saved.desc.includes('Ngọc trai')")
    cam.tap("#colorBack")
    cam.tap("#colorBack")
    for expected in ["gr","people","more"]:
        swipe_left(cam,"#view",100)
        cam.wait_for_timeout(290)
        if expected=="more":
            assert cam.evaluate('activeSheet==="moreSheet"')
        else:
            assert cam.evaluate("mode")==expected
    cam.tap('[data-control="photo"]')
    assert cam.evaluate('mode==="photo" && !activeSheet')
    cam.close()
    demo = open_view(browser, url+"?mode=photo&palette=1&engine=3&look=V03",390,844,True,errors)
    assert demo.evaluate("quickOpen() && mode==='photo' && engine===3 && s.id===17")
    demo.tap("#colorBack")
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
    actions = open_view(browser, url+"?camera=1&settings=photo",390,844,True,errors)
    actions.tap('[data-option="holdBurst"]')
    actions.tap('[data-option="tapShot"]')
    actions.tap("#prefBack")
    actions.tap("#view",position={"x":120,"y":133})
    assert actions.evaluate("captures.length===1")
    rect = actions.locator("#shutter").bounding_box()
    actions.mouse.move(rect["x"]+rect["width"]/2,rect["y"]+rect["height"]/2)
    actions.mouse.down()
    wait_state(actions, "burstCount>=2")
    actions.mouse.up()
    shots = actions.evaluate("captures.length")
    actions.wait_for_timeout(330)
    assert 3 <= shots <= 11 and actions.evaluate("captures.length") == shots
    assert actions.evaluate("burstCount===0 && mode==='photo'")
    actions.tap("#flip")
    wait_state(actions, "front && sc===1")
    assert actions.evaluate("""() => {
      const raw = cropScene(), y = Math.floor(raw.height*.24);
      const a = raw.getContext("2d").getImageData(0,y,raw.width,1).data;
      options9.mirror=true;
      const b=cropScene().getContext("2d").getImageData(0,y,raw.width,1).data;
      let diff=0, mean=0;
      for(let x=1; x<raw.width-1; x++) {
        diff+=Math.abs(a[4*x]-b[4*(raw.width-1-x)]);
        mean+=Math.abs(a[4*x]-b[4*x]);
      }
      return diff/raw.width<2 && mean/raw.width>5;
    }""")
    actions.close()
    tour=open_view(browser,url+"?camera=1&tour=1",390,844,True,errors)
    wait_state(tour, "zoom===3 && visualZoom>1 && visualZoom<3")
    tour.tap('[data-z="1"]')
    tour.wait_for_timeout(1100)
    assert tour.evaluate("zoom===1 && visualZoom===1 && frameRequest===0")
    tour.emulate_media(reduced_motion="reduce")
    tour.tap('[data-z="3"]')
    assert tour.evaluate("zoom===3 && visualZoom===3 && frameRequest===0")
    tour.close()
    print("Zoom animation, reduced motion, tap, burst and mirror OK")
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
