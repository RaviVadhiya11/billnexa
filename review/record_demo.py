"""Record a genuine BillNexa 4.0.22 signed APK on an Android emulator. Only sample data; no credentials or live payment."""
import subprocess, time, pathlib, re, xml.etree.ElementTree as ET, contextlib, traceback, json
OUT=pathlib.Path("review-output");OUT.mkdir(exist_ok=True)
PKG="in.pixelfire.billnexa"
def adb(*a,timeout=30,check=True):
    return subprocess.run(["adb",*a],check=check,capture_output=True,text=True,timeout=timeout).stdout
def shell(*a,**kw):return adb("shell",*map(str,a),**kw)
def pause(n=1.0):time.sleep(n)
def snap(name):
    with (OUT/(name+".png")).open("wb") as f:
        subprocess.run(["adb","exec-out","screencap","-p"],stdout=f,check=True)
def ui():
    for i in range(3):
        try:
            shell("uiautomator","dump","/sdcard/billnexa-review.xml",timeout=20)
            return ET.fromstring(shell("cat","/sdcard/billnexa-review.xml"))
        except Exception:pause(0.7)
    raise RuntimeError("Could not inspect the current Android UI")
def locate(label,exact=True,typ=None):
    for n in ui().iter("node"):
        txt=n.attrib.get("text","");desc=n.attrib.get("content-desc","");cls=n.attrib.get("class","")
        if typ and typ not in cls:continue
        if not ((label==txt or label==desc) if exact else (label.lower() in txt.lower() or label.lower() in desc.lower())):continue
        b=list(map(int,re.findall(r"\d+",n.attrib.get("bounds",""))))
        if len(b)==4 and b[2]>b[0] and b[3]>b[1]: return (b[0]+b[2])//2,(b[1]+b[3])//2
    return None
def swipe(direction="down",small=False):
    if direction=="down":shell("input","swipe",500,1430,500,760 if small else 390,450)
    else:shell("input","swipe",500,450,500,1280 if small else 1550,450)
    pause(.5)
def find(label,exact=True,typ=None,scroll=False,required=True):
    for i in range(11 if scroll else 1):
        p=locate(label,exact,typ)
        if p:return p
        if scroll:swipe("down",small=True)
    if required:
        snap("missing-"+re.sub(r"[^a-z0-9]+","-",label.lower())[:40])
        raise RuntimeError("Control not visible: "+label)
    return None
def tap(label,exact=True,scroll=False,required=True):
    p=find(label,exact,scroll=scroll,required=required)
    if p:shell("input","tap",*p);pause(1.2)
    return bool(p)
def fill(label,value,exact=True,scroll=False):
    p=find(label,exact,"EditText",scroll=scroll)
    shell("input","tap",*p);pause(.4)
    shell("input","keyevent","123")
    shell("input","keyevent",*["67"]*40)
    shell("input","text",value.replace(" ","%s"));pause(.4)
    shell("input","keyevent","4");pause(.5)
def back():shell("input","keyevent","4");pause(1)
def start():
    shell("am","force-stop",PKG);shell("am","start","-n",PKG+"/.MainActivity");pause(3)
@contextlib.contextmanager
def record(name):
    remote="/sdcard/review-"+name+".mp4"
    p=subprocess.Popen(["adb","shell","screenrecord","--size","720x1280","--bit-rate","3500000","--time-limit","180",remote],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    pause(1)
    try:yield
    finally:
        pause(1);shell("pkill","-2","screenrecord",check=False);pause(2)
        try:p.wait(timeout=10)
        except subprocess.TimeoutExpired:p.terminate()
        adb("pull",remote,str(OUT/(name+".mp4")),check=False,timeout=60)
def main():
    shell("wm","size","1080x1920");shell("wm","density","360")
    shell("settings","put","global","window_animation_scale","0");shell("settings","put","global","transition_animation_scale","0");shell("settings","put","global","animator_duration_scale","0")
    shell("settings","put","system","screen_off_timeout","1200000")
    apk=next(pathlib.Path("signed-apk").rglob("app-release.apk"))
    adb("install","-r",str(apk),timeout=90);start()
    # First run: decline ads rather than initialize a live advertising SDK.
    tap("No thanks",required=False)
    snap("01-home")
    results={}
    try:
        with record("01-dashboard-account"):
            pause(3)
            tap("Login or sign up")
            pause(3);snap("02-login")
            tap("Create account");pause(3);snap("03-signup")
            back();pause(2)
        results["account_ui"]="recorded (no credentials entered)"
    except Exception as e: results["account_ui"]=str(e);traceback.print_exc();start()
    try:
        with record("02-create-bill"):
            start();tap("No thanks",required=False);tap("+ Create invoice")
            fill("Shop / Business name *","Demo Retail Store")
            fill("Customer name *","Sample Customer",scroll=True)
            tap("Add custom item",scroll=True)
            fill("Description *","Office Notebook")
            fill("Rate ","125",exact=False,scroll=True)
            tap("Save");pause(1)
            tap("Save & preview",scroll=True)
            pause(3);snap("04-bill-ready")
            tap("Actual PDF preview",scroll=True);pause(3);snap("05-pdf-preview")
        results["bill"]="saved and actual PDF preview opened"
    except Exception as e:results["bill"]=str(e);traceback.print_exc();snap("bill-error")
    try:
        with record("03-premium-plans"):
            start();tap("Premium,",exact=False);pause(4);snap("06-premium")
            swipe("down",small=True);pause(3);snap("07-pricing")
        results["premium"]="plans UI recorded (no purchase attempted)"
    except Exception as e:results["premium"]=str(e);traceback.print_exc();snap("premium-error")
    (OUT/"results.json").write_text(json.dumps(results,indent=2))
    print(json.dumps(results,indent=2))
if __name__=="__main__":main()
