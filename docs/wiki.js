/* Allagí Wiki — Navigation, Search, TOC & Theme Switcher (Zero dependencies) */
(function () {
  "use strict";

  const VERSION = "v2.0.0";

  const NAV_GROUPS = [
    {
      label: "Start Here",
      items: [
        { href: "index.html", title: "Home & Overview" },
        { href: "getting-started.html", title: "Setup & Permissions" },
      ],
    },
    {
      label: "Core Features",
      items: [
        { href: "lock-modes.html", title: "Locks, Schedules & Lists" },
        { href: "accountability-lock.html", title: "Accountability Lock", badge: "NEW" },
        { href: "customization-and-stats.html", title: "Themes, Stats & Backups" },
      ],
    },
    {
      label: "Reference",
      items: [
        { href: "faq-and-privacy.html", title: "FAQ & Privacy Policy" },
        { href: "changelog.html", title: "Change Log & Versioning" },
      ],
    },
  ];

  const FLAT_PAGES = NAV_GROUPS.flatMap((g) => g.items);

  const SEARCH_INDEX = [
    { title: "Allagí Overview", page: "Home", href: "index.html", snippet: "True Software Lockout for Android — 100% offline phone locking, schedules, allowlists, blocklists, and Accountability Lock." },
    { title: "Accessibility Service Setup", page: "Setup", href: "getting-started.html#accessibility", snippet: "Required core permission to enforce screen locks, blocklisted apps, and Android Settings guard." },
    { title: "Device Admin (Optional)", page: "Setup", href: "getting-started.html#device-admin", snippet: "Enables DevicePolicyManager lockNow() and Disable Face Unlock while locked." },
    { title: "Usage Access & Screen Time", page: "Setup", href: "getting-started.html#usage-access", snippet: "Powers real event-accurate Screen Time stats, before-vs-after comparisons, and most-used drawer sorting." },
    { title: "Notifications, Overlay & Battery", page: "Setup", href: "getting-started.html#optional-permissions", snippet: "Notification drawer access, pre-schedule reminders, draggable Floating Drawer Button, and unrestricted battery." },
    { title: "Lock Now (One-Time Locks)", page: "Locks", href: "lock-modes.html#lock-now", snippet: "Quick presets, custom duration input, pre-lock countdown delay (0s–30s), and extend active lock (+15m / +1h / +1d)." },
    { title: "Multi-Day Locks (Extended Duration)", page: "Locks", href: "lock-modes.html#multi-day", snippet: "Unlock durations up to 30 days beyond the default 24-hour safety cap." },
    { title: "Allowlists vs. Blocklists", page: "Locks", href: "lock-modes.html#lists", snippet: "Allowlist locks screen except chosen apps; Blocklist (Specific App Blocking) leaves phone unlocked and blocks listed apps." },
    { title: "Schedules & Concurrent Handover", page: "Locks", href: "lock-modes.html#schedules", snippet: "Recurring weekday/multi-day schedules, reminders, Wait to lock until app closes, and Lock Now handover." },
    { title: "Notification Drawer & Floating Button", page: "Locks", href: "lock-modes.html#drawer", snippet: "Launch allowed apps during allowlist locks, customize folders, or enable the draggable Floating Drawer Button." },
    { title: "Home Screen Widgets & Quick Tile", page: "Locks", href: "lock-modes.html#widgets", snippet: "Android Quick Settings tile and 1x1 Compact & 3x1 Bar Home Screen Widgets." },
    { title: "Deactivation Password", page: "Accountability", href: "accountability-lock.html#deactivation-vs-accountability", snippet: "Everyday early-unlock code compared with the stricter Accountability Password." },
    { title: "Accountability Lock Overview", page: "Accountability", href: "accountability-lock.html#overview", snippet: "High-strictness lock designed for a separate password stored as a one-way salted PBKDF2 hash." },
    { title: "App Accountability Lock", page: "Accountability", href: "accountability-lock.html#app-lock", snippet: "Full-screen password gate whenever you open or return to Allagí (mutually exclusive with Schedule Lock)." },
    { title: "Schedule Accountability Lock", page: "Accountability", href: "accountability-lock.html#schedule-lock", snippet: "Per-schedule protection requiring the Accountability Password anytime to turn off, edit, or delete schedules and linked lists." },
    { title: "Customizable Repeating Cooldown", page: "Accountability", href: "accountability-lock.html#cooldown", snippet: "Customizable wrong-attempt delays (default 15s / 30s / 60s), saved across restarts, repeating at max cap (up to 5m ceiling)." },
    { title: "Advanced Settings & Device Setup Gates", page: "Accountability", href: "accountability-lock.html#screen-gates", snippet: "Full Advanced Settings gate in App Lock mode; per-toggle bypass gates in Schedule Lock mode; Device Setup & Accountability page locked anytime." },
    { title: "Pause / Block Deactivation Password", page: "Accountability", href: "accountability-lock.html#pause-deactivation", snippet: "Default-on sub-toggles pause your regular Deactivation Password while preserving it safely." },
    { title: "Backup Rules & Clean Exports", page: "Accountability", href: "accountability-lock.html#backup-rules", snippet: "Imports require Accountability Password; exports never contain passwords, Accountability/cooldown settings, or schedule tags." },
    { title: "App Themes & Custom Palette Editor", page: "Themes & Stats", href: "customization-and-stats.html#themes", snippet: "Default, Light, Dark, Warm Bedtime, AMOLED, Red & Black, and 5-slot Custom Theme editor with 8 starter presets." },
    { title: "Drawer Layout, Folders & Sorting", page: "Themes & Stats", href: "customization-and-stats.html#drawer-layout", snippet: "Per-allowlist drawer profiles, custom folders, hidden items, and Custom / A–Z / Most Used sorting." },
    { title: "Swipe Navigation & Back-to-Top", page: "Themes & Stats", href: "customization-and-stats.html#navigation", snippet: "Swipe sideways between all 5 main tabs, automatic reset to top on page switch, collapsible Cosmetics sections." },
    { title: "Screen Time Stats & Tracked Apps Filter", page: "Themes & Stats", href: "customization-and-stats.html#stats", snippet: "Includes Allagí itself, round donut chart, focus streaks, and an exclude filter for specific apps." },
    { title: "JSON Backup & Restore", page: "Themes & Stats", href: "customization-and-stats.html#backups", snippet: "Export and restore settings, schedules, lists, folders, and stats to a local JSON file." },
    { title: "Pre-Allowed Emergency Calls & Keyboards", page: "FAQ & Privacy", href: "faq-and-privacy.html#emergency", snippet: "Automatically exempts emergency dialers and enabled keyboards (on by default) with a package inspector." },
    { title: "Forgot Accountability Password", page: "FAQ & Privacy", href: "faq-and-privacy.html#forgot-password", snippet: "No offline recovery exists because passwords are stored as one-way salted PBKDF2 hashes." },
    { title: "Face Unlock & Settings Guard", page: "FAQ & Privacy", href: "faq-and-privacy.html#enforcement", snippet: "Disable Face Unlock during allowlist locks and guard Android System Settings." },
    { title: "Privacy Policy (100% Offline)", page: "FAQ & Privacy", href: "faq-and-privacy.html#privacy", snippet: "Zero internet transmission, zero analytics, zero ads — all data remains strictly on your device." },
    { title: "Semantic Versioning (0.0.0)", page: "Change Log", href: "changelog.html#versioning", snippet: "How Allagí uses MAJOR.MINOR.PATCH version numbers starting at v2.0.0." },
    { title: "Release History (v2.0.0 – Update 1)", page: "Change Log", href: "changelog.html#releases", snippet: "Complete changelog of every feature, safety rule, and fix in Allagí." },
  ];

  function currentFileName() {
    const raw = window.location.pathname.split("/").pop();
    return raw && raw.includes(".") ? raw : "index.html";
  }

  function el(tag, attrs, children) {
    const node = document.createElement(tag);
    if (attrs) {
      Object.entries(attrs).forEach(([key, val]) => {
        if (val === null || val === undefined) return;
        if (key === "class") node.className = val;
        else if (key === "text") node.textContent = val;
        else if (key.startsWith("on") && typeof val === "function") {
          node.addEventListener(key.slice(2).toLowerCase(), val);
        } else {
          node.setAttribute(key, String(val));
        }
      });
    }
    if (children) {
      children.forEach((child) => {
        if (typeof child === "string") node.appendChild(document.createTextNode(child));
        else if (child) node.appendChild(child);
      });
    }
    return node;
  }

  function svgIcon(paths, size) {
    const ns = "http://www.w3.org/2000/svg";
    const s = document.createElementNS(ns, "svg");
    s.setAttribute("width", String(size || 18));
    s.setAttribute("height", String(size || 18));
    s.setAttribute("viewBox", "0 0 24 24");
    s.setAttribute("fill", "none");
    s.setAttribute("stroke", "currentColor");
    s.setAttribute("stroke-width", "2");
    s.setAttribute("stroke-linecap", "round");
    s.setAttribute("stroke-linejoin", "round");
    s.setAttribute("aria-hidden", "true");
    paths.forEach((d) => {
      const p = document.createElementNS(ns, "path");
      p.setAttribute("d", d);
      s.appendChild(p);
    });
    return s;
  }

  function getStoredTheme() {
    try {
      return localStorage.getItem("allagi_wiki_theme") || "dark";
    } catch (_) {
      return "dark";
    }
  }

  function applyTheme(theme) {
    document.documentElement.setAttribute("data-theme", theme);
    try {
      localStorage.setItem("allagi_wiki_theme", theme);
    } catch (_) {
      /* ignore storage restrictions */
    }
  }

  applyTheme(getStoredTheme());

  document.addEventListener("DOMContentLoaded", () => {
    const activePage = currentFileName();
    const headerHost = document.getElementById("wiki-header");
    const sidebarHost = document.getElementById("wiki-sidebar");
    const tocHost = document.getElementById("wiki-toc");
    const mainEl = document.querySelector(".wiki-content");

    // Backdrop for mobile drawer
    const backdrop = el("div", { class: "sidebar-backdrop" });
    document.body.appendChild(backdrop);

    function setSidebarOpen(open) {
      if (!sidebarHost) return;
      sidebarHost.classList.toggle("open", open);
      backdrop.classList.toggle("open", open);
    }

    backdrop.addEventListener("click", () => setSidebarOpen(false));

    // Build Header
    if (headerHost) {
      const menuBtn = el(
        "button",
        {
          class: "icon-btn menu-btn",
          type: "button",
          "aria-label": "Toggle navigation menu",
          onClick: () => setSidebarOpen(!sidebarHost.classList.contains("open")),
        },
        [svgIcon(["M4 6h16", "M4 12h16", "M4 18h16"], 18)]
      );

      const lockSvg = svgIcon(
        ["M7 11V7a5 5 0 0 1 10 0v4", "M5 11h14a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2z"],
        18
      );
      lockSvg.style.color = "#ffffff";

      const brand = el("a", { class: "brand-link", href: "index.html" }, [
        el("span", { class: "brand-mark" }, [lockSvg]),
        el("span", { text: "Allagí Wiki" }),
        el("span", { class: "version-chip", text: VERSION }),
      ]);

      const searchInput = el("input", {
        class: "search-input",
        type: "search",
        placeholder: "Search docs...",
        "aria-label": "Search Allagí wiki",
        autocomplete: "off",
      });
      const searchResults = el("div", { class: "search-results", role: "listbox" });

      function renderSearch(query) {
        const q = query.trim().toLowerCase();
        searchResults.textContent = "";
        if (!q) {
          searchResults.classList.remove("open");
          return;
        }
        const tokens = q.split(/\s+/).filter(Boolean);
        const matches = SEARCH_INDEX.filter((item) => {
          const hay = (item.title + " " + item.page + " " + item.snippet).toLowerCase();
          return tokens.every((t) => hay.includes(t));
        }).slice(0, 8);

        if (matches.length === 0) {
          searchResults.appendChild(el("div", { class: "search-empty", text: "No matching wiki topics." }));
        } else {
          matches.forEach((m) => {
            const link = el("a", { class: "search-result-item", href: m.href }, [
              el("div", { class: "search-result-title" }, [
                el("span", { text: m.title }),
                el("span", { class: "search-result-page", text: m.page }),
              ]),
              el("div", { class: "search-result-snippet", text: m.snippet }),
            ]);
            link.addEventListener("click", () => searchResults.classList.remove("open"));
            searchResults.appendChild(link);
          });
        }
        searchResults.classList.add("open");
      }

      searchInput.addEventListener("input", (e) => renderSearch(e.target.value));
      searchInput.addEventListener("focus", (e) => {
        if (e.target.value.trim()) renderSearch(e.target.value);
      });
      document.addEventListener("click", (e) => {
        if (!e.target.closest(".search-wrap")) {
          searchResults.classList.remove("open");
        }
      });
      document.addEventListener("keydown", (e) => {
        if (e.key === "/" && document.activeElement !== searchInput && !e.metaKey && !e.ctrlKey) {
          const tag = (document.activeElement && document.activeElement.tagName) || "";
          if (tag !== "INPUT" && tag !== "TEXTAREA") {
            e.preventDefault();
            searchInput.focus();
          }
        } else if (e.key === "Escape") {
          searchResults.classList.remove("open");
          setSidebarOpen(false);
        }
      });

      const searchWrap = el("div", { class: "search-wrap" }, [
        el("span", { class: "search-icon" }, [
          svgIcon(["M11 4a7 7 0 1 0 0 14a7 7 0 0 0 0-14z", "M20 20l-3.5-3.5"], 15),
        ]),
        searchInput,
        el("span", { class: "search-kbd", text: "/" }),
        searchResults,
      ]);

      const themeBtn = el("button", {
        class: "icon-btn",
        type: "button",
        "aria-label": "Toggle light or dark theme",
      });

      function updateThemeBtn() {
        const isLight = document.documentElement.getAttribute("data-theme") === "light";
        themeBtn.textContent = "";
        themeBtn.appendChild(
          isLight
            ? svgIcon(["M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"], 16)
            : svgIcon(
                [
                  "M12 3v2",
                  "M12 19v2",
                  "M4.93 4.93l1.41 1.41",
                  "M17.66 17.66l1.41 1.41",
                  "M3 12h2",
                  "M19 12h2",
                  "M4.93 19.07l1.41-1.41",
                  "M17.66 6.34l1.41-1.41",
                  "M12 8a4 4 0 1 0 0 8a4 4 0 0 0 0-8z",
                ],
                16
              )
        );
      }

      themeBtn.addEventListener("click", () => {
        const next = document.documentElement.getAttribute("data-theme") === "light" ? "dark" : "light";
        applyTheme(next);
        updateThemeBtn();
      });
      updateThemeBtn();

      headerHost.appendChild(el("div", { class: "header-left" }, [menuBtn, brand]));
      headerHost.appendChild(el("div", { class: "header-actions" }, [searchWrap, themeBtn]));
    }

    // Build Sidebar
    if (sidebarHost) {
      NAV_GROUPS.forEach((group) => {
        sidebarHost.appendChild(el("div", { class: "nav-group-label", text: group.label }));
        group.items.forEach((item) => {
          const isActive = item.href === activePage;
          const children = [el("span", { text: item.title })];
          if (item.badge) {
            children.push(el("span", { class: "nav-badge-new", text: item.badge }));
          }
          const link = el(
            "a",
            {
              class: "nav-link" + (isActive ? " active" : ""),
              href: item.href,
              "aria-current": isActive ? "page" : null,
            },
            children
          );
          sidebarHost.appendChild(link);
        });
      });
    }

    // Build TOC & Anchor copy buttons
    if (mainEl) {
      const headings = Array.from(mainEl.querySelectorAll("h2[id]"));
      const tocLinks = [];
      if (tocHost && headings.length > 0) {
        tocHost.appendChild(el("div", { class: "toc-title", text: "On this page" }));
        headings.forEach((h) => {
          const headingText = h.textContent.trim();
          const a = el("a", { class: "toc-link", href: "#" + h.id, text: headingText });
          tocHost.appendChild(a);
          tocLinks.push({ id: h.id, link: a });

          const copyBtn = el("button", {
            class: "anchor-copy",
            type: "button",
            title: "Copy link to section",
            "aria-label": "Copy link to " + headingText,
            text: "#",
            onClick: () => {
              const url = window.location.origin + window.location.pathname + "#" + h.id;
              if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(url).catch(() => {});
              }
              history.replaceState(null, "", "#" + h.id);
              copyBtn.textContent = "✓";
              setTimeout(() => {
                copyBtn.textContent = "#";
              }, 1200);
            },
          });
          h.appendChild(copyBtn);
        });

        const onScrollToc = () => {
          let currentId = headings[0].id;
          for (const h of headings) {
            if (h.getBoundingClientRect().top <= 115) {
              currentId = h.id;
            }
          }
          tocLinks.forEach((item) => {
            item.link.classList.toggle("active", item.id === currentId);
          });
        };
        window.addEventListener("scroll", onScrollToc, { passive: true });
        onScrollToc();
      }

      // Prev / Next Page Navigation
      const idx = FLAT_PAGES.findIndex((p) => p.href === activePage);
      if (idx !== -1) {
        const nav = el("nav", { class: "page-nav", "aria-label": "Page navigation" });
        if (idx > 0) {
          const prev = FLAT_PAGES[idx - 1];
          nav.appendChild(
            el("a", { class: "page-nav-link prev", href: prev.href }, [
              el("span", { class: "page-nav-dir", text: "← Previous" }),
              el("span", { class: "page-nav-label", text: prev.title }),
            ])
          );
        }
        if (idx < FLAT_PAGES.length - 1) {
          const next = FLAT_PAGES[idx + 1];
          nav.appendChild(
            el("a", { class: "page-nav-link next", href: next.href }, [
              el("span", { class: "page-nav-dir", text: "Next →" }),
              el("span", { class: "page-nav-label", text: next.title }),
            ])
          );
        }
        mainEl.appendChild(nav);
      }

      // Footer
      mainEl.appendChild(
        el("footer", { class: "wiki-footer" }, [
          el("span", { text: "Allagí — True Software Lockout • " + VERSION }),
          el("span", { text: "100% offline • Zero ads, analytics, or tracking" }),
        ])
      );
    }

    // Back to top button
    const topBtn = el(
      "button",
      {
        class: "back-to-top",
        type: "button",
        "aria-label": "Back to top",
        onClick: () => window.scrollTo({ top: 0, behavior: "smooth" }),
      },
      [svgIcon(["M18 15l-6-6-6 6"], 16), el("span", { text: "Top" })]
    );
    document.body.appendChild(topBtn);

    window.addEventListener(
      "scroll",
      () => {
        topBtn.classList.toggle("visible", window.scrollY > 360);
      },
      { passive: true }
    );
  });
})();
