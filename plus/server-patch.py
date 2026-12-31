"""TubeHaus+: the server keeps the subscriptions' Shorts for 60 days. YouTube's RSS is the only list that has them with
their dates, and it is often down; each refresh without it used to forget them all.

    python3 server-patch.py [/app/server/tubehaus]

Run on the official image each time the container starts. All or nothing: it changes nothing when TubeHaus's own code
has changed in one of these places."""
import os
import sys
ROOT = sys.argv[1] if len(sys.argv) > 1 else "/app/server/tubehaus"
FEED1 = "youtube/replayed_dearrow.py"
EDITS = [
    (FEED1, "RSS_DOWN.update(until=time.time() + 3600, fails=0)", "RSS_DOWN.update(until=time.time() + 900, fails=0)"),
    (FEED1, "@ch_unkept\ndef yt_feed_one(cid):", '''SHORTS_KEPT = 60 * 86400


def _with_shorts(cid, out):
    """TubeHaus+: [out] and the channel's Shorts known before, for 60 days: RSS, the only list with their dates, is often down"""
    ids, since = {e["id"] for e in out}, time.time() - SHORTS_KEPT
    return out + [e for e in yt_feed["items"].get(cid) or []
                  if e.get("short") and e["id"] not in ids and e["published"] > since]


_SHORTS_ASK = {"left": 0}    # channels whose Shorts tab is read, per refresh
_shorts_at = {}              # channel id -> when its Shorts tab was read last
_shorts_date = {}            # a Short's id -> its date, for those too old to be kept in the feed


def _tab_shorts(cid):
    """TubeHaus+: while RSS is down, the channel's newest Shorts from its Shorts tab. The tab has no exact dates:
    each new Short's own page is asked, once. A few channels per refresh, each at most every 6 hours"""
    now = time.time()
    if _SHORTS_ASK["left"] <= 0 or now - _shorts_at.get(cid, 0) < 6 * 3600:
        return []
    _SHORTS_ASK["left"] -= 1
    _shorts_at[cid] = now
    have, out = {e["id"] for e in yt_feed["items"].get(cid) or []}, []
    try:
        for v in (json.loads(_inv(f"/api/v1/channels/{cid}/shorts", 20)).get("videos") or [])[:4]:
            vid = v.get("videoId")
            if not vid or vid in have:
                continue
            if vid not in _shorts_date:
                _shorts_date[vid] = int(json.loads(_inv(f"/api/v1/videos/{vid}", 20)).get("published") or 0)
            if _shorts_date[vid] <= now - SHORTS_KEPT:
                break                # newest first: the rest are older still
            out.append({"id": vid, "title": v.get("title") or "", "author": v.get("author") or "", "authorId": cid,
                        "published": _shorts_date[vid], "views": v.get("viewCount"), "short": True})
    except Exception as ex:
        log("ytfeed", f"{cid} shorts FAIL {repr(ex)[:100]}")
    return out


@ch_unkept
def yt_feed_one(cid):'''),
    (FEED1, 'yt_feed["items"][cid] = got\n', 'yt_feed["items"][cid] = _with_shorts(cid, got + _tab_shorts(cid))\n'),
    (FEED1, 'yt_feed["items"][cid] = out\n', 'yt_feed["items"][cid] = _with_shorts(cid, out)\n'),
    # when RSS answers for a few channels only, not always for the same ones
    ("library/feed.py", "import os\nimport re\n", "import os\nimport random\nimport re\n"),
    ("library/feed.py", "CH_GONE, _FEED_ASK, yt_feed_one", "CH_GONE, _FEED_ASK, _SHORTS_ASK, yt_feed_one"),
    ("library/feed.py", '_FEED_ASK["left"] = 300\n', '_FEED_ASK["left"] = 300\n        _SHORTS_ASK["left"] = 60\n'),
    ("library/feed.py", "list(ex.map(yt_feed_one, subs))", "list(ex.map(yt_feed_one, random.sample(subs, len(subs))))"),
    # the Shorts beside the newest 400 videos, not in place of some of them
    ("library/library.py", 'return {"items": with_live(items, subs)[:400], "updated"',
     '''shorts = [e for e in items if e.get("short")][:200]
        items = with_live([e for e in items if not e.get("short")], subs)[:400]
        if shorts:
            live = [e for e in items if e.get("live")]
            items = live + sorted([e for e in items if not e.get("live")] + shorts, key=lambda e: e["published"], reverse=True)
        return {"items": items, "updated"'''),
]

