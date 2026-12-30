# TubeHaus+ on the web

A personal variant of the [TubeHaus](https://github.com/biolend83/tubehaus) web app, on the `tubehaus-plus-web` branch,
on top of the official `main` branch. It follows the TubeHaus+ Android app (`tubehaus-plus` branch).

## What is different

- **Settings → TubeHaus+** has these together:
  - **Starting tab**: Home, Subscriptions, Watch later or You, when the site is opened at its address alone.
  - **Hide Shorts** hides only the Shorts tab. **Hide Shorts in Home** and **Hide Shorts in Subscriptions** are switches of their own.
  - **Load ahead while scrolling** (off, 5, 10, 20 or 30 rows): cards and pictures are ready before they scroll in.
- **Watch later** in the narrow side menu and in the phone's bottom bar. Clicked again, it goes back to the top.
- **Back** returns to a list where it was left. Home and Subscriptions come back with the same videos.
- **Shorts in Subscriptions**: newest first, up to 60, with See all.
- **Server** (`server-patch.py`): Shorts from subscriptions are kept for 60 days, so they stay while YouTube's RSS is down. Meanwhile new ones come from the channels' Shorts tabs, 60 channels per refresh.
- No "Support TubeHaus" popup.
- Notifications per channel are in the Android app only.

## Run it with the official image

The web files come from this checkout. The server changes are applied to the official image at each start, from
`docker-compose.override.yml`: `python3 -u /plus/server-patch.py; exec /entrypoint.sh`, with `./plus:/plus:ro` mounted.

## Bring in a new official version

    git fetch https://github.com/biolend83/tubehaus.git main
    git merge FETCH_HEAD
