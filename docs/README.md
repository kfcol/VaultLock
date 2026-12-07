# Allagí Documentation (GitHub Pages)

This `/docs` folder contains the complete static **Allagí Wiki** website (`v2.0.0`) with zero external dependencies and no build step required.

## How to Enable GitHub Pages (30 Seconds)

1. Push this repository to GitHub (via AI Studio's **Push to GitHub** menu or `git push`).
2. Open your repository on GitHub and go to **Settings → Pages**.
3. Under **Build and deployment**:
   - **Source:** `Deploy from a branch`
   - **Branch:** `main` (or your default branch)
   - **Folder:** `/docs`
4. Click **Save**. Within a minute or two, GitHub will publish your wiki at:
   `https://<your-username>.github.io/<your-repo>/`

## Included Pages

- `index.html` — Home & Overview
- `getting-started.html` — Device Setup & Permissions
- `lock-modes.html` — Lock Now, Schedules, Allowlists vs. Blocklists, Drawer & Widgets
- `accountability-lock.html` — Accountability Lock (`v2.0.0`), password hashing, escalating cooldowns & anti-bypass rules
- `customization-and-stats.html` — Themes, Custom Palette Editor, Drawer Layout, Swipe Navigation, Screen Time Stats & Backups
- `faq-and-privacy.html` — FAQ, Troubleshooting & Offline Privacy Policy
- `changelog.html` — Full Release History (`v2.0.0` back to `Update 1`) & Semantic Versioning guide
- `.nojekyll` — Tells GitHub Pages to serve files verbatim without Jekyll processing
