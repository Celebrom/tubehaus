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


def main():
    files = {}
    for name, old, new in EDITS:
        p = os.path.join(ROOT, name)
        s = files.get(p) or open(p, encoding="utf-8").read()
        if new in s:
            print("[local] keep-shorts: already applied")
            return
        if s.count(old) != 1:
            print("[local] keep-shorts: NOT applied, TubeHaus's code has changed in " + name)
            return
        files[p] = s.replace(old, new)
    for p, s in files.items():
        compile(s, p, "exec")
    for p, s in files.items():
        open(p, "w", encoding="utf-8").write(s)
    print("[local] keep-shorts: applied")


try:
    main()
except Exception as ex:
    print("[local] keep-shorts: NOT applied, %r" % ex)
