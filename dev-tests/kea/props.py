# قواعد المنطق: Fastbot بيتجوّل في البرنامج، ولما الشرط يتحقق القاعدة بتتجرّب. أي assert يقع = خطأ محتمل.
import re, time, unittest
from kea2 import precondition, prob

PKG = "com.tttt.joyboy"

def texts(d):
    x = d.dump_hierarchy()
    return [t for t in re.findall(r' (?:text|content-desc)="([^"]+)"', x) if t.strip()]
def act(d):
    return d.app_current().get("activity", "")
def bar(d):
    return d(textContains="المزيد").exists and d(textContains="السجل").exists
def media(d):
    o = d.shell("dumpsys media_session").output
    m = re.search(r"description=([^,\n]+)", o)
    return m.group(1) if m else None

class Logic(unittest.TestCase):
    @prob(0.3)
    @precondition(lambda self: bar(self.d))
    def test_open_video(self):
        q = self.d.shell("content query --uri content://media/external/video/media --projection _id").output
        m = re.search(r"_id=(\d+)", q)
        if m:
            self.d.shell(f"am start -a android.intent.action.VIEW -d content://media/external/video/media/{m.group(1)} -t video/mp4 -n {PKG}/com.tttt.subtitler.MainActivity --grant-read-uri-permission")
            time.sleep(4)

    @prob(0.4)
    @precondition(lambda self: bar(self.d))
    def test_rotation_keeps_screen(self):
        before = set(texts(self.d))
        try:
            self.d.set_orientation("left"); time.sleep(2)
        finally:
            self.d.set_orientation("natural"); time.sleep(2)
        after = set(texts(self.d))
        assert bar(self.d), "الشريط السفلي اختفى بعد لف الشاشة"
        lost = before - after
        assert len(lost) <= len(before) * 0.4, f"الشاشة اتغيرت بعد اللف، اختفى: {sorted(lost)[:12]}"

    @prob(0.4)
    @precondition(lambda self: bar(self.d))
    def test_home_and_back_keeps_screen(self):
        before = set(texts(self.d))
        self.d.press("home"); time.sleep(2)
        self.d.shell(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(3)
        lost = before - set(texts(self.d))
        assert len(lost) <= len(before) * 0.4, f"رجعت للبرنامج على شاشة تانية، اختفى: {sorted(lost)[:12]}"

    @precondition(lambda self: bar(self.d))
    def test_arabic_has_no_english_sentences(self):
        bad = [t for t in texts(self.d) if re.fullmatch(r"[A-Za-z][A-Za-z ,.'&!?-]+", t) and len(t.split()) >= 3]
        assert not bad, f"كلام إنجليزي والتطبيق عربي: {bad[:8]}"

    @prob(0.6)
    @precondition(lambda self: "PlayerActivity" in act(self.d))
    def test_next_changes_video(self):
        a = media(self.d)
        if not a: return
        self.d.shell("input keyevent 87"); time.sleep(3)
        b = media(self.d)
        self.d.shell("input keyevent 88"); time.sleep(3)
        assert b != a, f"⏭ ماغيّرش الفيديو: {a}"
        assert media(self.d) == a, f"⏮ مارجعش لنفس الفيديو: {a} -> {b} -> {media(self.d)}"

    @prob(0.6)
    @precondition(lambda self: "PlayerActivity" in act(self.d))
    def test_home_pauses_or_pip(self):
        self.d.press("home"); time.sleep(3)
        o = self.d.shell("dumpsys media_session").output
        pip = "mode=pinned" in self.d.shell("dumpsys activity activities").output
        playing = bool(re.search(r"package=com\.tttt\.joyboy[\s\S]{0,900}?state=(PLAYING|3)\b", o))
        self.d.shell(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(2)
        assert pip or not playing, "الفيديو فضل شغال في الخلفية من غير نافذة صغيرة"

    @precondition(lambda self: "PlayerActivity" in act(self.d))
    def test_back_leaves_player(self):
        for _ in range(4):
            self.d.press("back"); time.sleep(1.5)
            if "PlayerActivity" not in act(self.d): return
        assert False, "زرار الرجوع ٤ مرات ومابيخرجش من المشغّل"

    # ── أنماط علي من سجل التغييرات ──
    TABS = ["فيديو", "الموسيقى", "يوتيوب", "المتصفح", "السجل", "التحميل"]

    def tab(self, name):
        n = self.d(textContains=name)
        if n.exists:
            n[n.count - 1].click(); time.sleep(2)

    @prob(0.3)
    @precondition(lambda self: bar(self.d))
    def test_bar_from_every_entry_and_not_duplicated(self):
        for t in self.TABS:
            self.tab(t)
            assert bar(self.d), f"الشريط السفلي مش ظاهر في «{t}»"
            assert self.d(text="المزيد").count <= 1 or self.d(textContains="⋯ المزيد").count <= 2, f"أزرار مكررة في «{t}»"

    @prob(0.4)
    @precondition(lambda self: bar(self.d))
    def test_switch_is_remembered(self):
        s = self.d(checkable=True)
        if not s.exists: return
        old = s[0].info["checked"]; s[0].click(); time.sleep(1)
        new = s[0].info["checked"] if s.exists else old
        if new == old: return
        self.d.press("home"); time.sleep(1)
        self.d.shell(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1"); time.sleep(3)
        if not s.exists: return
        now = s[0].info["checked"]
        if now == new: s[0].click()
        assert now == new, "اختيار المستخدم اتغير لوحده بعد الخروج والرجوع"

    @prob(0.4)
    @precondition(lambda self: bar(self.d))
    def test_button_does_something(self):
        import random
        c = self.d(clickable=True)
        if c.count == 0: return
        e = c[random.randrange(c.count)]
        i = e.info
        name = i.get("text") or i.get("contentDescription") or ""
        if not name or i.get("selected") or any(t in name for t in self.TABS + ["مسح", "حذف", "تحديث"]): return
        a, p = self.d.dump_hierarchy(), self.d.screenshot().tobytes()
        e.click(); time.sleep(3)
        assert a != self.d.dump_hierarchy() or p != self.d.screenshot().tobytes(), f"دوسة على «{name}» ما عملتش حاجة"

    @precondition(lambda self: "PlayerActivity" in act(self.d))
    def test_rotate_keeps_video(self):
        a = media(self.d)
        try:
            self.d.set_orientation("left"); time.sleep(3)
        finally:
            self.d.set_orientation("natural"); time.sleep(3)
        assert "PlayerActivity" in act(self.d) and media(self.d) == a, f"اللف غيّر الفيديو أو قفل المشغّل: {a} -> {media(self.d)}"