# Celevision: what a video without a length is: one still to come (and when), live now, or one whose length the server
# gave up on after asking once. Asked again until it is known
STATE_EDITS = [
    (FEED1, 'for k in ("len", "lenAsked"):', 'for k in ("len", "lenAsked", "upcoming", "premiereTimestamp", "live", "askedAt", "asks"):'),
    (FEED1, '''    recent = time.time() - 14 * 86400
    for e in [e for e in out if not e.get("len") and not e["short"] and not e.get("lenAsked") and e["published"] > recent]:
        if _FEED_ASK["left"] <= 0:
            break
        _FEED_ASK["left"] -= 1
        e["lenAsked"] = True
        try:
            e["len"] = int(json.loads(_inv(f"/api/v1/videos/{e['id']}", 20)).get("lengthSeconds") or 0)
        except Exception:
            pass
''', '''    now = time.time()
    for e in [e for e in out if not e.get("len") and not e["short"] and _state_due(e, now)]:
        if _FEED_ASK["left"] <= 0:
            break
        _FEED_ASK["left"] -= 1
        _ask_state(e, now)


def _state_due(e, now):
    """Celevision: whether to ask (again) what this video without a length is"""
    age, start = now - e.get("askedAt", 0), e.get("premiereTimestamp") or 0
    if e.get("live"):
        return age > 800                    # each refresh, until it has ended and has its length
    if e.get("upcoming"):
        if start > now:
            return age > 6 * 3600           # it may be moved
        return age > (800 if start > now - 86400 else 3600)
    return e["published"] > now - 14 * 86400 and age > (3000 if e.get("asks", 0) < 5 else 86400)


def _ask_state(e, now):
    """Celevision: upcoming (with its start when YouTube says it), live, or its length, from the video itself"""
    e.update(askedAt=int(now), asks=e.get("asks", 0) + 1)
    try:
        d = yt_call("player", {"videoId": e["id"]})
        vd = d.get("videoDetails")
        if not vd:
            return
        for k in ("upcoming", "premiereTimestamp", "live"):
            e.pop(k, None)
        if vd.get("isUpcoming"):
            e["upcoming"] = True
            start = _dig(d, "microformat", "playerMicroformatRenderer", "liveBroadcastDetails", "startTimestamp")
            if start:
                e["premiereTimestamp"] = int(datetime.datetime.fromisoformat(start.replace("Z", "+00:00")).timestamp())
        elif vd.get("isLive"):
            e["live"] = True
        else:
            e["len"] = int(vd.get("lengthSeconds") or 0)
    except Exception as ex:
        log("ytfeed", f"{e['id']} state FAIL {repr(ex)[:100]}")
'''),
]


# Celevision: the site's settings, kept with the account (web/y/accountsettings.js decides which ones)
LIB = "library/library.py"
SETTINGS_EDITS = [
    (LIB, '''    if path.endswith("/yt/hist"):
        n, o, q = ''', '''    if path.endswith("/yt/settings"):          # Celevision: the site's settings (web_settings)
        s = d.get("settings")
        return {"user": _uid() or "", "settings": s if isinstance(s, dict) else {}}
    if path.endswith("/yt/hist"):
        n, o, q = '''),
    (LIB, '''        elif path.endswith("/yt/groups"):         # the whole set''', '''        elif path.endswith("/yt/settings"):       # Celevision: only the ones changed, the others stay
            kept = web_settings(d.get("settings"), b.get("set"))
            if kept is None:
                return 400, {"error": "bad settings"}
            d["settings"] = kept
        elif path.endswith("/yt/groups"):         # the whole set'''),
    (LIB, "def _yt_meta(v):", '''def web_settings(old, new):
    """Celevision: [old] with [new] over it; None when [new] isn't settings (names and plain values, 32 KB in all)"""
    if not isinstance(new, dict) or not all(re.fullmatch(r"[A-Za-z]\\w{0,39}", k) for k in new):
        return None
    out = dict(old if isinstance(old, dict) else {}, **new)
    return out if len(out) <= 200 and len(json.dumps(out)) <= 32768 else None


def _yt_meta(v):'''),
    (LIB, "playlists and likes.\"\"\"\nimport os\n", "playlists and likes.\"\"\"\nimport json\nimport os\n"),
]


def main(what, edits):
    files = {}
    for name, old, new in edits:
        p = os.path.join(ROOT, name)
        s = files.get(p) or open(p, encoding="utf-8").read()
        if new in s:
            print(f"[local] {what}: already applied")
            return
        if s.count(old) != 1:
            print(f"[local] {what}: NOT applied, TubeHaus's code has changed in {name}")
            return
        files[p] = s.replace(old, new)
    for p, s in files.items():
        compile(s, p, "exec")
    for p, s in files.items():
        open(p, "w", encoding="utf-8").write(s)
    print(f"[local] {what}: applied")


# each on its own: when TubeHaus changes one of these places, the other still works
for what, edits in (("keep-shorts", EDITS), ("video-state", STATE_EDITS), ("account-settings", SETTINGS_EDITS)):
    try:
        main(what, edits)
    except Exception as ex:
        print(f"[local] {what}: NOT applied, {ex!r}")
